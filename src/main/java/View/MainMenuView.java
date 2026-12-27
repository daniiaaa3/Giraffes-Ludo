package View;

import java.net.URL;
import java.util.function.Supplier;
import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.NumberBinding;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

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
    private final Button soloButton;
    private final Button reviewButton;
    private final Button continueButton;
    private final Button customBoardButton;
    private final Button challengeButton;
    private final Button tournamentButton;
    private final Button teamBattleButton;
    private final Button settingsButton;
    private final Button historyButton;
    private final Button questionsButton;
    private final Button howToPlayButton;
    private final Button learningLabButton;

    public MainMenuView() {
        // ---- branding -------------------------------------------------
        StackPane logo = logoMark();
        Label eyebrow = Theme.label("GIRAFFES GROUP PRESENTS", "pg-eyebrow");
        Label title = Theme.label("Giraffes Ludo", "pg-title");
        title.setStyle("-fx-font-size: 44px;");
        Label tagline = Theme.label("Roll the dice. Learn as you play.", "pg-heading");
        tagline.setStyle(
                "-fx-text-fill: -gt-menu-tagline;"
                + "-fx-font-size: 19px;");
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
        newGameButton.setMinWidth(0);
        soloButton = Theme.primary("Play Against Gigi");
        soloButton.setGraphic(AvatarImages.portrait(Model.GameSetup.PlayerAvatar.GIRAFFE, 28, "#D69CB9"));
        soloButton.setGraphicTextGap(8);
        soloButton.setId("play-gigi-button");
        soloButton.setMinWidth(0);
        soloButton.setPrefHeight(58);
        soloButton.setMaxWidth(Double.MAX_VALUE);
        soloButton.setWrapText(true);
        soloButton.setAlignment(Pos.CENTER);
        soloButton.setStyle("-fx-font-size:14px;");
        tooltip(soloButton, "Start or resume a solo match against Gigi");
        continueButton = tile("Continue Game", GameIcons.Kind.PLAY,
                "#2E8B63", "#DDF4E8");
        continueButton.setId("continue-game-button");
        setContinueAvailable(false, null);
        customBoardButton = tile(
                "Custom Board Studio",
                GameIcons.Kind.BLOCKS,
                "#61439B",
                "#EEE6FA");

        customBoardButton.setId("custom-board-button");

        tooltip(customBoardButton,
                "Create and edit your own Ludo boards");
        challengeButton = tile("Challenge Mode", GameIcons.Kind.TARGET,
                "#B4701A", "#FFF1D6");
        challengeButton.setId("challenge-mode-button");
        tournamentButton = tile("Tournament Mode", GameIcons.Kind.STAR,
                "#B4701A", "#FFF1D6");
        tournamentButton.setId("tournament-mode-button");
        tooltip(tournamentButton, "Compete across three or five matches");
        teamBattleButton = tile("Team Battle", GameIcons.Kind.FLAG,
                "#A8456F", "#FCE4EE");
        teamBattleButton.setId("team-battle-button");
        tooltip(teamBattleButton, "Play two versus two and help your teammate");
        historyButton = tile("Game History", GameIcons.Kind.CLOCK,
                "#61439B", "#EEE6FA");
        historyButton.setId("game-history-button");
        questionsButton = tile("Question Management", GameIcons.Kind.QUESTION,
                "#A8456F", "#FCE4EE");
        questionsButton.setId("question-management-button");
        settingsButton = gearButton();
        howToPlayButton = tile("How to Play", GameIcons.Kind.FLAG,
                "#2E8B63", "#DDF4E8");
        howToPlayButton.setId("how-to-play-button");
        learningLabButton = tile("Learning Lab", GameIcons.Kind.STAR,
                "#61439B", "#EEE6FA");
        learningLabButton.setId("learning-lab-button");
        tooltip(howToPlayButton, "Training Academy: interactive lessons on the rules");
        tooltip(learningLabButton, "Adaptive practice with Gigi and your learning progress");
        tooltip(newGameButton, "Set up players and start a new match");
        tooltip(challengeButton,
                "Play with one extra goal: capture, quiz, blocks and more");
        tooltip(historyButton, "Review completed games");
        tooltip(questionsButton, "Add, edit or remove quiz questions (admin)");

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(50);
            grid.getColumnConstraints().add(column);
        }
        // Eight destinations in four balanced rows.
        grid.add(challengeButton, 0, 0);
        grid.add(historyButton, 1, 0);
        grid.add(howToPlayButton, 0, 1);
        grid.add(learningLabButton, 1, 1);
        grid.add(tournamentButton, 0, 2);
        grid.add(teamBattleButton, 1, 2);
        grid.add(questionsButton, 0, 3);

        HBox playModes = new HBox(10, newGameButton, soloButton);
        HBox.setHgrow(newGameButton, Priority.ALWAYS);
        HBox.setHgrow(soloButton, Priority.ALWAYS);
        newGameButton.setPrefWidth(205);
        soloButton.setPrefWidth(205);
        reviewButton = tile("Match Replay & Strategy Lab", GameIcons.Kind.PLAY,
                "#A05277", "#FCE4EE");
        reviewButton.setId("match-review-button");
        tooltip(reviewButton, "Replay completed matches and compare tactical choices");
        grid.add(reviewButton, 1, 3);
        grid.setId("main-menu-navigation-grid");
        Button[] destinations = {challengeButton, historyButton, howToPlayButton, learningLabButton,
                tournamentButton, teamBattleButton, questionsButton, reviewButton};
        HBox boardActions = new HBox(
                10, continueButton, customBoardButton);

        HBox.setHgrow(
                continueButton, Priority.ALWAYS);

        HBox.setHgrow(
                customBoardButton, Priority.ALWAYS);

        continueButton.setPrefWidth(205);

        customBoardButton.setPrefWidth(205);

        VBox nav = new VBox(
                12, playModes, boardActions, grid);
        nav.setMaxWidth(430);
        nav.setFillWidth(true);

        VBox left = new VBox(20, brand, nav);
        left.setAlignment(Pos.CENTER_LEFT);
        left.setPadding(new Insets(24, 20, 24, 40));
        left.setMinWidth(440);
        left.setPrefWidth(500);
        left.setMaxWidth(500);

        // ---- illustration ---------------------------------------------
        Label previewLabel = Theme.label("MEET GIGI, YOUR GIRAFFE GUIDE", "pg-eyebrow");
        Label previewTitle = Theme.label("Choose your colours", "pg-heading");
        previewTitle.setStyle("-fx-font-size: 22px;");
        LudoBoardPreview preview = new LudoBoardPreview();
        StackPane boardShowcase = createMascotShowcase(preview);
        Label caption = Theme.label(
                "Pick your players and let the fun begin.", "pg-body");
        HBox legend = new HBox(12,
                legend("#49B77C", "GREEN"), legend("#F0C541", "YELLOW"),
                legend("#E85561", "RED"), legend("#4A90E2", "BLUE"));
        legend.setAlignment(Pos.CENTER);
        VBox showcase = new VBox(12, previewLabel, previewTitle, boardShowcase,
                caption, legend);
        showcase.setAlignment(Pos.CENTER);
        showcase.setPadding(new Insets(28, 30, 26, 30));
        showcase.getStyleClass().add("pg-card");
        showcase.setMaxSize(500, 560);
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

        root = new StackPane(scroll, settingsButton);
        StackPane.setAlignment(settingsButton, Pos.TOP_RIGHT);
        StackPane.setMargin(settingsButton, new Insets(14, 18, 0, 0));
        root.getStyleClass().addAll(
                "menu-root", "pg-bg", "theme-main-menu");
        root.setStyle("-fx-background-color: linear-gradient(from 0% 0% to 100% 100%,"
                + " #FFF0F7 0%, #F7EEFB 52%, #FFF7EC 100%);");

        // Use the space freed by the illustration to avoid adding a vertical
        // row at the minimum window size. Reuse the same button instances,
        // destinations, tooltips and handlers when switching layouts.
        java.util.function.BiConsumer<Number, Number> relayout = (was, width) -> {
            boolean tiny = root.getHeight() < 640;
            boolean compact = width.doubleValue() < COMPACT_WIDTH || tiny;
            right.setVisible(!compact);
            right.setManaged(!compact);
            int columns = compact ? 4 : 2;
            if (grid.getColumnConstraints().size() != columns) {
                grid.getColumnConstraints().clear();
                for (int i = 0; i < columns; i++) {
                    ColumnConstraints column = new ColumnConstraints();
                    column.setPercentWidth(100.0 / columns);
                    grid.getColumnConstraints().add(column);
                }
                for (int i = 0; i < destinations.length; i++) {
                    GridPane.setColumnIndex(destinations[i], i % columns);
                    GridPane.setRowIndex(destinations[i], i / columns);
                }
            }
            // The regular illustrated menu is unchanged at its usual size.
            left.setMinWidth(compact ? 0 : 440);
            left.setPrefWidth(compact ? 760 : 500);
            left.setMaxWidth(compact ? 760 : 500);
            left.setPadding(compact ? new Insets(12, 20, 12, 20) : new Insets(24, 20, 24, 40));
            left.setSpacing(compact ? 10 : 20);
            nav.setMaxWidth(compact ? 720 : 430);
            nav.setSpacing(compact ? 8 : 12);
            grid.setHgap(compact ? 8 : 12);
            grid.setVgap(compact ? 8 : 12);
            for (Button tile : destinations) {
                // In the four-column layout put the icon above the text,
                // so long labels remain readable without a third row.
                tile.setContentDisplay(compact ? ContentDisplay.TOP : ContentDisplay.LEFT);
                tile.setGraphicTextGap(compact ? 4 : 12);
                tile.setAlignment(compact ? Pos.CENTER : Pos.CENTER_LEFT);
                tile.setTextAlignment(compact ? TextAlignment.CENTER : TextAlignment.LEFT);
                tile.setPadding(compact ? new Insets(6, 8, 6, 8) : new Insets(10, 14, 10, 14));
                tile.setPrefHeight(compact ? 96 : 56);
            }
            boolean shortWindow = root.getHeight() < 760;
            description.setVisible(!shortWindow);
            description.setManaged(!shortWindow);
            logo.setVisible(!shortWindow);
            logo.setManaged(!shortWindow);
            chips.setVisible(!tiny);
            chips.setManaged(!tiny);
            tagline.setVisible(!tiny);
            tagline.setManaged(!tiny);
            brand.setSpacing(tiny ? 4 : 8);
        };
        root.widthProperty().addListener((o, was, width) ->
                relayout.accept(was, width));
        root.heightProperty().addListener((o, was, height) ->
                relayout.accept(was, root.getWidth()));
        animateEntrance(page);
    }

    /**
     * Equal-width side slots keep the existing board centered at every width.
     * The illustrations can shrink in narrow windows, but never overlap the board.
     */
    private StackPane createMascotShowcase(LudoBoardPreview preview) {
        double boardWidth = 245; // 225px canvas, 9px frame padding and 1px border.
        preview.setMinSize(boardWidth, boardWidth);
        preview.setPrefSize(boardWidth, boardWidth);
        preview.setMaxSize(boardWidth, boardWidth);

        StackPane leftSlot = new StackPane();
        StackPane rightSlot = new StackPane();
        for (StackPane slot : new StackPane[] {leftSlot, rightSlot}) {
            slot.setMinWidth(0);
            slot.setPrefWidth(108);
            slot.setMaxWidth(Double.MAX_VALUE);
            slot.setAlignment(Pos.BOTTOM_CENTER);
            HBox.setHgrow(slot, Priority.ALWAYS);
        }

        HBox lineup = new HBox(0, leftSlot, preview, rightSlot);
        lineup.setAlignment(Pos.CENTER);
        lineup.setMinWidth(boardWidth);
        lineup.setPrefWidth(460);
        lineup.setMaxWidth(Double.MAX_VALUE);

        // One packaged transparent image contains the two original mascot poses.
        // Missing artwork is harmless: the centered board still renders.
        URL resource = MainMenuView.class.getResource("/images/menu-mascots.png");
        if (resource != null) {
            try {
                Image sheet = new Image(resource.toExternalForm());
                if (!sheet.isError() && sheet.getWidth() > 1 && sheet.getHeight() > 1) {
                    Image poses = loadOptionalImage("/images/menu-mascot-poses.png");
                    addMascot(leftSlot, sheet, poses, 0, 120, 258, 100);
                    addMascot(rightSlot, sheet, poses, 1, 105, 170, 190);
                }
            } catch (RuntimeException imageUnavailable) {
                // Keep navigation and the game available even if a resource cannot load.
                leftSlot.getChildren().clear();
                rightSlot.getChildren().clear();
            }
        }
        StackPane showcase = new StackPane(lineup);
        showcase.setMinHeight(285);
        showcase.setPrefHeight(285);
        showcase.setMaxHeight(285);
        showcase.setMaxWidth(Double.MAX_VALUE);
        showcase.setMouseTransparent(true);
        return showcase;
    }

    /**
     * All poses use the same bottom-aligned stage. Animations change only the
     * illustrations; the board and the buttons never move or change behavior.
     */
    private void addMascot(StackPane slot, Image sheet, Image poses, int column,
                           double maxWidth, double maxHeight, int delay) {
        boolean giraffe = column == 0;
        Pose neutral = giraffe
                ? atlasPose(sheet, 1774, 887, 193, 1, 467, 878, false)
                : atlasPose(sheet, 1774, 887, 1048, 210, 504, 664, false);

        // The six reaction frames are in a separate transparent texture atlas.
        // If it is missing, the normal mascot and breathing animation still work.
        Pose blink = giraffe
                ? atlasPose(poses, 1536, 1024, 132, 2, 267, 499, false)
                : atlasPose(poses, 1536, 1024, 592, 573, 324, 437, false);
        Pose wave = giraffe
                ? atlasPose(poses, 1536, 1024, 615, 4, 269, 497, false) : null;
        Pose raise = giraffe
                ? atlasPose(poses, 1536, 1024, 1128, 2, 272, 498, false) : null;
        Pose guide = giraffe
                ? atlasPose(poses, 1536, 1024, 104, 519, 320, 493, true) : null;
        Pose cheer = !giraffe
                ? atlasPose(poses, 1536, 1024, 1097, 573, 321, 432, false) : null;

        NumberBinding width = Bindings.max(1,
                Bindings.min(maxWidth, slot.widthProperty().subtract(4)));
        NumberBinding height = Bindings.min(maxHeight, width.multiply(
                neutral.crop().getHeight() / neutral.crop().getWidth()));

        StackPane actor = new StackPane();
        actor.setAlignment(Pos.BOTTOM_CENTER);
        actor.setMinSize(0, 0);
        actor.setPrefWidth(0);
        actor.setMaxWidth(Double.MAX_VALUE);
        actor.prefHeightProperty().bind(height);
        actor.maxHeightProperty().bind(height);
        actor.visibleProperty().bind(slot.widthProperty().greaterThan(22));
        actor.setMouseTransparent(true);
        actor.setAccessibleText(giraffe ? "Gigi, the giraffe game mascot" : "Lion game mascot");
        StackPane.setAlignment(actor, Pos.BOTTOM_CENTER);
        StackPane.setMargin(actor, new Insets(0, 0, 12, 0));
        slot.getChildren().add(actor);

        SpritePlayer player = new SpritePlayer(actor, width, height, neutral);

        // Preserve the existing entrance and continuous, gentle idle motion.
        actor.setOpacity(0);
        FadeTransition fade = new FadeTransition(Motion.ms(390), actor);
        fade.setToValue(1);
        TranslateTransition rise = new TranslateTransition(Motion.ms(390), actor);
        rise.setFromY(13);
        rise.setToY(0);
        ParallelTransition intro = new ParallelTransition(fade, rise);
        intro.setDelay(Motion.ms(delay));

        double lift = giraffe ? 3.0 : 2.5;
        Timeline idle = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(actor.translateYProperty(), 0),
                        new KeyValue(actor.scaleXProperty(), 1),
                        new KeyValue(actor.scaleYProperty(), 1)),
                new KeyFrame(Motion.ms(giraffe ? 1800 : 1500),
                        new KeyValue(actor.translateYProperty(), -lift, Interpolator.EASE_BOTH),
                        new KeyValue(actor.scaleXProperty(), 1.008, Interpolator.EASE_BOTH),
                        new KeyValue(actor.scaleYProperty(), 1.018, Interpolator.EASE_BOTH)));
        idle.setAutoReverse(true);
        idle.setCycleCount(Animation.INDEFINITE);

        // Read the hovered button rather than replacing any existing mouse handlers.
        // The reaction is held while hovered and returns to normal on mouse exit.
        Supplier<Pose> reaction = () -> {
            if (giraffe) {
                if (newGameButton.isHover() && raise != null) return raise;
                if (howToPlayButton.isHover() && guide != null) return guide;
            } else if (learningLabButton.isHover() && cheer != null) {
                return cheer;
            }
            return neutral;
        };

        Runnable updateReaction = () ->
                player.show(reaction.get(), !ReducedMotion.isEnabled(actor));
        PauseTransition greeting = new PauseTransition(Motion.ms(850));
        greeting.setOnFinished(e -> updateReaction.run());

        // A blink is an actual closed-eyes frame, not a squash of the whole image.
        // Skip it while greeting or reacting to a menu button.
        double blinkTime = giraffe ? 4600 : 5900;
        Timeline blinking = new Timeline(
                new KeyFrame(Motion.ms(blinkTime), e -> {
                    if (blink != null && player.active() == neutral
                            && reaction.get() == neutral) {
                        player.show(blink, false);
                    }
                }),
                new KeyFrame(Motion.ms(blinkTime + 135), e -> {
                    if (player.active() == blink) player.show(reaction.get(), false);
                }));
        blinking.setCycleCount(Animation.INDEFINITE);

        ChangeListener<Boolean> hoverChanged = (observable, before, after) -> {
            if (actor.getScene() != null
                    && !ReducedMotion.isEnabled(actor)
                    && intro.getStatus() != Animation.Status.RUNNING) {
                greeting.stop();
                updateReaction.run();
            }
        };
        if (giraffe) {
            newGameButton.hoverProperty().addListener(hoverChanged);
            howToPlayButton.hoverProperty().addListener(hoverChanged);
        } else {
            learningLabButton.hoverProperty().addListener(hoverChanged);
        }

        intro.setOnFinished(event -> {
            if (actor.getScene() == null || ReducedMotion.isEnabled(actor)) {
                return;
            }
            idle.playFromStart();
            if (wave != null && reaction.get() == neutral) {
                player.show(wave, true);
                greeting.playFromStart();
            } else {
                updateReaction.run();
            }
            if (blink != null) blinking.playFromStart();
        });

        // Stop idle, greeting and blink motion in reduced-motion mode
        // and whenever the mascot leaves the scene.
        ReducedMotion.observe(actor, reduced -> {
            intro.stop();
            idle.stop();
            blinking.stop();
            greeting.stop();
            player.show(neutral, false);
            player.stopBlend();
            actor.setTranslateY(0);
            actor.setScaleX(1);
            actor.setScaleY(1);
            actor.setOpacity(1);

            if (actor.getScene() != null && !reduced) {
                actor.setOpacity(0);
                intro.playFromStart();
            }
        });
    }

    private static Image loadOptionalImage(String path) {
        try {
            URL url = MainMenuView.class.getResource(path);
            if (url == null) return null;
            Image image = new Image(url.toExternalForm());
            return image.isError() || image.getWidth() < 2 || image.getHeight() < 2
                    ? null : image;
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    /** One frame of the packaged mascot artwork, without allocating extra images. */
    private record Pose(Image image, Rectangle2D crop, boolean guide) { }

    private static Pose atlasPose(Image image, double atlasWidth, double atlasHeight,
                                  double x, double y, double w, double h, boolean guide) {
        if (image == null) return null;
        double sx = image.getWidth() / atlasWidth, sy = image.getHeight() / atlasHeight;
        return new Pose(image, new Rectangle2D(x * sx, y * sy, w * sx, h * sy), guide);
    }

    /**
     * Two image layers create a short transition between poses. Blink frames
     * are switched instantly to avoid ghost eyes. The actor itself stays in
     * its existing bottom-aligned slot.
     */
    private static final class SpritePlayer {
        private final ImageView front = new ImageView();
        private final ImageView back = new ImageView();
        private final NumberBinding width;
        private final Timeline blend;
        private Pose active;

        SpritePlayer(StackPane actor, NumberBinding width, NumberBinding height, Pose initial) {
            this.width = width;
            for (ImageView frame : new ImageView[] {back, front}) {
                frame.setPreserveRatio(true);
                frame.setSmooth(true);
                frame.setMouseTransparent(true);
                frame.fitHeightProperty().bind(height);
            }
            actor.getChildren().addAll(back, front);
            apply(front, initial);
            apply(back, initial);
            front.setOpacity(1);
            back.setOpacity(0);
            active = initial;
            blend = new Timeline(
                    new KeyFrame(Duration.ZERO,
                            new KeyValue(front.opacityProperty(), 0),
                            new KeyValue(back.opacityProperty(), 1)),
                    new KeyFrame(Motion.ms(115),
                            new KeyValue(front.opacityProperty(), 1, Interpolator.EASE_BOTH),
                            new KeyValue(back.opacityProperty(), 0, Interpolator.EASE_BOTH)));
        }

        Pose active() { return active; }

        void show(Pose pose, boolean animate) {
            if (pose == null || pose == active) return;
            stopBlend();
            if (animate) apply(back, active);
            apply(front, pose);
            active = pose;
            if (animate) {
                front.setOpacity(0);
                back.setOpacity(1);
                blend.playFromStart();
            }
        }

        void stopBlend() {
            blend.stop();
            front.setOpacity(1);
            back.setOpacity(0);
        }

        private void apply(ImageView frame, Pose pose) {
            frame.setImage(pose.image());
            frame.setViewport(pose.crop());
            frame.fitWidthProperty().unbind();
            // The presenting arm needs a little more room. Anchor that frame
            // against the board-side edge, borrowing space from outer padding
            // rather than covering or shifting the board.
            if (pose.guide()) {
                frame.fitWidthProperty().bind(width.multiply(1.14));
                StackPane.setAlignment(frame, Pos.BOTTOM_RIGHT);
                StackPane.setMargin(frame, new Insets(0, 2, 0, 0));
            } else {
                frame.fitWidthProperty().bind(width);
                StackPane.setAlignment(frame, Pos.BOTTOM_CENTER);
                StackPane.setMargin(frame, Insets.EMPTY);
            }
        }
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
        button.setPrefHeight(58);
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
        button.setPrefHeight(56);
        button.setMinWidth(0);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setStyle(
                "-fx-text-fill: -gt-menu-tile;"
                + "-fx-font-size: 14px;"
                + "-fx-font-weight: bold;");
        Theme.lift(button, 1.02);
        return button;
    }

    /**
     * The Settings entry: a small round gear in the top-right corner. The gear
     * is drawn with JavaFX shapes, turns a little on hover and keeps a 44 px
     * click target and normal keyboard focus.
     */
    private Button gearButton() {
        Node gear = GameIcons.create(GameIcons.Kind.GEAR, 24, Color.web("#8A4B7A"));
        Circle disc = new Circle(20, Color.web("#FFFFFF", 0.85));
        disc.setStroke(Color.web("#EBC9DD"));
        disc.setStrokeWidth(1.5);
        StackPane face = new StackPane(disc, gear);
        Button button = new Button();
        button.setId("settings-button");
        button.getStyleClass().add("pg-gear");
        button.setGraphic(face);
        button.setPrefSize(44, 44);
        button.setMinSize(44, 44);
        button.setMaxSize(44, 44);
        button.setPadding(Insets.EMPTY);
        button.setStyle("-fx-background-color: transparent; -fx-cursor: hand;"
                + " -fx-background-radius: 22; -fx-focus-color: #C9A0DC;"
                + " -fx-faint-focus-color: transparent;");
        button.setAccessibleText("Settings");
        button.setAccessibleHelp("Sound, volume, animation speed and turn timer");
        button.setTooltip(new Tooltip("Settings"));
        javafx.animation.RotateTransition turn = new javafx.animation.RotateTransition(
                javafx.util.Duration.millis(420), gear);
        ReducedMotion.observe(button, reduced -> {
            if (reduced || button.getScene() == null) {
                turn.stop();
                gear.setRotate(0);
                face.setScaleX(1);
                face.setScaleY(1);
            }
        });

        button.hoverProperty().addListener((o, was, hover) -> {
            turn.stop();
            disc.setFill(Color.web(hover ? "#FCE4EE" : "#FFFFFF", hover ? 1.0 : 0.85));

            if (ReducedMotion.isEnabled(button)) {
                gear.setRotate(0);
                face.setScaleX(1);
                face.setScaleY(1);
                return;
            }

            turn.setToAngle(hover ? 60 : 0);
            turn.setDuration(Motion.ms(420));
            turn.play();
            face.setScaleX(hover ? 1.08 : 1.0);
            face.setScaleY(hover ? 1.08 : 1.0);
        });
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
        ReducedMotion.playDecorative(
                content,
                new ParallelTransition(fade, slide));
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
    public Button getSoloButton() { return soloButton; }
    public Button getReviewButton() { return reviewButton; }
    public Button getContinueButton() { return continueButton; }
    public Button getChallengeButton() { return challengeButton; }
    public Button getTournamentButton() { return tournamentButton; }
    public Button getTeamBattleButton() { return teamBattleButton; }
    public Button getSettingsButton() { return settingsButton; }
    public Button getHistoryButton() { return historyButton; }
    public Button getQuestionsButton() { return questionsButton; }
    public Button getHowToPlayButton() { return howToPlayButton; }
    public Button getLearningLabButton() { return learningLabButton; }
    public Button getCustomBoardButton() {

        return customBoardButton;
    }
}
