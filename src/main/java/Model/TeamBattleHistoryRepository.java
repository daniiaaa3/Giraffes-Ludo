package Model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.UUID;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.TeamBattleHistoryRecord.PlayerResult;
import Model.TeamBattleHistoryRecord.TeamResult;
import Model.TeamBattleRules.TeamId;

/** Versioned UTF-8 archive, independent of regular, solo and tournament history. */
public final class TeamBattleHistoryRepository {
    private static final String VERSION = "1";
    private static final String EXTENSION = ".properties";
    private final Path folder;

    public record LoadResult(List<TeamBattleHistoryRecord> records, int unreadableCount) {
        public LoadResult {
            records = List.copyOf(records);
            if (unreadableCount < 0) throw new IllegalArgumentException("Invalid unreadable count");
        }
    }

    public TeamBattleHistoryRepository(Path folder) {
        this.folder = Objects.requireNonNull(folder);
    }

    /** Retry with the same ID is idempotent; conflicting data is not overwritten. */
    public synchronized void save(TeamBattleHistoryRecord record) throws IOException {
        Objects.requireNonNull(record, "Match record");
        Files.createDirectories(folder);
        Path target = folder.resolve(record.id() + EXTENSION);
        Properties data = encode(record);
        if (Files.exists(target)) {
            if (data.equals(readProperties(target))) return;
            throw new IOException("Team Battle history already contains different data for this match");
        }
        Path temporary = Files.createTempFile(folder, "team-battle-", ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                data.store(out, "Giraffes Ludo Team Battle History");
            }
            // Publish the complete record rather than exposing partially written data.
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Return valid records newest first, reporting any unreadable entries separately. */
    public synchronized LoadResult loadAll() throws IOException {
        if (!Files.exists(folder)) return new LoadResult(List.of(), 0);
        List<Path> files;
        try (var entries = Files.list(folder)) {
            files = entries.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(EXTENSION)).toList();
        }
        List<TeamBattleHistoryRecord> records = new ArrayList<>();
        int unreadable = 0;
        for (Path file : files) {
            try {
                TeamBattleHistoryRecord record = decode(readProperties(file));
                if (!file.getFileName().toString().equals(record.id() + EXTENSION)) {
                    throw new IllegalArgumentException("Archive ID does not match filename");
                }
                records.add(record);
            } catch (IOException | RuntimeException invalid) {
                unreadable++;
            }
        }
        records.sort(Comparator.comparing(TeamBattleHistoryRecord::completedAt).reversed()
                .thenComparing(TeamBattleHistoryRecord::id));
        return new LoadResult(records, unreadable);
    }

    private static Properties readProperties(Path path) throws IOException {
        Properties data = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            data.load(reader);
        }
        return data;
    }

    private static Properties encode(TeamBattleHistoryRecord record) {
        Properties data = new Properties();
        data.setProperty("version", VERSION);
        data.setProperty("id", record.id().toString());
        data.setProperty("difficulty", record.difficulty().name());
        data.setProperty("turnTimer", record.turnTimer().name());
        data.setProperty("duration", record.duration().toString());
        data.setProperty("completedAt", record.completedAt().toString());
        data.setProperty("winner", record.winner().name());
        for (TeamResult team : record.teams()) {
            String prefix = "team." + team.id().name() + ".";
            data.setProperty(prefix + "name", team.name());
            for (int i = 0; i < team.members().size(); i++) {
                PlayerResult player = team.members().get(i);
                String p = prefix + "player." + i + ".";
                data.setProperty(p + "name", player.name());
                data.setProperty(p + "color", player.color().name());
                data.setProperty(p + "avatar", player.avatar().name());
                data.setProperty(p + "finished", Integer.toString(player.finishedPieces()));
            }
        }
        return data;
    }

    private static TeamBattleHistoryRecord decode(Properties data) {
        if (!VERSION.equals(required(data, "version"))) {
            throw new IllegalArgumentException("Unsupported Team Battle history version");
        }
        return new TeamBattleHistoryRecord(UUID.fromString(required(data, "id")),
                GameDifficulty.valueOf(required(data, "difficulty")),
                TurnTimerOption.valueOf(required(data, "turnTimer")),
                Duration.parse(required(data, "duration")),
                Instant.parse(required(data, "completedAt")),
                readTeam(data, TeamId.A), readTeam(data, TeamId.B),
                TeamId.valueOf(required(data, "winner")));
    }

    private static TeamResult readTeam(Properties data, TeamId id) {
        String prefix = "team." + id.name() + ".";
        List<PlayerResult> members = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            String p = prefix + "player." + i + ".";
            members.add(new PlayerResult(required(data, p + "name"),
                    PlayerColor.valueOf(required(data, p + "color")),
                    PlayerAvatar.valueOf(required(data, p + "avatar")),
                    Integer.parseInt(required(data, p + "finished"))));
        }
        return new TeamResult(id, required(data, prefix + "name"), members);
    }

    private static String required(Properties data, String key) {
        String value = data.getProperty(key);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        return value;
    }
}
