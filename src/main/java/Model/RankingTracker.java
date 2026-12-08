package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;

import Model.GameSetup.PlayerEntry;

/**
 * Keeps the finishing order of a match.
 *
 * Players receive positions in the order in which they complete their
 * four pieces (FR-8.2). As soon as only one player is left, that player
 * receives the last position and the game is over (FR-8.3).
 *
 * MVC Component: Model
 * SRS Requirements: FR-8.2, FR-8.3
 * Iteration: 3
 */
final class RankingTracker {

    private final List<PlayerEntry> players;
    private final List<PlayerEntry> ranking = new ArrayList<>();

    RankingTracker(List<PlayerEntry> players) {
        this.players = List.copyOf(players);
    }

    /**
     * Gives the next free position to a player who completed all pieces.
     * A player who is already ranked, or any call after the game is over,
     * changes nothing.
     *
     * @param player a player of this match
     * @return true if the player received a position by this call
     * @throws IllegalArgumentException if the player is unknown
     */
    boolean complete(PlayerEntry player) {

        if (!players.contains(player)) {
            throw new IllegalArgumentException("Unknown player.");
        }

        if (isGameOver() || ranking.contains(player)) {
            return false;
        }

        ranking.add(player);

        // FR-8.3: one player left, so that player is last.
        if (ranking.size() == players.size() - 1) {
            players.stream()
                    .filter(p -> !ranking.contains(p))
                    .forEach(ranking::add);
        }

        return true;
    }

    boolean isGameOver() {
        return ranking.size() == players.size();
    }

    /** @return the ranked players, first place first */
    List<PlayerEntry> getRanking() {
        return List.copyOf(ranking);
    }

    /** @return the 1-based position, or empty if not ranked yet */
    OptionalInt positionOf(PlayerEntry player) {
        int index = ranking.indexOf(player);
        return index < 0 ? OptionalInt.empty() : OptionalInt.of(index + 1);
    }
}
