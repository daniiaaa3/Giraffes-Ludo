package Model;

import Model.StudyPlanner.Queue;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StudyPracticeSessionTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-27T12:34:56Z"), ZoneOffset.UTC);

    private static Question question(String id) {
        return new Question(id, "What is " + id + "?", QuestionDifficulty.MEDIUM,
                List.of("First", "Second", "Third", "Fourth"), 2, "Lecture notes");
    }

    private static StudyPlanner.Plan plan(Question... bank) {
        return StudyPlanner.create("Dania", List.of(bank), List.of(), StudyPlanSettings.DEFAULT, CLOCK);
    }

    @Test void sessionRecordsOriginalAnswerIndexAndCurrentRevision() {
        Question question = question("answer");
        StudyPracticeSession session = new StudyPracticeSession(" Dania ", Queue.DAILY,
                plan(question).queue(Queue.DAILY), CLOCK, new Random(2));
        assertEquals("Dania", session.player());
        assertEquals(Set.of(0, 1, 2, 3), new HashSet<>(session.answerOrder()));
        StudyPracticeSession.Answer answer = session.submit(2);
        assertTrue(answer.result().isCorrect());
        assertEquals(2, answer.result().getSelectedAnswerIndex());
        assertEquals(question.getId(), answer.attempt().questionId());
        assertEquals(LearningRepository.LearningAttempt.revisionOf(question), answer.attempt().revision());
        assertEquals(CLOCK.instant(), answer.attempt().answeredAt());
        assertEquals(LearningRepository.LearningAttempt.Origin.PRACTICE, answer.attempt().origin());
        assertEquals(1, session.correct());
        assertEquals(0, session.remaining());
        session.advance();
        assertTrue(session.finished());
        assertTrue(session.answerOrder().isEmpty());
    }

    @Test void duplicateSubmissionAndPrematureAdvanceAreRejected() {
        StudyPracticeSession session = new StudyPracticeSession("Dania", Queue.NEW,
                plan(question("a")).queue(Queue.NEW), CLOCK, new Random(3));
        assertThrows(IllegalStateException.class, session::advance);
        assertThrows(IllegalArgumentException.class, () -> session.submit(4));
        assertEquals(0, session.answered());
        session.submit(0);
        assertThrows(IllegalStateException.class, () -> session.submit(2));
        assertEquals(1, session.answered());
        assertEquals(0, session.correct());
        session.advance();
        assertThrows(IllegalStateException.class, session::advance);
        assertThrows(IllegalStateException.class, () -> session.submit(2));
    }

    @Test void multipleQuestionsMaintainOrderAndNeverRepeat() {
        List<StudyPlanner.Card> queue = plan(question("a"), question("b"), question("c")).queue(Queue.NEW);
        StudyPracticeSession session = new StudyPracticeSession("Dania", Queue.NEW, queue, CLOCK, new Random(4));
        List<String> ids = new ArrayList<>();
        while (!session.finished()) {
            ids.add(session.current().orElseThrow().question().getId());
            assertEquals(Set.of(0, 1, 2, 3), new HashSet<>(session.answerOrder()));
            session.submit(2);
            session.advance();
        }
        assertEquals(List.of("a", "b", "c"), ids);
        assertEquals(3, session.results().size());
        assertEquals(3, session.correct());
        assertThrows(UnsupportedOperationException.class, () -> session.results().clear());
    }

    @Test void sessionsRejectDuplicateCardsAndCardsOutsideSelectedMode() {
        StudyPlanner.Card card = plan(question("x")).cards().get(0);
        assertThrows(IllegalArgumentException.class, () -> new StudyPracticeSession("Dania",
                Queue.NEW, List.of(card, card), CLOCK, new Random()));
        assertThrows(IllegalArgumentException.class, () -> new StudyPracticeSession("Dania",
                Queue.REVIEWS, List.of(card), CLOCK, new Random()));
    }

    @Test void emptyQueueStartsFinishedAndDoesNotGenerateAnswers() {
        StudyPracticeSession session = new StudyPracticeSession("Dania", Queue.DAILY, List.of(), CLOCK,
                new Random());
        assertTrue(session.finished());
        assertTrue(session.current().isEmpty());
        assertEquals(0, session.answered());
        assertThrows(IllegalStateException.class, () -> session.submit(0));
    }
}
