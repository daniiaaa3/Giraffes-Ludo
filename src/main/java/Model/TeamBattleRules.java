package Model;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToIntFunction;
import Model.GameSetup.PlayerEntry;

/**
 * Immutable two-versus-two configuration and team-specific rules.
 * The game board remains the sole source of truth for piece progress;
 * this class neither moves pieces nor maintains a second mutable score.
 */
public final class TeamBattleRules {
    public static final int PIECES_PER_PLAYER = 4;
    public static final int PIECES_PER_TEAM = 8;

    public enum TeamId { A, B }

    public record Team(TeamId id, String name, List<PlayerEntry> members) {
        public Team {
            Objects.requireNonNull(id, "Team ID");
            name = cleanName(name);
            if (members == null || members.size() != 2
                    || members.stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Each team needs two players.");
            }
            members = List.copyOf(members);
            if (members.get(0).equals(members.get(1))) {
                throw new IllegalArgumentException("Team members must be different.");
            }
        }
    }

    private final Team teamA;
    private final Team teamB;
    private final List<PlayerEntry> turnOrder;

    public TeamBattleRules(String nameA, List<PlayerEntry> membersA,
                           String nameB, List<PlayerEntry> membersB) {
        Team a = new Team(TeamId.A, nameA, membersA);
        Team b = new Team(TeamId.B, nameB, membersB);
        if (a.name().toLowerCase(Locale.ROOT)
                .equals(b.name().toLowerCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Choose different team names.");
        }

        // Validate all four players together, retaining avatars and normalizing
        // names through the same validator used by ordinary matches.
        turnOrder = new GameSetup().validate(List.of(a.members().get(0),
                b.members().get(0), a.members().get(1), b.members().get(1)));
        teamA = new Team(TeamId.A, a.name(),
                List.of(turnOrder.get(0), turnOrder.get(2)));
        teamB = new Team(TeamId.B, b.name(),
                List.of(turnOrder.get(1), turnOrder.get(3)));
    }

    private static String cleanName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Enter a team name.");
        }
        return name.trim();
    }

    public List<Team> getTeams() { return List.of(teamA, teamB); }

    /** A1, B1, A2, B2: the teams alternate in normal cyclic turn order. */
    public List<PlayerEntry> getTurnOrder() { return turnOrder; }

    public Team getTeam(TeamId id) {
        if (id == null) throw new IllegalArgumentException("Unknown team.");
        return id == TeamId.A ? teamA : teamB;
    }

    public Team teamOf(PlayerEntry player) {
        if (player == null) throw new IllegalArgumentException("Unknown team player.");
        if (teamA.members().contains(player)) return teamA;
        if (teamB.members().contains(player)) return teamB;
        throw new IllegalArgumentException("Unknown team player.");
    }

    public PlayerEntry partnerOf(PlayerEntry player) {
        List<PlayerEntry> members = teamOf(player).members();
        return members.get(0).equals(player) ? members.get(1) : members.get(0);
    }

    public boolean areTeammates(PlayerEntry first, PlayerEntry second) {
        return teamOf(first).id() == teamOf(second).id();
    }

    /** Team permission only; normal landing and protection rules still apply. */
    public boolean canCapture(PlayerEntry mover, PlayerEntry target) {
        return !areTeammates(mover, target);
    }

    private int count(PlayerEntry player, ToIntFunction<PlayerEntry> finishedPieces) {
        Objects.requireNonNull(finishedPieces, "Finished piece counter");
        int n = finishedPieces.applyAsInt(player);
        if (n < 0 || n > PIECES_PER_PLAYER) {
            throw new IllegalArgumentException("Invalid finished piece count.");
        }
        return n;
    }

    public int finishedPieces(TeamId id, ToIntFunction<PlayerEntry> finishedPieces) {
        return getTeam(id).members().stream()
                .mapToInt(p -> count(p, finishedPieces)).sum();
    }

    /** No individual completion ends the match; a team needs all eight pieces. */
    public Optional<Team> winningTeam(ToIntFunction<PlayerEntry> finishedPieces) {
        boolean a = finishedPieces(TeamId.A, finishedPieces) == PIECES_PER_TEAM;
        boolean b = finishedPieces(TeamId.B, finishedPieces) == PIECES_PER_TEAM;
        if (a && b) {
            throw new IllegalStateException("Both teams cannot finish in one match.");
        }
        if (a) return Optional.of(teamA);
        if (b) return Optional.of(teamB);
        return Optional.empty();
    }

    /**
     * Identifies whose pieces the turn actor may control. The actor's regular
     * turn remains their own, even when they assist their partner. No piece
     * ownership or color changes, and no control is allowed after victory.
     */
    public Optional<PlayerEntry> controlledPlayer(
            PlayerEntry actor, ToIntFunction<PlayerEntry> finishedPieces) {
        Team team = teamOf(actor);
        PlayerEntry canonical = team.members().get(team.members().indexOf(actor));
        if (winningTeam(finishedPieces).isPresent()) return Optional.empty();
        if (count(canonical, finishedPieces) < PIECES_PER_PLAYER) {
            return Optional.of(canonical);
        }
        PlayerEntry partner = partnerOf(canonical);
        return count(partner, finishedPieces) < PIECES_PER_PLAYER
                ? Optional.of(partner) : Optional.empty();
    }

    public boolean isAssisting(PlayerEntry actor, ToIntFunction<PlayerEntry> finishedPieces) {
        return controlledPlayer(actor, finishedPieces)
                .map(owner -> !owner.equals(actor)).orElse(false);
    }
}
