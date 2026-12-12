
package Model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Initializes the SQLite question database.
 *
 * Migration priority:
 * 1. Existing SQLite database.
 * 2. Existing administrator properties file.
 * 3. Original packaged questions.csv.
 *
 * An existing invalid database is never silently
 * replaced with older question data.
 *
 * The legacy properties file is preserved after
 * migration as an additional backup.
 */
public final class QuestionDatabaseInitializer {

    private QuestionDatabaseInitializer() {
        // Utility class.
    }

    /**
     * Initializes or opens a question database.
     *
     * @param databasePath destination SQLite database
     * @param legacyPath previous questions.properties path
     * @return database storage ready for use
     * @throws IOException if migration or loading fails
     */
    public static QuestionDatabaseStorage initialize(
            Path databasePath,
            Path legacyPath) throws IOException {

        Objects.requireNonNull(
                databasePath,
                "Database path cannot be null.");

        Objects.requireNonNull(
                legacyPath,
                "Legacy storage path cannot be null.");

        QuestionDatabaseStorage database =
                new QuestionDatabaseStorage(databasePath);

        // An existing SQLite file must never be
        // overwritten automatically.
        if (Files.exists(databasePath)) {

            if (!Files.isRegularFile(databasePath)) {
                throw new IOException(
                        "Database path is not a regular file.");
            }

            if (!database.exists()) {
                throw new IOException(
                        "Existing database has no questions table. "
                        + "Its contents will not be overwritten.");
            }

            // Validate the existing saved question bank.
            database.load();

            return database;
        }

        List<Question> initialQuestions;

        QuestionBankStorage legacy =
                new QuestionBankStorage(legacyPath);

        if (legacy.exists()) {

            // Preserve all existing administrator edits.
            // Invalid legacy data must not be ignored.
            initialQuestions = legacy.load();

        } else {

            // First launch with no previously saved bank.
            initialQuestions =
                    new QuestionRepository()
                            .getAllQuestions();
        }

        // save() validates the bank and stores its
        // questions in a single SQLite transaction.
        database.save(initialQuestions);

        // Verify that the newly created database can
        // be read before reporting initialization success.
        database.load();

        return database;
    }
}
