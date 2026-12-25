package Model;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Objects;

import Model.GameSnapshotCodec.CorruptSaveException;
import Model.GameSnapshotCodec.IncompatibleSaveException;

/**
 * Stores the single "Continue Game" save on disk.
 *
 * The save is kept in its own file, never in the completed-game history, so
 * saving, resuming or damaging a save cannot touch the history.
 * Writes are atomic: the new content goes to a temporary file in the same
 * folder, is flushed to disk, and then replaces the old file in one step. A
 * crash or full disk therefore leaves the previous save intact.
 *
 * Assignment 7 - Bonus 1 (Smart Save and Resume).
 */
public final class SavedGameRepository {

    /** What {@link #load()} found. */
    public enum Status { NONE, VALID, CORRUPT, INCOMPATIBLE }

    /** Outcome of a load attempt; {@code snapshot} only when VALID. */
    public record LoadResult(
            Status status,
            GameSnapshot snapshot,
            Instant savedAt,
            String message) {
    }

    private final Path file;

    public SavedGameRepository(Path file) {
        this.file = Objects.requireNonNull(file);
    }

    public Path getFile() {
        return file;
    }

    /** @return true if a save file is present (it may still be damaged) */
    public boolean exists() {
        return Files.isRegularFile(file);
    }

    /**
     * Writes the snapshot atomically, replacing any previous save. An
     * unreadable earlier save is first set aside as
     * {@code <name>.unreadable}, not silently destroyed.
     */
    public void save(GameSnapshot snapshot, Instant savedAt)
            throws IOException {
        Objects.requireNonNull(snapshot);
        Objects.requireNonNull(savedAt);
        byte[] bytes = GameSnapshotCodec.encode(snapshot, savedAt)
                .getBytes(StandardCharsets.UTF_8);
        Path folder = file.toAbsolutePath().getParent();
        Files.createDirectories(folder);

        Path temp = Files.createTempFile(folder, "saved-game", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(
                    temp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            if (exists() && load().status() != Status.VALID) {
                Files.move(file,
                        file.resolveSibling(file.getFileName() + ".unreadable"),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(temp, file,
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * Reads the save. Never throws for a missing, damaged or incompatible
     * file; the result says what happened. The file itself is left alone.
     */
    public LoadResult load() {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (NoSuchFileException e) {
            return new LoadResult(Status.NONE, null, null,
                    "There is no saved game.");
        } catch (IOException | RuntimeException e) {
            return new LoadResult(Status.CORRUPT, null, null,
                    "The saved game could not be read.");
        }
        try {
            GameSnapshot snapshot = GameSnapshotCodec.decode(text);
            GameState.restore(snapshot); // rejects inconsistent content
            return new LoadResult(Status.VALID, snapshot,
                    GameSnapshotCodec.readSavedAt(text), "");
        } catch (IncompatibleSaveException e) {
            return new LoadResult(Status.INCOMPATIBLE, null, null,
                    e.getMessage());
        } catch (CorruptSaveException | RuntimeException e) {
            return new LoadResult(Status.CORRUPT, null, null,
                    "The saved game is damaged and cannot be continued.");
        }
    }

    /** Removes the save, for example once the saved match is completed. */
    public void delete() throws IOException {
        Files.deleteIfExists(file);
    }
}
