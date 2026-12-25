package View;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * The countdown card of the Smart Turn Timer: the active player's colour
 * and name, the remaining time and a progress bar. When 10 seconds remain
 * the card turns a warm rose and its border pulses gently.
 *
 * It only displays what the controller tells it; it never decides when a
 * turn ends.
 *
 * MVC Component: View. Assignment 7 - Bonus 4 (Smart Turn Timer).
 */
final class TurnTimerPanel extends VBox {

    private final Circle colourDot = new Circle(6, Color.web("#E5A0BE"));
    private final Label playerLabel = new Label("-");
    private final Label timeLabel = new Label("0:00");
    private final Label stateLabel = new Label("");
    private final ProgressBar bar = new ProgressBar(1);
    private final Timeline pulse;
    private boolean warning;

    TurnTimerPanel() {
        super(6);
        setId("turn-timer-panel");
        getStyleClass().addAll("pg-card-soft", "turn-timer-panel");
        setAlignment(Pos.CENTER);
        setPadding(new Insets(10, 12, 12, 12));
        setMaxWidth(Double.MAX_VALUE);

        Label eyebrow = Theme.label("TURN TIMER", "pg-eyebrow");

        playerLabel.setId("turn-timer-player");
        playerLabel.getStyleClass().add("pg-heading");
        playerLabel.setStyle("-fx-font-size: 13px;");
        playerLabel.setMaxWidth(150);
        HBox who = new HBox(6, colourDot, playerLabel);
        who.setAlignment(Pos.CENTER);

        timeLabel.setId("turn-timer-time");
        timeLabel.getStyleClass().add("pg-title");
        timeLabel.setStyle("-fx-font-size: 30px;");

        bar.setId("turn-timer-bar");
        bar.getStyleClass().add("pg-progress");
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(10);

        stateLabel.setId("turn-timer-state");
        stateLabel.getStyleClass().add("pg-caption");
        stateLabel.setMinHeight(Region.USE_PREF_SIZE);

        getChildren().addAll(eyebrow, who, timeLabel, bar, stateLabel);

        // A subtle border pulse, only while the warning is active.
        pulse = new Timeline(
                new KeyFrame(javafx.util.Duration.ZERO,
                        new KeyValue(opacityProperty(), 1.0)),
                new KeyFrame(Motion.ms(550),
                        new KeyValue(opacityProperty(), 0.78,
                                Interpolator.EASE_BOTH)));
        pulse.setAutoReverse(true);
        pulse.setCycleCount(Animation.INDEFINITE);
        sceneProperty().addListener((o, was, now) -> {
            if (now == null) {
                pulse.stop();
                setOpacity(1.0);
            } else if (warning) {
                pulse.play();
            }
        });
    }

    /**
     * @param playerName    the active player
     * @param colourHex     the player's piece colour, for example #E85561
     * @param remainingMs   time left
     * @param fraction      share of the limit that is left, 0 to 1
     * @param warn          true when 10 seconds or less are left
     * @param paused        true while the player cannot act (question,
     *                      animation or dialog)
     */
    void show(String playerName, String colourHex, long remainingMs,
            double fraction, boolean warn, boolean paused) {
        playerLabel.setText(playerName);
        colourDot.setFill(Color.web(colourHex));
        timeLabel.setText(format(remainingMs));
        bar.setProgress(Math.max(0, Math.min(1, fraction)));
        stateLabel.setText(paused ? "Paused" : warn ? "Hurry up!" : "");

        if (warn != warning) {
            warning = warn;
            if (warn) {
                getStyleClass().add("turn-timer-warning");
                if (getScene() != null) {
                    pulse.play();
                }
            } else {
                getStyleClass().remove("turn-timer-warning");
                pulse.stop();
                setOpacity(1.0);
            }
        }
    }

    boolean isWarning() {
        return warning;
    }

    /** m:ss, rounding up so "0:00" only appears when time is really up. */
    static String format(long remainingMs) {
        long seconds = (Math.max(0, remainingMs) + 999) / 1000;
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }

    void stop() {
        pulse.stop();
        setOpacity(1.0);
    }
}
