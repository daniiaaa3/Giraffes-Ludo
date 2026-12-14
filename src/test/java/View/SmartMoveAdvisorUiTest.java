
package View;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Controller.GameplayController;
import Model.GameDifficulty;
import Model.GameState;
import Model.Piece;
import Model.SmartMoveAdvisor;
import Model.StepsDice;

import javafx.event.Event;
import javafx.scene.Scene;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.control.Label;

/**
 * UI integration tests for the Smart Move Advisor.
 *
 * Iteration: 3
 */
public class SmartMoveAdvisorUiTest {

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    private record Fixture(
            GameState state,
            GameplayView view) {
    }

    private Fixture createGame(
            GameDifficulty difficulty,
            int roll) throws Exception {

        Fixture fixture = FxSupport.fx(() -> {

            GameState state = GameState.forDifficulty(
                    GameplayFixture.PLAYERS.subList(0, 2),
                    GameplayFixture.firstSeat(),
                    difficulty);

            GameplayView view = new GameplayView(state);

            new GameplayController(
                    view,
                    state,
                    new StepsDice(
                        new GameplayFixture.ScriptedRandom(roll)));

            Scene scene = new Scene(
                    view.getRoot(), 1280, 720);

            scene.getStylesheets().add(
                    getClass().getResource(
                            "/styles/game.css").toExternalForm());

            return new Fixture(state, view);
        });

        FxSupport.settle(
                FxSupport.fx(() ->
                        fixture.view().getRoot().getScene()));

        return fixture;
    }

    private List<Circle> recommendedPieces(
            GameplayView view) {

        return FxSupport.find(
                view.getRoot(),
                node -> node instanceof Circle
                        && node.getStyleClass()
                               .contains("recommended-piece"))
                .stream()
                .map(node -> (Circle) node)
                .toList();
    }

    private List<Circle> legalPieces(
            GameplayView view) {

        return FxSupport.find(
                view.getRoot(),
                node -> node instanceof Circle circle
                        && Color.GOLD.equals(circle.getStroke()))
                .stream()
                .map(node -> (Circle) node)
                .toList();
    }

    @Test
    void smartHintWorksInEasy() throws Exception {

        verifyHint(GameDifficulty.EASY);
    }

    @Test
    void smartHintWorksInMedium() throws Exception {

        verifyHint(GameDifficulty.MEDIUM);
    }

    @Test
    void smartHintWorksInHard() throws Exception {

        verifyHint(GameDifficulty.HARD);
    }

    private void verifyHint(
            GameDifficulty difficulty) throws Exception {

        Fixture fixture = createGame(difficulty, 6);

        GameState game = fixture.state();
        GameplayView view = fixture.view();

        FxSupport.fx(() -> {

            assertTrue(view.getSmartHintButton().isDisable());
            assertTrue(recommendedPieces(view).isEmpty());

            view.getRollButton().fire();
        });

        FxSupport.waitUntil(
                "legal move after rolling",
                () -> !view.getSmartHintButton().isDisable(),
                15000);

        FxSupport.fx(() -> {

            assertEquals(4, legalPieces(view).size());

            var player = game.getActivePlayer();

            var before = game.getMoveCandidates();

            int pendingRoll = game.getPendingRoll();
            int pendingSpecial = game.getPendingSpecialDie();

            var expected = new SmartMoveAdvisor()
                    .recommend(game).orElseThrow();

            // Request the recommendation twice.
            view.getSmartHintButton().fire();
            view.getSmartHintButton().fire();

            List<Circle> recommended =
                    recommendedPieces(view);

            assertEquals(1, recommended.size());
            assertEquals(4, legalPieces(view).size());

            Circle highlighted = recommended.get(0);

            assertEquals(Color.GOLD,
                    highlighted.getStroke());

            assertEquals(5.0,
                    highlighted.getStrokeWidth());

            assertInstanceOf(
                    DropShadow.class,
                    highlighted.getEffect());

            assertEquals(
                    Color.web("#9333EA"),
                    ((DropShadow) highlighted.getEffect())
                            .getColor());

            assertEquals(
                    "Recommended piece "
                    + (expected.piece().getId() + 1),
                    highlighted.getAccessibleText());

            assertFalse(FxSupport.find(
                    view.getRoot(),
                    node -> node instanceof Label label
                            && label.getText() != null
                            && label.getText().startsWith(
                                    "Smart Hint: Piece "
                                    + (expected.piece().getId() + 1)))
                    .isEmpty());

            // The hint must not change the Model.
            assertEquals(before, game.getMoveCandidates());
            assertEquals(player, game.getActivePlayer());

            assertEquals(pendingRoll, game.getPendingRoll());
            assertEquals(pendingSpecial, game.getPendingSpecialDie());

            assertTrue(game.getPieces(player).stream()
                    .allMatch(Piece::isInCastle));

            // The player may ignore the recommendation.
            Circle alternative = legalPieces(view)
                    .stream()
                    .filter(circle -> circle != highlighted)
                    .findFirst()
                    .orElseThrow();

            Event.fireEvent(alternative,
                    new MouseEvent(
                            MouseEvent.MOUSE_CLICKED,
                            5, 5, 5, 5,
                            MouseButton.PRIMARY, 1,
                            false, false, false, false,
                            true, false, false,
                            true, false, false, null));

            assertTrue(view.getSmartHintButton().isDisable());

            assertTrue(expected.piece().isInCastle());

            assertEquals(1L,
                    game.getPieces(player).stream()
                            .filter(p -> !p.isInCastle())
                            .count());
        });

        FxSupport.waitUntil(
                "move completed",
                () -> !view.isAnimating()
                        && game.isAwaitingRoll(),
                15000);

        FxSupport.fx(() -> {

            assertTrue(recommendedPieces(view).isEmpty());

            assertTrue(view.getSmartHintButton().isDisable());

            assertFalse(view.getRollButton().isDisable());
        });
    }

    @Test
    void hintUnavailableWhenNoLegalMoveExists()
            throws Exception {

        for (GameDifficulty difficulty
                : GameDifficulty.values()) {

            Fixture fixture = createGame(difficulty, 3);

            GameState game = fixture.state();
            GameplayView view = fixture.view();

            var firstPlayer =
                    FxSupport.fx(game::getActivePlayer);

            FxSupport.fx(() ->
                    view.getRollButton().fire());

            FxSupport.waitUntil(
                    "turn passed without legal move",
                    () -> !firstPlayer.equals(
                            game.getActivePlayer()),
                    15000);

            FxSupport.fx(() -> {

                assertTrue(game.getMoveCandidates().isEmpty());

                assertTrue(view.getSmartHintButton().isDisable());

                assertTrue(recommendedPieces(view).isEmpty());

                assertFalse(view.getRollButton().isDisable());
            });
        }
    }
}
