package View;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

import Model.TeamBattleHistoryRecord;
import Model.TeamBattleHistoryRecord.TeamResult;
import Model.TeamBattleHistoryRepository;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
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

/** Read-only, searchable archive of completed Team Battle matches. */
public final class TeamBattleHistoryView {
    private final BorderPane root = new BorderPane();
    private final VBox results = new VBox(12);
    private final TextField search = new TextField();
    private final ComboBox<String> difficulty = new ComboBox<>();
    private final ComboBox<String> order = new ComboBox<>();
    private final Label count = Theme.label("", "pg-body");
    private final Button statistics = Theme.primary("Team Statistics");
    private final List<TeamBattleHistoryRecord> records;
    private final Consumer<TeamBattleHistoryRecord> open;
    private final DateTimeFormatter date = DateTimeFormatter
            .ofPattern("dd MMM yyyy  •  HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());

    public TeamBattleHistoryView(TeamBattleHistoryRepository.LoadResult archive,
            String error, Runnable back, Consumer<TeamBattleHistoryRecord> open) {
        records = Objects.requireNonNull(archive).records();
        this.open = Objects.requireNonNull(open);
        Objects.requireNonNull(back);
        root.setId("team-battle-history-screen");
        root.getStyleClass().addAll("menu-root", "pg-bg");

        Label eyebrow = Theme.label("GIRAFFES LUDO  |  ARCHIVE", "pg-eyebrow");
        Label title = Theme.label("Team Battle History", "pg-title");
        Label subtitle = Theme.label("Revisit completed team matches and their results.", "pg-body");
        subtitle.setWrapText(true);
        search.setPromptText("Search team or player...");
        search.setId("team-history-search");
        search.setAccessibleText("Search team names and players");
        search.getStyleClass().add("setup-name");
        search.setMinWidth(0);
        HBox.setHgrow(search, Priority.ALWAYS);
        difficulty.getItems().addAll("All difficulties", "Easy", "Medium", "Hard");
        difficulty.setValue("All difficulties");
        difficulty.setId("team-history-difficulty");
        difficulty.setAccessibleText("Filter by difficulty");
        difficulty.getStyleClass().add("setup-count");
        difficulty.setPrefWidth(145);
        order.getItems().addAll("Newest first", "Oldest first");
        order.setValue("Newest first");
        order.setId("team-history-order");
        order.setAccessibleText("Sort matches by date");
        order.getStyleClass().add("setup-count");
        order.setPrefWidth(130);
        Button clear = Theme.secondary("Clear");
        clear.setId("team-history-clear");
        clear.setOnAction(event -> {
            search.clear();
            difficulty.setValue("All difficulties");
            order.setValue("Newest first");
        });
        HBox filters = new HBox(9, search, difficulty, order, clear);
        filters.setAlignment(Pos.CENTER_LEFT);
        count.setId("team-history-count");

        VBox header = new VBox(7, eyebrow, title, subtitle, filters, count);
        header.setPadding(new Insets(18, 22, 12, 22));
        header.getStyleClass().add("pg-card");
        header.setMaxWidth(900);
        String warning = error != null ? error : archive.unreadableCount() > 0
                ? archive.unreadableCount() + " archive file(s) could not be read. Other team matches are still available."
                : "";
        if (!warning.isEmpty()) {
            Label message = Theme.label(warning, "pg-body");
            message.setId("team-history-warning");
            message.setWrapText(true);
            header.getChildren().add(message);
        }
        StackPane headerHolder = new StackPane(header);
        headerHolder.setPadding(new Insets(16, 22, 8, 22));
        root.setTop(headerHolder);

        results.setId("team-history-list");
        results.setMaxWidth(900);
        StackPane content = new StackPane(results);
        content.setAlignment(Pos.TOP_CENTER);
        content.setPadding(new Insets(6, 22, 12, 22));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        Button backButton = Theme.secondary("Back");
        backButton.setId("team-history-back");
        backButton.setOnAction(event -> back.run());
        statistics.setId("team-history-statistics");
        HBox footerBar = new HBox(12, statistics, backButton);
        footerBar.setAlignment(Pos.CENTER_RIGHT);
        footerBar.setMaxWidth(900);
        StackPane footer = new StackPane(footerBar);
        footer.setPadding(new Insets(8, 22, 18, 22));
        root.setBottom(footer);
        search.textProperty().addListener((obs, old, value) -> refresh(false));
        difficulty.valueProperty().addListener((obs, old, value) -> refresh(false));
        order.valueProperty().addListener((obs, old, value) -> refresh(false));
        refresh(true);
    }

    private void refresh(boolean animate) {
        String query = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        String level = difficulty.getValue();
        Comparator<TeamBattleHistoryRecord> chronological =
                Comparator.comparing(TeamBattleHistoryRecord::completedAt);
        if (!"Oldest first".equals(order.getValue())) chronological = chronological.reversed();
        List<TeamBattleHistoryRecord> filtered = records.stream()
                .filter(record -> level == null || "All difficulties".equals(level)
                        || record.difficulty().name().equalsIgnoreCase(level))
                .filter(record -> matches(record, query))
                .sorted(chronological.thenComparing(TeamBattleHistoryRecord::id)).toList();
        count.setText(filtered.size() + " of " + records.size() + " completed team matches");
        results.getChildren().clear();
        if (filtered.isEmpty()) {
            Label empty = Theme.label(records.isEmpty() ? "Your first completed Team Battle will appear here."
                    : "No team matches match your search.", "pg-heading");
            empty.setId("team-history-empty");
            empty.setWrapText(true);
            VBox box = new VBox(empty);
            box.setPadding(new Insets(26));
            box.getStyleClass().add("pg-card-soft");
            results.getChildren().add(box);
            return;
        }
        int index = 0;
        for (TeamBattleHistoryRecord record : filtered) {
            VBox row = card(record);
            results.getChildren().add(row);
            if (animate && index < 6) {
                FadeTransition fade = new FadeTransition(Motion.ms(230), row);
                fade.setFromValue(0); fade.setToValue(1);
                TranslateTransition slide = new TranslateTransition(Motion.ms(230), row);
                slide.setFromY(8); slide.setToY(0);
                ParallelTransition motion = new ParallelTransition(fade, slide);
                motion.setDelay(Motion.ms(index * 45));
                motion.play();
            }
            index++;
        }
    }

    private static boolean matches(TeamBattleHistoryRecord record, String query) {
        return record.teams().stream().anyMatch(team ->
                team.name().toLowerCase(Locale.ROOT).contains(query)
                || team.members().stream().anyMatch(player ->
                        player.name().toLowerCase(Locale.ROOT).contains(query)));
    }

    private VBox card(TeamBattleHistoryRecord record) {
        Label meta = Theme.label(date.format(record.completedAt()) + "  •  "
                + record.difficulty().name() + "  •  " + duration(record) + "  •  Timer: "
                + record.turnTimer().getLabel(), "pg-caption");
        meta.setWrapText(true);
        VBox winner = teamCard(record.winningTeam(), true);
        VBox loser = teamCard(record.losingTeam(), false);
        HBox teams = new HBox(12, winner, loser);
        HBox.setHgrow(winner, Priority.ALWAYS);
        HBox.setHgrow(loser, Priority.ALWAYS);
        winner.setPrefWidth(360);
        loser.setPrefWidth(360);

        Button view = Theme.primary("View Results");
        view.setMinWidth(Region.USE_PREF_SIZE);
        view.setId("view-team-match-" + record.id());
        view.setOnAction(event -> open.accept(record));
        HBox footer = new HBox(12, meta, view);
        footer.setAlignment(Pos.CENTER_LEFT);
        meta.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(meta, Priority.ALWAYS);

        VBox row = new VBox(12, teams, footer);
        row.setPadding(new Insets(14, 18, 14, 18));
        row.getStyleClass().add("pg-card-soft");
        row.setId("team-record-" + record.id());
        return row;
    }

    private VBox teamCard(TeamResult team, boolean won) {
        Label badge = Theme.chip(won ? "WINNING TEAM" : "RUNNERS-UP",
                won ? "pg-chip-cream" : "pg-chip-lilac");
        Label teamName = Theme.label(team.name(), "pg-heading");
        teamName.setWrapText(true);
        HBox portraits = new HBox(5);
        for (var player : team.members()) {
            portraits.getChildren().add(AvatarImages.portrait(player.avatar(), 32,
                    PlayerPalette.hex(player.color())));
        }
        Label members = Theme.label(String.join(" & ",
                team.members().stream().map(p -> p.name()).toList()), "pg-body");
        members.setWrapText(true);
        HBox people = new HBox(8, portraits, members);
        people.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(members, Priority.ALWAYS);
        ProgressBar progress = new ProgressBar(team.finishedPieces() / 8.0);
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setPrefHeight(9);
        progress.setAccessibleText(team.name() + " pieces home");
        Label score = Theme.label(team.finishedPieces() + " / 8 home", "pg-caption");
        HBox progressLine = new HBox(8, progress, score);
        progressLine.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(progress, Priority.ALWAYS);
        score.setMinWidth(Region.USE_PREF_SIZE);

        VBox box = new VBox(6, badge, teamName, people, progressLine);
        box.getStyleClass().add("pg-card");
        box.setPadding(new Insets(12));
        box.setMinWidth(0);
        box.setMaxWidth(Double.MAX_VALUE);
        return box;
    }

    private static String duration(TeamBattleHistoryRecord record) {
        long seconds = record.duration().getSeconds();
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    public Button getStatisticsButton() { return statistics; }
    public Parent getRoot() { return root; }
}
