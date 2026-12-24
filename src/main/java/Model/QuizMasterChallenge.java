package Model;

import Model.GameSetup.PlayerEntry;

/**
 * Answer a set number of questions correctly during the match. Questions
 * come from the normal question squares and the existing question engine;
 * only the challenger's answers count.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public final class QuizMasterChallenge extends Challenge {

    /** Correct answers needed by default. */
    public static final int DEFAULT_GOAL = 3;

    private final int goal;
    private int correctAnswers;
    private int wrongAnswers;

    public QuizMasterChallenge(PlayerEntry challenger) {
        this(challenger, DEFAULT_GOAL);
    }

    public QuizMasterChallenge(PlayerEntry challenger, int goal) {
        super(challenger);
        if (goal < 1) {
            throw new IllegalArgumentException(
                    "The goal must be at least one correct answer.");
        }
        this.goal = goal;
    }

    public int getGoal() {
        return goal;
    }

    public int getCorrectAnswers() {
        return correctAnswers;
    }

    public int getWrongAnswers() {
        return wrongAnswers;
    }

    @Override
    public ChallengeType getType() {
        return ChallengeType.QUIZ_MASTER;
    }

    @Override
    public String getObjective() {
        return "Answer " + goal + " questions correctly during the game.";
    }

    @Override
    public java.util.List<ProgressLine> getProgressLines() {
        return java.util.List.of(new ProgressLine(
                "Correct answers", Math.min(correctAnswers, goal), goal));
    }

    @Override
    public String getStatusText() {
        return "";   // the progress bar already shows the answers
    }

    @Override
    public String getProgressText() {
        return "Correct answers: " + correctAnswers + " / " + goal;
    }

    @Override
    public double getProgress() {
        return Math.min(1.0, (double) correctAnswers / goal);
    }

    @Override
    public String getSummary() {
        int answered = correctAnswers + wrongAnswers;
        return correctAnswers + " of " + goal + " correct ("
                + answered + (answered == 1 ? " question" : " questions")
                + " answered).";
    }

    @Override
    public void onQuestionAnswered(PlayerEntry player, boolean correct) {
        if (isFinished() || !getChallenger().equals(player)) {
            return;
        }
        if (correct) {
            correctAnswers++;
        } else {
            wrongAnswers++;
        }
        if (correctAnswers >= goal) {
            succeed("You are a Quiz Master!");
        } else {
            changed();
        }
    }
}
