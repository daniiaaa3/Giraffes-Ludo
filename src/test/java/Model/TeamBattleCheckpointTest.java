package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules.TeamId;
import Model.TurnRollRules.Outcome;
import org.junit.jupiter.api.Test;

class TeamBattleCheckpointTest {
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private static final TeamBattleRules TEAMS = new TeamBattleRules(
            "Golden Giraffes", List.of(A1,A2), "Royal Lions", List.of(B1,B2));

    private GameState game(GameDifficulty difficulty) {
        return GameState.forTeamBattle(TEAMS, new Random(1) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
    }

    private Piece nearFinish(GameState state, PlayerEntry player) {
        int finish = state.getFinishSteps(player.color());
        for (int i=0;i<3;i++) state.placeAt(state.getPieces(player).get(i),finish);
        Piece last = state.getPieces(player).get(3);
        state.placeAt(last,finish-1);
        return last;
    }

    private Outcome roll(GameState state, PlayerEntry actor, int steps) {
        return state.getDifficulty() == GameDifficulty.EASY
                ? state.recordRoll(actor,steps) : state.recordAdvancedRoll(actor,steps,2);
    }

    private void assistantTurn(GameState state) {
        Piece last = nearFinish(state,A1);
        assertEquals(Outcome.MOVE_REQUIRED,roll(state,A1,1));
        assertEquals(Outcome.TURN_PASSED,state.movePiece(A1,last));
        state.forfeitTurn(B1);
        state.forfeitTurn(A2);
        state.forfeitTurn(B2);
        assertTrue(state.isAssisting(A1));
    }

    @Test void restoresIndividualAndAssistedTurnsAcrossAllDifficulties() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState original = game(difficulty);
            assistantTurn(original);
            original.setTurnTimer(TurnTimerOption.SECONDS_60, 27000);
            TeamBattleCheckpoint checkpoint = original.createTeamBattleCheckpoint();
            GameState restored = GameState.restoreTeamBattle(checkpoint);
            assertEquals(difficulty, restored.getDifficulty());
            assertEquals(TEAMS.getTurnOrder(), restored.getPlayers());
            assertEquals("Golden Giraffes", restored.getTeamBattleRules().orElseThrow().getTeam(TeamId.A).name());
            assertEquals("Royal Lions", restored.getTeamBattleRules().orElseThrow().getTeam(TeamId.B).name());
            assertEquals(A1, restored.getActivePlayer());
            assertEquals(A2, restored.getControlledPlayer(A1).orElseThrow());
            assertEquals(4, restored.getFinishedPieceCount(A1));
            assertTrue(restored.isAssisting(A1));
            assertFalse(restored.isGameOver());
            assertEquals(27000, restored.getTurnTimerRemainingMillis());
            assertEquals(60, restored.getTurnTimerSeconds());
            assertEquals(checkpoint.completedTurns(), restored.createTeamBattleCheckpoint().completedTurns());
            assertEquals(checkpoint.board().pieces(), restored.createTeamBattleCheckpoint().board().pieces());
            assertEquals(checkpoint.board().safeSquares(), restored.getBoardTopology().getSafeSquares());
            assertEquals(checkpoint.board().questionSquares(), restored.getBoardTopology().getQuestionSquares());
            assertEquals(checkpoint.board().surpriseSquares(), restored.getBoardTopology().getSurpriseSquares());
            assertEquals(Outcome.MOVE_REQUIRED, roll(restored,A1,6));
            assertEquals(restored.getPieces(A2),restored.getSelectablePieces());
        }
    }

    @Test void preservesBonusRollAndThreeSixRuleDuringAssistance() {
        GameState original = game(GameDifficulty.EASY);
        assistantTurn(original);
        for (int i=0;i<2;i++) {
            assertEquals(Outcome.MOVE_REQUIRED, original.recordRoll(A1,6));
            assertEquals(Outcome.BONUS_ROLL, original.movePiece(A1,original.getPieces(A2).get(i)));
        }
        GameState copy = GameState.restoreTeamBattle(original.createTeamBattleCheckpoint());
        assertTrue(copy.isBonusRollPending());
        assertEquals(2,copy.getConsecutiveSixes());
        assertEquals(Outcome.THIRD_SIX_FORFEIT,copy.recordRoll(A1,6));
        assertEquals(B1,copy.getActivePlayer());
        assertEquals(2,copy.getCompletedTurns(A1));
    }

    @Test void restoresSkipPenaltyAndKeepsPersonalFinisherInRotation() {
        GameState original = game(GameDifficulty.EASY);
        assistantTurn(original);
        original.skipNextTurn(A1);
        GameState copy = GameState.restoreTeamBattle(original.createTeamBattleCheckpoint());
        assertTrue(copy.mustSkipNextTurn(A1));
        copy.forfeitTurn(A1);
        copy.forfeitTurn(B1);
        copy.forfeitTurn(A2);
        assertEquals(B1,copy.forfeitTurn(B2));
        assertFalse(copy.mustSkipNextTurn(A1));
        copy.forfeitTurn(B1);
        copy.forfeitTurn(A2);
        assertEquals(A1,copy.forfeitTurn(B2));
        assertTrue(copy.isAssisting(A1));
    }

    @Test void resumedAssistantCanWinForBothPlayers() {
        GameState original = game(GameDifficulty.EASY);
        assistantTurn(original);
        nearFinish(original,A2);
        GameState copy = GameState.restoreTeamBattle(original.createTeamBattleCheckpoint());
        assertEquals(Outcome.MOVE_REQUIRED,copy.recordRoll(A1,1));
        copy.movePiece(A1,copy.getPieces(A2).get(3));
        assertTrue(copy.isGameOver());
        assertEquals(TeamId.A,copy.getWinningTeam().orElseThrow().id());
        assertThrows(IllegalStateException.class,copy::createTeamBattleCheckpoint);
    }

    @Test void ordinaryAndTeamSaveEligibilityStaySeparate() {
        GameState ordinary = GameState.forDifficulty(TEAMS.getTurnOrder(), new Random(1), GameDifficulty.EASY);
        assertTrue(ordinary.isSaveCheckpoint());
        assertFalse(ordinary.isTeamBattleSaveCheckpoint());
        assertThrows(IllegalStateException.class,ordinary::createTeamBattleCheckpoint);
        GameState team = game(GameDifficulty.EASY);
        assertFalse(team.isSaveCheckpoint());
        assertTrue(team.isTeamBattleSaveCheckpoint());
        assertThrows(IllegalStateException.class,team::createSnapshot);
        assertEquals(Outcome.MOVE_REQUIRED,team.recordRoll(A1,6));
        assertFalse(team.isTeamBattleSaveCheckpoint());
        assertThrows(IllegalStateException.class,team::createTeamBattleCheckpoint);
    }

    @Test void rejectsMalformedTurnCountsAndIndividualRanking() {
        TeamBattleCheckpoint initial = game(GameDifficulty.EASY).createTeamBattleCheckpoint();
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleCheckpoint(
                initial.teamAName(),initial.teamBName(),initial.board(),Map.of(PlayerColor.RED,1)));
        Map<PlayerColor,Integer> counts = new EnumMap<>(initial.completedTurns());
        counts.put(PlayerColor.RED,-1);
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleCheckpoint(
                initial.teamAName(),initial.teamBName(),initial.board(),counts));
        GameSnapshot s = initial.board();
        GameSnapshot ranked = new GameSnapshot(s.difficulty(),s.players(),s.activeIndex(),
                Set.of(A1),s.skippedPlayers(),s.consecutiveSixes(),s.bonusRollPending(),List.of(A1),
                s.elapsedMillis(),s.pieces(),s.safeSquares(),s.surpriseSquares(),s.questionSquares(),
                s.turnTimerSeconds(),s.turnTimerRemainingMillis());
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleCheckpoint(
                initial.teamAName(),initial.teamBName(),ranked,initial.completedTurns()));
    }

    @Test void rejectsAlreadyWonBoardEvenWithoutRanking() {
        GameState original = game(GameDifficulty.EASY);
        assistantTurn(original);
        TeamBattleCheckpoint checkpoint = original.createTeamBattleCheckpoint();
        GameSnapshot s = checkpoint.board();
        var pieces = new EnumMap<PlayerColor,List<GameSnapshot.PiecePosition>>(s.pieces());
        var finished = new GameSnapshot.PiecePosition(Piece.State.FINISHED, original.getFinishSteps(A2.color()));
        pieces.put(A2.color(),List.of(finished,finished,finished,finished));
        GameSnapshot won = new GameSnapshot(s.difficulty(),s.players(),s.activeIndex(),s.finishedPlayers(),
                s.skippedPlayers(),s.consecutiveSixes(),s.bonusRollPending(),s.ranking(),s.elapsedMillis(),
                pieces,s.safeSquares(),s.surpriseSquares(),s.questionSquares(),s.turnTimerSeconds(),s.turnTimerRemainingMillis());
        TeamBattleCheckpoint bad = new TeamBattleCheckpoint(checkpoint.teamAName(),
                checkpoint.teamBName(),won,checkpoint.completedTurns());
        assertThrows(IllegalArgumentException.class,() -> GameState.restoreTeamBattle(bad));
    }

    @Test void turnCountsAreImmutableAndRestoredGamesAreIndependent() {
        GameState original = game(GameDifficulty.EASY);
        assistantTurn(original);
        TeamBattleCheckpoint checkpoint = original.createTeamBattleCheckpoint();
        assertThrows(UnsupportedOperationException.class,() -> checkpoint.completedTurns().clear());
        GameState restored = GameState.restoreTeamBattle(checkpoint);
        restored.forfeitTurn(A1);
        assertEquals(A1,original.getActivePlayer());
        assertEquals(1,original.getCompletedTurns(A1));
        assertEquals(2,restored.getCompletedTurns(A1));
    }
}
