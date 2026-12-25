package View;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import Model.SoloMatchRepository.Result;
import Model.SoloDifficulty;
import Model.GameDifficulty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/** Human-only solo match records, intentionally not part of multiplayer rankings. */
public final class SoloHistoryView {
    private final StackPane root;
    private final Button back = Theme.secondary("Back");
    private final TextField name = Theme.styled(new TextField(), "pg-field");
    private final ComboBox<String> skill = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ComboBox<String> board = Theme.styled(new ComboBox<>(), "pg-combo");
    private final TableView<Result> table = new TableView<>();
    private final Label played = Theme.label("0", "pg-title");
    private final Label wins = Theme.label("0", "pg-title");
    private final Label rate = Theme.label("—", "pg-title");
    private final List<Result> records;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    public SoloHistoryView(List<Result> results, String warning) {
        records = List.copyOf(results);
        VBox titles = new VBox(5, Theme.label("Solo History", "pg-title"),
                SoloLook.wrap("Your completed games against Gigi, separate from multiplayer.", "pg-body"));
        HBox.setHgrow(titles, Priority.ALWAYS);
        HBox header = new HBox(16, titles, back);
        header.setAlignment(Pos.CENTER_LEFT);
        VBox playedCard = metric("Matches", played);
        VBox winsCard = metric("Wins", wins);
        VBox rateCard = metric("Win rate", rate);
        HBox metrics = new HBox(12, playedCard, winsCard, rateCard);

        name.setPromptText("Search nickname");
        name.setId("solo-history-search");
        skill.getItems().add("All opponent skills");
        for (SoloDifficulty s : SoloDifficulty.values()) skill.getItems().add(s.toString());
        skill.setValue(skill.getItems().get(0));
        board.getItems().add("All boards");
        for (GameDifficulty b : GameDifficulty.values()) board.getItems().add(b.name());
        board.setValue(board.getItems().get(0));
        HBox.setHgrow(name, Priority.ALWAYS);
        HBox filters = new HBox(12, name, skill, board);
        filters.setAlignment(Pos.CENTER_LEFT);
        table.setId("solo-history-table");
        table.setPlaceholder(new Label("No completed matches match these filters."));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPrefHeight(330);
        addColumn("Player", Result::nickname);
        addColumn("Board", r -> r.board().name());
        addColumn("Gigi's skill", r -> r.skill().toString());
        addColumn("Result", r -> r.won() ? "Won" : "Lost");
        addColumn("Time", r -> GameResultsView.formatDuration(r.duration()));
        addColumn("Played", r -> DATE.withZone(ZoneId.systemDefault()).format(r.completedAt()));

        name.textProperty().addListener((o, before, after) -> refresh());
        skill.valueProperty().addListener((o, before, after) -> refresh());
        board.valueProperty().addListener((o, before, after) -> refresh());
        VBox card = SoloLook.card(12, filters, table);
        VBox content = new VBox(16, header);
        if (warning != null) content.getChildren().add(SoloLook.wrap(warning, "pg-body"));
        content.getChildren().addAll(metrics, card);
        root = SoloLook.screen(content);
        refresh();
    }

    private VBox metric(String title, Label value) {
        VBox card = SoloLook.card(5, Theme.label(title, "pg-caption"), value);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private void addColumn(String title, java.util.function.Function<Result, String> value) {
        TableColumn<Result, String> col = new TableColumn<>(title);
        col.setCellValueFactory(item -> new ReadOnlyStringWrapper(value.apply(item.getValue())));
        table.getColumns().add(col);
    }

    private void refresh() {
        String query = name.getText().trim().toLowerCase(Locale.ROOT);
        List<Result> visible = records.stream()
                .filter(r -> r.nickname().toLowerCase(Locale.ROOT).contains(query))
                .filter(r -> skill.getSelectionModel().getSelectedIndex() <= 0 || r.skill().toString().equals(skill.getValue()))
                .filter(r -> board.getSelectionModel().getSelectedIndex() <= 0 || r.board().name().equals(board.getValue()))
                .toList();
        table.getItems().setAll(visible);
        long won = visible.stream().filter(Result::won).count();
        played.setText(Integer.toString(visible.size()));
        wins.setText(Long.toString(won));
        rate.setText(visible.isEmpty() ? "—" : Math.round(100.0 * won / visible.size()) + "%");
    }

    public Parent getRoot() { return root; }
    public Button getBackButton() { return back; }
}
