package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Assignment 7, Bonus 3: preferences, persistence and the sound system. */
class SettingsTest {

    @TempDir
    Path dir;

    private SettingsRepository repository() {
        return new SettingsRepository(dir.resolve("settings.properties"));
    }

    private static final class RecordingOutput implements SoundOutput {
        final List<SoundEffect> played = new ArrayList<>();
        final List<Double> volumes = new ArrayList<>();

        @Override
        public void play(SoundEffect effect, double volume) {
            played.add(effect);
            volumes.add(volume);
        }
    }

    // ------------------------------------------------------- GameSettings

    @Test
    void defaultsAreSoundOnSeventyPercentNormal() {
        GameSettings d = GameSettings.defaults();
        assertTrue(d.soundEnabled());
        assertEquals(70, d.volume());
        assertEquals(AnimationSpeed.NORMAL, d.animationSpeed());
    }

    @Test
    void volumeOutsideRangeIsRejectedOrClamped() {
        assertThrows(IllegalArgumentException.class,
                () -> new GameSettings(true, 101, AnimationSpeed.NORMAL));
        assertThrows(IllegalArgumentException.class,
                () -> new GameSettings(true, -1, AnimationSpeed.NORMAL));
        assertEquals(100, GameSettings.defaults().withVolume(500).volume());
        assertEquals(0, GameSettings.defaults().withVolume(-5).volume());
    }

    @Test
    void fastIsFasterThanNormal() {
        assertTrue(AnimationSpeed.FAST.getFactor()
                > AnimationSpeed.NORMAL.getFactor());
    }

    @Test
    void silentWhenMutedOrAtZeroVolume() {
        assertFalse(GameSettings.defaults().withSoundEnabled(false).isAudible());
        assertFalse(GameSettings.defaults().withVolume(0).isAudible());
        assertTrue(GameSettings.defaults().isAudible());
    }

    // --------------------------------------------------------- repository

    @Test
    void missingFileGivesDefaults() {
        assertEquals(GameSettings.defaults(), repository().load());
    }

    @Test
    void savedSettingsAreReadBackByANewRepository() throws IOException {
        GameSettings chosen = new GameSettings(false, 35, AnimationSpeed.FAST);
        repository().save(chosen);
        assertEquals(chosen, repository().load());
    }

    @Test
    void garbageFileGivesDefaults() throws IOException {
        Files.writeString(dir.resolve("settings.properties"),
                "\u0000\u0001 not a properties file ===");
        assertEquals(GameSettings.defaults(), repository().load());
    }

    @Test
    void invalidValuesFallBackIndividually() throws IOException {
        Files.writeString(dir.resolve("settings.properties"),
                "settings.version=1\nsound.enabled=maybe\n"
                        + "sound.volume=900\nanimation.speed=FAST\n");
        GameSettings loaded = repository().load();
        assertTrue(loaded.soundEnabled());
        assertEquals(70, loaded.volume());
        assertEquals(AnimationSpeed.FAST, loaded.animationSpeed());
    }

    @Test
    void otherVersionIsIgnored() throws IOException {
        Files.writeString(dir.resolve("settings.properties"),
                "settings.version=99\nsound.enabled=false\n");
        assertEquals(GameSettings.defaults(), repository().load());
    }

    @Test
    void saveLeavesNoTemporaryFileBehind() throws IOException {
        repository().save(GameSettings.defaults().withVolume(10));
        try (var files = Files.list(dir)) {
            assertEquals(List.of("settings.properties"),
                    files.map(p -> p.getFileName().toString()).toList());
        }
    }

    // ------------------------------------------------------------ service

    @Test
    void serviceStartsWithSavedValuesAndNotifiesListeners() throws IOException {
        repository().save(new GameSettings(true, 20, AnimationSpeed.FAST));
        SettingsService service = new SettingsService(repository());
        assertEquals(20, service.getSettings().volume());

        List<GameSettings> seen = new ArrayList<>();
        service.addListener(seen::add);
        service.setSoundEnabled(false);
        assertEquals(2, seen.size());   // initial value + the change
        assertFalse(seen.get(1).soundEnabled());
    }

    @Test
    void everyChangeIsPersistedAndSurvivesRestart() {
        SettingsService service = new SettingsService(repository());
        service.setSoundEnabled(false);
        service.setVolume(15, true);
        service.setAnimationSpeed(AnimationSpeed.FAST);

        GameSettings reopened = new SettingsService(repository()).getSettings();
        assertEquals(new GameSettings(false, 15, AnimationSpeed.FAST), reopened);
    }

    @Test
    void draggingVolumeDoesNotWriteUntilPersisted() {
        SettingsService service = new SettingsService(repository());
        service.setVolume(40, false);
        assertFalse(Files.exists(dir.resolve("settings.properties")));
        service.persist();
        assertEquals(40, repository().load().volume());
    }

    @Test
    void resetToDefaultsRestoresAndPersistsEverything() {
        SettingsService service = new SettingsService(repository());
        service.setSoundEnabled(false);
        service.setVolume(5, true);
        service.setAnimationSpeed(AnimationSpeed.FAST);
        service.resetToDefaults();
        assertEquals(GameSettings.defaults(), service.getSettings());
        assertEquals(GameSettings.defaults(), repository().load());
    }

    @Test
    void unchangedValueDoesNotNotifyAgain() {
        SettingsService service = new SettingsService(repository());
        List<GameSettings> seen = new ArrayList<>();
        service.addListener(seen::add);
        service.setVolume(70, true);
        assertEquals(1, seen.size());
    }

    @Test
    void failedSaveIsReportedAndKeepsTheChangeInMemory() throws IOException {
        Path blocker = dir.resolve("blocker");
        Files.writeString(blocker, "a file, not a folder");
        SettingsService service = new SettingsService(
                new SettingsRepository(blocker.resolve("settings.properties")));
        assertNull(service.getLastSaveError());
        service.setSoundEnabled(false);
        assertNotNull(service.getLastSaveError());
        assertFalse(service.getSettings().soundEnabled());
    }

    // -------------------------------------------------------------- sound

    @Test
    void gameEventsPlayTheMatchingSounds() {
        SettingsService service = new SettingsService(repository());
        RecordingOutput out = new RecordingOutput();
        SoundManager manager = new SoundManager(service, out);
        manager.onDiceRolled(null, 4);
        manager.onPieceMoved(null);
        manager.onPieceCaptured(null, null);
        manager.onQuestionAnswered(null, true);
        manager.onQuestionAnswered(null, false);
        manager.onSurpriseTriggered(null);
        assertEquals(List.of(SoundEffect.DICE_ROLL, SoundEffect.PIECE_MOVE,
                SoundEffect.CAPTURE, SoundEffect.CORRECT_ANSWER,
                SoundEffect.WRONG_ANSWER, SoundEffect.SURPRISE), out.played);
    }

    @Test
    void nothingPlaysWhenSoundIsOffOrVolumeIsZero() {
        SettingsService service = new SettingsService(repository());
        RecordingOutput out = new RecordingOutput();
        SoundManager manager = new SoundManager(service, out);
        service.setSoundEnabled(false);
        manager.play(SoundEffect.CAPTURE);
        service.setSoundEnabled(true);
        service.setVolume(0, true);
        manager.play(SoundEffect.CAPTURE);
        assertTrue(out.played.isEmpty());
    }

    @Test
    void volumeSettingIsPassedToTheOutput() {
        SettingsService service = new SettingsService(repository());
        RecordingOutput out = new RecordingOutput();
        SoundManager manager = new SoundManager(service, out);
        service.setVolume(25, true);
        manager.play(SoundEffect.VICTORY);
        assertEquals(0.25, out.volumes.get(0), 1e-9);
    }

    @Test
    void pcmScalingChangesLoudnessOnly() {
        byte[] pcm = {(byte) 0xE8, 0x03, (byte) 0x18, (byte) 0xFC}; // 1000, -1000
        assertArrayEquals(pcm, PcmVolume.scale(pcm, 1.0));
        byte[] half = PcmVolume.scale(pcm, 0.5);
        assertEquals(500, (short) ((half[0] & 0xFF) | (half[1] << 8)));
        assertEquals(-500, (short) ((half[2] & 0xFF) | (half[3] << 8)));
        assertArrayEquals(new byte[4], PcmVolume.scale(pcm, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> PcmVolume.scale(pcm, 1.5));
    }

    @Test
    void everySoundEffectIsPackagedAndDecodable() throws Exception {
        for (SoundEffect effect : SoundEffect.values()) {
            try (InputStream in = SoundEffect.class
                    .getResourceAsStream(effect.getResourcePath())) {
                assertNotNull(in, "Missing resource for " + effect);
                try (AudioInputStream audio = AudioSystem.getAudioInputStream(
                        new java.io.BufferedInputStream(in))) {
                    assertTrue(audio.getFrameLength() > 0, effect.toString());
                }
            }
        }
    }
}
