package View;

import Model.GameState;
import Model.TeamBattleHistoryRecord;
import Model.TeamBattleHistoryRecord.TeamResult;
import Model.TeamBattleHistoryRecord.PlayerResult;
import java.util.UUID;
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
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** The winning team shares first place, with no misleading individual ranking. */
public final class TeamBattleResultsView {
    private final BorderPane root = new BorderPane();
    private final Button menu = Theme.secondary("Main Menu");
    private final Button rematch = Theme.primary("Play Again");
    private final Button retry = Theme.secondary("Retry Save");
    private final Button history = Theme.secondary("Team Battle History");
    private final Label headingType = Theme.label("TEAM BATTLE · VICTORY", "pg-eyebrow");
    private final Label archiveStatus = Theme.label("", "pg-caption");

    public TeamBattleResultsView(GameState state) {
        this(TeamBattleHistoryRecord.fromGame(UUID.randomUUID(), state));
    }

    /** Pure snapshot view: later the same cards can display an archived match. */
    public TeamBattleResultsView(TeamBattleHistoryRecord record) {
        TeamResult winner = record.winningTeam();
        TeamResult other = record.losingTeam();
        root.setId("team-battle-results");
        root.getStyleClass().addAll("menu-root", "pg-bg");

        Label title = Theme.label(winner.name() + " wins!", "pg-title");
        title.setId("team-battle-winner");
        title.setWrapText(true);
        Label context = Theme.label("8 / 8 pieces home  ·  " + record.difficulty().name()
                + "  ·  " + formatDuration(record.duration()) + "  ·  Turn timer: "
                + record.turnTimer().getLabel(), "pg-body");
        context.setWrapText(true);
        Label completedAt = Theme.label(java.time.format.DateTimeFormatter
                .ofPattern("dd MMM yyyy  •  HH:mm", java.util.Locale.ENGLISH)
                .withZone(java.time.ZoneId.systemDefault()).format(record.completedAt()), "pg-caption");
        VBox heading = new VBox(6, headingType, title, context, completedAt);
        HBox hero = new HBox(20, GameIcons.create(GameIcons.Kind.STAR, 64,
                Color.web("#B4701A")), heading);
        hero.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(heading, Priority.ALWAYS);
        VBox champions = teamCard(winner, true);
        VBox runnersUp = teamCard(other, false);

        archiveStatus.setId("team-archive-status");
        archiveStatus.setWrapText(true);
        archiveStatus.setVisible(false);
        archiveStatus.setManaged(false);
        VBox card = new VBox(16, hero, champions, runnersUp, archiveStatus);
        card.getStyleClass().add("pg-card");
        card.setPadding(new Insets(24));
        card.setMaxWidth(760);
        StackPane content = new StackPane(card);
        content.setPadding(new Insets(20));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        menu.setId("team-results-menu");
        rematch.setId("team-results-rematch");
        retry.setId("team-results-retry-save");
        retry.setVisible(false);
        retry.setManaged(false);
        history.setId("team-results-history");
        HBox actions = new HBox(12, menu, retry, history, rematch);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMaxWidth(760);
        StackPane footer = new StackPane(actions);
        footer.setPadding(new Insets(8, 20, 20, 20));
        root.setBottom(footer);

        reveal(hero, 0);
        reveal(champions, 90);
        reveal(runnersUp, 180);
    }

    private VBox teamCard(TeamResult team, boolean champion) {
        int total = team.finishedPieces();
        Label name = Theme.label(team.name(), "pg-heading");
        name.setWrapText(true);
        Label status = Theme.chip(champion ? "CHAMPIONS" : "RUNNERS-UP",
                champion ? "pg-chip-cream" : "pg-chip-lilac");
        Label score = Theme.label(total + " / 8 pieces home", "pg-body");
        ProgressBar bar = new ProgressBar(total / 8.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        HBox people = new HBox(12);
        for (PlayerResult player : team.members()) {
            Label playerName = Theme.label(player.name(), "pg-heading");
            playerName.setWrapText(true);
            VBox identity = new VBox(4, playerName, Theme.label(
                    player.finishedPieces() + " / 4 home", "pg-caption"));
            HBox person = new HBox(8, AvatarImages.portrait(player.avatar(), 46,
                    PlayerPalette.hex(player.color())), identity);
            person.setAlignment(Pos.CENTER_LEFT);
            person.setMinWidth(0);
            person.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(person, Priority.ALWAYS);
            people.getChildren().add(person);
        }
        VBox card = new VBox(9, status, name, score, bar, people);
        card.setId(champion ? "team-champions-card" : "team-runners-up-card");
        card.setPadding(new Insets(16));
        card.getStyleClass().add("pg-card-soft");
        return card;
    }

    private void reveal(javafx.scene.Node node, double delay) {

        FadeTransition fade =
                new FadeTransition(Motion.ms(300), node);

        fade.setFromValue(0);
        fade.setToValue(1);

        TranslateTransition slide =
                new TranslateTransition(Motion.ms(320), node);

        slide.setFromY(12);
        slide.setToY(0);

        ParallelTransition sequence =
                new ParallelTransition(fade, slide);

        sequence.setDelay(Motion.ms(delay));

        ReducedMotion.playDecorative(node, sequence);
    }

    private static String formatDuration(java.time.Duration duration) {
        long seconds = duration.getSeconds();
        return String.format("%02d:%02d", seconds / 60, seconds % 60);
    }

    public void showArchiveStatus(boolean saved, String message) {
        archiveStatus.setText(message);
        archiveStatus.setVisible(true);
        archiveStatus.setManaged(true);
        retry.setVisible(!saved);
        retry.setManaged(!saved);
    }

    /** An archived result is a read-only snapshot, not a new victory or match. */
    public void setArchiveReadOnly() {
        root.setId("team-battle-archived-results");
        headingType.setText("TEAM BATTLE · ARCHIVE");
        menu.setText("Back to Team Battle History");
        for (javafx.scene.Node node : java.util.List.of(retry, history, rematch, archiveStatus)) {
            node.setVisible(false);
            node.setManaged(false);
        }
    }

    public Button getHistoryButton() { return history; }
    public Button getRetryButton() { return retry; }
    public Parent getRoot() { return root; }
    public Button getMenuButton() { return menu; }
    public Button getRematchButton() { return rematch; }
}
