package View;

import Model.GameTheme;

import Model.GameDifficulty;
import Model.GameState;
import Model.MoveResult;
import Model.Piece;
import Model.TrainingAcademy;
import Model.TrainingAcademy.Lesson;
import Model.TrainingAcademy.Phase;
import Model.TrainingAcademy.Roll;
import javafx.animation.*;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Path;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.shape.PathElement;
import javafx.scene.effect.DropShadow;
import javafx.util.Duration;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

/**
 * Guided practice interface built with the original EasyBoardView,
 * AdvancedBoardView and DiceView. No duplicated board art or gameplay rules.
 */
public final class HowToPlayView {
    private static final String INK = "-edu-512b45", MUTED = "-edu-795c6d", ROSE = "-edu-a54876";
    private static final String BG = "-edu-fdf3f8";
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
    private final Label intro = text("", 14, MUTED, false);
    private final Label instruction = text("", 15, INK, true);
    private final Label feedback = text("", 14, MUTED, false);
    private final Label diceStatus = text("", 13, MUTED, true);
    private final Label specialName = text("Boost", 12, MUTED, true);
    private final GameTheme educationTheme;
    private final DiceView stepsDie;
    private final DiceView specialDie;
    private final VBox specialBox;
    private final HBox diceRow = new HBox(14);
    private final HBox diceSection = new HBox(16);
    private final VBox actions = new VBox(9);
    private final VBox instructionCard = new VBox(8);
    private final ImageView instructor = new ImageView();
    private final Path speechCloud = new Path();
    private Image instructorArtwork, instructorPoses;
    private GuidePose requestedPose = GuidePose.NORMAL, displayedPose;
    private FadeTransition instructorFade;
    private enum GuidePose { NORMAL, BLINK, PRESENT, WAVE, CELEBRATE }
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
        this(onBack, GameTheme.CLASSIC_PASTEL);
    }

    public HowToPlayView(Runnable onBack, GameTheme theme) {
        educationTheme = Objects.requireNonNull(theme);
        stepsDie = new DiceView(theme);
        specialDie = new DiceView(theme);
        specialBox = new VBox(4, specialName, compactDie(specialDie));
        Objects.requireNonNull(onBack);
        root.setStyle("-fx-background-color:" + BG + ";");
        root.getStyleClass().add("education-theme-root");
        if (theme == GameTheme.MIDNIGHT) {
            root.getStyleClass().add("education-midnight");
        }
        GameThemeStyler.apply(root, theme);
        root.setPadding(new Insets(15, 20, 15, 20));

        Label title = text("How to play", 26, INK, true);
        Label subtitle = text("Learn with Gigi on the real board", 12, MUTED, false);
        VBox identity = new VBox(2, title, subtitle);
        progress.setStyle("-fx-accent:-edu-b95e88;");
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
        playerChip.setStyle("-fx-background-color:-edu-f8e9f0;-fx-background-radius:9;");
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
        lessonPicker.setStyle("-fx-background-color:-edu-ffffff;-fx-border-color:-edu-e3c9d8;-fx-border-radius:9;-fx-background-radius:9;-fx-font-size:13px;");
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
        VBox stepsBox = new VBox(4, text("Steps", 12, MUTED, true), compactDie(stepsDie));
        stepsBox.setAlignment(Pos.CENTER);
        specialBox.setAlignment(Pos.CENTER);
        diceRow.setAlignment(Pos.CENTER_LEFT);
        diceRow.getChildren().addAll(stepsBox, specialBox);
        diceStatus.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(diceStatus, Priority.ALWAYS);
        diceSection.getChildren().addAll(diceRow, diceStatus);
        diceSection.setAlignment(Pos.CENTER_LEFT);
        diceSection.setPadding(new Insets(8, 14, 8, 14));
        diceSection.setStyle("-fx-background-color:-edu-fbf1f6;-fx-background-radius:12;"
                +"-fx-border-color:-edu-f0dee7;-fx-border-radius:12;");

        HBox dialogue = createInstructorDialogue();
        // Keep the dice directly below the conversation rather than pushing
        // them to the bottom of an otherwise empty panel.
        VBox guide = new VBox(15, category, heading, dialogue, diceSection);
        guide.setPadding(new Insets(16, 18, 16, 18));
        guide.setFillWidth(true);
        ScrollPane guideScroll = new ScrollPane(guide);
        guideScroll.setFitToWidth(true);
        guideScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        guideScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        guideScroll.setStyle("-fx-background:-edu-ffffff;-fx-background-color:transparent;-fx-border-color:transparent;");
        actions.setPadding(new Insets(11, 18, 13, 18));
        actions.setStyle("-fx-background-color:-edu-ffffff;-fx-border-color:-edu-f1dfe8;-fx-border-width:1 0 0 0;-fx-background-radius:0 0 17 17;");
        // The conversation and its dice scroll together if the window is
        // unusually small; the current playable action remains pinned.
        VBox rightCard = new VBox(guideScroll, actions);
        VBox.setVgrow(guideScroll, Priority.ALWAYS);
        // Give the dialogue more of the unused horizontal space on wide
        // windows. On smaller windows the board continues to scale normally.
        rightCard.setMinWidth(320);
        rightCard.prefWidthProperty().bind(Bindings.min(550,
                Bindings.max(345, root.widthProperty().multiply(0.43))));
        rightCard.setMaxWidth(550);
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

    /**
     * The official giraffe mascot speaks the existing rule, current instruction
     * and feedback in one dialogue. Reuses the menu artwork, not new characters.
     */
    private HBox createInstructorDialogue() {
        intro.setMaxWidth(Double.MAX_VALUE);
        instruction.setMaxWidth(Double.MAX_VALUE);
        feedback.setMaxWidth(Double.MAX_VALUE);
        instructionCard.getChildren().setAll(intro, instruction, feedback);
        instructionCard.setMinWidth(0);
        instructionCard.setMaxWidth(Double.MAX_VALUE);
        instructionCard.setPadding(new Insets(30, 29, 30, 29));
        instructionCard.setAlignment(Pos.CENTER_LEFT);
        instructionCard.setStyle("-fx-background-color:transparent;");

        // One continuous hand-drawn-style outline, including the curved tail.
        // The text remains an ordinary accessible JavaFX label above the shape.
        speechCloud.setManaged(false);
        speechCloud.setMouseTransparent(true);
        speechCloud.setStrokeWidth(1.7);
        speechCloud.setStrokeLineJoin(StrokeLineJoin.ROUND);
        DropShadow cloudShadow = new DropShadow();
        cloudShadow.setRadius(8);
        cloudShadow.setOffsetY(2);
        cloudShadow.setColor(Color.rgb(113,54,88,0.08));
        speechCloud.setEffect(cloudShadow);
        StackPane cloud = new StackPane(speechCloud, instructionCard);
        cloud.setMinWidth(0);
        cloud.setMinHeight(135);
        cloud.setMaxWidth(Double.MAX_VALUE);
        cloud.setMaxHeight(Region.USE_PREF_SIZE);
        HBox.setHgrow(cloud, Priority.ALWAYS);
        Runnable redraw = () -> drawSpeechCloud(cloud.getWidth(), cloud.getHeight(),
                instructorArtwork != null);
        cloud.widthProperty().addListener((obs, before, after) -> redraw.run());
        cloud.heightProperty().addListener((obs, before, after) -> redraw.run());
        styleSpeechBubble(false);

        instructorArtwork = loadInstructorImage("/images/menu-mascots.png");
        instructorPoses = loadInstructorImage("/images/menu-mascot-poses.png");
        instructor.setPreserveRatio(true);
        instructor.setSmooth(true);
        instructor.setFitWidth(97);
        instructor.setFitHeight(182);
        instructor.setMouseTransparent(true);
        instructor.setAccessibleText("Gigi, your lesson guide");
        StackPane portrait = new StackPane(instructor);
        portrait.setAlignment(Pos.TOP_CENTER);
        portrait.setMinSize(102, 182);
        portrait.setPrefSize(102, 182);
        portrait.setMaxSize(102, 182);
        portrait.setMouseTransparent(true);
        HBox dialogue = new HBox(8, portrait, cloud);
        dialogue.setAlignment(Pos.TOP_LEFT);
        dialogue.setMinWidth(0);

        if(instructorArtwork == null) {
            // An absent optional picture never hides the lesson instructions.
            managed(portrait, false);
            return dialogue;
        }
        displayInstructorFrame(GuidePose.NORMAL);

        Timeline breathe = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(instructor.translateYProperty(), 0),
                        new KeyValue(instructor.scaleYProperty(), 1)),
                new KeyFrame(Motion.ms(1750),
                        new KeyValue(instructor.translateYProperty(), -2, Interpolator.EASE_BOTH),
                        new KeyValue(instructor.scaleYProperty(), 1.012, Interpolator.EASE_BOTH)));
        breathe.setCycleCount(Animation.INDEFINITE);
        breathe.setAutoReverse(true);

        Timeline blinking = new Timeline(
                new KeyFrame(Motion.ms(4900), e -> {
                    if(requestedPose == GuidePose.NORMAL) displayInstructorFrame(GuidePose.BLINK);
                }),
                new KeyFrame(Motion.ms(5035), e -> {
                    if(requestedPose == GuidePose.NORMAL) displayInstructorFrame(GuidePose.NORMAL);
                }));
        blinking.setCycleCount(Animation.INDEFINITE);
        ReducedMotion.observe(instructor, reduced -> {
            breathe.stop(); blinking.stop();
            if(instructorFade != null) instructorFade.stop();
            instructor.setOpacity(1);
            instructor.setTranslateY(0);
            instructor.setScaleY(1);
            displayInstructorFrame(requestedPose);
            if (instructor.getScene() != null && !reduced) {
                breathe.playFromStart();
                if(instructorPoses != null) blinking.playFromStart();
            }
        });
        return dialogue;
    }

    private void styleSpeechBubble(boolean complete) {
        speechCloud.setFill(Color.web(complete
                ? (educationTheme == GameTheme.MIDNIGHT ? "#223E35" : "#F2FBF5")
                : (educationTheme == GameTheme.CLASSIC_PASTEL
                    ? "#FFF7FB" : GameThemePalette.of(educationTheme).softSurface())));
        speechCloud.setStroke(Color.web(complete
                ? "#A8D4B9"
                : (educationTheme == GameTheme.CLASSIC_PASTEL
                    ? "#DDA9C5" : GameThemePalette.of(educationTheme).border())));
    }

    /**
     * Rounded cloud lobes that adapt to the text's available width and height.
     * The curved pointer is part of the same outline, not a detached triangle.
     * The generous text padding keeps every line inside the scalloped edges.
     */
    private void drawSpeechCloud(double w, double h, boolean hasMascot) {
        if(w < 90 || h < 100) return;
        final double left=16, right=w-16, top=21, bottom=h-21;
        final double corner=40;
        final double tailY=Math.min(59, h-54);
        List<PathElement> outline=new ArrayList<>();
        outline.add(new MoveTo(corner,top));

        // Four soft rounded lobes across the top (three in narrow windows).
        int lobes=w>=320?4:3;
        double horizontal=(w-2*corner)/lobes;
        for(int i=0;i<lobes;i++){
            double x=corner+i*horizontal;
            outline.add(new CubicCurveTo(x+horizontal*.16,0,
                    x+horizontal*.84,0,x+horizontal,top));
        }
        outline.add(new CubicCurveTo(w-10,4,w-1,23,right,38));

        // Scalloped right edge. Add lobes based on the actual dialogue height.
        int sideLobes=Math.max(1,(int)Math.round((h-76)/68));
        double vertical=(h-76)/sideLobes;
        for(int i=0;i<sideLobes;i++){
            double y=38+i*vertical;
            outline.add(new CubicCurveTo(w-1,y+vertical*.16,
                    w-1,y+vertical*.84,right,y+vertical));
        }
        outline.add(new CubicCurveTo(w-1,h-23,w-10,h-4,w-corner,bottom));

        // Return along the bottom with the same softly scalloped shape.
        for(int i=0;i<lobes;i++){
            double x=w-corner-i*horizontal;
            outline.add(new CubicCurveTo(x-horizontal*.16,h,
                    x-horizontal*.84,h,x-horizontal,bottom));
        }
        outline.add(new CubicCurveTo(10,h-4,1,h-23,left,h-38));

        if(hasMascot){
            // The tail points into the space beside the giraffe's mouth.
            double end=tailY+13;
            double remaining=h-38-end;
            int n=Math.max(1,(int)Math.round(remaining/68));
            double step=remaining/n;
            for(int i=0;i<n;i++){
                double y=h-38-i*step;
                outline.add(new CubicCurveTo(1,y-step*.16,1,y-step*.84,left,y-step));
            }
            outline.add(new CubicCurveTo(9,tailY+8,-8,tailY+5,-25,tailY+1));
            outline.add(new CubicCurveTo(-8,tailY-1,5,tailY-7,left,tailY-11));
            outline.add(new CubicCurveTo(2,tailY-23,7,5,corner,top));
        }else{
            for(int i=0;i<sideLobes;i++){
                double y=h-38-i*vertical;
                outline.add(new CubicCurveTo(1,y-vertical*.16,1,y-vertical*.84,left,y-vertical));
            }
            outline.add(new CubicCurveTo(1,23,10,4,corner,top));
        }
        outline.add(new ClosePath());
        speechCloud.getElements().setAll(outline);
    }

    private static Image loadInstructorImage(String resource) {
        try {
            URL url = HowToPlayView.class.getResource(resource);
            if(url == null) return null;
            Image image = new Image(url.toExternalForm());
            return image.isError() || image.getWidth() < 2 || image.getHeight() < 2 ? null : image;
        } catch(RuntimeException unavailable) {
            return null;
        }
    }

    /** Pose changes follow the real lesson phase, without changing any rule. */
    private void setInstructorPose(GuidePose pose) {
        requestedPose = pose;
        boolean changed = displayInstructorFrame(pose);
        if (changed && instructor.getScene() != null
                && !ReducedMotion.isEnabled(instructor)) {
            if(instructorFade != null) instructorFade.stop();
            instructor.setOpacity(.82);
            instructorFade = new FadeTransition(Motion.ms(150), instructor);
            instructorFade.setToValue(1);
            instructorFade.play();
        }
    }

    private boolean displayInstructorFrame(GuidePose pose) {
        if(instructorArtwork == null) return false;
        if(instructorPoses == null) pose = GuidePose.NORMAL;
        if(displayedPose == pose) return false;
        Image sheet = pose == GuidePose.NORMAL ? instructorArtwork : instructorPoses;
        Rectangle2D region = switch(pose) {
            case NORMAL -> new Rectangle2D(193, 1, 467, 878);
            case BLINK -> new Rectangle2D(132, 2, 267, 499);
            case WAVE -> new Rectangle2D(615, 4, 269, 497);
            case CELEBRATE -> new Rectangle2D(1128, 2, 272, 498);
            case PRESENT -> new Rectangle2D(104, 519, 320, 493);
        };
        double sx = sheet.getWidth() / (pose == GuidePose.NORMAL ? 1774.0 : 1536.0);
        double sy = sheet.getHeight() / (pose == GuidePose.NORMAL ? 887.0 : 1024.0);
        instructor.setImage(sheet);
        instructor.setViewport(new Rectangle2D(region.getMinX()*sx, region.getMinY()*sy,
                region.getWidth()*sx, region.getHeight()*sy));
        displayedPose = pose;
        return true;
    }

    private void buildBoard() {
        GameState state = academy.practiceState();
        if (state.getDifficulty() == GameDifficulty.EASY) {
            easyBoard = new EasyBoardView(educationTheme); advancedBoard = null;
            easyBoard.setOnPieceSelected(this::select);
            board = easyBoard;
        } else {
            advancedBoard = new AdvancedBoardView(state, educationTheme); easyBoard = null;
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
        intro.setText((academy.lesson() == Lesson.RELEASE && academy.phase() == Phase.ROLL
                ? "Hi, I'm Gigi! " : "") + academy.introduction());
        difficulty.setText(switch (state.getDifficulty()) {
            case EASY -> "Easy board"; case MEDIUM -> "Medium board"; case HARD -> "Hard board";
        });
        active.setText(state.isGameOver() ? "Match complete" : academy.activePlayer() + "'s turn");
        activeDot.setFill(Color.web(state.isGameOver() ? "#49B77C" : academy.activePlayer().equals("Red") ? "#E85561" : "#4A90E2"));
        progressLabel.setText(academy.completedCount() + " of " + Lesson.values().length + " lessons complete");
        progress.setProgress((double) academy.completedCount() / Lesson.values().length);
        boolean complete = academy.phase() == Phase.COMPLETE;
        instruction.setText(complete ? "Well done! Lesson complete." : academy.guidance());
        instruction.setStyle("-fx-font-size:15px;-fx-font-weight:bold;-fx-text-fill:"
                + (complete ? "-edu-287d53" : INK) + ";");
        feedback.setText(academy.feedback());
        managed(feedback, !academy.feedback().isBlank());
        styleSpeechBubble(complete);
        setInstructorPose(switch (academy.phase()) {
            case ROLL -> GuidePose.NORMAL;
            case SELECT_PIECE, REVEAL_EFFECT -> GuidePose.PRESENT;
            case QUESTION -> GuidePose.WAVE;
            case COMPLETE -> GuidePose.CELEBRATE;
        });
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
                // The giraffe already confirms completion in the bubble;
                // the footer provides Replay and Next lesson.
                if (academy.completedCount() == Lesson.values().length) {
                    Label all = text("All lessons completed. You're ready to play!", 13, "-edu-287d53", false);
                    all.setWrapText(true); actions.getChildren().add(all);
                }
            }
        }
        managed(actions, !actions.getChildren().isEmpty());
        lock(false); paintBoard();
    }

    /**
     * Display the original graphical die at a smaller visual size, reserving
     * only its compact footprint. Pip values and roll animation are unchanged.
     */
    private static StackPane compactDie(DiceView die) {
        die.setScaleX(0.72);
        die.setScaleY(0.72);
        StackPane holder = new StackPane(die);
        holder.setAlignment(Pos.CENTER);
        holder.setMinSize(72, 72);
        holder.setPrefSize(72, 72);
        holder.setMaxSize(72, 72);
        return holder;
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
        if (ReducedMotion.isEnabled(root)) {

            stepsDie.setRotate(0);
            specialDie.setRotate(0);

            stepsDie.setValue(result.steps());

            if (result.hasSpecial()) {
                specialDie.setValue(result.special());
            }

            javafx.application.Platform.runLater(
                    () -> process(academy.rollDice()));

            return;
        }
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
        setInstructorPose(GuidePose.PRESENT);
        GameState state = academy.practiceState();
        if (easyBoard != null) easyBoard.setSelectablePieces(List.of());
        else advancedBoard.setSelectablePieces(List.of());
        // Direct-to-finish/return are teleports, not normal track hops.
        // Keep the original piece/board graphics and reveal the new state with
        // a short fade rather than falsely animating a full track traversal.
        if (movement.toProgress() < 0 || academy.lesson() == Lesson.SURPRISE_FINISH && academy.phase() == Phase.COMPLETE) {
            if (ReducedMotion.isEnabled(root)) {

                board.setOpacity(1);
                refresh();

                return;
            }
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
        return "-fx-background-color:-edu-ffffff;-fx-background-radius:17;-fx-border-color:-edu-eed7e3;-fx-border-radius:17;"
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
                + "-fx-background-color:"+(primary?"linear-gradient(to bottom,-edu-fbc1d7,-edu-e995b7)":"-edu-ffffff")+";"
                + "-fx-text-fill:"+(primary?"-edu-4e2340":INK)+";-fx-border-color:"+(primary?"-edu-c96491":"-edu-e7c5d5")+";");
        UiEffects.interactive(b);
        return b;
    }
}
