package Model;

import Model.LearningRepository.LearningAttempt;

import java.util.*;

/** Read-only learning analytics calculated against the current question bank. */
public final class LearningProfile {
    public record QuestionStats(int attempts, int correct, Boolean latestCorrect, int lastPosition) {
        public boolean needsReview() { return Boolean.FALSE.equals(latestCorrect); }
    }
    public record LevelStats(int available, int covered, int attempts, int correct, int needsReview) {
        public OptionalDouble accuracy() { return attempts == 0 ? OptionalDouble.empty() : OptionalDouble.of(100.0 * correct / attempts); }
        /** Laplace-smoothed score; untested levels have neutral priority (0.5). */
        public double priorityScore() { return (correct + 1.0) / (attempts + 2.0); }
    }
    private final List<Question> bank;
    private final Map<String, QuestionStats> byRevision;
    private final Map<QuestionDifficulty, LevelStats> levels;
    private final int totalAttempts, correctAttempts, covered, needsReview, gameAttempts, practiceAttempts;
    private final int gameCorrect, practiceCorrect;

    public LearningProfile(List<Question> bank, List<LearningAttempt> attempts) {
        this.bank = List.copyOf(Objects.requireNonNull(bank));
        Map<String, Question> live = new HashMap<>();
        for (Question q : bank) live.put(LearningAttempt.revisionOf(q), q);
        Map<String, QuestionStats> current = new HashMap<>();
        int total = 0, correct = 0, game = 0, practice = 0, gameRight = 0, practiceRight = 0, index = 0;
        for (LearningAttempt attempt : Objects.requireNonNull(attempts)) {
            index++;
            Question q = live.get(attempt.revision());
            if (q == null || !q.getId().equals(attempt.questionId()) || q.getDifficulty() != attempt.difficulty()) continue;
            QuestionStats old = current.getOrDefault(attempt.revision(), new QuestionStats(0,0,null,0));
            current.put(attempt.revision(), new QuestionStats(old.attempts()+1,
                    old.correct()+(attempt.correct()?1:0), attempt.correct(), index));
            total++; if (attempt.correct()) correct++;
            if (attempt.origin() == LearningAttempt.Origin.GAME) {
                game++;
                if (attempt.correct()) gameRight++;
            } else {
                practice++;
                if (attempt.correct()) practiceRight++;
            }
        }
        byRevision = Map.copyOf(current);
        totalAttempts = total; correctAttempts = correct; gameAttempts = game; practiceAttempts = practice;
        gameCorrect = gameRight; practiceCorrect = practiceRight;
        covered = current.size(); needsReview = (int) current.values().stream().filter(QuestionStats::needsReview).count();
        EnumMap<QuestionDifficulty,LevelStats> summary = new EnumMap<>(QuestionDifficulty.class);
        for (QuestionDifficulty level : QuestionDifficulty.values()) {
            int available=0, seen=0, answered=0, right=0, missed=0;
            for (Question q : this.bank) {
                if (q.getDifficulty() != level) continue;
                available++;
                QuestionStats stats = stats(q);
                if (stats.attempts() > 0) seen++;
                answered += stats.attempts(); right += stats.correct();
                if (stats.needsReview()) missed++;
            }
            summary.put(level,new LevelStats(available,seen,answered,right,missed));
        }
        levels = Map.copyOf(summary);
    }

    public List<Question> bank() { return bank; }
    public QuestionStats stats(Question q) {
        return byRevision.getOrDefault(LearningAttempt.revisionOf(q), new QuestionStats(0,0,null,0));
    }
    public LevelStats level(QuestionDifficulty level) { return levels.get(Objects.requireNonNull(level)); }
    public int totalAttempts() { return totalAttempts; }
    public int correctAttempts() { return correctAttempts; }
    public int covered() { return covered; }
    public int needsReview() { return needsReview; }
    public int gameAttempts() { return gameAttempts; }
    public int practiceAttempts() { return practiceAttempts; }
    public OptionalDouble accuracy() { return percentage(correctAttempts, totalAttempts); }
    public OptionalDouble gameAccuracy() { return percentage(gameCorrect, gameAttempts); }
    public OptionalDouble practiceAccuracy() { return percentage(practiceCorrect, practiceAttempts); }

    private static OptionalDouble percentage(int correct, int attempts) {
        return attempts == 0 ? OptionalDouble.empty() : OptionalDouble.of(100.0 * correct / attempts);
    }
    public List<Question> missedQuestions() {
        return bank.stream().filter(q -> stats(q).needsReview())
                .sorted(Comparator.comparingInt(q -> stats(q).lastPosition())).toList();
    }
}
