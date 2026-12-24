package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import Model.Challenge.Status;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/** Assignment 7, Bonus 2: win conditions, turn limits and event handling. */
class ChallengeTest {

    private static final PlayerEntry YOU =
            new PlayerEntry("Marwa", PlayerColor.RED);
    private static final PlayerEntry RIVAL =
            new PlayerEntry("Rival", PlayerColor.BLUE);

    // --------------------------------------------------- Capture Challenge

    @Test
    void captureChallengeStartsInProgressWithAllTurnsLeft() {
        CaptureChallenge c = new CaptureChallenge(YOU, 5);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        assertEquals(5, c.getTurnsRemaining());
        assertEquals("Turns left: 5 of 5", c.getProgressText());
        assertEquals(0.0, c.getProgress());
        assertEquals(ChallengeType.CAPTURE, c.getType());
        assertTrue(c.getObjective().contains("5 turns"));
    }

    @Test
    void capturingAnOpponentSucceeds() {
        CaptureChallenge c = new CaptureChallenge(YOU, 5);
        c.onPieceCaptured(YOU, RIVAL);
        assertEquals(Status.SUCCEEDED, c.getStatus());
        assertTrue(c.isSuccess());
        assertEquals(1.0, c.getProgress());
        assertTrue(c.getOutcomeMessage().contains("Rival"));
    }

    @Test
    void anOpponentCapturingTheChallengerDoesNotCount() {
        CaptureChallenge c = new CaptureChallenge(YOU, 5);
        c.onPieceCaptured(RIVAL, YOU);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void capturingYourOwnColourDoesNotCount() {
        CaptureChallenge c = new CaptureChallenge(YOU, 5);
        c.onPieceCaptured(YOU, YOU);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void onlyTheChallengersTurnsAreCounted() {
        CaptureChallenge c = new CaptureChallenge(YOU, 3);
        c.onTurnCompleted(RIVAL);
        c.onTurnCompleted(RIVAL);
        c.onTurnCompleted(RIVAL);
        assertEquals(3, c.getTurnsRemaining());
        c.onTurnCompleted(YOU);
        assertEquals(2, c.getTurnsRemaining());
        assertEquals(1, c.getTurnsCompleted());
    }

    @Test
    void runningOutOfTurnsFails() {
        CaptureChallenge c = new CaptureChallenge(YOU, 3);
        c.onTurnCompleted(YOU);
        c.onTurnCompleted(YOU);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        assertEquals(1, c.getTurnsRemaining());
        c.onTurnCompleted(YOU);
        assertEquals(Status.FAILED, c.getStatus());
        assertEquals(0, c.getTurnsRemaining());
        assertFalse(c.getOutcomeMessage().isEmpty());
    }

    @Test
    void aCaptureOnTheLastAllowedTurnStillCounts() {
        CaptureChallenge c = new CaptureChallenge(YOU, 3);
        c.onTurnCompleted(YOU);
        c.onTurnCompleted(YOU);
        // third turn: capture happens before the turn is completed
        c.onPieceCaptured(YOU, RIVAL);
        assertEquals(Status.SUCCEEDED, c.getStatus());
        assertTrue(c.getSummary().contains("turn 3 of 3"));
    }

    @Test
    void aLateCaptureAfterFailureIsIgnored() {
        CaptureChallenge c = new CaptureChallenge(YOU, 1);
        c.onTurnCompleted(YOU);
        c.onPieceCaptured(YOU, RIVAL);
        assertEquals(Status.FAILED, c.getStatus());
    }

    @Test
    void turnsAfterSuccessDoNotChangeTheResult() {
        CaptureChallenge c = new CaptureChallenge(YOU, 2);
        c.onPieceCaptured(YOU, RIVAL);
        c.onTurnCompleted(YOU);
        c.onTurnCompleted(YOU);
        c.onGameOver();
        assertEquals(Status.SUCCEEDED, c.getStatus());
    }

    @Test
    void theMatchEndingBeforeACaptureFails() {
        CaptureChallenge c = new CaptureChallenge(YOU, 20);
        c.onGameOver();
        assertEquals(Status.FAILED, c.getStatus());
    }

    @Test
    void captureChallengeRejectsAnInvalidTurnLimit() {
        assertThrows(IllegalArgumentException.class,
                () -> new CaptureChallenge(YOU, 0));
        assertThrows(NullPointerException.class,
                () -> new CaptureChallenge(null, 5));
    }

    // ------------------------------------------------ Quiz Master Challenge

    @Test
    void quizChallengeCountsOnlyCorrectAnswersOfTheChallenger() {
        QuizMasterChallenge c = new QuizMasterChallenge(YOU, 3);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, false);
        c.onQuestionAnswered(RIVAL, true);
        assertEquals(1, c.getCorrectAnswers());
        assertEquals(1, c.getWrongAnswers());
        assertEquals("Correct answers: 1 / 3", c.getProgressText());
        assertEquals(1.0 / 3.0, c.getProgress(), 1e-9);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
    }

    @Test
    void threeCorrectAnswersCompleteTheChallenge() {
        QuizMasterChallenge c = new QuizMasterChallenge(YOU);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, false);
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        c.onQuestionAnswered(YOU, true);
        assertEquals(Status.SUCCEEDED, c.getStatus());
        assertEquals(1.0, c.getProgress());
        assertEquals("3 of 3 correct (4 questions answered).", c.getSummary());
    }

    @Test
    void answersAfterCompletionAreIgnored() {
        QuizMasterChallenge c = new QuizMasterChallenge(YOU, 1);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, false);
        assertEquals(1, c.getCorrectAnswers());
        assertEquals(0, c.getWrongAnswers());
    }

    @Test
    void theMatchEndingBeforeTheGoalFailsTheQuiz() {
        QuizMasterChallenge c = new QuizMasterChallenge(YOU, 3);
        c.onQuestionAnswered(YOU, true);
        c.onGameOver();
        assertEquals(Status.FAILED, c.getStatus());
        assertEquals(1, c.getCorrectAnswers());
    }

    @Test
    void wrongAnswersAloneNeverEndTheQuiz() {
        QuizMasterChallenge c = new QuizMasterChallenge(YOU, 3);
        for (int i = 0; i < 10; i++) {
            c.onQuestionAnswered(YOU, false);
        }
        assertEquals(Status.IN_PROGRESS, c.getStatus());
        assertEquals(0.0, c.getProgress());
    }

    @Test
    void quizChallengeRejectsAnInvalidGoal() {
        assertThrows(IllegalArgumentException.class,
                () -> new QuizMasterChallenge(YOU, 0));
    }

    // ------------------------------------------------------- observation

    @Test
    void changeListenersHearEveryChangeButNothingAfterTheEnd() {
        QuizMasterChallenge c = new QuizMasterChallenge(YOU, 2);
        AtomicInteger changes = new AtomicInteger();
        c.addChangeListener(changes::incrementAndGet);
        c.onQuestionAnswered(YOU, false);
        c.onQuestionAnswered(YOU, true);
        c.onQuestionAnswered(YOU, true);   // completes
        assertEquals(3, changes.get());
        c.onQuestionAnswered(YOU, true);
        c.onGameOver();
        assertEquals(3, changes.get());
    }

    // -------------------------------------------------------------- types

    @Test
    void eachTypeCreatesItsOwnChallenge() {
        assertInstanceOf(CaptureChallenge.class,
                ChallengeType.CAPTURE.create(YOU));
        assertInstanceOf(QuizMasterChallenge.class,
                ChallengeType.QUIZ_MASTER.create(YOU));
        assertEquals(CaptureChallenge.DEFAULT_TURN_LIMIT,
                ((CaptureChallenge) ChallengeType.CAPTURE.create(YOU))
                        .getTurnLimit());
        assertEquals(3, ((QuizMasterChallenge)
                ChallengeType.QUIZ_MASTER.create(YOU)).getGoal());
    }

    @Test
    void theQuizNeedsABoardWithQuestionSquares() {
        assertEquals(List.of(GameDifficulty.MEDIUM, GameDifficulty.HARD),
                ChallengeType.QUIZ_MASTER.getDifficulties());
        assertThrows(IllegalArgumentException.class,
                () -> ChallengeType.QUIZ_MASTER.createMatch(
                        ChallengeType.players("Marwa"), GameDifficulty.EASY));
        for (GameDifficulty difficulty
                : ChallengeType.QUIZ_MASTER.getDifficulties()) {
            assertFalse(ChallengeType.QUIZ_MASTER
                    .createMatch(ChallengeType.players("Marwa"), difficulty)
                    .getBoardTopology().getQuestionSquares().isEmpty());
        }
    }

    @Test
    void challengeMatchesAreOrdinaryTwoPlayerGamesWithTheChallengerFirst() {
        List<PlayerEntry> players = ChallengeType.players("Marwa");
        assertEquals("Marwa", players.get(0).name());
        assertEquals(ChallengeType.RIVAL_NAME, players.get(1).name());
        for (ChallengeType type : ChallengeType.values()) {
            for (GameDifficulty difficulty : type.getDifficulties()) {
                for (int i = 0; i < 20; i++) {
                    GameState match = type.createMatch(players, difficulty);
                    assertEquals(players.get(0), match.getActivePlayer());
                    assertEquals(difficulty, match.getDifficulty());
                    assertTrue(match.isAwaitingRoll());
                    assertEquals(2, match.getPlayers().size());
                }
            }
        }
    }

    // ------------------------------------------ completed turns in the game

    @Test
    void completedTurnsAreCountedPerPlayerByTheGameRules() {
        GameState match = ChallengeType.CAPTURE.createMatch(
                ChallengeType.players("Marwa"), GameDifficulty.EASY);
        PlayerEntry challenger = match.getPlayers().get(0);
        PlayerEntry rival = match.getPlayers().get(1);
        assertEquals(0, match.getCompletedTurns(challenger));

        // Every piece is in the castle, so a 1 cannot move: the turn passes.
        match.recordRoll(challenger, 1);
        assertEquals(1, match.getCompletedTurns(challenger));
        assertEquals(0, match.getCompletedTurns(rival));
        assertEquals(rival, match.getActivePlayer());

        match.recordRoll(rival, 2);
        assertEquals(1, match.getCompletedTurns(rival));
    }

    @Test
    void aSkippedTurnIsNotCountedButTheNextOneIs() {
        GameState match = ChallengeType.CAPTURE.createMatch(
                ChallengeType.players("Marwa"), GameDifficulty.EASY);
        PlayerEntry challenger = match.getPlayers().get(0);
        PlayerEntry rival = match.getPlayers().get(1);
        match.skipNextTurn(rival);

        match.recordRoll(challenger, 1);   // challenger's turn 1 ends
        // the rival's turn is skipped, so the challenger plays again
        assertEquals(challenger, match.getActivePlayer());
        assertEquals(0, match.getCompletedTurns(rival));
        match.recordRoll(challenger, 1);
        assertEquals(2, match.getCompletedTurns(challenger));
    }
}
