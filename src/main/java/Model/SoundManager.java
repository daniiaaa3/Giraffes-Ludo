package Model;

import java.util.Objects;

import Model.GameSetup.PlayerEntry;

/**
 * Plays the right sound for real game events, if the player's settings
 * allow it. It follows the match through the same {@link GameEventListener}
 * the challenges use, so the sounds happen exactly when the game events do.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public final class SoundManager implements GameEventListener {

    private final SettingsService settings;
    private final SoundOutput output;

    public SoundManager(SettingsService settings, SoundOutput output) {
        this.settings = Objects.requireNonNull(settings);
        this.output = Objects.requireNonNull(output);
    }

    /** Plays the effect at the chosen volume unless sound is off. */
    public void play(SoundEffect effect) {
        GameSettings current = settings.getSettings();
        if (!current.isAudible()) {
            return;
        }
        output.play(effect, current.volume() / 100.0);
    }

    @Override
    public void onDiceRolled(PlayerEntry player, int steps) {
        play(SoundEffect.DICE_ROLL);
    }

    @Override
    public void onPieceMoved(PlayerEntry player) {
        play(SoundEffect.PIECE_MOVE);
    }

    @Override
    public void onPieceCaptured(PlayerEntry capturer, PlayerEntry victim) {
        play(SoundEffect.CAPTURE);
    }

    @Override
    public void onQuestionAnswered(PlayerEntry player, boolean correct) {
        play(correct ? SoundEffect.CORRECT_ANSWER : SoundEffect.WRONG_ANSWER);
    }

    @Override
    public void onSurpriseTriggered(PlayerEntry player) {
        play(SoundEffect.SURPRISE);
    }

    @Override
    public void onTurnTimedOut(PlayerEntry player) {
        play(SoundEffect.TURN_TIMEOUT);
    }
}
