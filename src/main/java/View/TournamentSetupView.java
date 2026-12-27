package View;

import Model.TurnTimerOption;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** Tournament-specific controls, using the existing player lobby. */
public final class TournamentSetupView {
    private final ToggleGroup roundGroup = new ToggleGroup();
    private final Label summary = Theme.label("", "pg-body");
    private final GameSetupView playerSetup;
    private final Button historyButton = Theme.secondary("Tournament History");
    private final Button savedButton = Theme.secondary("Saved Tournaments");

    public TournamentSetupView() {
        Label heading = Theme.label("Championship format", "pg-heading");
        historyButton.setId("tournament-history-button");
        savedButton.setId("saved-tournaments-button");
        javafx.scene.layout.FlowPane navigation = new javafx.scene.layout.FlowPane(8, 7,
                savedButton, historyButton);
        navigation.setAlignment(Pos.CENTER_LEFT);
        heading.setWrapText(true);
        javafx.scene.layout.FlowPane header = new javafx.scene.layout.FlowPane(12, 8, heading, navigation);
        header.setAlignment(Pos.CENTER_LEFT);
        ToggleButton three = roundCard(3, "Quick championship");
        ToggleButton five = roundCard(5, "Grand championship");
        HBox choices = new HBox(12, three, five);
        HBox.setHgrow(three, Priority.ALWAYS);
        HBox.setHgrow(five, Priority.ALWAYS);
        three.setSelected(true);
        summary.setWrapText(true);
        summary.setId("tournament-format-summary");
        updateChoice(three, five);
        roundGroup.selectedToggleProperty().addListener((obs, old, selected) -> {
            if (selected == null) {
                // A required choice is always selected.
                roundGroup.selectToggle(old == null ? three : old);
                return;
            }
            updateChoice(three, five);
            ToggleButton chosen = (ToggleButton) selected;
            ScaleTransition pop = new ScaleTransition(Motion.ms(180), chosen);
            pop.setFromX(.98); pop.setFromY(.98);
            pop.setToX(1); pop.setToY(1);
            FadeTransition fade = new FadeTransition(Motion.ms(180), summary);
            fade.setFromValue(.6); fade.setToValue(1);
            if (!ReducedMotion.isEnabled(chosen)) new ParallelTransition(pop, fade).play();
        });
        VBox panel = new VBox(8, header, choices, summary);
        panel.setPadding(new Insets(12));
        panel.getStyleClass().add("pg-card-soft");
        panel.setMaxWidth(Double.MAX_VALUE);
        playerSetup = new GameSetupView(true, panel);
    }

    private ToggleButton roundCard(int rounds, String caption) {
        ToggleButton button = new ToggleButton();
        button.setId("tournament-rounds-" + rounds);
        button.setUserData(rounds);
        button.setToggleGroup(roundGroup);
        button.setAccessibleText(rounds + " rounds, " + caption);
        Label count = Theme.label(rounds + " ROUNDS", "pg-heading");
        Label description = Theme.label(caption, "pg-caption");
        description.setWrapText(true);
        VBox words = new VBox(3, count, description);
        HBox graphic = new HBox(10, GameIcons.create(GameIcons.Kind.STAR, 27,
                Color.web("#B4701A")), words);
        graphic.setAlignment(Pos.CENTER_LEFT);
        button.setGraphic(graphic);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setMinHeight(62);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setPadding(new Insets(8, 13, 8, 13));
        return button;
    }

    private void updateChoice(ToggleButton... buttons) {
        for (ToggleButton button : buttons) {
            button.setStyle("-fx-background-radius:14;-fx-border-radius:14;"
                    + "-fx-border-width:2;-fx-cursor:hand;"
                    + (button.isSelected()
                    ? "-fx-background-color:#FCE4EE;-fx-border-color:#B9648D;"
                    : "-fx-background-color:#FFFFFF;-fx-border-color:#EBD5DF;"));
        }
        summary.setText(getSelectedRounds() + " matches  •  1st: 5 pts  ·  2nd: 3 pts  ·  3rd: 2 pts  ·  4th: 1 pt");
    }

    public int getSelectedRounds() {
        return roundGroup.getSelectedToggle() == null ? 3
                : (Integer) roundGroup.getSelectedToggle().getUserData();
    }

    public Button getSavedButton() { return savedButton; }
    public Button getHistoryButton() { return historyButton; }
    public Parent getRoot() { return playerSetup.getRoot(); }
    public GameSetupView getPlayerSetup() { return playerSetup; }
    public void setSelectedTurnTimer(TurnTimerOption option) {
        playerSetup.setSelectedTurnTimer(option);
    }
}


