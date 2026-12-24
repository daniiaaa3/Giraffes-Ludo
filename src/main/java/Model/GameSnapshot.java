package Model;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Immutable description of a match at a stable checkpoint.
 *
 * A snapshot holds exactly the data needed to rebuild a
 * {@link GameState}: players, difficulty, the random board layout, every
 * piece, whose turn it is, rankings, the clock and the turn state. It is
 * plain data with value equality, which makes "state before saving equals
 * state after restoring" a direct comparison.
 *
 * Assignment 7 - Bonus 1 (Smart Save and Resume).
 */
public record GameSnapshot(
        GameDifficulty difficulty,
        List<PlayerEntry> players,
        int activeIndex,
        Set<PlayerEntry> finishedPlayers,
        Set<PlayerEntry> skippedPlayers,
        int consecutiveSixes,
        boolean bonusRollPending,
        List<PlayerEntry> ranking,
        long elapsedMillis,
        Map<PlayerColor, List<PiecePosition>> pieces,
        Set<BoardCell> safeSquares,
        Set<BoardCell> surpriseSquares,
        Map<BoardCell, GameDifficulty> questionSquares,
        int turnTimerSeconds,
        long turnTimerRemainingMillis) {

    /** A snapshot of a match played without a turn timer. */
    public GameSnapshot(
            GameDifficulty difficulty,
            List<PlayerEntry> players,
            int activeIndex,
            Set<PlayerEntry> finishedPlayers,
            Set<PlayerEntry> skippedPlayers,
            int consecutiveSixes,
            boolean bonusRollPending,
            List<PlayerEntry> ranking,
            long elapsedMillis,
            Map<PlayerColor, List<PiecePosition>> pieces,
            Set<BoardCell> safeSquares,
            Set<BoardCell> surpriseSquares,
            Map<BoardCell, GameDifficulty> questionSquares) {
        this(difficulty, players, activeIndex, finishedPlayers,
                skippedPlayers, consecutiveSixes, bonusRollPending, ranking,
                elapsedMillis, pieces, safeSquares, surpriseSquares,
                questionSquares, 0, 0L);
    }

    /** Where one piece stands. */
    public record PiecePosition(Piece.State state, int progress) {
        public PiecePosition {
            Objects.requireNonNull(state, "Piece state is missing.");
        }
    }

    public GameSnapshot {
        Objects.requireNonNull(difficulty, "Difficulty is missing.");
        players = List.copyOf(players);
        finishedPlayers = Set.copyOf(finishedPlayers);
        skippedPlayers = Set.copyOf(skippedPlayers);
        ranking = List.copyOf(ranking);
        Map<PlayerColor, List<PiecePosition>> copy =
                new java.util.EnumMap<>(PlayerColor.class);
        pieces.forEach((color, list) -> copy.put(color, List.copyOf(list)));
        pieces = java.util.Collections.unmodifiableMap(copy);
        safeSquares = Set.copyOf(safeSquares);
        surpriseSquares = Set.copyOf(surpriseSquares);
        questionSquares = Map.copyOf(questionSquares);
        // Only the four real limits exist; anything else means "no timer".
        TurnTimerOption option = TurnTimerOption.fromSeconds(turnTimerSeconds);
        turnTimerSeconds = option.getSeconds();
        turnTimerRemainingMillis = option.isOn()
                ? Math.max(0, Math.min(turnTimerRemainingMillis,
                        turnTimerSeconds * 1000L))
                : 0L;
    }
}
