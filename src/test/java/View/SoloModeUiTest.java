package View;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;

import Controller.GameplayController;
import Model.GameDifficulty;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameState;
import Model.SoloDifficulty;
import Model.SoloMatch;
import Model.StepsDice;
import Model.TurnTimerOption;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.StackPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class SoloModeUiTest {
    @BeforeAll static void startToolkit() throws Exception { FxSupport.init(); }
    @AfterEach void closeWindows() throws Exception { FxSupport.closeAllWindows(); }

    @Test void soloSetupRequiresNicknameAndSupportsIndependentLevels() throws Exception {
        FxSupport.fx(() -> {
            SoloSetupView setup = new SoloSetupView(TurnTimerOption.OFF);
            Scene scene = new Scene(setup.getRoot(), 1280, 720);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            assertTrue(setup.getStartButton().isDisabled());
            assertTrue(setup.getResumeButton().isDisabled());
            ((TextField) scene.lookup("#solo-nickname")).setText("Dania");
            ((ToggleButton) scene.lookup("#solo-color-blue")).setSelected(true);
            ((ToggleButton) scene.lookup("#solo-skill-expert")).setSelected(true);
            assertFalse(setup.getStartButton().isDisabled());
            SoloMatch match = setup.createMatch();
            assertEquals(PlayerColor.BLUE, match.human().color());
            assertEquals(PlayerColor.RED, match.opponent().color());
            assertEquals(GameDifficulty.EASY, match.board());
            assertEquals(SoloDifficulty.EXPERT, match.skill());
        });
    }

    @Test void botTurnRollsAndMovesWithoutHumanInputAndReturnsControl() throws Exception {
        Object[] data = FxSupport.fx(() -> {
            SoloMatch match = SoloMatch.create("Dania", PlayerColor.RED, null,
                    GameDifficulty.EASY, SoloDifficulty.EXPERT);
            GameState state = match.newGame(new Random(42), TurnTimerOption.OFF);
            if (!match.isOpponent(state.getActivePlayer())) state.forfeitTurn(match.human());
            GameplayView view = new GameplayView(state);
            GameplayController controller = new GameplayController(view, state,
                    new StepsDice(new GameplayFixture.ScriptedRandom(6, 1)));
            Scene scene = new Scene(view.getRoot(), 1280, 720);
            scene.getStylesheets().add(getClass().getResource("/styles/game.css").toExternalForm());
            SoloOpponentPanel panel = new SoloOpponentPanel(match);
            view.addSidePanelCard(panel.getRoot());
            controller.setOnSaveGame(snapshot -> {});
            controller.enableSolo(match, new Random(1), panel::show);
            controller.suspendSolo();
            assertTrue(view.getRollButton().isDisabled());
            assertTrue(view.getSmartHintButton().isDisabled());
            assertTrue(view.getSaveGameButton().isDisabled());
            return new Object[]{match, state, view, controller, scene};
        });
        SoloMatch match = (SoloMatch) data[0];
        GameState state = (GameState) data[1];
        GameplayView view = (GameplayView) data[2];
        GameplayController controller = (GameplayController) data[3];
        Scene scene = (Scene) data[4];
        try {
            Thread.sleep(700);
            FxSupport.fx(() -> {
                assertTrue(state.isAwaitingRoll(), "Suspended Gigi has not rolled");
                assertTrue(state.getPieces(match.opponent()).stream().allMatch(p -> p.isInCastle()));
                controller.resumeSolo();
            });
            FxSupport.waitUntil("Gigi completes automated turn",
                    () -> state.getActivePlayer().equals(match.human())
                            && state.isAwaitingRoll() && !view.getRollButton().isDisabled(), 15000);
            FxSupport.fx(() -> {
                assertTrue(state.getPieces(match.opponent()).stream().anyMatch(p -> !p.isInCastle()));
                assertFalse(view.getSaveGameButton().isDisabled());
                assertEquals("Roll Dice", view.getRollButton().getText());
            });
        } finally {
            FxSupport.fx(() -> {
                controller.disposeSolo();
                view.stopTimer();
                scene.setRoot(new StackPane());
            });
        }
    }

    @Test void soloResultsDistinguishWinAndLossAndOfferRetry() throws Exception {
        FxSupport.fx(() -> {
            SoloMatch match = SoloMatch.create("Dania", PlayerColor.RED, null,
                    GameDifficulty.EASY, SoloDifficulty.BEGINNER);
            for (boolean won : List.of(true, false)) {
                List<Model.GameSetup.PlayerEntry> ranking = won ? match.players()
                        : List.of(match.opponent(), match.human());
                SoloResultsView results = new SoloResultsView(match,
                        new GameResult(ranking, match.board(), Duration.ofMinutes(4), Instant.now()));
                Scene scene = new Scene(results.getRoot(), 1280, 720);
                scene.getRoot().applyCss();
                scene.getRoot().layout();
                assertEquals(won ? "You beat Gigi!" : "Gigi wins!",
                        ((Label) scene.lookup("#solo-result-title")).getText());
                assertNotNull(results.getRematchButton());
                results.showArchiveStatus(false);
                assertTrue(results.getRetryButton().isVisible());
                results.showArchiveStatus(true);
                assertFalse(results.getRetryButton().isVisible());
            }
        });
    }
}
