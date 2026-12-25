package Model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** One independent resumable solo slot and completed solo results. */
public final class SoloMatchRepository {
    public record SavedMatch(SoloMatch match, GameSnapshot snapshot, Instant savedAt) {
        public SavedMatch {
            Objects.requireNonNull(match).validateSnapshot(snapshot);
            Objects.requireNonNull(savedAt);
        }
    }

    public record Result(UUID id, String nickname, GameDifficulty board, SoloDifficulty skill,
                         boolean won, Duration duration, Instant completedAt) {
        public Result {
            Objects.requireNonNull(id);
            if (nickname == null || nickname.isBlank()) throw new IllegalArgumentException("Missing nickname.");
            Objects.requireNonNull(board);
            Objects.requireNonNull(skill);
            if (Objects.requireNonNull(duration).isNegative()) throw new IllegalArgumentException("Invalid duration.");
            Objects.requireNonNull(completedAt);
        }
    }

    private final Path file;

    public SoloMatchRepository(Path file) { this.file = Objects.requireNonNull(file).toAbsolutePath(); }

    private Connection open() throws IOException, SQLException {
        Files.createDirectories(file.getParent());
        Connection c = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement s = c.createStatement()) {
            s.execute("PRAGMA busy_timeout = 3000");
            s.execute("""
                    CREATE TABLE IF NOT EXISTS solo_save (
                      slot INTEGER PRIMARY KEY CHECK(slot = 1),
                      id TEXT NOT NULL,
                      skill TEXT NOT NULL,
                      snapshot TEXT NOT NULL
                    )
                    """);
            s.execute("""
                    CREATE TABLE IF NOT EXISTS solo_results (
                      id TEXT PRIMARY KEY,
                      nickname TEXT NOT NULL,
                      board TEXT NOT NULL,
                      skill TEXT NOT NULL,
                      won INTEGER NOT NULL CHECK(won IN (0, 1)),
                      duration_ms INTEGER NOT NULL CHECK(duration_ms >= 0),
                      completed_at TEXT NOT NULL
                    )
                    """);
            return c;
        } catch (SQLException e) {
            try { c.close(); } catch (SQLException close) { e.addSuppressed(close); }
            throw e;
        }
    }

    /** Replace the solo slot only when the player explicitly saves a checkpoint. */
    public void save(SoloMatch match, GameSnapshot snapshot, Instant savedAt) throws IOException {
        match.validateSnapshot(snapshot);
        GameState.restore(snapshot);
        String encoded = GameSnapshotCodec.encode(snapshot, Objects.requireNonNull(savedAt));
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("""
                INSERT INTO solo_save(slot, id, skill, snapshot)
                SELECT 1, ?, ?, ? WHERE NOT EXISTS (SELECT 1 FROM solo_results WHERE id = ?)
                ON CONFLICT(slot) DO UPDATE SET id=excluded.id, skill=excluded.skill, snapshot=excluded.snapshot
                """)) {
            p.setString(1, match.id().toString());
            p.setString(2, match.skill().name());
            p.setString(3, encoded);
            p.setString(4, match.id().toString());
            if (p.executeUpdate() == 0) throw new IOException("This solo match has already finished.");
        } catch (SQLException e) {
            throw new IOException("Could not save the solo match.", e);
        }
    }

    /** A damaged checkpoint is reported and never interpreted as a multiplayer game. */
    public Optional<SavedMatch> load() throws IOException {
        if (!Files.isRegularFile(file)) return Optional.empty();
        try (Connection c = open(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT id, skill, snapshot FROM solo_save WHERE slot = 1")) {
            if (!r.next()) return Optional.empty();
            String encoded = r.getString("snapshot");
            GameSnapshot snapshot = GameSnapshotCodec.decode(encoded);
            if (snapshot.players().size() != 2) throw new IllegalArgumentException("Solo requires two players.");
            SoloMatch match = new SoloMatch(UUID.fromString(r.getString("id")),
                    snapshot.players().get(0), snapshot.players().get(1), snapshot.difficulty(),
                    SoloDifficulty.valueOf(r.getString("skill")));
            GameState.restore(snapshot);
            return Optional.of(new SavedMatch(match, snapshot, GameSnapshotCodec.readSavedAt(encoded)));
        } catch (SQLException | GameSnapshotCodec.CorruptSaveException | RuntimeException e) {
            throw new IOException("The saved solo match could not be opened.", e);
        }
    }

    /**
     * Record a completed match exactly once. Delete only the checkpoint of
     * that same match, even if another solo save was created in the meantime.
     * Both changes commit or roll back together.
     */
    public void complete(SoloMatch match, GameResult gameResult) throws IOException {
        boolean won = match.humanWon(gameResult);
        try (Connection c = open()) {
            c.setAutoCommit(false);
            try (PreparedStatement write = c.prepareStatement("""
                    INSERT OR IGNORE INTO solo_results
                    (id, nickname, board, skill, won, duration_ms, completed_at)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """);
                 PreparedStatement clear = c.prepareStatement("DELETE FROM solo_save WHERE id = ?")) {
                write.setString(1, match.id().toString());
                write.setString(2, match.human().name());
                write.setString(3, match.board().name());
                write.setString(4, match.skill().name());
                write.setInt(5, won ? 1 : 0);
                write.setLong(6, gameResult.duration().toMillis());
                write.setString(7, gameResult.completedAt().toString());
                write.executeUpdate();
                clear.setString(1, match.id().toString());
                clear.executeUpdate();
                c.commit();
            } catch (SQLException | RuntimeException e) {
                try { c.rollback(); } catch (SQLException rollback) { e.addSuppressed(rollback); }
                throw e;
            }
        } catch (SQLException | RuntimeException e) {
            throw new IOException("Could not record the solo result.", e);
        }
    }

    public List<Result> history() throws IOException {
        if (!Files.isRegularFile(file)) return List.of();
        List<Result> results = new ArrayList<>();
        try (Connection c = open(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT * FROM solo_results ORDER BY rowid DESC")) {
            while (r.next()) {
                results.add(new Result(UUID.fromString(r.getString("id")), r.getString("nickname"),
                        GameDifficulty.valueOf(r.getString("board")), SoloDifficulty.valueOf(r.getString("skill")),
                        r.getInt("won") == 1, Duration.ofMillis(r.getLong("duration_ms")),
                        Instant.parse(r.getString("completed_at"))));
            }
            return List.copyOf(results);
        } catch (SQLException | RuntimeException e) {
            throw new IOException("Could not read solo match history.", e);
        }
    }
}
