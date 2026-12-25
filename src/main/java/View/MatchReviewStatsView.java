package View;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.IntConsumer;

import Model.GameDifficulty;
import Model.MatchReview;
import Model.MatchReview.Recording;
import Model.MatchReviewAnalysis;
import Model.MatchReviewAnalysis.PlayerMetrics;
import Model.MatchReviewAnalysis.Profile;
import Model.QuestionDifficulty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Educational match analytics, using observed events rather than inferring
 * performance from the final winner alone. Gigi's stats can be inspected
 * inside a replay but are explicitly excluded from human trends.
 */
public final class MatchReviewStatsView {
    private final StackPane root;

    public MatchReviewStatsView(Recording recording, IntConsumer jumpTo, Runnable back) {
        Objects.requireNonNull(recording);
        Objects.requireNonNull(jumpTo);
        List<PlayerMetrics> stats = MatchReviewAnalysis.summarize(recording);
        VBox content = new VBox(14);
        Label subtitle = SoloLook.wrap(recording.summary().playerNames() + " · "
                + recording.summary().completeness() + " · "
                + GameResultsView.formatDuration(recording.summary().duration()), "pg-body");
        content.getChildren().add(header("Match analysis", subtitle, "Back to replay", back));

        // One row per seat displays exact counts; this is not a ranking
        // that changes the original history or tournament standings.
        VBox overview = SoloLook.card(10, Theme.label("Match overview", "pg-heading"));
        for (PlayerMetrics p : stats) {
            var entry = recording.summary().players().get(p.seat());
            HBox seat = new HBox(10,
                    AvatarImages.portrait(entry.avatar(), 40, PlayerPalette.hex(entry.color())),
                    Theme.label(p.placement() + ". " + p.nickname()
                            + (p.computer() ? " · Computer" : ""), "pg-body"),
                    new Region(),
                    SoloLook.wrap(p.captures() + " captures · " + p.piecesHome() + " home · "
                            + p.questions() + " answers", "pg-caption"));
            HBox.setHgrow(seat.getChildren().get(2), Priority.ALWAYS);
            seat.setAlignment(Pos.CENTER_LEFT);
            seat.setPadding(new Insets(6, 8, 6, 8));
            seat.getStyleClass().add("pg-card-soft");
            overview.getChildren().add(seat);
        }
        content.getChildren().add(overview);

        ComboBox<Integer> person = Theme.styled(new ComboBox<>(), "pg-combo");
        person.getItems().setAll(java.util.stream.IntStream.range(0, stats.size()).boxed().toList());
        person.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Integer seat) {
                if (seat == null) return "";
                PlayerMetrics p = stats.get(seat);
                return p.nickname() + (p.computer() ? " · Computer" : "");
            }
            @Override public Integer fromString(String ignored) { return 0; }
        });
        person.setValue(0);
        person.setId("review-analysis-player");
        HBox selection = new HBox(12, Theme.label("Inspect a player", "pg-heading"), person);
        selection.setAlignment(Pos.CENTER_LEFT);
        content.getChildren().add(selection);
        VBox panels = new VBox(12);
        content.getChildren().add(panels);

        Runnable refresh = () -> {
            PlayerMetrics p = stats.get(person.getValue());
            panels.getChildren().clear();
            HBox metrics = new HBox(12, metric("Quiz accuracy", percentage(p.quizAccuracy()),
                            p.rightAnswers() + " / " + p.questions() + " answers"),
                    metric("Advisor agreement", percentage(p.advisorAgreement()),
                            p.advisorMatches() + " / " + p.meaningfulDecisions() + " choices"),
                    metric("Captures", Integer.toString(p.captures()), p.timesCaptured() + " times captured"));
            panels.getChildren().add(metrics);
            VBox dice = diceSection(p);
            VBox decisions = decisionSection(p);
            HBox row = new HBox(12, dice, decisions);
            HBox.setHgrow(dice, Priority.ALWAYS);
            HBox.setHgrow(decisions, Priority.ALWAYS);
            row.setAlignment(Pos.TOP_CENTER);
            panels.getChildren().add(row);
            VBox quiz = quizSection(p);
            VBox highlights = highlightsSection(recording, p.seat(), jumpTo);
            panels.getChildren().add(quiz);
            panels.getChildren().add(highlights);
            VBox coach = new VBox(7, Theme.label("Gigi's study suggestions", "pg-heading"));
            for (String tip : MatchReviewAnalysis.studyTips(p)) {
                coach.getChildren().add(SoloLook.wrap(tip, "pg-body"));
            }
            HBox advice = new HBox(14, SoloLook.mascot(74, 136, false), coach);
            advice.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(coach, Priority.ALWAYS);
            panels.getChildren().add(SoloLook.card(9, advice,
                    SoloLook.wrap("The balanced advisor compares immediate legal consequences. "
                            + "A different choice is not necessarily a mistake.", "pg-caption")));
        };
        person.valueProperty().addListener((o, a, b) -> { if (b != null) refresh.run(); });
        refresh.run();
        root = SoloLook.screen(content);
    }

    private static VBox diceSection(PlayerMetrics p) {
        VBox section = SoloLook.card(10, Theme.label("Recorded Steps dice", "pg-heading"));
        section.setMaxWidth(Double.MAX_VALUE);
        HBox figures = new HBox(9);
        for (int i = 0; i < 6; i++) {
            int count = p.dieFaces().get(i);
            VBox face = new VBox(5, Theme.label(Integer.toString(i + 1), "pg-heading"));
            Label number = Theme.label(Integer.toString(count), "pg-caption");
            face.getChildren().add(number);
            face.setAlignment(Pos.CENTER);
            face.setStyle("-fx-background-color:#FFF6FA;-fx-background-radius:10;-fx-border-color:#E5CFD9;-fx-border-radius:10;");
            face.setPadding(new Insets(7, 9, 7, 9));
            face.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(face, Priority.ALWAYS);
            figures.getChildren().add(face);
        }
        section.getChildren().add(figures);
        int rolls = p.rolls() + p.specialRolls();
        for (int i = 0; i < 6; i++) {
            section.getChildren().add(bar("Face " + (i + 1), p.dieFaces().get(i), rolls));
        }
        section.getChildren().addAll(
                keyValue("Ordinary rolls", Integer.toString(p.rolls())),
                keyValue("Surprise rolls", Integer.toString(p.specialRolls())),
                keyValue("Sixes rolled", Integer.toString(p.sixes())),
                keyValue("No-move passes", Integer.toString(p.noMoveRolls())),
                keyValue("Third-six forfeits", Integer.toString(p.thirdSixes())),
                keyValue("Average Steps", p.averageStepsRoll().isPresent()
                        ? String.format(Locale.ROOT, "%.2f", p.averageStepsRoll().getAsDouble()) : "—"));
        return section;
    }

    private static VBox decisionSection(PlayerMetrics p) {
        VBox section = SoloLook.card(10, Theme.label("Strategic decisions", "pg-heading"),
                keyValue("Completed turns", Integer.toString(p.turns())),
                keyValue("Piece moves", Integer.toString(p.movements())),
                keyValue("Spaces advanced", Integer.toString(p.spacesAdvanced())),
                keyValue("Backward movement", Integer.toString(p.spacesBackward())),
                keyValue("Castle releases", Integer.toString(p.releases())),
                keyValue("Pieces reached home", Integer.toString(p.piecesHome())),
                keyValue("Protected choices", Integer.toString(p.protectedChoices())),
                keyValue("Potentially exposed moves", Integer.toString(p.riskySelections())),
                keyValue("Safer alternative existed", Integer.toString(p.avoidableRisks())),
                keyValue("Other capture option existed", Integer.toString(p.missedCaptures())),
                keyValue("Other finishing option existed", Integer.toString(p.missedFinishes())),
                keyValue("Surprise events", Integer.toString(p.surprises())),
                keyValue("Timed-out turns", Integer.toString(p.timeouts())));
        section.setMaxWidth(Double.MAX_VALUE);
        return section;
    }

    private static VBox quizSection(PlayerMetrics p) {
        VBox box = SoloLook.card(10, Theme.label("Questions by difficulty", "pg-heading"));
        for (QuestionDifficulty difficulty : QuestionDifficulty.values()) {
            var q = p.quizByDifficulty().get(difficulty);
            box.getChildren().add(bar(difficulty.name(), q.correct(), q.attempts()));
        }
        if (p.computer()) {
            box.getChildren().add(SoloLook.wrap("These are simulated Gigi answers. They do not count as learning progress.", "pg-caption"));
        }
        return box;
    }

    private static VBox highlightsSection(Recording recording, int seat, IntConsumer jump) {
        VBox box = SoloLook.card(9, Theme.label("Review important moments", "pg-heading"));
        List<MatchReviewAnalysis.Highlight> highlights = MatchReviewAnalysis.highlights(recording, seat, 10);
        if (highlights.isEmpty()) {
            box.getChildren().add(SoloLook.wrap("No highlighted moments for this player.", "pg-body"));
        }
        for (var item : highlights) {
            VBox labels = new VBox(3, Theme.label(item.kind() + " · Event " + (item.index() + 1), "pg-body"),
                    SoloLook.wrap(item.description(), "pg-caption"));
            HBox.setHgrow(labels, Priority.ALWAYS);
            Button go = Theme.secondary("Open event");
            go.setOnAction(e -> jump.accept(item.index()));
            HBox row = new HBox(12, labels, go);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("pg-card-soft");
            row.setPadding(new Insets(9));
            box.getChildren().add(row);
        }
        return box;
    }

    /**
     * Across-match trends operate on only the archive's selected filters;
     * they exclude the computer and count actual human nicknames, with the
     * same distinct-nickname assumption used by Learning Lab.
     */
    public static MatchReviewStatsView trends(List<Profile> profiles, int unavailable, Runnable back) {
        return new MatchReviewStatsView(profiles, unavailable, back);
    }

    private MatchReviewStatsView(List<Profile> profiles, int unavailable, Runnable back) {
        List<Profile> records = List.copyOf(profiles);
        VBox content = new VBox(14);
        content.getChildren().add(header("Learning trends",
                SoloLook.wrap("Human-only performance across the filtered recorded matches.", "pg-body"),
                "Back to archive", back));
        TextField search = Theme.styled(new TextField(), "pg-field");
        search.setPromptText("Find a nickname");
        search.setId("review-trend-search");
        Label notice = SoloLook.wrap(unavailable == 0
                ? "Counts reflect observed replay events, not all historical matches."
                : unavailable + " recordings could not be analyzed. Results use the available recordings.", "pg-caption");
        Button export = Theme.secondary("Export profiles");
        export.setId("export-trend-profiles");
        HBox filters = new HBox(10, search, export);
        HBox.setHgrow(search, Priority.ALWAYS);

        TableView<Profile> table = new TableView<>();
        table.setId("review-trends-table");
        table.setPrefHeight(260);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        column(table, "Player", p -> p.nickname());
        column(table, "Matches", p -> Integer.toString(p.matches()));
        column(table, "Wins", p -> Integer.toString(p.wins()));
        column(table, "Win rate", p -> percentage(p.winRate()));
        column(table, "Quiz accuracy", p -> percentage(p.accuracy()));
        column(table, "Advisor agreement", p -> percentage(p.advisorAgreement()));
        column(table, "Captures", p -> Integer.toString(p.captures()));
        table.setPlaceholder(new Label("No matching human profiles."));
        VBox details = SoloLook.card(10);
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> profileDetails(details, b));
        Runnable filter = () -> {
            String query = search.getText().strip().toLowerCase(Locale.ROOT);
            List<Profile> visible = records.stream().filter(p -> p.nickname().toLowerCase(Locale.ROOT)
                    .contains(query)).toList();
            table.getItems().setAll(visible);
            if (!visible.isEmpty()) table.getSelectionModel().selectFirst();
            else profileDetails(details, null);
            export.setDisable(visible.isEmpty());
        };
        search.textProperty().addListener((o, a, b) -> filter.run());
        content.getChildren().addAll(SoloLook.card(10, filters, table, notice), details);
        root = SoloLook.screen(content);
        export.setOnAction(e -> MatchReviewArchiveView.exportCsv(root.getScene().getWindow(),
                "Giraffes-learning-trends.csv", MatchReviewAnalysis.exportProfiles(table.getItems()), notice));
        filter.run();
    }

    private static void profileDetails(VBox pane, Profile p) {
        pane.getChildren().clear();
        if (p == null) {
            pane.getChildren().add(SoloLook.wrap("Select a player to inspect their recorded progress.", "pg-body"));
            return;
        }
        pane.getChildren().add(Theme.label(p.nickname(), "pg-heading"));
        HBox metrics = new HBox(10, metric("Recorded matches", Integer.toString(p.matches()),
                        p.fullRecordings() + " full recordings"),
                metric("Quiz accuracy", percentage(p.accuracy()), p.rightAnswers() + " / " + p.questions()),
                metric("Alternative choices", Integer.toString(p.opportunities()),
                        p.decisions() + " multi-piece decisions"));
        pane.getChildren().add(metrics);
        VBox modes = new VBox(7, Theme.label("Modes played", "pg-heading"));
        for (MatchReview.Mode mode : MatchReview.Mode.values()) {
            modes.getChildren().add(bar(mode.toString(), p.modes().getOrDefault(mode, 0), p.matches()));
        }
        VBox boards = new VBox(7, Theme.label("Boards played", "pg-heading"));
        for (GameDifficulty board : GameDifficulty.values()) {
            boards.getChildren().add(bar(board.name(), p.boards().getOrDefault(board, 0), p.matches()));
        }
        HBox sections = new HBox(16, modes, boards);
        HBox.setHgrow(modes, Priority.ALWAYS);
        HBox.setHgrow(boards, Priority.ALWAYS);
        modes.setMaxWidth(Double.MAX_VALUE);
        boards.setMaxWidth(Double.MAX_VALUE);
        pane.getChildren().add(sections);
        pane.getChildren().addAll(
                keyValue("Pieces reached home", Integer.toString(p.home())),
                keyValue("Captures made", Integer.toString(p.captures())),
                keyValue("Times captured", Integer.toString(p.captured())),
                keyValue("Turn timeouts", Integer.toString(p.timeouts())),
                keyValue("Observed play time", GameResultsView.formatDuration(p.recordedDuration())),
                SoloLook.wrap("Results for different people with the same nickname are combined. "
                        + "Use a consistent unique nickname on this local computer.", "pg-caption"));
    }

    private static void column(TableView<Profile> table, String title,
                               java.util.function.Function<Profile, String> value) {
        TableColumn<Profile, String> column = new TableColumn<>(title);
        column.setCellValueFactory(row -> new ReadOnlyStringWrapper(value.apply(row.getValue())));
        table.getColumns().add(column);
    }

    private static HBox header(String title, Label subtitle, String backLabel, Runnable back) {
        VBox labels = new VBox(5, Theme.label(title, "pg-title"), subtitle);
        HBox.setHgrow(labels, Priority.ALWAYS);
        Button returnButton = Theme.secondary(backLabel);
        returnButton.setOnAction(e -> back.run());
        HBox box = new HBox(12, labels, returnButton);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    private static VBox metric(String label, String value, String detail) {
        VBox card = SoloLook.card(6, Theme.label(label, "pg-caption"),
                Theme.label(value, "pg-title"), SoloLook.wrap(detail, "pg-caption"));
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }

    private static HBox keyValue(String key, String value) {
        Label name = SoloLook.wrap(key, "pg-body");
        Label count = Theme.label(value, "pg-body");
        count.setStyle("-fx-font-weight:bold;");
        HBox.setHgrow(name, Priority.ALWAYS);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox row = new HBox(9, name, count);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static VBox bar(String label, int numerator, int denominator) {
        HBox names = keyValue(label, numerator + " / " + denominator);
        ProgressBar bar = new ProgressBar(denominator == 0 ? 0 : (double) numerator / denominator);
        bar.setMaxWidth(Double.MAX_VALUE);
        return new VBox(4, names, bar);
    }

    private static String percentage(OptionalDouble value) {
        return value.isEmpty() ? "—" : Math.round(100 * value.getAsDouble()) + "%";
    }

    public Parent getRoot() { return root; }
}
