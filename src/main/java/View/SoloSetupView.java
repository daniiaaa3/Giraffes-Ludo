package View;

import Model.GameDifficulty;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.SoloDifficulty;
import Model.SoloMatch;
import Model.SoloMatchRepository.SavedMatch;
import Model.TurnTimerOption;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/** Single-player lobby; board difficulty and computer skill are distinct. */
public final class SoloSetupView {
    private final StackPane root;
    private final TextField nickname = Theme.styled(new TextField(), "pg-field");
    private final ComboBox<GameDifficulty> board = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ComboBox<TurnTimerOption> timer = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ToggleGroup colours = new ToggleGroup();
    private final ToggleGroup levels = new ToggleGroup();
    private final Label skillHint = SoloLook.wrap("", "pg-body");
    private final Label savedInfo = SoloLook.wrap("No saved solo match yet.", "pg-caption");
    private final Label error = SoloLook.wrap("", "pg-body");
    private final Button start = Theme.primary("Start Solo Match");
    private final Button resume = Theme.secondary("Resume Solo Match");
    private final Button history = Theme.secondary("Solo History");
    private final Button back = Theme.secondary("Main Menu");
    private final Button avatarButton = Theme.secondary("Avatar");
    private PlayerAvatar avatar = PlayerAvatar.FOX;

    public SoloSetupView(TurnTimerOption defaultTimer) {
        Label title = Theme.label("Play Against Gigi", "pg-title");
        Label subtitle = SoloLook.wrap("A real Ludo match with your giraffe guide as the computer opponent.", "pg-body");
        VBox head = new VBox(5, title, subtitle);
        HBox.setHgrow(head, Priority.ALWAYS);
        HBox header = new HBox(16, head, back);
        header.setAlignment(Pos.CENTER_LEFT);

        nickname.setPromptText("Enter your nickname");
        nickname.setId("solo-nickname");
        nickname.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(nickname, Priority.ALWAYS);
        refreshAvatar();
        avatarButton.setOnAction(event -> AvatarImages.choose(rootWindow(), avatar).ifPresent(selected -> {
            avatar = selected;
            refreshAvatar();
        }));
        HBox nameRow = new HBox(10, avatarButton, nickname);
        nameRow.setAlignment(Pos.CENTER_LEFT);

        HBox colorRow = new HBox(8);
        for (PlayerColor color : PlayerColor.values()) {
            ToggleButton choice = new ToggleButton(PlayerPalette.displayName(color),
                    new HBox(4,
                            new Circle(7, Color.web(PlayerPalette.hex(color))),
                            PlayerSymbols.badge(color, 14)));
            choice.getStyleClass().add("pg-seg");
            choice.setId("solo-color-" + color.name().toLowerCase(java.util.Locale.ROOT));
            choice.setToggleGroup(colours);
            choice.setUserData(color);
            choice.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(choice, Priority.ALWAYS);
            if (color == PlayerColor.RED) choice.setSelected(true);
            colorRow.getChildren().add(choice);
        }
        keepSelection(colours);

        board.getItems().setAll(GameDifficulty.values());
        board.setValue(GameDifficulty.EASY);
        board.setId("solo-board");
        board.setMaxWidth(Double.MAX_VALUE);
        timer.getItems().setAll(TurnTimerOption.values());
        timer.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(TurnTimerOption x) { return x == null ? "" : x.getLabel(); }
            @Override public TurnTimerOption fromString(String x) { return TurnTimerOption.fromLabel(x); }
        });
        timer.setValue(defaultTimer);
        timer.setId("solo-turn-timer");
        timer.setMaxWidth(Double.MAX_VALUE);
        VBox boardField = new VBox(5, Theme.label("Board difficulty", "pg-caption"), board);
        VBox timerField = new VBox(5, Theme.label("Your turn timer", "pg-caption"), timer);
        HBox.setHgrow(boardField, Priority.ALWAYS);
        HBox.setHgrow(timerField, Priority.ALWAYS);
        HBox settings = new HBox(12, boardField, timerField);

        HBox skillRow = new HBox(8);
        for (SoloDifficulty difficulty : SoloDifficulty.values()) {
            ToggleButton choice = new ToggleButton(difficulty.toString());
            choice.getStyleClass().add("pg-seg");
            choice.setToggleGroup(levels);
            choice.setUserData(difficulty);
            choice.setId("solo-skill-" + difficulty.name().toLowerCase(java.util.Locale.ROOT));
            choice.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(choice, Priority.ALWAYS);
            skillRow.getChildren().add(choice);
            if (difficulty == SoloDifficulty.BEGINNER) choice.setSelected(true);
        }
        keepSelection(levels);
        skillHint.setMinHeight(36);
        skillHint.setText(SoloDifficulty.BEGINNER.description());
        levels.selectedToggleProperty().addListener((o, before, selected) -> {
            if (selected != null) skillHint.setText(((SoloDifficulty)selected.getUserData()).description());
        });
        start.setId("start-solo-match");
        start.setMaxWidth(Double.MAX_VALUE);
        start.disableProperty().bind(nickname.textProperty().isEmpty());
        error.setStyle("-fx-text-fill:#A23B58;");
        error.managedProperty().bind(error.visibleProperty());
        error.setVisible(false);
        nickname.textProperty().addListener((o, a, b) -> error.setVisible(false));

        VBox form = SoloLook.card(12, Theme.label("Your match", "pg-heading"),
                Theme.label("Player nickname", "pg-caption"), nameRow,
                Theme.label("Your colour", "pg-caption"), colorRow, settings,
                Theme.label("Gigi's skill", "pg-caption"), skillRow, skillHint, error, start);
        form.setMinWidth(400);
        HBox.setHgrow(form, Priority.ALWAYS);

        Label hello = SoloLook.wrap("Ready to play?", "pg-heading");
        hello.setAlignment(Pos.CENTER);
        Label advice = SoloLook.wrap("I'll roll the dice, choose my own moves and answer questions. You only control your pieces.", "pg-body");
        advice.setStyle("-fx-text-alignment: center;");
        VBox gigi = SoloLook.card(12, SoloLook.mascot(150, 230, false), hello, advice,
                Theme.chip("COMPUTER OPPONENT", "pg-chip-pink"));
        gigi.setAlignment(Pos.CENTER);
        gigi.setPrefWidth(260);
        gigi.setMaxWidth(290);

        HBox main = new HBox(18, form, gigi);
        main.setAlignment(Pos.CENTER);
        resume.setId("resume-solo-match");
        history.setId("solo-history-button");
        resume.setDisable(true);
        VBox savedText = new VBox(5, Theme.label("Saved solo match", "pg-heading"), savedInfo);
        HBox.setHgrow(savedText, Priority.ALWAYS);
        HBox actions = new HBox(12, savedText, resume, history);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.getStyleClass().add("pg-card");
        actions.setPadding(new Insets(16, 20, 16, 20));

        VBox content = new VBox(16, header, main, actions);
        root = SoloLook.screen(content);
    }

    private javafx.stage.Window rootWindow() {
        return root.getScene() == null ? null : root.getScene().getWindow();
    }

    private void refreshAvatar() {
        avatarButton.setGraphic(AvatarImages.portrait(avatar, 32, "#D89EBB"));
    }

    private static void keepSelection(ToggleGroup group) {
        group.selectedToggleProperty().addListener((o, old, next) -> {
            if (next == null && old != null) old.setSelected(true);
        });
    }

    public SoloMatch createMatch() {
        return SoloMatch.create(nickname.getText(), (PlayerColor) colours.getSelectedToggle().getUserData(),
                avatar, board.getValue(), (SoloDifficulty) levels.getSelectedToggle().getUserData());
    }

    /** Resume remains separate from the ordinary Continue Game button. */
    public void showSaved(SavedMatch saved) {
        resume.setDisable(saved == null);
        savedInfo.setText(saved == null ? "No saved solo match yet."
                : saved.match().human().name() + " vs Gigi · " + saved.match().board()
                  + " board · " + saved.match().skill());
    }

    public void showSaveWarning(String message) { savedInfo.setText(message); resume.setDisable(true); }
    public void showError(String text) { error.setText(text); error.setVisible(true); }
    public TurnTimerOption getTurnTimer() { return timer.getValue(); }
    public Parent getRoot() { return root; }
    public Button getStartButton() { return start; }
    public Button getResumeButton() { return resume; }
    public Button getHistoryButton() { return history; }
    public Button getBackButton() { return back; }
}
