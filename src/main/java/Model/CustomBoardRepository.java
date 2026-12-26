package Model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;

import Model.CustomBoardEditor.SquareType;
import Model.EasyBoard.BoardCell;

/**
 * Persistent local repository for custom boards.
 *
 * Each board is stored in an independent versioned file.
 * Invalid files do not prevent other boards from loading.
 *
 * MVC Component: Model
 * Feature: Custom Board Studio
 */
public final class CustomBoardRepository {

    public static final int FORMAT_VERSION = 1;

    private static final String EXTENSION =
            ".board.properties";

    private static final String CHECKSUM = "checksum";

    private final Path directory;

    public record Catalog(
            List<CustomBoardDefinition> boards,
            List<String> unreadableFiles) {

        public Catalog {

            boards = List.copyOf(boards);

            unreadableFiles = List.copyOf(unreadableFiles);
        }
    }

    public CustomBoardRepository(Path directory) {

        this.directory = Objects.requireNonNull(directory)
                .toAbsolutePath()
                .normalize();
    }

    public Path getDirectory() {

        return directory;
    }

    private Path pathFor(UUID id) {

        Objects.requireNonNull(id);

        return directory.resolve(id + EXTENSION);
    }

    /**
     * Saves or updates a board using its unique ID.
     */
    public void save(CustomBoardDefinition board)
            throws IOException {

        Objects.requireNonNull(board);

        Properties properties = encode(board);

        Files.createDirectories(directory);

        Path target = pathFor(board.id());

        Path temporary = Files.createTempFile(
                directory, "custom-board-", ".tmp");

        try {

            try (Writer writer = Files.newBufferedWriter(
                    temporary, StandardCharsets.UTF_8)) {

                properties.store(
                        writer,
                        "Giraffes Ludo Custom Board");
            }

            try (FileChannel channel = FileChannel.open(
                    temporary, StandardOpenOption.WRITE)) {

                channel.force(true);
            }

            try {

                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);

            } catch (AtomicMoveNotSupportedException e) {

                Files.move(
                        temporary,
                        target,
                        StandardCopyOption.REPLACE_EXISTING);
            }

        } finally {

            Files.deleteIfExists(temporary);
        }
    }

    /**
     * Loads one board, or returns empty if it does not exist.
     */
    public Optional<CustomBoardDefinition> load(UUID id)
            throws IOException {

        try {

            return Optional.of(readFile(pathFor(id)));

        } catch (NoSuchFileException e) {

            return Optional.empty();
        }
    }

    /**
     * Loads all valid boards and reports unreadable files.
     */
    public Catalog list() throws IOException {

        List<CustomBoardDefinition> boards =
                new ArrayList<>();

        List<String> unreadableFiles =
                new ArrayList<>();

        List<Path> files;

        try (var stream = Files.list(directory)) {

            files = stream
                    .filter(path -> path.getFileName()
                            .toString().endsWith(EXTENSION))
                    .sorted()
                    .toList();

        } catch (NoSuchFileException e) {

            return new Catalog(
                    List.of(), List.of());
        }

        for (Path file : files) {

            try {

                boards.add(readFile(file));

            } catch (IOException e) {

                unreadableFiles.add(
                        file.getFileName().toString());
            }
        }

        boards.sort(
                Comparator.comparing(
                        CustomBoardDefinition::updatedAt)
                        .reversed()
                        .thenComparing(
                                CustomBoardDefinition::name,
                                String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(
                                CustomBoardDefinition::id));

        return new Catalog(boards, unreadableFiles);
    }

    /**
     * Deletes only the selected board.
     */
    public boolean delete(UUID id) throws IOException {

        return Files.deleteIfExists(pathFor(id));
    }

    private static Properties encode(
            CustomBoardDefinition board) {

        Properties properties = new Properties();

        properties.setProperty(
                "format.version",
                Integer.toString(FORMAT_VERSION));

        properties.setProperty(
                "id", board.id().toString());

        properties.setProperty(
                "name", board.name());

        properties.setProperty(
                "difficulty", board.difficulty().name());

        properties.setProperty(
                "createdAt", board.createdAt().toString());

        properties.setProperty(
                "updatedAt", board.updatedAt().toString());

        board.openEditor().getPlacedSquares()
                .forEach((cell, type) -> {

                    String key = "cell."
                            + cell.row() + "." + cell.col();

                    properties.setProperty(
                            key, type.name());
                });

        properties.setProperty(
                CHECKSUM, checksum(properties));

        return properties;
    }

    private CustomBoardDefinition readFile(Path file)
            throws IOException {

        Properties properties = new Properties();

        try (Reader reader = Files.newBufferedReader(
                file, StandardCharsets.UTF_8)) {

            properties.load(reader);

        } catch (IllegalArgumentException e) {

            throw new IOException(
                    "Invalid custom board file.", e);
        }

        if (!Integer.toString(FORMAT_VERSION)
                .equals(properties.getProperty(
                        "format.version"))) {

            throw new IOException(
                    "Unsupported custom board format.");
        }

        if (!checksum(properties).equals(
                properties.getProperty(CHECKSUM))) {

            throw new IOException(
                    "Custom board checksum mismatch.");
        }

        try {

            UUID id = UUID.fromString(
                    required(properties, "id"));

            if (!file.getFileName().toString()
                    .equals(id + EXTENSION)) {

                throw new IllegalArgumentException(
                        "Board identifier does not match filename.");
            }

            String name = required(properties, "name");

            GameDifficulty difficulty =
                    GameDifficulty.valueOf(
                            required(properties, "difficulty"));

            Instant createdAt = Instant.parse(
                    required(properties, "createdAt"));

            Instant updatedAt = Instant.parse(
                    required(properties, "updatedAt"));

            CustomBoardEditor editor =
                    new CustomBoardEditor(difficulty);

            for (String key : properties.stringPropertyNames()) {

                if (!key.startsWith("cell.")) {

                    continue;
                }

                String[] parts = key.split("\\.", -1);

                if (parts.length != 3) {

                    throw new IllegalArgumentException(
                            "Invalid cell coordinate.");
                }

                BoardCell cell = new BoardCell(
                        Integer.parseInt(parts[1]),
                        Integer.parseInt(parts[2]));

                SquareType type = SquareType.valueOf(
                        required(properties, key));

                if (type == SquareType.EMPTY
                        || editor.getSquareType(cell)
                                != SquareType.EMPTY) {

                    throw new IllegalArgumentException(
                            "Invalid or duplicate square.");
                }

                editor.setSquare(cell, type);
            }

            return new CustomBoardDefinition(
                    id,
                    name,
                    difficulty,
                    editor.getPlacement(),
                    createdAt,
                    updatedAt);

        } catch (RuntimeException e) {

            throw new IOException(
                    "Custom board contains invalid data.", e);
        }
    }

    private static String required(
            Properties properties,
            String key) {

        String value = properties.getProperty(key);

        if (value == null) {

            throw new IllegalArgumentException(
                    "Missing property: " + key);
        }

        return value;
    }

    /**
     * Calculates SHA-256 over the stored properties,
     * excluding the checksum itself.
     */
    private static String checksum(Properties properties) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            properties.stringPropertyNames()
                    .stream()
                    .filter(key -> !CHECKSUM.equals(key))
                    .sorted()
                    .forEach(key -> {

                        addPart(digest, key);

                        addPart(
                                digest,
                                properties.getProperty(key));
                    });

            return HexFormat.of()
                    .formatHex(digest.digest());

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 is unavailable.", e);
        }
    }

    private static void addPart(
            MessageDigest digest,
            String value) {

        byte[] bytes = value.getBytes(
                StandardCharsets.UTF_8);

        digest.update(
                ByteBuffer.allocate(4)
                        .putInt(bytes.length)
                        .array());

        digest.update(bytes);
    }
}