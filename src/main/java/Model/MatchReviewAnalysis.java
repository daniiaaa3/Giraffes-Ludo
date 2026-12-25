package Model;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Predicate;

import Model.GameSetup.PlayerColor;
import Model.MatchReview.Decision;
import Model.MatchReview.Event;
import Model.MatchReview.Fact;
import Model.MatchReview.Frame;
import Model.MatchReview.Recording;
import Model.TurnRollRules.Outcome;

/**
 * Pure analysis of recorded events. No analytics query can mutate the
 * board, alter the recorded result, or submit a Learning Lab answer.
 */
public final class MatchReviewAnalysis {
    private MatchReviewAnalysis() {}

    public enum Focus {
        ALL("All events"),
        ROLLS("Dice rolls"),
        DECISIONS("Piece choices"),
        IMPROVEMENTS("Alternative moves"),
        CAPTURES("Captures"),
        QUESTIONS("Questions"),
        MISSED_QUESTIONS("Incorrect answers"),
        SURPRISES("Surprises"),
        HOME("Pieces reaching home"),
        TIMEOUTS("Timer expirations");

        private final String label;
        Focus(String label) { this.label = label; }
        @Override public String toString() { return label; }

        public boolean matches(Frame frame) {
            return switch (this) {
                case ALL -> true;
                case ROLLS -> frame.event() == Event.ROLL || frame.event() == Event.SURPRISE_ROLL;
                case DECISIONS -> frame.event() == Event.DECISION;
                case IMPROVEMENTS -> frame.isReviewableDecision()
                        && frame.decision().opportunityGap() > 0;
                case CAPTURES -> frame.isCapture();
                case QUESTIONS -> frame.quiz() != null;
                case MISSED_QUESTIONS -> frame.quiz() != null && !frame.quiz().correct();
                case SURPRISES -> frame.event() == Event.SURPRISE || frame.event() == Event.SURPRISE_ROLL;
                case HOME -> frame.isFinishedPiece();
                case TIMEOUTS -> frame.event() == Event.TIMEOUT;
            };
        }
    }

    /** Small, testable index model shared by replay navigation and filters. */
    public static final class Timeline {
        private final Recording recording;
        private Focus focus = Focus.ALL;
        private int player = -1;
        private List<Integer> positions;
        private int cursor;

        public Timeline(Recording recording) {
            this.recording = Objects.requireNonNull(recording);
            positions = indices(recording, focus, player);
        }

        public List<Integer> visiblePositions() { return positions; }
        public boolean empty() { return positions.isEmpty(); }
        public int cursor() { return cursor; }

        /** -1 when a filter has no matching frame. */
        public int frameIndex() { return empty() ? -1 : positions.get(cursor); }
        public Frame current() {
            if (empty()) throw new IllegalStateException("No events match the current filter.");
            return recording.at(frameIndex());
        }

        public boolean hasPrevious() { return !empty() && cursor > 0; }
        public boolean hasNext() { return !empty() && cursor + 1 < positions.size(); }

        public void filter(Focus focus, int actorSeat) {
            if (actorSeat < -1 || actorSeat >= recording.summary().players().size()) {
                throw new IllegalArgumentException("Unknown player filter.");
            }
            int old = frameIndex();
            this.focus = Objects.requireNonNull(focus);
            this.player = actorSeat;
            this.positions = indices(recording, focus, player);
            cursor = 0;
            if (old >= 0 && !empty()) {
                while (hasNext() && frameIndex() < old) cursor++;
            }
        }

        public void seek(int visibleIndex) {
            if (visibleIndex < 0 || visibleIndex >= positions.size()) {
                throw new IndexOutOfBoundsException("Event is outside this filter.");
            }
            cursor = visibleIndex;
        }

        public boolean next() {
            if (!hasNext()) return false;
            cursor++;
            return true;
        }

        public boolean previous() {
            if (!hasPrevious()) return false;
            cursor--;
            return true;
        }

        public void jumpToFrame(int frame) {
            if (frame < 0 || frame >= recording.size()) {
                throw new IndexOutOfBoundsException("Unknown recorded frame.");
            }
            // A direct jump from a highlight opens the whole timeline so
            // the player can see what happened before and afterward.
            filter(Focus.ALL, -1);
            seek(frame);
        }
    }

    public static List<Integer> indices(Recording recording, Focus focus, int actorSeat) {
        Objects.requireNonNull(recording);
        Objects.requireNonNull(focus);
        if (actorSeat < -1 || actorSeat >= recording.summary().players().size()) {
            throw new IllegalArgumentException("Unknown actor.");
        }
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < recording.size(); i++) {
            Frame frame = recording.at(i);
            if ((actorSeat < 0 || frame.actorSeat() == actorSeat) && focus.matches(frame)) result.add(i);
        }
        return List.copyOf(result);
    }

    public record QuizStats(int correct, int attempts) {
        public QuizStats {
            if (correct < 0 || attempts < correct) throw new IllegalArgumentException("Invalid quiz counts.");
        }
        public OptionalDouble accuracy() { return ratio(correct, attempts); }
    }

    /**
     * Metrics refer only to this recording's observed events; a resumed or
     * shortened segment is not represented as a full-match event history.
     */
    public record PlayerMetrics(int seat, String nickname, PlayerColor color, boolean computer,
                                int placement, int turns, int rolls, int specialRolls,
                                int noMoveRolls, int thirdSixes, int timeouts,
                                List<Integer> dieFaces, int movements, int spacesAdvanced,
                                int spacesBackward, int releases, int piecesHome,
                                int captures, int timesCaptured, int surprises,
                                int questions, int rightAnswers,
                                Map<QuestionDifficulty, QuizStats> quizByDifficulty,
                                int decisions, int meaningfulDecisions, int advisorMatches,
                                int riskySelections, int avoidableRisks, int missedCaptures,
                                int missedFinishes, int scoreGap, int protectedChoices) {
        public PlayerMetrics {
            dieFaces = List.copyOf(dieFaces);
            quizByDifficulty = Map.copyOf(quizByDifficulty);
            if (dieFaces.size() != 6 || dieFaces.stream().anyMatch(i -> i < 0)
                    || dieFaces.stream().mapToInt(Integer::intValue).sum() != rolls + specialRolls
                    || questions < rightAnswers || meaningfulDecisions > decisions
                    || advisorMatches > meaningfulDecisions || avoidableRisks > riskySelections) {
                throw new IllegalArgumentException("Inconsistent replay statistics.");
            }
        }

        public OptionalDouble quizAccuracy() { return ratio(rightAnswers, questions); }
        public OptionalDouble advisorAgreement() { return ratio(advisorMatches, meaningfulDecisions); }
        public OptionalDouble averageScoreGap() {
            return meaningfulDecisions == 0 ? OptionalDouble.empty()
                    : OptionalDouble.of((double) scoreGap / meaningfulDecisions);
        }
        public OptionalDouble averageStepsRoll() {
            int all = rolls + specialRolls;
            if (all == 0) return OptionalDouble.empty();
            int sum = 0;
            for (int i = 0; i < dieFaces.size(); i++) sum += (i + 1) * dieFaces.get(i);
            return OptionalDouble.of((double) sum / all);
        }
        public int sixes() { return dieFaces.get(5); }
    }

    private static final class Counter {
        int turns, rolls, specialRolls, noMoveRolls, thirdSixes, timeouts;
        int movements, advanced, backward, releases, home, captures, captured, surprises;
        int questions, right, decisions, meaningful, advisor, risky, avoidable, missedCaptures;
        int missedFinishes, gap, protectedChoices;
        final int[] faces = new int[6];
        final int[] quizAttempts = new int[QuestionDifficulty.values().length];
        final int[] quizRight = new int[QuestionDifficulty.values().length];

        void roll(Frame frame) {
            if (frame.event() == Event.ROLL) rolls++;
            else specialRolls++;
            faces[frame.dice().steps() - 1]++;
            if (frame.outcome() == Outcome.TURN_PASSED) noMoveRolls++;
            if (frame.outcome() == Outcome.THIRD_SIX_FORFEIT) thirdSixes++;
        }

        void decision(Decision decision) {
            decisions++;
            var selected = decision.selected();
            if (selected.has(Fact.PROTECTED)) protectedChoices++;
            if (selected.has(Fact.THREAT)) risky++;
            if (!decision.hasAlternative()) return;
            meaningful++;
            if (decision.matchesAdvisor()) advisor++;
            gap += decision.opportunityGap();
            if (selected.has(Fact.THREAT)
                    && decision.options().stream().anyMatch(o -> !o.has(Fact.THREAT))) avoidable++;
            if (!selected.has(Fact.CAPTURE)
                    && decision.options().stream().anyMatch(o -> o.has(Fact.CAPTURE))) missedCaptures++;
            if (!selected.has(Fact.FINISH)
                    && decision.options().stream().anyMatch(o -> o.has(Fact.FINISH))) missedFinishes++;
        }

        void movement(MatchReview.Movement movement) {
            movements++;
            if (movement.from() == Piece.CASTLE_PROGRESS && movement.to() >= 0) releases++;
            else if (movement.to() >= 0 && movement.distance() > 0) advanced += movement.distance();
            if (movement.to() >= 0 && movement.distance() < 0) backward += -movement.distance();
            if (movement.finished()) home++;
            if (movement.capture()) captures++;
        }

        void quiz(MatchReview.Quiz quiz) {
            questions++;
            quizAttempts[quiz.difficulty().ordinal()]++;
            if (quiz.correct()) {
                right++;
                quizRight[quiz.difficulty().ordinal()]++;
            }
        }

        PlayerMetrics metrics(Recording recording, int seat) {
            var summary = recording.summary();
            var player = summary.players().get(seat);
            Map<QuestionDifficulty, QuizStats> difficulties = new EnumMap<>(QuestionDifficulty.class);
            for (QuestionDifficulty d : QuestionDifficulty.values()) {
                difficulties.put(d, new QuizStats(quizRight[d.ordinal()], quizAttempts[d.ordinal()]));
            }
            return new PlayerMetrics(seat, player.name(), player.color(), summary.isComputer(seat),
                    summary.ranking().indexOf(seat) + 1, turns, rolls, specialRolls,
                    noMoveRolls, thirdSixes, timeouts, Arrays.stream(faces).boxed().toList(),
                    movements, advanced, backward, releases, home, captures, captured, surprises,
                    questions, right, difficulties, decisions, meaningful, advisor, risky, avoidable,
                    missedCaptures, missedFinishes, gap, protectedChoices);
        }
    }

    public static List<PlayerMetrics> summarize(Recording recording) {
        int count = recording.summary().players().size();
        Counter[] counters = new Counter[count];
        Map<PlayerColor, Integer> seatByColor = new EnumMap<>(PlayerColor.class);
        for (int i = 0; i < count; i++) {
            counters[i] = new Counter();
            seatByColor.put(recording.summary().players().get(i).color(), i);
        }
        for (Frame frame : recording.frames()) {
            if (frame.actorSeat() < 0) continue;
            Counter actor = counters[frame.actorSeat()];
            switch (frame.event()) {
                case ROLL, SURPRISE_ROLL -> actor.roll(frame);
                case DECISION -> actor.decision(frame.decision());
                case MOVE -> {
                    // A backward surprise can move someone else's piece.
                    // Attribute piece movement and capture to its owner,
                    // not blindly to the actor who triggered the effect.
                    var move = frame.movement();
                    Counter mover = counters[seatByColor.get(move.color())];
                    mover.movement(move);
                    if (move.capture()) counters[seatByColor.get(move.capturedColor())].captured++;
                }
                case QUESTION -> actor.quiz(frame.quiz());
                case SURPRISE -> actor.surprises++;
                case TURN_END -> actor.turns++;
                case TIMEOUT -> actor.timeouts++;
                default -> { }
            }
        }
        List<PlayerMetrics> result = new ArrayList<>();
        for (int i = 0; i < count; i++) result.add(counters[i].metrics(recording, i));
        return List.copyOf(result);
    }

    public enum HighlightKind {
        CAPTURE("Capture"),
        HOME("Piece home"),
        MISSED_OPPORTUNITY("Compare another move"),
        QUESTION("Review incorrect answer"),
        SURPRISE("Surprise event"),
        TIMEOUT("Turn timeout");

        private final String label;
        HighlightKind(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    public record Highlight(int index, HighlightKind kind, String player, String description,
                            int importance) {}

    /** Highlights are derived, never manufactured as predictions. */
    public static List<Highlight> highlights(Recording recording, int actorSeat, int limit) {
        if (limit < 1 || limit > 100) throw new IllegalArgumentException("Invalid highlight limit.");
        if (actorSeat < -1 || actorSeat >= recording.summary().players().size()) {
            throw new IllegalArgumentException("Invalid highlight player.");
        }
        List<Highlight> result = new ArrayList<>();
        for (int index = 0; index < recording.size(); index++) {
            Frame f = recording.at(index);
            if (actorSeat >= 0 && f.actorSeat() != actorSeat) continue;
            HighlightKind kind = null;
            int importance = 0;
            String description = f.detail();
            if (f.isFinishedPiece()) { kind = HighlightKind.HOME; importance = 90; }
            else if (f.isCapture()) { kind = HighlightKind.CAPTURE; importance = 80; }
            else if (f.isReviewableDecision() && f.decision().opportunityGap() > 0) {
                kind = HighlightKind.MISSED_OPPORTUNITY;
                importance = 40 + Math.min(35, f.decision().opportunityGap());
                description = f.decision().selected().pieceName() + " selected; "
                        + f.decision().recommended().pieceName() + " was rated higher.";
            } else if (f.quiz() != null && !f.quiz().correct()) {
                kind = HighlightKind.QUESTION;
                description = f.quiz().question();
                importance = 55;
            } else if (f.event() == Event.SURPRISE) {
                kind = HighlightKind.SURPRISE; importance = 32;
            } else if (f.event() == Event.TIMEOUT) {
                kind = HighlightKind.TIMEOUT; importance = 45;
            }
            if (kind != null) result.add(new Highlight(index, kind, f.actorName(), description, importance));
        }
        result.sort(Comparator.comparingInt(Highlight::importance).reversed()
                .thenComparingInt(Highlight::index));
        return result.stream().limit(limit).toList();
    }

    /**
     * Practical suggestions for a real player's recorded choices. No
     * recommendation is treated as proof that the player made a mistake.
     */
    public static List<String> studyTips(PlayerMetrics p) {
        List<String> tips = new ArrayList<>();
        if (p.meaningfulDecisions() == 0) {
            tips.add("No multi-piece decisions were recorded in this segment.");
        } else {
            if (p.avoidableRisks() > 0) tips.add("Compare " + p.avoidableRisks()
                    + " exposed moves with their safer recorded alternatives.");
            if (p.missedCaptures() > 0) tips.add("Review " + p.missedCaptures()
                    + " choices where another piece could capture an opponent.");
            if (p.missedFinishes() > 0) tips.add("Look at " + p.missedFinishes()
                    + " choices with an alternative that could reach home.");
            if (p.advisorMatches() == p.meaningfulDecisions()) {
                tips.add("Your choices tied the balanced advisor on every recorded multi-piece decision.");
            } else {
                tips.add("Try the comparison exercises to see why the balanced advisor preferred another move.");
            }
        }
        if (p.questions() == 0) {
            tips.add("No quiz answers were recorded. Medium and Hard boards include question squares.");
        } else if (p.rightAnswers() < p.questions()) {
            tips.add("Revisit incorrect answers and their lecture sources in this review.");
        } else {
            tips.add("All recorded quiz answers were correct.");
        }
        if (p.timeouts() > 0) tips.add("Use the turn timer selectively while learning new rules.");
        return List.copyOf(tips);
    }

    /** Aggregates only actual human seats, even if a person in multiplayer is named Gigi. */
    public record Profile(String nickname, int matches, int fullRecordings, int wins,
                          Map<MatchReview.Mode, Integer> modes, Map<GameDifficulty, Integer> boards,
                          int questions, int rightAnswers, int decisions, int advisorMatches,
                          int captures, int captured, int home, int timeouts, int opportunities,
                          Duration recordedDuration) {
        public Profile {
            modes = Map.copyOf(modes);
            boards = Map.copyOf(boards);
        }
        public OptionalDouble winRate() { return ratio(wins, matches); }
        public OptionalDouble accuracy() { return ratio(rightAnswers, questions); }
        public OptionalDouble advisorAgreement() { return ratio(advisorMatches, decisions); }
    }

    private static final class Aggregate {
        String nickname;
        int matches, full, wins, questions, right, decisions, advisor, captures, captured, home;
        int timeouts, opportunities;
        long duration;
        final Map<MatchReview.Mode, Integer> modes = new EnumMap<>(MatchReview.Mode.class);
        final Map<GameDifficulty, Integer> boards = new EnumMap<>(GameDifficulty.class);

        void add(Recording recording, PlayerMetrics p) {
            var summary = recording.summary();
            if (nickname == null) nickname = p.nickname();
            matches++;
            if (!summary.resumed() && !summary.truncated()) full++;
            if (p.placement() == 1) wins++;
            modes.merge(summary.mode(), 1, Integer::sum);
            boards.merge(summary.board(), 1, Integer::sum);
            questions += p.questions();
            right += p.rightAnswers();
            decisions += p.meaningfulDecisions();
            advisor += p.advisorMatches();
            captures += p.captures();
            captured += p.timesCaptured();
            home += p.piecesHome();
            timeouts += p.timeouts();
            opportunities += p.meaningfulDecisions() - p.advisorMatches();
            // Recorded segment elapsed time, not whole-match duration if resumed.
            duration += Math.max(0, recording.at(recording.size() - 1).elapsedMillis()
                    - recording.at(0).elapsedMillis());
        }

        Profile build() {
            return new Profile(nickname, matches, full, wins, modes, boards, questions, right,
                    decisions, advisor, captures, captured, home, timeouts, opportunities,
                    Duration.ofMillis(duration));
        }
    }

    public static List<Profile> profiles(List<Recording> recordings) {
        Map<String, Aggregate> aggregates = new LinkedHashMap<>();
        var seen = new java.util.HashSet<java.util.UUID>();
        for (Recording recording : recordings) {
            if (!seen.add(recording.summary().id())) continue;
            for (PlayerMetrics p : summarize(recording)) {
                if (p.computer()) continue;
                String key = p.nickname().strip().toLowerCase(Locale.ROOT);
                aggregates.computeIfAbsent(key, ignored -> new Aggregate()).add(recording, p);
            }
        }
        return aggregates.values().stream().map(Aggregate::build)
                .sorted(Comparator.comparingInt(Profile::matches).reversed().thenComparing(Profile::nickname))
                .toList();
    }

    /** Round-trip-safe CSV with explicit columns and spreadsheet-formula protection. */
    public static String exportEvents(Recording recording) {
        StringBuilder out = new StringBuilder(
                "event_number,elapsed_ms,player,computer,event,steps,special,detail,selected_piece,advisor_piece,score_gap,question_correct\r\n");
        for (int i = 0; i < recording.size(); i++) {
            Frame f = recording.at(i);
            List<String> columns = new ArrayList<>();
            columns.add(Integer.toString(i + 1));
            columns.add(Long.toString(f.elapsedMillis()));
            columns.add(f.actorName());
            columns.add(Boolean.toString(recording.summary().isComputer(f.actorSeat())));
            columns.add(f.event().name());
            columns.add(f.dice().present() ? Integer.toString(f.dice().steps()) : "");
            columns.add(f.dice().special() > 0 ? Integer.toString(f.dice().special()) : "");
            columns.add(f.detail());
            columns.add(f.decision() == null ? "" : Integer.toString(f.decision().selectedPiece() + 1));
            columns.add(f.decision() == null ? "" : Integer.toString(f.decision().recommended().pieceId() + 1));
            columns.add(f.decision() == null ? "" : Integer.toString(f.decision().opportunityGap()));
            columns.add(f.quiz() == null ? "" : Boolean.toString(f.quiz().correct()));
            appendRow(out, columns);
        }
        return out.toString();
    }

    public static String exportProfiles(List<Profile> profiles) {
        StringBuilder out = new StringBuilder(
                "nickname,matches,complete_recordings,wins,question_attempts,correct,meaningful_decisions,advisor_agreement,captures,times_captured,pieces_home,timeouts,recorded_seconds\r\n");
        for (Profile p : profiles) {
            appendRow(out, List.of(p.nickname(), Integer.toString(p.matches()), Integer.toString(p.fullRecordings()),
                    Integer.toString(p.wins()), Integer.toString(p.questions()), Integer.toString(p.rightAnswers()),
                    Integer.toString(p.decisions()), Integer.toString(p.advisorMatches()),
                    Integer.toString(p.captures()), Integer.toString(p.captured()), Integer.toString(p.home()),
                    Integer.toString(p.timeouts()), Long.toString(p.recordedDuration().toSeconds())));
        }
        return out.toString();
    }

    private static void appendRow(StringBuilder out, List<String> columns) {
        out.append(String.join(",", columns.stream().map(MatchReviewAnalysis::csvCell).toList()));
        out.append("\r\n");
    }

    static String csvCell(String original) {
        String value = Objects.requireNonNull(original);
        String normalized = value.stripLeading();
        if (!normalized.isEmpty() && "=+-@".indexOf(normalized.charAt(0)) >= 0
                || (!value.isEmpty() && (value.charAt(0) == '\t' || value.charAt(0) == '\r'
                        || value.charAt(0) == '\n'))) {
            value = "'" + value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static OptionalDouble ratio(int numerator, int denominator) {
        return denominator == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) numerator / denominator);
    }
}
