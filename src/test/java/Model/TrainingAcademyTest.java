package Model;

import Model.GameSetup.PlayerColor;
import Model.Piece.State;
import Model.TrainingAcademy.Lesson;
import Model.TrainingAcademy.Token;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class TrainingAcademyTest {
    private final TrainingAcademy academy = new TrainingAcademy();

    private Token token(PlayerColor color, int id) {
        return academy.tokens().stream().filter(p -> p.color() == color && p.id() == id)
                .findFirst().orElseThrow();
    }
    private Token red(int id) { return token(PlayerColor.RED, id); }
    private Token blue(int id) { return token(PlayerColor.BLUE, id); }

    @Test void allLessonsAndAllChoicesResolve() {
        for (Lesson lesson : Lesson.values()) {
            academy.load(lesson);
            int choices = academy.challenge().options().size();
            int correctCount = 0;
            for (int choice = 0; choice < choices; choice++) {
                academy.load(lesson);
                if (academy.answer(choice).correct()) correctCount++;
                assertTrue(academy.result().isPresent(), lesson.toString());
                assertEquals(8, academy.tokens().size());
            }
            assertEquals(1, correctCount, lesson.toString());
        }
        assertEquals(Lesson.values().length, academy.completedCount());
        assertEquals(Lesson.values().length, academy.correctCount());
    }

    @Test void captureReturnsOpponentToCastleEvenAfterWrongPrediction() {
        academy.load(Lesson.CAPTURE);
        int landing = red(0).progress() + 3;
        assertFalse(academy.answer(0).correct());
        assertEquals(landing, red(0).progress());
        assertEquals(State.CASTLE, blue(0).state());
        assertEquals("Blue", academy.activePlayer());
    }

    @Test void protectedSquareAllowsCoexistence() {
        academy.load(Lesson.SAFE);
        assertTrue(academy.isProtected(blue(0).cell()));
        assertTrue(academy.answer(0).correct());
        assertEquals(red(0).cell(), blue(0).cell());
        assertEquals(State.TRACK, blue(0).state());
    }

    @Test void backwardMovementCanCapture() {
        academy.load(Lesson.BACKWARD_CAPTURE);
        int from = red(0).progress();
        academy.answer(1);
        assertEquals(from - 3, red(0).progress());
        assertEquals(State.CASTLE, blue(0).state());
    }

    @Test void doubleBlockStopsMoverAndCannotBeCaptured() {
        academy.load(Lesson.STOP_BLOCK);
        int original = red(0).progress();
        academy.answer(1);
        assertEquals(original + 2, red(0).progress());
        assertEquals(blue(0).cell(), blue(1).cell());
        assertEquals(State.TRACK, blue(0).state());
        assertEquals(State.TRACK, blue(1).state());
    }

    @Test void fullMoveTakesPriorityOverPartialMove() {
        academy.load(Lesson.ALTERNATIVE);
        int first = red(0).progress(), second = red(1).progress();
        academy.answer(1);
        assertEquals(first, red(0).progress());
        assertEquals(second + 5, red(1).progress());
    }

    @Test void immediateBlockAndStartBlockCannotBeCrossed() {
        academy.load(Lesson.IMMEDIATE);
        var initial = academy.tokens();
        academy.answer(1);
        assertEquals(initial, academy.tokens());
        assertEquals("Blue", academy.activePlayer());
        academy.load(Lesson.BLOCK_START);
        academy.answer(1);
        assertEquals(State.CASTLE, red(0).state());
        assertEquals("Red", academy.activePlayer());
    }

    @Test void createAndBreakOwnDoubleBlock() {
        academy.load(Lesson.FORM_BLOCK);
        academy.answer(1);
        assertEquals(red(0).cell(), red(1).cell());
        academy.load(Lesson.BREAK_BLOCK);
        assertEquals(red(0).cell(), red(1).cell());
        academy.answer(0);
        assertNotEquals(red(0).cell(), red(1).cell());
    }

    @Test void backwardMovementAlsoStopsAtBlock() {
        academy.load(Lesson.BACKWARD_BLOCK);
        int original = red(0).progress();
        academy.answer(0);
        assertEquals(original - 1, red(0).progress());
        assertEquals(blue(0).cell(), blue(1).cell());
    }

    @Test void consecutiveSixesCancelThirdRollButPreserveEarlierMoves() {
        academy.load(Lesson.SIX_STREAK);
        List<Token> initial = academy.tokens();
        academy.answer(1);
        assertEquals(initial, academy.tokens());
        assertEquals("Blue", academy.activePlayer());
    }

    @Test void specialDiceAndHomePathUseCorrectDistances() {
        academy.load(Lesson.BOOST);
        int original = red(0).progress();
        academy.answer(1);
        assertEquals(original + 8, red(0).progress());
        academy.load(Lesson.ZERO_BOOST);
        original = red(0).progress();
        academy.answer(0);
        assertEquals(original, red(0).progress());
        academy.load(Lesson.BOOST_RELEASE);
        academy.answer(0);
        assertEquals(0, red(0).progress());
        academy.load(Lesson.ULTRA);
        original = red(0).progress();
        academy.answer(2);
        assertEquals(original + 12, red(0).progress());
        academy.load(Lesson.HOME_DICE);
        original = red(0).progress();
        academy.answer(0);
        assertEquals(original + 2, red(0).progress());
    }

    @Test void exactFinishAndTwoPlayerRanking() {
        academy.load(Lesson.EXACT);
        academy.answer(1);
        assertEquals(State.FINISHED, red(0).state());
        academy.load(Lesson.RANKING);
        academy.answer(1);
        assertEquals(State.FINISHED, red(0).state());
        assertEquals("Match completed", academy.activePlayer());
    }

    @Test void mediumQuestionActuallyAppliesCorrectAndWrongAnswerEffects() {
        academy.load(Lesson.QUESTION);
        int original = red(0).progress();
        academy.answer(0);
        assertEquals(original + 2, red(0).progress());
        academy.retry();
        original = red(0).progress();
        academy.answer(1);
        assertEquals(original - 2, red(0).progress());
    }

    @Test void sixSurpriseEffectsApplyRealOutcomes() {
        academy.load(Lesson.SURPRISE_FINISH); academy.answer(1);
        assertEquals(State.FINISHED, red(0).state());
        academy.load(Lesson.SURPRISE_OPPONENT);
        int original = blue(0).progress();
        academy.answer(0);
        assertEquals(original - 3, blue(0).progress());
        academy.load(Lesson.SURPRISE_CASTLE); academy.answer(1);
        assertEquals(State.CASTLE, red(0).state());
        academy.load(Lesson.SURPRISE_BACK);
        original = red(0).progress();
        academy.answer(0);
        assertEquals(original - 3, red(0).progress());
        academy.load(Lesson.SURPRISE_SKIP); academy.answer(1);
        assertEquals("Blue", academy.activePlayer());
        academy.load(Lesson.SURPRISE_ULTRA);
        original = red(0).progress();
        academy.answer(0);
        assertEquals(original + 6, red(0).progress());
    }

    @Test void retryDoesNotEraseMasteryAndResetClearsProgress() {
        academy.load(Lesson.CAPTURE); academy.answer(1);
        academy.retry();
        assertFalse(academy.result().isPresent());
        academy.answer(0);
        assertEquals(1, academy.completedCount());
        assertEquals(1, academy.correctCount());
        academy.resetProgress();
        assertEquals(0, academy.completedCount());
        assertEquals(Lesson.RELEASE, academy.lesson());
    }

    @Test void repeatedOrInvalidAnswerIsRejectedWithoutChangingState() {
        assertThrows(IllegalArgumentException.class, () -> academy.answer(-1));
        academy.answer(0);
        List<Token> snapshot = academy.tokens();
        assertThrows(IllegalStateException.class, () -> academy.answer(0));
        assertEquals(snapshot, academy.tokens());
    }
}
