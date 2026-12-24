package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import Model.GameSetup.PlayerEntry;

/**
 * A goal the challenger tries to reach during an ordinary Ludo match.
 *
 * A challenge never changes the game rules. It only listens to the real
 * game events ({@link GameEventListener}) and tracks its own progress;
 * once it has succeeded or failed it ignores everything else. The user
 * interface observes it through {@link #addChangeListener(Runnable)}.
 *
 * Template for {@link CaptureChallenge} and {@link QuizMasterChallenge}.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public abstract class Challenge implements GameEventListener {

    /** Where the challenge currently stands. */
    public enum Status { IN_PROGRESS, SUCCEEDED, FAILED }

    private final PlayerEntry challenger;
    private Status status = Status.IN_PROGRESS;
    private String outcomeMessage = "";
    private final List<Runnable> changeListeners = new ArrayList<>();

    protected Challenge(PlayerEntry challenger) {
        this.challenger = Objects.requireNonNull(
                challenger, "Challenger cannot be null.");
    }

    public final PlayerEntry getChallenger() {
        return challenger;
    }

    public abstract ChallengeType getType();

    /** @return one sentence describing the goal */
    public abstract String getObjective();

    /** @return short progress text such as "Correct answers: 1 / 3" */
    public abstract String getProgressText();

    /** @return progress from 0.0 (nothing yet) to 1.0 (goal reached) */
    public abstract double getProgress();

    /** @return a short summary of what happened, shown on the result card */
    public abstract String getSummary();

    public final Status getStatus() {
        return status;
    }

    public final boolean isFinished() {
        return status != Status.IN_PROGRESS;
    }

    public final boolean isSuccess() {
        return status == Status.SUCCEEDED;
    }

    /** @return the explanation of the outcome, empty while in progress */
    public final String getOutcomeMessage() {
        return outcomeMessage;
    }

    /** The view is told whenever progress or status changes. */
    public final void addChangeListener(Runnable listener) {
        changeListeners.add(Objects.requireNonNull(listener));
    }

    protected final void succeed(String message) {
        finish(Status.SUCCEEDED, message);
    }

    protected final void fail(String message) {
        finish(Status.FAILED, message);
    }

    private void finish(Status result, String message) {
        if (isFinished()) {
            return;
        }
        status = result;
        outcomeMessage = message;
        changed();
    }

    protected final void changed() {
        for (Runnable listener : List.copyOf(changeListeners)) {
            listener.run();
        }
    }

    /** A match that ends before the goal is reached is a failed attempt. */
    @Override
    public void onGameOver() {
        fail("The match ended before the goal was reached.");
    }
}
