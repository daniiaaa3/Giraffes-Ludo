package View;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import Model.GameDifficulty;
import Model.MatchReview;
import Model.MatchReview.Recording;
import Model.MatchReview.Summary;
import Model.MatchReviewAnalysis;
import Model.MatchReviewRepository;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/**
 * Archive browser for recorded standard, solo and tournament games.
 * Only selected recordings are decoded during ordinary browsing.
 */
public final class MatchReviewArchiveView {
    private final MatchReviewRepository repository;
    private final StackPane root;
    private final TableView<Summary> table = new TableView<>();
    private final TextField search = Theme.styled(new TextField(), "pg-field");
    private final ComboBox<String> mode = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ComboBox<String> board = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ComboBox<String> completeness = Theme.styled(new ComboBox<>(), "pg-combo");
    private final Label count = Theme.label("0", "pg-title");
    private final Label events = Theme.label("0", "pg-title");
    private final Label players = Theme.label("0", "pg-title");
    private final Label selectedInfo = SoloLook.wrap("Select a match to study its real moves.", "pg-body");
    private final Label notice = SoloLook.wrap("", "pg-caption");
    private final Button open = Theme.primary("Open replay");
    private final Button analysis = Theme.secondary("Match analysis");
    private final Button delete = Theme.ghost("Delete recording");
    private final Button export = Theme.secondary("Export events");
    private final Button profiles = Theme.secondary("Learning trends");
    private final Button refresh = Theme.secondary("Refresh");
    private final ProgressIndicator progress = new ProgressIndicator();
    private List<Summary> all = List.of();
    private boolean busy;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
            .withZone(ZoneId.systemDefault());

    public MatchReviewArchiveView(MatchReviewRepository repository, Runnable back) {
        this.repository = Objects.requireNonNull(repository);
        Objects.requireNonNull(back);
        Label title = Theme.label("Match Replay & Strategy Lab", "pg-title");
        Label subtitle = SoloLook.wrap("Watch completed matches, study choices and practice another move.",
                "pg-body");
        VBox heading = new VBox(5, title, subtitle);
        HBox.setHgrow(heading, Priority.ALWAYS);
        Button menu = Theme.secondary("Main Menu");
        menu.setOnAction(e -> back.run());
        HBox header = new HBox(12, heading, menu);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox cards = new HBox(12, metric("Recordings", count), metric("Recorded events", events),
                metric("Human players", players));
        configureFilters();
        HBox filters = new HBox(10, search, mode, board, completeness);
        filters.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(search, Priority.ALWAYS);

        configureTable();
        HBox firstActions = new HBox(10, open, analysis, export);
        firstActions.setAlignment(Pos.CENTER_LEFT);
        HBox secondaryActions = new HBox(10, profiles, refresh, new Region(), delete);
        HBox.setHgrow(secondaryActions.getChildren().get(2), Priority.ALWAYS);
        secondaryActions.setAlignment(Pos.CENTER_LEFT);
        progress.setMaxSize(24, 24);
        progress.setVisible(false);
        progress.managedProperty().bind(progress.visibleProperty());
        HBox loading = new HBox(10, progress, notice);
        loading.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(notice, Priority.ALWAYS);
        VBox listCard = SoloLook.card(12, filters, table, selectedInfo, firstActions,
                secondaryActions, loading);
        root = SoloLook.screen(new VBox(16, header, cards, listCard));
        open.setId("open-match-replay");
        analysis.setId("open-match-analysis");
        profiles.setId("open-review-trends");
        export.setId("export-review-events");
        delete.setId("delete-match-review");
        open.setOnAction(e -> openSelected(false));
        analysis.setOnAction(e -> openSelected(true));
        delete.setOnAction(e -> deleteSelected());
        export.setOnAction(e -> exportSelected());
        profiles.setOnAction(e -> loadProfiles());
        refresh.setOnAction(e -> reload());
        reload();
    }

    private VBox metric(String title, Label value) {
        VBox card = SoloLook.card(5, Theme.label(title, "pg-caption"), value);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private void configureFilters() {
        search.setPromptText("Search players or match");
        search.setId("review-search");
        search.setMinWidth(130);
        mode.getItems().add("All modes");
        for (MatchReview.Mode m : MatchReview.Mode.values()) mode.getItems().add(m.toString());
        mode.getSelectionModel().selectFirst();
        board.getItems().add("All boards");
        for (GameDifficulty b : GameDifficulty.values()) board.getItems().add(b.name());
        board.getSelectionModel().selectFirst();
        completeness.getItems().setAll("All recordings", "Full games", "Resumed / shortened");
        completeness.getSelectionModel().selectFirst();
        search.textProperty().addListener((o, a, b) -> filter());
        mode.valueProperty().addListener((o, a, b) -> filter());
        board.valueProperty().addListener((o, a, b) -> filter());
        completeness.valueProperty().addListener((o, a, b) -> filter());
    }

    private void configureTable() {
        table.setId("review-archive-table");
        table.setPrefHeight(315);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No recordings match these filters."));
        add("Match", 170, Summary::title);
        add("Players", 190, Summary::playerNames);
        add("Board", 75, s -> s.board().name());
        add("Winner", 100, s -> s.winner().name());
        add("Events", 70, s -> Integer.toString(s.frameCount()));
        add("Played", 150, s -> DATE.format(s.completedAt()));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> updateSelection());
        table.setRowFactory(ignored -> {
            TableRow<Summary> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty() && !busy) {
                    table.getSelectionModel().select(row.getItem());
                    openSelected(false);
                }
            });
            return row;
        });
    }

    private void add(String name, int width, Function<Summary, String> get) {
        TableColumn<Summary, String> column = new TableColumn<>(name);
        column.setPrefWidth(width);
        column.setCellValueFactory(row -> new ReadOnlyStringWrapper(get.apply(row.getValue())));
        table.getColumns().add(column);
    }

    private void reload() {
        if (busy) return;
        try {
            MatchReviewRepository.Catalog catalog = repository.list();
            all = catalog.matches();
            notice.setText(catalog.unreadable() > 0
                    ? catalog.unreadable() + " damaged recording summaries could not be displayed."
                    : "New completed matches are archived automatically. Older matches cannot be reconstructed.");
        } catch (IOException | RuntimeException error) {
            all = List.of();
            notice.setText("The replay archive is unavailable. Existing game history was not modified.");
        }
        filter();
    }

    private void filter() {
        Summary previous = table.getSelectionModel().getSelectedItem();
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        List<Summary> visible = all.stream()
                .filter(s -> (s.title() + " " + s.playerNames()).toLowerCase(Locale.ROOT).contains(query))
                .filter(s -> mode.getSelectionModel().getSelectedIndex() <= 0
                        || s.mode().toString().equals(mode.getValue()))
                .filter(s -> board.getSelectionModel().getSelectedIndex() <= 0
                        || s.board().name().equals(board.getValue()))
                .filter(s -> switch (completeness.getSelectionModel().getSelectedIndex()) {
                    case 1 -> !s.resumed() && !s.truncated();
                    case 2 -> s.resumed() || s.truncated();
                    default -> true;
                })
                .sorted(Comparator.comparing(Summary::completedAt).reversed()).toList();
        table.getItems().setAll(visible);
        if (previous != null) visible.stream().filter(s -> s.id().equals(previous.id())).findFirst()
                .ifPresent(s -> table.getSelectionModel().select(s));
        count.setText(Integer.toString(visible.size()));
        events.setText(Long.toString(visible.stream().mapToLong(Summary::frameCount).sum()));
        long humanCount = visible.stream().flatMap(s -> java.util.stream.IntStream
                        .range(0, s.players().size()).filter(i -> !s.isComputer(i))
                        .mapToObj(i -> s.players().get(i).name().toLowerCase(Locale.ROOT)))
                .distinct().count();
        players.setText(Long.toString(humanCount));
        updateSelection();
    }

    private void setBusy(boolean value) {
        busy = value;
        progress.setVisible(value);
        table.setDisable(value);
        search.setDisable(value);
        mode.setDisable(value);
        board.setDisable(value);
        completeness.setDisable(value);
        refresh.setDisable(value);
        updateSelection();
    }

    private void updateSelection() {
        Summary s = table.getSelectionModel().getSelectedItem();
        boolean unavailable = s == null || busy;
        open.setDisable(unavailable);
        analysis.setDisable(unavailable);
        export.setDisable(unavailable);
        delete.setDisable(unavailable);
        profiles.setDisable(busy || table.getItems().isEmpty());
        selectedInfo.setText(s == null ? "Select a match to study its real moves."
                : s.completeness() + " · " + GameResultsView.formatDuration(s.duration())
                 + " · " + s.frameCount() + " events · Winner: " + s.winner().name());
    }

    /**
     * Decode and verify in a background task. A navigation away from the
     * archive while loading must not unexpectedly reopen the old screen.
     */
    private void loadSelected(java.util.function.Consumer<Recording> action) {
        Summary s = table.getSelectionModel().getSelectedItem();
        if (s == null || busy) return;
        Scene scene = root.getScene();
        setBusy(true);
        notice.setText("Opening the recorded match...");
        Task<Recording> task = new Task<>() {
            @Override protected Recording call() throws IOException {
                return repository.load(s.id()).orElseThrow(() -> new IOException("Recording no longer exists."));
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false);
            if (scene != null && scene.getRoot() == root) {
                notice.setText("Recording opened.");
                action.accept(task.getValue());
            }
        });
        task.setOnFailed(e -> {
            setBusy(false);
            notice.setText("Could not open this recording. Other matches and saved games were not changed.");
        });
        launch(task, "giraffes-review-load");
    }

    private static void launch(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    private void openSelected(boolean showStats) {
        loadSelected(recording -> {
            Scene scene = root.getScene();
            if (scene == null) return;
            Runnable back = () -> scene.setRoot(root);
            MatchReviewView replay = new MatchReviewView(recording, back,
                    GameThemeStyler.themeOf(scene.getWindow()));
            if (showStats) replay.showAnalysis(scene);
            else scene.setRoot(replay.getRoot());
        });
    }

    private record TrendResult(List<MatchReviewAnalysis.Profile> profiles, int unavailable) {}

    private void loadProfiles() {
        if (busy) return;
        Scene scene = root.getScene();
        List<Summary> visible = List.copyOf(table.getItems());
        setBusy(true);
        notice.setText("Analyzing the current filtered recordings...");
        Task<TrendResult> task = new Task<>() {
            @Override protected TrendResult call() {
                List<Recording> recordings = new ArrayList<>();
                int unavailable = 0;
                for (Summary summary : visible) {
                    try {
                        var recording = repository.load(summary.id());
                        if (recording.isPresent()) recordings.add(recording.get());
                        else unavailable++;
                    } catch (IOException | RuntimeException error) {
                        unavailable++;
                    }
                }
                return new TrendResult(MatchReviewAnalysis.profiles(recordings), unavailable);
            }
        };
        task.setOnSucceeded(e -> {
            setBusy(false);
            if (scene != null && scene.getRoot() == root) {
                TrendResult result = task.getValue();
                MatchReviewStatsView trends = MatchReviewStatsView.trends(result.profiles(),
                        result.unavailable(), () -> scene.setRoot(root));
                scene.setRoot(trends.getRoot());
            }
        });
        task.setOnFailed(e -> {
            setBusy(false);
            notice.setText("Learning trends could not be calculated.");
        });
        launch(task, "giraffes-review-analysis");
    }

    private void deleteSelected() {
        Summary selected = table.getSelectionModel().getSelectedItem();
        if (selected == null || busy) return;
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION);
        if (root.getScene() != null && root.getScene().getWindow() != null) {
            confirmation.initOwner(root.getScene().getWindow());
        }
        confirmation.setTitle("Delete recording");
        confirmation.setHeaderText("Delete this replay?");
        confirmation.setContentText("The match result, save slots and learning progress will not be removed.");
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        try {
            repository.delete(selected.id());
            reload();
            notice.setText("Recording deleted.");
        } catch (IOException error) {
            notice.setText("Could not delete the recording. Please try again.");
        }
    }

    private void exportSelected() {
        loadSelected(recording -> exportCsv(root.getScene().getWindow(),
                "Giraffes-replay-" + recording.summary().id() + ".csv",
                MatchReviewAnalysis.exportEvents(recording), notice));
    }

    static void exportCsv(Window owner, String suggested, String content, Label notice) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export to CSV");
        chooser.setInitialFileName(suggested);
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV spreadsheet", "*.csv"));
        File file = chooser.showSaveDialog(owner);
        if (file == null) return;
        try {
            Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
            notice.setText("CSV exported to " + file.getName());
        } catch (IOException | SecurityException error) {
            notice.setText("The CSV could not be saved. Choose a writable folder.");
        }
    }

    public Parent getRoot() { return root; }
}
