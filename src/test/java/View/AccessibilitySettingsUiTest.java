package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import Model.AccessibilitySettings;
import Model.GameSettings;
import Model.GameTheme;
import Model.SettingsRepository;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.stage.Stage;

public class AccessibilitySettingsUiTest {

    @TempDir
    Path home;

    private String previousHome;

    private static final String[] IDS = {
        "accessibility-player-symbols",
        "accessibility-high-contrast",
        "accessibility-large-text",
        "accessibility-keyboard-navigation",
        "accessibility-reduced-motion"
    };

    @BeforeAll
    static void initializeJavaFx() throws Exception {
        FxSupport.init();
    }

    @BeforeEach
    void isolateSettings() {
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void restoreSettings() throws Exception {
        try {
            FxSupport.closeAllWindows();
            FxSupport.fx(() -> Motion.setUserFactor(1.0));
        } finally {
            System.setProperty("user.home", previousHome);
        }
    }

    private SettingsRepository repository() {
        return new SettingsRepository(home.resolve(".giraffes-ludo")
                .resolve("settings.properties"));
    }

    private Scene openSettings() throws Exception {
        Scene scene = FxSupport.fx(() -> {
            Stage stage = new Stage();
            new LudoApplication().start(stage);

            Scene current = stage.getScene();

            ((Button) current.getRoot()
                    .lookup("#settings-button")).fire();

            return current;
        });

        FxSupport.settle(scene);
        return scene;
    }

    private CheckBox control(Scene scene, int index) throws Exception {
        CheckBox check = FxSupport.fx(() ->
                (CheckBox) scene.getRoot().lookup("#" + IDS[index]));

        assertNotNull(check, "Missing " + IDS[index]);
        return check;
    }

    private void toggle(Scene scene, int index) throws Exception {
        CheckBox check = control(scene, index);
        FxSupport.fx(check::fire);
    }

    private boolean selected(Scene scene, int index) throws Exception {
        CheckBox check = control(scene, index);
        return FxSupport.fx(check::isSelected);
    }

    @Test
    void allFiveOptionsExistAndStartDisabled() throws Exception {
        Scene scene = openSettings();

        for (int i = 0; i < IDS.length; i++) {
            assertFalse(selected(scene, i));
        }
    }

    @Test
    void checkboxesPersistTheirIndependentValues() throws Exception {
        Scene scene = openSettings();

        toggle(scene, 0);
        toggle(scene, 2);
        toggle(scene, 4);

        assertEquals(
                new AccessibilitySettings(true, false, true, false, true),
                repository().load().accessibility());

        toggle(scene, 1);
        toggle(scene, 3);

        assertEquals(
                new AccessibilitySettings(true, true, true, true, true),
                repository().load().accessibility());

        toggle(scene, 2);

        assertEquals(
                new AccessibilitySettings(true, true, false, true, true),
                repository().load().accessibility());
    }

    @Test
    void savedPreferencesReappearAfterRestart() throws Exception {
        Scene scene = openSettings();

        toggle(scene, 1);
        toggle(scene, 3);

        FxSupport.closeAllWindows();

        Scene reopened = openSettings();

        assertFalse(selected(reopened, 0));
        assertTrue(selected(reopened, 1));
        assertFalse(selected(reopened, 2));
        assertTrue(selected(reopened, 3));
        assertFalse(selected(reopened, 4));
    }

    @Test
    void accessibilityAndThemeRemainIndependent() throws Exception {
        repository().save(GameSettings.defaults()
                .withTheme(GameTheme.MIDNIGHT));

        Scene scene = openSettings();

        toggle(scene, 0);
        toggle(scene, 4);

        GameSettings stored = repository().load();

        assertEquals(GameTheme.MIDNIGHT, stored.theme());
        assertTrue(stored.accessibility().playerSymbols());
        assertTrue(stored.accessibility().reducedMotion());
    }

    @Test
    void resetRestoresAllAccessibilityControls() throws Exception {
        Scene scene = openSettings();

        for (int i = 0; i < IDS.length; i++) {
            toggle(scene, i);
        }

        Button reset = FxSupport.fx(() ->
                (Button) scene.getRoot().lookup("#reset-settings-button"));

        FxSupport.fx(reset::fire);

        for (int i = 0; i < IDS.length; i++) {
            assertFalse(selected(scene, i));
        }

        assertEquals(GameSettings.defaults(), repository().load());
    }
}
