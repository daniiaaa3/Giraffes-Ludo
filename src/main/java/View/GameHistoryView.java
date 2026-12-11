package View;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import Model.GameHistoryRecord;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Animated, read-only history of completed games.
 *
 * MVC Component: View
 * SRS: FR-9.4, FR-9.5, FR-9.6 | US-10
 * Iteration: 3
 * Enhancement: Leaderboard navigation
 * Developer: Yara Jaber
 */
public final class GameHistoryView {

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern(
                    "dd/MM/yyyy HH:mm:ss", Locale.ROOT);

    private final StackPane root = new StackPane();

    private final Button backButton =
            button("Back to Menu", "secondary-button");

    private final Button leaderboardButton =
            button("Leaderboard", "secondary-button");

    private final Button refreshButton =
            button("Refresh", "secondary-button");

    private final TableView<GameHistoryRecord> table =
            new TableView<>();

    private final TextField search = new TextField();

    private final ComboBox<String> difficulty =
            new ComboBox<>();

    private final Label total =
            label("0", "history-stat-value");

    private final Label winner =
            label("—", "history-stat-value");

    private final Label fastest =
            label("—", "history-stat-value");

    private final Label count =
            label("0 games", "history-count");

    private final Label feedback =
            label("", "history-error");

    private final Label emptyTitle =
            label("No completed games yet",
                    "history-empty-title");

    private final Label emptyText =
            label("Finish a match and its results will appear here.",
                    "history-muted");

    private final ObservableList<GameHistoryRecord> records =
            FXCollections.observableArrayList();

    private final FilteredList<GameHistoryRecord> filtered =
            new FilteredList<>(records);

    private boolean loadFailed;

    public GameHistoryView() {

        root.getStyleClass().addAll(
                "menu-root", "history-root");

        root.getStylesheets().add(
                Objects.requireNonNull(
                        GameHistoryView.class.getResource(
                                "/styles/game-history.css"),
                        "Missing game-history.css")
                        .toExternalForm());

        root.setPadding(new Insets(24));

        root.setId("game-history-screen");

        leaderboardButton.setId("history-leaderboard");

        Label eyebrow = label(
                "GIRAFFES LUDO  /  MATCH ARCHIVE",
                "hero-eyebrow");

        Label title = label(
                "Game History", "history-title");

        Label subtitle = label(
                "Every match has a story. Revisit your completed games.",
                "history-muted");

        subtitle.setWrapText(true);

        VBox headings = new VBox(
                4, eyebrow, title, subtitle);

        HBox.setHgrow(headings, Priority.ALWAYS);

        // Header with Leaderboard and Back navigation.
        HBox header = new HBox(
                16,
                headings,
                leaderboardButton,
                backButton);

        header.setAlignment(Pos.CENTER_LEFT);

        VBox totalCard = stat(
                "COMPLETED GAMES",
                total,
                "All saved matches",
                "history-stat-pink");

        VBox winnerCard = stat(
                "LATEST WINNER",
                winner,
                "Most recent completed game",
                "history-stat-gold");

        VBox fastestCard = stat(
                "FASTEST GAME",
                fastest,
                "Shortest saved duration",
                "history-stat-purple");

        HBox stats = new HBox(
                12,
                totalCard,
                winnerCard,
                fastestCard);

        search.setPromptText("Search player names...");

        search.setId("history-search");

        search.getStyleClass().add("history-input");

        search.setMinWidth(110);

        HBox.setHgrow(search, Priority.ALWAYS);

        difficulty.getItems().addAll(
                "All levels",
                "Easy",
                "Medium",
                "Hard");

        difficulty.setValue("All levels");

        difficulty.getStyleClass().add("history-input");

        difficulty.setId("history-difficulty");

        difficulty.setPrefWidth(135);

        HBox filters = new HBox(
                10,
                search,
                difficulty,
                refreshButton);

        filters.setAlignment(Pos.CENTER_LEFT);

        search.textProperty().addListener(
                (obs, old, value) -> applyFilters());

        difficulty.valueProperty().addListener(
                (obs, old, value) -> applyFilters());

        configureTable();

        Label section = label(
                "Completed matches",
                "history-section-title");

        Region spacer = new Region();

        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox tableHeading = new HBox(
                10,
                section,
                spacer,
                count);

        tableHeading.setAlignment(Pos.CENTER_LEFT);

        feedback.setWrapText(true);

        feedback.setVisible(false);

        feedback.managedProperty().bind(
                feedback.visibleProperty());

        VBox content = new VBox(
                14,
                header,
                stats,
                filters,
                tableHeading,
                table,
                feedback);

        content.getStyleClass().add("history-card");

        content.setMaxWidth(1170);
        content.setMaxHeight(660);

        content.setMinWidth(0);
        content.setMinHeight(0);

        VBox.setVgrow(table, Priority.ALWAYS);

        root.getChildren().add(content);

        root.sceneProperty().addListener(
                (obs, old, scene) -> {

                    if (scene != null) {

                        entrance(content, 0, 360, 10);

                        entrance(totalCard, 70, 300, 8);

                        entrance(winnerCard, 125, 300, 8);

                        entrance(fastestCard, 180, 300, 8);
                    }
                });

        applyFilters();
    }

    /**
     * Configures the completed games table.
     */
    private void configureTable() {

        table.setId("history-table");

        table.getStyleClass().add("history-table");

        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);

        table.setFixedCellSize(46);

        table.setMinHeight(100);

        table.setPrefHeight(315);

        table.setEditable(false);

        TableColumn<GameHistoryRecord, Long> id =
                column(
                        "Game #",
                        55,
                        70,
                        GameHistoryRecord::gameId);

        TableColumn<GameHistoryRecord, String> level =
                column(
                        "Difficulty",
                        70,
                        95,
                        r -> displayLevel(
                                r.difficulty().name()));

        level.setCellFactory(
                col -> styledCell("level"));

        TableColumn<GameHistoryRecord,
                java.time.LocalDateTime> date =
                column(
                        "Completed at",
                        130,
                        180,
                        GameHistoryRecord::completedAt);

        date.setCellFactory(
                col -> formattedCell(
                        value -> DATE.format(value)));

        table.getColumns().add(id);
        table.getColumns().add(level);
        table.getColumns().add(date);

        String[] ranks = {
                "1st place",
                "2nd place",
                "3rd place",
                "4th place"
        };

        for (int i = 0; i < ranks.length; i++) {

            final int position = i + 1;

            TableColumn<GameHistoryRecord, String> rank =
                    column(
                            ranks[i],
                            76,
                            125,
                            r -> r.playerNameAt(position));

            rank.setCellFactory(
                    col -> styledCell(
                            "rank-" + position));

            table.getColumns().add(rank);
        }

        TableColumn<GameHistoryRecord, Duration> duration =
                column(
                        "Duration",
                        78,
                        110,
                        GameHistoryRecord::duration);

        duration.setCellFactory(
                col -> formattedCell(
                        GameHistoryView::formatDuration));

        table.getColumns().add(duration);

        SortedList<GameHistoryRecord> sorted =
                new SortedList<>(filtered);

        sorted.comparatorProperty().bind(
                table.comparatorProperty());

        table.setItems(sorted);

        date.setSortType(
                TableColumn.SortType.DESCENDING);

        id.setSortType(
                TableColumn.SortType.DESCENDING);

        table.getSortOrder().setAll(
                List.of(date, id));

        Label symbol = label(
                "★", "history-empty-icon");

        emptyText.setWrapText(true);

        emptyText.setAlignment(Pos.CENTER);

        VBox placeholder = new VBox(
                8,
                symbol,
                emptyTitle,
                emptyText);

        placeholder.setAlignment(Pos.CENTER);

        placeholder.setPadding(new Insets(16));

        table.setPlaceholder(placeholder);
    }

    private static <T>
            TableColumn<GameHistoryRecord, T> column(
                    String title,
                    double min,
                    double pref,
                    Function<GameHistoryRecord, T> getter) {

        TableColumn<GameHistoryRecord, T> col =
                new TableColumn<>(title);

        col.setMinWidth(min);

        col.setPrefWidth(pref);

        col.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(
                        getter.apply(cell.getValue())));

        col.setReorderable(false);

        return col;
    }

    private static <T>
            TableCell<GameHistoryRecord, T> formattedCell(
                    Function<T, String> format) {

        return new TableCell<>() {

            @Override
            protected void updateItem(
                    T value, boolean empty) {

                super.updateItem(value, empty);

                String text =
                        empty || value == null
                                ? null
                                : format.apply(value);

                setText(text);

                setTooltip(
                        text == null
                                ? null
                                : new Tooltip(text));
            }
        };
    }

    private static TableCell<GameHistoryRecord, String>
            styledCell(String kind) {

        return new TableCell<>() {

            private final Label pill = new Label();

            {
                pill.setMinWidth(0);

                pill.prefWidthProperty().bind(
                        javafx.beans.binding.Bindings.max(
                                0,
                                widthProperty().subtract(18)));
            }

            @Override
            protected void updateItem(
                    String value, boolean empty) {

                super.updateItem(value, empty);

                setText(null);

                setGraphic(null);

                setTooltip(null);

                if (empty
                        || value == null
                        || value.isEmpty()) {
                    return;
                }

                pill.setText(value);

                pill.setMaxWidth(Double.MAX_VALUE);

                pill.getStyleClass().setAll(
                        "history-pill",
                        "history-" +
                        (kind.equals("level")
                                ? value.toLowerCase(Locale.ROOT)
                                : kind));

                setGraphic(pill);

                setTooltip(new Tooltip(value));
            }
        };
    }

    /**
     * Called by the controller after reading the history file.
     */
    public void setRecords(
            List<GameHistoryRecord> history) {

        loadFailed = false;

        feedback.setVisible(false);

        records.setAll(history);

        total.setText(
                Integer.toString(history.size()));

        String latest = history.stream()
                .max(Comparator
                        .comparing(
                                GameHistoryRecord::completedAt)
                        .thenComparingLong(
                                GameHistoryRecord::gameId))
                .map(r -> r.playerNameAt(1))
                .orElse("—");

        winner.setText(latest);

        winner.setTooltip(
                new Tooltip(latest));

        fastest.setText(
                history.stream()
                        .map(GameHistoryRecord::duration)
                        .min(Duration::compareTo)
                        .map(GameHistoryView::formatDuration)
                        .orElse("—"));

        applyFilters();
    }

    /**
     * Displays a history loading error.
     */
    public void showError(String message) {

        setRecords(List.of());

        loadFailed = true;

        feedback.setText(message);

        feedback.setVisible(true);

        total.setText("—");

        applyFilters();
    }

    /**
     * Filters completed games by player name and difficulty.
     */
    private void applyFilters() {

        String query = search.getText() == null
                ? ""
                : search.getText()
                        .trim()
                        .toLowerCase(Locale.ROOT);

        String level = difficulty.getValue();

        filtered.setPredicate(r ->
                (level == null
                        || level.equals("All levels")
                        || r.difficulty().name()
                                .equalsIgnoreCase(level))
                &&
                (query.isEmpty()
                        || r.ranking().stream()
                                .anyMatch(name ->
                                        name.toLowerCase(
                                                Locale.ROOT)
                                                .contains(query))));

        count.setText(
                loadFailed
                        ? "History unavailable"
                        : filtered.size()
                                + " of "
                                + records.size()
                                + " games");

        emptyTitle.setText(
                loadFailed
                        ? "Unable to load history"
                        : records.isEmpty()
                                ? "No completed games yet"
                                : "No matching games");

        emptyText.setText(
                loadFailed
                        ? "Try Refresh after checking the history file."
                        : records.isEmpty()
                                ? "Finish a match and its results will appear here."
                                : "Try a different name or difficulty.");
    }

    /**
     * Creates a statistics card.
     */
    private static VBox stat(
            String heading,
            Label value,
            String caption,
            String css) {

        value.setMaxWidth(Double.MAX_VALUE);

        Label detail = label(
                caption,
                "history-stat-caption");

        VBox card = new VBox(
                4,
                label(heading, "history-stat-label"),
                value,
                detail);

        card.getStyleClass().addAll(
                "history-stat", css);

        card.setMinWidth(0);

        card.setPrefWidth(250);

        card.setMaxWidth(Double.MAX_VALUE);

        HBox.setHgrow(card, Priority.ALWAYS);

        return card;
    }

    private static Button button(
            String text, String style) {

        Button button = new Button(text);

        button.getStyleClass().addAll(
                "menu-button",
                style,
                "history-button");

        UiEffects.interactive(button);

        return button;
    }

    private static Label label(
            String text, String style) {

        Label label = new Label(text);

        label.getStyleClass().add(style);

        return label;
    }

    /**
     * Applies fade and slide entrance animations.
     */
    private static void entrance(
            Node node,
            double delay,
            double duration,
            double distance) {

        node.setOpacity(0);

        node.setTranslateY(distance);

        FadeTransition fade =
                new FadeTransition(
                        Motion.ms(duration), node);

        fade.setToValue(1);

        TranslateTransition slide =
                new TranslateTransition(
                        Motion.ms(duration), node);

        slide.setToY(0);

        ParallelTransition transition =
                new ParallelTransition(fade, slide);

        transition.setDelay(Motion.ms(delay));

        transition.play();
    }

    private static String displayLevel(String name) {

        return name.substring(0, 1)
                + name.substring(1)
                        .toLowerCase(Locale.ROOT);
    }

    private static String formatDuration(
            Duration duration) {

        long s = duration.getSeconds();

        return String.format(
                Locale.ROOT,
                "%02d:%02d:%02d",
                s / 3600,
                (s / 60) % 60,
                s % 60);
    }

    public Parent getRoot() {
        return root;
    }

    public Button getBackButton() {
        return backButton;
    }

    public Button getRefreshButton() {
        return refreshButton;
    }

    /**
     * Provides access to the Leaderboard navigation button.
     */
    public Button getLeaderboardButton() {
        return leaderboardButton;
    }
}