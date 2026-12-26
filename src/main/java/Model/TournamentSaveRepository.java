package Model;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import Model.GameSnapshotCodec.CorruptSaveException;
import Model.GameSnapshotCodec.IncompatibleSaveException;

/**
 * Disk storage for unfinished championships. Each tournament has its own
 * UUID-based save file; regular saves and completed archives are untouched.
 */
public final class TournamentSaveRepository {
    private static final String EXTENSION = ".properties";
    private static final long MAX_FILE_BYTES = 2_000_000;
    private final Path folder;

    public enum Status { NONE, VALID, CORRUPT, INCOMPATIBLE }

    /** The ID identifies the save slot even when its contents cannot be read. */
    public record LoadResult(UUID id, Status status, TournamentSave save, String message) { }

    public TournamentSaveRepository(Path folder) {
        this.folder = Objects.requireNonNull(folder).toAbsolutePath().normalize();
    }

    public Path getFolder() {
        return folder;
    }

    private Path path(UUID id) {
        return folder.resolve(Objects.requireNonNull(id).toString() + EXTENSION);
    }

    /** Create or update only the save belonging to this championship. */
    public synchronized void save(TournamentSave save) throws IOException {
        Objects.requireNonNull(save);
        UUID id = save.checkpoint().id();
        Path target = path(id);
        byte[] data = TournamentSaveCodec.encode(save).getBytes(StandardCharsets.UTF_8);
        if (data.length > MAX_FILE_BYTES) {
            throw new IOException("The tournament save is too large.");
        }
        Files.createDirectories(folder);

        // Do not silently destroy a damaged or unsupported save.
        // The user may explicitly remove that entry from the resume screen.
        LoadResult previous = load(id);
        if (previous.status() != Status.NONE && previous.status() != Status.VALID) {
            throw new IOException("An unreadable tournament save already exists for this ID.");
        }

        Path temp = Files.createTempFile(folder, "tournament-save-", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(data);
                while (buffer.hasRemaining()) channel.write(buffer);
                channel.force(true);
            }
            try {
                Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Missing, corrupt and incompatible saves have distinct outcomes. */
    public synchronized LoadResult load(UUID id) {
        Path file = path(id);
        try {
            if (!Files.exists(file, LinkOption.NOFOLLOW_LINKS)) {
                // Probe size below if existence could not be determined.
                if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
                    return result(id, Status.NONE, "No saved tournament.");
                }
            }
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                return result(id, Status.CORRUPT, "The tournament save is not a regular file.");
            }
            if (Files.size(file) > MAX_FILE_BYTES) {
                return result(id, Status.CORRUPT, "The tournament save is too large.");
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            TournamentSave save = TournamentSaveCodec.decode(text);
            if (!id.equals(save.checkpoint().id())) {
                return result(id, Status.CORRUPT, "The tournament save ID does not match its filename.");
            }
            return new LoadResult(id, Status.VALID, save, "");
        } catch (NoSuchFileException missing) {
            return result(id, Status.NONE, "No saved tournament.");
        } catch (IncompatibleSaveException incompatible) {
            return result(id, Status.INCOMPATIBLE, incompatible.getMessage());
        } catch (IOException | CorruptSaveException | RuntimeException damaged) {
            return result(id, Status.CORRUPT, "The tournament save could not be read.");
        }
    }

    /**
     * All recognized UUID slots, newest valid saves first. Damaged slots
     * remain visible so one bad file never hides healthy championships.
     * Temporary and unrelated filenames are ignored.
     */
    public synchronized List<LoadResult> loadAll() throws IOException {
        if (Files.notExists(folder, LinkOption.NOFOLLOW_LINKS)) return List.of();
        List<Path> files;
        try (var stream = Files.list(folder)) {
            files = stream.toList();
        }
        List<LoadResult> results = new ArrayList<>();
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (!name.endsWith(EXTENSION)) continue;
            String stem = name.substring(0, name.length() - EXTENSION.length());
            UUID id;
            try {
                id = UUID.fromString(stem);
            } catch (IllegalArgumentException unrelated) {
                continue;
            }
            if (!id.toString().equals(stem)) continue;
            LoadResult result = load(id);
            if (result.status() != Status.NONE) results.add(result);
        }
        results.sort(Comparator
                .comparing((LoadResult r) -> r.status() != Status.VALID)
                .thenComparing(r -> r.save() == null ? java.time.Instant.MIN : r.save().savedAt(),
                        Comparator.reverseOrder())
                .thenComparing(LoadResult::id));
        return List.copyOf(results);
    }

    /** Delete one selected save without touching any other tournament. */
    public synchronized void delete(UUID id) throws IOException {
        Path file = path(id);
        if (Files.isDirectory(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("The save path is a directory.");
        }
        Files.deleteIfExists(file);
    }

    private static LoadResult result(UUID id, Status status, String message) {
        return new LoadResult(id, status, null, message);
    }
}
