package Model;

import Model.LearningRepository.LearningAttempt;

import java.util.*;

/** Short, isolated untimed quiz. No pawn movement, rankings or game-history writes. */
public final class PracticeSession {
    public enum Mode {
        ADAPTIVE("Adaptive practice"), REVIEW("Review mistakes"),
        EASY("Easy practice"), MEDIUM("Medium practice"), HARD("Hard practice");
        private final String title;
        Mode(String title) { this.title = title; }
        public String title() { return title; }
        @Override public String toString() { return title; }
    }

    public record Submission(QuestionResultEvent result, LearningAttempt attempt) {}
    private final String player;
    private final Mode mode;
    private final List<Question> bank;
    private final List<LearningAttempt> attempts;
    private final Set<String> answeredIds = new HashSet<>();
    private final int goal;
    private Question question;
    private Submission last;
    private List<Integer> answerOrder=List.of();
    private final Random random=new Random();
    private String reason="";
    private int answered, correct;

    public PracticeSession(String player, List<Question> bank, List<LearningAttempt> past, Mode mode, int requested) {
        this.player = LearningAttempt.playerName(player); this.bank=List.copyOf(bank);
        this.attempts = new ArrayList<>(past); this.mode=Objects.requireNonNull(mode);
        if (requested <= 0) throw new IllegalArgumentException("Session length must be positive.");
        goal = Math.min(requested, rankQuestions(this.bank, profile(), mode).size());
        chooseNext();
    }
    public String player() { return player; }
    public Mode mode() { return mode; }
    public int goal() { return goal; }
    public int answered() { return answered; }
    public int correct() { return correct; }
    public boolean finished() { return question == null; }
    public Optional<Question> current() { return Optional.ofNullable(question); }
    public Optional<Submission> last() { return Optional.ofNullable(last); }
    /** Display order only; submit receives the original question's answer index. */
    public List<Integer> answerOrder() { return answerOrder; }
    public String selectionReason() { return reason; }
    public LearningProfile profile() { return new LearningProfile(bank, attempts); }

    public Submission submit(int selected) {
        if (question == null || last != null) throw new IllegalStateException("No unanswered practice question.");
        // Same immutable result and validation used by QuestionEngine in the game.
        QuestionResultEvent event = new QuestionResultEvent(question, selected);
        LearningAttempt attempt = LearningAttempt.from(player, event, LearningAttempt.Origin.PRACTICE);
        answeredIds.add(question.getId());
        attempts.add(attempt); answered++; if (event.isCorrect()) correct++;
        last = new Submission(event, attempt);
        return last;
    }

    public void advance() {
        if (question == null || last == null) throw new IllegalStateException("Answer before moving on.");
        last = null; chooseNext();
    }

    private void chooseNext() {
        if (answered >= goal) { question = null; return; }
        List<Question> eligible = bank.stream().filter(q -> !answeredIds.contains(q.getId())).toList();
        LearningProfile snapshot=profile();
        question = rankQuestions(eligible, snapshot, mode).stream().findFirst().orElse(null);
        if(question!=null){
            List<Integer> order=new ArrayList<>(List.of(0,1,2,3));Collections.shuffle(order,random);answerOrder=List.copyOf(order);
            reason=snapshot.stats(question).needsReview() ? "Previously answered incorrectly"
                    : mode==Mode.ADAPTIVE ? (snapshot.stats(question).attempts()==0
                    ? "New question within a prioritized difficulty" : "Less-practiced question in a prioritized difficulty")
                    : "Selected difficulty: "+question.getDifficulty().name();
        }
    }
    /** Rank eligible questions: unresolved mistakes, weaker levels, then least practiced. */
    static List<Question> rankQuestions(List<Question> candidates, LearningProfile profile, Mode mode) {
        if (mode == Mode.REVIEW) {
            return candidates.stream()
                    .filter(q -> profile.stats(q).needsReview())
                    .sorted(Comparator.<Question>comparingInt(q -> profile.stats(q).lastPosition())
                            .thenComparing(Question::getId))
                    .toList();
        }

        QuestionDifficulty level = switch (mode) {
            case EASY -> QuestionDifficulty.EASY;
            case MEDIUM -> QuestionDifficulty.MEDIUM;
            case HARD -> QuestionDifficulty.HARD;
            default -> null;
        };

        return candidates.stream()
                .filter(q -> level == null || q.getDifficulty() == level)
                .sorted(Comparator.<Question>comparingInt(q -> profile.stats(q).needsReview() ? 0 : 1)
                        .thenComparingInt(q -> profile.stats(q).needsReview() ? profile.stats(q).lastPosition() : 0)
                        .thenComparingDouble(q -> profile.level(q.getDifficulty()).priorityScore())
                        .thenComparingInt(q -> profile.stats(q).attempts())
                        .thenComparingInt(q -> q.getDifficulty().ordinal())
                        .thenComparing(Question::getId))
                .toList();
    }
}
