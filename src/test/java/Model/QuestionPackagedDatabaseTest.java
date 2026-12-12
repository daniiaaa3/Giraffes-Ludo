
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Verifies that the application initializes its writable
 * SQLite database from the database packaged in the JAR.
 *
 * All tests use temporary folders and do not modify
 * the user's real saved questions.
 */
class QuestionPackagedDatabaseTest {

    @TempDir
    Path tempDir;

    private Path databasePath() {
        return tempDir.resolve("questions.db");
    }

    private Path legacyPath() {
        return tempDir.resolve("questions.properties");
    }

    private Question createQuestion(String id) {
        return new Question(
                id,
                "Which test verifies that previous features still work?",
                QuestionDifficulty.MEDIUM,
                List.of(
                        "Regression testing",
                        "Usability testing",
                        "Acceptance testing",
                        "Installation testing"),
                0,
                "Software Testing");
    }

    @Test
    void packagedDatabaseResourceExists() {

        assertNotNull(
                QuestionDatabaseInitializer.class
                        .getResource("/database/questions.db"),
                "The packaged SQLite database must be on the classpath.");
    }

    @Test
    void freshInstallationLoadsPackagedQuestions()
            throws IOException {

        assertFalse(Files.exists(databasePath()));

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer
                        .initializeForApplication(
                                databasePath(),
                                legacyPath());

        assertTrue(Files.isRegularFile(databasePath()));
        assertTrue(database.exists());

        List<Question> questions = database.load();

        assertTrue(questions.size() >= 33,
                "The packaged bank must include Dania's "
                        + "three new questions.");

        assertTrue(questions.stream().anyMatch(
                q -> q.getId().equals("DAN-ITER3-01")));

        assertTrue(questions.stream().anyMatch(
                q -> q.getId().equals("DAN-ITER3-02")));

        assertTrue(questions.stream().anyMatch(
                q -> q.getId().equals("DAN-ITER3-03")));
    }

    @Test
    void existingDatabaseIsNotOverwritten()
            throws IOException {

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer
                        .initializeForApplication(
                                databasePath(),
                                legacyPath());

        List<Question> changed =
                new ArrayList<>(database.load());

        changed.add(createQuestion("LOCAL-ONLY-001"));
        database.save(changed);

        QuestionDatabaseStorage reopened =
                QuestionDatabaseInitializer
                        .initializeForApplication(
                                databasePath(),
                                legacyPath());

        assertEquals(changed.size(), reopened.load().size());

        assertTrue(reopened.load().stream().anyMatch(
                q -> q.getId().equals("LOCAL-ONLY-001")));
    }

    @Test
    void legacyQuestionsTakePriorityOverPackagedDatabase()
            throws IOException {

        List<Question> legacyQuestions =
                new ArrayList<>(
                        new QuestionRepository()
                                .getAllQuestions());

        legacyQuestions.add(
                createQuestion("LEGACY-PRESERVED-001"));

        QuestionBankStorage legacy =
                new QuestionBankStorage(legacyPath());

        legacy.save(legacyQuestions);

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer
                        .initializeForApplication(
                                databasePath(),
                                legacyPath());

        assertEquals(31, database.load().size());

        assertTrue(database.load().stream().anyMatch(
                q -> q.getId()
                        .equals("LEGACY-PRESERVED-001")));

        assertTrue(Files.exists(legacyPath()),
                "Migration must preserve the legacy file.");
    }

    @Test
    void gameplayRepositoryCanReadPackagedQuestions()
            throws IOException {

        QuestionDatabaseStorage database =
                QuestionDatabaseInitializer
                        .initializeForApplication(
                                databasePath(),
                                legacyPath());

        QuestionRepository gameplayRepository =
                new QuestionRepository(database);

        assertTrue(gameplayRepository.size() >= 33);

        assertTrue(gameplayRepository.getAllQuestions()
                .stream()
                .anyMatch(q ->
                        q.getId().equals("DAN-ITER3-03")));

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            assertFalse(gameplayRepository
                    .getQuestionsByDifficulty(difficulty)
                    .isEmpty());
        }
    }
}
