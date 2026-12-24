package View;

import Model.GameDifficulty;
import Model.GameState;
import Model.MoveResult;
import Model.Piece;
import Model.TrainingAcademy;
import Model.TrainingAcademy.Lesson;
import Model.TrainingAcademy.Phase;
import Model.TrainingAcademy.Roll;
import javafx.animation.*;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Guided practice interface built with the original EasyBoardView,
 * AdvancedBoardView and DiceView. No duplicated board art or gameplay rules.
 */
public final class HowToPlayView {
    private static final String INK = "#512B45", MUTED = "#795C6D", ROSE = "#A54876";
    private static final String BG = "#FDF3F8";
    private static final double BOARD_SIZE = 525;
    private final TrainingAcademy academy = new TrainingAcademy();
    private final BorderPane root = new BorderPane();
    private final StackPane boardViewport = new StackPane();
    private final Label progressLabel = text("", 13, INK, true);
    private final ProgressBar progress = new ProgressBar();
    private final ComboBox<Lesson> lessonPicker = new ComboBox<>();
    private final Label difficulty = text("", 15, INK, true);
    private final Label active = text("", 13, INK, true);
    private final Circle activeDot = new Circle(6, Color.web("#E85561"));
    private final Label category = text("", 12, ROSE, true);
    private final Label heading = text("", 25, INK, true);
    private final Label intro = text("", 15, MUTED, false);
    private final Label instruction = text("", 15, INK, true);
    private final Label feedback = text("", 14, MUTED, false);
    private final Label diceStatus = text("", 12, MUTED, false);
    private final Label specialName = text("Boost", 12, MUTED, true);
    private final DiceView stepsDie = new DiceView();
    private final DiceView specialDie = new DiceView();
    private final VBox specialBox = new VBox(7, specialName, specialDie);
    private final HBox diceRow = new HBox(24);
    private final VBox diceSection = new VBox(9);
    private final VBox actions = new VBox(9);
    private final VBox instructionCard = new VBox(8);
    private final Button mainMenu = button("Main menu", false);
    private final Button previous = button("Previous", false);
    private final Button replay = button("Replay lesson", false);
    private final Button next = button("Next lesson", true);
    private final Button reset = button("Reset progress", false);
    private final Random visualRandom = new Random();
    private Region board;
    private EasyBoardView easyBoard;
    private AdvancedBoardView advancedBoard;
    private boolean busy, selectingLesson;
    private Timeline diceAnimation;

    public HowToPlayView(Runnable onBack) {
        Objects.requireNonNull(onBack);
        root.setStyle("-fx-background-color:" + BG + ";");
        root.setPadding(new Insets(15, 20, 15, 20));

        Label title = text("How to play", 26, INK, true);
        Label subtitle = text("Learn by playing the real board", 12, MUTED, false);
        VBox identity = new VBox(2, title, subtitle);
        progress.setStyle("-fx-accent:#B95E88;");
        progress.setMaxWidth(Double.MAX_VALUE);
        VBox tracker = new VBox(5, progressLabel, progress);
        tracker.setPrefWidth(190);
        tracker.setMinWidth(140);
        mainMenu.setOnAction(e -> onBack.run());
        HBox header = new HBox(15, identity, spring(), tracker, mainMenu);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(10, 16, 10, 16));
        header.setStyle(card());
        root.setTop(header);
        BorderPane.setMargin(header, new Insets(0,0,12,0));

        HBox playerChip = new HBox(7, activeDot, active);
        playerChip.setAlignment(Pos.CENTER);
        playerChip.setPadding(new Insets(7, 11, 7, 11));
        playerChip.setStyle("-fx-background-color:#F8E9F0;-fx-background-radius:9;");
        HBox boardHeader = new HBox(10, difficulty, spring(), playerChip);
        boardHeader.setAlignment(Pos.CENTER_LEFT);
        boardViewport.setMinSize(0, 0);
        boardViewport.setPrefSize(525, 525);
        boardViewport.setAlignment(Pos.CENTER);
        VBox.setVgrow(boardViewport, Priority.ALWAYS);
        boardViewport.widthProperty().addListener((obs, old, now) -> fitBoard());
        boardViewport.heightProperty().addListener((obs, old, now) -> fitBoard());
        FlowPane legend = new FlowPane(12, 4);
        legend.setAlignment(Pos.CENTER);
        legend.getChildren().addAll(legendItem("#E85561", "You · Red"), legendItem("#4A90E2", "Opponent · Blue"),
                legendItem("#267651", "★ Safe"), legendItem("#9D498A", "? Question / 🎁 Surprise"));
        VBox boardCard = new VBox(7, boardHeader, boardViewport, legend);
        boardCard.setPadding(new Insets(12,14,12,14));
        boardCard.setMinWidth(0); boardCard.setMinHeight(0);
        boardCard.setStyle(card());
        HBox.setHgrow(boardCard, Priority.ALWAYS);

        lessonPicker.setItems(FXCollections.observableArrayList(Lesson.values()));
        lessonPicker.setVisibleRowCount(12);
        lessonPicker.setMaxWidth(Double.MAX_VALUE);
        lessonPicker.setStyle("-fx-background-color:white;-fx-border-color:#E3C9D8;-fx-border-radius:9;-fx-background-radius:9;-fx-font-size:13px;");
        lessonPicker.setOnAction(e -> {
            if (!busy && !selectingLesson && lessonPicker.getValue() != null) {
                academy.load(lessonPicker.getValue()); buildBoard(); refresh();
            }
        });
        VBox selector = new VBox(5, text("Lesson", 12, MUTED, true), lessonPicker);
        selector.setPrefWidth(270); selector.setMinWidth(180);
        HBox.setHgrow(selector, Priority.SOMETIMES);
        header.getChildren().add(1, selector);

        heading.setWrapText(true); intro.setWrapText(true); feedback.setWrapText(true);
        instruction.setWrapText(true); diceStatus.setWrapText(true);
        stepsDie.setValue(1); specialDie.setValue(1);
        VBox stepsBox = new VBox(7, text("Steps", 12, MUTED, true), stepsDie);
        stepsBox.setAlignment(Pos.CENTER);
        specialBox.setAlignment(Pos.CENTER);
        diceRow.setAlignment(Pos.CENTER);
        diceRow.getChildren().addAll(stepsBox, specialBox);
        diceSection.getChildren().addAll(diceRow, diceStatus);
        diceSection.setAlignment(Pos.CENTER); diceSection.setPadding(new Insets(11));
        diceSection.setStyle("-fx-background-color:#FBF1F6;-fx-background-radius:12;");

        instructionCard.getChildren().addAll(instruction, feedback);
        instructionCard.setPadding(new Insets(13));
        instructionCard.setStyle("-fx-background-color:#F8EDF3;-fx-background-radius:12;");
        VBox guide = new VBox(11, category, heading, intro, diceSection,
                instructionCard);
        guide.setPadding(new Insets(16, 18, 16, 18));
        guide.setFillWidth(true);
        ScrollPane guideScroll = new ScrollPane(guide);
        guideScroll.setFitToWidth(true);
        guideScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        guideScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        guideScroll.setStyle("-fx-background:white;-fx-background-color:transparent;-fx-border-color:transparent;");
        actions.setPadding(new Insets(11, 18, 13, 18));
        actions.setStyle("-fx-background-color:white;-fx-border-color:#F1DFE8;-fx-border-width:1 0 0 0;-fx-background-radius:0 0 17 17;");
        VBox rightCard = new VBox(guideScroll, actions);
        VBox.setVgrow(guideScroll, Priority.ALWAYS);
        rightCard.setMinWidth(320); rightCard.setPrefWidth(410); rightCard.setMaxWidth(440);
        rightCard.setMinHeight(0); rightCard.setStyle(card());

        HBox center = new HBox(13, boardCard, rightCard);
        center.setAlignment(Pos.CENTER); center.setMinHeight(0);
        root.setCenter(center);
        previous.setOnAction(e -> navigate(-1));
        replay.setOnAction(e -> { academy.replay(); buildBoard(); refresh(); });
        next.setOnAction(e -> nextLesson());
        reset.setOnAction(e -> { academy.restartAll(); buildBoard(); refresh(); });
        HBox footer = new HBox(9, previous, replay, next, spring(), reset);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setPadding(new Insets(7, 12, 7, 12)); footer.setStyle(card());
        root.setBottom(footer);
        BorderPane.setMargin(footer, new Insets(12,0,0,0));
        buildBoard(); refresh();
    }

    public Parent getRoot() { return root; }

    private void buildBoard() {
        GameState state = academy.practiceState();
        if (state.getDifficulty() == GameDifficulty.EASY) {
            easyBoard = new EasyBoardView(); advancedBoard = null;
            easyBoard.setOnPieceSelected(this::select);
            board = easyBoard;
        } else {
            advancedBoard = new AdvancedBoardView(state); easyBoard = null;
            advancedBoard.setOnPieceSelected(this::select);
            board = advancedBoard;
        }
        board.setManaged(false);
        boardViewport.getChildren().setAll(board);
        fitBoard(); paintBoard();
    }

    /** Same visual scaling strategy as the original GameplayView. */
    private void fitBoard() {
        if (board == null || boardViewport.getWidth() <= 0 || boardViewport.getHeight() <= 0) return;
        double scale = Math.min(1.12, Math.min(boardViewport.getWidth() / BOARD_SIZE, boardViewport.getHeight() / BOARD_SIZE));
        board.resize(BOARD_SIZE, BOARD_SIZE);
        board.setScaleX(scale); board.setScaleY(scale);
        board.relocate((boardViewport.getWidth() - BOARD_SIZE) / 2,
                (boardViewport.getHeight() - BOARD_SIZE) / 2);
    }

    private void paintBoard() {
        GameState state = academy.practiceState();
        List<Piece> choices = !busy && academy.phase() == Phase.SELECT_PIECE ? academy.guidedPieces() : List.of();
        if (easyBoard != null) {
            easyBoard.setSelectablePieces(choices);
            easyBoard.renderPieces(state);
        } else {
            advancedBoard.setSelectablePieces(choices);
            advancedBoard.renderPieces(state);
        }
    }

    private void refresh() {
        selectingLesson = true; lessonPicker.setValue(academy.lesson()); selectingLesson = false;
        GameState state = academy.practiceState();
        category.setText(academy.lesson().group().toUpperCase() + "  /  " + (academy.lesson().ordinal()+1) + " OF " + Lesson.values().length);
        heading.setText(academy.lesson().title());
        intro.setText(academy.introduction());
        difficulty.setText(switch (state.getDifficulty()) {
            case EASY -> "Easy board"; case MEDIUM -> "Medium board"; case HARD -> "Hard board";
        });
        active.setText(state.isGameOver() ? "Match complete" : academy.activePlayer() + "'s turn");
        activeDot.setFill(Color.web(state.isGameOver() ? "#49B77C" : academy.activePlayer().equals("Red") ? "#E85561" : "#4A90E2"));
        progressLabel.setText(academy.completedCount() + " of " + Lesson.values().length + " lessons complete");
        progress.setProgress((double) academy.completedCount() / Lesson.values().length);
        instruction.setText(academy.guidance());
        feedback.setText(academy.feedback());
        managed(feedback, !academy.feedback().isBlank());
        instructionCard.setStyle(academy.phase() == Phase.COMPLETE
                ? "-fx-background-color:#E9F5EE;-fx-background-radius:12;"
                : "-fx-background-color:#F8EDF3;-fx-background-radius:12;");
        refreshDice();
        actions.getChildren().clear();
        switch (academy.phase()) {
            case ROLL -> addAction("Roll dice", true, this::rollDice);
            case SELECT_PIECE -> addAction(academy.guidedPieces().get(0).getColor() == Model.GameSetup.PlayerColor.BLUE
                    ? "Select highlighted opponent" : "Move highlighted piece", true,
                    () -> select(academy.guidedPieces().get(0)));
            case REVEAL_EFFECT -> addAction(academy.lesson().group().equals("Surprises") ? "Reveal surprise" : "Apply backward effect", true, this::applyEffect);
            case QUESTION -> {
                int distance = academy.questionDistance();
                feedback.setText("Example: Which MVC component displays the interface? Answer: View. Try either outcome to learn the movement rule.");
                managed(feedback, true);
                addAction("Demonstrate correct answer  (+" + distance + ")", true, () -> question(true));
                addAction("Demonstrate incorrect answer  (−" + distance + ")", false, () -> question(false));
            }
            case COMPLETE -> {
                Label done = text("✓  Lesson completed", 15, "#287D53", true);
                actions.getChildren().add(done);
                if (academy.completedCount() == Lesson.values().length) {
                    Label all = text("All lessons completed. You're ready to play!", 13, "#287D53", false);
                    all.setWrapText(true); actions.getChildren().add(all);
                }
            }
        }
        lock(false); paintBoard();
    }

    private void refreshDice() {
        Optional<Roll> upcoming = academy.upcomingRoll();
        Optional<Roll> last = academy.lastRoll();
        Optional<Roll> displayed = upcoming.isPresent() ? upcoming : last;
        managed(diceSection, displayed.isPresent());
        if (displayed.isEmpty()) { stepsDie.setValue(1); specialDie.setValue(1); return; }
        Roll r = displayed.get();
        managed(specialBox, r.hasSpecial());
        if (r.hasSpecial()) specialName.setText(r.specialName());
        boolean newRoll = upcoming.isPresent();
        if (last.isEmpty()) {
            stepsDie.setValue(1); specialDie.setValue(1);
            diceStatus.setText("Ready to roll · guided dice");
        } else if (newRoll) {
            Roll prior = last.get();
            stepsDie.setValue(prior.steps());
            specialDie.setValue(prior.hasSpecial() && prior.specialName().equals(r.specialName()) ? prior.special() : 1);
            diceStatus.setText("Ready for the next guided roll");
        } else {
            stepsDie.setValue(r.steps());
            if (r.hasSpecial()) specialDie.setValue(r.special());
            diceStatus.setText(r.hasSpecial() ? "Steps " + r.steps() + "  •  " + r.specialName() + " " + r.special() : "Steps " + r.steps());
        }
    }

    private void rollDice() {
        if (busy || academy.phase() != Phase.ROLL) return;
        Roll result = academy.upcomingRoll().orElseThrow();
        lock(true);
        instruction.setText("Rolling…");
        diceStatus.setText("Rolling the practice dice");
        // Same physical DiceView as gameplay. Cycle through only legal values,
        // including the Boost die's 1–3 range, then reveal the scripted result.
        int specialMax = result.specialName().equals("Boost") ? 3 : 6;
        diceAnimation = new Timeline();
        for (int i = 1; i <= 7; i++) {
            final int frame = i;
            diceAnimation.getKeyFrames().add(new KeyFrame(Duration.millis(70 * frame), e -> {
                stepsDie.setValue(1 + visualRandom.nextInt(6));
                stepsDie.setRotate(frame * 45);
                if (result.hasSpecial()) {
                    specialDie.setValue(1 + visualRandom.nextInt(specialMax));
                    specialDie.setRotate(-frame * 45);
                }
            }));
        }
        diceAnimation.getKeyFrames().add(new KeyFrame(Duration.millis(560), e -> {
            stepsDie.setRotate(0); specialDie.setRotate(0);
            stepsDie.setValue(result.steps());
            if (result.hasSpecial()) specialDie.setValue(result.special());
        }));
        diceAnimation.setRate(Motion.speed());
        diceAnimation.setOnFinished(e -> process(academy.rollDice()));
        diceAnimation.play();
    }

    private void select(Piece piece) {
        if (busy || academy.phase() != Phase.SELECT_PIECE || !academy.guidedPieces().contains(piece)) return;
        lock(true); process(academy.selectPiece(piece));
    }
    private void applyEffect() {
        if (busy || academy.phase() != Phase.REVEAL_EFFECT) return;
        lock(true); process(academy.revealEffect());
    }
    private void question(boolean correct) {
        if (busy || academy.phase() != Phase.QUESTION) return;
        lock(true); process(Optional.of(academy.demonstrateQuestion(correct)));
    }

    private void process(Optional<MoveResult> move) {
        if (move.isEmpty()) {
            // Hold the completed dice face briefly before refreshing a bonus or next turn.
            PauseTransition hold = new PauseTransition(Motion.ms(380));
            hold.setOnFinished(e -> refresh()); hold.play();
            return;
        }
        MoveResult movement = move.get();
        if (movement.fromProgress() == movement.toProgress()) { refresh(); return; }
        instruction.setText("Watch the piece move.");
        GameState state = academy.practiceState();
        if (easyBoard != null) easyBoard.setSelectablePieces(List.of());
        else advancedBoard.setSelectablePieces(List.of());
        // Direct-to-finish/return are teleports, not normal track hops.
        // Keep the original piece/board graphics and reveal the new state with
        // a short fade rather than falsely animating a full track traversal.
        if (movement.toProgress() < 0 || academy.lesson() == Lesson.SURPRISE_FINISH && academy.phase() == Phase.COMPLETE) {
            FadeTransition out = new FadeTransition(Motion.ms(150), board);
            out.setToValue(.45);
            out.setOnFinished(e -> {
                paintBoard();
                FadeTransition in = new FadeTransition(Motion.ms(180), board);
                in.setToValue(1);
                in.setOnFinished(event -> refresh());
                in.play();
            });
            out.play();
        } else if (easyBoard != null) {
            easyBoard.animateMove(state, movement.piece(), movement.fromProgress(), movement.captured().orElse(null), this::refresh);
        } else {
            advancedBoard.animateMove(state, movement.piece(), movement.fromProgress(), movement.captured().orElse(null), this::refresh);
        }
    }
    private void navigate(int delta) {
        if (busy) return;
        int i = academy.lesson().ordinal() + delta;
        if (i >= 0 && i < Lesson.values().length) { academy.load(Lesson.values()[i]); buildBoard(); refresh(); }
    }
    private void nextLesson() {
        if (busy) return;
        if (academy.lesson().ordinal() + 1 < Lesson.values().length) { navigate(1); return; }
        for (Lesson l : Lesson.values()) if (!academy.isCompleted(l)) { academy.load(l); buildBoard(); refresh(); return; }
        academy.load(Lesson.RELEASE); buildBoard(); refresh();
    }
    private void lock(boolean value) {
        busy = value;
        lessonPicker.setDisable(value); actions.setDisable(value); mainMenu.setDisable(value);
        previous.setDisable(value || academy.lesson().ordinal() == 0);
        replay.setDisable(value); next.setDisable(value); reset.setDisable(value);
        next.setText(academy.lesson().ordinal() == Lesson.values().length-1 ? "Review lessons" : "Next lesson");
    }

    private void addAction(String title, boolean primary, Runnable action) {
        Button b = button(title, primary); b.setMaxWidth(Double.MAX_VALUE);
        b.setWrapText(true); b.setOnAction(e -> action.run()); actions.getChildren().add(b);
    }
    private static void managed(Region region, boolean yes) { region.setVisible(yes); region.setManaged(yes); }
    private static Region spring() { Region r = new Region(); HBox.setHgrow(r, Priority.ALWAYS); return r; }
    private static HBox legendItem(String color, String caption) {
        Circle dot = new Circle(5, Color.web(color)); Label l = text(caption, 11, MUTED, false);
        HBox item = new HBox(5, dot, l); item.setAlignment(Pos.CENTER_LEFT); return item;
    }
    private static String card() {
        return "-fx-background-color:white;-fx-background-radius:17;-fx-border-color:#EED7E3;-fx-border-radius:17;"
                + "-fx-effect:dropshadow(gaussian,rgba(113,54,88,0.09),12,0.12,0,3);";
    }
    private static Label text(String s, int size, String color, boolean bold) {
        Label l = new Label(s);
        l.setStyle("-fx-font-size:"+size+"px;-fx-text-fill:"+color+";-fx-font-weight:"+(bold?"bold":"normal")+";");
        return l;
    }
    private static Button button(String name, boolean primary) {
        Button b=new Button(name); b.setMinHeight(primary?43:36);
        b.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-cursor:hand;-fx-background-radius:10;-fx-border-radius:10;-fx-padding:8 15;"
                + "-fx-background-color:"+(primary?"linear-gradient(to bottom,#FBC1D7,#E995B7)":"#FFFFFF")+";"
                + "-fx-text-fill:"+(primary?"#4E2340":INK)+";-fx-border-color:"+(primary?"#C96491":"#E7C5D5")+";");
        UiEffects.interactive(b);
        return b;
    }
}
