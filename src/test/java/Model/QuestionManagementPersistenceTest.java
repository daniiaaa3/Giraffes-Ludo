
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestionManagementPersistenceTest {

    @TempDir
    Path tempDir;

    private AdminAuthenticationService auth;
    private QuestionRepository repository;
    private QuestionBankStorage storage;
    private QuestionManagementService service;

    @BeforeEach
    void setUp() {
        auth = new AdminAuthenticationService();
        repository = new QuestionRepository();
        storage = new QuestionBankStorage(
                tempDir.resolve("questions.properties"));

        service = new QuestionManagementService(
                auth, repository, storage);

        assertTrue(auth.login("admin", "Giraffes"));
    }

    private Question newQuestion(String id, String text) {
        return new Question(
                id,
                text,
                QuestionDifficulty.EASY,
                List.of(
                        "Answer A",
                        "Answer B",
                        "Answer C",
                        "Answer D"),
                0,
                "Software Engineering"
        );
    }

    private QuestionManagementService reopenService() {
        return new QuestionManagementService(
                auth, repository, storage);
    }

    @Test
    void addingQuestionSavesItToDisk() {
        service.addQuestion(
                newQuestion("NEW-001", "What is MVC?"));

        assertTrue(storage.exists());
        assertEquals(31, reopenService().size());
    }

    @Test
    void editedQuestionSurvivesReload() {
        service.addQuestion(
                newQuestion("NEW-001", "Original text"));

        service.updateQuestion(
                newQuestion("NEW-001", "Updated text"));

        Question saved = reopenService()
                .getAllQuestions()
                .stream()
                .filter(q -> q.getId().equals("NEW-001"))
                .findFirst()
                .orElseThrow();

        assertEquals("Updated text", saved.getText());
    }

    @Test
    void deletedQuestionStaysDeletedAfterReload() {
        service.addQuestion(
                newQuestion("NEW-001", "Temporary question"));

        service.deleteQuestion("NEW-001");

        QuestionManagementService reopened =
                reopenService();

        assertEquals(30, reopened.size());

        assertFalse(reopened.getAllQuestions()
                .stream()
                .anyMatch(q -> q.getId().equals("NEW-001")));
    }

    @Test
    void cannotDeleteBelowThirtyAfterReload() {
        service.addQuestion(
                newQuestion("NEW-001", "Temporary question"));

        service.deleteQuestion("NEW-001");

        QuestionManagementService reopened =
                reopenService();

        String existingId = reopened
                .getAllQuestions().get(0).getId();

        assertThrows(IllegalStateException.class,
                () -> reopened.deleteQuestion(existingId));

        assertEquals(30, reopenService().size());
    }

    @Test
    void unauthorizedChangeDoesNotModifySavedData() {
        service.addQuestion(
                newQuestion("NEW-001", "Saved question"));

        auth.logout();

        assertThrows(SecurityException.class,
                () -> service.deleteQuestion("NEW-001"));

        assertTrue(auth.login("admin", "Giraffes"));

        assertEquals(31, reopenService().size());
    }

    @Test
    void invalidUpdateDoesNotChangeSavedBank() {
        service.addQuestion(
                newQuestion("NEW-001", "Original text"));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateQuestion(
                        newQuestion("UNKNOWN", "Invalid update")));

        Question saved = reopenService()
                .getAllQuestions()
                .stream()
                .filter(q -> q.getId().equals("NEW-001"))
                .findFirst()
                .orElseThrow();

        assertEquals("Original text", saved.getText());
    }
}
