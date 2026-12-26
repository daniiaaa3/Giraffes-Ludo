package Model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules.Team;
import Model.TeamBattleRules.TeamId;

/** Immutable snapshot of one completed two-versus-two match. */
public record TeamBattleHistoryRecord(UUID id, GameDifficulty difficulty,
        TurnTimerOption turnTimer, Duration duration, Instant completedAt,
        TeamResult teamA, TeamResult teamB, TeamId winner) {

    /** Avatar is included in the archived value (unlike PlayerEntry identity). */
    public record PlayerResult(String name, PlayerColor color,
            PlayerAvatar avatar, int finishedPieces) {
        public PlayerResult {
            if (name == null || name.isBlank()) throw new IllegalArgumentException("Missing player name");
            name = name.trim();
            Objects.requireNonNull(color, "Player color");
            Objects.requireNonNull(avatar, "Player avatar");
            if (finishedPieces < 0 || finishedPieces > TeamBattleRules.PIECES_PER_PLAYER) {
                throw new IllegalArgumentException("Invalid finished piece count");
            }
        }

        public PlayerEntry player() {
            return new PlayerEntry(name, color, avatar);
        }
    }

    public record TeamResult(TeamId id, String name, List<PlayerResult> members) {
        public TeamResult {
            Objects.requireNonNull(id, "Team ID");
            if (name == null || name.isBlank()) throw new IllegalArgumentException("Missing team name");
            name = name.trim();
            if (members == null || members.size() != 2) {
                throw new IllegalArgumentException("Each team requires two members");
            }
            members = List.copyOf(members);
        }

        public int finishedPieces() {
            return members.stream().mapToInt(PlayerResult::finishedPieces).sum();
        }
    }

    public TeamBattleHistoryRecord {
        Objects.requireNonNull(id, "Match ID");
        Objects.requireNonNull(difficulty, "Difficulty");
        Objects.requireNonNull(turnTimer, "Turn timer");
        Objects.requireNonNull(duration, "Duration");
        Objects.requireNonNull(completedAt, "Completion time");
        Objects.requireNonNull(teamA, "Team A");
        Objects.requireNonNull(teamB, "Team B");
        Objects.requireNonNull(winner, "Winning team");
        if (duration.isNegative()) throw new IllegalArgumentException("Negative match duration");
        if (teamA.id() != TeamId.A || teamB.id() != TeamId.B) {
            throw new IllegalArgumentException("Invalid team IDs");
        }
        // Apply the same unique name, color and team rules as the live lobby.
        new TeamBattleRules(teamA.name(), teamA.members().stream().map(PlayerResult::player).toList(),
                teamB.name(), teamB.members().stream().map(PlayerResult::player).toList());
        TeamResult winning = winner == TeamId.A ? teamA : teamB;
        TeamResult losing = winner == TeamId.A ? teamB : teamA;
        if (winning.finishedPieces() != TeamBattleRules.PIECES_PER_TEAM
                || losing.finishedPieces() >= TeamBattleRules.PIECES_PER_TEAM) {
            throw new IllegalArgumentException("Exactly the winning team must have eight pieces home");
        }
    }

    public List<TeamResult> teams() { return List.of(teamA, teamB); }
    public TeamResult winningTeam() { return winner == TeamId.A ? teamA : teamB; }
    public TeamResult losingTeam() { return winner == TeamId.A ? teamB : teamA; }

    /** Capture the real completed board, never a fabricated individual ranking. */
    public static TeamBattleHistoryRecord fromGame(UUID id, GameState state) {
        Objects.requireNonNull(state, "Game state");
        TeamBattleRules rules = state.getTeamBattleRules()
                .orElseThrow(() -> new IllegalArgumentException("Not a Team Battle match"));
        Team winner = state.getWinningTeam()
                .orElseThrow(() -> new IllegalArgumentException("Team match is unfinished"));
        GameResult result = state.getResult().orElseThrow();
        return new TeamBattleHistoryRecord(id, result.difficulty(),
                TurnTimerOption.fromSeconds(state.getTurnTimerSeconds()),
                result.duration(), result.completedAt(),
                snapshot(rules.getTeam(TeamId.A), state),
                snapshot(rules.getTeam(TeamId.B), state), winner.id());
    }

    private static TeamResult snapshot(Team team, GameState state) {
        return new TeamResult(team.id(), team.name(), team.members().stream()
                .map(p -> new PlayerResult(p.name(), p.color(), p.avatar(),
                        state.getFinishedPieceCount(p))).toList());
    }
}
