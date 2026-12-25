package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GameThemeTest {

    @TempDir
    Path directory;

    private SettingsRepository repository() {
        return new SettingsRepository(
                directory.resolve("settings.properties"));
    }

    @Test
    void defaultThemeIsClassicPastel() {
        assertEquals(
                GameTheme.CLASSIC_PASTEL,
                GameSettings.defaults().theme());

        assertEquals(
                GameTheme.CLASSIC_PASTEL,
                new GameSettings(true, 70,
                        AnimationSpeed.NORMAL).theme());
    }

    @Test
    void fourThemesAreAvailable() {
        assertEquals(4, GameTheme.values().length);

        for (GameTheme theme : GameTheme.values()) {
            assertFalse(theme.getDisplayName().isBlank());
        }
    }

    @Test
    void changingThemePreservesOtherSettings() {
        GameSettings original = new GameSettings(
                false, 35,
                AnimationSpeed.FAST,
                TurnTimerOption.SECONDS_60);

        GameSettings changed =
                original.withTheme(GameTheme.MIDNIGHT);

        assertEquals(GameTheme.MIDNIGHT, changed.theme());
        assertEquals(original.soundEnabled(),
                changed.soundEnabled());
        assertEquals(original.volume(), changed.volume());
        assertEquals(original.animationSpeed(),
                changed.animationSpeed());
        assertEquals(original.turnTimer(),
                changed.turnTimer());

        assertEquals(GameTheme.CLASSIC_PASTEL,
                original.theme());
    }

    @Test
    void otherSettingsPreserveSelectedTheme() {
        GameSettings settings = GameSettings.defaults()
                .withTheme(GameTheme.SAFARI_ADVENTURE)
                .withSoundEnabled(false)
                .withVolume(25)
                .withAnimationSpeed(AnimationSpeed.FAST)
                .withTurnTimer(TurnTimerOption.OFF);

        assertEquals(GameTheme.SAFARI_ADVENTURE,
                settings.theme());
    }

    @Test
    void everyThemeSurvivesRestart() throws IOException {
        for (GameTheme theme : GameTheme.values()) {
            GameSettings settings =
                    GameSettings.defaults().withTheme(theme);

            repository().save(settings);

            assertEquals(settings, repository().load());
        }
    }

    @Test
    void missingThemeInOldSettingsUsesDefault()
            throws IOException {

        Files.writeString(repository().getFile(),
                "settings.version=1\n"
                + "sound.enabled=false\n"
                + "sound.volume=40\n");

        GameSettings loaded = repository().load();

        assertEquals(GameTheme.CLASSIC_PASTEL,
                loaded.theme());
        assertFalse(loaded.soundEnabled());
        assertEquals(40, loaded.volume());
    }

    @Test
    void invalidThemeFallsBackToDefault()
            throws IOException {

        Files.writeString(repository().getFile(),
                "settings.version=1\n"
                + "appearance.theme=UNKNOWN_THEME\n"
                + "sound.volume=20\n");

        GameSettings loaded = repository().load();

        assertEquals(GameTheme.CLASSIC_PASTEL,
                loaded.theme());
        assertEquals(20, loaded.volume());
    }

    @Test
    void themeChangesNotifyListenersAndPersist() {
        SettingsService service =
                new SettingsService(repository());

        List<GameTheme> changes = new ArrayList<>();

        service.addListener(
                settings -> changes.add(settings.theme()));

        service.setTheme(GameTheme.OCEAN_BREEZE);

        assertEquals(
                List.of(GameTheme.CLASSIC_PASTEL,
                        GameTheme.OCEAN_BREEZE),
                changes);

        assertEquals(GameTheme.OCEAN_BREEZE,
                repository().load().theme());
    }

    @Test
    void resetRestoresDefaultTheme() {
        SettingsService service =
                new SettingsService(repository());

        service.setTheme(GameTheme.MIDNIGHT);
        service.resetToDefaults();

        assertEquals(GameTheme.CLASSIC_PASTEL,
                service.getSettings().theme());

        assertEquals(GameTheme.CLASSIC_PASTEL,
                repository().load().theme());
    }

    @Test
    void nullThemeIsRejected() {
        assertThrows(NullPointerException.class,
                () -> GameSettings.defaults().withTheme(null));
    }
}