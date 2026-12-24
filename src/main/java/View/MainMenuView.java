package View;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.TextAlignment;

/**
 * The main menu: Giraffes Ludo branding, a clearly grouped set of
 * destinations (play, continue, challenges, history, questions, settings)
 * and a board illustration. On narrow windows the illustration is hidden and
 * the page scrolls instead of clipping.
 *
 * MVC Component: View. Navigation and button behaviour are unchanged.
 */
public class MainMenuView {

    /** Width below which the illustration is dropped to give the menu room. */
    private static final double COMPACT_WIDTH = 980;

    private final StackPane root;
    private final Button newGameButton;
    private final Button continueButton;
    private final Button challengeButton;
    private final Button settingsButton;
    private final Button historyButton;
    private final Button questionsButton;

    public MainMenuView() {
        // ---- branding -------------------------------------------------
        StackPane logo = logoMark();
        Label eyebrow = Theme.label("GIRAFFES GROUP PRESENTS", "pg-eyebrow");
        Label title = Theme.label("Giraffes Ludo", "pg-title");
        title.setStyle("-fx-font-size: 44px;");
        Label tagline = Theme.label("Roll the dice. Learn as you play.", "pg-heading");
        tagline.setStyle("-fx-text-fill: #A05277; -fx-font-size: 19px;");
        Label description = Theme.label(
                "Race your friends, answer quiz questions and be the first "
                        + "to bring every piece home.", "pg-body");
        description.setWrapText(true);
        description.setMaxWidth(420);
        description.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        HBox chips = new HBox(8,
                Theme.chip("2-4 PLAYERS", "pg-chip-pink"),
                Theme.chip("3 LEVELS", "pg-chip-lilac"),
                Theme.chip("7 CHALLENGES", "pg-chip-cream"));
        chips.setAlignment(Pos.CENTER_LEFT);
        VBox brand = new VBox(8, logo, eyebrow, title, tagline, description, chips);
        brand.setAlignment(Pos.TOP_LEFT);
        VBox.setMargin(logo, new Insets(0, 0, 6, 0));
        VBox.setMargin(chips, new Insets(4, 0, 0, 0));

        // ---- navigation -----------------------------------------------
        newGameButton = hero("New Game", GameIcons.Kind.DICE);
        newGameButton.setId("new-game-button");
        continueButton = tile("Continue Game", GameIcons.Kind.PLAY,
                "#2E8B63", "#DDF4E8");
        continueButton.setId("continue-game-button");
        setContinueAvailable(false, null);
        challengeButton = tile("Challenge Mode", GameIcons.Kind.TARGET,
                "#B4701A", "#FFF1D6");
        challengeButton.setId("challenge-mode-button");
        historyButton = tile("Game History", GameIcons.Kind.CLOCK,
                "#61439B", "#EEE6FA");
        historyButton.setId("game-history-button");
        questionsButton = tile("Question Management", GameIcons.Kind.QUESTION,
                "#A8456F", "#FCE4EE");
        questionsButton.setId("question-management-button");
        settingsButton = tile("Settings", GameIcons.Kind.GEAR,
                "#556379", "#E6ECF4");
        settingsButton.setId("settings-button");
        tooltip(newGameButton, "Set up players and start a new match");
        tooltip(challengeButton,
                "Play with one extra goal: capture, quiz, blocks and more");
        tooltip(historyButton, "Review completed games");
        tooltip(questionsButton, "Add, edit or remove quiz questions (admin)");
        tooltip(settingsButton, "Sound, volume and animation speed");

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            grid.getColumnConstraints().add(column);
        }
        grid.add(challengeButton, 0, 0);
        grid.add(historyButton, 1, 0);
        grid.add(questionsButton, 0, 1);
        grid.add(settingsButton, 1, 1);

        VBox nav = new VBox(12, newGameButton, continueButton, grid);
        nav.setMaxWidth(430);
        nav.setFillWidth(true);

        VBox left = new VBox(26, brand, nav);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setPadding(new Insets(36, 20, 36, 40));
        left.setMinWidth(440);
        left.setPrefWidth(500);
        left.setMaxWidth(500);

        // ---- illustration ---------------------------------------------
        Label previewLabel = Theme.label("READY FOR YOUR NEXT MATCH?", "pg-eyebrow");
        Label previewTitle = Theme.label("Choose your colours", "pg-heading");
        previewTitle.setStyle("-fx-font-size: 22px;");
        LudoBoardPreview preview = new LudoBoardPreview();
        preview.setMinWidth(0);
        preview.setMaxWidth(320);
        Label caption = Theme.label(
                "Pick your players and let the fun begin.", "pg-body");
        HBox legend = new HBox(12,
                legend("#49B77C", "GREEN"), legend("#F0C541", "YELLOW"),
                legend("#E85561", "RED"), legend("#4A90E2", "BLUE"));
        legend.setAlignment(Pos.CENTER);
        VBox showcase = new VBox(12, previewLabel, previewTitle, preview,
                caption, legend);
        showcase.setAlignment(Pos.CENTER);
        showcase.setPadding(new Insets(28, 30, 26, 30));
        showcase.getStyleClass().add("pg-card");
        showcase.setMaxSize(400, 560);
        showcase.setMinWidth(360);
        StackPane right = new StackPane(showcase);
        right.setPadding(new Insets(24, 40, 24, 10));
        right.setMinWidth(430);

        HBox page = new HBox(left, right);
        page.setAlignment(Pos.CENTER);
        page.setMaxWidth(1060);

        ScrollPane scroll = new ScrollPane(centered(page));
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");

        root = new StackPane(scroll);
        root.getStyleClass().addAll("menu-root", "pg-bg");
        root.setStyle("-fx-background-color: linear-gradient(from 0% 0% to 100% 100%,"
                + " #FFF0F7 0%, #F7EEFB 52%, #FFF7EC 100%);");

        // Compact windows: drop the illustration instead of clipping the menu.
        java.util.function.BiConsumer<Number, Number> relayout = (was, width) -> {
            boolean compact = width.doubleValue() < COMPACT_WIDTH;
            right.setVisible(!compact);
            right.setManaged(!compact);
            // Short windows: keep the whole menu on screen without scrolling.
            boolean shortWindow = root.getHeight() < 680;
            description.setVisible(!shortWindow);
            description.setManaged(!shortWindow);
            logo.setVisible(!shortWindow);
            logo.setManaged(!shortWindow);
        };
        root.widthProperty().addListener((o, was, width) ->
                relayout.accept(was, width));
        root.heightProperty().addListener((o, was, height) ->
                relayout.accept(was, root.getWidth()));
        animateEntrance(page);
    }

    private static Node centered(Node content) {
        StackPane holder = new StackPane(content);
        holder.setAlignment(Pos.CENTER);
        holder.setPadding(new Insets(10));
        return holder;
    }

    /** The brand mark: a rounded plum square with giraffe-spot circles. */
    private StackPane logoMark() {
        Rectangle plate = new Rectangle(64, 64);
        plate.setArcWidth(22);
        plate.setArcHeight(22);
        plate.setFill(javafx.scene.paint.LinearGradient.valueOf(
                "from 0% 0% to 100% 100%, #F6B8D2, #A98BE0"));
        Circle spotA = new Circle(18, Color.web("#FFFFFF", 0.35));
        spotA.setTranslateX(-9);
        spotA.setTranslateY(-8);
        Circle spotB = new Circle(11, Color.web("#FFFFFF", 0.28));
        spotB.setTranslateX(15);
        spotB.setTranslateY(14);
        Node dice = GameIcons.create(GameIcons.Kind.DICE, 34, Color.web("#4B2542"));
        StackPane mark = new StackPane(plate, spotA, spotB, dice);
        mark.setMaxSize(64, 64);
        mark.setMinSize(64, 64);
        mark.setStyle("-fx-effect: dropshadow(gaussian, rgba(126,76,160,0.32), 16, 0.18, 0, 6);");
        return mark;
    }

    /** The prominent primary action. */
    private Button hero(String text, GameIcons.Kind icon) {
        Button button = Theme.primary(text);
        button.setGraphic(GameIcons.create(icon, 30, Color.web("#4A1F3B")));
        button.setContentDisplay(ContentDisplay.LEFT);
        button.setGraphicTextGap(14);
        button.setAlignment(Pos.CENTER);
        button.setPrefHeight(64);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setStyle("-fx-font-size: 18px;");
        return button;
    }

    /** A navigation tile: coloured icon badge and a title. */
    private Button tile(String text, GameIcons.Kind icon, String ink, String badgeColour) {
        Button button = new Button(text);
        button.getStyleClass().add("pg-tile");
        Circle badge = new Circle(21, Color.web(badgeColour));
        Node art = GameIcons.create(icon, 24, Color.web(ink));
        button.setGraphic(new StackPane(badge, art));
        button.setContentDisplay(ContentDisplay.LEFT);
        button.setGraphicTextGap(12);
        button.setAlignment(Pos.CENTER_LEFT);
        button.setWrapText(true);
        button.setTextAlignment(TextAlignment.LEFT);
        button.setPadding(new Insets(10, 14, 10, 14));
        button.setPrefHeight(64);
        button.setMinWidth(0);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setStyle("-fx-text-fill: #4B2542; -fx-font-size: 14px;"
                + " -fx-font-weight: bold;");
        Theme.lift(button, 1.02);
        return button;
    }

    private static void tooltip(Button button, String text) {
        button.setTooltip(new Tooltip(text));
    }

    private HBox legend(String color, String name) {
        Label dot = new Label("\u25CF");
        dot.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 15px;");
        Label text = Theme.label(name, "pg-caption");
        text.setStyle("-fx-font-weight: bold;");
        HBox item = new HBox(4, dot, text);
        item.setAlignment(Pos.CENTER);
        return item;
    }

    private void animateEntrance(Node content) {
        FadeTransition fade = new FadeTransition(Motion.ms(420), content);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Motion.ms(420), content);
        slide.setFromY(12);
        slide.setToY(0);
        new ParallelTransition(fade, slide).play();
    }

    /**
     * Enables Continue Game only when a saved game exists.
     *
     * @param available true if a save file is present
     * @param summary short description shown as a tooltip, or null
     */
    public final void setContinueAvailable(boolean available, String summary) {
        continueButton.setDisable(!available);
        continueButton.setTooltip(new Tooltip(available
                ? (summary == null ? "Resume your saved game" : summary)
                : "No saved game yet. Use Save Game during a match."));
    }

    public Parent getRoot() { return root; }
    public Button getNewGameButton() { return newGameButton; }
    public Button getContinueButton() { return continueButton; }
    public Button getChallengeButton() { return challengeButton; }
    public Button getSettingsButton() { return settingsButton; }
    public Button getHistoryButton() { return historyButton; }
    public Button getQuestionsButton() { return questionsButton; }
}
