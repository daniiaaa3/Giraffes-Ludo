package Controller;

import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;

import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.TurnTimer;
import Model.TurnTimerOption;
import View.GameplayView;

/**
 * Connects the {@link TurnTimer} to a running match (Assignment 7, Bonus 4:
 * Smart Turn Timer).
 *
 * <p>Every tick it tells the timer who is playing and whether that player can
 * act right now; the timer decides how much time was really used. When the
 * countdown ends, the callback ends the turn once. This class owns no JavaFX
 * timers: the {@link GameplayView} ticker calls {@link #tick()}, and stops
 * with the view, so no countdown can outlive its screen.
 *
 * MVC Component: Controller.
 */
final class TurnTimerController {

    private final GameState state;
    private final GameplayView view;
    private final TurnTimer timer;
    private final BooleanSupplier playerCanAct;
    private final Runnable onTimeout;

    // An extra roll is a new segment with a fresh countdown.
    private int bonusSegment;
    private boolean bonusWasPending;
    private boolean paused;

    TurnTimerController(GameState state, GameplayView view,
            LongSupplier clock, BooleanSupplier playerCanAct,
            Runnable onTimeout) {
        this.state = state;
        this.view = view;
        this.playerCanAct = playerCanAct;
        this.onTimeout = onTimeout;
        this.timer = new TurnTimer(clock);
        timer.configure(TurnTimerOption.fromSeconds(state.getTurnTimerSeconds()));
        // A resumed game continues with the time that was left when it was
        // saved; a new game has nothing saved and starts a full countdown.
        if (state.getTurnTimerRemainingMillis() > 0) {
            timer.restore(state.getTurnTimerRemainingMillis());
        }
        if (timer.isEnabled()) {
            view.enableTurnTimer(this::tick, timer::suspend);
            show(false);
        }
    }

    boolean isEnabled() {
        return timer.isEnabled();
    }

    long getRemainingMillis() {
        return timer.getRemainingMillis();
    }

    /** Called by the 100 ms ticker (and directly by tests). */
    void tick() {
        if (!timer.isEnabled() || state.isGameOver()) {
            return;
        }
        boolean bonusNow = state.isAwaitingRoll() && state.isBonusRollPending();
        if (bonusNow && !bonusWasPending) {
            bonusSegment++;
        }
        bonusWasPending = bonusNow;

        PlayerEntry active = state.getActivePlayer();
        Object turnKey = active.name() + "|" + active.color() + "#"
                + state.getCompletedTurns(active) + "#" + bonusSegment;

        boolean canAct = playerCanAct.getAsBoolean() && !view.hasOtherWindowOpen();
        paused = !canAct;
        boolean expired = timer.observe(turnKey, canAct);
        show(paused);
        if (expired) {
            onTimeout.run();
        }
    }

    private void show(boolean pausedNow) {
        view.showTurnTimer(state.getActivePlayer(), timer.getRemainingMillis(),
                timer.getFraction(), timer.isWarning(), pausedNow);
    }

    /** Stores the countdown in the match so Save Game can keep it. */
    void rememberForSave() {
        if (timer.isEnabled()) {
            state.setTurnTimer(
                    TurnTimerOption.fromSeconds(state.getTurnTimerSeconds()),
                    timer.getRemainingMillis());
        }
    }
}
