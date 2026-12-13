
package Model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Initializes the Giraffes Ludo SQLite question database.
 *
 * Preserves existing administrator data and supports
 * initialization from a database bundled inside the JAR.
 */
public final class QuestionDatabaseInitializer {

    private static final String BUNDLED_DATABASE =
            "/database/questions.db";

    private static final System.Logger LOG =
            System.getLogger(
                    QuestionDatabaseInitializer.class.getName());

    /**
     * Questions that every installed database already had before new
     * packaged questions could be delivered to existing databases
     * (Q01 to Q30 and the first three Iteration 3 questions). They
     * are never added again, so one the administrator deleted stays
     * deleted.
     */
    private static final Set<String> ORIGINAL_BUNDLED_IDS = originalIds();

    private static Set<String> originalIds() {
        Set<String> ids = new HashSet<>();
        for (int i = 1; i <= 30; i++) {
            ids.add(String.format("Q%02d", i));
        }
        for (int i = 1; i <= 3; i++) {
            ids.add(String.format("DAN-ITER3-%02d", i));
        }
        return Set.copyOf(ids);
    }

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
            addNewBundledQuestions(existing);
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
    /**
     * Gives an existing database the packaged questions it has not
     * been offered yet, for example questions added in a newer
     * version of the game. Nothing stored is changed or removed:
     * the administrator's edits, deletions and own questions stay as
     * they are, and a question deleted earlier is not added back.
     * A problem here is logged and never stops the game from starting.
     */
    private static void addNewBundledQuestions(
            QuestionDatabaseStorage database) {
        Path temporary = null;
        try {
            temporary = Files.createTempFile(
                    "bundled-questions-", ".db");
            try (InputStream input =
                    QuestionDatabaseInitializer.class
                            .getResourceAsStream(BUNDLED_DATABASE)) {
                if (input == null) {
                    return;
                }
                Files.copy(input, temporary,
                        StandardCopyOption.REPLACE_EXISTING);
            }
            List<Question> bundled =
                    new QuestionDatabaseStorage(temporary).load();
            Set<String> offered = new HashSet<>(
                    database.loadOfferedBundledIds());
            offered.addAll(ORIGINAL_BUNDLED_IDS);
            List<Question> fresh = bundled.stream()
                    .filter(q -> !offered.contains(q.getId()))
                    .toList();
            database.addMissingQuestions(fresh);
            database.markBundledIdsOffered(
                    bundled.stream().map(Question::getId).toList());
        } catch (IOException | RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING,
                    "New packaged questions could not be added", e);
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // temporary file; the system cleans it up
                }
            }
        }
    }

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

            // Everything packaged is now offered: later deletions by
            // the administrator must not be undone.
            installedDatabase.markBundledIdsOffered(
                    installedDatabase.load().stream()
                            .map(Question::getId).toList());

            return installedDatabase;

        } finally {

            if (!installed) {
                Files.deleteIfExists(temporary);
            }
        }
    }
}
