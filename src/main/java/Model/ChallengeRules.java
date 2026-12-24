package Model;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerEntry;

/**
 * Turn limits and compatibility rules shared by the challenge definitions.
 */
final class ChallengeRules {

    static final List<GameDifficulty> ALL_DIFFICULTIES = List.of(
            GameDifficulty.EASY, GameDifficulty.MEDIUM, GameDifficulty.HARD);
    /** Easy boards have no question squares, so question goals need more. */
    static final List<GameDifficulty> QUESTION_DIFFICULTIES =
            List.of(GameDifficulty.MEDIUM, GameDifficulty.HARD);

    static final int DOUBLE_BLOCK_TURNS = 30;
    static final int SAFE_ZONE_TURNS = 30;
    static final int QUIZ_STREAK_TURNS = 50;
    static final int COMBO_TURNS = 45;

    private ChallengeRules() {
    }

    static GameState requireState(GameState state) {
        return Objects.requireNonNull(state,
                "This challenge needs the match's game state.");
    }

    /**
     * Home Sprint's limit grows with the real length of the challenger's
     * route to the home path: a six is needed first, then roughly 3.5
     * squares per turn, so half the route plus a ten-turn allowance for
     * the six is demanding but reachable.
     */
    static int homeSprintTurns(GameState state, PlayerEntry challenger) {
        return 10 + state.getEntrySteps(challenger.color()) / 2;
    }

    /**
     * Ensures that the board offers at least two different protected
     * squares on the challenger's own route, so the mission is achievable.
     */
    static void requireReachableSafeSquares(GameState state,
            PlayerEntry challenger) {
        Set<BoardCell> safe = new HashSet<>();
        int entry = state.getEntrySteps(challenger.color());
        for (int progress = 0; progress <= entry; progress++) {
            state.getBoardCellAt(challenger.color(), progress)
                    .filter(state::isProtectedSquare)
                    .ifPresent(safe::add);
        }
        if (safe.size() < 2) {
            throw new IllegalStateException(
                    "This board has fewer than two protected squares on "
                            + "the challenger's route.");
        }
    }
}
