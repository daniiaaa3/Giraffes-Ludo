package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/** Turn forfeits, saved timer state and the timer setting. */
class TurnTimerGameStateTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    @TempDir
    java.nio.file.Path dir;

    private static List<PlayerEntry> players() {
        return List.of(new PlayerEntry("Marwa", PlayerColor.RED),
                new PlayerEntry("Dania", PlayerColor.BLUE),
                new PlayerEntry("Nay", PlayerColor.GREEN));
    }

    /** The player who follows {@code player} in turn order. */
    private static PlayerEntry after(PlayerEntry player) {
        List<PlayerEntry> all = players();
        return all.get((all.indexOf(player) + 1) % all.size());
    }

    private static GameState game(GameDifficulty difficulty) {
        return GameState.forDifficulty(players(), new Random(3), difficulty);
    }

    @Test
    void forfeitingEndsTheTurnExactlyOnceAndCountsIt() {
        GameState game = game(GameDifficulty.EASY);
        PlayerEntry first = game.getActivePlayer();

        PlayerEntry next = game.forfeitTurn(first);

        assertEquals(after(first), next);
        assertEquals(next, game.getActivePlayer());
        assertEquals(1, game.getCompletedTurns(first),
                "a timed-out turn is a completed turn (challenge turn counting)");
        assertTrue(game.isAwaitingRoll());
        // A second timeout for the same player is refused, not applied twice.
        assertThrows(IllegalStateException.class,
                () -> game.forfeitTurn(first));
        assertEquals(next, game.getActivePlayer());
    }

    @Test
    void forfeitingAfterARollDropsThePendingMoveOnEveryDifficulty() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState game = game(difficulty);
            PlayerEntry me = game.getActivePlayer();
            // Roll a 6 so a piece can leave the castle: a move is pending.
            if (difficulty == GameDifficulty.EASY) {
                game.recordRoll(me, 6);
            } else {
                game.recordAdvancedRoll(me, 6, 2);
            }
            assertTrue(game.isAwaitingMove(), difficulty.name());

            game.forfeitTurn(me);

            assertFalse(game.isAwaitingMove(), difficulty.name());
            assertEquals(0, game.getPendingRoll(), difficulty.name());
            assertEquals(0, game.getConsecutiveSixes(), "the six streak ends");
            assertFalse(game.isBonusRollPending(), "the extra roll is dropped");
            assertEquals(after(me), game.getActivePlayer());
        }
    }

    @Test
    void anExtraRollIsDroppedWhenItsTimeRunsOut() {
        GameState game = game(GameDifficulty.EASY);
        PlayerEntry me = game.getActivePlayer();
        // With every piece at home a six has a legal move; move it, then the
        // bonus roll is waiting.
        game.recordRoll(me, 6);
        game.movePiece(me, game.getSelectablePieces().get(0));
        assertTrue(game.isBonusRollPending());

        game.forfeitTurn(me);

        assertEquals(after(me), game.getActivePlayer());
        assertFalse(game.isBonusRollPending());
    }

    @Test
    void forfeitingForTheWrongPlayerIsRefused() {
        GameState game = game(GameDifficulty.EASY);
        PlayerEntry notActive = after(game.getActivePlayer());
        assertThrows(IllegalStateException.class,
                () -> game.forfeitTurn(notActive));
    }

    @Test
    void theTimerSettingsSurviveSaveAndResume() throws Exception {
        GameState game = game(GameDifficulty.MEDIUM);
        game.setTurnTimer(TurnTimerOption.SECONDS_60, 23_400);

        String text = GameSnapshotCodec.encode(game.createSnapshot(), NOW);
        GameState resumed = GameState.restore(GameSnapshotCodec.decode(text));

        assertEquals(60, resumed.getTurnTimerSeconds());
        assertEquals(23_400, resumed.getTurnTimerRemainingMillis());
    }

    @Test
    void aSaveWithoutTimerDataResumesWithoutATimer() throws Exception {
        GameState game = game(GameDifficulty.EASY);
        game.setTurnTimer(TurnTimerOption.SECONDS_30, 5_000);
        String text = GameSnapshotCodec.encode(game.createSnapshot(), NOW);

        Properties p = new Properties();
        p.load(new java.io.StringReader(text));
        p.keySet().removeIf(k -> k.toString().startsWith("timer."));
        var checksum = GameSnapshotCodec.class
                .getDeclaredMethod("checksum", Properties.class);
        checksum.setAccessible(true);
        p.setProperty(GameSnapshotCodec.CHECKSUM_KEY,
                (String) checksum.invoke(null, p));
        java.io.StringWriter legacy = new java.io.StringWriter();
        p.store(legacy, null);

        GameState resumed = GameState.restore(
                GameSnapshotCodec.decode(legacy.toString()));
        assertEquals(0, resumed.getTurnTimerSeconds());
        assertEquals(0, resumed.getTurnTimerRemainingMillis());
    }

    @Test
    void anImpossibleSavedTimerIsTreatedAsOffNotAsAnError() {
        GameState game = game(GameDifficulty.EASY);
        GameSnapshot s = game.createSnapshot();
        GameSnapshot odd = new GameSnapshot(s.difficulty(), s.players(),
                s.activeIndex(), s.finishedPlayers(), s.skippedPlayers(),
                s.consecutiveSixes(), s.bonusRollPending(), s.ranking(),
                s.elapsedMillis(), s.pieces(), s.safeSquares(),
                s.surpriseSquares(), s.questionSquares(), 45, 9_999_999);
        assertEquals(0, odd.turnTimerSeconds());
        assertEquals(0, odd.turnTimerRemainingMillis());
        GameSnapshot tooMuch = new GameSnapshot(s.difficulty(), s.players(),
                s.activeIndex(), s.finishedPlayers(), s.skippedPlayers(),
                s.consecutiveSixes(), s.bonusRollPending(), s.ranking(),
                s.elapsedMillis(), s.pieces(), s.safeSquares(),
                s.surpriseSquares(), s.questionSquares(), 30, 9_999_999);
        assertEquals(30_000, tooMuch.turnTimerRemainingMillis());
    }

    @Test
    void theTimerSettingIsRememberedAndOldSettingsFilesStillLoad()
            throws Exception {
        SettingsRepository repository =
                new SettingsRepository(dir.resolve("settings.properties"));
        repository.save(GameSettings.defaults()
                .withTurnTimer(TurnTimerOption.SECONDS_90).withVolume(40));

        GameSettings loaded = repository.load();
        assertEquals(TurnTimerOption.SECONDS_90, loaded.turnTimer());
        assertEquals(40, loaded.volume());

        // A file from before the timer existed, and a damaged value.
        java.nio.file.Files.writeString(dir.resolve("settings.properties"),
                "settings.version=1\nsound.enabled=false\nsound.volume=10\n"
                + "animation.speed=FAST\n");
        assertEquals(TurnTimerOption.SECONDS_30, repository.load().turnTimer(),
                "no saved choice: the 30 second default applies");
        java.nio.file.Files.writeString(dir.resolve("settings.properties"),
                "settings.version=1\nturn.timer=SECONDS_1000\n");
        assertEquals(TurnTimerOption.SECONDS_30, repository.load().turnTimer());
        // An intentional Off is a saved choice and is never replaced.
        repository.save(GameSettings.defaults().withTurnTimer(TurnTimerOption.OFF));
        assertEquals(TurnTimerOption.OFF, repository.load().turnTimer());
        assertEquals(TurnTimerOption.SECONDS_30, GameSettings.defaults().turnTimer());
    }

    @Test
    void theTimeoutIsOneOfTheNineSoundEffects() {
        assertEquals(9, SoundEffect.values().length);
        assertEquals("/sounds/turn-timeout.wav",
                SoundEffect.TURN_TIMEOUT.getResourcePath());
        assertTrue(SoundEffect.class.getResource(
                SoundEffect.TURN_TIMEOUT.getResourcePath()) != null);
    }

    private static final class Recorder implements SoundOutput {
        final List<SoundEffect> played = new java.util.ArrayList<>();
        final List<Double> volumes = new java.util.ArrayList<>();

        @Override
        public void play(SoundEffect effect, double volume) {
            played.add(effect);
            volumes.add(volume);
        }
    }

    @Test
    void theTimeoutSoundFollowsTheMuteAndVolumeSettings() {
        SettingsService service = new SettingsService(
                new SettingsRepository(dir.resolve("sound.properties")));
        Recorder out = new Recorder();
        SoundManager sound = new SoundManager(service, out);
        PlayerEntry player = players().get(0);

        service.setVolume(40, true);
        sound.onTurnTimedOut(player);
        assertEquals(List.of(SoundEffect.TURN_TIMEOUT), out.played);
        assertEquals(0.4, out.volumes.get(0), 1e-9);

        service.setSoundEnabled(false);
        sound.onTurnTimedOut(player);
        service.setSoundEnabled(true);
        service.setVolume(0, true);
        sound.onTurnTimedOut(player);
        assertEquals(1, out.played.size(), "muted or silent: nothing plays");
    }
}
