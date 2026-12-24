package View;

import java.time.Duration;
import java.util.List;

import Model.GameResult;
import Model.GameSetup.PlayerEntry;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.shape.Circle;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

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

        Label eyebrow = Theme.label("GIRAFFES LUDO  |  FINAL RESULTS", "pg-eyebrow");

        StackPane trophy = new StackPane(
                GameIcons.create(GameIcons.Kind.STAR, 34, Color.web("#9A6A12")));
        trophy.getStyleClass().add("result-trophy");
        trophy.setMinSize(64, 64);
        trophy.setMaxSize(64, 64);

        Label title = Theme.label("Game Over", "pg-title");

        Label details = new Label("Difficulty: "
                + displayName(result.difficulty().name())
                + "    Game time: " + formatDuration(result.duration()));
        details.setId("result-details");
        details.getStyleClass().add("pg-body");

        VBox rows = new VBox(8);
        rows.setId("result-ranking");
        rows.setAlignment(Pos.CENTER);
        List<PlayerEntry> ranking = result.ranking();
        for (int i = 0; i < ranking.size(); i++) {
            rows.getChildren().add(row(i + 1, ranking.get(i)));
        }

        mainMenuButton.getStyleClass().add("pg-btn-primary");
        Theme.lift(mainMenuButton, 1.03);
        mainMenuButton.setMinSize(190, 44);

        VBox card = new VBox(12, eyebrow, trophy, title, details, rows,
                mainMenuButton);
        VBox.setMargin(mainMenuButton, new Insets(8, 0, 0, 0));
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(26, 36, 26, 36));
        card.setMaxSize(560, VBox.USE_PREF_SIZE);
        card.getStyleClass().add("pg-card");

        root.getChildren().add(card);
        root.getStyleClass().add("pg-bg");

        // A gentle entrance, like the Challenge Mode result card.
        card.setOpacity(0);
        card.setTranslateY(14);
        FadeTransition fade = new FadeTransition(Motion.ms(320), card);
        fade.setToValue(1);
        TranslateTransition rise = new TranslateTransition(Motion.ms(320), card);
        rise.setToY(0);
        rise.setInterpolator(Interpolator.EASE_OUT);
        new ParallelTransition(fade, rise).play();
    }

    private HBox row(int position, PlayerEntry player) {
        Circle dot = new Circle(9,
                Color.web(PlayerPalette.hex(player.color())));

        Label text = new Label(ordinal(position) + "  " + player.name()
                + "  (" + PlayerPalette.displayName(player.color()) + ")");
        text.getStyleClass().add("pg-heading");
        text.setWrapText(true);
        text.setMaxWidth(380);

        HBox row = new HBox(12, dot, text);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(8, 18, 8, 18));
        row.setMaxWidth(440);
        row.getStyleClass().addAll("pg-card-soft", "result-row",
                position == 1 ? "result-row-winner" : "result-row-other");
        if (position == 1) {
            Label crown = Theme.chip("Winner", "pg-chip-cream");
            Region gap = new Region();
            HBox.setHgrow(gap, Priority.ALWAYS);
            row.getChildren().addAll(gap, crown);
        }
        return row;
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
