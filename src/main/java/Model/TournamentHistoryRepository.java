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
import Model.GameSetup.PlayerEntry;

/**
 * Separate archive: one versioned UTF-8 properties file per finished
 * tournament. Existing regular history, saved matches and learning data
 * are never touched. Invalid entries are reported, not silently destroyed.
 */
public final class TournamentHistoryRepository {
    private static final String VERSION = "1";
    private static final String EXTENSION = ".properties";
    private final Path folder;

    public record LoadResult(List<TournamentHistoryRecord> records, int unreadableCount) {
        public LoadResult { records = List.copyOf(records); }
    }

    public TournamentHistoryRepository(Path folder) {
        this.folder = Objects.requireNonNull(folder);
    }

    /** Save once per tournament ID; a different record may never replace it. */
    public synchronized void save(TournamentSession session) throws IOException {
        TournamentHistoryRecord record = TournamentHistoryRecord.fromSession(session);
        Files.createDirectories(folder);
        Path target = folder.resolve(record.id() + EXTENSION);
        Properties data = encode(record);
        if (Files.exists(target)) {
            if (data.equals(readProperties(target))) return;
            throw new IOException("Tournament archive already exists with different data.");
        }
        Path temporary = Files.createTempFile(folder, "tournament-", ".tmp");
        try {
            try (Writer out = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                data.store(out, "Giraffes Ludo Tournament History");
            }
            try {
                Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, target);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** Newest first; independently damaged files do not hide healthy records. */
    public synchronized LoadResult loadAll() throws IOException {
        if (!Files.exists(folder)) return new LoadResult(List.of(), 0);
        List<Path> files;
        try (var entries = Files.list(folder)) {
            files = entries.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(EXTENSION)).toList();
        }
        List<TournamentHistoryRecord> records = new ArrayList<>();
        int unreadable = 0;
        for (Path file : files) {
            try {
                TournamentHistoryRecord record = decode(readProperties(file));
                if (!file.getFileName().toString().equals(record.id() + EXTENSION)) {
                    throw new IllegalArgumentException("Invalid archive filename");
                }
                records.add(record);
            } catch (IOException | RuntimeException invalid) {
                unreadable++;
            }
        }
        records.sort(Comparator.comparing(TournamentHistoryRecord::completedAt).reversed()
                .thenComparing(TournamentHistoryRecord::id));
        return new LoadResult(records, unreadable);
    }

    private static Properties readProperties(Path path) throws IOException {
        Properties data = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            data.load(reader);
        }
        return data;
    }

    private static Properties encode(TournamentHistoryRecord record) {
        Properties data = new Properties();
        data.setProperty("version", VERSION);
        data.setProperty("id", record.id().toString());
        data.setProperty("difficulty", record.difficulty().name());
        data.setProperty("players", String.valueOf(record.players().size()));
        data.setProperty("rounds", String.valueOf(record.rounds().size()));
        for (int i = 0; i < record.players().size(); i++) {
            PlayerEntry player = record.players().get(i);
            String prefix = "player." + i + ".";
            data.setProperty(prefix + "name", player.name());
            data.setProperty(prefix + "color", player.color().name());
            data.setProperty(prefix + "avatar", player.avatar().name());
        }
        for (int i = 0; i < record.rounds().size(); i++) {
            GameResult result = record.rounds().get(i);
            String prefix = "round." + i + ".";
            data.setProperty(prefix + "duration", result.duration().toString());
            data.setProperty(prefix + "completedAt", result.completedAt().toString());
            for (int position = 0; position < result.ranking().size(); position++) {
                data.setProperty(prefix + "rank." + position, result.ranking().get(position).color().name());
            }
        }
        return data;
    }

    private static TournamentHistoryRecord decode(Properties data) {
        if (!VERSION.equals(required(data, "version"))) {
            throw new IllegalArgumentException("Unsupported archive version");
        }
        UUID id = UUID.fromString(required(data, "id"));
        GameDifficulty difficulty = GameDifficulty.valueOf(required(data, "difficulty"));
        int playerCount = Integer.parseInt(required(data, "players"));
        int roundCount = Integer.parseInt(required(data, "rounds"));
        if (playerCount < 2 || playerCount > 4 || (roundCount != 3 && roundCount != 5)) {
            throw new IllegalArgumentException("Invalid archive dimensions");
        }
        List<PlayerEntry> players = new ArrayList<>();
        for (int i = 0; i < playerCount; i++) {
            String prefix = "player." + i + ".";
            players.add(new PlayerEntry(required(data, prefix + "name"),
                    PlayerColor.valueOf(required(data, prefix + "color")),
                    PlayerAvatar.valueOf(required(data, prefix + "avatar"))));
        }
        List<PlayerEntry> validated = new GameSetup().validate(players);
        List<GameResult> rounds = new ArrayList<>();
        for (int i = 0; i < roundCount; i++) {
            String prefix = "round." + i + ".";
            List<PlayerEntry> ranking = new ArrayList<>();
            for (int position = 0; position < playerCount; position++) {
                PlayerColor color = PlayerColor.valueOf(required(data, prefix + "rank." + position));
                ranking.add(validated.stream().filter(p -> p.color() == color).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown ranked player")));
            }
            rounds.add(new GameResult(ranking, difficulty,
                    Duration.parse(required(data, prefix + "duration")),
                    Instant.parse(required(data, prefix + "completedAt"))));
        }
        return new TournamentHistoryRecord(id, difficulty, validated, rounds);
    }

    private static String required(Properties data, String key) {
        String value = data.getProperty(key);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        return value;
    }
}

