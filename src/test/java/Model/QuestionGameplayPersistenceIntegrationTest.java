
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Verifies integration between administrator-managed
 * question storage and the gameplay question engine.
 *
 * Iteration 3 - US-11
 */
class QuestionGameplayPersistenceIntegrationTest {

    @TempDir
    Path tempDir;

    private AdminAuthenticationService authentication;
    private QuestionBankStorage storage;
    private QuestionManagementService management;

    @BeforeEach
    void setUp() {

        authentication = new AdminAuthenticationService();

        storage = new QuestionBankStorage(
                tempDir.resolve("questions.properties"));

        management = new QuestionManagementService(
                authentication,
                new QuestionRepository(),
                storage);

        assertTrue(
                authentication.login("admin", "Giraffes"));
    }

    private Question createQuestion(
            String id,
            String text,
            QuestionDifficulty difficulty) {

        return new Question(
                id,
                text,
                difficulty,
                List.of(
                        "Model View Controller",
                        "Main View Class",
                        "Multiple Version Control",
                        "Model Value Component"),
                0,
                "Software Engineering");
    }

    private QuestionRepository gameplayRepository() {
        return new QuestionRepository(storage);
    }

    @Test
    void gameplayUsesOriginalQuestionsWithoutSavedFile() {

        assertFalse(storage.exists());

        QuestionRepository repository =
                gameplayRepository();

        assertEquals(30, repository.size());

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            assertFalse(repository
                    .getQuestionsByDifficulty(difficulty)
                    .isEmpty());
        }
    }

    @Test
    void administratorAddedQuestionAppearsInGameplay() {

        management.addQuestion(createQuestion(
                "NEW-001",
                "What does MVC stand for?",
                QuestionDifficulty.EASY));

        QuestionRepository repository =
                gameplayRepository();

        assertEquals(31, repository.size());

        assertTrue(repository.getAllQuestions()
                .stream()
                .anyMatch(q ->
                        q.getId().equals("NEW-001")));
    }

    @Test
    void administratorEditedQuestionAppearsInGameplay() {

        management.addQuestion(createQuestion(
                "NEW-001",
                "Original question",
                QuestionDifficulty.EASY));

        management.updateQuestion(createQuestion(
                "NEW-001",
                "Updated question",
                QuestionDifficulty.EASY));

        QuestionRepository repository =
                gameplayRepository();

        Question loaded = repository.getAllQuestions()
                .stream()
                .filter(q -> q.getId().equals("NEW-001"))
                .findFirst()
                .orElseThrow();

        assertEquals("Updated question", loaded.getText());
    }

    @Test
    void administratorDeletedQuestionIsAbsentFromGameplay() {

        management.addQuestion(createQuestion(
                "NEW-001",
                "Temporary question",
                QuestionDifficulty.EASY));

        management.deleteQuestion("NEW-001");

        QuestionRepository repository =
                gameplayRepository();

        assertEquals(30, repository.size());

        assertFalse(repository.getAllQuestions()
                .stream()
                .anyMatch(q ->
                        q.getId().equals("NEW-001")));
    }

    @Test
    void gameplayDifficultyFilteringIncludesNewQuestion() {

        management.addQuestion(createQuestion(
                "NEW-HARD",
                "A new hard question",
                QuestionDifficulty.HARD));

        QuestionRepository repository =
                gameplayRepository();

        assertEquals(11,
                repository.getQuestionsByDifficulty(
                        QuestionDifficulty.HARD).size());

        assertTrue(repository
                .getQuestionsByDifficulty(
                        QuestionDifficulty.HARD)
                .stream()
                .anyMatch(q ->
                        q.getId().equals("NEW-HARD")));
    }

    @Test
    void questionEngineCanSelectAdministratorQuestion() {

        management.addQuestion(createQuestion(
                "NEW-001",
                "Administrator-created question",
                QuestionDifficulty.EASY));

        QuestionRepository repository =
                gameplayRepository();

        // Deterministically select the last question
        // from the requested difficulty.
        Random selectLast = new Random() {
            private static final long serialVersionUID = 1L;

            @Override
            public int nextInt(int bound) {
                return bound - 1;
            }
        };

        QuestionEngine engine =
                new QuestionEngine(repository, selectLast);

        Question selected =
                engine.selectQuestion(QuestionDifficulty.EASY);

        assertEquals("NEW-001", selected.getId());
        assertEquals(
                "Administrator-created question",
                selected.getText());
    }

    @Test
    void gameplayCanReadQuestionsWithoutAdminLogin() {

        management.addQuestion(createQuestion(
                "NEW-001",
                "Saved question",
                QuestionDifficulty.EASY));

        authentication.logout();

        // Gameplay reading must not require administrator access.
        QuestionRepository repository =
                gameplayRepository();

        assertEquals(31, repository.size());

        assertThrows(SecurityException.class,
                () -> management.getAllQuestions());
    }

    @Test
    void originalPackagedBankIsNotModified() {

        management.addQuestion(createQuestion(
                "NEW-001",
                "Persistent question",
                QuestionDifficulty.EASY));

        assertEquals(31, gameplayRepository().size());

        // The original CSV remains the fallback baseline.
        QuestionRepository original =
                new QuestionRepository();

        assertEquals(30, original.size());

        assertFalse(original.getAllQuestions()
                .stream()
                .anyMatch(q ->
                        q.getId().equals("NEW-001")));
    }
}
