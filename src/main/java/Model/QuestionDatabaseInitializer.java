
package Model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;

/**
 * Initializes the Giraffes Ludo SQLite question database.
 *
 * Preserves existing administrator data and supports
 * initialization from a database bundled inside the JAR.
 */
public final class QuestionDatabaseInitializer {

    private static final String BUNDLED_DATABASE =
            "/database/questions.db";

    private QuestionDatabaseInitializer() {
        // Utility class.
    }

    /**
     * Legacy-compatible initialization.
     *
     * Used by existing tests and migration scenarios.
     *
     * Priority:
     * 1. Existing SQLite database
     * 2. Legacy properties bank
     * 3. Packaged CSV questions
     */
    public static QuestionDatabaseStorage initialize(
            Path databasePath,
            Path legacyPath) throws IOException {

        Objects.requireNonNull(databasePath);
        Objects.requireNonNull(legacyPath);

        QuestionDatabaseStorage existing =
                openExisting(databasePath);

        if (existing != null) {
            return existing;
        }

        List<Question> questions;

        QuestionBankStorage legacy =
                new QuestionBankStorage(legacyPath);

        if (legacy.exists()) {
            questions = legacy.load();
        } else {
            questions =
                    new QuestionRepository().getAllQuestions();
        }

        QuestionDatabaseStorage database =
                new QuestionDatabaseStorage(databasePath);

        database.save(questions);
        database.load();

        return database;
    }

    /**
     * Application initialization for the executable JAR.
     *
     * Priority:
     * 1. Existing writable SQLite database
     * 2. Previous administrator properties bank
     * 3. SQLite database bundled inside the JAR
     *
     * Missing packaged data is treated as an error,
     * rather than silently creating an incomplete bank.
     */
    public static QuestionDatabaseStorage
            initializeForApplication(
                    Path databasePath,
                    Path legacyPath) throws IOException {

        Objects.requireNonNull(
                databasePath, "Database path is required");

        Objects.requireNonNull(
                legacyPath, "Legacy path is required");

        QuestionDatabaseStorage existing =
                openExisting(databasePath);

        if (existing != null) {
            return existing;
        }

        QuestionBankStorage legacy =
                new QuestionBankStorage(legacyPath);

        if (legacy.exists()) {

            QuestionDatabaseStorage migrated =
                    new QuestionDatabaseStorage(databasePath);

            migrated.save(legacy.load());
            migrated.load();

            return migrated;
        }

        return copyBundledDatabase(databasePath);
    }

    /**
     * Opens an existing database without replacing it.
     * Rejects invalid or incomplete database files.
     */
    private static QuestionDatabaseStorage openExisting(
            Path databasePath) throws IOException {

        if (!Files.exists(databasePath)) {
            return null;
        }

        if (!Files.isRegularFile(databasePath)) {
            throw new IOException(
                    "Question database path is not a file.");
        }

        QuestionDatabaseStorage database =
                new QuestionDatabaseStorage(databasePath);

        if (!database.exists()) {
            throw new IOException(
                    "Existing SQLite database has no "
                    + "questions table. Data was preserved.");
        }

        database.load();

        return database;
    }

    /**
     * Copies the packaged SQLite database to the
     * application's writable data directory.
     *
     * The bundled database is checked before it
     * replaces any destination file.
     */
    private static QuestionDatabaseStorage
            copyBundledDatabase(Path databasePath)
                    throws IOException {

        Path absolute = databasePath.toAbsolutePath();

        Path parent = absolute.getParent();

        if (parent == null) {
            throw new IOException(
                    "Database must have a parent folder.");
        }

        Files.createDirectories(parent);

        Path temporary = Files.createTempFile(
                parent, "questions-", ".db");

        boolean installed = false;

        try {

            try (InputStream input =
                    QuestionDatabaseInitializer.class
                            .getResourceAsStream(
                                    BUNDLED_DATABASE)) {

                if (input == null) {
                    throw new IOException(
                            "Packaged questions database "
                            + "is missing: "
                            + BUNDLED_DATABASE);
                }

                Files.copy(
                        input,
                        temporary,
                        StandardCopyOption.REPLACE_EXISTING);
            }

            // Reject invalid packaged databases before
            // installing them.
            QuestionDatabaseStorage candidate =
                    new QuestionDatabaseStorage(temporary);

            candidate.load();

            // Never overwrite an existing local database.
            if (Files.exists(absolute)) {
                return openExisting(absolute);
            }

            try {
                Files.move(
                        temporary,
                        absolute,
                        StandardCopyOption.ATOMIC_MOVE);

            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporary, absolute);
            }

            installed = true;

            QuestionDatabaseStorage installedDatabase =
                    new QuestionDatabaseStorage(absolute);

            installedDatabase.load();

            return installedDatabase;

        } finally {

            if (!installed) {
                Files.deleteIfExists(temporary);
            }
        }
    }
}
