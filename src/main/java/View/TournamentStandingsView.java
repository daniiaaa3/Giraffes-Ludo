package View;

import Model.TournamentSession;
import Model.TournamentSession.Standing;
import Model.GameSetup.PlayerEntry;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** A tournament scoreboard between rounds and the championship finale. */
public final class TournamentStandingsView {
    private final BorderPane root = new BorderPane();
    private final Button menuButton;
    private final Button historyButton = Theme.secondary("Tournament History");
    private final Button retryButton = Theme.secondary("Retry Save");
    private final Label archiveStatus = Theme.label("", "pg-caption");
    private final Button nextButton = Theme.primary("Play Next Round");
    private final Button saveExitButton = Theme.secondary("Save & Exit");

    public TournamentStandingsView(TournamentSession tournament) {
        boolean completed = tournament.getPhase() == TournamentSession.Phase.COMPLETED;
        root.setId(completed ? "tournament-final" : "tournament-standings");
        root.getStyleClass().addAll("menu-root", "pg-bg");

        Label eyebrow = Theme.label("GIRAFFES LUDO  |  TOURNAMENT", "pg-eyebrow");
        Label title = Theme.label(completed ? "Championship complete!" :
                "Round " + tournament.getCompletedRounds() + " complete", "pg-title");
        title.setId("tournament-result-title");
        title.setWrapText(true);

        Label context = Theme.label(tournament.getCompletedRounds() + " / "
                + tournament.getTotalRounds() + " rounds  •  "
                + tournament.getDifficulty().name(), "pg-body");
        ProgressBar progress = new ProgressBar((double) tournament.getCompletedRounds()
                / tournament.getTotalRounds());
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setId("tournament-progress");
        progress.setAccessibleText("Tournament progress");
        VBox header = new VBox(6, eyebrow, title, context, progress);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox milestones = new HBox(7);
        for (int i = 1; i <= tournament.getTotalRounds(); i++) {
            Label chip = Theme.chip((i <= tournament.getCompletedRounds() ? "✓  " : "") + "Round " + i,
                    i <= tournament.getCompletedRounds() ? "pg-chip-pink" : "pg-chip-lilac");
            milestones.getChildren().add(chip);
        }
        milestones.setAlignment(Pos.CENTER_LEFT);

        VBox scoreboard = new VBox(8);
        scoreboard.setId("tournament-scoreboard");
        scoreboard.getChildren().add(Theme.label("Overall standings", "pg-heading"));
        int index = 0;
        for (Standing standing : tournament.getStandings()) {
            HBox row = standingRow(tournament, standing);
            scoreboard.getChildren().add(row);
            reveal(row, 50 + 65 * index++);
        }
        if (completed) {
            String names = String.join(" & ", tournament.getChampions().stream()
                    .map(PlayerEntry::name).toList());
            Label winner = Theme.label(names, "pg-title");
            winner.setWrapText(true);
            winner.setId("tournament-champion");
            VBox words = new VBox(4, Theme.label(tournament.getChampions().size() > 1
                    ? "JOINT CHAMPIONS" : "TOURNAMENT CHAMPION", "pg-eyebrow"), winner);
            HBox champions = new HBox(16, GameIcons.create(GameIcons.Kind.STAR, 50,
                    Color.web("#B4701A")), words);
            champions.setAlignment(Pos.CENTER_LEFT);
            champions.getStyleClass().add("pg-card-soft");
            champions.setPadding(new Insets(14));
            HBox.setHgrow(words, Priority.ALWAYS);
            scoreboard.getChildren().add(1, champions);
            reveal(champions, 0);
        }
        Label tieRule = Theme.label("Points decide the ranking, then round wins. Exact ties share a rank.",
                "pg-caption");
        tieRule.setWrapText(true);

        VBox card = new VBox(14, header, milestones, scoreboard, tieRule);
        if (completed) {
            VBox breakdown = new VBox(8);
            for (TournamentSession.RoundResult round : tournament.getRounds()) {
                Label roundTitle = Theme.label("Round " + round.number(), "pg-heading");
                StringBuilder results = new StringBuilder();
                for (int i = 0; i < round.result().ranking().size(); i++) {
                    if (i > 0) results.append("  •  ");
                    results.append("#").append(i + 1).append(" ")
                            .append(round.result().ranking().get(i).name())
                            .append(" (+").append(TournamentSession.pointsForPosition(i + 1)).append(")");
                }
                Label detail = Theme.label(results.toString(), "pg-body");
                detail.setWrapText(true);
                VBox entry = new VBox(4, roundTitle, detail);
                entry.setPadding(new Insets(8));
                entry.getStyleClass().add("pg-card-soft");
                breakdown.getChildren().add(entry);
            }
            javafx.scene.control.TitledPane roundDetails =
                    new javafx.scene.control.TitledPane("Round-by-round results", breakdown);
            roundDetails.setExpanded(false);
            roundDetails.setId("tournament-round-breakdown");
            card.getChildren().add(roundDetails);
        }
        archiveStatus.setWrapText(true);
        archiveStatus.setId("tournament-archive-status");
        archiveStatus.setVisible(false);
        archiveStatus.setManaged(false);
        card.getChildren().add(archiveStatus);
        card.setPadding(new Insets(24));
        card.getStyleClass().add("pg-card");
        card.setMaxWidth(760);
        StackPane content = new StackPane(card);
        content.setPadding(new Insets(16, 22, 8, 22));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        menuButton = Theme.secondary(completed ? "Main Menu" : "End Tournament");
        nextButton.setId("tournament-next-round");
        nextButton.setVisible(!completed);
        nextButton.setManaged(!completed);
        menuButton.setId("tournament-menu");
        historyButton.setId("tournament-history-from-result");
        historyButton.setVisible(completed);
        historyButton.setManaged(completed);
        retryButton.setId("tournament-retry-save");
        retryButton.setVisible(false);
        retryButton.setManaged(false);
        saveExitButton.setId("tournament-save-exit");
        saveExitButton.setVisible(!completed);
        saveExitButton.setManaged(!completed);
        javafx.scene.layout.FlowPane actions = new javafx.scene.layout.FlowPane(12, 8,
                menuButton, retryButton, historyButton, saveExitButton, nextButton);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMaxWidth(760);
        StackPane footer = new StackPane(actions);
        footer.setPadding(new Insets(8, 22, 18, 22));
        root.setBottom(footer);
    }

    private HBox standingRow(TournamentSession tournament, Standing standing) {
        PlayerEntry player = standing.player();
        Label rank = Theme.chip("#" + standing.rank(),
                standing.rank() == 1 ? "pg-chip-cream" : "pg-chip-lilac");
        Label name = Theme.label(player.name(), "pg-heading");
        name.setWrapText(true);
        name.setMinWidth(0);
        int roundPoints = tournament.getLastRound().map(round ->
                TournamentSession.pointsForPosition(round.result().ranking().indexOf(player) + 1))
                .orElse(0);
        Label detail = Theme.label(standing.wins() + " wins  •  +" + roundPoints + " this round", "pg-caption");
        detail.setWrapText(true);
        VBox identity = new VBox(3, name, detail);
        identity.setMinWidth(0);
        HBox.setHgrow(identity, Priority.ALWAYS);
        Label total = Theme.label(standing.points() + " POINTS", "pg-heading");
        total.setMinWidth(Region.USE_PREF_SIZE);
        HBox row = new HBox(12, rank, AvatarImages.portrait(player.avatar(), 46,
                PlayerPalette.hex(player.color())), identity, total);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(10, 14, 10, 14));
        row.getStyleClass().add("pg-card-soft");
        row.setId("tournament-standing-" + player.color().name().toLowerCase(java.util.Locale.ROOT));
        return row;
    }

    private static void reveal(javafx.scene.Node node, int delay) {
        FadeTransition fade = new FadeTransition(Motion.ms(280), node);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Motion.ms(280), node);
        slide.setFromX(10);
        slide.setToX(0);
        ParallelTransition motion = new ParallelTransition(fade, slide);
        motion.setDelay(Motion.ms(delay));
        ReducedMotion.playDecorative(node, motion);
    }

    public void showArchiveStatus(boolean success, String message) {
        archiveStatus.setText(message);
        archiveStatus.setVisible(true);
        archiveStatus.setManaged(true);
        archiveStatus.setStyle(success ? "-fx-text-fill:#2E8B63;" : "-fx-text-fill:#A54876;");
        retryButton.setVisible(!success);
        retryButton.setManaged(!success);
    }

    public void showCheckpointStatus(String message) {
        archiveStatus.setText(message);
        archiveStatus.setVisible(true);
        archiveStatus.setManaged(true);
        archiveStatus.setStyle("");
        retryButton.setVisible(false);
        retryButton.setManaged(false);
    }

    public Button getSaveExitButton() { return saveExitButton; }

    public void setArchiveReadOnly() {
        historyButton.setVisible(false);
        historyButton.setManaged(false);
        menuButton.setText("Back to Tournament History");
        showArchiveStatus(true, "Saved tournament • read-only results");
    }

    public Button getHistoryButton() { return historyButton; }
    public Button getRetryButton() { return retryButton; }
    public Parent getRoot() { return root; }
    public Button getMenuButton() { return menuButton; }
    public Button getNextButton() { return nextButton; }
}


