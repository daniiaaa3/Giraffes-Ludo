package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Marwa's two Iteration 3 questions in the packaged question bank.
 *
 * Every test works in a temporary folder and never touches the real
 * saved questions, administrator credentials or game history.
 */
class QuestionBankUpdateTest {

    private static final String LEHMAN_ID = "MAR-ITER3-01";
    private static final String STUBS_ID = "MAR-ITER3-02";

    @TempDir
    Path tempDir;

    private Path databasePath() {
        return tempDir.resolve("questions.db");
    }

    private Path legacyPath() {
        return tempDir.resolve("questions.properties");
    }

    private QuestionDatabaseStorage start() throws IOException {
        return QuestionDatabaseInitializer.initializeForApplication(
                databasePath(), legacyPath());
    }

    private static Question byId(List<Question> all, String id) {
        return all.stream().filter(q -> q.getId().equals(id))
                .findFirst().orElse(null);
    }



    // ---------- the two questions ----------

    @Test
    void theLehmanQuestionIsInThePackagedBankExactly() throws IOException {
        Question q = byId(start().load(), LEHMAN_ID);

        assertNotNull(q);
        assertEquals(QuestionDifficulty.HARD, q.getDifficulty());
        assertEquals("During several software releases, a team "
                + "continuously adds new features, but the system becomes "
                + "increasingly difficult to understand and maintain. "
                + "Which statement best reflects Lehman's Law of "
                + "Increasing Complexity?", q.getText());
        assertEquals(List.of(
                "Software complexity always decreases when new features "
                        + "are added",
                "Software complexity tends to increase unless effort is "
                        + "invested in reducing it",
                "Complexity increases only when the operating system "
                        + "changes",
                "Software evolution has no effect on internal "
                        + "complexity"), q.getAnswers());
        assertEquals(1, q.getCorrectAnswerIndex());
        assertEquals("Lecture 08 — Software Evolution", q.getSource());
    }

    @Test
    void theStubsAndDriversQuestionIsInThePackagedBankExactly()
            throws IOException {
        Question q = byId(start().load(), STUBS_ID);

        assertNotNull(q);
        assertEquals(QuestionDifficulty.MEDIUM, q.getDifficulty());
        assertEquals("During bottom-up integration testing, a lower-level "
                + "module is ready, but the higher-level module that "
                + "normally calls it has not been implemented yet. What "
                + "should the testing team use?", q.getText());
        assertEquals(List.of(
                "A stub that replaces the lower-level module",
                "A regression report instead of executing the module",
                "A driver that simulates the higher-level calling module",
                "Static code inspection without running any tests"),
                q.getAnswers());
        assertEquals(2, q.getCorrectAnswerIndex());
        assertTrue(q.isCorrect(2));
        assertFalse(q.isCorrect(0));
        assertEquals("Practice 5 — JUnit, Stubs and Drivers",
                q.getSource());
    }

    @Test
    void thePackagedBankHasOnlyUniqueIdsAndTexts() throws IOException {
        List<Question> all = start().load();

        Set<String> ids = new HashSet<>();
        Set<String> texts = new HashSet<>();
        for (Question q : all) {
            assertTrue(ids.add(q.getId()), "duplicate id " + q.getId());
            assertTrue(texts.add(q.getText().trim().replaceAll("\\s+", " ")
                    .toLowerCase(Locale.ROOT)),
                    "duplicate text " + q.getId());
        }
        assertTrue(all.size() >= 35, "33 earlier questions plus two");
        for (QuestionDifficulty level : QuestionDifficulty.values()) {
            assertTrue(all.stream().anyMatch(q -> q.getDifficulty() == level));
        }
    }









    @Test
    void theNewQuestionsAreCheckedLikeEveryOtherQuestion()
            throws IOException {
        QuestionRepository repository = new QuestionRepository(start());
        Question lehman = repository.getQuestionsByDifficulty(
                QuestionDifficulty.HARD).stream()
                .filter(q -> q.getId().equals(LEHMAN_ID)).findFirst()
                .orElseThrow();
        Question stubs = repository.getQuestionsByDifficulty(
                QuestionDifficulty.MEDIUM).stream()
                .filter(q -> q.getId().equals(STUBS_ID)).findFirst()
                .orElseThrow();

        assertTrue(lehman.isCorrect(1));
        assertFalse(lehman.isCorrect(0));
        assertFalse(lehman.isCorrect(2));
        assertFalse(lehman.isCorrect(3));
        assertTrue(stubs.isCorrect(2));
        assertFalse(stubs.isCorrect(0));
        assertFalse(stubs.isCorrect(1));
        assertFalse(stubs.isCorrect(3));
    }
}
