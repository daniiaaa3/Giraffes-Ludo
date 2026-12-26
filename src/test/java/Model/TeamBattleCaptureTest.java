package Model;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Random;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;
import org.junit.jupiter.api.Test;

class TeamBattleCaptureTest {
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private static final TeamBattleRules TEAMS = new TeamBattleRules(
            "A", List.of(A1, A2), "B", List.of(B1, B2));

    private static Random firstPlayer() {
        return new Random(1) {
            @Override public int nextInt(int bound) { return 0; }
        };
    }

    private static GameState teamGame(GameDifficulty difficulty) {
        return GameState.forTeamBattle(TEAMS, firstPlayer(), difficulty);
    }

    private static GameState ordinaryGame(GameDifficulty difficulty) {
        return GameState.forDifficulty(TEAMS.getTurnOrder(), firstPlayer(), difficulty);
    }

    /** An actual shared, non-protected track square on both player paths. */
    private record Landing(int moverProgress, int otherProgress, BoardCell cell) {}

    private static Landing landing(GameState game, PlayerEntry other, boolean protectedSquare) {
        List<BoardCell> a = game.getBoardTopology().getPlayerPath(A1.color());
        List<BoardCell> b = game.getBoardTopology().getPlayerPath(other.color());
        for (int i = 1; i < game.getEntrySteps(A1.color()); i++) {
            int j = b.indexOf(a.get(i));
            if (j > 0 && j <= game.getEntrySteps(other.color())
                    && game.isProtectedSquare(a.get(i)) == protectedSquare) {
                return new Landing(i, j, a.get(i));
            }
        }
        throw new AssertionError("No shared landing for " + game.getDifficulty());
    }

    private static Piece set(GameState game, PlayerEntry owner, int index, int progress) {
        Piece p = game.getPieces(owner).get(index);
        game.placeAt(p, progress);
        return p;
    }

    private static void rollOne(GameState game) {
        assertEquals(A1, game.getActivePlayer());
        Outcome result = game.getDifficulty() == GameDifficulty.EASY
                ? game.recordRoll(A1, 1) : game.recordAdvancedRoll(A1, 1, 2);
        assertEquals(Outcome.MOVE_REQUIRED, result);
    }

    @Test void teamFactoryUsesOriginalDifficultyAndAlternatingOrder() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = teamGame(difficulty);
            assertEquals(difficulty, g.getDifficulty());
            assertEquals(TEAMS.getTurnOrder(), g.getPlayers());
            assertEquals(A1, g.getActivePlayer());
            assertFalse(g.areOpponents(A1.color(), A2.color()));
            assertTrue(g.areOpponents(A1.color(), B1.color()));
            assertEquals(4, g.getPieces(A1).size());
        }
    }

    @Test void regularDiceAndAdvancedDiceCannotCapturePartner() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = teamGame(difficulty);
            Landing l = landing(g, A2, false);
            Piece mover = set(g, A1, 0, l.moverProgress() - 1);
            Piece partner = set(g, A2, 0, l.otherProgress());
            rollOne(g);
            MoveResult move = g.movePieceForLanding(A1, mover);
            assertFalse(move.isCapture());
            assertEquals(l.cell(), g.getBoardCell(mover).orElseThrow());
            assertEquals(l.cell(), g.getBoardCell(partner).orElseThrow());
            assertEquals(Outcome.TURN_PASSED, g.finishLanding(A1));
        }
    }

    @Test void actualDiceMovesStillCaptureOpponentsAtEveryLevel() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = teamGame(difficulty);
            Landing l = landing(g, B1, false);
            Piece mover = set(g, A1, 0, l.moverProgress() - 1);
            Piece opponent = set(g, B1, 0, l.otherProgress());
            rollOne(g);
            MoveResult move = g.movePieceForLanding(A1, mover);
            assertEquals(opponent, move.captured().orElseThrow());
            assertTrue(opponent.isInCastle());
        }
    }

    @Test void ordinaryMatchesRetainCaptureAgainstFormerPartner() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = ordinaryGame(difficulty);
            Landing l = landing(g, A2, false);
            Piece mover = set(g, A1, 0, l.moverProgress() - 1);
            Piece other = set(g, A2, 0, l.otherProgress());
            rollOne(g);
            assertTrue(g.movePieceForLanding(A1, mover).isCapture());
            assertTrue(other.isInCastle());
        }
    }

    @Test void questionAndBackwardEffectsCannotCapturePartner() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = teamGame(difficulty);
            Landing l = landing(g, A2, false);
            Piece partner = set(g, A2, 0, l.otherProgress());
            Piece mover = set(g, A1, 0, l.moverProgress() - 1);
            assertFalse(g.applyQuestionEffect(mover, 1).isCapture());
            g.placeAt(mover, l.moverProgress() + 1);
            assertFalse(g.moveBackward(mover, 1).isCapture());
            assertEquals(l.cell(), g.getBoardCell(partner).orElseThrow());
        }
    }

    @Test void ordinaryEffectStillCapturesOpponent() {
        GameState g = teamGame(GameDifficulty.MEDIUM);
        Landing l = landing(g, B1, false);
        Piece mover = set(g, A1, 0, l.moverProgress() - 1);
        Piece rival = set(g, B1, 0, l.otherProgress());
        assertEquals(rival, g.moveForward(mover, 1).captured().orElseThrow());
        assertTrue(rival.isInCastle());
    }

    @Test void protectedSquaresStillProtectOpponents() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState g = teamGame(difficulty);
            Landing l = landing(g, B1, true);
            Piece opponent = set(g, B1, 0, l.otherProgress());
            set(g, A1, 0, l.moverProgress());
            assertTrue(g.findCaptureTarget(A1.color(), l.cell()).isEmpty());
            assertFalse(opponent.isInCastle());
        }
    }

    @Test void sameColorDoubleBlockStillStopsMovement() {
        GameState g = teamGame(GameDifficulty.EASY);
        Landing l = landing(g, B1, false);
        Piece mover = set(g, A1, 0, l.moverProgress() - 1);
        set(g, B1, 0, l.otherProgress());
        set(g, B1, 1, l.otherProgress());
        assertTrue(g.findCaptureTarget(A1.color(), l.cell()).isEmpty());
        assertEquals(DoubleBlockRules.MoveStatus.BLOCKED_IMMEDIATELY,
                DoubleBlockGameAdapter.evaluateMovement(g, mover, l.moverProgress(), false).status());
    }

    @Test void surpriseOpponentSelectionExcludesTeammates() {
        GameState g = teamGame(GameDifficulty.HARD);
        Piece partner = set(g, A2, 0, 3);
        Piece rival = set(g, B1, 0, 3);
        SurpriseEventHandler handler = new SurpriseEventHandler(g);
        assertFalse(handler.getMovableOpponentPieces(A1).contains(partner));
        assertTrue(handler.getMovableOpponentPieces(A1).contains(rival));
        assertThrows(IllegalArgumentException.class,
                () -> handler.applyOpponentBackward(A1, partner, 2));
        assertEquals(3, partner.getProgress());
    }

    @Test void ordinarySurpriseStillTargetsEveryOtherColor() {
        GameState g = ordinaryGame(GameDifficulty.HARD);
        Piece other = set(g, A2, 0, 3);
        assertTrue(new SurpriseEventHandler(g).getMovableOpponentPieces(A1).contains(other));
    }

    @Test void smartHintDoesNotReportPartnerAsCaptureOrThreat() {
        GameState g = teamGame(GameDifficulty.EASY);
        Landing l = landing(g, A2, false);
        Piece mover = set(g, A1, 0, l.moverProgress() - 1);
        set(g, A2, 0, l.otherProgress());
        rollOne(g);
        MoveCandidate candidate = g.getMoveCandidates().stream()
                .filter(c -> c.piece() == mover).findFirst().orElseThrow();
        assertFalse(new MoveRiskEvaluator().evaluate(g, candidate).capture());

        // Partner could capture this square in a free-for-all, but is an ally.
        g.placeAt(g.getPieces(A2).get(0), l.otherProgress() - 1);
        assertFalse(new CaptureRiskEvaluator().hasRisk(g, candidate));
    }

    @Test void smartHintStillRecognizesOpponentThreat() {
        GameState g = teamGame(GameDifficulty.EASY);
        Landing l = landing(g, B1, false);
        Piece mover = set(g, A1, 0, l.moverProgress() - 1);
        set(g, B1, 0, l.otherProgress() - 1);
        MoveCandidate c = new MoveCandidate(mover, l.moverProgress() - 1, l.moverProgress());
        assertTrue(new CaptureRiskEvaluator().hasRisk(g, c));
    }

    @Test void ordinarySaveCannotSilentlyLoseTeamMembership() {
        GameState g = teamGame(GameDifficulty.EASY);
        assertFalse(g.isSaveCheckpoint());
        assertThrows(IllegalStateException.class, g::createSnapshot);
        assertTrue(ordinaryGame(GameDifficulty.EASY).isSaveCheckpoint());
    }
}
