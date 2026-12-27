package View;

import Controller.LearningLabController;
import Controller.StudyPlannerController;
import Model.GameTheme;
import Model.LearningRepository;
import Model.Question;
import Model.QuestionDifficulty;
import Model.StudyPlanSettings;
import Model.StudySettingsRepository;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** JavaFX workflows using fixed dates and isolated temporary learning storage. */
class StudyPlannerUiTest {
    @BeforeAll
    static void startToolkit() throws Exception {
        FxSupport.init();
    }

    @AfterEach
    void closeWindows() throws Exception {
        FxSupport.closeAllWindows();
    }

    @TempDir Path temp;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC);

    private static Question question(String id, String prompt, QuestionDifficulty level) {
        return new Question(id, prompt, level, List.of("First", "Second", "Third", "Fourth"),
                2, "Lecture notes");
    }

    private List<Question> bank() {
        return List.of(question("a", "Layered architecture", QuestionDifficulty.EASY),
                question("b", "Regression testing", QuestionDifficulty.MEDIUM),
                question("c", "Configuration management", QuestionDifficulty.HARD));
    }

    private record Fixture(Scene scene, LearningRepository history, StudySettingsRepository preferences) {}

    private Fixture open(List<Question> bank) {
        LearningRepository history = new LearningRepository(temp.resolve("learning.db"));
        StudySettingsRepository preferences = history.studySettings();
        Scene scene = new Scene(new StackPane(), 1280, 720);
        StudyPlannerController controller = new StudyPlannerController("Dania", bank, history, preferences,
                GameTheme.CLASSIC_PASTEL, CLOCK, new Random(4), scene::setRoot,
                () -> scene.setRoot(new StackPane()));
        controller.open();
        settle(scene);
        return new Fixture(scene, history, preferences);
    }

    private static void settle(Scene scene) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
    }

    private static <T extends Node> T node(Scene scene, String id, Class<T> type) {
        settle(scene);
        return type.cast(FxSupport.find(scene.getRoot(), candidate -> id.equals(candidate.getId()))
                .stream().findFirst().orElseThrow(() -> new AssertionError("Missing control " + id)));
    }

    private static void click(Scene scene, String id) {
        Button button = node(scene, id, Button.class);
        assertFalse(button.isDisabled(), "Button must be enabled: " + id);
        button.fire();
        settle(scene);
    }

    private static boolean hasLabel(Scene scene, String phrase) {
        settle(scene);
        return !FxSupport.find(scene.getRoot(), candidate -> candidate instanceof Label label
                && label.getText().contains(phrase)).isEmpty();
    }

    @Test
    void learningLabOpensStudyPlannerAndReturnsToSameNickname() throws Exception {
        FxSupport.fx(() -> {
            LearningRepository repository = new LearningRepository(temp.resolve("learning.db"));
            LearningLabView lab = new LearningLabView();
            new LearningLabController(lab, repository, bank(), () -> {});
            Scene scene = new Scene(lab.getRoot(), 1280, 720);
            settle(scene);
            TextField name = (TextField) FxSupport.find(scene.getRoot(), n -> n instanceof TextField)
                    .stream().findFirst().orElseThrow();
            name.setText("Dania");
            FxSupport.button(scene.getRoot(), "Choose practice").fire();
            settle(scene);
            click(scene, "learning-study-planner");
            assertTrue(hasLabel(scene, "Gigi’s Study Planner"));
            click(scene, "study-back");
            assertSame(lab.getRoot(), scene.getRoot());
            assertTrue(hasLabel(scene, "Dania"));
            assertNotNull(node(scene, "learning-study-planner", Button.class));
            return null;
        });
    }

    @Test
    void studySessionUpdatesSharedHistoryAndDailyProgressWithoutDuplicateAnswers() throws Exception {
        FxSupport.fx(() -> {
            Fixture fixture = open(bank());
            Scene scene = fixture.scene();
            assertTrue(node(scene, "study-start-review", Button.class).isDisabled());
            click(scene, "study-start-daily");
            Button correct = node(scene, "study-answer-2", Button.class);
            correct.fire();
            correct.fire(); // old button events must not record a second attempt
            assertTrue(hasLabel(scene, "That’s correct"));
            assertTrue(node(scene, "study-answer-2", Button.class).isDisabled());
            assertEquals(1, fixture.history().loadForPlayer("Dania").size());
            assertTrue(fixture.history().loadForPlayer("Dania").get(0).correct());
            click(scene, "study-next-question");
            click(scene, "study-answer-0");
            assertTrue(hasLabel(scene, "Not quite"));
            click(scene, "study-next-question");
            click(scene, "study-answer-2");
            click(scene, "study-next-question");
            assertTrue(hasLabel(scene, "Study session results"));
            assertEquals(3, fixture.history().loadForPlayer("Dania").size());
            click(scene, "study-return-plan");
            assertTrue(node(scene, "study-goal-progress", Label.class).getText().contains("3 / 5"));
            assertFalse(node(scene, "study-start-review", Button.class).isDisabled());
            assertTrue(node(scene, "study-start-daily", Button.class).isDisabled(),
                    "The missed question has already counted toward today's goal");
            assertTrue(fixture.history().loadForPlayer("other").isEmpty());
            return null;
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void goalEditorPersistsAndSessionUsesUpdatedLimit() throws Exception {
        FxSupport.fx(() -> {
            Fixture fixture = open(bank());
            Scene scene = fixture.scene();
            Spinner<Integer> goal = node(scene, "study-daily-goal", Spinner.class);
            Spinner<Integer> limit = node(scene, "study-session-limit", Spinner.class);
            goal.getValueFactory().setValue(2);
            limit.getValueFactory().setValue(1);
            click(scene, "study-save-target");
            assertEquals(new StudyPlanSettings(2, 1), fixture.preferences().load("Dania"));
            assertTrue(node(scene, "study-start-daily", Button.class).getText().contains("(1)"));
            click(scene, "study-start-daily");
            assertTrue(hasLabel(scene, "Question 1 of 1"));
            click(scene, "study-answer-2");
            click(scene, "study-next-question");
            click(scene, "study-return-plan");
            assertTrue(node(scene, "study-goal-progress", Label.class).getText().contains("1 / 2"));
            assertEquals(1, node(scene, "study-session-limit", Spinner.class).getValue());
            return null;
        });
    }

    @Test
    @SuppressWarnings("unchecked")
    void filtersAndPaginationMatchCurrentQuestionBankAndHandleEmptyResults() throws Exception {
        FxSupport.fx(() -> {
            List<Question> bank = new ArrayList<>();
            for (int i = 0; i < 13; i++) {
                bank.add(question(String.format("q%02d", i), "Topic " + i,
                        i == 12 ? QuestionDifficulty.HARD : QuestionDifficulty.EASY));
            }
            Fixture fixture = open(bank);
            Scene scene = fixture.scene();
            assertTrue(hasLabel(scene, "13 matching questions"));
            click(scene, "study-next-page");
            assertTrue(hasLabel(scene, "Page 2 of 3"));
            click(scene, "study-next-page");
            assertTrue(hasLabel(scene, "Page 3 of 3"));
            assertTrue(node(scene, "study-next-page", Button.class).isDisabled());
            ComboBox<String> difficulty = node(scene, "study-level-filter", ComboBox.class);
            difficulty.setValue("HARD");
            assertTrue(hasLabel(scene, "1 matching questions"));
            assertTrue(hasLabel(scene, "Page 1 of 1"));
            TextField search = node(scene, "study-search", TextField.class);
            search.setText("nothing matches");
            assertTrue(hasLabel(scene, "No questions match these filters"));
            assertTrue(node(scene, "study-export", Button.class).isDisabled());
            search.clear();
            assertFalse(node(scene, "study-export", Button.class).isDisabled());
            ComboBox<String> status = node(scene, "study-status-filter", ComboBox.class);
            status.setValue("Due today");
            assertTrue(hasLabel(scene, "0 matching questions"));
            return null;
        });
    }

    @Test
    void corruptedPreferencesDisableEditingWithoutLosingLearningHistory() throws Exception {
        FxSupport.fx(() -> {
            Path historyPath = temp.resolve("learning.db");
            LearningRepository repository = new LearningRepository(historyPath);
            Path broken = temp.resolve("learning.db.study-settings.db");
            Files.writeString(broken, "not a database");
            Fixture fixture = open(bank());
            assertTrue(hasLabel(fixture.scene(), "Study preferences are unavailable"));
            assertTrue(node(fixture.scene(), "study-save-target", Button.class).isDisabled());
            assertFalse(node(fixture.scene(), "study-start-daily", Button.class).isDisabled());
            assertEquals("not a database", Files.readString(broken));
            assertTrue(repository.loadForPlayer("Dania").isEmpty());
            return null;
        });
    }

    @Test
    void leavingAnUnansweredSessionDoesNotWriteAnAttempt() throws Exception {
        FxSupport.fx(() -> {
            Fixture fixture = open(bank());
            click(fixture.scene(), "study-start-new");
            click(fixture.scene(), "study-exit-practice");
            assertTrue(fixture.history().loadForPlayer("Dania").isEmpty());
            assertTrue(node(fixture.scene(), "study-goal-progress", Label.class).getText().contains("0 / 5"));
            return null;
        });
    }
}
