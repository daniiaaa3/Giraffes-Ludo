package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;

/**
 * Tests surprise event probabilities and selection.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public class SurpriseEventTest {

    private SurpriseEvent selectAt(int value) {
        Random fixedRandom = new Random() {
            @Override
            public int nextInt(int bound) {
                assertEquals(100, bound);
                return value;
            }
        };

        return new SurpriseEventSelector(fixedRandom)
                .selectEvent();
    }

    @Test
    void totalProbabilityIs100() {
        int total = Arrays.stream(SurpriseEvent.values())
                .mapToInt(SurpriseEvent::getProbability)
                .sum();

        assertEquals(100, total);
    }

    @Test
    void selectsDirectToFinish() {
        assertEquals(SurpriseEvent.DIRECT_TO_FINISH,
                selectAt(0));
        assertEquals(SurpriseEvent.DIRECT_TO_FINISH,
                selectAt(9));
    }

    @Test
    void selectsOpponentBackward() {
        assertEquals(SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                selectAt(10));
        assertEquals(SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                selectAt(19));
    }

    @Test
    void selectsReturnToCastle() {
        assertEquals(SurpriseEvent.RETURN_TO_CASTLE,
                selectAt(20));
        assertEquals(SurpriseEvent.RETURN_TO_CASTLE,
                selectAt(29));
    }

    @Test
    void selectsBackwardThree() {
        assertEquals(SurpriseEvent.MOVE_BACKWARD_THREE,
                selectAt(30));
        assertEquals(SurpriseEvent.MOVE_BACKWARD_THREE,
                selectAt(59));
    }

    @Test
    void selectsSkipNextTurn() {
        assertEquals(SurpriseEvent.SKIP_NEXT_TURN,
                selectAt(60));
        assertEquals(SurpriseEvent.SKIP_NEXT_TURN,
                selectAt(89));
    }

    @Test
    void selectsUltraBoostBonusTurn() {
        assertEquals(SurpriseEvent.ULTRABOOST_BONUS_TURN,
                selectAt(90));
        assertEquals(SurpriseEvent.ULTRABOOST_BONUS_TURN,
                selectAt(99));
    }

    @Test
    void rejectsNullRandom() {
        assertThrows(NullPointerException.class,
                () -> new SurpriseEventSelector(null));
    }

    @Test
    void everyPossibleValueSelectsAnEvent() {
        for (int value = 0; value < 100; value++) {
            assertNotNull(selectAt(value));
        }
    }

    @Test
    void selectionMatchesRequiredDistribution() {
        int[] counts = new int[6];

        for (int value = 0; value < 100; value++) {
            SurpriseEvent event = selectAt(value);
            counts[event.ordinal()]++;
        }

        assertArrayEquals(
                new int[]{10, 10, 10, 30, 30, 10},
                counts);
    }
}