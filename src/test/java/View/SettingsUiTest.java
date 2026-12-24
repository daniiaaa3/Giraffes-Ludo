package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import Model.AnimationSpeed;
import Model.GameSettings;
import Model.SettingsRepository;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

/**
 * Assignment 7, Bonus 3: real GUI tests of the Settings screen. The app is
 * closed and reopened to prove the preferences are really persisted. All
 * data goes to a temporary user home and sound output stays disabled.
 */
public class SettingsUiTest {

    private static Path homeRoot;
    private Path home;
    private String previousHome;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxSupport.init();
        homeRoot = Files.createTempDirectory("giraffes-settings-ui-");
    }

    @AfterAll
    static void removeHome() {
        try (var walk = Files.walk(homeRoot)) {
            walk.sorted(java.util.Comparator.reverseOrder())
                    .forEach(p -> p.toFile().delete());
        } catch (java.io.IOException | RuntimeException ignored) {
            // Locked JavaFX libraries may remain in the temp folder.
        }
    }

    @BeforeEach
    void isolateUserData() throws Exception {
        home = Files.createTempDirectory(homeRoot, "home-");
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void restore() throws Exception {
        FxSupport.closeAllWindows();
        FxSupport.fx(() -> Motion.setUserFactor(1.0));
        System.setProperty("user.home", previousHome);
    }

    private GameSettings stored() {
        return new SettingsRepository(home.resolve(".giraffes-ludo")
                .resolve("settings.properties")).load();
    }

    private Scene launch() throws Exception {
        Scene[] holder = new Scene[1];
        FxSupport.fx(() -> {
            Stage stage = new Stage();
            new LudoApplication().start(stage);
            holder[0] = stage.getScene();
        });
        return holder[0];
    }

    private Scene openSettings() throws Exception {
        Scene scene = launch();
        FxSupport.fx(() -> ((javafx.scene.control.Button) scene.getRoot()
                .lookup("#settings-button")).fire());
        FxSupport.settle(scene);
        return scene;
    }

    private static void chooseSpeed(Scene scene, String id) throws Exception {
        ToggleButton button = byId(scene, id);
        FxSupport.fx(button::fire);
    }

    private static <T extends Node> T byId(Scene scene, String id)
            throws Exception {
        @SuppressWarnings("unchecked")
        T node = (T) FxSupport.fx(() -> scene.getRoot().lookup("#" + id));
        assertTrue(node != null, "Missing control #" + id);
        return node;
    }

    @Test
    void settingsOpenFromMainMenuWithDefaultsAndGoBack() throws Exception {
        Scene scene = openSettings();
        CheckBox sound = byId(scene, "sound-enabled-checkbox");
        Slider volume = byId(scene, "volume-slider");
        ToggleButton normal = byId(scene, "speed-normal");
        assertTrue(FxSupport.fx(sound::isSelected));
        assertEquals(70, (int) (double) FxSupport.fx(volume::getValue));
        assertTrue(FxSupport.fx(normal::isSelected));

        FxSupport.click(scene.getRoot(), "Back to Main Menu");
        FxSupport.settle(scene);
        assertTrue(FxSupport.fx(() ->
                FxSupport.button(scene.getRoot(), "New Game") != null));
    }

    @Test
    void togglesPersistAcrossFullyClosingAndReopeningTheApp() throws Exception {
        Scene scene = openSettings();
        CheckBox sound = byId(scene, "sound-enabled-checkbox");
        Slider volume = byId(scene, "volume-slider");
        FxSupport.fx(() -> {
            sound.fire();
            volume.setValue(35);
        });
        chooseSpeed(scene, "speed-fast");
        assertEquals(new GameSettings(false, 35, AnimationSpeed.FAST), stored());

        FxSupport.closeAllWindows();
        Scene reopened = openSettings();
        assertFalse(FxSupport.fx(
                ((CheckBox) byId(reopened, "sound-enabled-checkbox"))::isSelected));
        assertEquals(35, (int) (double) FxSupport.fx(
                ((Slider) byId(reopened, "volume-slider"))::getValue));
        assertTrue(FxSupport.fx(
                ((ToggleButton) byId(reopened, "speed-fast"))::isSelected));
    }

    @Test
    void animationSpeedReallyChangesTheMotionSpeed() throws Exception {
        Scene scene = openSettings();
        double normal = FxSupport.fx(Motion::speed);
        chooseSpeed(scene, "speed-fast");
        double fast = FxSupport.fx(Motion::speed);
        assertEquals(normal * 2.0, fast, 1e-9);
        chooseSpeed(scene, "speed-normal");
        assertEquals(normal, FxSupport.fx(Motion::speed), 1e-9);
    }

    @Test
    void savedFastSpeedIsAppliedWhenTheAppStarts() throws Exception {
        new SettingsRepository(home.resolve(".giraffes-ludo")
                .resolve("settings.properties"))
                .save(GameSettings.defaults().withAnimationSpeed(AnimationSpeed.FAST));
        double before = FxSupport.fx(Motion::speed);
        launch();
        assertEquals(before * 2.0, FxSupport.fx(Motion::speed), 1e-9);
    }

    @Test
    void resetToDefaultsRestoresControlsAndSavedFile() throws Exception {
        Scene scene = openSettings();
        FxSupport.fx(() -> {
            ((CheckBox) scene.getRoot().lookup("#sound-enabled-checkbox")).fire();
            ((Slider) scene.getRoot().lookup("#volume-slider")).setValue(5);
        });
        chooseSpeed(scene, "speed-fast");
        FxSupport.click(scene.getRoot(), "Reset to Defaults");

        assertEquals(GameSettings.defaults(), stored());
        assertTrue(FxSupport.fx(
                ((CheckBox) byId(scene, "sound-enabled-checkbox"))::isSelected));
        assertEquals(70, (int) (double) FxSupport.fx(
                ((Slider) byId(scene, "volume-slider"))::getValue));
        assertTrue(FxSupport.fx(
                ((ToggleButton) byId(scene, "speed-normal"))::isSelected));
    }

    @Test
    void volumeSliderIsDisabledWhileSoundIsOff() throws Exception {
        Scene scene = openSettings();
        Slider volume = byId(scene, "volume-slider");
        CheckBox sound = byId(scene, "sound-enabled-checkbox");
        assertFalse(FxSupport.fx(volume::isDisabled));
        FxSupport.fx(sound::fire);
        assertTrue(FxSupport.fx(volume::isDisabled));
    }

    @Test
    void settingsScreenFitsTheMinimumWindowSize() throws Exception {
        Scene scene = openSettings();
        FxSupport.fx(() -> scene.getWindow().setWidth(850));
        FxSupport.fx(() -> scene.getWindow().setHeight(600));
        FxSupport.settle(scene);
        Node back = byId(scene, "settings-back-button");
        assertTrue(FxSupport.fx(() -> back.getScene() == scene));
        assertTrue(FxSupport.fx(() -> scene.getWidth() >= 800));
    }
}
