package Model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Stores completed game results in the official CSV format.
 * Existing history is preserved when a new game is saved.
 *
 * MVC Component: Model
 * SRS Requirements: FR-9.1, FR-9.2, FR-9.3, FR-9.5, FR-9.6
 * User Story: US-10
 * Iteration: 3
 * Developer: Yara Jaber
 */
public final class GameHistoryRepository {

    private static final String HEADER =
            "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),"
            + "1st_place_name,2nd_place_name,3rd_place_name,"
            + "4rd_place_name,game_duration(HH:MM:SS)";

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("dd/MM/uuuu;HH:mm:ss", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);

    private final Path file;
    private final ZoneId zoneId;

    public GameHistoryRepository(Path file) {
        this(file, ZoneId.systemDefault());
    }

    public GameHistoryRepository(Path file, ZoneId zoneId) {
        this.file = Objects.requireNonNull(file).toAbsolutePath().normalize();
        this.zoneId = Objects.requireNonNull(zoneId);
    }

    /** Saves a completed game and assigns the next unused numeric ID. */
    public synchronized GameHistoryRecord save(GameResult result)
            throws IOException {

        Objects.requireNonNull(result, "Game result is required");

        String existing = readFile();
        List<GameHistoryRecord> records = decode(existing);
        long largestId = records.stream()
                .mapToLong(GameHistoryRecord::gameId)
                .max().orElse(0L);
        if (largestId == Long.MAX_VALUE) {
            throw new IOException("No more game IDs are available.");
        }

        GameHistoryRecord record = GameHistoryRecord.fromResult(
                largestId + 1, result, zoneId);

        String prefix = existing.isEmpty() ? HEADER + "\r\n"
                : existing.endsWith("\n") || existing.endsWith("\r")
                    ? "" : "\r\n";

        Files.createDirectories(file.getParent());
        Files.writeString(file, prefix + encode(record) + "\r\n",
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);

        return record;
    }

    /** Loads records in their original file order. */
    public synchronized List<GameHistoryRecord> loadAll() throws IOException {
        return decode(readFile());
    }

    private String readFile() throws IOException {
        // Do not treat an unreadable file as an empty history.
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (java.nio.file.NoSuchFileException e) {
            return "";
        }
    }

    private static String encode(GameHistoryRecord record) {
        List<String> fields = new ArrayList<>();
        fields.add(Long.toString(record.gameId()));
        fields.add(record.difficulty().name().toLowerCase(Locale.ROOT));
        fields.add(record.completedAt().format(TIMESTAMP));
        for (int position = 1; position <= 4; position++) {
            fields.add(record.playerNameAt(position));
        }
        fields.add(formatDuration(record.duration()));
        return String.join(",", fields.stream()
                .map(GameHistoryRepository::escapeCsv).toList());
    }

    private static String formatDuration(Duration duration) {
        long seconds = duration.getSeconds();
        return String.format(Locale.ROOT, "%02d:%02d:%02d",
                seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }

    private static Duration parseDuration(String value) {
        if (!value.matches("[0-9]{2,}:[0-5][0-9]:[0-5][0-9]")) {
            throw new IllegalArgumentException("Invalid game duration");
        }
        String[] parts = value.split(":");
        return Duration.ofHours(Long.parseLong(parts[0]))
                .plusMinutes(Long.parseLong(parts[1]))
                .plusSeconds(Long.parseLong(parts[2]));
    }

    private static String escapeCsv(String value) {
        if (value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static List<GameHistoryRecord> decode(String content)
            throws IOException {
        if (content.isEmpty()) {
            return List.of();
        }
        // Accept the UTF-8 byte order mark used by some CSV editors.
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }
        List<List<String>> rows = parseCsv(content);
        if (rows.isEmpty() || !rows.get(0).equals(List.of(HEADER.split(",")))) {
            throw new IOException("Invalid game history CSV header.");
        }

        List<GameHistoryRecord> records = new ArrayList<>();
        Set<Long> ids = new HashSet<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() == 1 && row.get(0).isBlank()) {
                continue;
            }
            try {
                if (row.size() != 8) {
                    throw new IllegalArgumentException("Expected 8 columns");
                }
                long id = Long.parseLong(row.get(0).trim());
                if (!ids.add(id)) {
                    throw new IllegalArgumentException("Duplicate game ID");
                }
                GameDifficulty difficulty = GameDifficulty.fromSelection(row.get(1));
                LocalDateTime completedAt = LocalDateTime.parse(
                        row.get(2).trim().replaceAll(";\\s*", ";"), TIMESTAMP);

                List<String> ranking = new ArrayList<>();
                boolean emptyPositionSeen = false;
                for (int j = 3; j <= 6; j++) {
                    String name = row.get(j);
                    if (name.isEmpty()) {
                        emptyPositionSeen = true;
                    } else {
                        if (emptyPositionSeen) {
                            throw new IllegalArgumentException("Missing earlier ranking");
                        }
                        ranking.add(name);
                    }
                }
                records.add(new GameHistoryRecord(id, difficulty, completedAt,
                        ranking, parseDuration(row.get(7).trim())));
            } catch (RuntimeException e) {
                throw new IOException("Invalid history record " + (i + 1), e);
            }
        }
        return List.copyOf(records);
    }

    /** Parses commas, quoted fields, escaped quotes and CR/LF line endings. */
    private static List<List<String>> parseCsv(String content) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean quoteClosed = false;

        for (int i = 0; i < content.length(); i++) {
            char c = content.charAt(i);
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < content.length() && content.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                        quoteClosed = true;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == ',' || c == '\r' || c == '\n') {
                row.add(field.toString());
                field.setLength(0);
                quoteClosed = false;
                if (c != ',') {
                    rows.add(List.copyOf(row));
                    row.clear();
                    if (c == '\r' && i + 1 < content.length()
                            && content.charAt(i + 1) == '\n') {
                        i++;
                    }
                }
            } else if (c == '"' && field.length() == 0 && !quoteClosed) {
                quoted = true;
            } else if (c == '"' || quoteClosed) {
                throw new IOException("Invalid CSV quoting.");
            } else {
                field.append(c);
            }
        }
        if (quoted) {
            throw new IOException("Unclosed CSV quoted field.");
        }
        if (!row.isEmpty() || field.length() > 0 || quoteClosed) {
            row.add(field.toString());
            rows.add(List.copyOf(row));
        }
        return rows;
    }
}
