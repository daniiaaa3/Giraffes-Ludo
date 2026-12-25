package Model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import Model.GameSetup.PlayerEntry;

/** Completed, immutable tournament archive. Standings are recalculated from
 * actual round rankings so the archive cannot contain contradictory scores. */
public record TournamentHistoryRecord(UUID id, GameDifficulty difficulty,
                                       List<PlayerEntry> players, List<GameResult> rounds) {
    public TournamentHistoryRecord {
        Objects.requireNonNull(id, "Tournament ID");
        if (rounds == null) throw new IllegalArgumentException("Missing rounds");
        TournamentSession verified = new TournamentSession(players, difficulty, rounds.size());
        for (GameResult round : rounds) {
            verified.recordRound(verified.startRound(), round);
        }
        players = verified.getPlayers();
        rounds = verified.getRounds().stream().map(TournamentSession.RoundResult::result).toList();
    }

    public static TournamentHistoryRecord fromSession(TournamentSession session) {
        if (session == null || session.getPhase() != TournamentSession.Phase.COMPLETED) {
            throw new IllegalArgumentException("Only completed tournaments can be archived.");
        }
        return new TournamentHistoryRecord(session.getId(), session.getDifficulty(),
                session.getPlayers(),
                session.getRounds().stream().map(TournamentSession.RoundResult::result).toList());
    }

    public Instant completedAt() { return rounds.get(rounds.size() - 1).completedAt(); }

    public Duration totalDuration() {
        return rounds.stream().map(GameResult::duration).reduce(Duration.ZERO, Duration::plus);
    }

    /** A read-only screen may use this detached completed session. */
    public TournamentSession toSession() {
        TournamentSession result = new TournamentSession(players, difficulty, rounds.size());
        for (GameResult round : rounds) result.recordRound(result.startRound(), round);
        return result;
    }

    public List<TournamentSession.Standing> standings() { return toSession().getStandings(); }
    public List<PlayerEntry> champions() { return toSession().getChampions(); }
}

