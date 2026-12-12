
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Integration tests for administrator question management
 * backed by the SQLite database.
 *
 * Iteration 3 - Database and Security
 */
class QuestionManagementSqliteIntegrationTest {

    @TempDir
    Path tempDir;

    private AdminAuthenticationService authentication;
    private QuestionDatabaseStorage database;
    private QuestionManagementService service;

    @BeforeEach
    void setUp() throws IOException {

        authentication = new AdminAuthenticationService();

        database = QuestionDatabaseInitializer.initialize(
                tempDir.resolve("questions.db"),
                tempDir.resolve("questions.properties"));

        service = new QuestionManagementService(
                authentication,
                new QuestionRepository(database),
                database);
    }

    private void login() {
        assertTrue(
                authentication.login("admin", "Giraffes"));
    }

    private Question question(
            String id,
            String text,
            QuestionDifficulty difficulty) {

        return new Question(
                id,
                text,
                difficulty,
                List.of(
                        "Model View Controller",
                        "Main Variable Class",
                        "Multiple Version Control",
                        "Model Value Component"),
                0,
                "Software Engineering");
    }

    private QuestionManagementService reopenedService() {

        return new QuestionManagementService(
                authentication,
                new QuestionRepository(database),
                database);
    }

    @Test
    void databaseStartsWithThirtyQuestions()
            throws IOException {

        assertEquals(30, database.load().size());
    }

    @Test
    void administratorCanAddQuestionToDatabase()
            throws IOException {

        login();

        service.addQuestion(question(
                "SQL-ADMIN-001",
                "What does MVC mean?",
                QuestionDifficulty.EASY));

        assertEquals(31, database.load().size());

        assertTrue(database.load().stream()
                .anyMatch(q ->
                        q.getId().equals("SQL-ADMIN-001")));
    }

    @Test
    void addedQuestionSurvivesServiceRestart() {

        login();

        service.addQuestion(question(
                "SQL-ADMIN-002",
                "What is integration testing?",
                QuestionDifficulty.MEDIUM));

        QuestionManagementService reopened =
                reopenedService();

        assertTrue(reopened.getAllQuestions()
                .stream()
                .anyMatch(q ->
                        q.getId().equals("SQL-ADMIN-002")));
    }

    @Test
    void administratorEditIsSavedInDatabase()
            throws IOException {

        login();

        service.addQuestion(question(
                "SQL-EDIT-001",
                "Original question text",
                QuestionDifficulty.HARD));

        service.updateQuestion(question(
                "SQL-EDIT-001",
                "Updated question text",
                QuestionDifficulty.HARD));

        Question saved = database.load()
                .stream()
                .filter(q ->
                        q.getId().equals("SQL-EDIT-001"))
                .findFirst()
                .orElseThrow();

        assertEquals(
                "Updated question text",
                saved.getText());
    }

    @Test
    void administratorDeleteIsSavedInDatabase()
            throws IOException {

        login();

        service.addQuestion(question(
                "SQL-DELETE-001",
                "Temporary question",
                QuestionDifficulty.EASY));

        service.deleteQuestion("SQL-DELETE-001");

        assertEquals(30, database.load().size());

        assertFalse(database.load().stream()
                .anyMatch(q ->
                        q.getId().equals("SQL-DELETE-001")));
    }

    @Test
    void unauthenticatedUserCannotAddQuestion()
            throws IOException {

        assertFalse(authentication.isAuthenticated());

        assertThrows(SecurityException.class,
                () -> service.addQuestion(question(
                        "UNAUTHORIZED-001",
                        "Unauthorized question",
                        QuestionDifficulty.EASY)));

        assertEquals(30, database.load().size());
    }

    @Test
    void unauthenticatedUserCannotEditQuestion()
            throws IOException {

        String existingId =
                database.load().get(0).getId();

        assertThrows(SecurityException.class,
                () -> service.updateQuestion(question(
                        existingId,
                        "Unauthorized update",
                        QuestionDifficulty.EASY)));

        assertEquals(30, database.load().size());
    }

    @Test
    void unauthenticatedUserCannotDeleteQuestion()
            throws IOException {

        String existingId =
                database.load().get(0).getId();

        assertThrows(SecurityException.class,
                () -> service.deleteQuestion(existingId));

        assertEquals(30, database.load().size());
    }

    @Test
    void duplicateQuestionIdIsRejected()
            throws IOException {

        login();

        String existingId =
                database.load().get(0).getId();

        assertThrows(IllegalArgumentException.class,
                () -> service.addQuestion(question(
                        existingId,
                        "Duplicate question",
                        QuestionDifficulty.HARD)));

        assertEquals(30, database.load().size());
    }

    @Test
    void cannotDeleteBelowThirtyQuestions()
            throws IOException {

        login();

        String existingId =
                database.load().get(0).getId();

        assertThrows(IllegalStateException.class,
                () -> service.deleteQuestion(existingId));

        assertEquals(30, database.load().size());
    }
}
