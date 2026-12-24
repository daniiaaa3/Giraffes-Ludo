package View;

import java.net.URL;
import java.time.Duration;
import java.util.List;

import Model.GameResult;
import Model.GameSetup.PlayerEntry;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * The final results screen: finishing order, elapsed game time and
 * selected difficulty (FR-8.4). It only displays a {@link GameResult};
 * the caller decides when to show it and what the button does.
 *
 * MVC Component: View
 * SRS Requirements: FR-8.4
 * Iteration: 3
 */
public class GameResultsView {

    private final StackPane root = new StackPane();
    private final Button mainMenuButton = new Button("Main Menu");

    /**
     * @param result the results of a completed game
     * @throws IllegalArgumentException if result is null
     */
    public GameResultsView(GameResult result) {

        if (result == null) {
            throw new IllegalArgumentException("Result cannot be null.");
        }

        Label title = new Label("Game Over");
        title.getStyleClass().add("menu-title");

        Label details = new Label("Difficulty: "
                + displayName(result.difficulty().name())
                + "    Game time: " + formatDuration(result.duration()));
        details.setId("result-details");
        details.getStyleClass().add("menu-subtitle");

        VBox rows = new VBox(10);
        rows.setId("result-ranking");
        rows.setAlignment(Pos.CENTER_LEFT);
        rows.setMaxWidth(Double.MAX_VALUE);
        List<PlayerEntry> ranking = result.ranking();
        for (int i = 0; i < ranking.size(); i++) {
            rows.getChildren().add(row(i + 1, ranking.get(i)));
        }

        mainMenuButton.getStyleClass().add("primary-button");
        mainMenuButton.setPrefWidth(230);
        mainMenuButton.setMinHeight(44);
        UiEffects.interactive(mainMenuButton);

        // Keep the illustration next to the ranking so four players and
        // the return button fit on the same screen.
        StackPane celebration = victoryMascot();
        HBox content = new HBox(22);
        content.setAlignment(Pos.CENTER);
        if (celebration != null) {
            content.getChildren().add(celebration);
        }
        content.getChildren().add(rows);
        HBox.setHgrow(rows, Priority.ALWAYS);

        Label congratulations = new Label("Congratulations from Gigi!");
        congratulations.setStyle("-fx-font-size:18px;-fx-font-weight:bold;"
                + "-fx-text-fill:#A54876;");

        VBox card = new VBox(14, title, details, congratulations, content, mainMenuButton);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(26));
        card.setMaxSize(750, VBox.USE_PREF_SIZE);
        card.getStyleClass().add("menu-card");
        card.setStyle("-fx-padding:26;");

        root.setPadding(new Insets(18));
        root.getChildren().add(card);
        root.getStyleClass().add("menu-root");
    }

    private HBox row(int position, PlayerEntry player) {
        StackPane avatar = AvatarImages.portrait(player.avatar(), position == 1 ? 50 : 42,
                PlayerPalette.hex(player.color()));

        Label text = new Label(ordinal(position) + "  " + player.name()
                + "  (" + PlayerPalette.displayName(player.color()) + ")");
        text.getStyleClass().add("player-title");
        text.setWrapText(true);
        text.setMinWidth(0);
        text.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox row = new HBox(12, avatar, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMaxWidth(Double.MAX_VALUE);
        row.setPadding(new Insets(7, 13, 7, 13));
        if (position == 1) {
            row.setStyle("-fx-background-color:#FFF5DF;-fx-background-radius:14;"
                    + "-fx-border-color:#E8C77A;-fx-border-radius:14;");
        } else {
            row.setStyle("-fx-background-color:#FFF9FC;-fx-background-radius:12;"
                    + "-fx-border-color:#EFDFE7;-fx-border-radius:12;");
        }
        return row;
    }

    /** The same giraffe, in a trophy pose, with one short victory animation. */
    private StackPane victoryMascot() {
        Image image = mascotImage("/images/victory-giraffe.png");
        ImageView giraffe = new ImageView();
        if (image != null) {
            giraffe.setImage(image);
        } else {
            // A missing optional image must never stop results from opening.
            image = mascotImage("/images/menu-mascots.png");
            if (image == null) {
                return null;
            }
            giraffe.setImage(image);
            double sx = image.getWidth() / 1774.0;
            double sy = image.getHeight() / 887.0;
            giraffe.setViewport(new Rectangle2D(193*sx, sy, 467*sx, 878*sy));
        }
        giraffe.setPreserveRatio(true);
        giraffe.setSmooth(true);
        giraffe.setFitWidth(175);
        giraffe.setFitHeight(224);
        giraffe.setAccessibleText("Gigi celebrating the winner");
        giraffe.setMouseTransparent(true);

        StackPane stage = new StackPane(giraffe);
        stage.setMinSize(185, 240);
        stage.setPrefSize(185, 240);
        stage.setMaxSize(185, 240);

        Timeline victory = new Timeline(
                new KeyFrame(javafx.util.Duration.ZERO,
                        new KeyValue(giraffe.opacityProperty(), .35),
                        new KeyValue(giraffe.translateYProperty(), 8),
                        new KeyValue(giraffe.scaleXProperty(), .95),
                        new KeyValue(giraffe.scaleYProperty(), .95)),
                new KeyFrame(Motion.ms(300),
                        new KeyValue(giraffe.opacityProperty(), 1, Interpolator.EASE_OUT),
                        new KeyValue(giraffe.translateYProperty(), -7, Interpolator.EASE_OUT),
                        new KeyValue(giraffe.scaleXProperty(), 1.04, Interpolator.EASE_OUT),
                        new KeyValue(giraffe.scaleYProperty(), 1.04, Interpolator.EASE_OUT)),
                new KeyFrame(Motion.ms(650),
                        new KeyValue(giraffe.translateYProperty(), 0, Interpolator.EASE_BOTH),
                        new KeyValue(giraffe.scaleXProperty(), 1, Interpolator.EASE_BOTH),
                        new KeyValue(giraffe.scaleYProperty(), 1, Interpolator.EASE_BOTH)));
        stage.sceneProperty().addListener((obs, oldScene, newScene) -> {
            victory.stop();
            giraffe.setOpacity(1);
            giraffe.setTranslateY(0);
            giraffe.setScaleX(1);
            giraffe.setScaleY(1);
            if (newScene != null) {
                victory.playFromStart();
            }
        });
        return stage;
    }

    private Image mascotImage(String resource) {
        try {
            URL url = GameResultsView.class.getResource(resource);
            if (url == null) return null;
            Image image = new Image(url.toExternalForm());
            return image.isError() || image.getWidth() < 2 || image.getHeight() < 2
                    ? null : image;
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    /** @return the root node to place in a scene */
    public Parent getRoot() {
        return root;
    }

    /** @return the button that leads back to the main menu */
    public Button getMainMenuButton() {
        return mainMenuButton;
    }

    /** mm:ss, or h:mm:ss for games of an hour or longer. */
    static String formatDuration(Duration duration) {
        long seconds = Math.max(duration.getSeconds(), 0);
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        String rest = String.format("%02d:%02d", minutes, seconds % 60);
        return hours == 0 ? rest : hours + ":" + rest;
    }

    /** 1st, 2nd, 3rd, 4th (a game has at most four players). */
    static String ordinal(int position) {
        return switch (position) {
            case 1 -> "1st";
            case 2 -> "2nd";
            case 3 -> "3rd";
            default -> position + "th";
        };
    }

    private static String displayName(String enumName) {
        return enumName.charAt(0) + enumName.substring(1).toLowerCase();
    }
}
