package Model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import Model.GameSetup.PlayerEntry;

/**
 * One local tournament: the same validated players play three or five
 * ordinary Ludo matches at one difficulty. No game rules or history
 * storage are changed by this model.
 */
public final class TournamentSession {

    public enum Phase { READY, PLAYING, BETWEEN_ROUNDS, COMPLETED, ABANDONED }

    /** A completed round with its original, immutable match result. */
    public record RoundResult(int number, GameResult result) { }

    /** Equal points and wins share a competition rank (1, 1, 3...). */
    public record Standing(int rank, PlayerEntry player, int points, int wins) { }

    /**
     * In-progress tournament metadata. The active board, if any, is saved
     * separately; standings are derived from these immutable round results.
     */
    public record Checkpoint(UUID id, List<PlayerEntry> players,
                             GameDifficulty difficulty, int totalRounds,
                             Phase phase, List<RoundResult> rounds) {
        public Checkpoint {
            if (id == null || players == null || difficulty == null
                    || phase == null || rounds == null
                    || players.stream().anyMatch(java.util.Objects::isNull)
                    || rounds.stream().anyMatch(java.util.Objects::isNull)) {
                throw new IllegalArgumentException("Incomplete tournament checkpoint.");
            }
            players = List.copyOf(players);
            rounds = List.copyOf(rounds);
        }
    }

    private final UUID id;
    private final List<PlayerEntry> players;
    private final GameDifficulty difficulty;
    private final int totalRounds;
    private final List<RoundResult> rounds = new ArrayList<>();
    private Phase phase = Phase.READY;

    public TournamentSession(List<PlayerEntry> players,
                             GameDifficulty difficulty, int totalRounds) {
        this(UUID.randomUUID(), players, difficulty, totalRounds);
    }

    private TournamentSession(UUID id, List<PlayerEntry> players,
                              GameDifficulty difficulty, int totalRounds) {
        this.id = java.util.Objects.requireNonNull(id);
        this.players = new GameSetup().validate(players);
        if (difficulty == null) {
            throw new IllegalArgumentException("Choose a difficulty.");
        }
        if (totalRounds != 3 && totalRounds != 5) {
            throw new IllegalArgumentException("Choose 3 or 5 rounds.");
        }
        this.difficulty = difficulty;
        this.totalRounds = totalRounds;
    }

    /** Only in-progress tournaments can be resumed. */
    public Checkpoint createCheckpoint() {
        if (phase != Phase.PLAYING && phase != Phase.BETWEEN_ROUNDS) {
            throw new IllegalStateException("Only an in-progress tournament can be saved.");
        }
        return new Checkpoint(id, players, difficulty, totalRounds, phase, rounds);
    }

    /**
     * Replays validated completed rounds to reconstruct scores and the phase.
     * An active round is reopened without awarding any additional points.
     */
    public static TournamentSession restore(Checkpoint checkpoint) {
        if (checkpoint == null) {
            throw new IllegalArgumentException("Tournament checkpoint is missing.");
        }
        if (checkpoint.phase() != Phase.PLAYING
                && checkpoint.phase() != Phase.BETWEEN_ROUNDS) {
            throw new IllegalArgumentException("Tournament checkpoint is not resumable.");
        }
        TournamentSession restored = new TournamentSession(checkpoint.id(),
                checkpoint.players(), checkpoint.difficulty(), checkpoint.totalRounds());
        int completed = checkpoint.rounds().size();
        if (completed >= restored.getTotalRounds()
                || (checkpoint.phase() == Phase.BETWEEN_ROUNDS && completed == 0)) {
            throw new IllegalArgumentException("Invalid completed round count.");
        }
        for (RoundResult round : checkpoint.rounds()) {
            int expected = restored.startRound();
            if (round.number() != expected) {
                throw new IllegalArgumentException("Tournament rounds must be consecutive.");
            }
            restored.recordRound(expected, round.result());
        }
        if (checkpoint.phase() == Phase.PLAYING) {
            restored.startRound();
        }
        if (restored.getPhase() != checkpoint.phase()) {
            throw new IllegalArgumentException("Invalid tournament checkpoint phase.");
        }
        return restored;
    }

    public UUID getId() { return id; }
    public List<PlayerEntry> getPlayers() { return players; }
    public GameDifficulty getDifficulty() { return difficulty; }
    public int getTotalRounds() { return totalRounds; }
    public Phase getPhase() { return phase; }
    public int getCompletedRounds() { return rounds.size(); }
    public List<RoundResult> getRounds() { return List.copyOf(rounds); }

    /**
     * Starts exactly one round. The returned number is captured by the
     * controller in that round's completion callback.
     */
    public int startRound() {
        if (phase != Phase.READY && phase != Phase.BETWEEN_ROUNDS) {
            throw new IllegalStateException("A new round cannot start now.");
        }
        phase = Phase.PLAYING;
        return rounds.size() + 1;
    }

    /**
     * Accepts only the currently active round, with all original players
     * ranked once and the same difficulty. Rejected events never mutate
     * the tournament. The number prevents stale or duplicate callbacks
     * from awarding points to a newer round.
     */
    public void recordRound(int roundNumber, GameResult result) {
        if (phase != Phase.PLAYING || roundNumber != rounds.size() + 1) {
            throw new IllegalStateException("This round is not active.");
        }
        if (result == null || result.difficulty() != difficulty
                || result.duration().isNegative()
                || result.ranking().size() != players.size()
                || !new HashSet<>(result.ranking()).equals(new HashSet<>(players))) {
            throw new IllegalArgumentException("Invalid tournament round result.");
        }

        // Identity is defined by GameSetup; preserve the tournament's original
        // avatar selections rather than accepting cosmetic changes in a result.
        List<PlayerEntry> ranking = result.ranking().stream()
                .map(p -> players.get(players.indexOf(p))).toList();
        GameResult canonicalResult = new GameResult(ranking, difficulty,
                result.duration(), result.completedAt());
        rounds.add(new RoundResult(roundNumber, canonicalResult));
        phase = rounds.size() == totalRounds
                ? Phase.COMPLETED : Phase.BETWEEN_ROUNDS;
    }

    /** Abandoning does not award points for an unfinished round. */
    public void abandon() {
        if (phase == Phase.COMPLETED) {
            throw new IllegalStateException("A completed tournament cannot be abandoned.");
        }
        phase = Phase.ABANDONED;
    }

    public static int pointsForPosition(int position) {
        return switch (position) {
            case 1 -> 5;
            case 2 -> 3;
            case 3 -> 2;
            case 4 -> 1;
            default -> throw new IllegalArgumentException("Position must be 1-4.");
        };
    }

    /** Derive standings from completed rounds rather than maintaining two scores. */
    public List<Standing> getStandings() {
        record Score(PlayerEntry player, int points, int wins) { }
        List<Score> scores = new ArrayList<>();
        for (PlayerEntry player : players) {
            int points = 0;
            int wins = 0;
            for (RoundResult round : rounds) {
                int position = round.result().ranking().indexOf(player) + 1;
                points += pointsForPosition(position);
                if (position == 1) wins++;
            }
            scores.add(new Score(player, points, wins));
        }
        // List.sort is stable: setup order is used only to display exact ties,
        // never as an artificial tie-breaker.
        scores.sort(Comparator.comparingInt(Score::points).reversed()
                .thenComparing(Comparator.comparingInt(Score::wins).reversed()));

        List<Standing> standings = new ArrayList<>();
        int rank = 1;
        for (int i = 0; i < scores.size(); i++) {
            Score score = scores.get(i);
            if (i > 0) {
                Score previous = scores.get(i - 1);
                if (score.points() != previous.points() || score.wins() != previous.wins()) {
                    rank = i + 1;
                }
            }
            standings.add(new Standing(rank, score.player(), score.points(), score.wins()));
        }
        return List.copyOf(standings);
    }

    /** All equally ranked winners; empty until the tournament is complete. */
    public List<PlayerEntry> getChampions() {
        if (phase != Phase.COMPLETED) return List.of();
        return getStandings().stream().filter(s -> s.rank() == 1)
                .map(Standing::player).toList();
    }

    public Optional<RoundResult> getLastRound() {
        return rounds.isEmpty() ? Optional.empty() : Optional.of(rounds.get(rounds.size() - 1));
    }
}


