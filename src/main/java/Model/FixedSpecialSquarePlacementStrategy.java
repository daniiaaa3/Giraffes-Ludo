package Model;

import java.util.List;
import java.util.Objects;
import java.util.Set;

import Model.EasyBoard.BoardCell;

/**
 * Placement strategy that always returns one previously chosen layout.
 *
 * A saved game must come back with exactly the Safe, Question and Surprise
 * squares it was saved with. The boards already accept a
 * {@link SpecialSquarePlacementStrategy}, so resuming simply supplies this
 * strategy instead of the random one.
 *
 * Assignment 7 - Bonus 1 (Smart Save and Resume).
 */
public final class FixedSpecialSquarePlacementStrategy
        implements SpecialSquarePlacementStrategy {

    private final Placement placement;

    public FixedSpecialSquarePlacementStrategy(Placement placement) {
        this.placement = Objects.requireNonNull(
                placement, "Placement cannot be null");
    }

    @Override
    public Placement place(
            List<BoardCell> sharedTrack,
            Set<BoardCell> fixedSquares,
            int safeCount,
            int questionsPerDifficulty,
            int surpriseCount) {
        // The saved layout was valid when it was created; the counts asked
        // for must still match it, otherwise the save belongs to a
        // different board version.
        if (placement.safeSquares().size() != safeCount
                || placement.surpriseSquares().size() != surpriseCount
                || placement.questionSquares().size()
                        != 3 * questionsPerDifficulty) {
            throw new IllegalArgumentException(
                    "The saved board layout does not fit this board.");
        }
        for (BoardCell cell : placement.safeSquares()) {
            requireOnTrack(sharedTrack, fixedSquares, cell);
        }
        for (BoardCell cell : placement.surpriseSquares()) {
            requireOnTrack(sharedTrack, fixedSquares, cell);
        }
        for (BoardCell cell : placement.questionSquares().keySet()) {
            requireOnTrack(sharedTrack, fixedSquares, cell);
        }
        return placement;
    }

    private static void requireOnTrack(
            List<BoardCell> sharedTrack,
            Set<BoardCell> fixedSquares,
            BoardCell cell) {
        if (!sharedTrack.contains(cell) || fixedSquares.contains(cell)) {
            throw new IllegalArgumentException(
                    "The saved board layout uses an invalid square.");
        }
    }
}
