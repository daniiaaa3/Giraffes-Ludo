package Model;

/** Opponent skill, independent of the board's Easy/Medium/Hard rules. */
public enum SoloDifficulty {
    BEGINNER("Beginner", "Explores legal moves and sometimes makes mistakes.", 45, 30, 20),
    INTERMEDIATE("Intermediate", "Looks for captures, safety and efficient progress.", 75, 55, 40),
    EXPERT("Expert", "Weighs threats, double blocks and endgame opportunities.", 92, 80, 66);

    private final String label;
    private final String description;
    private final int[] answerChances;

    SoloDifficulty(String label, String description, int... answerChances) {
        this.label = label;
        this.description = description;
        this.answerChances = answerChances;
    }

    public String description() { return description; }

    /** Simulated knowledge, not a different rule or a real learner's answer. */
    public int correctAnswerChance(QuestionDifficulty difficulty) {
        return answerChances[switch (difficulty) {
            case EASY -> 0;
            case MEDIUM -> 1;
            case HARD -> 2;
        }];
    }

    @Override
    public String toString() { return label; }
}
