package Model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Local SQLite answer history, independent of questions.db and game-history.csv. */
public final class LearningRepository {
    private final Path path;

    /** A historical answer, separate from match results and the question bank. */
    public record LearningAttempt(String player, String questionId, String revision,
                                  QuestionDifficulty difficulty, boolean correct,
                                  Origin origin, Instant answeredAt) {
        public enum Origin { GAME, PRACTICE }

        public LearningAttempt {
            player = playerName(player);
            if (questionId == null || questionId.isBlank() || revision == null || revision.isBlank())
                throw new IllegalArgumentException("Question identity required.");
            Objects.requireNonNull(difficulty);
            Objects.requireNonNull(origin);
            Objects.requireNonNull(answeredAt);
        }

        public static LearningAttempt from(String player, QuestionResultEvent result, Origin origin) {
            Question q = Objects.requireNonNull(result).getQuestion();
            return new LearningAttempt(player, q.getId(), revisionOf(q), q.getDifficulty(),
                    result.isCorrect(), origin, Instant.now());
        }

        public static String playerName(String name) {
            if (name == null || name.trim().isEmpty()) throw new IllegalArgumentException("Enter a player nickname.");
            return name.trim();
        }

        public static String playerKey(String name) { return playerName(name).toLowerCase(Locale.ROOT); }

        /**
         * An edited question is treated as new knowledge, even if an admin kept
         * the ID. Citation-only edits do not invalidate previous answers.
         */
        public static String revisionOf(Question q) {
            Objects.requireNonNull(q);
            StringBuilder canonical = new StringBuilder();
            add(canonical, q.getId()); add(canonical, q.getDifficulty().name()); add(canonical, q.getText());
            q.getAnswers().forEach(a -> add(canonical, a));
            add(canonical, Integer.toString(q.getCorrectAnswerIndex()));
            try {
                return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                        .digest(canonical.toString().getBytes(StandardCharsets.UTF_8)));
            } catch (NoSuchAlgorithmException e) { throw new IllegalStateException("SHA-256 unavailable", e); }
        }
        private static void add(StringBuilder b, String value) { b.append(value.length()).append(':').append(value); }
    }


    /** No filesystem access until the first read/write. */
    public LearningRepository(Path path) { this.path = Objects.requireNonNull(path).toAbsolutePath(); }

    /** Preferences live beside, but never in, the answer-history database. */
    public StudySettingsRepository studySettings() {
        return new StudySettingsRepository(path.resolveSibling(path.getFileName() + ".study-settings.db"));
    }

    private Connection open() throws IOException, SQLException {
        Files.createDirectories(path.getParent());
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + path);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 3000");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS learning_attempts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        player_key TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        question_id TEXT NOT NULL,
                        revision TEXT NOT NULL,
                        difficulty TEXT NOT NULL CHECK (difficulty IN ('EASY','MEDIUM','HARD')),
                        correct INTEGER NOT NULL CHECK (correct IN (0,1)),
                        origin TEXT NOT NULL CHECK (origin IN ('GAME','PRACTICE')),
                        answered_at INTEGER NOT NULL
                    )
                    """);
            statement.execute("CREATE INDEX IF NOT EXISTS learning_player_idx ON learning_attempts(player_key, id)");
            return connection;
        } catch (SQLException e) {
            try { connection.close(); } catch (SQLException close) { e.addSuppressed(close); }
            throw e;
        }
    }

    public void append(LearningAttempt attempt) throws IOException {
        Objects.requireNonNull(attempt);
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("""
                INSERT INTO learning_attempts
                (player_key, player_name, question_id, revision, difficulty, correct, origin, answered_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            p.setString(1, LearningAttempt.playerKey(attempt.player()));
            p.setString(2, attempt.player());
            p.setString(3, attempt.questionId());
            p.setString(4, attempt.revision());
            p.setString(5, attempt.difficulty().name());
            p.setInt(6, attempt.correct() ? 1 : 0);
            p.setString(7, attempt.origin().name());
            p.setLong(8, attempt.answeredAt().toEpochMilli());
            p.executeUpdate();
        } catch (SQLException e) { throw new IOException("Could not save learning progress.", e); }
    }

    /** In insertion order so the latest answer is unambiguous. */
    public List<LearningAttempt> loadForPlayer(String player) throws IOException {
        String key = LearningAttempt.playerKey(player);
        List<LearningAttempt> result = new ArrayList<>();
        try (Connection c = open(); PreparedStatement p = c.prepareStatement("""
                SELECT player_name, question_id, revision, difficulty, correct, origin, answered_at
                FROM learning_attempts WHERE player_key = ? ORDER BY id
                """)) {
            p.setString(1, key);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) result.add(new LearningAttempt(r.getString("player_name"),
                            r.getString("question_id"), r.getString("revision"),
                            QuestionDifficulty.valueOf(r.getString("difficulty")), r.getInt("correct") == 1,
                            LearningAttempt.Origin.valueOf(r.getString("origin")),
                            Instant.ofEpochMilli(r.getLong("answered_at"))));
            }
            return List.copyOf(result);
        } catch (SQLException | IllegalArgumentException e) { throw new IOException("Could not read learning progress.", e); }
    }

    /** Last-used display spelling for each unique local nickname. */
    public List<String> playerNames() throws IOException {
        List<String> result = new ArrayList<>();
        try (Connection c = open(); Statement s = c.createStatement(); ResultSet r = s.executeQuery("""
                SELECT player_name FROM learning_attempts
                WHERE id IN (SELECT MAX(id) FROM learning_attempts GROUP BY player_key)
                ORDER BY LOWER(player_name), player_name
                """)) {
            while (r.next()) result.add(r.getString(1));
            return List.copyOf(result);
        } catch (SQLException e) { throw new IOException("Could not read player profiles.", e); }
    }
    /** Connect the existing QuestionObserver to local answer history. */
    public QuestionObserver gameObserver(Supplier<String> player, Consumer<Exception> onFailure) {
        Objects.requireNonNull(player);
        Objects.requireNonNull(onFailure);
        return result -> {
            try {
                append(LearningAttempt.from(player.get(), result, LearningAttempt.Origin.GAME));
            } catch (IOException | RuntimeException failure) {
                // An unavailable progress database must not interrupt a match.
                try {
                    onFailure.accept(failure);
                } catch (RuntimeException notificationFailure) {
                    System.getLogger(LearningRepository.class.getName()).log(System.Logger.Level.WARNING,
                            "Learning progress error notification failed", notificationFailure);
                }
            }
        };
    }
}
