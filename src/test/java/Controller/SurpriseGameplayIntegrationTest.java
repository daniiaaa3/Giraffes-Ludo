
package Controller;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Model.GameBoardTopology;
import Model.GameDifficulty;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.StepsDice;
import Model.SurpriseEventSelector;
import Model.UltraBoostDiceCreator;
import Model.TurnRollRules.Outcome;

import View.GameplayView;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * Integration tests for surprise events and chained
 * question-surprise effects.
 *
 * SRS: FR-3.6, FR-3.7, FR-6.9, FR-6.10
 * Iteration: 3
 */
class SurpriseGameplayIntegrationTest {

    private record Fixture(
            GameState game,
            GameplayView view,
            GameplayController controller,
            PlayerEntry active,
            PlayerEntry opponent,
            Piece piece,
            Piece target,
            Stage stage,
            int targetPosition) {
    }

    @BeforeAll
    static void startJavaFx() throws Exception {

        CountDownLatch started = new CountDownLatch(1);

        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException alreadyStarted) {
            started.countDown();
        }

        assertTrue(started.await(10, TimeUnit.SECONDS));

        onFx(() -> {
            Platform.setImplicitExit(false);
            return null;
        });
    }

    // ------------------------------------------------
    // Test 1: Direct to finish
    // ------------------------------------------------

    @Test
    void directFinishEventCompletesPiece() throws Exception {

        Fixture f = onFx(() -> createFixture(0));

        try {

            startLanding(f);

            confirmDialog(f, "directly to the finish");

            awaitTurnCompletion(f);

            assertTrue(onFx(() -> f.piece().isFinished()));

            assertEquals(
                    f.game().getFinishSteps(f.active().color()),
                    onFx(() -> f.piece().getProgress()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 2: Return to castle
    // ------------------------------------------------

    @Test
    void returnToCastleEventResetsPiece() throws Exception {

        Fixture f = onFx(() -> createFixture(20));

        try {

            startLanding(f);

            confirmDialog(f, "returns to its castle");

            awaitTurnCompletion(f);

            assertTrue(onFx(() -> f.piece().isInCastle()));

            assertEquals(
                    Piece.CASTLE_PROGRESS,
                    onFx(() -> f.piece().getProgress()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 3: Move three steps backward
    // ------------------------------------------------

    @Test
    void backwardThreeEventMovesPiece() throws Exception {

        Fixture f = onFx(() -> createFixture(30));

        try {

            startLanding(f);

            confirmDialog(f, "three steps backward");

            awaitTurnCompletion(f);

            assertEquals(
                    9,
                    onFx(() -> f.piece().getProgress()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 4: Skip next turn
    // ------------------------------------------------

    @Test
    void skipEventSchedulesNextTurnPenalty() throws Exception {

        Fixture f = onFx(() -> createFixture(60));

        try {

            startLanding(f);

            confirmDialog(f, "lose your next turn");

            awaitTurnCompletion(f);

            assertTrue(onFx(() ->
                    f.game().mustSkipNextTurn(f.active())));

            assertEquals(
                    12,
                    onFx(() -> f.piece().getProgress()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 5: Move opponent backward
    // ------------------------------------------------

    @Test
    void opponentSelectionAndDiceAnimationMoveTarget()
            throws Exception {

        Fixture f = onFx(() -> createFixture(10));

        try {

            startLanding(f);

            confirmDialog(f, "Choose an opponent");

            selectOption(f, "Choose opponent");

            selectOption(f, "Choose piece");

            confirmDialog(f, "Steps: 5");

            awaitTurnCompletion(f);

            assertEquals(
                    f.targetPosition() - 3,
                    onFx(() -> f.target().getProgress()));

            assertEquals(
                    12,
                    onFx(() -> f.piece().getProgress()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 6: Immediate UltraBoost surprise roll
    // ------------------------------------------------

    @Test
    void ultraBoostSurpriseAllowsImmediateExtraMovement()
            throws Exception {

        Fixture f = onFx(() -> createFixture(90));

        try {

            onFx(() -> {

                placePiece(
                        f.game(),
                        f.target(),
                        Piece.CASTLE_PROGRESS);

                return null;
            });

            startLanding(f);

            confirmDialog(
                    f, "immediate Steps + UltraBoost");

            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(15);

            while (System.nanoTime() < deadline
                    && !onFx(() ->
                            f.game().isAwaitingMove())) {

                Thread.sleep(60);
            }

            assertTrue(onFx(() ->
                    f.game().isAwaitingMove()));

            assertEquals(
                    f.active(),
                    onFx(() -> f.game().getActivePlayer()));

            assertEquals(
                    5,
                    onFx(() -> f.game().getPendingRoll()));

            assertEquals(
                    4,
                    onFx(() ->
                            f.game().getPendingSpecialDie()));

            assertEquals(
                    0,
                    onFx(() ->
                            f.game().getConsecutiveSixes()));

            startLanding(f);

            awaitTurnCompletion(f);

            // 12 + 5 * (4 - 1) = 27

            assertEquals(
                    27,
                    onFx(() -> f.piece().getProgress()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 7: Surprise -> Question
    // ------------------------------------------------

    @Test
    void surpriseMovementTriggersQuestion()
            throws Exception {

        Fixture f = onFx(() -> createFixture(30));

        try {

            onFx(() -> {

                placePiece(
                        f.game(),
                        f.target(),
                        Piece.CASTLE_PROGRESS);

                var topology =
                        f.game().getBoardTopology();

                var path = topology.getPlayerPath(
                        f.active().color());

                setField(
                        topology,
                        "questionSquares",
                        Map.of(
                                path.get(9),
                                GameDifficulty.EASY));

                return null;
            });

            startLanding(f);

            confirmDialog(f, "three steps backward");

            Window question =
                    awaitDialog(f, "#question-card");

            assertEquals(
                    9,
                    onFx(() -> f.piece().getProgress()));

            assertEquals(
                    f.active(),
                    onFx(() -> f.game().getActivePlayer()));

            answerFirstQuestion(f, question);

            awaitTurnCompletion(f);

            assertEquals(
                    1,
                    Math.abs(onFx(() ->
                            f.piece().getProgress()) - 9));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test 8: Question -> Surprise
    // ------------------------------------------------

    @Test
    void questionMovementTriggersSurprise()
            throws Exception {

        Fixture f = onFx(() -> createFixture(20));

        try {

            onFx(() -> {

                placePiece(
                        f.game(),
                        f.target(),
                        Piece.CASTLE_PROGRESS);

                var topology =
                        f.game().getBoardTopology();

                var path = topology.getPlayerPath(
                        f.active().color());

                setField(
                        topology,
                        "questionSquares",
                        Map.of(
                                path.get(12),
                                GameDifficulty.MEDIUM));

                setField(
                        topology,
                        "surpriseSquares",
                        Set.of(
                                path.get(10),
                                path.get(14)));

                return null;
            });

            startLanding(f);

            Window question =
                    awaitDialog(f, "#question-card");

            answerFirstQuestion(f, question);

            awaitDialog(f, "returns to its castle");

            assertEquals(
                    2,
                    Math.abs(onFx(() ->
                            f.piece().getProgress()) - 12));

            assertEquals(
                    f.active(),
                    onFx(() -> f.game().getActivePlayer()));

            confirmDialog(f, "returns to its castle");

            awaitTurnCompletion(f);

            assertTrue(onFx(() ->
                    f.piece().isInCastle()));

        } finally {
            closeFixture(f);
        }
    }

    // ------------------------------------------------
    // Test fixture
    // ------------------------------------------------

    private static Fixture createFixture(int randomValue)
            throws Exception {

        PlayerEntry red =
                new PlayerEntry("Nay", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Yara", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        PlayerEntry active = game.getActivePlayer();

        PlayerEntry opponent = game.getPlayers().stream()
                .filter(p -> !p.equals(active))
                .findFirst()
                .orElseThrow();

        Piece piece =
                game.getPieces(active).get(0);

        Piece target =
                game.getPieces(opponent).get(0);

        GameBoardTopology topology =
                game.getBoardTopology();

        var activePath = topology.getPlayerPath(
                active.color());

        var opponentPath = topology.getPlayerPath(
                opponent.color());

        // Controlled special squares for testing only.

        setField(
                topology,
                "surpriseSquares",
                Set.of(activePath.get(12)));

        setField(
                topology,
                "questionSquares",
                Map.of());

        placePiece(game, piece, 10);

        int targetPosition = java.util.stream.IntStream
                .rangeClosed(10, 20)

                .filter(i -> !opponentPath.get(i)
                        .equals(activePath.get(12)))

                .filter(i -> !opponentPath.get(i)
                        .equals(activePath.get(9)))

                .filter(i -> !opponentPath.get(i - 3)
                        .equals(activePath.get(12)))

                .findFirst()
                .orElseThrow();

        placePiece(game, target, targetPosition);

        assertEquals(
                Outcome.MOVE_REQUIRED,
                game.recordAdvancedRoll(active, 2, 2));

        GameplayView view = new GameplayView(game);

        // Steps die always returns 5.
        StepsDice dice =
                new StepsDice(fixedRandom(4));

        SurpriseEventSelector selector =
                new SurpriseEventSelector(
                        fixedRandom(randomValue));

        // UltraBoost die always returns 4.
        GameplayController controller =
                new GameplayController(
                        view,
                        game,
                        dice,
                        null,
                        selector,
                        new UltraBoostDiceCreator(
                                fixedRandom(3)));

        Stage stage = new Stage();

        stage.setScene(
                new Scene(view.getRoot(), 1280, 720));

        stage.show();

        return new Fixture(
                game,
                view,
                controller,
                active,
                opponent,
                piece,
                target,
                stage,
                targetPosition);
    }

    // ------------------------------------------------
    // Helper methods
    // ------------------------------------------------

    private static Random fixedRandom(int value) {

        return new Random() {

            @Override
            public int nextInt(int bound) {
                return value;
            }
        };
    }

    private static void setField(
            Object object,
            String name,
            Object value) throws Exception {

        Field field = object.getClass()
                .getDeclaredField(name);

        field.setAccessible(true);
        field.set(object, value);
    }

    private static void placePiece(
            GameState game,
            Piece piece,
            int progress) throws Exception {

        Method method = GameState.class
                .getDeclaredMethod(
                        "placeAt",
                        Piece.class,
                        int.class);

        method.setAccessible(true);

        method.invoke(game, piece, progress);
    }

    private static void startLanding(Fixture f)
            throws Exception {

        onFx(() -> {

            Method method =
                    GameplayController.class
                            .getDeclaredMethod(
                                    "handlePieceSelection",
                                    Piece.class);

            method.setAccessible(true);

            method.invoke(
                    f.controller(),
                    f.piece());

            return null;
        });
    }

    private static Window findDialog(
            Fixture f,
            String expectedText) {

        for (Window window :
                new ArrayList<>(Window.getWindows())) {

            if (!(window instanceof Stage dialogStage)
                    || dialogStage.getOwner() != f.stage()
                    || !window.isShowing()
                    || window.getScene() == null) {

                continue;
            }

            // Animated question cards expose a stable ID. Text-based
            // lookup is still used for surprise messages and choice dialogs.
            if (expectedText.startsWith("#")) {
                if (window.getScene().getRoot().lookup(expectedText) != null) {
                    return window;
                }
                continue;
            }

            boolean matches = window.getScene()
                    .getRoot()
                    .lookupAll(".label")
                    .stream()
                    .filter(node -> node instanceof Label)
                    .map(node -> (Label) node)
                    .anyMatch(label ->
                            label.getText() != null
                            && label.getText()
                                    .contains(expectedText));

            if (matches) {
                return window;
            }
        }

        return null;
    }

    private static Window awaitDialog(
            Fixture f,
            String text) throws Exception {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(15);

        while (System.nanoTime() < deadline) {

            Window window = onFx(
                    () -> findDialog(f, text));

            if (window != null) {
                return window;
            }

            Thread.sleep(60);
        }

        throw new AssertionError(
                "Expected dialog was not opened: " + text);
    }

    private static Button continueButton(Window window) {

        return window.getScene()
                .getRoot()
                .lookupAll(".button")
                .stream()
                .filter(node -> node instanceof Button)
                .map(node -> (Button) node)
                .filter(button ->
                        "Continue".equals(button.getText()))
                .findFirst()
                .orElseThrow();
    }

    private static void confirmDialog(
            Fixture f,
            String text) throws Exception {

        Window window = awaitDialog(f, text);

        // The new animated surprise card disables Continue until its
        // reveal completes. A fire() on a disabled button is ignored.
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            boolean confirmed = onFx(() -> {
                assertTrue(window.isShowing());
                assertTrue(f.view().getRollButton().isDisabled());
                assertEquals(f.active(), f.game().getActivePlayer());

                Button button = continueButton(window);
                if (button.isDisabled()) {
                    return false;
                }
                button.fire();
                return true;
            });

            if (confirmed) {
                return;
            }
            Thread.sleep(60);
        }

        fail("Continue was not enabled after the surprise reveal: " + text);
    }

    private static void selectOption(
            Fixture f,
            String text) throws Exception {

        Window window = awaitDialog(f, text);

        onFx(() -> {

            ComboBox<?> combo = (ComboBox<?>) window
                    .getScene()
                    .getRoot()
                    .lookup(".combo-box");

            assertNotNull(combo);

            assertEquals(1, combo.getItems().size());

            Button button = continueButton(window);

            assertTrue(button.isDisabled());

            combo.getSelectionModel().selectFirst();

            assertFalse(button.isDisabled());

            button.fire();

            return null;
        });
    }

    private static void answerFirstQuestion(
            Fixture f,
            Window window) throws Exception {

        onFx(() -> {

            assertTrue(
                    f.view().getRollButton().isDisabled());

            Button answer = window.getScene()
                    .getRoot()
                    .lookupAll(".button")
                    .stream()
                    .filter(node -> node instanceof Button)
                    .map(node -> (Button) node)
                    .filter(button ->
                            button.getText() != null
                            && button.getText()
                                    .startsWith("A."))
                    .findFirst()
                    .orElseThrow();

            answer.fire();

            Button next = continueButton(window);

            assertFalse(next.isDisabled());

            next.fire();

            return null;
        });
    }

    private static void awaitTurnCompletion(Fixture f)
            throws Exception {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(15);

        while (System.nanoTime() < deadline) {

            boolean finished = onFx(() ->
                    f.game().isAwaitingRoll()
                    && !f.view().getRollButton()
                            .isDisabled());

            if (finished) {

                assertEquals(
                        f.opponent(),
                        onFx(() ->
                                f.game().getActivePlayer()));

                return;
            }

            Thread.sleep(60);
        }

        fail("Gameplay did not resume after surprise event");
    }

    private static void closeFixture(Fixture f)
            throws Exception {

        onFx(() -> {

            setField(
                    f.game().getBoardTopology(),
                    "surpriseSquares",
                    Set.of());

            setField(
                    f.game().getBoardTopology(),
                    "questionSquares",
                    Map.of());

            for (Window window :
                    new ArrayList<>(Window.getWindows())) {

                if (window instanceof Stage stage
                        && stage.getOwner() == f.stage()) {

                    window.hide();
                }
            }

            f.stage().close();

            return null;
        });
    }

    private static <T> T onFx(Callable<T> work)
            throws Exception {

        if (Platform.isFxApplicationThread()) {
            return work.call();
        }

        CompletableFuture<T> result =
                new CompletableFuture<>();

        Platform.runLater(() -> {

            try {

                result.complete(work.call());

            } catch (Throwable error) {

                result.completeExceptionally(error);
            }
        });

        return result.get(20, TimeUnit.SECONDS);
    }
}
