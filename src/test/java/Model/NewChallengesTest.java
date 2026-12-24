package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import Model.Challenge.Status;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Assignment 7, Bonus 2: the five additional challenges, tested against a
 * real {@link GameState} and its real board rules.
 */
class NewChallengesTest {

    private static final PlayerEntry YOU =
            new PlayerEntry("Marwa", PlayerColor.RED);
    private static final PlayerEntry RIVAL =
            new PlayerEntry("Rival", PlayerColor.BLUE);

    private static GameState easyMatch() {
        return ChallengeType.CAPTURE.createMatch(
                List.of(YOU, RIVAL), GameDifficulty.EASY);
    }

    private static Piece piece(GameState state, PlayerEntry owner, int index) {
        return state.getPieces(owner).get(index);
    }

    private static void turns(Challenge challenge, int count) {
        for (int i = 0; i < count; i++) {
            challenge.onTurnCompleted(YOU);
        }
    }

    /** A track progress on which RED stands on a protected square. */
    private static int protectedProgress(GameState state, int skip) {
        int entry = state.getEntrySteps(PlayerColor.RED);
        for (int p = 0; p <= entry; p++) {
            final int progress = p;
            boolean safe = state.getBoardCellAt(PlayerColor.RED, progress)
                    .filter(state::isProtectedSquare).isPresent();
            if (safe && skip-- <= 0) {
                return progress;
            }
        }
        throw new AssertionError("No protected square found");
    }

    private static int unprotectedProgress(GameState state) {
        int entry = state.getEntrySteps(PlayerColor.RED);
        for (int p = 1; p < entry; p++) {
            if (state.getBoardCellAt(PlayerColor.RED, p)
                    .filter(c -> !state.isProtectedSquare(c)).isPresent()) {
                return p;
            }
        }
        throw new AssertionError("No unprotected square found");
    }

    // ------------------------------------------------------- definitions

    @Test
    void thereAreSevenChallengeDefinitionsAndEachCanBeCreated() {
        assertEquals(7, ChallengeType.values().length);
        for (ChallengeType type : ChallengeType.values()) {
            GameDifficulty difficulty = type.getDefaultDifficulty();
            GameState state = type.createMatch(List.of(YOU, RIVAL), difficulty);
            Challenge challenge = type.create(YOU, state);
            assertEquals(type, challenge.getType());
            assertEquals(Status.IN_PROGRESS, challenge.getStatus());
            assertFalse(challenge.getProgressLines().isEmpty());
            assertFalse(type.getRules().isEmpty());
        }
    }

    @Test
    void questionChallengesRefuseTheEasyBoard() {
        for (ChallengeType type : List.of(ChallengeType.QUIZ_MASTER,
                ChallengeType.QUIZ_STREAK, ChallengeType.COMBO_HERO)) {
            assertFalse(type.isAvailableOn(GameDifficulty.EASY));
            assertThrows(IllegalArgumentException.class, () ->
                    type.createMatch(List.of(YOU, RIVAL), GameDifficulty.EASY));
        }
    }

    @Test
    void boardChallengesNeedTheMatchState() {
        assertThrows(NullPointerException.class,
                () -> ChallengeType.DOUBLE_BLOCK.create(YOU));
        assertThrows(NullPointerException.class,
                () -> ChallengeType.HOME_SPRINT.create(YOU));
        assertThrows(NullPointerException.class,
                () -> ChallengeType.SAFE_ZONE.create(YOU));
    }

    // ---------------------------------------------------- Double Block

    @Test
    void twoOwnPiecesOnOneTrackSquareFormADoubleBlock() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, state);
        state.placeAt(piece(state, YOU, 0), 8);
        state.placeAt(piece(state, YOU, 1), 8);
        c.onEffectsSettled();
        assertEquals(Status.SUCCEEDED, c.getStatus());
        assertEquals(1.0, c.getProgress());
    }

    @Test
    void neighbouringOrSeparatePiecesAreNoDoubleBlock() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, state);
        state.placeAt(piece(state, YOU, 0), 8);
        state.placeAt(piece(state, YOU, 1), 9);
        c.onEffectsSettled();
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void piecesInTheCastleDoNotFormABlock() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, state);
        c.onEffectsSettled();   // four pieces share the castle
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void homePathAndFinishedPiecesDoNotFormABlock() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, state);
        int entry = state.getEntrySteps(PlayerColor.RED);
        state.placeAt(piece(state, YOU, 0), entry + 2);
        state.placeAt(piece(state, YOU, 1), entry + 2);
        state.placeAt(piece(state, YOU, 2), state.getFinishSteps(PlayerColor.RED));
        state.placeAt(piece(state, YOU, 3), state.getFinishSteps(PlayerColor.RED));
        c.onEffectsSettled();
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void anOpponentsDoubleBlockDoesNotCount() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, state);
        state.placeAt(piece(state, RIVAL, 0), 8);
        state.placeAt(piece(state, RIVAL, 1), 8);
        c.onEffectsSettled();
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void aBlockFormedOnTheLastTurnStillCounts() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, state);
        turns(c, ChallengeRules.DOUBLE_BLOCK_TURNS - 1);
        state.placeAt(piece(state, YOU, 0), 12);
        state.placeAt(piece(state, YOU, 1), 12);
        c.onTurnCompleted(YOU);   // turn limit reached, goal met first
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void doubleBlockFailsWhenTheTurnsRunOut() {
        Challenge c = ChallengeType.DOUBLE_BLOCK.create(YOU, easyMatch());
        turns(c, ChallengeRules.DOUBLE_BLOCK_TURNS - 1);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        c.onTurnCompleted(YOU);
        assertEquals(Status.FAILED, c.getStatus());
    }

    // ------------------------------------------------------- Home Sprint

    @Test
    void homeSprintLimitFollowsTheBoardRouteLength() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState state = ChallengeType.HOME_SPRINT.createMatch(
                    List.of(YOU, RIVAL), difficulty);
            ObjectiveChallenge c = (ObjectiveChallenge)
                    ChallengeType.HOME_SPRINT.create(YOU, state);
            assertEquals(10 + state.getEntrySteps(PlayerColor.RED) / 2,
                    c.getBudget().limit());
        }
    }

    @Test
    void enteringTheHomePathSucceeds() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.HOME_SPRINT.create(YOU, state);
        state.placeAt(piece(state, YOU, 0),
                state.getEntrySteps(PlayerColor.RED));   // last track square
        c.onEffectsSettled();
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        state.placeAt(piece(state, YOU, 0),
                state.getEntrySteps(PlayerColor.RED) + 1);
        c.onEffectsSettled();
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void anOpponentOnItsHomePathDoesNotCount() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.HOME_SPRINT.create(YOU, state);
        state.placeAt(piece(state, RIVAL, 0),
                state.getEntrySteps(PlayerColor.BLUE) + 1);
        c.onEffectsSettled();
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void homeSprintCountsRemainingTurnsAndFailsAtZero() {
        GameState state = easyMatch();
        ObjectiveChallenge c = (ObjectiveChallenge)
                ChallengeType.HOME_SPRINT.create(YOU, state);
        int limit = c.getBudget().limit();
        turns(c, 3);
        assertEquals(limit - 3, c.getBudget().remaining());
        assertTrue(c.getProgressText().contains("Turns left: " + (limit - 3)));
        turns(c, limit - 3);
        assertEquals(Status.FAILED, c.getStatus());
        assertEquals(0, c.getBudget().remaining());
    }

    @Test
    void opponentTurnsDoNotUseTheChallengersBudget() {
        ObjectiveChallenge c = (ObjectiveChallenge)
                ChallengeType.HOME_SPRINT.create(YOU, easyMatch());
        c.onTurnCompleted(RIVAL);
        assertEquals(0, c.getBudget().used());
    }

    @Test
    void homeSprintReachingTheHomePathOnTheLastTurnStillCounts() {
        GameState state = easyMatch();
        ObjectiveChallenge c = (ObjectiveChallenge)
                ChallengeType.HOME_SPRINT.create(YOU, state);
        turns(c, c.getBudget().limit() - 1);
        state.placeAt(piece(state, YOU, 2),
                state.getEntrySteps(PlayerColor.RED) + 3);
        c.onTurnCompleted(YOU);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    // --------------------------------------------------------- Safe Zone

    @Test
    void twoDifferentPiecesOnProtectedSquaresSucceed() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.SAFE_ZONE.create(YOU, state);
        assertEquals("Safe landings: 0/2", c.getProgressText().split("  \\|")[0]);

        Piece a = piece(state, YOU, 0);
        state.placeAt(a, protectedProgress(state, 0));
        c.onPieceLanded(YOU, a);
        assertEquals(1, c.getProgressLines().get(0).current());
        assertEquals("Safe landings: 1/2", c.getProgressText().split("  \\|")[0]);
        assertEquals(Status.IN_PROGRESS, c.getStatus());

        Piece b = piece(state, YOU, 1);
        state.placeAt(b, protectedProgress(state, 1));
        c.onPieceLanded(YOU, b);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void theSamePieceLandingTwiceCountsOnce() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.SAFE_ZONE.create(YOU, state);
        Piece a = piece(state, YOU, 0);
        state.placeAt(a, protectedProgress(state, 0));
        c.onPieceLanded(YOU, a);
        state.placeAt(a, protectedProgress(state, 1));
        c.onPieceLanded(YOU, a);
        c.onPieceLanded(YOU, a);
        assertEquals(1, c.getProgressLines().get(0).current());
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void unprotectedLandingsAndOpponentLandingsDoNotCount() {
        GameState state = easyMatch();
        Challenge c = ChallengeType.SAFE_ZONE.create(YOU, state);
        Piece a = piece(state, YOU, 0);
        state.placeAt(a, unprotectedProgress(state));
        c.onPieceLanded(YOU, a);

        Piece rival = piece(state, RIVAL, 0);
        state.placeAt(rival, 1);
        c.onPieceLanded(RIVAL, rival);
        assertEquals(0, c.getProgressLines().get(0).current());
    }

    @Test
    void safeZoneFailsWhenTurnsRunOut() {
        Challenge c = ChallengeType.SAFE_ZONE.create(YOU, easyMatch());
        turns(c, ChallengeRules.SAFE_ZONE_TURNS);
        assertEquals(Status.FAILED, c.getStatus());
    }

    @Test
    void everyBoardOffersReachableProtectedSquares() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            for (int attempt = 0; attempt < 25; attempt++) {
                GameState state = ChallengeType.SAFE_ZONE.createMatch(
                        List.of(YOU, RIVAL), difficulty);
                ChallengeType.SAFE_ZONE.create(YOU, state);   // must not throw
            }
        }
    }

    // ------------------------------------------------------- Quiz Streak

    @Test
    void threeCorrectAnswersInARowSucceed() {
        Challenge c = ChallengeType.QUIZ_STREAK.create(YOU);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        assertEquals(2, c.getProgressLines().get(0).current());
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void aWrongAnswerResetsTheStreakToZero() {
        Challenge c = ChallengeType.QUIZ_STREAK.create(YOU);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, false);
        assertEquals(0, c.getProgressLines().get(0).current());
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void threeCorrectAnswersInTotalAreNotEnoughForAStreak() {
        Challenge streak = ChallengeType.QUIZ_STREAK.create(YOU);
        Challenge master = ChallengeType.QUIZ_MASTER.create(YOU);
        for (boolean correct : new boolean[] {true, false, true, false, true}) {
            streak.onQuestionAnswered(YOU, correct);
            master.onQuestionAnswered(YOU, correct);
        }
        assertEquals(Status.SUCCEEDED, master.getStatus());
        assertEquals(Status.IN_PROGRESS, streak.getStatus());
    }

    @Test
    void opponentAnswersNeverChangeTheStreak() {
        Challenge c = ChallengeType.QUIZ_STREAK.create(YOU);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(RIVAL, false);   // must not reset
        c.onQuestionAnswered(RIVAL, true);    // must not add
        assertEquals(1, c.getProgressLines().get(0).current());
    }

    @Test
    void streakFailsWhenTurnsRunOutOrTheMatchEnds() {
        Challenge outOfTurns = ChallengeType.QUIZ_STREAK.create(YOU);
        turns(outOfTurns, ChallengeRules.QUIZ_STREAK_TURNS);
        assertEquals(Status.FAILED, outOfTurns.getStatus());

        Challenge gameOver = ChallengeType.QUIZ_STREAK.create(YOU);
        gameOver.onGameOver();
        assertEquals(Status.FAILED, gameOver.getStatus());
    }

    @Test
    void aFinishedChallengeIgnoresLaterEvents() {
        Challenge c = ChallengeType.QUIZ_STREAK.create(YOU);
        for (int i = 0; i < 3; i++) {
            c.onQuestionAnswered(YOU, true);
        }
        c.onGameOver();
        c.onQuestionAnswered(YOU, false);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    // -------------------------------------------------------- Combo Hero

    @Test
    void comboHeroNeedsBothAGoalCaptureAndACorrectAnswer() {
        Challenge c = ChallengeType.COMBO_HERO.create(YOU);
        assertEquals(2, c.getProgressLines().size());

        c.onPieceCaptured(YOU, RIVAL);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        assertEquals(1, c.getProgressLines().get(0).current());
        assertEquals(0, c.getProgressLines().get(1).current());
        assertEquals(0.5, c.getProgress(), 1e-9);

        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void comboHeroWorksInEitherOrder() {
        Challenge c = ChallengeType.COMBO_HERO.create(YOU);
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        c.onPieceCaptured(YOU, RIVAL);
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void aWrongAnswerOrAnOpponentCaptureDoesNotCountForCombo() {
        Challenge c = ChallengeType.COMBO_HERO.create(YOU);
        c.onQuestionAnswered(YOU, false);
        c.onPieceCaptured(RIVAL, YOU);
        c.onQuestionAnswered(RIVAL, true);
        assertEquals(0.0, c.getProgress());
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void comboHeroFailsWithOnlyOneGoalWhenTurnsRunOut() {
        Challenge c = ChallengeType.COMBO_HERO.create(YOU);
        c.onPieceCaptured(YOU, RIVAL);
        turns(c, ChallengeRules.COMBO_TURNS);
        assertEquals(Status.FAILED, c.getStatus());
    }

    @Test
    void repeatedCapturesNeverFakeTheSecondGoal() {
        Challenge c = ChallengeType.COMBO_HERO.create(YOU);
        c.onPieceCaptured(YOU, RIVAL);
        c.onPieceCaptured(YOU, RIVAL);
        assertEquals(1, c.getProgressLines().get(0).current());
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    // ------------------------------------------------------ change events

    @Test
    void changeListenersAreToldOnProgressAndOutcome() {
        Challenge c = ChallengeType.QUIZ_STREAK.create(YOU);
        int[] calls = {0};
        c.addChangeListener(() -> calls[0]++);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);
        assertEquals(3, calls[0]);
    }

    @Test
    void protectedProgressHelperUsesRealBoardRules() {
        GameState state = easyMatch();
        BoardCell cell = state.getBoardCellAt(PlayerColor.RED,
                protectedProgress(state, 0)).orElseThrow();
        assertTrue(state.isProtectedSquare(cell));
    }
}
