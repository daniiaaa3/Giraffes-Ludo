package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Marwa's two Iteration 3 questions, and the delivery of new packaged
 * questions to a database that is already installed.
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

    /**
     * A database as an earlier version of the game would have left it:
     * every packaged question except the two new ones, and no record of
     * what was offered.
     */
    private List<Question> installOldDatabase() throws IOException {
        Path other = Files.createDirectories(tempDir.resolve("fresh"));
        List<Question> packaged = QuestionDatabaseInitializer
                .initializeForApplication(other.resolve("q.db"),
                        other.resolve("q.properties"))
                .load();
        List<Question> old = packaged.stream()
                .filter(q -> !q.getId().startsWith("MAR-ITER3-"))
                .collect(Collectors.toCollection(ArrayList::new));
        new QuestionDatabaseStorage(databasePath()).save(old);
        return old;
    }

    private static Question question(String id, String text,
                                     QuestionDifficulty level) {
        return new Question(id, text, level,
                List.of("first option", "second option",
                        "third option", "fourth option"),
                0, "test");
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

    // ---------- delivery to an installed database ----------

    @Test
    void anInstalledDatabaseReceivesTheNewQuestionsAndLosesNothing()
            throws IOException {
        List<Question> old = installOldDatabase();
        QuestionDatabaseStorage installed =
                new QuestionDatabaseStorage(databasePath());

        // what the administrator did on this computer
        List<Question> edited = new ArrayList<>(old);
        Question original = byId(edited, "Q05");
        Question changed = new Question("Q05", "Edited by the administrator?",
                original.getDifficulty(), original.getAnswers(),
                original.getCorrectAnswerIndex(), original.getSource());
        edited.set(edited.indexOf(original), changed);
        edited.remove(byId(edited, "Q10"));
        Question own = question("LOCAL-1", "A question written locally?",
                QuestionDifficulty.EASY);
        edited.add(own);
        installed.save(edited);

        List<Question> after = start().load();

        assertEquals(edited.size() + 2, after.size());
        assertNotNull(byId(after, LEHMAN_ID));
        assertNotNull(byId(after, STUBS_ID));
        for (Question kept : edited) {
            Question now = byId(after, kept.getId());
            assertNotNull(now, kept.getId() + " must survive");
            assertEquals(kept.getText(), now.getText());
            assertEquals(kept.getAnswers(), now.getAnswers());
            assertEquals(kept.getCorrectAnswerIndex(),
                    now.getCorrectAnswerIndex());
        }
        assertEquals("Edited by the administrator?",
                byId(after, "Q05").getText());
        assertNull(byId(after, "Q10"), "a deleted question stays deleted");
        // existing questions keep their order; new ones come last
        List<String> order = after.stream().map(Question::getId).toList();
        assertEquals(edited.stream().map(Question::getId).toList(),
                order.subList(0, edited.size()));
    }

    @Test
    void startingAgainDoesNotAddAnythingElse() throws IOException {
        installOldDatabase();

        int first = start().load().size();
        int second = start().load().size();
        int third = start().load().size();

        assertEquals(first, second);
        assertEquals(first, third);
        assertEquals(1, start().load().stream()
                .filter(q -> q.getId().equals(LEHMAN_ID)).count());
    }

    @Test
    void aDeletedNewQuestionIsNotAddedBack() throws IOException {
        installOldDatabase();
        QuestionDatabaseStorage database = start();
        List<Question> withoutLehman = database.load().stream()
                .filter(q -> !q.getId().equals(LEHMAN_ID)).toList();
        database.save(withoutLehman);

        List<Question> after = start().load();

        assertNull(byId(after, LEHMAN_ID));
        assertNotNull(byId(after, STUBS_ID));
        assertEquals(withoutLehman.size(), after.size());
    }

    @Test
    void aFreshInstallationAlsoRemembersWhatTheAdministratorDeleted()
            throws IOException {
        QuestionDatabaseStorage database = start();
        List<Question> withoutStubs = database.load().stream()
                .filter(q -> !q.getId().equals(STUBS_ID)).toList();
        database.save(withoutStubs);

        List<Question> after = start().load();

        assertNull(byId(after, STUBS_ID));
        assertEquals(withoutStubs.size(), after.size());
    }

    @Test
    void anExistingIdOrTextIsNeverDuplicatedOrOverwritten()
            throws IOException {
        List<Question> old = installOldDatabase();
        List<Question> local = new ArrayList<>(old);
        local.add(question(LEHMAN_ID, "A different local question?",
                QuestionDifficulty.EASY));
        local.add(question("LOCAL-2", "  During bottom-up integration "
                + "testing, a lower-level MODULE is ready, but the "
                + "higher-level module that normally calls it has not "
                + "been implemented yet. What should the testing team "
                + "use?  ", QuestionDifficulty.HARD));
        new QuestionDatabaseStorage(databasePath()).save(local);

        List<Question> after = start().load();

        assertEquals(local.size(), after.size(), "nothing was added");
        assertEquals("A different local question?",
                byId(after, LEHMAN_ID).getText());
        assertNull(byId(after, STUBS_ID),
                "its text already exists under another id");
        Set<String> texts = after.stream()
                .map(q -> q.getText().trim().replaceAll("\\s+", " ")
                        .toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        assertEquals(after.size(), texts.size());
    }

    @Test
    void administratorCredentialsAndGameHistoryAreNotTouched()
            throws IOException {
        installOldDatabase();
        Path credentials = tempDir.resolve("admin-credentials.properties");
        Path history = tempDir.resolve("game-history.csv");
        Files.writeString(credentials,
                "username=admin\nsalt=abc\nhash=def\niterations=210000\n");
        Files.writeString(history,
                "gameID,difficulty\r\n1,easy\r\n2,hard\r\n");
        byte[] credentialBytes = Files.readAllBytes(credentials);
        byte[] historyBytes = Files.readAllBytes(history);

        start();
        start();

        assertArrayEquals(credentialBytes, Files.readAllBytes(credentials));
        assertArrayEquals(historyBytes, Files.readAllBytes(history));
    }

    @Test
    void theOriginalPackagedQuestionsAreNeverAddedBack() throws IOException {
        List<Question> old = installOldDatabase();
        List<Question> fewer = old.stream()
                .filter(q -> !q.getId().equals("Q01")
                        && !q.getId().equals("DAN-ITER3-02")).toList();
        new QuestionDatabaseStorage(databasePath()).save(fewer);

        List<Question> after = start().load();

        assertNull(byId(after, "Q01"));
        assertNull(byId(after, "DAN-ITER3-02"));
        assertEquals(fewer.size() + 2, after.size());
    }

    // ---------- in the game ----------

    @Test
    void bothNewQuestionsCanBeDrawnDuringGameplay() throws IOException {
        installOldDatabase();
        QuestionRepository repository = new QuestionRepository(start());
        QuestionEngine engine =
                new QuestionEngine(repository, new Random(2026));

        boolean sawLehman = false;
        boolean sawStubs = false;
        for (int i = 0; i < 4000 && !(sawLehman && sawStubs); i++) {
            Question hard = engine.selectQuestion(QuestionDifficulty.HARD);
            Question medium = engine.selectQuestion(QuestionDifficulty.MEDIUM);
            sawLehman |= hard.getId().equals(LEHMAN_ID);
            sawStubs |= medium.getId().equals(STUBS_ID);
        }

        assertTrue(sawLehman, "the HARD question never appeared");
        assertTrue(sawStubs, "the MEDIUM question never appeared");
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
