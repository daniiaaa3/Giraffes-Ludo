package Model;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules.TeamId;
import Model.TurnRollRules.Outcome;
import org.junit.jupiter.api.Test;

class TeamBattleAssistTest {
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private static final TeamBattleRules TEAMS = new TeamBattleRules(
            "A", List.of(A1, A2), "B", List.of(B1, B2));

    private static Random first() {
        return new Random(1) {
            @Override public int nextInt(int bound) { return 0; }
        };
    }

    private static GameState team(GameDifficulty difficulty) {
        return GameState.forTeamBattle(TEAMS, first(), difficulty);
    }

    private static Piece nearFinish(GameState g, PlayerEntry p, int steps) {
        int finish = g.getFinishSteps(p.color());
        for (int i = 0; i < 3; i++) g.placeAt(g.getPieces(p).get(i), finish);
        Piece last = g.getPieces(p).get(3);
        g.placeAt(last, finish - steps);
        return last;
    }

    private static Outcome roll(GameState g, PlayerEntry actor, int steps) {
        return g.getDifficulty() == GameDifficulty.EASY
                ? g.recordRoll(actor, steps) : g.recordAdvancedRoll(actor, steps, 2);
    }

    private static void finishOwn(GameState g) {
        Piece last = nearFinish(g, A1, 1);
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 1));
        assertEquals(Outcome.TURN_PASSED, g.movePiece(A1, last));
        assertTrue(g.hasFinished(A1));
        assertFalse(g.isGameOver());
        assertEquals(B1, g.getActivePlayer());
    }

    private static void nextAssist(GameState g) {
        assertEquals(B1, g.getActivePlayer());
        assertEquals(A2, g.forfeitTurn(B1));
        assertEquals(B2, g.forfeitTurn(A2));
        assertEquals(A1, g.forfeitTurn(B2));
    }

    @Test void finishedActorStaysInRotationAtEveryDifficulty() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = team(difficulty);
            finishOwn(g);
            assertTrue(g.getFinishingPosition(A1).isEmpty());
            nextAssist(g);
            assertEquals(A2, g.getControlledPlayer(A1).orElseThrow());
            assertTrue(g.isAssisting(A1));
            assertEquals(1, g.getCompletedTurns(A1));
        }
    }

    @Test void cannotControlTeammateWhileOwnPiecesRemain() {
        GameState g = team(GameDifficulty.EASY);
        Piece partner = g.getPieces(A2).get(0);
        assertEquals(A1, g.getControlledPlayer(A1).orElseThrow());
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 6));
        assertFalse(g.getSelectablePieces().contains(partner));
        assertThrows(IllegalArgumentException.class, () -> g.movePiece(A1, partner));
        assertEquals(6, g.getPendingRoll());
        assertTrue(partner.isInCastle());
    }

    @Test void assistingRollSelectsOnlyPartnersPieces() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = team(difficulty);
            finishOwn(g);
            nextAssist(g);
            assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 6));
            assertEquals(g.getPieces(A2), g.getSelectablePieces());
            assertTrue(g.getMoveCandidates().stream()
                    .allMatch(c -> c.piece().getColor() == A2.color()));
            assertFalse(g.canControlPiece(A1, g.getPieces(B1).get(0)));
        }
    }

    @Test void assistedMovePreservesActorAndPieceOwnerAndBonus() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        nextAssist(g);
        Piece p = g.getPieces(A2).get(0);
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 6));
        MoveResult move = g.movePieceForLanding(A1, p);
        assertEquals(p, move.piece());
        assertEquals(A2.color(), p.getColor());
        assertEquals(A1, g.getActivePlayer());
        assertEquals(Outcome.BONUS_ROLL, g.finishLanding(A1));
        assertTrue(g.isBonusRollPending());
        assertEquals(A1, g.getActivePlayer());
        assertTrue(g.getPieces(A2).contains(p));
    }

    @Test void invalidAssistedMovesLeaveRollAndBoardUnchanged() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        nextAssist(g);
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 6));
        Piece opponent = g.getPieces(B1).get(0);
        Piece partner = g.getPieces(A2).get(0);
        assertThrows(IllegalArgumentException.class, () -> g.movePieceForLanding(A1, opponent));
        assertThrows(IllegalStateException.class, () -> g.movePieceForLanding(A2, partner));
        assertTrue(g.isAwaitingMove());
        assertEquals(6, g.getPendingRoll());
        assertTrue(opponent.isInCastle());
        assertTrue(partner.isInCastle());
    }

    @Test void finishingOwnFourthOnSixEndsTurnBeforeAssistance() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = team(difficulty);
            Piece last = nearFinish(g, A1, 6);
            assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 6));
            g.movePieceForLanding(A1, last);
            assertTrue(g.hasFinished(A1));
            assertTrue(g.isResolvingLanding());
            assertEquals(Outcome.TURN_PASSED, g.finishLanding(A1));
            assertFalse(g.isBonusRollPending());
            assertEquals(B1, g.getActivePlayer());
        }
    }

    @Test void partnerStillControlsTheirOwnPiecesOnOwnTurn() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        g.forfeitTurn(B1);
        assertEquals(A2, g.getActivePlayer());
        assertFalse(g.isAssisting(A2));
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, A2, 6));
        assertEquals(g.getPieces(A2), g.getSelectablePieces());
    }

    @Test void finishedActorCanBeSkippedAndTimedOutNormally() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        g.skipNextTurn(A1);
        g.forfeitTurn(B1);
        g.forfeitTurn(A2);
        assertEquals(B1, g.forfeitTurn(B2));
        assertFalse(g.mustSkipNextTurn(A1));
        nextAssist(g);
        assertEquals(B1, g.forfeitTurn(A1));
        assertEquals(2, g.getCompletedTurns(A1));
    }

    @Test void threeSixesStillForfeitAssistTurn() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        nextAssist(g);
        for (int i = 0; i < 2; i++) {
            assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 6));
            assertEquals(Outcome.BONUS_ROLL, g.movePiece(A1, g.getPieces(A2).get(i)));
        }
        assertEquals(Outcome.THIRD_SIX_FORFEIT, roll(g, A1, 6));
        assertEquals(B1, g.getActivePlayer());
        assertEquals(0, g.getPendingRoll());
        assertTrue(g.getPieces(A2).get(2).isInCastle());
    }

    @Test void noLegalAssistMovePassesNormalTurn() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        nextAssist(g);
        assertEquals(Outcome.TURN_PASSED, roll(g, A1, 1));
        assertEquals(B1, g.getActivePlayer());
        assertTrue(g.getSelectablePieces().isEmpty());
    }

    @Test void assistedFinalPieceWinsForBothMembersExactlyOnce() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = team(difficulty);
            AtomicInteger notified = new AtomicInteger();
            g.addGameOverListener(r -> notified.incrementAndGet());
            finishOwn(g);
            nextAssist(g);
            Piece last = nearFinish(g, A2, 1);
            assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 1));
            g.movePieceForLanding(A1, last);
            assertTrue(g.isGameOver());
            assertEquals(Outcome.TURN_PASSED, g.finishLanding(A1));
            assertEquals(TeamId.A, g.getWinningTeam().orElseThrow().id());
            assertEquals(List.of(A1, A2, B1, B2), g.getResult().orElseThrow().ranking());
            assertEquals(1, g.getFinishingPosition(A1).orElseThrow());
            assertEquals(1, g.getFinishingPosition(A2).orElseThrow());
            assertEquals(2, g.getFinishingPosition(B1).orElseThrow());
            assertEquals(1, notified.get());
            assertThrows(IllegalStateException.class, () -> g.recordRoll(A1, 6));
            assertEquals(1, notified.get());
        }
    }

    @Test void twoCompletedPlayersFromDifferentTeamsDoNotEndMatch() {
        GameState g = team(GameDifficulty.EASY);
        finishOwn(g);
        Piece last = nearFinish(g, B1, 1);
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, B1, 1));
        assertEquals(Outcome.TURN_PASSED, g.movePiece(B1, last));
        assertFalse(g.isGameOver());
        assertTrue(g.getWinningTeam().isEmpty());
        assertTrue(g.hasFinished(A1));
        assertTrue(g.hasFinished(B1));
        assertEquals(A2, g.getActivePlayer());
    }

    @Test void finishingViaQuestionEffectUsesTeamVictoryRule() {
        GameState g = team(GameDifficulty.MEDIUM);
        finishOwn(g);
        Piece last = nearFinish(g, A2, 1);
        g.applyQuestionEffect(last, 1);
        assertTrue(g.isGameOver());
        assertEquals(TeamId.A, g.getWinningTeam().orElseThrow().id());
    }

    @Test void standardGameStillRemovesPersonallyFinishedPlayer() {
        GameState g = GameState.forDifficulty(TEAMS.getTurnOrder(), first(), GameDifficulty.EASY);
        Piece last = nearFinish(g, A1, 1);
        assertEquals(Outcome.MOVE_REQUIRED, roll(g, A1, 1));
        assertEquals(Outcome.TURN_PASSED, g.movePiece(A1, last));
        assertEquals(1, g.getFinishingPosition(A1).orElseThrow());
        assertFalse(g.isAssisting(A1));
        assertEquals(A2, g.forfeitTurn(B1));
        assertEquals(B2, g.forfeitTurn(A2));
        assertEquals(B1, g.forfeitTurn(B2));
        assertTrue(g.getWinningTeam().isEmpty());
    }
}
