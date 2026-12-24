package View;

import java.time.Duration;
import java.util.List;

import Model.GameResult;
import Model.GameSetup.PlayerEntry;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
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
        rows.setAlignment(Pos.CENTER);
        List<PlayerEntry> ranking = result.ranking();
        for (int i = 0; i < ranking.size(); i++) {
            rows.getChildren().add(row(i + 1, ranking.get(i)));
        }

        mainMenuButton.getStyleClass().add("primary-button");

        VBox card = new VBox(18, title, details, rows, mainMenuButton);
        card.setAlignment(Pos.CENTER);
        card.setPadding(new Insets(32));
        card.setMaxSize(560, VBox.USE_PREF_SIZE);
        card.getStyleClass().add("menu-card");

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
        text.setMaxWidth(420);

        HBox row = new HBox(12, avatar, text);
        row.setAlignment(Pos.CENTER);
        if (position == 1) {
            row.setPadding(new Insets(8, 15, 8, 15));
            row.setStyle("-fx-background-color:#FFF5DF;-fx-background-radius:14;"
                    + "-fx-border-color:#E8C77A;-fx-border-radius:14;");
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
