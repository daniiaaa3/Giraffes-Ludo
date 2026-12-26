package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AccessibilitySettingsTest {

    @TempDir
    Path directory;

    private SettingsRepository repository() {
        return new SettingsRepository(
                directory.resolve("settings.properties"));
    }

    private AccessibilitySettings allEnabled() {
        return new AccessibilitySettings(
                true, true, true, true, true);
    }

    @Test
    void allOptionsDisabledByDefault() {
        assertEquals(
                new AccessibilitySettings(false, false, false, false, false),
                GameSettings.defaults().accessibility());
    }

    @Test
    void oldConstructorsRemainCompatible() {
        assertEquals(AccessibilitySettings.defaults(),
                new GameSettings(true, 70,
                        AnimationSpeed.NORMAL).accessibility());

        assertEquals(AccessibilitySettings.defaults(),
                new GameSettings(true, 70, AnimationSpeed.NORMAL,
                        TurnTimerOption.OFF).accessibility());

        assertEquals(AccessibilitySettings.defaults(),
                new GameSettings(true, 70, AnimationSpeed.NORMAL,
                        TurnTimerOption.OFF,
                        GameTheme.MIDNIGHT).accessibility());
    }

    @Test
    void optionsAreIndependentAndImmutable() {
        AccessibilitySettings original = AccessibilitySettings.defaults();

        AccessibilitySettings updated = original
                .withPlayerSymbols(true)
                .withHighContrast(true)
                .withLargeText(true)
                .withKeyboardNavigation(true)
                .withReducedMotion(true);

        assertEquals(allEnabled(), updated);
        assertEquals(AccessibilitySettings.defaults(), original);

        assertEquals(
                new AccessibilitySettings(true, false, true, true, true),
                updated.withHighContrast(false));
    }

    @Test
    void accessibilityPreservesOtherSettings() {
        GameSettings original = GameSettings.defaults()
                .withSoundEnabled(false)
                .withVolume(35)
                .withAnimationSpeed(AnimationSpeed.FAST)
                .withTurnTimer(TurnTimerOption.OFF)
                .withTheme(GameTheme.MIDNIGHT);

        GameSettings updated = original.withAccessibility(allEnabled());

        assertFalse(updated.soundEnabled());
        assertEquals(35, updated.volume());
        assertEquals(AnimationSpeed.FAST, updated.animationSpeed());
        assertEquals(TurnTimerOption.OFF, updated.turnTimer());
        assertEquals(GameTheme.MIDNIGHT, updated.theme());
        assertEquals(allEnabled(), updated.accessibility());
    }

    @Test
    void otherPreferencesPreserveAccessibility() {
        GameSettings settings = GameSettings.defaults()
                .withAccessibility(allEnabled())
                .withSoundEnabled(false)
                .withVolume(20)
                .withAnimationSpeed(AnimationSpeed.FAST)
                .withTurnTimer(TurnTimerOption.OFF)
                .withTheme(GameTheme.OCEAN_BREEZE);

        assertEquals(allEnabled(), settings.accessibility());
    }

    @Test
    void allThirtyTwoCombinationsSurviveRestart() throws IOException {
        for (int mask = 0; mask < 32; mask++) {
            AccessibilitySettings preferences =
                    new AccessibilitySettings(
                            (mask & 1) != 0,
                            (mask & 2) != 0,
                            (mask & 4) != 0,
                            (mask & 8) != 0,
                            (mask & 16) != 0);

            GameSettings settings = GameSettings.defaults()
                    .withTheme(GameTheme.SAFARI_ADVENTURE)
                    .withAccessibility(preferences);

            repository().save(settings);
            assertEquals(settings, repository().load());
        }
    }

    @Test
    void oldSettingsFilesRemainCompatible() throws IOException {
        Files.write(repository().getFile(), List.of(
                "settings.version=1",
                "sound.volume=35",
                "appearance.theme=MIDNIGHT"));

        GameSettings loaded = repository().load();

        assertEquals(35, loaded.volume());
        assertEquals(GameTheme.MIDNIGHT, loaded.theme());
        assertEquals(AccessibilitySettings.defaults(),
                loaded.accessibility());
    }

    @Test
    void invalidValuesFallBackIndividually() throws IOException {
        Files.write(repository().getFile(), List.of(
                "settings.version=1",
                "accessibility.player.symbols=true",
                "accessibility.high.contrast=invalid",
                "accessibility.large.text=true"));

        assertEquals(
                new AccessibilitySettings(true, false, true, false, false),
                repository().load().accessibility());
    }

    @Test
    void serviceNotifiesAndPersistsOnlyChangedSettings() {
        SettingsService service = new SettingsService(repository());
        List<AccessibilitySettings> seen = new ArrayList<>();

        service.addListener(settings ->
                seen.add(settings.accessibility()));

        service.setAccessibility(allEnabled());
        service.setAccessibility(allEnabled());

        assertEquals(
                List.of(AccessibilitySettings.defaults(), allEnabled()),
                seen);

        assertEquals(allEnabled(), repository().load().accessibility());
    }

    @Test
    void resetAndNullValidation() {
        SettingsService service = new SettingsService(repository());

        assertThrows(NullPointerException.class,
                () -> service.setAccessibility(null));

        service.setAccessibility(allEnabled());
        service.resetToDefaults();

        assertEquals(GameSettings.defaults(), service.getSettings());
        assertEquals(GameSettings.defaults(), repository().load());
    }
}
