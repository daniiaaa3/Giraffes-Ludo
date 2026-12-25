package View;

import Model.GameResult;
import Model.SoloMatch;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Friendly victory or defeat, with a rematch and its own archive status. */
public final class SoloResultsView {
    private final StackPane root;
    private final Button replayButton = Theme.secondary("Review match");
    private final Button rematch = Theme.primary("Play Again");
    private final Button menu = Theme.secondary("Main Menu");
    private final Button history = Theme.secondary("Solo History");
    private final Button retry = Theme.secondary("Retry Save");
    private final Label archive = SoloLook.wrap("", "pg-caption");

    public SoloResultsView(SoloMatch match, GameResult result) {
        boolean won = match.humanWon(result);
        Label title = Theme.label(won ? "You beat Gigi!" : "Gigi wins!", "pg-title");
        title.setId("solo-result-title");
        Label summary = SoloLook.wrap(won
                ? "Well played! You brought your pieces home before Gigi."
                : "Great effort! Every match is a chance to learn. Ready for another?", "pg-body");
        VBox ranking = new VBox(10, Theme.label("Finishing order", "pg-heading"));
        int place = 1;
        for (var p : result.ranking()) {
            Label name = Theme.label(place++ + ". " + p.name(), "pg-heading");
            HBox row = new HBox(10, AvatarImages.portrait(p.avatar(), 42, PlayerPalette.hex(p.color())), name);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("pg-card-soft");
            row.setPadding(new javafx.geometry.Insets(9));
            ranking.getChildren().add(row);
        }
        Label details = SoloLook.wrap(match.board() + " board · " + match.skill() + " opponent · "
                + GameResultsView.formatDuration(result.duration()), "pg-body");
        VBox resultCard = SoloLook.card(12, title, summary, details, ranking);
        HBox.setHgrow(resultCard, Priority.ALWAYS);
        VBox celebration = SoloLook.card(11,
                SoloLook.mascot(165, 260, won),
                Theme.label(won ? "Congratulations!" : "Let's try again!", "pg-heading"));
        celebration.setAlignment(Pos.CENTER);
        celebration.setPrefWidth(260);
        HBox cards = new HBox(16, resultCard, celebration);
        cards.setAlignment(Pos.CENTER);
        retry.setId("retry-solo-save");
        retry.setVisible(false);
        retry.setManaged(false);
        HBox archiveRow = new HBox(12, archive, retry);
        archiveRow.setAlignment(Pos.CENTER_LEFT);
        replayButton.setId("review-completed-match");
        replayButton.setVisible(false);
        replayButton.setManaged(false);
        HBox buttons = new HBox(12, rematch, replayButton, history, menu);
        rematch.setId("solo-rematch");
        buttons.setAlignment(Pos.CENTER_RIGHT);
        root = SoloLook.screen(new VBox(16, cards, archiveRow, buttons));
    }

    public void showArchiveStatus(boolean saved) {
        archive.setText(saved ? "Saved to Solo History." : "Could not save the result. Retry before leaving.");
        retry.setVisible(!saved);
        retry.setManaged(!saved);
    }
    public Parent getRoot() { return root; }
    public Button getReplayButton() { return replayButton; }
    public Button getRematchButton() { return rematch; }
    public Button getMenuButton() { return menu; }
    public Button getHistoryButton() { return history; }
    public Button getRetryButton() { return retry; }
}
