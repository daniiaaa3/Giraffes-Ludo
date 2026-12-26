package Model;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import Model.TeamBattleHistoryRecord.PlayerResult;
import Model.TeamBattleHistoryRecord.TeamResult;

/** Pure, read-only aggregation of completed Team Battle history. */
public final class TeamBattleStatistics {
    private TeamBattleStatistics() { }

    public record Standing(int rank, String teamName, List<PlayerResult> members,
            int matches, int wins, int losses, double averagePiecesHome,
            Duration averageDuration) {
        public Standing {
            members = List.copyOf(members);
        }
        /** Ratio from zero to one. */
        public double winRate() { return matches == 0 ? 0 : (double) wins / matches; }
    }

    public record Summary(int matches, List<Standing> standings,
            Map<GameDifficulty, Integer> difficultyCounts, Duration averageDuration) {
        public Summary {
            standings = List.copyOf(standings);
            difficultyCounts = Map.copyOf(difficultyCounts);
        }
        public int teams() { return standings.size(); }
        public int matchesAt(GameDifficulty difficulty) {
            return difficultyCounts.getOrDefault(difficulty, 0);
        }
    }

    // Names are local player identities in this game. The same named team with
    // different members is a separate statistical entry; colors are cosmetic.
    private record TeamKey(String name, String member1, String member2) {
        static TeamKey of(TeamResult team) {
            List<String> names = team.members().stream().map(p -> normalize(p.name())).sorted().toList();
            return new TeamKey(normalize(team.name()), names.get(0), names.get(1));
        }
    }

    private static final class Totals {
        final TeamKey key;
        final TeamResult latest;
        int matches;
        int wins;
        long pieces;
        double durationSeconds;

        Totals(TeamKey key, TeamResult latest) { this.key = key; this.latest = latest; }

        void add(TeamResult team, boolean won, Duration duration) {
            matches++;
            if (won) wins++;
            pieces += team.finishedPieces();
            durationSeconds += seconds(duration);
        }

        Standing standing(int rank) {
            return new Standing(rank, latest.name(), latest.members(), matches, wins, matches - wins,
                    (double) pieces / matches, average(durationSeconds, matches));
        }
    }

    /** Null difficulty means all levels. Does not alter the input list or archive. */
    public static Summary calculate(List<TeamBattleHistoryRecord> records, GameDifficulty difficulty) {
        Objects.requireNonNull(records, "History");
        List<TeamBattleHistoryRecord> selected = records.stream()
                .filter(r -> difficulty == null || r.difficulty() == difficulty)
                .sorted(Comparator.comparing(TeamBattleHistoryRecord::completedAt).reversed()
                        .thenComparing(TeamBattleHistoryRecord::id))
                .toList();

        Map<TeamKey, Totals> totals = new HashMap<>();
        Map<GameDifficulty, Integer> levels = new EnumMap<>(GameDifficulty.class);
        for (GameDifficulty level : GameDifficulty.values()) levels.put(level, 0);
        double elapsed = 0;
        for (TeamBattleHistoryRecord match : selected) {
            elapsed += seconds(match.duration());
            levels.merge(match.difficulty(), 1, Integer::sum);
            for (TeamResult team : match.teams()) {
                TeamKey key = TeamKey.of(team);
                totals.computeIfAbsent(key, k -> new Totals(k, team))
                        .add(team, team.id() == match.winner(), match.duration());
            }
        }

        // Most wins first, then exact win rate. Identical scores share a rank.
        List<Totals> ordered = new ArrayList<>(totals.values());
        ordered.sort((a, b) -> {
            int score = compareScore(a, b);
            if (score != 0) return score;
            int name = a.key.name().compareTo(b.key.name());
            if (name != 0) return name;
            int first = a.key.member1().compareTo(b.key.member1());
            return first != 0 ? first : a.key.member2().compareTo(b.key.member2());
        });

        List<Standing> standings = new ArrayList<>();
        int rank = 0;
        for (int i = 0; i < ordered.size(); i++) {
            if (i == 0 || compareScore(ordered.get(i - 1), ordered.get(i)) != 0) rank = i + 1;
            standings.add(ordered.get(i).standing(rank));
        }
        return new Summary(selected.size(), standings, levels, average(elapsed, selected.size()));
    }

    private static int compareScore(Totals a, Totals b) {
        int wins = Integer.compare(b.wins, a.wins);
        if (wins != 0) return wins;
        return Long.compare((long) b.wins * a.matches, (long) a.wins * b.matches);
    }

    private static double seconds(Duration duration) {
        return duration.getSeconds() + duration.getNano() / 1_000_000_000.0;
    }

    private static Duration average(double seconds, int matches) {
        return matches == 0 ? Duration.ZERO : Duration.ofSeconds(Math.round(seconds / matches));
    }

    private static String normalize(String value) { return value.strip().toLowerCase(Locale.ROOT); }
}
