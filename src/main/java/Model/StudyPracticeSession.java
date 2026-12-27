package Model;

import Model.LearningRepository.LearningAttempt;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/** A fixed, unique queue of scheduled questions with randomized answer order. */
public final class StudyPracticeSession {
    public record Answer(StudyPlanner.Card card, QuestionResultEvent result,
                         LearningAttempt attempt) {}

    private final String player;
    private final StudyPlanner.Queue mode;
    private final List<StudyPlanner.Card> queue;
    private final Clock clock;
    private final Random random;
    private final List<Answer> results = new ArrayList<>();
    private int cursor;
    private Answer last;
    private List<Integer> order = List.of();

    public StudyPracticeSession(String player, StudyPlanner.Queue mode,
                                List<StudyPlanner.Card> queue, Clock clock, Random random) {
        this.player = LearningAttempt.playerName(player);
        this.mode = Objects.requireNonNull(mode);
        this.queue = List.copyOf(queue);
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
        Set<String> ids = new HashSet<>();
        for (StudyPlanner.Card card : this.queue) {
            if (!ids.add(card.question().getId())) {
                throw new IllegalArgumentException("A study session cannot repeat a question.");
            }
            boolean allowed = switch (mode) {
                case DAILY -> card.status().isDue() || card.status() == StudyPlanner.Status.NEW;
                case REVIEWS -> card.status().isDue();
                case NEW -> card.status() == StudyPlanner.Status.NEW;
            };
            if (!allowed) {
                throw new IllegalArgumentException("Question does not belong to the selected queue.");
            }
        }
        prepareOrder();
    }

    public String player() { return player; }
    public StudyPlanner.Queue mode() { return mode; }
    public int size() { return queue.size(); }
    public int answered() { return results.size(); }
    public int correct() { return (int) results.stream().filter(a -> a.result().isCorrect()).count(); }
    public int remaining() { return size() - answered(); }
    public boolean finished() { return cursor >= queue.size(); }
    public Optional<Answer> last() { return Optional.ofNullable(last); }
    public List<Answer> results() { return List.copyOf(results); }

    public Optional<StudyPlanner.Card> current() {
        return finished() ? Optional.empty() : Optional.of(queue.get(cursor));
    }

    public List<Integer> answerOrder() {
        return order;
    }

    /** Submit the index in the original question, not its shuffled row number. */
    public Answer submit(int selectedIndex) {
        if (finished() || last != null) {
            throw new IllegalStateException("No unanswered study question.");
        }
        StudyPlanner.Card card = queue.get(cursor);
        Question question = card.question();
        QuestionResultEvent event = new QuestionResultEvent(question, selectedIndex);
        LearningAttempt attempt = new LearningAttempt(player, question.getId(),
                LearningAttempt.revisionOf(question), question.getDifficulty(), event.isCorrect(),
                LearningAttempt.Origin.PRACTICE, clock.instant());
        last = new Answer(card, event, attempt);
        results.add(last);
        return last;
    }

    public void advance() {
        if (finished() || last == null) {
            throw new IllegalStateException("Answer before advancing.");
        }
        cursor++;
        last = null;
        prepareOrder();
    }

    private void prepareOrder() {
        if (finished()) {
            order = List.of();
            return;
        }
        List<Integer> next = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(next, random);
        order = List.copyOf(next);
    }
}
