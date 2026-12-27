package Model;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Immutable snapshot of an unfinished 2v2 match. Team names and alternating
 * seat order restore partnerships; personal completion is derived from pieces,
 * never treated as removal from rotation. Completed turn counts are separate
 * from the ordinary snapshot to preserve its existing file format.
 */
public record TeamBattleCheckpoint(
        String teamAName,
        String teamBName,
        GameSnapshot board,
        Map<PlayerColor, Integer> completedTurns) {

    public TeamBattleCheckpoint {
        if (board == null || completedTurns == null || board.players().size() != 4) {
            throw new IllegalArgumentException("Incomplete Team Battle checkpoint.");
        }
        TeamBattleRules rules = rulesFor(teamAName, teamBName, board.players());
        if (!rules.getTurnOrder().equals(board.players())) {
            throw new IllegalArgumentException("Invalid Team Battle seating order.");
        }
        teamAName = rules.getTeam(TeamBattleRules.TeamId.A).name();
        teamBName = rules.getTeam(TeamBattleRules.TeamId.B).name();
        if (!board.finishedPlayers().isEmpty() || !board.ranking().isEmpty()) {
            throw new IllegalArgumentException("Team players must remain in turn rotation.");
        }
        if (!board.pieces().keySet().equals(EnumSet.allOf(PlayerColor.class))
                || !completedTurns.keySet().equals(EnumSet.allOf(PlayerColor.class))
                || completedTurns.values().stream().anyMatch(n -> n == null || n < 0)) {
            throw new IllegalArgumentException("Invalid Team Battle piece or turn data.");
        }
        completedTurns = Map.copyOf(completedTurns);
    }

    /** Recreate the immutable teams from A1, B1, A2, B2 seating order. */
    public TeamBattleRules rules() {
        return rulesFor(teamAName, teamBName, board.players());
    }

    private static TeamBattleRules rulesFor(String nameA, String nameB, List<PlayerEntry> players) {
        return new TeamBattleRules(nameA, List.of(players.get(0), players.get(2)),
                nameB, List.of(players.get(1), players.get(3)));
    }
}
