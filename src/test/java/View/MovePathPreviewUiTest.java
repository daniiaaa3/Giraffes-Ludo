package View;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Controller.GameplayController;
import Model.GameDifficulty;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import Model.StepsDice;

import javafx.event.Event;
import javafx.event.EventType;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * UI integration tests for animated move previews.
 */
public class MovePathPreviewUiTest {

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    private record Fixture(
            GameState game,
            GameplayView view,
            PlayerEntry player) {
    }

    private Fixture createGame(GameDifficulty difficulty)
            throws Exception {

        Fixture fixture = FxSupport.fx(() -> {

            GameState game = GameState.forDifficulty(
                    GameplayFixture.PLAYERS.subList(0, 2),
                    GameplayFixture.firstSeat(),
                    difficulty);

            PlayerEntry player = game.getActivePlayer();

            int entry = game.getEntrySteps(player.color());

            Method place = GameState.class.getDeclaredMethod(
                    "placeAt", Piece.class, int.class);

            place.setAccessible(true);

            place.invoke(
                    game, game.getPieces(player).get(0), entry + 1);

            place.invoke(
                    game, game.getPieces(player).get(1), entry + 2);

            if (difficulty == GameDifficulty.EASY) {

                game.recordRoll(player, 2);

            } else {

                game.recordAdvancedRoll(player, 2, 3);
            }

            GameplayView view = new GameplayView(game);

            new GameplayController(
                    view, game,
                    new StepsDice(
                            new GameplayFixture.ScriptedRandom(2)));

            new Scene(view.getRoot(), 1280, 720);

            return new Fixture(game, view, player);
        });

        FxSupport.settle(
                FxSupport.fx(() ->
                        fixture.view().getRoot().getScene()));

        return fixture;
    }

    private List<Circle> legalPieces(GameplayView view) {

        return FxSupport.find(
                view.getRoot(),
                node -> node instanceof Circle circle
                        && Color.GOLD.equals(circle.getStroke()))
                .stream()
                .map(node -> (Circle) node)
                .toList();
    }

    private List<Node> previewMarkers(GameplayView view) {

        return FxSupport.find(
                view.getRoot(),
                node -> node.getStyleClass()
                        .contains("move-preview-cell"));
    }

    private void fireMouse(
            Node node,
            EventType<MouseEvent> type) {

        boolean click = type == MouseEvent.MOUSE_CLICKED;

        Event.fireEvent(node, new MouseEvent(
                type,
                5, 5, 5, 5,
                click ? MouseButton.PRIMARY : MouseButton.NONE,
                click ? 1 : 0,
                false, false, false, false,
                click, false, false,
                true, false, false, null));
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void hoverPreviewAndSingleClickMovement(
            GameDifficulty difficulty) throws Exception {

        Fixture fixture = createGame(difficulty);

        GameState game = fixture.game();
        GameplayView view = fixture.view();

        List<Integer> before = FxSupport.fx(() ->
                game.getPieces(fixture.player())
                        .stream()
                        .map(Piece::getProgress)
                        .toList());

        Circle piece = FxSupport.fx(() ->
                legalPieces(view).get(0));

        FxSupport.fx(() -> {

            assertTrue(previewMarkers(view).isEmpty());

            fireMouse(piece, MouseEvent.MOUSE_ENTERED);
        });

        FxSupport.waitUntil(
                "animated preview appears",
                () -> previewMarkers(view).size() == 2
                        && previewMarkers(view).stream()
                        .allMatch(n -> n.getOpacity() == 1.0),
                5000);

        FxSupport.fx(() -> {

            assertEquals(before,
                    game.getPieces(fixture.player())
                            .stream()
                            .map(Piece::getProgress)
                            .toList());

            assertEquals(2, game.getPendingRoll());
            assertTrue(game.isAwaitingMove());

            fireMouse(piece, MouseEvent.MOUSE_EXITED);

            assertTrue(previewMarkers(view).isEmpty());

            fireMouse(piece, MouseEvent.MOUSE_ENTERED);
        });

        FxSupport.waitUntil(
                "preview appears again",
                () -> previewMarkers(view).size() == 2,
                5000);

        FxSupport.fx(() -> {

            fireMouse(piece, MouseEvent.MOUSE_CLICKED);

            assertTrue(previewMarkers(view).isEmpty());

            assertNotEquals(before,
                    game.getPieces(fixture.player())
                            .stream()
                            .map(Piece::getProgress)
                            .toList());
        });

        FxSupport.waitUntil(
                "movement completes",
                () -> !view.isAnimating(),
                5000);
    }

    @Test
    void shortHoverDoesNotShowPreview()
            throws Exception {

        Fixture fixture = createGame(GameDifficulty.EASY);

        GameplayView view = fixture.view();

        FxSupport.fx(() -> {

            Circle piece = legalPieces(view).get(0);

            fireMouse(piece, MouseEvent.MOUSE_ENTERED);

            fireMouse(piece, MouseEvent.MOUSE_EXITED);
        });

        Thread.sleep(600);

        FxSupport.fx(() -> {

            assertTrue(previewMarkers(view).isEmpty());

            assertTrue(fixture.game().isAwaitingMove());
        });
    }

    @Test
    void previewIsClearedWhenChangingPieces()
            throws Exception {

        Fixture fixture = createGame(GameDifficulty.EASY);

        GameplayView view = fixture.view();

        List<Circle> pieces = FxSupport.fx(() ->
                legalPieces(view));

        FxSupport.fx(() ->
                fireMouse(pieces.get(0),
                        MouseEvent.MOUSE_ENTERED));

        FxSupport.waitUntil(
                "first preview",
                () -> previewMarkers(view).size() == 2,
                5000);

        List<Node> firstMarkers = FxSupport.fx(() ->
                previewMarkers(view));

        FxSupport.fx(() -> {

            fireMouse(pieces.get(0),
                    MouseEvent.MOUSE_EXITED);

            assertTrue(previewMarkers(view).isEmpty());

            fireMouse(pieces.get(1),
                    MouseEvent.MOUSE_ENTERED);
        });

        FxSupport.waitUntil(
                "second preview",
                () -> previewMarkers(view).size() == 2,
                5000);

        FxSupport.fx(() -> {

            assertNotEquals(firstMarkers, previewMarkers(view));

            fireMouse(pieces.get(1),
                    MouseEvent.MOUSE_EXITED);

            assertTrue(previewMarkers(view).isEmpty());
        });
    }
}