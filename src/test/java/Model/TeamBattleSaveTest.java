package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import org.junit.jupiter.api.Test;

class TeamBattleSaveTest {
    private static final Instant TIME = Instant.parse("2026-12-27T12:00:00Z");
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private static final TeamBattleRules RULES = new TeamBattleRules(
            "Golden Giraffes", List.of(A1, A2), "Royal Lions", List.of(B1, B2));

    private GameState game(GameDifficulty difficulty) {
        return GameState.forTeamBattle(RULES, new Random(7) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
    }

    @Test void storesStableIdentityTimestampAndSettings() {
        UUID id = UUID.randomUUID();
        GameState game = game(GameDifficulty.HARD);
        game.setTurnTimer(TurnTimerOption.SECONDS_60, 23000);
        TeamBattleSave save = TeamBattleSave.capture(id, game, TIME);
        assertEquals(id, save.id());
        assertEquals(TIME, save.savedAt());
        assertEquals(GameDifficulty.HARD, save.difficulty());
        assertEquals(TurnTimerOption.SECONDS_60, save.turnTimer());
        assertEquals(23000L, save.restoreGame().getTurnTimerRemainingMillis());
    }

    @Test void restoredGamesAreIndependentAndRetainTeams() {
        GameState original = game(GameDifficulty.EASY);
        TeamBattleSave save = TeamBattleSave.capture(UUID.randomUUID(), original, TIME);
        GameState first = save.restoreGame();
        GameState second = save.restoreGame();
        assertNotSame(first, second);
        first.forfeitTurn(A1);
        assertEquals(B1, first.getActivePlayer());
        assertEquals(A1, second.getActivePlayer());
        assertEquals(A1, original.getActivePlayer());
        assertEquals(A2, second.getTeamBattleRules().orElseThrow().partnerOf(A1));
    }

    @Test void canUpdateSameIdentityAtLaterCheckpoint() {
        UUID id = UUID.randomUUID();
        GameState game = game(GameDifficulty.EASY);
        TeamBattleSave first = TeamBattleSave.capture(id, game, TIME);
        game.forfeitTurn(A1);
        TeamBattleSave later = TeamBattleSave.capture(id, game, TIME.plusSeconds(30));
        assertEquals(first.id(), later.id());
        assertEquals(A1, first.restoreGame().getActivePlayer());
        assertEquals(B1, later.restoreGame().getActivePlayer());
        assertEquals(1, later.restoreGame().getCompletedTurns(A1));
    }

    @Test void refusesOrdinaryGame() {
        GameState ordinary = GameState.forDifficulty(RULES.getTurnOrder(),
                new Random(7), GameDifficulty.EASY);
        assertThrows(IllegalStateException.class,
                () -> TeamBattleSave.capture(UUID.randomUUID(), ordinary, TIME));
    }

    @Test void refusesUnsettledDiceRoll() {
        GameState game = game(GameDifficulty.EASY);
        assertEquals(TurnRollRules.Outcome.MOVE_REQUIRED, game.recordRoll(A1, 6));
        assertThrows(IllegalStateException.class,
                () -> TeamBattleSave.capture(UUID.randomUUID(), game, TIME));
    }

    @Test void rejectsMissingMetadata() {
        TeamBattleCheckpoint c = game(GameDifficulty.EASY).createTeamBattleCheckpoint();
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleSave(null, c, TIME));
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleSave(UUID.randomUUID(), null, TIME));
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleSave(UUID.randomUUID(), c, null));
        assertThrows(IllegalArgumentException.class, () -> TeamBattleSave.capture(UUID.randomUUID(), null, TIME));
    }

    @Test void restoresFinishedPlayerAsAssistantRatherThanRemovingThem() {
        GameState game = game(GameDifficulty.EASY);
        int finish = game.getFinishSteps(A1.color());
        for (Piece piece : game.getPieces(A1)) game.placeAt(piece, finish);
        TeamBattleSave save = TeamBattleSave.capture(UUID.randomUUID(), game, TIME);
        GameState restored = save.restoreGame();
        assertTrue(restored.isAssisting(A1));
        assertEquals(A2, restored.getControlledPlayer(A1).orElseThrow());
        assertEquals(4, restored.getFinishedPieceCount(A1));
        assertEquals(TurnRollRules.Outcome.MOVE_REQUIRED, restored.recordRoll(A1, 6));
        assertEquals(restored.getPieces(A2), restored.getSelectablePieces());
    }
}
