package View;

import java.net.URL;
import java.util.function.Supplier;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.NumberBinding;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Priority;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * Light, centered main menu matching Giraffes Ludo's other screens.
 * No navigation or gameplay behavior is changed.
 */
public class MainMenuView {

    private final StackPane root;
    private final Button newGameButton;
    private final Button historyButton;
    private final Button questionsButton;
    private final Button howToPlayButton;
    private final Button learningLabButton;

    public MainMenuView() {
        // Left panel: keep the full introduction and all actions visually centered.
        Label eyebrow = centeredLabel("GIRAFFES GROUP PRESENTS", 12, "#A66C87", true);
        Label title = centeredLabel("GIRAFFES LUDO", 39, "#512B45", true);
        Label tagline = centeredLabel("Roll the dice. Learn as you play.", 21, "#A05277", true);
        Label description = centeredLabel(
                "Race your friends, answer quiz challenges,\nand be the first to reach home.",
                14, "#806B79", false);
        description.setWrapText(true);
        description.setMaxWidth(390);
        description.setLineSpacing(4);

        HBox features = new HBox(8,
                feature("2–4 PLAYERS"), feature("3 LEVELS"), feature("QUIZ CHALLENGES"));
        features.setAlignment(Pos.CENTER);

        newGameButton = createButton("New Game", true);
        historyButton = createButton("Game History", false);
        questionsButton = createButton("Question Management", false);
        howToPlayButton = createButton("How to Play", false);
        learningLabButton = createButton("Learning Lab", false);

        HBox learnActions = new HBox(9, howToPlayButton, learningLabButton);
        javafx.scene.layout.HBox.setHgrow(howToPlayButton, javafx.scene.layout.Priority.ALWAYS);
        javafx.scene.layout.HBox.setHgrow(learningLabButton, javafx.scene.layout.Priority.ALWAYS);
        howToPlayButton.setPrefWidth(180); learningLabButton.setPrefWidth(180);
        VBox actions = new VBox(9, newGameButton, learnActions, historyButton, questionsButton);
        actions.setAlignment(Pos.CENTER);
        actions.setFillWidth(true);
        actions.setMaxWidth(375);

        VBox left = new VBox(17, eyebrow, title, tagline, description, features, actions);
        left.setAlignment(Pos.CENTER);
        left.setPadding(new Insets(34, 35, 34, 35));
        left.setPrefWidth(520);
        left.setMinWidth(440);
        left.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 26 0 0 26;");

        // Preserve the actual preview; the safari mascots frame it without covering it.
        Label previewLabel = centeredLabel("MEET GIGI, YOUR GIRAFFE GUIDE", 12, "#A66C87", true);
        Label previewTitle = centeredLabel("Choose your colors", 23, "#512B45", true);

        LudoBoardPreview preview = new LudoBoardPreview();
        StackPane boardShowcase = createMascotShowcase(preview);

        Label caption = centeredLabel("Pick your players and let the fun begin.", 13, "#897482", false);
        HBox legend = new HBox(12,
                legend("#49B77C", "GREEN"),
                legend("#F0C541", "YELLOW"),
                legend("#E85561", "RED"),
                legend("#4A90E2", "BLUE"));
        legend.setAlignment(Pos.CENTER);

        VBox previewContent = new VBox(13, previewLabel, previewTitle, boardShowcase, caption, legend);
        previewContent.setAlignment(Pos.CENTER);
        previewContent.setFillWidth(true);
        previewContent.setMaxWidth(460);

        // Keep the preview centered independently of the left-side menu.
        StackPane right = new StackPane(previewContent);
        right.setAlignment(Pos.CENTER);
        right.setPadding(new Insets(20));
        right.setPrefWidth(500);
        right.setMinWidth(350);
        right.setStyle("-fx-background-color: #FFF9FB; -fx-background-radius: 0 26 26 0;");

        HBox menu = new HBox(0, left, right);
        menu.setAlignment(Pos.CENTER);
        menu.setMaxSize(1020, 620);
        menu.setStyle("-fx-background-color: #FFFFFF; -fx-background-radius: 26;"
                + " -fx-border-color: #F3E3EA; -fx-border-radius: 26;"
                + " -fx-effect: dropshadow(gaussian, rgba(101,50,76,0.12), 26, 0.14, 0, 8);");

        root = new StackPane(menu);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(26));
        root.getStyleClass().add("menu-root");
        root.setStyle("-fx-background-color: #FDF3F8;");
        animateEntrance(menu);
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

        Runnable updateReaction = () -> player.show(reaction.get(), true);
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
            if (actor.getScene() != null && intro.getStatus() != Animation.Status.RUNNING) {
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
            if (actor.getScene() == null) return;
            idle.playFromStart();
            if (wave != null && reaction.get() == neutral) {
                player.show(wave, true);
                greeting.playFromStart();
            } else {
                updateReaction.run();
            }
            if (blink != null) blinking.playFromStart();
        });

        // Cancel every repeating/delayed animation when leaving the main menu.
        // A new menu instance can then start fresh with no old running timers.
        actor.sceneProperty().addListener((observable, oldScene, newScene) -> {
            intro.stop();
            idle.stop();
            blinking.stop();
            greeting.stop();
            player.show(neutral, false);
            player.stopBlend();
            actor.setTranslateY(0);
            actor.setScaleX(1);
            actor.setScaleY(1);
            actor.setOpacity(0);
            if (newScene != null) intro.playFromStart();
        });
        if (actor.getScene() != null) intro.playFromStart();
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

    private Label centeredLabel(String text, int fontSize, String color, boolean bold) {
        Label label = new Label(text);
        label.setTextAlignment(TextAlignment.CENTER);
        label.setAlignment(Pos.CENTER);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-text-fill: " + color + "; -fx-font-size: " + fontSize
                + "px;" + (bold ? " -fx-font-weight: bold;" : ""));
        return label;
    }

    private Label feature(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-text-fill: #92536F; -fx-font-size: 10px; -fx-font-weight: bold;"
                + " -fx-padding: 8 11; -fx-background-color: #FCEAF1;"
                + " -fx-background-radius: 20; -fx-border-color: #F3D6E2;"
                + " -fx-border-radius: 20;");
        return label;
    }

    private HBox legend(String color, String name) {
        Label dot = new Label("●");
        dot.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 15px;");
        Label text = new Label(name);
        text.setStyle("-fx-text-fill: #876F7E; -fx-font-size: 10px; -fx-font-weight: bold;");
        HBox item = new HBox(4, dot, text);
        item.setAlignment(Pos.CENTER);
        return item;
    }

    private Button createButton(String text, boolean primary) {
        Button button = new Button(text);
        button.setPrefHeight(primary ? 59 : 50);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setAlignment(Pos.CENTER);

        // Moderately rounded corners (not pill-shaped) with a refined hover state.
        final String normal = buttonStyle(primary, false);
        final String hovered = buttonStyle(primary, true);
        button.setStyle(normal);
        button.setOnMouseEntered(e -> {
            button.setStyle(hovered);
            hover(button, 1.018);
        });
        button.setOnMouseExited(e -> {
            button.setStyle(normal);
            hover(button, 1.0);
        });
        return button;
    }

    private String buttonStyle(boolean primary, boolean hovered) {
        if (primary) {
            return "-fx-background-color: linear-gradient(to bottom, "
                    + (hovered ? "#FFD1E2, #EB91B5" : "#FBC1D7, #E995B7") + ");"
                    + " -fx-border-color: #C96491; -fx-border-width: 1.5;"
                    + " -fx-border-radius: 14; -fx-background-radius: 14;"
                    + " -fx-text-fill: #4E2340; -fx-font-weight: bold; -fx-font-size: 15px;"
                    + " -fx-effect: dropshadow(gaussian, rgba(177,67,115,0.27), 14, 0.16, 0, 5);"
                    + " -fx-cursor: hand;";
        }
        return "-fx-background-color: " + (hovered ? "#FFF0F6" : "#FFFFFF") + ";"
                + " -fx-border-color: " + (hovered ? "#DDA1BB" : "#E7C5D5") + ";"
                + " -fx-border-width: 1.3; -fx-border-radius: 12; -fx-background-radius: 12;"
                + " -fx-text-fill: #5E334A; -fx-font-weight: bold; -fx-font-size: 14px;"
                + " -fx-effect: dropshadow(gaussian, rgba(133,68,97,0.11), 10, 0.10, 0, 3);"
                + " -fx-cursor: hand;";
    }

    private void hover(Button button, double scale) {
        ScaleTransition transition = new ScaleTransition(Duration.millis(145), button);
        transition.setToX(scale);
        transition.setToY(scale);
        transition.play();
    }

    private void animateEntrance(HBox menu) {
        FadeTransition fade = new FadeTransition(Duration.millis(370), menu);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Duration.millis(370), menu);
        slide.setFromY(10);
        slide.setToY(0);
        new ParallelTransition(fade, slide).play();
    }

    public Parent getRoot() { return root; }
    public Button getNewGameButton() { return newGameButton; }
    public Button getHistoryButton() { return historyButton; }
    public Button getQuestionsButton() { return questionsButton; }
    public Button getHowToPlayButton() { return howToPlayButton; }
    public Button getLearningLabButton() { return learningLabButton; }
}
