package View;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Controller.GameplayController;
import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameState;
import Model.Piece;
import Model.StepsDice;

import javafx.event.Event;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * UI integration tests for the Interactive Board Guide.
 */
public class BoardGuideUiTest {

    @BeforeAll
    static void toolkit() throws Exception {

        FxSupport.init();
    }

    private record Fixture(
            GameState game,
            GameplayView view,
            Stage stage,
            Node board) implements AutoCloseable {

        @Override
        public void close() throws Exception {

            FxSupport.fx(() -> {

                view.hideBoardGuide();
                stage.hide();
            });
        }
    }

    private Fixture createGame(
            GameDifficulty difficulty,
            boolean pendingMove) throws Exception {

        Fixture fixture = FxSupport.fx(() -> {

            GameState game = GameState.forDifficulty(
                    GameplayFixture.PLAYERS.subList(0, 2),
                    GameplayFixture.firstSeat(),
                    difficulty);

            if (pendingMove) {

                if (difficulty == GameDifficulty.EASY) {

                    game.recordRoll(
                            game.getActivePlayer(), 6);

                } else {

                    game.recordAdvancedRoll(
                            game.getActivePlayer(), 6, 1);
                }
            }

            GameplayView view = new GameplayView(game);

            new GameplayController(
                    view,
                    game,
                    new StepsDice(
                            new GameplayFixture.ScriptedRandom(6)));

            Scene scene = new Scene(
                    view.getRoot(), 1280, 720);

            Stage stage = new Stage();
            stage.setScene(scene);
            stage.show();

            Node board = FxSupport.find(
                    view.getRoot(),
                    n -> n instanceof EasyBoardView
                         || n instanceof AdvancedBoardView)
                    .get(0);

            return new Fixture(game, view, stage, board);
        });

        FxSupport.settle(
                FxSupport.fx(() -> fixture.stage().getScene()));

        return fixture;
    }

    private List<Node> guideCards(Fixture fixture) {

        return Window.getWindows().stream()
                .filter(w -> w instanceof Popup popup
                        && popup.getOwnerWindow() == fixture.stage()
                        && popup.isShowing())
                .flatMap(w -> FxSupport.find(
                        w.getScene().getRoot(),
                        n -> n instanceof BoardGuideCardView)
                        .stream())
                .toList();
    }

    private String guideTitle(Fixture fixture) {

        Node card = guideCards(fixture).get(0);

        Label title = (Label) FxSupport.find(
                card,
                n -> "board-guide-title".equals(n.getId()))
                .get(0);

        return title.getText();
    }

    private void clickCell(Fixture fixture, BoardCell cell) {

        double size = 525.0 /
                fixture.game().getBoardTopology().getBoardSize();

        double x = (cell.col() + 0.5) * size;
        double y = (cell.row() + 0.5) * size;

        Point2D scene =
                fixture.board().localToScene(x, y);

        Point2D screen =
                fixture.board().localToScreen(x, y);

        Event.fireEvent(fixture.board(),
                new MouseEvent(
                        MouseEvent.MOUSE_CLICKED,
                        scene.getX(), scene.getY(),
                        screen.getX(), screen.getY(),
                        MouseButton.PRIMARY, 1,
                        false, false, false, false,
                        true, false, false,
                        true, false, false, null));
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void safeGuideOpensAndCloses(
            GameDifficulty difficulty) throws Exception {

        try (Fixture fixture = createGame(difficulty, false)) {

            FxSupport.fx(() -> {

                BoardCell safe = fixture.game()
                        .getBoardTopology()
                        .getSafeSquares()
                        .stream()
                        .findFirst()
                        .orElseThrow();

                clickCell(fixture, safe);

                assertEquals(1, guideCards(fixture).size());
                assertEquals("Safe Square", guideTitle(fixture));

                assertTrue(fixture.game().isAwaitingRoll());

                Button close = (Button) FxSupport.find(
                        guideCards(fixture).get(0),
                        n -> "board-guide-close".equals(n.getId()))
                        .get(0);

                close.fire();

                assertTrue(guideCards(fixture).isEmpty());
            });
        }
    }

    @Test
    void questionAndSurpriseCardsReplaceEachOther()
            throws Exception {

        try (Fixture fixture =
                createGame(GameDifficulty.MEDIUM, false)) {

            FxSupport.fx(() -> {

                var topology = fixture.game().getBoardTopology();

                BoardCell question =
                        topology.getQuestionSquares()
                                .keySet()
                                .iterator().next();

                BoardCell surprise =
                        topology.getSurpriseSquares()
                                .iterator().next();

                clickCell(fixture, question);

                assertEquals(1, guideCards(fixture).size());

                assertTrue(
                        guideTitle(fixture).contains("Question"));

                clickCell(fixture, surprise);

                assertEquals(1, guideCards(fixture).size());

                assertEquals(
                        "Surprise Square", guideTitle(fixture));

                assertTrue(fixture.game().isAwaitingRoll());
            });
        }
    }

    @Test
    void normalPieceClickStillMovesPiece()
            throws Exception {

        try (Fixture fixture =
                createGame(GameDifficulty.EASY, true)) {

            FxSupport.fx(() -> {

                GameState game = fixture.game();

                var player = game.getActivePlayer();

                // Open the castle guide first.
                clickCell(fixture, new BoardCell(2, 2));

                assertEquals(1, guideCards(fixture).size());

                Circle piece = (Circle) FxSupport.find(
                        fixture.view().getRoot(),
                        n -> n instanceof Circle circle
                             && Color.GOLD.equals(circle.getStroke()))
                        .get(0);

                Event.fireEvent(piece,
                        new MouseEvent(
                                MouseEvent.MOUSE_CLICKED,
                                5, 5, 5, 5,
                                MouseButton.PRIMARY, 1,
                                false, false, false, false,
                                true, false, false,
                                true, false, false, null));

                assertEquals(1L,
                        game.getPieces(player).stream()
                                .filter(p -> !p.isInCastle())
                                .count());

                assertTrue(guideCards(fixture).isEmpty());
            });

            FxSupport.waitUntil(
                    "movement completes",
                    () -> !fixture.view().isAnimating(),
                    5000);
        }
    }
}