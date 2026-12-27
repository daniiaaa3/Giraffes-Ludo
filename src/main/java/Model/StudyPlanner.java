package Model;

import Model.LearningRepository.LearningAttempt;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Computes a personalized review plan from real answers to current questions.
 * Correct answers increase spacing only when the review is due. Mistakes reset
 * spacing and make the question immediately eligible for review.
 *
 * Dates are local calendar days in the supplied clock's zone, not rolling
 * 24-hour periods. Nothing in this model writes or changes match state.
 */
public final class StudyPlanner {
    private static final List<Integer> INTERVALS = List.of(1, 3, 7, 14, 30, 60);
    public static final int CALENDAR_DAYS = 7;
    public static final int ACTIVITY_DAYS = 14;

    public enum Status {
        MISSED("Mistake to review"),
        OVERDUE("Overdue"),
        DUE("Due today"),
        NEW("New question"),
        SCHEDULED("Scheduled");

        private final String title;

        Status(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }

        public boolean isDue() {
            return this == MISSED || this == OVERDUE || this == DUE;
        }

        @Override
        public String toString() {
            return title;
        }
    }

    public enum Queue {
        DAILY("Daily study plan"),
        REVIEWS("Review due questions"),
        NEW("Learn new questions");

        private final String title;

        Queue(String title) {
            this.title = title;
        }

        public String title() {
            return title;
        }
    }

    /** An immutable snapshot of an individual question's study state. */
    public record Card(Question question, Status status, int stage, int attempts,
                       int correctAnswers, LocalDate lastAnswered, LocalDate nextReview) {
        public Card {
            Objects.requireNonNull(question);
            Objects.requireNonNull(status);
            if (stage < 0 || stage > INTERVALS.size() || attempts < 0
                    || correctAnswers < 0 || correctAnswers > attempts) {
                throw new IllegalArgumentException("Invalid study card counts.");
            }
            if (status == Status.NEW) {
                if (stage != 0 || attempts != 0 || lastAnswered != null || nextReview != null) {
                    throw new IllegalArgumentException("A new card cannot have review history.");
                }
            } else if (attempts == 0 || lastAnswered == null || nextReview == null) {
                throw new IllegalArgumentException("Reviewed cards must have history and a due date.");
            }
        }

        public int intervalDays() {
            return stage == 0 ? 0 : INTERVALS.get(stage - 1);
        }

        public String reason() {
            return switch (status) {
                case MISSED -> "Your most recent answer was incorrect.";
                case OVERDUE -> "This question was scheduled for an earlier day.";
                case DUE -> "Time to revisit this question.";
                case NEW -> "You have not answered this version before.";
                case SCHEDULED -> "Your next review is not due yet.";
            };
        }
    }

    public record Day(LocalDate date, int reviews) {
        public Day {
            Objects.requireNonNull(date);
            if (reviews < 0) {
                throw new IllegalArgumentException("Negative review count.");
            }
        }
    }

    /** Distinct current questions answered in practice, regardless of correctness. */
    public record Activity(LocalDate date, int questions) {
        public Activity {
            Objects.requireNonNull(date);
            if (questions < 0) {
                throw new IllegalArgumentException("Negative activity count.");
            }
        }
    }

    public record DifficultySummary(int due, int newQuestions, int scheduled) {
        public int total() {
            return due + newQuestions + scheduled;
        }
    }

    public static final class Plan {
        private final String player;
        private final LocalDate today;
        private final StudyPlanSettings settings;
        private final List<Card> cards;
        private final List<Day> forecast;
        private final List<Activity> activity;
        private final Map<QuestionDifficulty, DifficultySummary> breakdown;
        private final Set<String> practicedIds;
        private final int streak;
        private final int longestStreak;

        private Plan(String player, LocalDate today, StudyPlanSettings settings,
                     List<Card> cards, List<Day> forecast, List<Activity> activity,
                     Map<QuestionDifficulty, DifficultySummary> breakdown,
                     Set<String> practicedIds, int streak, int longestStreak) {
            this.player = player;
            this.today = today;
            this.settings = settings;
            this.cards = List.copyOf(cards);
            this.forecast = List.copyOf(forecast);
            this.activity = List.copyOf(activity);
            this.breakdown = Map.copyOf(breakdown);
            this.practicedIds = Set.copyOf(practicedIds);
            this.streak = streak;
            this.longestStreak = longestStreak;
        }

        public String player() { return player; }
        public LocalDate today() { return today; }
        public StudyPlanSettings settings() { return settings; }
        public List<Card> cards() { return cards; }
        public List<Day> forecast() { return forecast; }
        public List<Activity> activity() { return activity; }
        public int practicedToday() { return practicedIds.size(); }
        public int streak() { return streak; }
        public int longestStreak() { return longestStreak; }

        public int count(Status status) {
            return (int) cards.stream().filter(c -> c.status() == status).count();
        }

        public int due() {
            return (int) cards.stream().filter(c -> c.status().isDue()).count();
        }

        public int remainingGoal() {
            return Math.max(0, settings.dailyGoal() - practicedToday());
        }

        public boolean goalReached() {
            return remainingGoal() == 0;
        }

        public double goalProgress() {
            return Math.min(1.0, practicedToday() / (double) settings.dailyGoal());
        }

        public DifficultySummary difficulty(QuestionDifficulty difficulty) {
            return breakdown.get(Objects.requireNonNull(difficulty));
        }

        public Optional<Card> card(String questionId) {
            return cards.stream().filter(c -> c.question().getId().equals(questionId)).findFirst();
        }

        /**
         * An explicit review/new session can continue after the daily target.
         * A daily session prioritizes due cards, then fills with unseen cards,
         * and never includes cards whose scheduled review is in the future.
         */
        public List<Card> queue(Queue queue) {
            Objects.requireNonNull(queue);
            int cap = queue == Queue.DAILY
                    ? Math.min(remainingGoal(), settings.sessionLimit())
                    : settings.sessionLimit();
            return cards.stream().filter(card -> switch (queue) {
                case DAILY -> !practicedIds.contains(card.question().getId())
                        && (card.status().isDue() || card.status() == Status.NEW);
                case REVIEWS -> card.status().isDue();
                case NEW -> card.status() == Status.NEW;
            }).limit(cap).toList();
        }
    }

    private static final Comparator<Card> PRIORITY =
            Comparator.comparingInt((Card c) -> c.status().ordinal())
                    .thenComparing(Card::nextReview, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(Card::lastAnswered, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(c -> c.question().getDifficulty())
                    .thenComparing(c -> c.question().getId());

    private StudyPlanner() {}

    public static Plan create(String player, List<Question> bank,
                              List<LearningAttempt> attempts, StudyPlanSettings settings,
                              Clock clock) {
        String name = LearningAttempt.playerName(player);
        String key = LearningAttempt.playerKey(name);
        Objects.requireNonNull(settings);
        Objects.requireNonNull(clock);
        Instant now = clock.instant();
        ZoneId zone = clock.getZone();
        LocalDate today = now.atZone(zone).toLocalDate();

        // Enforce a single current version for each ID. The production bank
        // guarantees this, but accepting duplicates would make progress ambiguous.
        Map<String, Question> byId = new LinkedHashMap<>();
        Map<String, String> revisions = new HashMap<>();
        for (Question question : List.copyOf(bank)) {
            String id = question.getId();
            if (byId.putIfAbsent(id, question) != null) {
                throw new IllegalArgumentException("Duplicate question ID: " + id);
            }
            revisions.put(id, LearningAttempt.revisionOf(question));
        }

        Map<String, List<LearningAttempt>> history = new HashMap<>();
        Map<LocalDate, Set<String>> practiced = new HashMap<>();
        // Stream sorting is stable, so identical timestamps retain repository
        // insertion order. Discard future, foreign and stale-version attempts.
        List<LearningAttempt> ordered = List.copyOf(attempts).stream()
                .filter(a -> key.equals(LearningAttempt.playerKey(a.player())))
                .filter(a -> !a.answeredAt().isAfter(now))
                .filter(a -> a.revision().equals(revisions.get(a.questionId())))
                .filter(a -> byId.get(a.questionId()).getDifficulty() == a.difficulty())
                .sorted(Comparator.comparing(LearningAttempt::answeredAt))
                .toList();
        for (LearningAttempt attempt : ordered) {
            history.computeIfAbsent(attempt.questionId(), ignored -> new ArrayList<>()).add(attempt);
            if (attempt.origin() == LearningAttempt.Origin.PRACTICE) {
                LocalDate date = attempt.answeredAt().atZone(zone).toLocalDate();
                practiced.computeIfAbsent(date, ignored -> new HashSet<>()).add(attempt.questionId());
            }
        }

        List<Card> cards = byId.values().stream()
                .map(q -> schedule(q, history.getOrDefault(q.getId(), List.of()), today, zone))
                .sorted(PRIORITY)
                .toList();
        Map<LocalDate, Integer> upcoming = new HashMap<>();
        for (Card card : cards) {
            if (card.status() == Status.SCHEDULED) {
                upcoming.merge(card.nextReview(), 1, Integer::sum);
            }
        }
        List<Day> forecast = new ArrayList<>();
        for (int offset = 1; offset <= CALENDAR_DAYS; offset++) {
            LocalDate date = today.plusDays(offset);
            forecast.add(new Day(date, upcoming.getOrDefault(date, 0)));
        }
        List<Activity> activity = new ArrayList<>();
        for (int offset = ACTIVITY_DAYS - 1; offset >= 0; offset--) {
            LocalDate date = today.minusDays(offset);
            activity.add(new Activity(date, practiced.getOrDefault(date, Set.of()).size()));
        }
        Map<QuestionDifficulty, DifficultySummary> breakdown = new EnumMap<>(QuestionDifficulty.class);
        for (QuestionDifficulty difficulty : QuestionDifficulty.values()) {
            List<Card> level = cards.stream()
                    .filter(c -> c.question().getDifficulty() == difficulty).toList();
            int due = (int) level.stream().filter(c -> c.status().isDue()).count();
            int unseen = (int) level.stream().filter(c -> c.status() == Status.NEW).count();
            breakdown.put(difficulty, new DifficultySummary(due, unseen, level.size() - due - unseen));
        }

        return new Plan(name, today, settings, cards, forecast, activity, breakdown,
                practiced.getOrDefault(today, Set.of()),
                currentStreak(practiced.keySet(), today), longestStreak(practiced.keySet()));
    }

    private static Card schedule(Question question, List<LearningAttempt> attempts,
                                 LocalDate today, ZoneId zone) {
        if (attempts.isEmpty()) {
            return new Card(question, Status.NEW, 0, 0, 0, null, null);
        }
        int stage = 0;
        int correct = 0;
        boolean missed = false;
        LocalDate due = null;
        LocalDate last = null;
        for (LearningAttempt attempt : attempts) {
            LocalDate date = attempt.answeredAt().atZone(zone).toLocalDate();
            last = date;
            if (!attempt.correct()) {
                missed = true;
                stage = 0;
                due = date;
            } else {
                correct++;
                missed = false;
                // Correct answers before a scheduled date are recorded but
                // do not extend the interval nor move the review date.
                if (stage == 0 || !date.isBefore(due)) {
                    stage = Math.min(stage + 1, INTERVALS.size());
                    due = date.plusDays(INTERVALS.get(stage - 1));
                }
            }
        }

        Status status;
        if (missed) {
            status = Status.MISSED;
        } else if (due.isBefore(today)) {
            status = Status.OVERDUE;
        } else if (due.equals(today)) {
            status = Status.DUE;
        } else {
            status = Status.SCHEDULED;
        }
        return new Card(question, status, stage, attempts.size(), correct, last, due);
    }

    /** A day without study is allowed to remain open until midnight. */
    private static int currentStreak(Set<LocalDate> active, LocalDate today) {
        LocalDate day = active.contains(today) ? today : today.minusDays(1);
        int count = 0;
        while (active.contains(day)) {
            count++;
            day = day.minusDays(1);
        }
        return count;
    }

    private static int longestStreak(Set<LocalDate> active) {
        LocalDate previous = null;
        int run = 0;
        int best = 0;
        for (LocalDate day : active.stream().sorted().toList()) {
            run = previous != null && previous.plusDays(1).equals(day) ? run + 1 : 1;
            best = Math.max(best, run);
            previous = day;
        }
        return best;
    }
}
