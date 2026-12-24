package Model;

import Model.GameSetup.PlayerColor;
import Model.TrainingAcademy.Lesson;
import Model.TrainingAcademy.Phase;
import org.junit.jupiter.api.Test;

import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TrainingAcademyTest {
    private final TrainingAcademy academy = new TrainingAcademy();

    private Piece red(int id) { return academy.practiceState().getPieces(PlayerColor.RED).get(id); }
    private Piece blue(int id) { return academy.practiceState().getPieces(PlayerColor.BLUE).get(id); }

    private void playToEnd(boolean correct) {
        int actions = 0;
        while (academy.phase() != Phase.COMPLETE) {
            assertTrue(actions++ < 12, academy.lesson().toString());
            switch (academy.phase()) {
                case ROLL -> academy.rollDice();
                case SELECT_PIECE -> {
                    assertFalse(academy.guidedPieces().isEmpty());
                    academy.selectPiece(academy.guidedPieces().get(0));
                }
                case REVEAL_EFFECT -> academy.revealEffect();
                case QUESTION -> academy.demonstrateQuestion(correct);
                default -> fail("Unexpected training phase");
            }
        }
    }

    @Test void all29LessonsArePlayableIncludingBothQuestionOutcomes() {
        assertEquals(29, Lesson.values().length);
        for (Lesson lesson : Lesson.values()) {
            academy.load(lesson);
            playToEnd(true);
            if (lesson.group().equals("Questions")) {
                academy.replay(); playToEnd(false);
            }
        }
        assertEquals(29, academy.completedCount());
    }

    @Test void rollDoesNotMovePieceUntilLearnerSelectsIt() {
        assertEquals(Phase.ROLL, academy.phase());
        assertEquals(6, academy.upcomingRoll().orElseThrow().steps());
        academy.rollDice();
        assertTrue(red(0).isInCastle());
        assertEquals(Phase.SELECT_PIECE, academy.phase());
        assertTrue(academy.guidedPieces().contains(red(0)));
        academy.selectPiece(red(0));
        assertEquals(0, red(0).getProgress());
        assertEquals(Phase.COMPLETE, academy.phase());
    }

    @Test void captureReturnsOpponentToCastle() {
        academy.load(Lesson.CAPTURE);
        int start = red(0).getProgress();
        playToEnd(true);
        assertEquals(start + 3, red(0).getProgress());
        assertTrue(blue(0).isInCastle());
    }

    @Test void safeLandingDoesNotCapture() {
        academy.load(Lesson.SAFE);
        assertTrue(academy.practiceState().isProtectedSquare(academy.practiceState().getBoardCell(blue(0)).orElseThrow()));
        playToEnd(true);
        assertEquals(academy.practiceState().getBoardCell(red(0)), academy.practiceState().getBoardCell(blue(0)));
        assertFalse(blue(0).isInCastle());
    }

    @Test void forwardAndBackwardDoubleBlocksStopMovement() {
        academy.load(Lesson.STOP_BLOCK);
        int start = red(0).getProgress();
        playToEnd(true);
        assertEquals(start + 2, red(0).getProgress());
        assertFalse(blue(0).isInCastle());
        assertFalse(blue(1).isInCastle());
        academy.load(Lesson.BACKWARD_BLOCK);
        start = red(0).getProgress();
        playToEnd(true);
        assertEquals(start - 1, red(0).getProgress());
    }

    @Test void fullMoveLessonHighlightsOnlyTheLegalAlternative() {
        academy.load(Lesson.ALTERNATIVE);
        int first = red(0).getProgress(), second = red(1).getProgress();
        academy.rollDice();
        assertEquals(List.of(red(1)), academy.guidedPieces());
        assertThrows(IllegalArgumentException.class, () -> academy.selectPiece(red(0)));
        academy.selectPiece(red(1));
        assertEquals(first, red(0).getProgress());
        assertEquals(second + 5, red(1).getProgress());
    }

    @Test void allThreeSixesAreActuallyRolled() {
        academy.load(Lesson.SIX_STREAK);
        for (int i = 1; i <= 2; i++) {
            assertEquals(6, academy.upcomingRoll().orElseThrow().steps());
            academy.rollDice(); academy.selectPiece(red(0));
            assertEquals(i * 6, red(0).getProgress());
        }
        assertEquals(6, academy.upcomingRoll().orElseThrow().steps());
        academy.rollDice();
        assertEquals(Phase.COMPLETE, academy.phase());
        assertEquals(12, red(0).getProgress());
        assertEquals("Blue", academy.activePlayer());
    }

    @Test void advancedDiceAndHomePathUseActualMovementRules() {
        academy.load(Lesson.BOOST);
        int start = red(0).getProgress();
        assertEquals(3, academy.upcomingRoll().orElseThrow().special());
        playToEnd(true);
        assertEquals(start + 8, red(0).getProgress());

        academy.load(Lesson.ULTRA);
        start = red(0).getProgress();
        assertEquals("UltraBoost", academy.upcomingRoll().orElseThrow().specialName());
        playToEnd(true);
        assertEquals(start + 12, red(0).getProgress());

        academy.load(Lesson.HOME_DICE);
        start = red(0).getProgress();
        playToEnd(true);
        assertEquals(start + 2, red(0).getProgress());
    }

    @Test void zeroBoostStillPermitsReleaseOnSix() {
        academy.load(Lesson.ZERO_BOOST);
        int start = red(0).getProgress();
        playToEnd(true);
        assertEquals(start, red(0).getProgress());
        academy.load(Lesson.BOOST_RELEASE);
        playToEnd(true);
        assertEquals(0, red(0).getProgress());
    }

    @Test void exactFinishShowsOvershootAndSubsequentLegalRoll() {
        academy.load(Lesson.EXACT);
        int start = red(0).getProgress();
        academy.rollDice();
        assertEquals(start, red(0).getProgress());
        assertEquals("Blue", academy.activePlayer());
        academy.rollDice();
        assertEquals("Red", academy.activePlayer());
        academy.rollDice(); academy.selectPiece(red(0));
        assertTrue(red(0).isFinished());
    }

    @Test void questionLandingIsOnRealQuestionSquareAndBothEffectsWork() {
        for (Lesson lesson : List.of(Lesson.EASY_QUESTION, Lesson.QUESTION, Lesson.HARD_QUESTION)) {
            for (boolean correct : new boolean[]{true, false}) {
                academy.load(lesson);
                academy.rollDice(); academy.selectPiece(red(0));
                assertEquals(Phase.QUESTION, academy.phase());
                assertTrue(QuestionSquareResolver.forPiece(academy.practiceState(), red(0)).isPresent());
                int before = red(0).getProgress(), steps = academy.questionDistance();
                academy.demonstrateQuestion(correct);
                assertEquals(before + (correct ? steps : -steps), red(0).getProgress());
            }
        }
    }

    @Test void surpriseLandingIsOnRealGiftSquareAndRevealsAfterMove() {
        academy.load(Lesson.SURPRISE_FINISH);
        academy.rollDice(); academy.selectPiece(red(0));
        assertEquals(Phase.REVEAL_EFFECT, academy.phase());
        assertTrue(SurpriseSquareResolver.forPiece(academy.practiceState(), red(0)));
        academy.revealEffect();
        assertTrue(red(0).isFinished());
    }

    @Test void opponentSurpriseSelectsOpponentThenRollsHalfRoundedUp() {
        academy.load(Lesson.SURPRISE_OPPONENT);
        academy.rollDice(); academy.selectPiece(red(0)); academy.revealEffect();
        assertEquals(List.of(blue(0)), academy.guidedPieces());
        int before = blue(0).getProgress();
        academy.selectPiece(blue(0));
        assertEquals(5, academy.upcomingRoll().orElseThrow().steps());
        assertEquals(0, academy.upcomingRoll().orElseThrow().special());
        academy.rollDice();
        assertEquals(before - 3, blue(0).getProgress());
    }

    @Test void skipAndBonusSurprisesAreDemonstratedWithActualTurnRules() {
        academy.load(Lesson.SURPRISE_SKIP);
        playToEnd(true);
        assertEquals("Blue", academy.activePlayer());
        academy.load(Lesson.SURPRISE_ULTRA);
        academy.rollDice(); academy.selectPiece(red(0)); academy.revealEffect();
        int start = red(0).getProgress();
        assertEquals("UltraBoost", academy.upcomingRoll().orElseThrow().specialName());
        academy.rollDice(); academy.selectPiece(red(0));
        assertEquals(start + 6, red(0).getProgress());
    }

    @Test void replayUsesFreshStateButKeepsCompletionAndResetClearsProgress() {
        academy.load(Lesson.CAPTURE); playToEnd(true);
        GameState old = academy.practiceState();
        academy.replay();
        assertNotSame(old, academy.practiceState());
        assertEquals(1, academy.completedCount());
        assertEquals(Phase.ROLL, academy.phase());
        academy.restartAll();
        assertEquals(0, academy.completedCount());
        assertEquals(Lesson.RELEASE, academy.lesson());
    }

    @Test void invalidPhaseAndPieceActionsDoNotAdvancePractice() {
        assertThrows(IllegalStateException.class, () -> academy.selectPiece(red(0)));
        academy.rollDice();
        assertThrows(IllegalArgumentException.class, () -> academy.selectPiece(blue(0)));
        assertEquals(Phase.SELECT_PIECE, academy.phase());
        assertTrue(red(0).isInCastle());
    }
}
