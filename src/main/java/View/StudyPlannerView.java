package View;

import Model.GameTheme;
import Model.QuestionDifficulty;
import Model.StudyPlanSettings;
import Model.StudyPlanner;
import Model.StudyPlanner.Card;
import Model.StudyPlanner.Plan;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static View.StudyLook.*;

/** Full study dashboard, review calendar, goal editor and searchable schedule. */
public final class StudyPlannerView {
    private static final int PAGE_SIZE = 6;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH);
    private final BorderPane root;
    private final Label message = note("");
    private final TextField search = new TextField();
    private final ComboBox<String> status = new ComboBox<>();
    private final ComboBox<String> difficulty = new ComboBox<>();
    private final VBox rows = new VBox(8);
    private final Label resultCount = note("");
    private final Label pageCount = note("");
    private final Button previous;
    private final Button next;
    private Button export;
    private Plan plan;
    private int page;
    private boolean rendering;

    public StudyPlannerView(GameTheme theme) {
        root = StudyLook.root(Objects.requireNonNull(theme));
        message.setId("study-message");
        message.setVisible(false);
        message.setManaged(false);
        search.setId("study-search");
        search.setPromptText("Search questions");
        search.setAccessibleText("Search study questions");
        search.setMaxWidth(Double.MAX_VALUE);
        status.setId("study-status-filter");
        status.setAccessibleText("Filter study status");
        status.getItems().add("All statuses");
        for (StudyPlanner.Status value : StudyPlanner.Status.values()) {
            status.getItems().add(value.title());
        }
        status.setValue("All statuses");
        difficulty.setId("study-level-filter");
        difficulty.setAccessibleText("Filter difficulty");
        difficulty.getItems().add("All difficulties");
        for (QuestionDifficulty value : QuestionDifficulty.values()) {
            difficulty.getItems().add(value.name());
        }
        difficulty.setValue("All difficulties");
        search.textProperty().addListener((observable, oldValue, newValue) -> resetPage());
        status.valueProperty().addListener((observable, oldValue, newValue) -> resetPage());
        difficulty.valueProperty().addListener((observable, oldValue, newValue) -> resetPage());
        previous = button("study-previous-page", "Previous", false, () -> {
            page = Math.max(0, page - 1);
            renderRows();
        });
        next = button("study-next-page", "Next", false, () -> {
            page++;
            renderRows();
        });
    }

    public Parent getRoot() {
        return root;
    }

    public void showError(String text, Runnable retry, Runnable back) {
        header(root, "Gigi’s Study Planner", "Your review schedule",
                button("study-back", "Learning Lab", false, back));
        VBox body = panel(title("Could not open your study plan"), note(text),
                button("study-retry", "Try again", true, retry));
        scroll(root, body);
    }

    public void show(Plan plan, String notice, boolean settingsAvailable,
                     Consumer<StudyPlanner.Queue> start, Consumer<StudyPlanSettings> save,
                     BiConsumer<Path, List<Card>> exportAction, Runnable reload, Runnable back) {
        this.plan = Objects.requireNonNull(plan);
        rendering = true;
        header(root, "Gigi’s Study Planner", plan.player() + "  ·  " + DATE.format(plan.today()),
                button("study-back", "Learning Lab", false, back));

        VBox today = todayPanel(plan, start);
        VBox target = goalPanel(plan, settingsAvailable, save);
        HBox top = equalColumns(today, target);
        HBox counts = equalColumns(metric("Due for review", plan.due(), GOLD, "Mistakes and scheduled reviews"),
                metric("New questions", plan.count(StudyPlanner.Status.NEW), BLUE, "Unanswered current questions"),
                metric("Study streak", plan.streak(), GREEN, "Consecutive study days"));
        HBox timeline = equalColumns(forecastPanel(plan), activityPanel(plan));
        VBox body = new VBox(12, top, message, counts, timeline,
                difficultyPanel(plan), schedulePanel(exportAction, reload));
        body.setPadding(new Insets(1, 4, 8, 1));
        scroll(root, body);
        showMessage(notice, false);
        rendering = false;
        renderRows();
    }

    public void showMessage(String text, boolean error) {
        boolean present = text != null && !text.isBlank();
        message.setText(present ? text : "");
        message.setStyle("-fx-text-fill:" + (error ? RED : INK) + ";-fx-font-size:13px;"
                + "-fx-background-color:" + (error ? "-edu-fdecf0" : SOFT)
                + ";-fx-padding:10;-fx-background-radius:8;");
        message.setMaxWidth(Double.MAX_VALUE);
        message.setManaged(present);
        message.setVisible(present);
    }

    private VBox todayPanel(Plan plan, Consumer<StudyPlanner.Queue> start) {
        int daily = plan.queue(StudyPlanner.Queue.DAILY).size();
        int reviews = plan.queue(StudyPlanner.Queue.REVIEWS).size();
        int unseen = plan.queue(StudyPlanner.Queue.NEW).size();
        Label heading = title(plan.goalReached() ? "Daily goal complete!" : "Your daily study plan");
        Label explanation = note(plan.goalReached()
                ? "Nice work! You can still review mistakes or learn more questions."
                : daily == 0
                ? "No additional questions are ready today. Use extra review if available, or return when a review is due."
                : "Gigi puts due reviews first, then new questions. Each distinct question counts once per day.");
        Button dailyButton = queueButton("study-start-daily", "Start today’s plan", daily, true,
                () -> start.accept(StudyPlanner.Queue.DAILY));
        Button reviewButton = queueButton("study-start-review", "Review due", reviews, false,
                () -> start.accept(StudyPlanner.Queue.REVIEWS));
        Button newButton = queueButton("study-start-new", "Learn new", unseen, false,
                () -> start.accept(StudyPlanner.Queue.NEW));
        HBox extra = equalColumns(reviewButton, newButton);
        return panel(heading, explanation, dailyButton, extra);
    }

    private Button queueButton(String id, String text, int count, boolean primary, Runnable action) {
        Button button = button(id, text + " (" + count + ")", primary, action);
        button.setDisable(count == 0);
        return button;
    }

    private VBox goalPanel(Plan plan, boolean settingsAvailable, Consumer<StudyPlanSettings> save) {
        Label progress = label(plan.practicedToday() + " / " + plan.settings().dailyGoal()
                + " questions studied today", 18, ACCENT, true);
        progress.setId("study-goal-progress");
        ProgressBar bar = bar(plan.goalProgress(), ACCENT);
        bar.setAccessibleText("Daily study goal progress");
        Spinner<Integer> goal = new Spinner<>(StudyPlanSettings.MIN_GOAL,
                StudyPlanSettings.MAX_GOAL, plan.settings().dailyGoal());
        goal.setId("study-daily-goal");
        goal.setAccessibleText("Daily target");
        goal.setEditable(false);
        goal.setMaxWidth(Double.MAX_VALUE);
        Spinner<Integer> limit = new Spinner<>(1, StudyPlanSettings.MAX_SESSION,
                plan.settings().sessionLimit());
        limit.setId("study-session-limit");
        limit.setAccessibleText("Maximum questions in a session");
        limit.setEditable(false);
        limit.setMaxWidth(Double.MAX_VALUE);
        HBox controls = equalColumns(new VBox(4, note("Daily target"), goal),
                new VBox(4, note("Session limit"), limit));
        Button saveButton = button("study-save-target", "Save study preferences", false,
                () -> save.accept(new StudyPlanSettings(goal.getValue(), limit.getValue())));
        goal.setDisable(!settingsAvailable);
        limit.setDisable(!settingsAvailable);
        saveButton.setDisable(!settingsAvailable);
        return panel(title("Daily goal"), progress, bar, controls, saveButton);
    }

    private VBox metric(String name, int value, String color, String description) {
        return panel(label(name, 13, MUTED, true), label(Integer.toString(value), 28, color, true),
                note(description));
    }

    private VBox forecastPanel(Plan plan) {
        VBox calendar = new VBox(7);
        int largest = Math.max(1, plan.forecast().stream().mapToInt(StudyPlanner.Day::reviews).max().orElse(0));
        for (StudyPlanner.Day day : plan.forecast()) {
            calendar.getChildren().add(dayRow(day.date(), day.reviews(), largest, ACCENT));
        }
        return panel(title("Upcoming reviews"), note("Next seven days, based on your current review intervals."), calendar,
                note("Future dates are estimates and may change after you answer."));
    }

    private HBox dayRow(LocalDate date, int count, int max, String color) {
        Label day = note(DATE.format(date));
        day.setMinWidth(94);
        ProgressBar progress = bar(count / (double) max, color);
        progress.setAccessibleText(DATE.format(date) + ": " + count + " reviews");
        HBox.setHgrow(progress, Priority.ALWAYS);
        Label amount = label(Integer.toString(count), 13, INK, true);
        amount.setMinWidth(28);
        amount.setAlignment(Pos.CENTER_RIGHT);
        HBox row = new HBox(10, day, progress, amount);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private VBox activityPanel(Plan plan) {
        int max = Math.max(1, plan.activity().stream()
                .mapToInt(StudyPlanner.Activity::questions).max().orElse(0));
        HBox week = new HBox(5);
        for (StudyPlanner.Activity activity : plan.activity().subList(
                plan.activity().size() - 7, plan.activity().size())) {
            week.getChildren().add(activityTile(activity, max, plan.today()));
        }
        HBox prior = new HBox(5);
        for (StudyPlanner.Activity activity : plan.activity().subList(0, 7)) {
            prior.getChildren().add(activityTile(activity, max, plan.today()));
        }
        return panel(title("Study activity"), note("Distinct questions practiced each day"),
                prior, week, label("Longest streak: " + plan.longestStreak() + " days", 14, GREEN, true),
                note("Only practice counts toward study goals and streaks. Gameplay still affects review dates."));
    }

    private VBox activityTile(StudyPlanner.Activity activity, int max, LocalDate today) {
        Label day = note(activity.date().format(DateTimeFormatter.ofPattern("E", Locale.ENGLISH)));
        Label count = label(Integer.toString(activity.questions()), 16,
                activity.questions() == 0 ? MUTED : GREEN, true);
        Label date = note(Integer.toString(activity.date().getDayOfMonth()));
        ProgressBar progress = bar(activity.questions() / (double) max, GREEN);
        VBox tile = new VBox(3, day, date, count, progress);
        tile.setAlignment(Pos.CENTER);
        tile.setPadding(new Insets(6, 3, 6, 3));
        tile.setMinWidth(0);
        tile.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(tile, Priority.ALWAYS);
        tile.setAccessibleText(DATE.format(activity.date()) + ", " + activity.questions() + " questions");
        tile.setStyle("-fx-background-radius:8;-fx-background-color:" + SOFT
                + ";-fx-border-radius:8;-fx-border-color:"
                + (activity.date().equals(today) ? ACCENT : BORDER) + ";");
        return tile;
    }

    private VBox difficultyPanel(Plan plan) {
        HBox levels = new HBox(10);
        for (QuestionDifficulty level : QuestionDifficulty.values()) {
            StudyPlanner.DifficultySummary data = plan.difficulty(level);
            VBox box = new VBox(4, label(level.name(), 14, INK, true),
                    note(data.due() + " due  ·  " + data.newQuestions() + " new"),
                    note(data.scheduled() + " scheduled"));
            box.setMinWidth(0);
            box.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(box, Priority.ALWAYS);
            levels.getChildren().add(box);
        }
        return panel(title("Review coverage by difficulty"), levels);
    }

    private VBox schedulePanel(BiConsumer<Path, List<Card>> exportAction, Runnable reload) {
        HBox.setHgrow(search, Priority.ALWAYS);
        HBox filters = new HBox(8, search, status, difficulty);
        filters.setAlignment(Pos.CENTER_LEFT);
        export = button("study-export", "Export filtered CSV", false, () -> {
            if (root.getScene() == null || root.getScene().getWindow() == null) {
                return;
            }
            FileChooser chooser = new FileChooser();
            chooser.setTitle("Save study schedule");
            chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV files", "*.csv"));
            chooser.setInitialFileName("gigi-study-plan-" + plan.today() + ".csv");
            java.io.File file = chooser.showSaveDialog(root.getScene().getWindow());
            if (file != null) {
                exportAction.accept(file.toPath(), filteredCards());
            }
        });
        Button refresh = button("study-refresh", "Refresh", false, reload);
        HBox actions = new HBox(8, title("Question schedule"), spring(), refresh, export);
        actions.setAlignment(Pos.CENTER_LEFT);
        HBox paging = new HBox(10, previous, pageCount, next);
        paging.setAlignment(Pos.CENTER);
        return panel(actions, note("Search and filter the full schedule. CSV exports all matching pages."),
                filters, resultCount, rows, paging);
    }

    private List<Card> filteredCards() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        String selectedStatus = status.getValue();
        String selectedDifficulty = difficulty.getValue();
        return plan.cards().stream()
                .filter(card -> selectedStatus == null || selectedStatus.equals("All statuses")
                        || card.status().title().equals(selectedStatus))
                .filter(card -> selectedDifficulty == null || selectedDifficulty.equals("All difficulties")
                        || card.question().getDifficulty().name().equals(selectedDifficulty))
                .filter(card -> card.question().getText().toLowerCase(Locale.ROOT).contains(query)
                        || card.question().getId().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private void resetPage() {
        page = 0;
        if (!rendering && plan != null) {
            renderRows();
        }
    }

    private void renderRows() {
        List<Card> cards = filteredCards();
        int pages = Math.max(1, (cards.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(page, pages - 1);
        int first = page * PAGE_SIZE;
        rows.getChildren().clear();
        resultCount.setText(cards.size() + " matching questions");
        pageCount.setText("Page " + (page + 1) + " of " + pages);
        if (cards.isEmpty()) {
            rows.getChildren().add(note("No questions match these filters."));
        } else {
            for (Card card : cards.subList(first, Math.min(first + PAGE_SIZE, cards.size()))) {
                rows.getChildren().add(cardRow(card));
            }
        }
        previous.setDisable(page == 0);
        next.setDisable(page + 1 >= pages);
        if (export != null) {
            export.setDisable(cards.isEmpty());
        }
    }

    private Node cardRow(Card card) {
        Label question = label(card.question().getText(), 14, INK, true);
        Label meta = note(card.question().getId() + " · " + card.question().getDifficulty()
                + " · " + card.correctAnswers() + "/" + card.attempts() + " correct");
        VBox text = new VBox(4, question, meta, note(card.reason()));
        HBox.setHgrow(text, Priority.ALWAYS);
        String due = card.nextReview() == null ? "Not yet scheduled" : "Review: " + DATE.format(card.nextReview());
        String last = card.lastAnswered() == null ? "Not answered" : "Last: " + DATE.format(card.lastAnswered());
        VBox dates = new VBox(4, badge(card.status()), note(due), note(last));
        dates.setMinWidth(150);
        dates.setAlignment(Pos.CENTER_LEFT);
        HBox row = new HBox(14, text, dates);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(11));
        row.setStyle("-fx-background-color:" + SOFT + ";-fx-background-radius:9;"
                + "-fx-border-color:" + BORDER + ";-fx-border-radius:9;");
        return row;
    }

    private static HBox equalColumns(Node... children) {
        HBox row = new HBox(11, children);
        for (Node child : children) {
            HBox.setHgrow(child, Priority.ALWAYS);
            if (child instanceof javafx.scene.layout.Region region) {
                region.setMinWidth(0);
                region.setPrefWidth(1);
                region.setMaxWidth(Double.MAX_VALUE);
            }
        }
        return row;
    }
}
