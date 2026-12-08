package View;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import Model.GameDifficulty;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;

/**
 * The final results screen shows order, time and difficulty (FR-8.4).
 *
 * Iteration: 3
 */
public class GameResultsViewTest {

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    @Test
    void showsFinishingOrderDurationAndDifficulty() throws Exception {
        GameResult result = new GameResult(
                List.of(new PlayerEntry("Nay", PlayerColor.GREEN),
                        new PlayerEntry("Marwa", PlayerColor.RED),
                        new PlayerEntry("Yara", PlayerColor.YELLOW),
                        new PlayerEntry("Dania", PlayerColor.BLUE)),
                GameDifficulty.MEDIUM, Duration.ofSeconds(754),
                Instant.EPOCH);

        List<String> texts = FxSupport.fx(() -> {
            GameResultsView view = new GameResultsView(result);
            Scene scene = new Scene(view.getRoot(), 1280, 720);
            scene.getStylesheets().add(GameResultsView.class
                    .getResource("/styles/game.css").toExternalForm());
            view.getRoot().applyCss();
            view.getRoot().layout();
            assertEquals("Main Menu", view.getMainMenuButton().getText());
            double bottom = view.getMainMenuButton()
                    .localToScene(view.getMainMenuButton().getLayoutBounds())
                    .getMaxY();
            assertTrue(bottom <= 720, "button visible at 1280x720");
            return FxSupport.find(view.getRoot(),
                            (Node n) -> n instanceof Label)
                    .stream().map(n -> ((Label) n).getText()).toList();
        });

        assertTrue(texts.contains("Game Over"), texts.toString());
        assertTrue(texts.contains(
                "Difficulty: Medium    Game time: 12:34"), texts.toString());
        List<String> rows = texts.stream()
                .filter(t -> t.matches("\\d(st|nd|rd|th) .*")).toList();
        assertEquals(4, rows.size(), texts.toString());
        assertTrue(rows.get(0).startsWith("1st  Nay"));
        assertTrue(rows.get(1).startsWith("2nd  Marwa"));
        assertTrue(rows.get(2).startsWith("3rd  Yara"));
        assertTrue(rows.get(3).startsWith("4th  Dania"));
    }

    @Test
    void aVeryLongNameIsWrappedSoItStaysReadable() throws Exception {
        String longName = "Alexandria-Bartholomew Montgomery-Fitzgerald "
                + "the Third of Haifa";
        GameResult result = new GameResult(
                List.of(new PlayerEntry(longName, PlayerColor.RED),
                        new PlayerEntry("Dania", PlayerColor.BLUE)),
                GameDifficulty.EASY, Duration.ZERO, Instant.EPOCH);

        boolean wraps = FxSupport.fx(() -> {
            GameResultsView view = new GameResultsView(result);
            new Scene(view.getRoot(), 1280, 720);
            return FxSupport.find(view.getRoot(),
                            (Node n) -> n instanceof Label l
                                    && l.getText().contains(longName))
                    .stream().allMatch(n -> ((Label) n).isWrapText());
        });

        assertTrue(wraps);
    }

    @Test
    void formatsTimesAndPositions() {
        assertEquals("00:00", GameResultsView.formatDuration(Duration.ZERO));
        assertEquals("59:59",
                GameResultsView.formatDuration(Duration.ofSeconds(3599)));
        assertEquals("1:00:05",
                GameResultsView.formatDuration(Duration.ofSeconds(3605)));
        assertEquals("4th", GameResultsView.ordinal(4));
        assertThrows(IllegalArgumentException.class,
                () -> new GameResultsView(null));
    }
}
