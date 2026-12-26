package View;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Regression: adding Team Battle must not clip any existing menu destination. */
class TeamBattleMenuResponsiveUiTest {
    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }
    @AfterEach void close() throws Exception { FxSupport.closeAllWindows(); }

    @Test void allDestinationsFitMinimumWindowAndReturnToRegularLayout() throws Exception {
        Scene scene = FxSupport.fx(() -> {
            MainMenuView menu = new MainMenuView();
            Scene result = new Scene(menu.getRoot(), 1280, 720);
            for (String path : List.of("/styles/game.css", "/styles/theme.css", "/styles/game-themes.css")) {
                var css = getClass().getResource(path);
                if (css != null) result.getStylesheets().add(css.toExternalForm());
            }
            Stage stage = new Stage();
            stage.setScene(result);
            stage.show();
            stage.setWidth(850);
            stage.setHeight(600);
            return result;
        });
        FxSupport.waitUntil("minimum window", () -> scene.getWidth() <= 850 && scene.getHeight() <= 600, 5000);
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            GridPane grid = (GridPane) scene.getRoot().lookup("#main-menu-navigation-grid");
            assertEquals(4, grid.getColumnConstraints().size());
            for (String label : List.of("New Game", "Play Against Gigi", "Continue Game",
                    "Challenge Mode", "Game History", "How to Play", "Learning Lab",
                    "Tournament Mode", "Team Battle", "Question Management", "Match Replay & Strategy Lab")) {
                Button button = FxSupport.button(scene.getRoot(), label);
                assertTrue(FxSupport.shown(button), label + " must be shown");
                Bounds bounds = button.localToScene(button.getBoundsInLocal());
                assertTrue(bounds.getMinX() >= -0.5 && bounds.getMaxX() <= scene.getWidth() + 0.5
                        && bounds.getMinY() >= -0.5 && bounds.getMaxY() <= scene.getHeight() + 0.5,
                        label + " must fit at the minimum window: " + bounds);
            }
            Stage stage = (Stage) scene.getWindow();
            stage.setWidth(1280);
            stage.setHeight(850);
        });
        FxSupport.waitUntil("regular window", () -> scene.getWidth() >= 980 && scene.getHeight() >= 640, 5000);
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            GridPane grid = (GridPane) scene.getRoot().lookup("#main-menu-navigation-grid");
            assertEquals(2, grid.getColumnConstraints().size());
            Button team = FxSupport.button(scene.getRoot(), "Team Battle");
            assertEquals(1, GridPane.getColumnIndex(team).intValue());
            assertEquals(2, GridPane.getRowIndex(team).intValue());
        });
    }
}
