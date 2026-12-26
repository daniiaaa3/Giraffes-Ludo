package View;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import Model.GameDifficulty;
import Model.TeamBattleHistoryRecord;
import Model.TeamBattleHistoryRepository;
import Model.TeamBattleStatistics;
import Model.TeamBattleStatistics.Standing;
import Model.TeamBattleStatistics.Summary;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** A dashboard derived only from saved, completed Team Battle matches. */
public final class TeamBattleStatisticsView {
    private final BorderPane root = new BorderPane();
    private final ComboBox<String> difficulty = new ComboBox<>();
    private final TextField search = new TextField();
    private final VBox dashboard = new VBox(14);
    private final VBox ranking = new VBox(10);
    private final List<ProgressBar> bars = new ArrayList<>();
    private final List<ProgressBar> rankingBars = new ArrayList<>();
    private final List<TeamBattleHistoryRecord> records;
    private Summary summary;
    private Timeline animation;

    public TeamBattleStatisticsView(TeamBattleHistoryRepository.LoadResult archive,
                                     String error, Runnable back) {
        records = Objects.requireNonNull(archive, "Archive").records();
        Objects.requireNonNull(back, "Back callback");
        root.setId("team-battle-statistics-screen");
        root.getStyleClass().addAll("menu-root", "pg-bg");
        root.styleProperty().addListener((o, old, next) -> updateBarTheme());

        Label title = Theme.label("Team Battle Statistics", "pg-title");
        Label subtitle = Theme.label("Compare team performance across completed matches.", "pg-body");
        subtitle.setWrapText(true);

        difficulty.getItems().addAll("All difficulties", "Easy", "Medium", "Hard");
        difficulty.setId("team-stats-difficulty");
        difficulty.setAccessibleText("Filter statistics by difficulty");
        difficulty.setValue("All difficulties");
        difficulty.getStyleClass().add("setup-count");
        difficulty.setPrefWidth(160);
        HBox selectors = new HBox(12, Theme.label("Difficulty", "pg-body"), difficulty);
        selectors.setAlignment(Pos.CENTER_LEFT);

        VBox header = new VBox(7, Theme.label("GIRAFFES LUDO  |  TEAM BATTLE", "pg-eyebrow"),
                title, subtitle, selectors);
        header.getStyleClass().add("pg-card");
        header.setPadding(new Insets(18, 22, 14, 22));
        header.setMaxWidth(900);
        String warning = error != null ? error : archive.unreadableCount() > 0
                ? archive.unreadableCount() + " archive file(s) could not be read. Statistics use the available matches."
                : "";
        if (!warning.isEmpty()) {
            Label label = Theme.label(warning, "pg-body");
            label.setId("team-stats-warning");
            label.setWrapText(true);
            header.getChildren().add(label);
        }
        StackPane headerHolder = new StackPane(header);
        headerHolder.setPadding(new Insets(16, 22, 8, 22));
        root.setTop(headerHolder);

        dashboard.setMaxWidth(900);
        StackPane content = new StackPane(dashboard);
        content.setAlignment(Pos.TOP_CENTER);
        content.setPadding(new Insets(6, 22, 14, 22));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        Button backButton = Theme.secondary("Back to Team Battle History");
        backButton.setId("team-stats-back");
        backButton.setOnAction(e -> back.run());
        HBox actions = new HBox(backButton);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMaxWidth(900);
        StackPane footer = new StackPane(actions);
        footer.setPadding(new Insets(8, 22, 18, 22));
        root.setBottom(footer);

        search.setId("team-stats-search");
        search.setPromptText("Find team or player in rankings...");
        search.setAccessibleText("Search ranked teams");
        search.getStyleClass().add("setup-name");
        search.setMaxWidth(Double.MAX_VALUE);
        search.textProperty().addListener((o, old, next) -> refreshRanking());
        difficulty.valueProperty().addListener((o, old, next) -> refresh());
        root.sceneProperty().addListener((o, old, next) -> {
            if (next == null && animation != null) {
                animation.jumpTo(animation.getTotalDuration());
                animation.stop();
            }
        });
        refresh();
    }

    private void refresh() {
        if (animation != null) animation.stop();
        bars.clear();
        rankingBars.clear();
        String level = difficulty.getValue();
        summary = TeamBattleStatistics.calculate(records,
                level == null || "All difficulties".equals(level) ? null
                        : GameDifficulty.valueOf(level.toUpperCase(Locale.ROOT)));
        dashboard.getChildren().clear();

        HBox metrics = new HBox(12,
                metric("Completed matches", Integer.toString(summary.matches()), "team-stats-matches"),
                metric("Teams", Integer.toString(summary.teams()), "team-stats-teams"),
                metric("Average match time", summary.matches() == 0 ? "—" : duration(summary.averageDuration()),
                        "team-stats-average-duration"));
        for (var node : metrics.getChildren()) HBox.setHgrow(node, Priority.ALWAYS);
        dashboard.getChildren().add(metrics);

        VBox distribution = new VBox(9, Theme.label("Matches by difficulty", "pg-heading"));
        distribution.getStyleClass().add("pg-card");
        distribution.setPadding(new Insets(15));
        List<KeyValue> targets = new ArrayList<>();
        for (GameDifficulty gameDifficulty : GameDifficulty.values()) {
            int total = summary.matchesAt(gameDifficulty);
            Label name = Theme.label(gameDifficulty.name(), "pg-caption");
            name.setMinWidth(66);
            ProgressBar bar = bar("team-stats-difficulty-bar-" + gameDifficulty.name().toLowerCase(Locale.ROOT));
            bar.setProgress(0);
            double share = summary.matches() == 0 ? 0 : (double) total / summary.matches();
            targets.add(new KeyValue(bar.progressProperty(), share));
            Label count = Theme.label(Integer.toString(total), "pg-body");
            count.setId("team-stats-difficulty-count-" + gameDifficulty.name().toLowerCase(Locale.ROOT));
            count.setMinWidth(32);
            count.setAlignment(Pos.CENTER_RIGHT);
            HBox line = new HBox(10, name, bar, count);
            line.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(bar, Priority.ALWAYS);
            distribution.getChildren().add(line);
        }
        dashboard.getChildren().add(distribution);

        Label rule = Theme.label("Ranked by wins, then win rate. Equal scores share a rank. "
                + "A team is identified by its name and two members.", "pg-caption");
        rule.setWrapText(true);
        VBox standingsCard = new VBox(12, Theme.label("Team leaderboard", "pg-heading"), rule, search, ranking);
        standingsCard.getStyleClass().add("pg-card");
        standingsCard.setPadding(new Insets(15));
        dashboard.getChildren().add(standingsCard);
        refreshRanking();
        animation = new Timeline(new KeyFrame(Motion.ms(450), targets.toArray(KeyValue[]::new)));
        animation.play();
    }

    private static VBox metric(String title, String value, String id) {
        Label number = Theme.label(value, "pg-title");
        number.setId(id);
        Label caption = Theme.label(title, "pg-caption");
        caption.setWrapText(true);
        VBox card = new VBox(5, number, caption);
        card.setPadding(new Insets(14));
        card.setMinWidth(0);
        card.setPrefWidth(280);
        card.setMaxWidth(Double.MAX_VALUE);
        card.getStyleClass().add("pg-card");
        return card;
    }

    private void refreshRanking() {
        if (summary == null) return;
        bars.removeAll(rankingBars);
        rankingBars.clear();
        ranking.getChildren().clear();
        String query = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        for (Standing team : summary.standings()) {
            boolean matches = team.teamName().toLowerCase(Locale.ROOT).contains(query)
                    || team.members().stream().anyMatch(p -> p.name().toLowerCase(Locale.ROOT).contains(query));
            if (matches) ranking.getChildren().add(teamRow(team));
        }
        if (ranking.getChildren().isEmpty()) {
            Label empty = Theme.label(summary.matches() == 0
                    ? "Complete a Team Battle at this difficulty to see statistics."
                    : "No ranked teams match your search.", "pg-body");
            empty.setId("team-stats-empty");
            empty.setWrapText(true);
            ranking.getChildren().add(empty);
        }
    }

    private VBox teamRow(Standing team) {
        Label rank = Theme.chip("#" + team.rank(), team.rank() == 1 ? "pg-chip-cream" : "pg-chip-lilac");
        Label name = Theme.label(team.teamName(), "pg-heading");
        name.setWrapText(true);
        HBox portraits = new HBox(5);
        for (var player : team.members()) portraits.getChildren().add(AvatarImages.portrait(
                player.avatar(), 34, PlayerPalette.hex(player.color())));
        Label names = Theme.label(String.join(" & ", team.members().stream().map(p -> p.name()).toList()), "pg-body");
        names.setWrapText(true);
        HBox identity = new HBox(9, rank, portraits, new VBox(3, name, names));
        identity.setAlignment(Pos.CENTER_LEFT);
        identity.setMinWidth(0);

        Label record = Theme.label(team.matches() + " played  •  " + team.wins() + " W  /  " + team.losses() + " L",
                "pg-body");
        record.setWrapText(true);
        Label percentage = Theme.label(String.format(Locale.ROOT, "%.1f%% win rate", team.winRate() * 100), "pg-heading");
        percentage.setWrapText(true);
        VBox scores = new VBox(3, percentage, record);
        HBox top = new HBox(10, identity, scores);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(identity, Priority.ALWAYS);

        ProgressBar winRate = bar(null);
        rankingBars.add(winRate);
        winRate.setAccessibleText(team.teamName() + " win rate");
        winRate.setProgress(team.winRate());
        Label detail = Theme.label(String.format(Locale.ROOT, "Average home: %.1f / 8  •  Average time: %s",
                team.averagePiecesHome(), duration(team.averageDuration())), "pg-caption");
        detail.setWrapText(true);
        VBox card = new VBox(8, top, winRate, detail);
        card.getStyleClass().add("pg-card-soft");
        card.setPadding(new Insets(12));
        card.setAccessibleText("Rank " + team.rank() + ", " + team.teamName());
        card.getStyleClass().add("team-stats-row");
        return card;
    }

    private ProgressBar bar(String id) {
        ProgressBar bar = new ProgressBar(0);
        if (id != null) {
            bar.setId(id);
            bar.setAccessibleText(id.replace("team-stats-difficulty-bar-", "") + " match proportion");
        }
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(12);
        bars.add(bar);
        applyBarTheme(bar);
        return bar;
    }

    private void updateBarTheme() { for (ProgressBar bar : bars) applyBarTheme(bar); }

    private void applyBarTheme(ProgressBar bar) {
        // Other game themes provide their palette through looked-up CSS colors.
        bar.setStyle("-fx-accent: " + (root.getStyleClass().contains("game-theme-active")
                ? "-gt-accent" : "#C76A9C") + ";");
    }

    private static String duration(Duration duration) {
        long seconds = duration.getSeconds();
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    public Parent getRoot() { return root; }
}
