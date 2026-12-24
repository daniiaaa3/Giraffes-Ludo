package Model;

import Model.GameSetup.PlayerEntry;

/**
 * Capture an opponent's piece within a fixed number of the challenger's
 * own turns. A turn counts once it is completed, extra rolls included. A
 * capture made during the last allowed turn still counts.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public final class CaptureChallenge extends Challenge {

    /** Turns the challenger has by default. */
    public static final int DEFAULT_TURN_LIMIT = 20;

    private final int turnLimit;
    private int turnsCompleted;
    private int capturedOnTurn;

    public CaptureChallenge(PlayerEntry challenger) {
        this(challenger, DEFAULT_TURN_LIMIT);
    }

    public CaptureChallenge(PlayerEntry challenger, int turnLimit) {
        super(challenger);
        if (turnLimit < 1) {
            throw new IllegalArgumentException(
                    "A challenge needs at least one turn.");
        }
        this.turnLimit = turnLimit;
    }

    public int getTurnLimit() {
        return turnLimit;
    }

    public int getTurnsCompleted() {
        return turnsCompleted;
    }

    /** @return turns still available, counting the current one */
    public int getTurnsRemaining() {
        return Math.max(0, turnLimit - turnsCompleted);
    }

    @Override
    public ChallengeType getType() {
        return ChallengeType.CAPTURE;
    }

    @Override
    public String getObjective() {
        return "Capture an opponent's piece within " + turnLimit + " turns.";
    }

    @Override
    public java.util.List<ProgressLine> getProgressLines() {
        return java.util.List.of(
                new ProgressLine("Capture", isSuccess() ? 1 : 0, 1),
                new ProgressLine("Turns used",
                        Math.min(turnsCompleted, turnLimit), turnLimit));
    }

    @Override
    public String getProgressText() {
        if (isSuccess()) {
            return "Captured on turn " + capturedOnTurn + " of " + turnLimit;
        }
        return "Turns left: " + getTurnsRemaining() + " of " + turnLimit;
    }

    @Override
    public double getProgress() {
        return isSuccess() ? 1.0 : (double) turnsCompleted / turnLimit;
    }

    @Override
    public String getSummary() {
        return isSuccess()
                ? "Captured on turn " + capturedOnTurn + " of " + turnLimit
                        + " (" + (turnLimit - capturedOnTurn)
                        + " turns to spare)."
                : "No capture in " + turnsCompleted + " of " + turnLimit
                        + " turns.";
    }

    @Override
    public void onPieceCaptured(PlayerEntry capturer, PlayerEntry victim) {
        if (isFinished() || !getChallenger().equals(capturer)
                || getChallenger().equals(victim)) {
            return;
        }
        capturedOnTurn = turnsCompleted + 1;
        succeed("You captured " + victim.name() + "'s piece!");
    }

    @Override
    public void onTurnCompleted(PlayerEntry player) {
        if (isFinished() || !getChallenger().equals(player)) {
            return;
        }
        turnsCompleted++;
        if (turnsCompleted >= turnLimit) {
            fail("You ran out of turns before capturing a piece.");
        } else {
            changed();
        }
    }
}
