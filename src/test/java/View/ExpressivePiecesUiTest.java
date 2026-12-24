package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameEventListener;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.MoveResult;
import Model.Piece;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Circle;

/**
 * Expressive Ludo pieces on real boards: faces on every piece, the seven
 * reactions started by real game events, and the guarantee that faces never
 * change what a click or a move does.
 */
public class ExpressivePiecesUiTest {

    private static final PlayerEntry RED = new PlayerEntry("Red", PlayerColor.RED);
    private static final PlayerEntry GREEN = new PlayerEntry("Green", PlayerColor.GREEN);
    private double previousSpeed;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    @AfterEach
    void close() throws Exception {
        Motion.setSpeed(previousSpeed == 0 ? 1.0 : previousSpeed);
        FxSupport.closeAllWindows();
    }

    private static void place(Piece piece, int progress) throws Exception {
        Method moveTo = Piece.class.getDeclaredMethod("moveTo", int.class, Piece.State.class);
        moveTo.setAccessible(true);
        moveTo.invoke(piece, progress, Piece.State.TRACK);
    }

    /** Reads a value on the FX thread inside a waitUntil condition. */
    private static boolean fxb(java.util.concurrent.Callable<Boolean> read) {
        try {
            return FxSupport.fx(read);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private record Board(GameState state, GameplayView view, Scene scene) { }

    private Board open(GameDifficulty difficulty, int width, int height)
            throws Exception {
        previousSpeed = Motion.speed();
        GameState state = GameState.forDifficulty(List.of(RED, GREEN),
                new Random(17), difficulty);
        GameplayView view = FxSupport.fx(() -> new GameplayView(state));
        Scene scene = FxSupport.fx(() -> {
            view.updateBoard(state);
            Scene s = new Scene(view.getRoot(), width, height);
            s.getStylesheets().add(ExpressivePiecesUiTest.class
                    .getResource("/styles/game.css").toExternalForm());
            return s;
        });
        FxSupport.settle(scene);
        return new Board(state, view, scene);
    }

    private static PieceFace faceNodeOnLayer(Scene scene) {
        for (Node n : FxSupport.find(scene.getRoot(), x -> x instanceof PieceFace)) {
            if (n.getParent() instanceof Pane p && !(p instanceof GridPane)) {
                return (PieceFace) n;
            }
        }
        return null;
    }

    // ------------------------------------------------------------ faces

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void everyPieceWearsAMouseTransparentFace(GameDifficulty difficulty)
            throws Exception {
        Board b = open(difficulty, 1280, 720);
        FxSupport.fx(() -> {
            for (PlayerEntry p : List.of(RED, GREEN)) {
                for (Piece piece : b.state().getPieces(p)) {
                    PieceFace face = b.view().getPieceReactions().faceOf(piece);
                    assertNotNull(face, piece + " has a face");
                    assertTrue(face.isMouseTransparent(),
                            "the face never takes clicks");
                    assertEquals(PieceExpression.NEUTRAL, face.getExpression());
                    // The original circle is still directly inside the piece group.
                    assertTrue(face.getParent() instanceof GridPane);
                }
            }
        });
    }

    @Test
    void allExpressionsDrawWithoutErrorsAtBothPieceSizes() throws Exception {
        FxSupport.fx(() -> {
            for (double radius : new double[] {5, 6, 11, 17}) {
                PieceFace face = new PieceFace(radius);
                for (PieceExpression e : PieceExpression.values()) {
                    face.setExpression(e);
                    assertEquals(e, face.getExpression());
                }
                assertEquals(radius >= 8, face.hasMouth(),
                        "crowded pieces keep eyes only");
            }
        });
    }

    @Test
    void aFaceNeverBlocksSelectingAPiece() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        Piece piece = b.state().getPieces(RED).get(0);
        java.util.concurrent.atomic.AtomicReference<Piece> picked =
                new java.util.concurrent.atomic.AtomicReference<>();
        FxSupport.fx(() -> {
            b.view().setOnPieceSelected(picked::set);
            b.view().setSelectablePieces(List.of(piece));
            b.view().updateBoard(b.state());
        });
        FxSupport.fx(() -> {
            PieceFace face = b.view().getPieceReactions().faceOf(piece);
            Circle body = null;
            for (Node n : FxSupport.find(b.scene().getRoot(), x -> x instanceof Circle c
                    && javafx.scene.paint.Color.GOLD.equals(c.getStroke()))) {
                body = (Circle) n;
            }
            assertNotNull(body, "the legal piece is highlighted");
            assertTrue(face.isMouseTransparent());
            body.getOnMouseClicked().handle(new javafx.scene.input.MouseEvent(
                    javafx.scene.input.MouseEvent.MOUSE_CLICKED, 5, 5, 5, 5,
                    javafx.scene.input.MouseButton.PRIMARY, 1, false, false,
                    false, false, true, false, false, true, false, false, null));
        });
        assertSame(piece, picked.get());
    }

    // -------------------------------------------------------- reactions

    @Test
    void rollingASixMakesTheOwnersPiecesHappyAndBounce() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        GameEventListener listener = manager.listenerFor(b.state());
        FxSupport.fx(() -> {
            listener.onDiceRolled(RED, 3);
            assertEquals(0, manager.playedCount(PieceReaction.HAPPY_DICE_SIX),
                    "only a six triggers it");
            listener.onDiceRolled(RED, 6);
        });
        assertEquals(4, manager.playedCount(PieceReaction.HAPPY_DICE_SIX));
        FxSupport.fx(() -> {
            Piece piece = b.state().getPieces(RED).get(0);
            assertEquals(PieceExpression.EXCITED,
                    manager.faceOf(piece).getExpression());
            assertEquals(PieceExpression.NEUTRAL, manager.faceOf(
                    b.state().getPieces(GREEN).get(0)).getExpression(),
                    "other players' pieces do not react");
            assertTrue(manager.animations().runningCount() > 0, "bouncing");
        });
        FxSupport.waitUntil("face relaxes again", () -> fxb(() ->
                manager.faceOf(b.state().getPieces(RED).get(0)).getExpression()
                        == PieceExpression.NEUTRAL), 6000);
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void aMovingPieceWalksWithAHappyFaceAndSettlesOnASafeSquare(
            GameDifficulty difficulty) throws Exception {
        Board b = open(difficulty, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        GameEventListener listener = manager.listenerFor(b.state());
        Piece mover = b.state().getPieces(RED).get(0);
        // A real two-square move that ends on a protected square.
        List<BoardCell> path = b.state().getBoardTopology().getPlayerPath(PlayerColor.RED);
        int safeIndex = java.util.stream.IntStream.range(4, path.size() - 8)
                .filter(i -> b.state().isProtectedSquare(path.get(i)))
                .findFirst().orElseThrow();
        place(mover, safeIndex - 2);
        FxSupport.fx(() -> b.view().updateBoard(b.state()));
        MoveResult move = FxSupport.fx(() -> b.state().moveForward(mover, 2));
        FxSupport.fx(() -> {
            // Like the controller: the landing is reported when the hop ends.
            b.view().animatePieceMove(b.state(), move,
                    () -> listener.onPieceLanded(RED, mover));
        });
        FxSupport.waitUntil("walking face on the flying piece", () -> fxb(() -> {
            PieceFace f = faceNodeOnLayer(b.scene());
            return f != null && f.getExpression() == PieceExpression.HAPPY;
        }), 6000);
        FxSupport.waitUntil("move done", () -> !b.view().isAnimating(), 8000);
        boolean safe = b.state().isProtectedSquare(
                b.state().getBoardCell(mover).orElseThrow());
        assertTrue(safe);
        assertEquals(1, manager.playedCount(PieceReaction.SAFE_SQUARE_SPARKLE),
                "sparkle when the piece stands on a protected square");
        assertNull(FxSupport.fx(() -> faceNodeOnLayer(b.scene())),
                "the walking face is removed when the hop ends");
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void aCapturedPieceLooksSadAndGoesHome(GameDifficulty difficulty)
            throws Exception {
        Board b = open(difficulty, 1280, 720);
        Motion.setSpeed(0.5);
        PieceReactionManager manager = b.view().getPieceReactions();
        Piece mover = b.state().getPieces(RED).get(0);
        Piece victim = b.state().getPieces(GREEN).get(0);
        List<BoardCell> redPath = b.state().getBoardTopology().getPlayerPath(PlayerColor.RED);
        List<BoardCell> greenPath = b.state().getBoardTopology().getPlayerPath(PlayerColor.GREEN);
        int target = java.util.stream.IntStream.range(3, redPath.size() - 9)
                .filter(i -> !b.state().isProtectedSquare(redPath.get(i)))
                .filter(i -> greenPath.indexOf(redPath.get(i)) >= 0
                        && greenPath.indexOf(redPath.get(i)) < greenPath.size() - 6)
                .findFirst().orElseThrow();
        place(mover, target - 3);
        place(victim, greenPath.indexOf(redPath.get(target)));
        FxSupport.fx(() -> b.view().updateBoard(b.state()));
        MoveResult move = FxSupport.fx(() -> b.state().moveForward(mover, 3));
        FxSupport.fx(() -> b.view().animatePieceMove(b.state(), move, () -> { }));

        FxSupport.waitUntil("the captured piece flies home looking sad", () ->
                fxb(() -> {
                    PieceFace f = faceNodeOnLayer(b.scene());
                    return f != null && f.getExpression() == PieceExpression.SAD;
                }), 8000);
        FxSupport.waitUntil("done", () -> !b.view().isAnimating(), 8000);
        assertEquals(1, manager.playedCount(PieceReaction.CAPTURED));
        assertTrue(victim.isInCastle(), "the Model result is unchanged");
        assertEquals(target, mover.getProgress());
    }

    @Test
    void answersAndHomeVictoryMapToTheRightFaces() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        GameEventListener listener = manager.listenerFor(b.state());
        Piece piece = b.state().getPieces(RED).get(0);
        place(piece, 5);
        FxSupport.fx(() -> {
            b.view().updateBoard(b.state());
            listener.onQuestionAnswered(RED, true);
            assertEquals(PieceExpression.CELEBRATING,
                    manager.faceOf(piece).getExpression());
            listener.onQuestionAnswered(RED, false);
            assertEquals(PieceExpression.DISAPPOINTED,
                    manager.faceOf(piece).getExpression());
        });
        assertEquals(1, manager.playedCount(PieceReaction.CORRECT_ANSWER));
        assertEquals(1, manager.playedCount(PieceReaction.WRONG_ANSWER));
        assertEquals(List.of(PieceReaction.CORRECT_ANSWER,
                PieceReaction.WRONG_ANSWER), manager.history());
    }

    @Test
    void stackedPiecesStayUnderstandable() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        Piece first = b.state().getPieces(RED).get(0);
        Piece second = b.state().getPieces(RED).get(1);
        place(first, 4);
        place(second, 4);
        FxSupport.fx(() -> b.view().updateBoard(b.state()));
        FxSupport.fx(() -> {
            PieceFace f1 = manager.faceOf(first);
            PieceFace f2 = manager.faceOf(second);
            assertFalse(f1.hasMouth(), "crowded pieces show eyes only");
            assertTrue(f1.getParent() == f2.getParent(),
                    "both faces sit in the same piece group");
            manager.react(first, PieceReaction.CORRECT_ANSWER);
            assertEquals(PieceExpression.CELEBRATING, f1.getExpression());
            assertEquals(PieceExpression.NEUTRAL, f2.getExpression(),
                    "only the piece that earned it reacts");
        });
    }

    @Test
    void homeVictoryShowsCrownConfettiAndAJoyfulFace() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        Piece piece = b.state().getPieces(RED).get(0);
        place(piece, 10);
        FxSupport.fx(() -> {
            b.view().updateBoard(b.state());
            manager.react(piece, PieceReaction.HOME_VICTORY);
            assertEquals(PieceExpression.JOYFUL, manager.faceOf(piece).getExpression());
            assertTrue(manager.animations().runningCount() >= 15,
                    "crown + confetti + bounce are playing");
        });
        FxSupport.fx(manager::shutDown);
        assertEquals(0, FxSupport.fx(() -> manager.animations().runningCount()),
                "shutting down leaves no effect behind");
    }

    @Test
    void reactionsFollowTheAnimationSpeedSetting() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        Piece piece = b.state().getPieces(RED).get(0);
        Motion.setSpeed(4.0);
        FxSupport.fx(() -> manager.react(piece, PieceReaction.WRONG_ANSWER));
        // At 4x the 1.4 s hold is about 0.35 s.
        FxSupport.waitUntil("fast face relaxes", () -> fxb(() ->
                manager.faceOf(piece).getExpression() == PieceExpression.NEUTRAL),
                1200);
    }

    @Test
    void reactionsWaitForAMoveAndNeverOverlapIt() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        Piece mover = b.state().getPieces(RED).get(0);
        place(mover, 3);
        FxSupport.fx(() -> b.view().updateBoard(b.state()));
        MoveResult move = FxSupport.fx(() -> b.state().moveForward(mover, 3));
        FxSupport.fx(() -> {
            b.view().animatePieceMove(b.state(), move, () -> { });
            manager.react(mover, PieceReaction.CORRECT_ANSWER);
            assertEquals(0, manager.playedCount(PieceReaction.CORRECT_ANSWER),
                    "held back while the piece is hopping");
        });
        FxSupport.waitUntil("move done", () -> !b.view().isAnimating(), 8000);
        assertEquals(1, manager.playedCount(PieceReaction.CORRECT_ANSWER),
                "played once, after the hop");
    }

    @Test
    void leavingTheGameStopsEveryTimerAndEffect() throws Exception {
        Board b = open(GameDifficulty.EASY, 1280, 720);
        PieceReactionManager manager = b.view().getPieceReactions();
        Piece piece = b.state().getPieces(RED).get(0);
        FxSupport.fx(() -> manager.react(piece, PieceReaction.HOME_VICTORY));
        FxSupport.fx(() -> b.scene().setRoot(new javafx.scene.layout.StackPane()));
        FxSupport.waitUntil("effects stopped", () -> fxb(() ->
                manager.animations().runningCount() == 0), 3000);
        assertNull(manager.activeReaction(piece));
    }

    @Test
    void facesFitAtTheSmallestWindowSize() throws Exception {
        Board b = open(GameDifficulty.HARD, 850, 600);
        FxSupport.fx(() -> {
            Piece piece = b.state().getPieces(RED).get(0);
            PieceFace face = b.view().getPieceReactions().faceOf(piece);
            assertNotNull(face);
            assertTrue(face.getBoundsInParent().getWidth() > 0);
        });
    }

    @Test
    void aRealRollOfSixAndALegalMoveTriggerTheReactionsThroughTheController()
            throws Exception {
        GameplayFixture game = new GameplayFixture(GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(6), 2);
        PieceReactionManager manager = game.view.getPieceReactions();
        PlayerEntry roller = game.state.getActivePlayer();
        assertEquals(6, game.roll());
        assertEquals(4, manager.playedCount(PieceReaction.HAPPY_DICE_SIX),
                "the six was rolled by the real dice");
        for (PieceReaction r : manager.history()) {
            assertEquals(PieceReaction.HAPPY_DICE_SIX, r);
        }
        BoardCell clicked = game.clickHighlighted(0);
        assertNotNull(clicked, "a face never stops the click reaching the piece");
        game.waitIdle();
        Piece moved = game.state.getPieces(roller).stream()
                .filter(p -> !p.isInCastle()).findFirst().orElseThrow();
        assertEquals(0, moved.getProgress(), "released onto its start square");
        assertEquals(1, manager.playedCount(PieceReaction.SAFE_SQUARE_SPARKLE),
                "the start square is protected, so the piece sparkles");
    }
}
