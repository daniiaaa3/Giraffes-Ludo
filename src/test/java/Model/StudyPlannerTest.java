package Model;

import Model.LearningRepository.LearningAttempt;
import Model.LearningRepository.LearningAttempt.Origin;
import Model.StudyPlanner.Card;
import Model.StudyPlanner.Plan;
import Model.StudyPlanner.Queue;
import Model.StudyPlanner.Status;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudyPlannerTest {
    private static final Instant NOW = Instant.parse("2026-12-27T12:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 27);
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    private static Question q(String id, QuestionDifficulty level) {
        return new Question(id, "Question " + id, level,
                List.of("One", "Two", "Three", "Four"), 2, "Course notes");
    }

    private static LearningAttempt answer(String player, Question question, boolean correct,
                                          Origin origin, Instant time) {
        return new LearningAttempt(player, question.getId(), LearningAttempt.revisionOf(question),
                question.getDifficulty(), correct, origin, time);
    }

    private static LearningAttempt past(Question q, boolean correct, long daysAgo) {
        return answer("Dania", q, correct, Origin.PRACTICE, NOW.minusSeconds(daysAgo * 86400L));
    }

    private static Plan plan(List<Question> questions, LearningAttempt... history) {
        return StudyPlanner.create("Dania", questions, List.of(history), StudyPlanSettings.DEFAULT, CLOCK);
    }

    @Test void emptyHistoryProducesDistinctNewQuestionsAndNoFictitiousActivity() {
        Question easy = q("easy", QuestionDifficulty.EASY);
        Question hard = q("hard", QuestionDifficulty.HARD);
        Plan plan = plan(List.of(hard, easy));
        assertEquals(2, plan.count(Status.NEW));
        assertEquals(0, plan.due());
        assertEquals(0, plan.practicedToday());
        assertEquals(0, plan.streak());
        assertEquals(0, plan.longestStreak());
        assertEquals(5, plan.remainingGoal());
        assertEquals(0.0, plan.goalProgress());
        assertEquals(List.of(easy, hard), plan.queue(Queue.DAILY).stream().map(Card::question).toList());
        assertTrue(plan.queue(Queue.REVIEWS).isEmpty());
        assertEquals(2, plan.queue(Queue.NEW).size());
        assertEquals(TODAY.plusDays(1), plan.forecast().get(0).date());
        assertEquals(TODAY.plusDays(7), plan.forecast().get(6).date());
        assertEquals(TODAY, plan.activity().get(13).date());
        assertTrue(plan.forecast().stream().allMatch(day -> day.reviews() == 0));
    }

    @Test void emptyBankWithOldAnswersHasNoQueueOrGoalProgress() {
        Question removed = q("removed", QuestionDifficulty.HARD);
        Plan plan = plan(List.of(), past(removed, true, 0));
        assertTrue(plan.cards().isEmpty());
        assertTrue(plan.queue(Queue.DAILY).isEmpty());
        assertTrue(plan.queue(Queue.REVIEWS).isEmpty());
        assertTrue(plan.queue(Queue.NEW).isEmpty());
        assertEquals(0, plan.difficulty(QuestionDifficulty.HARD).total());
        assertFalse(plan.goalReached());
    }

    @Test void firstCorrectAnswerSchedulesTomorrowAndContributesToForecast() {
        Question q = q("first", QuestionDifficulty.MEDIUM);
        Plan plan = plan(List.of(q), past(q, true, 0));
        Card card = plan.card(q.getId()).orElseThrow();
        assertEquals(Status.SCHEDULED, card.status());
        assertEquals(1, card.stage());
        assertEquals(1, card.intervalDays());
        assertEquals(TODAY.plusDays(1), card.nextReview());
        assertEquals(TODAY, card.lastAnswered());
        assertEquals(1, card.attempts());
        assertEquals(1, card.correctAnswers());
        assertEquals(1, plan.forecast().get(0).reviews());
        assertTrue(plan.queue(Queue.DAILY).isEmpty());
        assertTrue(plan.queue(Queue.REVIEWS).isEmpty());
    }

    @Test void aReviewBecomesDueThenOverdueAtLocalCalendarBoundaries() {
        Question today = q("today", QuestionDifficulty.EASY);
        Question overdue = q("overdue", QuestionDifficulty.EASY);
        Plan plan = plan(List.of(today, overdue), past(today, true, 1), past(overdue, true, 2));
        assertEquals(Status.DUE, plan.card("today").orElseThrow().status());
        assertEquals(Status.OVERDUE, plan.card("overdue").orElseThrow().status());
        assertEquals(2, plan.due());
        assertEquals(List.of(overdue, today), plan.queue(Queue.REVIEWS).stream().map(Card::question).toList());
        assertTrue(plan.forecast().stream().allMatch(d -> d.reviews() == 0));
    }

    @Test void correctReviewsIncreaseIntervalsOnlyOnOrAfterDueDate() {
        Question q = q("spacing", QuestionDifficulty.HARD);
        Card card = plan(List.of(q), past(q, true, 11), past(q, true, 10),
                past(q, true, 7), past(q, true, 0)).card("spacing").orElseThrow();
        assertEquals(4, card.stage());
        assertEquals(14, card.intervalDays());
        assertEquals(TODAY.plusDays(14), card.nextReview());
        assertEquals(4, card.correctAnswers());
    }

    @Test void lateReviewStartsTheNewIntervalOnActualAnswerDate() {
        Question q = q("late", QuestionDifficulty.MEDIUM);
        Card card = plan(List.of(q), past(q, true, 15), past(q, true, 1)).card("late").orElseThrow();
        assertEquals(2, card.stage());
        assertEquals(TODAY.plusDays(2), card.nextReview());
    }

    @Test void earlyAndSameDayCorrectAnswersNeverShiftTheDueDate() {
        Question q = q("early", QuestionDifficulty.MEDIUM);
        Plan plan = plan(List.of(q), past(q, true, 2), past(q, true, 1),
                past(q, true, 0), answer("Dania", q, true, Origin.GAME, NOW.minusSeconds(10)));
        Card card = plan.card("early").orElseThrow();
        assertEquals(2, card.stage());
        assertEquals(TODAY.plusDays(2), card.nextReview());
        assertEquals(4, card.correctAnswers());
        assertEquals(1, plan.practicedToday());
        assertEquals(1, plan.forecast().get(1).reviews());
    }

    @Test void intervalsStopGrowingAtSixtyDays() {
        Question q = q("maximum", QuestionDifficulty.EASY);
        // Consecutive legitimate reviews across progressively longer intervals.
        List<LearningAttempt> history = new ArrayList<>();
        for (long day : new long[]{175, 174, 171, 164, 150, 120, 60, 0}) {
            history.add(past(q, true, day));
        }
        Plan plan = StudyPlanner.create("Dania", List.of(q), history, StudyPlanSettings.DEFAULT, CLOCK);
        Card card = plan.card("maximum").orElseThrow();
        assertEquals(6, card.stage());
        assertEquals(60, card.intervalDays());
        assertEquals(TODAY.plusDays(60), card.nextReview());
        assertTrue(plan.forecast().stream().allMatch(d -> d.reviews() == 0));
    }

    @Test void incorrectAnswerResetsPreviouslyLearnedQuestionAndIsImmediatelyDue() {
        Question q = q("reset", QuestionDifficulty.HARD);
        Card card = plan(List.of(q), past(q, true, 10), past(q, true, 9),
                past(q, true, 6), past(q, false, 0)).card("reset").orElseThrow();
        assertEquals(Status.MISSED, card.status());
        assertEquals(0, card.stage());
        assertEquals(0, card.intervalDays());
        assertEquals(TODAY, card.nextReview());
        assertEquals(3, card.correctAnswers());
        assertEquals(4, card.attempts());
    }

    @Test void correctingAMistakeRestartsAtOneDayRatherThanPreviousInterval() {
        Question q = q("corrected", QuestionDifficulty.EASY);
        Card card = plan(List.of(q), past(q, true, 9), past(q, true, 8), past(q, false, 1),
                past(q, true, 0)).card("corrected").orElseThrow();
        assertEquals(Status.SCHEDULED, card.status());
        assertEquals(1, card.stage());
        assertEquals(TODAY.plusDays(1), card.nextReview());
    }

    @Test void errorsAndScheduledReviewTakePriorityOverUnseenQuestions() {
        Question missed = q("m", QuestionDifficulty.HARD);
        Question overdue = q("o", QuestionDifficulty.EASY);
        Question due = q("d", QuestionDifficulty.MEDIUM);
        Question unseen = q("n", QuestionDifficulty.EASY);
        Question future = q("f", QuestionDifficulty.EASY);
        Plan plan = plan(List.of(unseen, due, overdue, future, missed), past(missed, false, 1),
                past(overdue, true, 3), past(due, true, 1), past(future, true, 0));
        assertEquals(List.of(missed, overdue, due, unseen),
                plan.queue(Queue.DAILY).stream().map(Card::question).toList());
        assertEquals(List.of(missed, overdue, due),
                plan.queue(Queue.REVIEWS).stream().map(Card::question).toList());
        assertEquals(List.of(unseen), plan.queue(Queue.NEW).stream().map(Card::question).toList());
    }

    @Test void dailyPlanExcludesAlreadyPracticedQuestionsButExtraReviewAllowsMistakes() {
        Question missed = q("m", QuestionDifficulty.HARD);
        Question unseen = q("n", QuestionDifficulty.EASY);
        Plan plan = plan(List.of(missed, unseen), past(missed, false, 0), past(missed, false, 0));
        assertEquals(1, plan.practicedToday());
        assertEquals(List.of(unseen), plan.queue(Queue.DAILY).stream().map(Card::question).toList());
        assertEquals(List.of(missed), plan.queue(Queue.REVIEWS).stream().map(Card::question).toList());
    }

    @Test void dailyQueueAndExtraPracticeRespectDifferentLimits() {
        List<Question> bank = List.of(q("a", QuestionDifficulty.EASY), q("b", QuestionDifficulty.EASY),
                q("c", QuestionDifficulty.EASY), q("d", QuestionDifficulty.EASY));
        Plan plan = StudyPlanner.create("Dania", bank, List.of(past(bank.get(0), false, 0)),
                new StudyPlanSettings(2, 3), CLOCK);
        assertEquals(1, plan.remainingGoal());
        assertEquals(1, plan.queue(Queue.DAILY).size());
        assertEquals(3, plan.queue(Queue.NEW).size());
        assertEquals(1, plan.queue(Queue.REVIEWS).size());
        assertEquals(0.5, plan.goalProgress());
    }

    @Test void completedGoalDoesNotPreventAdditionalStudy() {
        Question a = q("a", QuestionDifficulty.EASY);
        Question b = q("b", QuestionDifficulty.MEDIUM);
        Plan plan = StudyPlanner.create("Dania", List.of(a, b), List.of(past(a, false, 0)),
                new StudyPlanSettings(1, 5), CLOCK);
        assertTrue(plan.goalReached());
        assertEquals(1.0, plan.goalProgress());
        assertEquals(0, plan.remainingGoal());
        assertTrue(plan.queue(Queue.DAILY).isEmpty());
        assertEquals(1, plan.queue(Queue.NEW).size());
        assertEquals(1, plan.queue(Queue.REVIEWS).size());
    }

    @Test void gameplayAffectsReviewDatesButNotDailyGoalOrStudyStreak() {
        Question q = q("game", QuestionDifficulty.HARD);
        Plan plan = plan(List.of(q), answer("Dania", q, true, Origin.GAME, NOW));
        assertEquals(Status.SCHEDULED, plan.card("game").orElseThrow().status());
        assertEquals(0, plan.practicedToday());
        assertEquals(0, plan.streak());
    }

    @Test void caseInsensitiveProfileIsolationAndFutureAttempts() {
        Question q = q("profile", QuestionDifficulty.MEDIUM);
        Plan plan = plan(List.of(q), answer("Marwa", q, false, Origin.PRACTICE, NOW),
                answer(" DANIA ", q, true, Origin.PRACTICE, NOW.minusSeconds(60)),
                answer("Dania", q, false, Origin.PRACTICE, NOW.plusSeconds(1)));
        Card card = plan.card(q.getId()).orElseThrow();
        assertEquals(1, card.attempts());
        assertEquals(Status.SCHEDULED, card.status());
        assertEquals(1, plan.practicedToday());
    }

    @Test void changedQuestionContentInvalidatesOldScheduleButCitationOnlyEditsDoNot() {
        Question old = q("edited", QuestionDifficulty.EASY);
        Question changed = new Question(old.getId(), "New wording", old.getDifficulty(),
                old.getAnswers(), old.getCorrectAnswerIndex(), old.getSource());
        Question cited = new Question(old.getId(), old.getText(), old.getDifficulty(),
                old.getAnswers(), old.getCorrectAnswerIndex(), "Different page");
        LearningAttempt previous = past(old, true, 0);
        assertEquals(Status.NEW, plan(List.of(changed), previous).card(old.getId()).orElseThrow().status());
        assertEquals(0, plan(List.of(changed), previous).practicedToday());
        assertEquals(Status.SCHEDULED, plan(List.of(cited), previous).card(old.getId()).orElseThrow().status());
    }

    @Test void incorrectDifficultyInHistoricalRecordIsIgnored() {
        Question q = q("wrong-level", QuestionDifficulty.EASY);
        LearningAttempt bad = new LearningAttempt("Dania", q.getId(), LearningAttempt.revisionOf(q),
                QuestionDifficulty.HARD, true, Origin.PRACTICE, NOW);
        assertEquals(Status.NEW, plan(List.of(q), bad).card(q.getId()).orElseThrow().status());
    }

    @Test void unorderedHistoryUsesChronologyAndStableInsertionTies() {
        Question q = q("chronology", QuestionDifficulty.EASY);
        LearningAttempt correct = past(q, true, 0);
        LearningAttempt wrong = past(q, false, 0);
        assertEquals(Status.MISSED, plan(List.of(q), correct, past(q, true, 2), wrong)
                .card(q.getId()).orElseThrow().status());
        assertEquals(Status.SCHEDULED, plan(List.of(q), wrong, past(q, true, 2), correct)
                .card(q.getId()).orElseThrow().status());
    }

    @Test void localDateRatherThanUtcControlsGoalAndDueDates() {
        Question q = q("zone", QuestionDifficulty.MEDIUM);
        Clock local = Clock.fixed(Instant.parse("2026-12-27T00:30:00Z"), ZoneId.of("Asia/Jerusalem"));
        LearningAttempt attempt = answer("Dania", q, true, Origin.PRACTICE,
                Instant.parse("2026-12-26T22:30:00Z"));
        Plan plan = StudyPlanner.create("Dania", List.of(q), List.of(attempt),
                StudyPlanSettings.DEFAULT, local);
        assertEquals(TODAY, plan.today());
        assertEquals(1, plan.practicedToday());
        assertEquals(TODAY.plusDays(1), plan.card(q.getId()).orElseThrow().nextReview());
    }

    @Test void dailyActivityDeduplicatesQuestionsAndLongestStreakSurvivesGaps() {
        Question a = q("a", QuestionDifficulty.EASY);
        Question b = q("b", QuestionDifficulty.MEDIUM);
        Plan plan = plan(List.of(a, b), past(a, true, 10), past(a, false, 9),
                past(a, true, 8), past(a, true, 7), past(a, true, 2),
                past(a, false, 1), past(b, true, 1), past(b, false, 1));
        assertEquals(2, plan.streak(), "Today remains open until midnight");
        assertEquals(4, plan.longestStreak());
        assertEquals(2, plan.activity().get(12).questions());
        assertEquals(0, plan.activity().get(13).questions());
    }

    @Test void streakBecomesZeroAfterMissingYesterday() {
        Question q = q("gap", QuestionDifficulty.EASY);
        Plan plan = plan(List.of(q), past(q, true, 3), past(q, true, 2));
        assertEquals(0, plan.streak());
        assertEquals(2, plan.longestStreak());
    }

    @Test void forecastAggregatesMultipleQuestionsAndDifficultyTotalsReconcile() {
        Question a = q("a", QuestionDifficulty.EASY);
        Question b = q("b", QuestionDifficulty.EASY);
        Question c = q("c", QuestionDifficulty.MEDIUM);
        Question d = q("d", QuestionDifficulty.HARD);
        Plan plan = plan(List.of(a, b, c, d), past(a, true, 0), past(b, true, 0),
                past(c, false, 0));
        assertEquals(2, plan.forecast().get(0).reviews());
        assertEquals(new StudyPlanner.DifficultySummary(0, 0, 2), plan.difficulty(QuestionDifficulty.EASY));
        assertEquals(new StudyPlanner.DifficultySummary(1, 0, 0), plan.difficulty(QuestionDifficulty.MEDIUM));
        assertEquals(new StudyPlanner.DifficultySummary(0, 1, 0), plan.difficulty(QuestionDifficulty.HARD));
    }

    @Test void duplicateIdsAreRejectedAndSnapshotListsCannotBeMutated() {
        Question q = q("unique", QuestionDifficulty.EASY);
        assertThrows(IllegalArgumentException.class, () -> plan(List.of(q, q)));
        Plan plan = plan(List.of(q));
        assertThrows(UnsupportedOperationException.class, () -> plan.cards().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.activity().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.forecast().clear());
        assertThrows(UnsupportedOperationException.class, () -> plan.queue(Queue.DAILY).clear());
    }
}
