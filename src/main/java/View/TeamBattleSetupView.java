package View;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import Model.GameDifficulty;
import Model.GameSettings;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules;
import Model.TeamBattleRules.TeamId;
import Model.TurnTimerOption;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * The two-versus-two lobby uses the ordinary player cards and theme, with
 * fixed team columns and a validated setup payload for the application.
 */
public final class TeamBattleSetupView {
    public record Setup(TeamBattleRules rules, GameDifficulty difficulty,
                        TurnTimerOption turnTimer) {
        public Setup {
            Objects.requireNonNull(rules, "Team rules");
            Objects.requireNonNull(difficulty, "Difficulty");
            Objects.requireNonNull(turnTimer, "Turn timer");
        }
    }

    private final TextField teamA = teamField("Team A", "team-name-a");
    private final TextField teamB = teamField("Team B", "team-name-b");
    private final GameSetupView playerSetup;
    private final Button historyButton = Theme.secondary("Team Battle History");
    private final Button savedButton = Theme.secondary("Saved Team Battles");

    public TeamBattleSetupView() {
        this(GameSettings.DEFAULT_TURN_TIMER);
    }

    public TeamBattleSetupView(TurnTimerOption defaultTimer) {
        Label heading = Theme.label("Choose your teams", "pg-heading");
        Label format = Theme.chip("2 VS 2", "pg-chip-lilac");
        historyButton.setId("team-battle-history-button");
        savedButton.setId("saved-team-battles-button");
        savedButton.setAccessibleText("Open saved Team Battle matches");
        FlowPane header = new FlowPane(10, 8, heading, format, savedButton, historyButton);
        header.setAlignment(Pos.CENTER_LEFT);

        GridPane names = new GridPane();
        names.setHgap(14);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints col = new ColumnConstraints();
            col.setPercentWidth(50);
            col.setHgrow(Priority.ALWAYS);
            col.setFillWidth(true);
            names.getColumnConstraints().add(col);
        }

        names.add(teamNameCard("TEAM A", teamA, "pg-chip-pink"), 0, 0);
        names.add(teamNameCard("TEAM B", teamB, "pg-chip-lilac"), 1, 0);

        Label rules = Theme.label(
                "Bring all 8 team pieces home to win. Once your own 4 finish, "
                + "use your next turns to help your partner.", "pg-body");
        rules.setWrapText(true);
        rules.setMaxWidth(Double.MAX_VALUE);
        rules.setId("team-assist-explanation");

        VBox panel = new VBox(9, header, names, rules);
        panel.setPadding(new Insets(12));
        panel.getStyleClass().add("pg-card-soft");
        panel.setMaxWidth(Double.MAX_VALUE);
        playerSetup = new GameSetupView(false, panel, true);
        playerSetup.setSelectedTurnTimer(Objects.requireNonNull(defaultTimer));

        teamA.textProperty().addListener((o, before, after) -> showError(null));
        teamB.textProperty().addListener((o, before, after) -> showError(null));
        for (int i = 0; i < 4; i++) {
            playerSetup.getNameField(i).textProperty().addListener(
                    (o, before, after) -> showError(null));
        }
    }

    private static TextField teamField(String defaultName, String id) {
        TextField field = Theme.styled(new TextField(defaultName), "pg-field");
        field.setId(id);
        field.setPromptText("Enter team name");
        field.setAccessibleText("Name of " + defaultName);
        field.setMaxWidth(Double.MAX_VALUE);
        field.setMinWidth(0);
        return field;
    }

    private static VBox teamNameCard(String title, TextField name, String chipStyle) {
        Label team = Theme.chip(title, chipStyle);
        VBox card = new VBox(6, team, name);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setMinWidth(0);
        return card;
    }

    private PlayerEntry entry(int index) {
        return new PlayerEntry(playerSetup.getNameField(index).getText(),
                playerSetup.getSelectedColor(index), playerSetup.getSelectedAvatar(index));
    }

    /** Team A occupies the left column (seats 1 and 3), Team B the right. */
    public Setup createSetup() {
        TeamBattleRules rules = new TeamBattleRules(teamA.getText(),
                List.of(entry(0), entry(2)), teamB.getText(), List.of(entry(1), entry(3)));
        return new Setup(rules,
                GameDifficulty.fromSelection(playerSetup.getSelectedDifficulty()),
                playerSetup.getSelectedTurnTimer());
    }

    /**
     * Validates before notifying the application. Invalid input is displayed
     * in the pinned footer, even if the player cards are scrolled.
     */
    public void setOnStart(Consumer<Setup> onStart) {
        Objects.requireNonNull(onStart, "Start callback");
        getStartButton().setOnAction(event -> {
            final Setup setup;
            try {
                setup = createSetup();
            } catch (IllegalArgumentException invalid) {
                showError(invalid.getMessage());
                return;
            }
            showError(null);
            onStart.accept(setup);
        });
    }

    public void showError(String message) { playerSetup.showTeamFeedback(message); }
    public Parent getRoot() { return playerSetup.getRoot(); }
    public GameSetupView getPlayerSetup() { return playerSetup; }
    public Button getStartButton() { return playerSetup.getStartButton(); }
    public Button getBackButton() { return playerSetup.getBackButton(); }
    public Button getHistoryButton() { return historyButton; }
    public Button getSavedButton() { return savedButton; }
    public TextField getTeamNameField(TeamId id) {
        Objects.requireNonNull(id, "Team ID");
        return id == TeamId.A ? teamA : teamB;
    }
}
