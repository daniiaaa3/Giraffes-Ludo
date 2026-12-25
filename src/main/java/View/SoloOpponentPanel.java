package View;

import Model.SoloMatch;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Non-modal reactions; computer turns never ask the human to answer for Gigi. */
public final class SoloOpponentPanel {
    private final VBox root = new VBox(9);
    private final StackPane face;
    private final Label status = SoloLook.wrap("Ready to play!", "pg-heading");
    private final Label detail = SoloLook.wrap("Let's bring our pieces home.", "pg-body");

    public SoloOpponentPanel(SoloMatch match) {
        face = AvatarImages.portrait(match.opponent().avatar(), 58, PlayerPalette.hex(match.opponent().color()));
        status.setStyle("-fx-font-size:14px;-fx-text-alignment:center;");
        status.setAlignment(Pos.CENTER);
        status.setId("gigi-status");
        detail.setStyle("-fx-font-size:12px;-fx-text-alignment:center;");
        detail.setAlignment(Pos.CENTER);
        detail.setId("gigi-action");
        detail.setMinHeight(44);
        root.getChildren().addAll(Theme.chip(match.skill().toString(), "pg-chip-pink"), face, status, detail);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(10));
        root.getStyleClass().add("pg-card-soft");
        root.setId("solo-opponent-panel");
    }

    public void show(String title, String message) {
        status.setText(title);
        detail.setText(message);
        ScaleTransition pulse = new ScaleTransition(Motion.ms(150), face);
        pulse.setFromX(1); pulse.setFromY(1);
        pulse.setToX(1.07); pulse.setToY(1.07);
        pulse.setAutoReverse(true);
        pulse.setCycleCount(2);
        pulse.play();
    }

    public Parent getRoot() { return root; }
}
