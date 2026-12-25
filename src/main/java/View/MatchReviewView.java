package View;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import Model.GameDifficulty;
import Model.GameSnapshot;
import Model.GameState;
import Model.GameTheme;
import Model.MatchReview;
import Model.MatchReview.Dice;
import Model.MatchReview.Frame;
import Model.MatchReview.Option;
import Model.MatchReview.Recording;
import Model.MatchReviewAnalysis;
import Model.MatchReviewAnalysis.Focus;
import Model.Piece;
import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Slider;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/** A timeline of the real board states. Playback never invokes the gameplay controller. */
public final class MatchReviewView {
    private final Recording recording;
    private final MatchReviewAnalysis.Timeline timeline;
    private final StackPane root;
    private final ReplayBoard board;
    private final Label turn = Theme.label("", "pg-heading");
    private final Label progress = Theme.label("", "pg-caption");
    private final Label eventName = Theme.label("", "pg-heading");
    private final Label description = SoloLook.wrap("", "pg-body");
    private final Label time = Theme.label("", "pg-caption");
    private final Label actor = Theme.label("", "pg-caption");
    private final RecordedDice dice;
    private final GameTheme theme;
    private final VBox details = new VBox(8);
    private final Label notice = SoloLook.wrap("", "pg-caption");
    private final Button first = Theme.secondary("First");
    private final Button previous = Theme.secondary("Previous");
    private final Button play = Theme.primary("Play");
    private final Button next = Theme.secondary("Next");
    private final Button last = Theme.secondary("Last");
    private final Button tryMove = Theme.primary("Try this decision");
    private final Button exercises = Theme.secondary("Practice decisions");
    private final Slider slider = new Slider();
    private final ComboBox<Focus> focus = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ComboBox<String> player = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ComboBox<Double> speed = Theme.styled(new ComboBox<>(), "pg-combo");
    private final ListView<Integer> events = new ListView<>();
    private final PauseTransition tick = new PauseTransition();
    private boolean playing;
    private boolean updating;
    private boolean renderingFailed;

    public MatchReviewView(Recording recording, Runnable back) {
        this(recording, back, GameTheme.CLASSIC_PASTEL);
    }

    public MatchReviewView(Recording recording, Runnable back, GameTheme theme) {
        this.theme = Objects.requireNonNull(theme);
        this.dice = new RecordedDice(theme);
        this.recording = Objects.requireNonNull(recording);
        this.timeline = new MatchReviewAnalysis.Timeline(recording);
        board = new ReplayBoard(recording.at(0).position(), theme);
        Label title = Theme.label("Match replay", "pg-title");
        Label subtitle = SoloLook.wrap(recording.summary().playerNames() + " · "
                + recording.summary().title() + " · " + recording.summary().board() + " board", "pg-body");
        VBox titles = new VBox(5, title, subtitle);
        HBox.setHgrow(titles, Priority.ALWAYS);
        Button stats = Theme.secondary("Match analysis");
        Button archive = Theme.secondary("Back");
        stats.setOnAction(e -> {
            pause();
            Scene scene = getRoot().getScene();
            if (scene != null) showAnalysis(scene);
        });
        archive.setOnAction(e -> {
            pause();
            back.run();
        });
        HBox header = new HBox(10, titles, stats, archive);
        header.setAlignment(Pos.CENTER_LEFT);

        configureFilters();
        configurePlayback();
        configureTimelineList();

        Label legend = SoloLook.wrap("The real recorded board. ★ safe · ? question · gift surprise.", "pg-caption");
        turn.setWrapText(true);
        board.setPrefHeight(440);
        board.setMinHeight(330);
        VBox boardCard = SoloLook.card(10, turn, board, legend);
        boardCard.setMinWidth(360);
        HBox.setHgrow(boardCard, Priority.ALWAYS);

        actor.setWrapText(true);
        time.setWrapText(true);
        HBox head = new HBox(8, actor, new Region(), time);
        HBox.setHgrow(head.getChildren().get(1), Priority.ALWAYS);
        head.setAlignment(Pos.CENTER_LEFT);
        details.setFillWidth(true);
        VBox eventCard = SoloLook.card(10, head, eventName, description, dice, details, tryMove);
        eventCard.setMinWidth(300);
        Label eventListTitle = Theme.label("Event timeline", "pg-heading");
        events.setPrefHeight(208);
        events.setMinHeight(120);
        VBox timelineCard = SoloLook.card(9, eventListTitle, events);
        VBox side = new VBox(12, eventCard, timelineCard);
        side.setPrefWidth(365);
        side.setMinWidth(300);
        HBox main = new HBox(12, boardCard, side);
        main.setAlignment(Pos.TOP_CENTER);

        HBox controls = new HBox(10, first, previous, play, next, last, new Region(), speed);
        HBox.setHgrow(controls.getChildren().get(5), Priority.ALWAYS);
        controls.setAlignment(Pos.CENTER_LEFT);
        HBox filterRow = new HBox(10, focus, player, new Region(), exercises);
        HBox.setHgrow(filterRow.getChildren().get(2), Priority.ALWAYS);
        filterRow.setAlignment(Pos.CENTER_LEFT);
        VBox playbackCard = SoloLook.card(8, filterRow, progress, slider, controls, notice);
        root = SoloLook.screen(new VBox(12, header, main, playbackCard));
        if (recording.summary().resumed() || recording.summary().truncated()) {
            notice.setText(recording.summary().completeness()
                    + " — analysis covers only the observed events.");
        }
        tryMove.setOnAction(e -> openExercise(timeline.frameIndex()));
        exercises.setOnAction(e -> openExercise(-1));
        root.sceneProperty().addListener((o, old, current) -> {
            if (old != null && current == null) pause();
        });
        // Arrow navigation is convenient, but do not steal arrows from
        // the ComboBoxes and other focused controls.
        root.setOnKeyPressed(e -> {
            if (e.getTarget() == root && e.getCode() == KeyCode.LEFT) {
                movePrevious();
                e.consume();
            } else if (e.getTarget() == root && e.getCode() == KeyCode.RIGHT) {
                moveNext();
                e.consume();
            }
        });
        refreshList();
        render();
    }

    private void configureFilters() {
        focus.getItems().setAll(Focus.values());
        focus.setValue(Focus.ALL);
        focus.setId("review-event-filter");
        player.getItems().add("All players");
        for (int i = 0; i < recording.summary().players().size(); i++) {
            String name = recording.summary().players().get(i).name();
            player.getItems().add(name + (recording.summary().isComputer(i) ? " · Computer" : ""));
        }
        player.getSelectionModel().selectFirst();
        player.setId("review-player-filter");
        focus.valueProperty().addListener((o, a, b) -> changeFilter());
        player.valueProperty().addListener((o, a, b) -> changeFilter());
    }

    private void configurePlayback() {
        first.setId("replay-first");
        previous.setId("replay-previous");
        play.setId("replay-play");
        next.setId("replay-next");
        last.setId("replay-last");
        slider.setId("replay-position");
        progress.setId("replay-progress");
        tryMove.setId("replay-try-decision");
        exercises.setId("replay-exercises");
        speed.getItems().setAll(.5, 1.0, 1.5, 2.0, 3.0);
        speed.setValue(1.0);
        speed.setConverter(new javafx.util.StringConverter<>() {
            @Override public String toString(Double v) { return v == null ? "" : v + "× speed"; }
            @Override public Double fromString(String v) { return 1.0; }
        });
        slider.setMin(0);
        slider.setBlockIncrement(1);
        slider.setMajorTickUnit(1);
        slider.setMinorTickCount(0);
        slider.setSnapToTicks(true);
        slider.valueProperty().addListener((o, a, b) -> {
            if (!updating && !timeline.empty()) {
                pause();
                int index = (int) Math.round(b.doubleValue());
                timeline.seek(Math.min(index, timeline.visiblePositions().size() - 1));
                render();
            }
        });
        first.setOnAction(e -> {
            pause();
            if (!timeline.empty()) { timeline.seek(0); render(); }
        });
        previous.setOnAction(e -> movePrevious());
        next.setOnAction(e -> moveNext());
        last.setOnAction(e -> {
            pause();
            if (!timeline.empty()) {
                timeline.seek(timeline.visiblePositions().size() - 1);
                render();
            }
        });
        play.setOnAction(e -> {
            if (playing) pause();
            else startPlayback();
        });
        speed.valueProperty().addListener((o, a, b) -> {
            if (playing) scheduleTick();
        });
        tick.setOnFinished(e -> {
            if (!playing) return;
            if (timeline.next()) {
                render();
                if (timeline.hasNext()) scheduleTick();
                else pause();
            } else pause();
        });
    }

    private void configureTimelineList() {
        events.setId("review-event-list");
        events.setCellFactory(ignored -> new ListCell<>() {
            @Override protected void updateItem(Integer index, boolean empty) {
                super.updateItem(index, empty);
                if (empty || index == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Frame frame = recording.at(index);
                Label title = Theme.label((index + 1) + " · " + frame.event(), "pg-body");
                title.setStyle("-fx-font-weight: bold;");
                Label detail = SoloLook.wrap((frame.actorName().isBlank() ? ""
                        : frame.actorName() + " · ") + frame.detail(), "pg-caption");
                detail.setMaxWidth(250);
                VBox cell = new VBox(3, title, detail);
                cell.setPadding(new Insets(3, 2, 3, 2));
                setText(null);
                setGraphic(cell);
            }
        });
        events.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
            if (!updating && b.intValue() >= 0 && !timeline.empty()) {
                pause();
                timeline.seek(b.intValue());
                render();
            }
        });
    }

    private void changeFilter() {
        if (updating || focus.getValue() == null) return;
        pause();
        timeline.filter(focus.getValue(), player.getSelectionModel().getSelectedIndex() - 1);
        refreshList();
        render();
    }

    private void refreshList() {
        updating = true;
        try {
            events.getItems().setAll(timeline.visiblePositions());
            slider.setMax(Math.max(1, timeline.visiblePositions().size() - 1));
        } finally {
            updating = false;
        }
    }

    private void movePrevious() {
        pause();
        if (timeline.previous()) render();
    }

    private void moveNext() {
        pause();
        if (timeline.next()) render();
    }

    private void startPlayback() {
        if (timeline.empty() || renderingFailed || timeline.visiblePositions().size() < 2) return;
        if (!timeline.hasNext()) timeline.seek(0);
        playing = true;
        play.setText("Pause");
        render();
        scheduleTick();
    }

    private void scheduleTick() {
        tick.stop();
        double rate = speed.getValue() == null ? 1 : speed.getValue();
        tick.setDuration(Duration.millis(1150 / rate));
        tick.playFromStart();
    }

    private void pause() {
        tick.stop();
        playing = false;
        play.setText("Play");
    }

    private void render() {
        updating = true;
        try {
            boolean empty = timeline.empty();
            if (empty) {
                pause();
                progress.setText("No events match these filters.");
                eventName.setText("Nothing to replay");
                description.setText("Choose another player or event filter.");
                actor.setText("");
                time.setText("");
                dice.show(Dice.NONE, recording.summary().board());
                details.getChildren().clear();
                tryMove.setDisable(true);
                events.getSelectionModel().clearSelection();
                slider.setValue(0);
                board.setVisible(false);
                turn.setText("No matching position");
            } else {
                Frame frame = timeline.current();
                progress.setText("Event " + (timeline.cursor() + 1) + " of "
                        + timeline.visiblePositions().size() + " · Original event " + (timeline.frameIndex() + 1));
                board.setVisible(true);
                try {
                    board.render(frame.position(), false, null);
                    turn.setText(frame.position().players().get(frame.position().activeIndex()).name()
                            + " · active seat in this position");
                    renderingFailed = false;
                } catch (RuntimeException error) {
                    renderingFailed = true;
                    pause();
                    board.setVisible(false);
                    turn.setText("This board position cannot be rendered.");
                }
                eventName.setText(frame.event().toString());
                description.setText(frame.detail());
                actor.setText(frame.actorName() + (recording.summary().isComputer(frame.actorSeat())
                        ? " · Computer" : ""));
                time.setText(formatTime(frame.elapsedMillis()));
                dice.show(frame.dice(), recording.summary().board());
                showDetails(frame);
                tryMove.setDisable(!frame.isReviewableDecision() || renderingFailed);
                slider.setValue(timeline.cursor());
                events.getSelectionModel().select(timeline.cursor());
                events.scrollTo(timeline.cursor());
            }
            first.setDisable(empty || !timeline.hasPrevious());
            previous.setDisable(empty || !timeline.hasPrevious());
            next.setDisable(empty || !timeline.hasNext());
            last.setDisable(empty || !timeline.hasNext());
            play.setDisable(empty || renderingFailed || timeline.visiblePositions().size() < 2);
            slider.setDisable(empty || timeline.visiblePositions().size() < 2);
            exercises.setDisable(recording.frames().stream().noneMatch(f -> f.isReviewableDecision()
                    && !recording.summary().isComputer(f.actorSeat())));
        } finally {
            updating = false;
        }
    }

    private void showDetails(Frame frame) {
        details.getChildren().clear();
        if (frame.decision() != null) {
            var decision = frame.decision();
            Label chosen = SoloLook.wrap("Played: " + decision.selected().describe(), "pg-body");
            Label advisor = SoloLook.wrap("Balanced advisor: " + decision.recommended().pieceName()
                    + " · " + decision.recommended().describe(), "pg-caption");
            details.getChildren().addAll(chosen, advisor);
            if (decision.hasAlternative()) {
                details.getChildren().add(SoloLook.wrap("Compare the actual legal alternatives in the strategy exercise.",
                        "pg-caption"));
            }
        } else if (frame.quiz() != null) {
            var quiz = frame.quiz();
            Label question = SoloLook.wrap(quiz.question(), "pg-body");
            question.setStyle("-fx-font-weight:bold;");
            Label selected = SoloLook.wrap("Selected: " + quiz.chosenAnswer(), "pg-body");
            selected.setStyle(quiz.correct() ? "-fx-text-fill:#287D5A;" : "-fx-text-fill:#A43C58;");
            details.getChildren().addAll(question, selected);
            if (!quiz.correct()) details.getChildren().add(SoloLook.wrap("Correct: " + quiz.correctAnswer(), "pg-body"));
            details.getChildren().add(SoloLook.wrap("Source: " + quiz.source(), "pg-caption"));
        } else if (frame.movement() != null && frame.isCapture()) {
            var move = frame.movement();
            details.getChildren().add(SoloLook.wrap(move.capturedColor() + " piece "
                    + (move.capturedId() + 1) + " is back in its castle.", "pg-body"));
        } else if (frame.event() == MatchReview.Event.FINISH) {
            for (int i = 0; i < recording.summary().ranking().size(); i++) {
                var p = recording.summary().players().get(recording.summary().ranking().get(i));
                details.getChildren().add(Theme.label((i + 1) + ". " + p.name(), "pg-body"));
            }
        }
    }

    void jumpTo(int index) {
        pause();
        timeline.jumpToFrame(index);
        updating = true;
        focus.setValue(Focus.ALL);
        player.getSelectionModel().selectFirst();
        updating = false;
        refreshList();
        render();
    }

    public void showAnalysis(Scene scene) {
        pause();
        MatchReviewStatsView stats = new MatchReviewStatsView(recording,
                index -> {
                    scene.setRoot(root);
                    jumpTo(index);
                }, () -> scene.setRoot(root));
        scene.setRoot(stats.getRoot());
    }

    private void openExercise(int index) {
        pause();
        Scene scene = root.getScene();
        if (scene == null) return;
        MatchReviewPracticeView practice = new MatchReviewPracticeView(recording, index,
                () -> scene.setRoot(root), theme);
        scene.setRoot(practice.getRoot());
    }

    static String formatTime(long millis) {
        long seconds = millis / 1000;
        return String.format(java.util.Locale.ROOT, "%02d:%02d:%02d",
                seconds / 3600, (seconds / 60) % 60, seconds % 60);
    }

    public Parent getRoot() { return root; }

    /**
     * Actual board component shared by playback and the strategy exercise.
     * The topology is fixed for a recording; only the piece positions change.
     */
    static final class ReplayBoard extends StackPane {
        private final EasyBoardView easy;
        private final AdvancedBoardView advanced;
        private final Region board;
        private GameState displayed;

        ReplayBoard(GameSnapshot position) {
            this(position, GameTheme.CLASSIC_PASTEL);
        }

        ReplayBoard(GameSnapshot position, GameTheme theme) {
            displayed = GameState.restore(position);
            if (position.difficulty() == GameDifficulty.EASY) {
                easy = new EasyBoardView(theme);
                advanced = null;
                board = easy;
            } else {
                easy = null;
                advanced = new AdvancedBoardView(displayed, theme);
                board = advanced;
            }
            setAlignment(Pos.CENTER);
            setMinSize(0, 0);
            setPrefSize(450, 450);
            board.setManaged(false);
            getChildren().add(board);
            widthProperty().addListener((o, a, b) -> fit());
            heightProperty().addListener((o, a, b) -> fit());
            render(position, false, null);
        }

        private void fit() {
            double width = board.prefWidth(-1);
            double height = board.prefHeight(width);
            if (width <= 0 || height <= 0 || getWidth() <= 0 || getHeight() <= 0) return;
            double scale = Math.min(1.25, Math.min(getWidth() / width, getHeight() / height));
            board.resize(width, height);
            board.setScaleX(scale);
            board.setScaleY(scale);
            board.relocate((getWidth() - width) / 2, (getHeight() - height) / 2);
        }

        void render(GameSnapshot position, boolean interactive, Consumer<Piece> listener) {
            renderState(GameState.restore(position), interactive, listener);
        }

        void renderState(GameState state, boolean interactive, Consumer<Piece> listener) {
            displayed = state;
            List<Piece> selectable = interactive ? state.getSelectablePieces() : List.of();
            if (easy != null) {
                easy.setOnPieceSelected(listener);
                easy.setSelectablePieces(selectable);
                easy.renderPieces(state);
            } else {
                advanced.setOnPieceSelected(listener);
                advanced.setSelectablePieces(selectable);
                advanced.renderPieces(state);
            }
            board.setMouseTransparent(!interactive);
            fit();
        }

        GameState displayedState() { return displayed; }
    }

    /** Two real dice faces, using the project's existing graphical DiceView. */
    static final class RecordedDice extends HBox {
        private final DiceView stepsFace;
        private final DiceView boostFace;
        private final Label steps = Theme.label("Steps", "pg-caption");
        private final Label special = Theme.label("Boost", "pg-caption");
        private final VBox second;
        private final Label empty = Theme.label("No dice on this event", "pg-caption");
        private final VBox first;

        RecordedDice() {
            this(GameTheme.CLASSIC_PASTEL);
        }

        RecordedDice(GameTheme theme) {
            stepsFace = new DiceView(theme);
            boostFace = new DiceView(theme);
            first = new VBox(4, steps, stepsFace);
            second = new VBox(4, special, boostFace);
            setSpacing(12);
            setPadding(new Insets(4, 0, 4, 0));
            setAlignment(Pos.CENTER_LEFT);
            first.setAlignment(Pos.CENTER);
            second.setAlignment(Pos.CENTER);
            getChildren().addAll(first, second, empty);
        }

        void show(Dice roll, GameDifficulty difficulty) {
            visible(first, roll.present());
            visible(second, roll.special() > 0);
            visible(empty, !roll.present());
            if (roll.present()) {
                steps.setText("Steps " + roll.steps());
                stepsFace.setValue(roll.steps());
            }
            if (roll.special() > 0) {
                String label = roll.ultraSurprise() || difficulty == GameDifficulty.HARD
                        ? "UltraBoost" : "Boost";
                special.setText(label + " " + roll.special());
                boostFace.setValue(roll.special());
            }
        }

        private void visible(javafx.scene.Node n, boolean show) {
            n.setVisible(show);
            n.setManaged(show);
        }
    }
}
