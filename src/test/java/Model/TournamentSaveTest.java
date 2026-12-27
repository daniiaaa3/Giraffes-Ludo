package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TournamentSession.Phase;
import Model.TurnRollRules.Outcome;
import org.junit.jupiter.api.Test;

class TournamentSaveTest {
    private static final PlayerEntry A = new PlayerEntry("Yara", PlayerColor.RED, PlayerAvatar.FOX);
    private static final PlayerEntry B = new PlayerEntry("Nay", PlayerColor.BLUE);
    private static final List<PlayerEntry> PLAYERS = List.of(A, B);
    private static final Instant SAVED_AT = Instant.parse("2026-12-27T10:00:00Z");

    private TournamentSession tournament(GameDifficulty difficulty) {
        return new TournamentSession(PLAYERS, difficulty, 3);
    }

    private GameState board(List<PlayerEntry> players, GameDifficulty difficulty,
                            TurnTimerOption timer) {
        GameState game = GameState.forDifficulty(players, new Random(42), difficulty);
        game.setTurnTimer(timer, timer.isOn() ? 17000 : 0);
        return game;
    }

    private void finishRound(TournamentSession s) {
        s.recordRound(s.startRound(), new GameResult(PLAYERS, s.getDifficulty(),
                Duration.ofMinutes(4), Instant.EPOCH));
    }

    @Test void capturesAndRestoresActiveRoundAcrossAllDifficulties() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            TournamentSession s = tournament(difficulty);
            finishRound(s);
            s.startRound();
            GameState game = board(PLAYERS, difficulty, TurnTimerOption.SECONDS_60);
            TournamentSave save = TournamentSave.captureActive(
                    s, TurnTimerOption.SECONDS_60, game, SAVED_AT);
            GameSnapshot original = save.activeRoundSnapshot();
            TournamentSession restored = save.restoreTournament();
            GameState resumed = save.restoreActiveRound().orElseThrow();
            GameSnapshot rebuilt = resumed.createSnapshot();

            assertEquals(s.getId(), restored.getId());
            assertEquals(s.getStandings(), restored.getStandings());
            assertEquals(Phase.PLAYING, restored.getPhase());
            assertEquals(2, save.nextRoundNumber());
            assertEquals(SAVED_AT, save.savedAt());
            assertEquals(original.difficulty(), rebuilt.difficulty());
            assertEquals(original.players(), rebuilt.players());
            assertEquals(original.activeIndex(), rebuilt.activeIndex());
            assertEquals(original.pieces(), rebuilt.pieces());
            assertEquals(original.safeSquares(), rebuilt.safeSquares());
            assertEquals(original.questionSquares(), rebuilt.questionSquares());
            assertEquals(original.surpriseSquares(), rebuilt.surpriseSquares());
            assertEquals(60, resumed.getTurnTimerSeconds());
            assertEquals(17000, resumed.getTurnTimerRemainingMillis());
            assertTrue(rebuilt.elapsedMillis() >= original.elapsedMillis());
        }
    }

    @Test void preservesActualPieceMovement() {
        TournamentSession s = tournament(GameDifficulty.EASY);
        s.startRound();
        GameState game = board(PLAYERS, GameDifficulty.EASY, TurnTimerOption.OFF);
        PlayerEntry active = game.getActivePlayer();
        assertEquals(Outcome.MOVE_REQUIRED, game.recordRoll(active, 6));
        game.movePiece(active, game.getSelectablePieces().get(0));
        assertTrue(game.isSaveCheckpoint());
        TournamentSave save = TournamentSave.captureActive(s, TurnTimerOption.OFF, game, SAVED_AT);
        GameState restored = save.restoreActiveRound().orElseThrow();
        assertEquals(game.createSnapshot().pieces(), restored.createSnapshot().pieces());
        assertEquals(game.getActivePlayer(), restored.getActivePlayer());
        assertEquals(game.isBonusRollPending(), restored.isBonusRollPending());
    }

    @Test void capturesBetweenRoundsWithoutCreatingABoard() {
        TournamentSession s = tournament(GameDifficulty.HARD);
        finishRound(s);
        TournamentSave save = TournamentSave.captureBetweenRounds(s, TurnTimerOption.SECONDS_90, SAVED_AT);
        assertNull(save.activeRoundSnapshot());
        assertTrue(save.restoreActiveRound().isEmpty());
        assertEquals(TurnTimerOption.SECONDS_90, save.turnTimer());
        TournamentSession restored = save.restoreTournament();
        assertEquals(Phase.BETWEEN_ROUNDS, restored.getPhase());
        assertEquals(1, restored.getCompletedRounds());
        assertEquals(s.getStandings(), restored.getStandings());
        assertEquals(2, restored.startRound());
    }

    @Test void rejectsMissingBoardAndUnexpectedBoard() {
        TournamentSession s = tournament(GameDifficulty.EASY);
        finishRound(s);
        GameState game = board(PLAYERS, GameDifficulty.EASY, TurnTimerOption.OFF);
        assertThrows(IllegalArgumentException.class, () ->
                new TournamentSave(s.createCheckpoint(), TurnTimerOption.OFF, game.createSnapshot(), SAVED_AT));
        s.startRound();
        assertThrows(IllegalArgumentException.class, () ->
                new TournamentSave(s.createCheckpoint(), TurnTimerOption.OFF, null, SAVED_AT));
    }

    @Test void rejectsMismatchingPlayersDifficultyAndTimer() {
        TournamentSession s = tournament(GameDifficulty.EASY);
        s.startRound();
        List<PlayerEntry> changed = List.of(new PlayerEntry("Other", PlayerColor.RED), B);
        List<PlayerEntry> avatars = List.of(new PlayerEntry("Yara", PlayerColor.RED, PlayerAvatar.LION), B);
        for (GameState game : List.of(
                board(changed, GameDifficulty.EASY, TurnTimerOption.OFF),
                board(avatars, GameDifficulty.EASY, TurnTimerOption.OFF),
                board(List.of(B,A), GameDifficulty.EASY, TurnTimerOption.OFF),
                board(PLAYERS, GameDifficulty.HARD, TurnTimerOption.OFF),
                board(PLAYERS, GameDifficulty.EASY, TurnTimerOption.SECONDS_30))) {
            assertThrows(IllegalArgumentException.class, () ->
                    TournamentSave.captureActive(s, TurnTimerOption.OFF, game, SAVED_AT));
        }
    }

    @Test void refusesToCaptureWhileWaitingForPieceSelection() {
        TournamentSession s = tournament(GameDifficulty.EASY);
        s.startRound();
        GameState game = board(PLAYERS, GameDifficulty.EASY, TurnTimerOption.OFF);
        assertEquals(Outcome.MOVE_REQUIRED, game.recordRoll(game.getActivePlayer(), 6));
        assertThrows(IllegalStateException.class, () ->
                TournamentSave.captureActive(s, TurnTimerOption.OFF, game, SAVED_AT));
    }

    @Test void rejectsWrongPhaseAndMissingMetadata() {
        TournamentSession s = tournament(GameDifficulty.EASY);
        GameState game = board(PLAYERS, GameDifficulty.EASY, TurnTimerOption.OFF);
        assertThrows(IllegalStateException.class, () ->
                TournamentSave.captureActive(s, TurnTimerOption.OFF, game, SAVED_AT));
        assertThrows(IllegalStateException.class, () ->
                TournamentSave.captureBetweenRounds(s, TurnTimerOption.OFF, SAVED_AT));
        s.startRound();
        assertThrows(IllegalStateException.class, () ->
                TournamentSave.captureBetweenRounds(s, TurnTimerOption.OFF, SAVED_AT));
        assertThrows(IllegalArgumentException.class, () ->
                new TournamentSave(s.createCheckpoint(), null, game.createSnapshot(), SAVED_AT));
        assertThrows(IllegalArgumentException.class, () ->
                new TournamentSave(s.createCheckpoint(), TurnTimerOption.OFF, game.createSnapshot(), null));
    }

    @Test void restoredSessionsAreIndependentAndDoNotAwardPointsTwice() {
        TournamentSession s = tournament(GameDifficulty.EASY);
        finishRound(s);
        TournamentSave save = TournamentSave.captureBetweenRounds(s, TurnTimerOption.OFF, SAVED_AT);
        TournamentSession first = save.restoreTournament();
        TournamentSession second = save.restoreTournament();
        finishRound(first);
        assertEquals(2, first.getCompletedRounds());
        assertEquals(1, second.getCompletedRounds());
        assertEquals(1, s.getCompletedRounds());
        assertEquals(1, save.checkpoint().rounds().size());
    }
}
