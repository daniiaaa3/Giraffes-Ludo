package Model;

import java.util.List;
import java.util.Objects;

import Model.GameSetup.PlayerEntry;

/**
 * A challenge built from one or more {@link ChallengeObjective}s and an
 * optional {@link TurnBudget}. It succeeds when every objective is complete
 * and fails when the turn budget runs out first, or when the match ends.
 * All seven challenge definitions of the game are described this way.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public final class ObjectiveChallenge extends Challenge {

    private final ChallengeType type;
    private final String objectiveText;
    private final String successMessage;
    private final String outOfTurnsMessage;
    private final List<ChallengeObjective> objectives;
    private final TurnBudget budget;
    private int completedOnTurn;

    ObjectiveChallenge(ChallengeType type, PlayerEntry challenger,
            String objectiveText, String successMessage,
            String outOfTurnsMessage,
            List<ChallengeObjective> objectives, TurnBudget budget) {
        super(challenger);
        this.type = Objects.requireNonNull(type);
        this.objectiveText = Objects.requireNonNull(objectiveText);
        this.successMessage = Objects.requireNonNull(successMessage);
        this.outOfTurnsMessage = Objects.requireNonNull(outOfTurnsMessage);
        if (objectives == null || objectives.isEmpty()) {
            throw new IllegalArgumentException(
                    "A challenge needs at least one objective.");
        }
        this.objectives = List.copyOf(objectives);
        this.budget = budget;
    }

    /** The turn budget, or null when the challenge has no turn limit. */
    public TurnBudget getBudget() {
        return budget;
    }

    @Override
    public ChallengeType getType() {
        return type;
    }

    @Override
    public String getObjective() {
        return objectiveText;
    }

    @Override
    public List<ProgressLine> getProgressLines() {
        return objectives.stream()
                .map(o -> new ProgressLine(o.label(), o.current(), o.target()))
                .toList();
    }

    @Override
    public String getStatusText() {
        if (budget == null || isFinished()) {
            return "";
        }
        return "Turns left: " + budget.remaining() + " of " + budget.limit();
    }

    @Override
    public String getProgressText() {
        StringBuilder text = new StringBuilder();
        for (ChallengeObjective objective : objectives) {
            if (text.length() > 0) {
                text.append("  |  ");
            }
            text.append(objective.label()).append(": ")
                    .append(objective.current()).append('/')
                    .append(objective.target());
        }
        if (budget != null && !isFinished()) {
            text.append("  |  Turns left: ").append(budget.remaining())
                    .append(" of ").append(budget.limit());
        }
        return text.toString();
    }

    @Override
    public double getProgress() {
        if (isSuccess()) {
            return 1.0;
        }
        double sum = 0;
        for (ChallengeObjective objective : objectives) {
            sum += Math.min(1.0,
                    (double) objective.current() / objective.target());
        }
        return sum / objectives.size();
    }

    @Override
    public String getSummary() {
        StringBuilder text = new StringBuilder();
        for (ChallengeObjective objective : objectives) {
            if (text.length() > 0) {
                text.append(", ");
            }
            text.append(objective.label()).append(' ')
                    .append(objective.current()).append('/')
                    .append(objective.target());
        }
        if (budget != null) {
            text.append(isSuccess()
                    ? " - done on turn " + completedOnTurn + " of "
                            + budget.limit()
                    : " - " + budget.used() + " of " + budget.limit()
                            + " turns used");
        }
        return text.append('.').toString();
    }

    // ------------------------------------------------------------ events

    @Override
    public void onPieceCaptured(PlayerEntry capturer, PlayerEntry victim) {
        forward(o -> o.onPieceCaptured(capturer, victim));
    }

    @Override
    public void onQuestionAnswered(PlayerEntry player, boolean correct) {
        forward(o -> o.onQuestionAnswered(player, correct));
    }

    @Override
    public void onPieceLanded(PlayerEntry mover, Piece piece) {
        forward(o -> o.onPieceLanded(mover, piece));
    }

    @Override
    public void onEffectsSettled() {
        forward(ChallengeObjective::onEffectsSettled);
    }

    @Override
    public void onTurnCompleted(PlayerEntry player) {
        if (isFinished() || !getChallenger().equals(player)) {
            return;
        }
        // The goal may have been met on this very turn: check it before
        // the turn limit can end the challenge.
        objectives.forEach(ChallengeObjective::evaluate);
        if (budget != null) {
            budget.recordTurn();
        }
        update();
    }

    private void forward(java.util.function.Consumer<ChallengeObjective> event) {
        if (isFinished()) {
            return;
        }
        objectives.forEach(event);
        update();
    }

    private void update() {
        if (isFinished()) {
            return;
        }
        if (objectives.stream().allMatch(ChallengeObjective::isComplete)) {
            completedOnTurn = budget == null ? 0 : Math.max(1, budget.used());
            succeed(successMessage);
        } else if (budget != null && budget.isExhausted()) {
            fail(outOfTurnsMessage);
        } else {
            changed();
        }
    }
}
