package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

/** The Settings gear in the corner of the Main Menu header. */
public class MainMenuGearUiTest {

    private String previousHome;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    @BeforeEach
    void isolate() throws Exception {
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home",
                Files.createTempDirectory("giraffes-gear-ui-").toString());
    }

    @AfterEach
    void restore() throws Exception {
        FxSupport.closeAllWindows();
        System.setProperty("user.home", previousHome);
    }

    private Scene open(int w, int h) throws Exception {
        Stage[] holder = new Stage[1];
        FxSupport.fx(() -> {
            holder[0] = new Stage();
            new LudoApplication().start(holder[0]);
            holder[0].setWidth(w);
            holder[0].setHeight(h);
        });
        Scene scene = holder[0].getScene();
        FxSupport.settle(scene);
        return scene;
    }

    private static Button gear(Scene scene) throws Exception {
        return (Button) FxSupport.fx(() -> scene.getRoot().lookup("#settings-button"));
    }

    @ParameterizedTest
    @CsvSource({"1280,720", "850,600"})
    void theGearIsASmallRoundButtonInTheTopRightCorner(int w, int h)
            throws Exception {
        Scene scene = open(w, h);
        Button gear = gear(scene);
        assertNotNull(gear);
        assertEquals("", gear.getText(), "an icon, not a navigation card");
        assertEquals("Settings", gear.getTooltip().getText());
        assertEquals("Settings", gear.getAccessibleText());
        assertTrue(gear.isFocusTraversable(), "reachable with the keyboard");
        FxSupport.fx(() -> {
            Bounds b = gear.localToScene(gear.getBoundsInLocal());
            assertTrue(b.getWidth() >= 44 && b.getHeight() >= 44,
                    "large enough to click: " + b);
            assertTrue(b.getMaxX() > scene.getWidth() - 80, "right edge");
            assertTrue(b.getMinY() < 40, "top edge");
            // It must not sit on top of any other control or the showcase.
            for (Node n : scene.getRoot().lookupAll(".button")) {
                if (n != gear && FxSupport.shown(n)) {
                    assertFalse(b.intersects(n.localToScene(n.getBoundsInLocal())),
                            "gear overlaps " + n.getId());
                }
            }
            Node card = scene.getRoot().lookup(".pg-card");
            if (card != null && FxSupport.shown(card)) {
                assertFalse(b.intersects(card.localToScene(card.getBoundsInLocal())),
                        "gear overlaps the illustration card");
            }
        });
    }

    @Test
    void settingsIsNoLongerOneOfTheNavigationCards() throws Exception {
        Scene scene = open(1280, 720);
        assertNull(FxSupport.fx(() -> {
            for (Node n : scene.getRoot().lookupAll(".pg-tile")) {
                if (n instanceof Button b && "Settings".equals(b.getText())) {
                    return b;
                }
            }
            return null;
        }));
        for (String id : new String[] {"new-game-button", "continue-game-button",
                "challenge-mode-button", "game-history-button",
                "question-management-button", "how-to-play-button",
                "learning-lab-button"}) {
            assertTrue(FxSupport.fx(() -> FxSupport.shown(
                    scene.getRoot().lookup("#" + id))), id + " visible");
        }
    }

    @Test
    void theGearOpensTheExistingSettingsScreenByMouseAndKeyboard()
            throws Exception {
        Scene scene = open(1280, 720);
        FxSupport.fx(() -> gearFire(scene));
        FxSupport.settle(scene);
        assertNotNull(FxSupport.fx(() -> scene.getRoot().lookup("#reset-settings-button")),
                "the real Settings screen is shown");
        assertNotNull(FxSupport.fx(() -> scene.getRoot().lookup("#turn-timer-30")));
        FxSupport.click(scene.getRoot(), "Back to Main Menu");
        FxSupport.settle(scene);

        // Keyboard: focus the gear and press SPACE.
        FxSupport.fx(() -> gearFocus(scene));
        FxSupport.fx(() -> scene.getRoot().lookup("#settings-button")
                .fireEvent(new javafx.scene.input.KeyEvent(
                        javafx.scene.input.KeyEvent.KEY_PRESSED, " ", " ",
                        javafx.scene.input.KeyCode.SPACE, false, false, false, false)));
        FxSupport.fx(() -> scene.getRoot().lookup("#settings-button")
                .fireEvent(new javafx.scene.input.KeyEvent(
                        javafx.scene.input.KeyEvent.KEY_RELEASED, " ", " ",
                        javafx.scene.input.KeyCode.SPACE, false, false, false, false)));
        FxSupport.settle(scene);
        assertNotNull(FxSupport.fx(() -> scene.getRoot().lookup("#reset-settings-button")),
                "SPACE on the focused gear opens Settings");
    }

    private static void gearFire(Scene scene) {
        ((Button) scene.getRoot().lookup("#settings-button")).fire();
    }

    private static void gearFocus(Scene scene) {
        scene.getRoot().lookup("#settings-button").requestFocus();
    }

}
