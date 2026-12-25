package View;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import Model.TournamentHistoryRecord;
import Model.TournamentHistoryRepository;
import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.animation.ParallelTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Searchable archive of completed tournaments, styled with the shared theme. */
public final class TournamentHistoryView {
    private final BorderPane root = new BorderPane();
    private final VBox results = new VBox(12);
    private final TextField search = new TextField();
    private final ComboBox<String> difficulty = new ComboBox<>();
    private final Label count = Theme.label("", "pg-body");
    private final DateTimeFormatter date = DateTimeFormatter
            .ofPattern("dd MMM yyyy  •  HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());
    private final List<TournamentHistoryRecord> records;
    private final Consumer<TournamentHistoryRecord> open;

    public TournamentHistoryView(TournamentHistoryRepository.LoadResult archive,
            String error, Runnable back, Consumer<TournamentHistoryRecord> open) {
        this.records = archive.records();
        this.open = open;
        root.setId("tournament-history-screen");
        root.getStyleClass().addAll("menu-root", "pg-bg");
        Label eyebrow = Theme.label("GIRAFFES LUDO  |  ARCHIVE", "pg-eyebrow");
        Label title = Theme.label("Tournament History", "pg-title");
        Label subtitle = Theme.label("Revisit championships, standings and round results.", "pg-body");
        search.setPromptText("Search player or champion...");
        search.setId("tournament-history-search");
        search.setAccessibleText("Search tournaments");
        search.getStyleClass().add("setup-name");
        HBox.setHgrow(search, Priority.ALWAYS);
        difficulty.getItems().addAll("All difficulties", "Easy", "Medium", "Hard");
        difficulty.setValue("All difficulties");
        difficulty.setId("tournament-history-difficulty");
        difficulty.setAccessibleText("Filter by difficulty");
        difficulty.getStyleClass().add("setup-count");
        difficulty.setPrefWidth(145);
        HBox filters = new HBox(10, search, difficulty);
        filters.setAlignment(Pos.CENTER_LEFT);
        VBox header = new VBox(7, eyebrow, title, subtitle, filters, count);
        header.setPadding(new Insets(18, 22, 12, 22));
        header.getStyleClass().add("pg-card");
        header.setMaxWidth(900);
        String warning = error != null ? error : archive.unreadableCount() > 0
                ? archive.unreadableCount() + " archive file(s) could not be read. Other tournaments are still available." : "";
        if (!warning.isEmpty()) {
            Label message = Theme.label(warning, "pg-body");
            message.setId("tournament-history-warning");
            message.setWrapText(true);
            message.setStyle("-fx-text-fill:#A54876;");
            header.getChildren().add(message);
        }
        StackPane headerHolder = new StackPane(header);
        headerHolder.setPadding(new Insets(16, 22, 8, 22));
        root.setTop(headerHolder);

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
        backButton.setId("tournament-history-back");
        backButton.setOnAction(event -> back.run());
        HBox footerBar = new HBox(backButton);
        footerBar.setAlignment(Pos.CENTER_RIGHT);
        footerBar.setMaxWidth(900);
        StackPane footer = new StackPane(footerBar);
        footer.setPadding(new Insets(8, 22, 18, 22));
        root.setBottom(footer);
        search.textProperty().addListener((obs, old, value) -> refresh(false));
        difficulty.valueProperty().addListener((obs, old, value) -> refresh(false));
        refresh(true);
    }

    private void refresh(boolean animate) {
        String query = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        String level = difficulty.getValue();
        List<TournamentHistoryRecord> filtered = records.stream().filter(record ->
                (level == null || level.equals("All difficulties") || record.difficulty().name().equalsIgnoreCase(level))
                && record.players().stream().anyMatch(player -> player.name().toLowerCase(Locale.ROOT).contains(query)))
                .toList();
        count.setText(filtered.size() + " of " + records.size() + " completed tournaments");
        results.getChildren().clear();
        if (filtered.isEmpty()) {
            Label empty = Theme.label(records.isEmpty() ? "Your first championship will appear here."
                    : "No tournaments match your search.", "pg-heading");
            empty.setWrapText(true);
            VBox box = new VBox(empty);
            box.setPadding(new Insets(26));
            box.getStyleClass().add("pg-card-soft");
            results.getChildren().add(box);
            return;
        }
        int index = 0;
        for (TournamentHistoryRecord record : filtered) {
            HBox row = card(record);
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

    private HBox card(TournamentHistoryRecord record) {
        var champions = record.champions();
        HBox portraits = new HBox(5);
        for (var winner : champions) {
            portraits.getChildren().add(AvatarImages.portrait(winner.avatar(), 38, PlayerPalette.hex(winner.color())));
        }
        String names = String.join(" & ", champions.stream().map(p -> p.name()).toList());
        Label champion = Theme.label(names, "pg-heading");
        champion.setWrapText(true);
        HBox championLine = new HBox(10, portraits, champion);
        championLine.setAlignment(Pos.CENTER_LEFT);
        championLine.setMinWidth(0);
        HBox.setHgrow(champion, Priority.ALWAYS);
        Label meta = Theme.label(date.format(record.completedAt()) + "  •  " + record.difficulty().name()
                + "  •  " + record.rounds().size() + " rounds", "pg-caption");
        meta.setWrapText(true);
        Label players = Theme.label("Players: " + String.join(", ",
                record.players().stream().map(p -> p.name()).toList()), "pg-body");
        players.setWrapText(true);
        VBox detail = new VBox(5, Theme.label(champions.size() == 1 ? "CHAMPION" : "JOINT CHAMPIONS", "pg-eyebrow"),
                championLine, meta, players);
        detail.setMinWidth(0);
        HBox.setHgrow(detail, Priority.ALWAYS);
        Button view = Theme.primary("View Results");
        view.setMinWidth(Region.USE_PREF_SIZE);
        view.setId("view-tournament-" + record.id());
        view.setOnAction(event -> open.accept(record));
        HBox row = new HBox(16, detail, view);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(14, 18, 14, 18));
        row.getStyleClass().add("pg-card-soft");
        row.setId("tournament-record-" + record.id());
        return row;
    }

    public Parent getRoot() { return root; }
}

