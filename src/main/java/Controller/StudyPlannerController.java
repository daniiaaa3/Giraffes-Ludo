package Controller;

import Model.GameTheme;
import Model.LearningRepository;
import Model.Question;
import Model.StudyPlanExport;
import Model.StudyPlanSettings;
import Model.StudyPlanner;
import Model.StudyPracticeSession;
import Model.StudySettingsRepository;
import View.StudyPlannerView;
import View.StudyPracticeView;
import javafx.scene.Parent;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.Consumer;

/** Coordinates the study planner without changing the normal game or quiz controller. */
public final class StudyPlannerController {
    private final String player;
    private final List<Question> bank;
    private final LearningRepository history;
    private final StudySettingsRepository preferences;
    private final Clock clock;
    private final Random random;
    private final Consumer<Parent> navigate;
    private final Runnable back;
    private final StudyPlannerView dashboard;
    private final StudyPracticeView practice;
    private StudyPlanSettings settings = StudyPlanSettings.DEFAULT;
    private StudyPlanner.Plan plan;
    private StudyPracticeSession session;
    private boolean settingsAvailable;
    private int unsaved;

    public StudyPlannerController(String player, List<Question> bank,
                                  LearningRepository history, StudySettingsRepository preferences,
                                  GameTheme theme, Clock clock, Random random,
                                  Consumer<Parent> navigate, Runnable back) {
        this.player = LearningRepository.LearningAttempt.playerName(player);
        this.bank = List.copyOf(bank);
        this.history = Objects.requireNonNull(history);
        this.preferences = Objects.requireNonNull(preferences);
        this.clock = Objects.requireNonNull(clock);
        this.random = Objects.requireNonNull(random);
        this.navigate = Objects.requireNonNull(navigate);
        this.back = Objects.requireNonNull(back);
        dashboard = new StudyPlannerView(theme);
        practice = new StudyPracticeView(theme);
    }

    public void open() {
        refresh("");
    }

    private StudyPlanner.Plan loadPlan() throws IOException {
        return StudyPlanner.create(player, bank, history.loadForPlayer(player), settings, clock);
    }

    private void refresh(String notice) {
        session = null;
        if (unsaved > 0) {
            notice = combine(notice, unsaved + " answer(s) in the last session could not be saved.");
            unsaved = 0;
        }
        try {
            settings = preferences.load(player);
            settingsAvailable = true;
        } catch (IOException ex) {
            settingsAvailable = false;
            // Keep the last confirmed settings within this controller; only a
            // first visit falls back to defaults. Do not overwrite unreadable data.
            notice = combine(notice, "Study preferences are unavailable. Goal editing is disabled.");
        }

        try {
            plan = loadPlan();
            dashboard.show(plan, notice, settingsAvailable, this::start,
                    this::saveSettings, this::export, () -> refresh(""), back);
        } catch (IOException | IllegalArgumentException ex) {
            plan = null;
            dashboard.showError("Saved learning progress could not be loaded. No data has been reset.",
                    () -> refresh(""), back);
        }
        navigate.accept(dashboard.getRoot());
    }

    private void saveSettings(StudyPlanSettings updated) {
        if (session != null || plan == null || !settingsAvailable) {
            return;
        }
        try {
            preferences.save(player, updated);
            settings = updated;
            refresh("Study preferences saved.");
        } catch (IOException ex) {
            dashboard.showMessage("Could not save study preferences. The previous settings were kept.", true);
        }
    }

    private void start(StudyPlanner.Queue mode) {
        if (session != null || plan == null) {
            return;
        }
        try {
            // Refresh dates and saved answers at each session boundary. Opening
            // the planner before midnight must not freeze the model's calendar.
            plan = loadPlan();
            List<StudyPlanner.Card> queue = plan.queue(mode);
            if (queue.isEmpty()) {
                refresh("No questions are currently eligible for that study mode.");
                return;
            }
            session = new StudyPracticeSession(player, mode, queue, clock, random);
            unsaved = 0;
            showQuestion(session);
        } catch (IOException | IllegalArgumentException ex) {
            refresh("Could not start the study session.");
        }
    }

    private void showQuestion(StudyPracticeSession active) {
        practice.showQuestion(active, index -> submit(active, index),
                () -> leave(active));
        navigate.accept(practice.getRoot());
    }

    private void submit(StudyPracticeSession active, int index) {
        if (session != active || active.finished() || active.last().isPresent()) {
            return;
        }
        StudyPracticeSession.Answer answer = active.submit(index);
        StudyPlanner.Card updated = null;
        String warning = "";
        boolean saved = false;
        try {
            history.append(answer.attempt());
            saved = true;
        } catch (IOException ex) {
            unsaved++;
            warning = "This answer could not be saved. It is still included in your session result.";
        }
        if (saved) {
            try {
                plan = loadPlan();
                updated = plan.card(answer.card().question().getId()).orElse(null);
            } catch (IOException | IllegalArgumentException ex) {
                warning = "Answer saved, but its next review date could not be refreshed.";
            }
        }
        practice.showFeedback(active, answer, updated, warning, () -> next(active),
                () -> leave(active));
    }

    private void next(StudyPracticeSession active) {
        if (session != active || active.finished() || active.last().isEmpty()) {
            return;
        }
        active.advance();
        if (active.finished()) {
            StudyPlanner.Plan latest = null;
            try {
                latest = loadPlan();
            } catch (IOException | IllegalArgumentException ex) {
                // The score is still available even if the storage becomes unavailable.
            }
            practice.showSummary(active, latest, unsaved, () -> leave(active));
        } else {
            showQuestion(active);
        }
    }

    private void leave(StudyPracticeSession active) {
        if (session == active) {
            refresh("");
        }
    }

    private void export(Path path, List<StudyPlanner.Card> cards) {
        if (session != null || plan == null) {
            return;
        }
        try {
            StudyPlanExport.write(path, plan, cards);
            dashboard.showMessage("Exported " + cards.size() + " questions to " + path.getFileName(), false);
        } catch (IOException | IllegalArgumentException ex) {
            dashboard.showMessage("The CSV could not be exported. Choose another file location.", true);
        }
    }

    private static String combine(String first, String second) {
        return first == null || first.isBlank() ? second : first + " " + second;
    }
}
