
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class QuestionManagementServiceTest {

    private AdminAuthenticationService auth;
    private QuestionManagementService service;

    @BeforeEach
    void setUp() {
        auth = new AdminAuthenticationService();
        service = new QuestionManagementService(
                auth, new QuestionRepository());
    }

    private Question newQuestion(String id) {
        return new Question(
                id,
                "What does MVC stand for?",
                QuestionDifficulty.EASY,
                List.of(
                        "Model View Controller",
                        "Main View Class",
                        "Multiple Version Control",
                        "Model Value Component"),
                0,
                "Software Engineering"
        );
    }

    @Test
    void initialQuestionBankContainsThirtyQuestions() {
        auth.login("admin", "Giraffes");

        assertEquals(30, service.size());
    }

    @Test
    void unauthenticatedUsersCannotViewQuestions() {
        assertThrows(SecurityException.class,
                () -> service.getAllQuestions());
    }

    @Test
    void unauthenticatedUsersCannotAddQuestions() {
        assertThrows(SecurityException.class,
                () -> service.addQuestion(
                        newQuestion("NEW-001")));
    }

    @Test
    void unauthenticatedUsersCannotDeleteQuestions() {
        assertThrows(SecurityException.class,
                () -> service.deleteQuestion("Q001"));
    }

    @Test
    void authenticatedAdminCanAddQuestion() {
        auth.login("admin", "Giraffes");

        service.addQuestion(newQuestion("NEW-001"));

        assertEquals(31, service.size());
    }

    @Test
    void duplicateQuestionIdsAreRejected() {
        auth.login("admin", "Giraffes");

        service.addQuestion(newQuestion("NEW-001"));

        assertThrows(IllegalArgumentException.class,
                () -> service.addQuestion(
                        newQuestion("NEW-001")));
    }

    @Test
    void cannotDeleteWhenOnlyThirtyQuestionsRemain() {
        auth.login("admin", "Giraffes");

        String existingId =
                service.getAllQuestions().get(0).getId();

        assertThrows(IllegalStateException.class,
                () -> service.deleteQuestion(existingId));

        assertEquals(30, service.size());
    }

    @Test
    void canDeleteWhenThirtyOneQuestionsExist() {
        auth.login("admin", "Giraffes");

        service.addQuestion(newQuestion("NEW-001"));
        assertEquals(31, service.size());

        service.deleteQuestion("NEW-001");

        assertEquals(30, service.size());
    }

    @Test
    void authenticatedAdminCanUpdateQuestion() {
        auth.login("admin", "Giraffes");

        service.addQuestion(newQuestion("NEW-001"));

        Question updated = new Question(
                "NEW-001",
                "What is unit testing?",
                QuestionDifficulty.EASY,
                List.of(
                        "Testing individual components",
                        "Testing only the interface",
                        "Testing without code",
                        "Testing the whole network"),
                0,
                "Software Testing"
        );

        service.updateQuestion(updated);

        Question saved = service.getAllQuestions()
                .stream()
                .filter(q -> q.getId().equals("NEW-001"))
                .findFirst()
                .orElseThrow();

        assertEquals("What is unit testing?",
                saved.getText());

        assertEquals(31, service.size());
    }

    @Test
    void logoutPreventsFurtherChanges() {
        auth.login("admin", "Giraffes");
        auth.logout();

        assertThrows(SecurityException.class,
                () -> service.addQuestion(
                        newQuestion("NEW-002")));
    }

    @Test
    void questionListCannotBeModifiedDirectly() {
        auth.login("admin", "Giraffes");

        List<Question> questions =
                service.getAllQuestions();

        assertThrows(UnsupportedOperationException.class,
                () -> questions.clear());

        assertEquals(30, service.size());
    }
}
