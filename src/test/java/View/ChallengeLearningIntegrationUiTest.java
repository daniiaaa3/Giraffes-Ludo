package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.LearningRepository;
import Model.LearningRepository.LearningAttempt;
import Model.Piece;
import Model.Question;
import Model.QuestionDatabaseInitializer;
import Model.QuestionDifficulty;
import Model.QuestionRepository;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Interactions between Dania's learning bonuses and Marwa's Challenge Mode,
 * through the real application: a challenge quiz answer is one educational
 * answer (recorded once, for the challenger) and one challenge event, while
 * the Learning Lab and Training Academy never touch the match history.
 */
public class ChallengeLearningIntegrationUiTest {

    private static Path homeRoot;
    private String previousHome;
    private Path home;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-integration-ui-");
    }

    @AfterAll
    static void cleanHome() {
        try (var walk = Files.walk(homeRoot)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
        } catch (java.io.IOException | RuntimeException ignored) {
            // Extracted JavaFX libraries may stay locked on Windows.
        }
    }

    @BeforeEach
    void isolateData() throws Exception {
        previousHome = System.getProperty("user.home");
        home = Files.createTempDirectory(homeRoot, "home-");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void restore() throws Exception {
        FxSupport.closeAllWindows();
        System.setProperty("user.home", previousHome);
    }

    private Path data() {
        return home.resolve(".giraffes-ludo");
    }

    private static Object field(LudoApplication app, String name)
            throws Exception {
        Field f = LudoApplication.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(app);
    }

    private static Window questionDialog(Stage main) {
        for (Window w : new ArrayList<>(Window.getWindows())) {
            if (w != main && w.isShowing() && w.getScene() != null
                    && w.getScene().getRoot()
                            .lookup("#question-card-text") != null) {
                return w;
            }
        }
        return null;
    }

    private static void answer(Stage main, List<Question> bank, boolean right)
            throws Exception {
        FxSupport.waitUntil("question dialog",
                () -> questionDialog(main) != null, 15_000);
        Window dialog = FxSupport.fx(() -> questionDialog(main));
        String text = FxSupport.fx(() -> ((Label) dialog.getScene().getRoot()
                .lookup("#question-card-text")).getText());
        Question q = bank.stream().filter(x -> x.getText().equals(text))
                .findFirst().orElseThrow();
        int index = right ? q.getCorrectAnswerIndex()
                : (q.getCorrectAnswerIndex() + 1) % q.getAnswers().size();
        String prefix = (char) ('A' + index) + ".";
        FxSupport.waitUntil("answer buttons", () -> dialog.getScene().getRoot()
                .lookupAll(".button").stream().anyMatch(n -> n instanceof Button b
                        && b.getText() != null && b.getText().startsWith(prefix)
                        && !b.isDisable()), 5000);
        FxSupport.fx(() -> {
            for (Node n : dialog.getScene().getRoot().lookupAll(".button")) {
                if (n instanceof Button b && b.getText() != null
                        && b.getText().startsWith(prefix)) {
                    b.fire();
                    break;
                }
            }
        });
        FxSupport.waitUntil("continue enabled", () -> dialog.getScene().getRoot()
                .lookupAll(".button").stream().anyMatch(n -> n instanceof Button b
                        && "Continue".equals(b.getText()) && !b.isDisable()), 5000);
        FxSupport.fx(() -> {
            for (Node n : dialog.getScene().getRoot().lookupAll(".button")) {
                if (n instanceof Button b && "Continue".equals(b.getText())) {
                    b.fire();
                }
            }
        });
        FxSupport.waitUntil("dialog closed", () -> !dialog.isShowing(), 10_000);
    }

    @Test
    void aChallengeAnswerIsRecordedOnceForTheChallengerAndCountedByTheChallenge()
            throws Exception {
        Stage[] stageHolder = new Stage[1];
        LudoApplication app = new LudoApplication();
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            app.start(stage);
            stageHolder[0] = stage;
        });
        Stage stage = stageHolder[0];
        Scene scene = stage.getScene();

        FxSupport.click(scene.getRoot(), "Challenge Mode");
        FxSupport.settle(scene);
        FxSupport.fx(() -> ((Button) scene.getRoot()
                .lookup("#start-quiz-master")).fire());
        FxSupport.settle(scene);

        GameState state = (GameState) field(app, "activeGameState");
        GameplayController controller =
                (GameplayController) field(app, "activeController");
        PlayerEntry me = state.getPlayers().get(0);
        Piece piece = state.getPieces(me).get(0);
        List<Question> bank = new QuestionRepository(
                QuestionDatabaseInitializer.initializeForApplication(
                        data().resolve("questions.db"),
                        data().resolve("questions.properties")))
                .getAllQuestions();
        assertEquals(40, bank.size(), "the original 40 questions are intact");

        Method ask = GameplayController.class.getDeclaredMethod(
                "resolveQuestion", Piece.class, PlayerEntry.class,
                QuestionDifficulty.class);
        ask.setAccessible(true);
        Platform.runLater(() -> {
            try {
                ask.invoke(controller, piece, me, QuestionDifficulty.MEDIUM);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        answer(stage, bank, true);

        LearningRepository learning =
                new LearningRepository(data().resolve("learning.db"));
        FxSupport.waitUntil("answer recorded", () -> {
            try {
                return !learning.loadForPlayer(me.name()).isEmpty();
            } catch (java.io.IOException e) {
                return false;
            }
        }, 5000);
        List<LearningAttempt> attempts = learning.loadForPlayer(me.name());
        assertEquals(1, attempts.size(), "exactly one educational record");
        assertTrue(attempts.get(0).correct());
        assertEquals(LearningAttempt.Origin.GAME, attempts.get(0).origin());
        assertEquals(List.of(me.name()), learning.playerNames(),
                "the stand-in Rival never gets a learning profile");

        // The same answer reached the challenge exactly once.
        assertEquals("1 / 3", FxSupport.fx(() -> ((Label) scene.getRoot()
                .lookup("#challenge-progress-count-0")).getText()));

        // Challenge matches never create match history.
        assertFalse(Files.exists(data().resolve("game-history.csv")),
                "a challenge is not a completed match");
    }

    @Test
    void theLearningLabAndAcademyStayIndependentOfMatchHistory()
            throws Exception {
        Stage[] stageHolder = new Stage[1];
        LudoApplication app = new LudoApplication();
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            app.start(stage);
            stageHolder[0] = stage;
        });
        Scene scene = stageHolder[0].getScene();

        // Every bonus of both developers is reachable from one main menu.
        for (String id : List.of("new-game-button", "continue-game-button",
                "challenge-mode-button", "game-history-button",
                "question-management-button", "settings-button",
                "how-to-play-button", "learning-lab-button")) {
            assertNotNull(FxSupport.fx(() -> scene.getRoot().lookup("#" + id)),
                    id + " is on the main menu");
        }

        FxSupport.fx(() -> ((Button) scene.getRoot()
                .lookup("#learning-lab-button")).fire());
        FxSupport.settle(scene);
        assertFalse(FxSupport.fx(() -> scene.getRoot()
                .lookup("#learning-lab-button") != null),
                "the Learning Lab replaced the menu");
        assertFalse(Files.exists(data().resolve("game-history.csv")),
                "opening the Learning Lab creates no match history");
        assertTrue(Files.exists(data().resolve("questions.db")),
                "the shared question bank was prepared, not replaced");
    }
}
