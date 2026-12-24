package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.Question;
import Model.QuestionDatabaseInitializer;
import Model.QuestionDifficulty;
import Model.QuestionRepository;
import Model.TurnTimerOption;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

/** Correct and wrong answer reactions through the real question dialog. */
public class ExpressiveQuestionUiTest {

    private static Path homeRoot;
    private String previousHome;
    private Path home;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-timer-ui-");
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
    void isolate() throws Exception {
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

    private void saveDefaultTimer(TurnTimerOption option) throws Exception {
        Files.createDirectories(data());
        Files.writeString(data().resolve("settings.properties"),
                "settings.version=1\nturn.timer=" + option.name() + "\n");
    }

    private static final class Running {
        final LudoApplication app = new LudoApplication();
        Stage stage;
        Scene scene;
    }

    private static Running launch() throws Exception {
        Running r = new Running();
        FxSupport.fx(() -> {
            r.stage = new Stage();
            r.app.start(r.stage);
            r.scene = r.stage.getScene();
        });
        return r;
    }

    private static Object field(Running r, String name) throws Exception {
        Field f = LudoApplication.class.getDeclaredField(name);
        f.setAccessible(true);
        return FxSupport.fx(() -> f.get(r.app));
    }

    private static GameState state(Running r) throws Exception {
        return (GameState) field(r, "activeGameState");
    }

    private static GameplayController controller(Running r) throws Exception {
        return (GameplayController) field(r, "activeController");
    }

    private static PieceReactionManager manager(Running r) throws Exception {
        return FxSupport.fx(() -> {
            Node b = FxSupport.find(r.scene.getRoot(),
                    n -> n instanceof EasyBoardView
                            || n instanceof AdvancedBoardView).get(0);
            return b instanceof EasyBoardView e ? e.getPieceReactions()
                    : ((AdvancedBoardView) b).getPieceReactions();
        });
    }

    private void askAndAnswer(boolean right) throws Exception {
        Running r = launch();
        FxSupport.click(r.scene.getRoot(), "Challenge Mode");
        FxSupport.settle(r.scene);
        FxSupport.fx(() -> ((Button) r.scene.getRoot()
                .lookup("#start-quiz-master")).fire());
        FxSupport.settle(r.scene);
        GameState state = state(r);
        GameplayController c = controller(r);
        PlayerEntry me = state.getActivePlayer();
        Piece piece = state.getPieces(me).get(0);
        // The piece stands on the board, as it would after landing on a question square.
        FxSupport.fx(() -> {
            try {
                Method moveTo = Piece.class.getDeclaredMethod("moveTo",
                        int.class, Piece.State.class);
                moveTo.setAccessible(true);
                moveTo.invoke(piece, 6, Piece.State.TRACK);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        List<Question> bank = new QuestionRepository(
                QuestionDatabaseInitializer.initializeForApplication(
                        data().resolve("questions.db"),
                        data().resolve("questions.properties")))
                .getAllQuestions();
        Method ask = GameplayController.class.getDeclaredMethod(
                "resolveQuestion", Piece.class, PlayerEntry.class,
                QuestionDifficulty.class);
        ask.setAccessible(true);
        Platform.runLater(() -> {
            try {
                ask.invoke(c, piece, me, QuestionDifficulty.MEDIUM);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        PieceReactionManager manager = manager(r);
        FxSupport.waitUntil("question dialog", () ->
                ChallengeLearningIntegrationUiTest
                        .questionDialog(r.stage) != null, 15_000);
        assertEquals(0, manager.history().size(), "no reaction before answering");
        ChallengeLearningIntegrationUiTest.answer(r.stage, bank, right);
        PieceReaction expected = right ? PieceReaction.CORRECT_ANSWER
                : PieceReaction.WRONG_ANSWER;
        FxSupport.waitUntil("reaction after the real answer", () ->
                manager.playedCount(expected) == 1, 8000);
        assertEquals(List.of(expected), manager.history(),
                "exactly one reaction, the right one");
        // The piece may be hopping because of the answer; once it is back
        // on the board it wears a face again.
        FxSupport.waitUntil("piece drawn again", () -> manager.faceOf(piece) != null, 8000);
    }

    @Test
    void aCorrectAnswerInTheRealQuestionDialogMakesThePieceCelebrate()
            throws Exception {
        askAndAnswer(true);
    }

    @Test
    void aWrongAnswerInTheRealQuestionDialogMakesThePieceDisappointed()
            throws Exception {
        askAndAnswer(false);
    }
}
