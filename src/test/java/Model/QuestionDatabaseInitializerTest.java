
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestionDatabaseInitializerTest {

    @TempDir
    Path tempDir;

    private Path databasePath() {
        return tempDir.resolve("questions.db");
    }

    private Path legacyPath() {
        return tempDir.resolve("questions.properties");
    }

    private List<Question> originalQuestions() {
        return new QuestionRepository().getAllQuestions();
    }

    private Question newQuestion(String id) {
        return new Question(
                id,
                "Which diagram shows software components?",
                QuestionDifficulty.MEDIUM,
                List.of(
                        "Component diagram",
                        "Pie chart",
                        "Histogram",
                        "Bar chart"),
                0,
                "Software Architecture");
    }

    @Test
    void createsDatabaseFromCsvOnFirstLaunch()
            throws IOException {

        assertFalse(Files.exists(databasePath()));

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer.initialize(
                        databasePath(), legacyPath());

        assertTrue(database.exists());
        assertEquals(30, database.load().size());
    }

    @Test
    void importsLegacyAdministratorQuestions()
            throws IOException {

        List<Question> questions =
                new ArrayList<>(originalQuestions());

        questions.add(newQuestion("LEGACY-001"));

        QuestionBankStorage legacy =
                new QuestionBankStorage(legacyPath());

        legacy.save(questions);

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer.initialize(
                        databasePath(), legacyPath());

        assertEquals(31, database.load().size());

        assertTrue(database.load().stream()
                .anyMatch(q ->
                        q.getId().equals("LEGACY-001")));
    }

    @Test
    void existingDatabaseTakesPriorityOverLegacy()
            throws IOException {

        List<Question> sqlQuestions =
                new ArrayList<>(originalQuestions());

        sqlQuestions.add(newQuestion("SQL-001"));

        QuestionDatabaseStorage database =
                new QuestionDatabaseStorage(databasePath());

        database.save(sqlQuestions);

        List<Question> legacyQuestions =
                new ArrayList<>(originalQuestions());

        legacyQuestions.add(newQuestion("LEGACY-001"));

        new QuestionBankStorage(legacyPath())
                .save(legacyQuestions);

        QuestionDatabaseStorage reopened =
                QuestionDatabaseInitializer.initialize(
                        databasePath(), legacyPath());

        assertTrue(reopened.load().stream()
                .anyMatch(q ->
                        q.getId().equals("SQL-001")));

        assertFalse(reopened.load().stream()
                .anyMatch(q ->
                        q.getId().equals("LEGACY-001")));
    }

    @Test
    void rejectsInvalidExistingDatabase()
            throws IOException {

        Files.writeString(
                databasePath(),
                "This is not a SQLite database");

        assertThrows(
                IOException.class,
                () -> QuestionDatabaseInitializer.initialize(
                        databasePath(), legacyPath()));
    }

    @Test
    void migrationPreservesLegacyFile()
            throws IOException {

        List<Question> questions =
                new ArrayList<>(originalQuestions());

        questions.add(newQuestion("LEGACY-001"));

        new QuestionBankStorage(legacyPath())
                .save(questions);

        QuestionDatabaseInitializer.initialize(
                databasePath(), legacyPath());

        assertTrue(Files.exists(legacyPath()));

        List<Question> originalSaved =
                new QuestionBankStorage(legacyPath()).load();

        assertEquals(31, originalSaved.size());
    }

    @Test
    void repeatedInitializationDoesNotResetQuestions()
            throws IOException {

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer.initialize(
                        databasePath(), legacyPath());

        List<Question> updated =
                new ArrayList<>(database.load());

        updated.add(newQuestion("PERSIST-001"));

        database.save(updated);

        QuestionDatabaseStorage reopened =
                QuestionDatabaseInitializer.initialize(
                        databasePath(), legacyPath());

        assertEquals(31, reopened.load().size());

        assertTrue(reopened.load().stream()
                .anyMatch(q ->
                        q.getId().equals("PERSIST-001")));
    }
}
