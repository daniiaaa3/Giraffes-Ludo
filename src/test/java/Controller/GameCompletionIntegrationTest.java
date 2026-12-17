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
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Model.GameDifficulty;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.StepsDice;
import Model.SurpriseEventSelector;
import Model.UltraBoostDiceCreator;
import View.GameplayView;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * US-09 / FR-8.4 in the real gameplay controller: the game-over handler is
 * told exactly once, only after the last move has been animated and
 * resolved, and also when the game ends through Nay's direct-to-finish
 * surprise.
 *
 * Iteration: 3
 */
class GameCompletionIntegrationTest {

    private static final PlayerEntry A =
            new PlayerEntry("Marwa", PlayerColor.RED);
    private static final PlayerEntry B =
            new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry C =
            new PlayerEntry("Nay", PlayerColor.GREEN);

    private record Fixture(GameState game, GameplayView view,
                           GameplayController controller, Stage stage,
                           List<GameResult> results,
                           List<Boolean> animatingWhenReported,
                           AtomicInteger callCount) { }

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

    // ---------- the handler is told once, after the last move ----------

    @Test
    void theGameOverHandlerRunsOnceAfterTheFinalMoveHasBeenAnimated()
            throws Exception {
        Fixture f = onFx(() -> fixture(GameDifficulty.EASY, 2, null));
        try {
            Piece last = onFx(() -> almostFinished(f.game(), A, 2));
            onFx(() -> f.game().recordRoll(A, 2));

            select(f, last);
            assertTrue(onFx(() -> f.view().isAnimating()),
                    "the final move is animated like every other move");
            assertEquals(0, f.callCount().get(),
                    "no results while the piece is still moving");
            awaitResults(f, 1);
            Thread.sleep(400);      // a second call would show up here

            assertEquals(1, f.callCount().get());
            GameResult result = f.results().get(0);
            assertEquals(List.of(A, B), result.ranking());
            assertEquals(GameDifficulty.EASY, result.difficulty());
            assertFalse(f.animatingWhenReported().get(0),
                    "results must wait for the final animation");
            assertTrue(onFx(() -> f.game().isGameOver()));
            assertTrue(onFx(() -> f.view().getRollButton().isDisabled()));
            assertEquals(result, onFx(() ->
                    f.game().getResult().orElseThrow()));
        } finally {
            close(f);
        }
    }

    @Test
    void noRollOrMoveIsPossibleAfterTheGameEnds() throws Exception {
        Fixture f = onFx(() -> fixture(GameDifficulty.EASY, 2, null));
        try {
            Piece last = onFx(() -> almostFinished(f.game(), A, 2));
            Piece blue = onFx(() -> f.game().getPieces(B).get(0));
            onFx(() -> f.game().recordRoll(A, 2));
            select(f, last);
            awaitResults(f, 1);

            onFx(() -> {
                f.view().getRollButton().fire();    // ignored by the model
                return null;
            });
            Thread.sleep(300);

            assertTrue(onFx(() -> f.game().isGameOver()));
            assertFalse(onFx(() -> f.game().isAwaitingRoll()));
            assertTrue(onFx(() -> f.game().getSelectablePieces()
                    .isEmpty()));
            assertTrue(onFx(() -> blue.isInCastle()));
            assertEquals(1, f.callCount().get());
        } finally {
            close(f);
        }
    }

    @Test
    void threePlayersTheHandlerWaitsForTheSecondFinisher()
            throws Exception {
        Fixture f = onFx(() -> fixture(GameDifficulty.EASY, 3, null));
        try {
            Piece a = onFx(() -> almostFinished(f.game(), A, 2));
            Piece b = onFx(() -> almostFinished(f.game(), B, 2));
            onFx(() -> f.game().recordRoll(A, 2));

            select(f, a);
            awaitTurn(f, B);

            assertEquals(0, f.callCount().get(), "one finisher of three");
            assertEquals(List.of(A), onFx(() -> f.game().getRanking()));
            assertFalse(onFx(() -> f.game().isGameOver()));

            onFx(() -> f.game().recordRoll(B, 2));
            select(f, b);
            awaitResults(f, 1);

            assertEquals(List.of(A, B, C),
                    f.results().get(0).ranking());
            assertEquals(1, f.callCount().get());
        } finally {
            close(f);
        }
    }

    @Test
    void aFinishedPlayerIsSkippedByTheRunningController() throws Exception {
        Fixture f = onFx(() -> fixture(GameDifficulty.EASY, 3, null));
        try {
            Piece a = onFx(() -> almostFinished(f.game(), A, 6));
            onFx(() -> f.game().recordRoll(A, 6));   // a six: normally a bonus

            select(f, a);
            awaitTurn(f, B);

            assertTrue(onFx(() -> f.game().hasFinished(A)));
            assertEquals(B, onFx(() -> f.game().getActivePlayer()));
            assertFalse(onFx(() -> f.view().getRollButton().isDisabled()));
            assertEquals(0, f.callCount().get());
        } finally {
            close(f);
        }
    }

    // ---------- Nay's direct-to-finish surprise ends the game ----------

    @Test
    void theDirectToFinishSurpriseCanEndTheGameAndShowTheResults()
            throws Exception {
        Fixture f = onFx(() -> fixture(GameDifficulty.MEDIUM, 2,
                new SurpriseEventSelector(fixedRandom(0))));
        try {
            PlayerEntry active = onFx(() -> f.game().getActivePlayer());
            PlayerEntry other = active.equals(A) ? B : A;
            Piece piece = onFx(() -> {
                var path = f.game().getBoardTopology()
                        .getPlayerPath(active.color());
                setField(f.game().getBoardTopology(), "surpriseSquares",
                        Set.of(path.get(12)));
                setField(f.game().getBoardTopology(), "questionSquares",
                        Map.of());
                for (int i = 1; i < 4; i++) {
                    placeAt(f.game(), f.game().getPieces(active).get(i),
                            f.game().getFinishSteps(active.color()));
                }
                Piece p = f.game().getPieces(active).get(0);
                placeAt(f.game(), p, 10);
                f.game().recordAdvancedRoll(active, 2, 2);  // lands on 12
                return p;
            });

            select(f, piece);
            confirmDialog(f, "directly to the finish");
            awaitResults(f, 1);

            assertTrue(onFx(() -> piece.isFinished()));
            assertEquals(List.of(active, other),
                    f.results().get(0).ranking());
            assertEquals(GameDifficulty.MEDIUM,
                    f.results().get(0).difficulty());
            assertEquals(1, f.callCount().get());
            assertFalse(f.animatingWhenReported().get(0));
        } finally {
            close(f);
        }
    }

    // ---------- helpers ----------

    private static Fixture fixture(GameDifficulty level, int players,
                                   SurpriseEventSelector selector)
            throws Exception {
        List<PlayerEntry> list = List.of(A, B, C).subList(0, players);
        GameState game = GameState.forDifficulty(list, fixedRandom(0), level);
        GameplayView view = new GameplayView(game);
        GameplayController controller = selector == null
                ? new GameplayController(view, game, new StepsDice())
                : new GameplayController(view, game,
                        new StepsDice(fixedRandom(1)), null, selector,
                        new UltraBoostDiceCreator(fixedRandom(3)));
        List<GameResult> results = new ArrayList<>();
        List<Boolean> animating = new ArrayList<>();
        AtomicInteger calls = new AtomicInteger();
        controller.setOnGameOver(result -> {
            calls.incrementAndGet();
            results.add(result);
            animating.add(view.isAnimating());
        });
        Stage stage = new Stage();
        stage.setScene(new Scene(view.getRoot(), 1280, 720));
        stage.show();
        return new Fixture(game, view, controller, stage, results,
                animating, calls);
    }

    private static Piece almostFinished(GameState g, PlayerEntry p, int away)
            throws Exception {
        int finish = g.getFinishSteps(p.color());
        for (int i = 0; i < 3; i++) {
            placeAt(g, g.getPieces(p).get(i), finish);
        }
        Piece last = g.getPieces(p).get(3);
        placeAt(g, last, finish - away);
        return last;
    }

    private static void select(Fixture f, Piece piece) throws Exception {
        onFx(() -> {
            Method method = GameplayController.class.getDeclaredMethod(
                    "handlePieceSelection", Piece.class);
            method.setAccessible(true);
            method.invoke(f.controller(), piece);
            return null;
        });
    }

    private static void awaitResults(Fixture f, int calls) throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < end) {
            if (f.callCount().get() >= calls) {
                return;
            }
            Thread.sleep(40);
        }
        fail("The game-over handler was not called");
    }

    private static void awaitTurn(Fixture f, PlayerEntry next)
            throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (System.nanoTime() < end) {
            boolean ready = onFx(() -> f.game().isAwaitingRoll()
                    && next.equals(f.game().getActivePlayer())
                    && !f.view().isAnimating()
                    && !f.view().getRollButton().isDisabled());
            if (ready) {
                return;
            }
            Thread.sleep(40);
        }
        fail("Gameplay did not hand the turn to " + next.name());
    }

    private static void confirmDialog(Fixture f, String text)
            throws Exception {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < end) {
            boolean confirmed = onFx(() -> {
                Window window = findDialog(f, text);
                if (window == null) {
                    return false;
                }

                Button button = window.getScene().getRoot().lookupAll(".button")
                        .stream()
                        .filter(n -> n instanceof Button b
                                && "Continue".equals(b.getText()))
                        .map(n -> (Button) n).findFirst().orElseThrow();

                // Wait for the animated surprise reveal to enable Continue.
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
        fail("Surprise dialog did not open or enable Continue: " + text);
    }

    private static Window findDialog(Fixture f, String text) {
        for (Window window : new ArrayList<>(Window.getWindows())) {
            if (!(window instanceof Stage dialog)
                    || dialog.getOwner() != f.stage()
                    || !window.isShowing() || window.getScene() == null) {
                continue;
            }
            boolean matches = window.getScene().getRoot()
                    .lookupAll(".label").stream()
                    .filter(n -> n instanceof Label)
                    .map(n -> ((Label) n).getText())
                    .anyMatch(t -> t != null && t.contains(text));
            if (matches) {
                return window;
            }
        }
        return null;
    }

    private static void close(Fixture f) throws Exception {
        onFx(() -> {
            for (Window window : new ArrayList<>(Window.getWindows())) {
                if (window instanceof Stage s && s.getOwner() == f.stage()) {
                    window.hide();
                }
            }
            f.stage().close();
            return null;
        });
    }

    private static void placeAt(GameState game, Piece piece, int progress)
            throws Exception {
        Method method = GameState.class.getDeclaredMethod(
                "placeAt", Piece.class, int.class);
        method.setAccessible(true);
        method.invoke(game, piece, progress);
    }

    private static void setField(Object object, String name, Object value)
            throws Exception {
        Field field = object.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(object, value);
    }

    private static Random fixedRandom(int value) {
        return new Random() {
            @Override
            public int nextInt(int bound) {
                return value;
            }
        };
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        if (Platform.isFxApplicationThread()) {
            return work.call();
        }
        CompletableFuture<T> result = new CompletableFuture<>();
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
