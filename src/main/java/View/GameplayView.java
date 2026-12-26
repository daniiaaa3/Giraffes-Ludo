package View;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import Model.GameSetup.PlayerEntry;
import Model.GameSetup.PlayerAvatar;
import Model.GameState;
import Model.GameDifficulty;
import Model.Piece;
import Model.MoveResult;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import Model.MovePathPreview;
import javafx.animation.PauseTransition;
import Model.BoardGuide.GuideInfo;
import Model.EasyBoard.BoardCell;
import javafx.geometry.Point2D;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Popup;
/**
 * Main gameplay screen for Educational Ludo.
 *
 * Shows the board and pieces, whose turn it is (with a roster of
 * all players), the elapsed time, the animated die with its Roll
 * button, an "Extra roll" badge, and short game messages.
 *
 * The layout adapts to the window size and fits 1280 x 720.
 *
 * MVC Component: View
 * Iteration: 1
 */
public class GameplayView {
    private static final double BOARD_SIZE_PIXELS = 525;
    private static final double MAX_BOARD_SCALE = 1.6;
    private final BorderPane root;
    private final Label currentPlayerLabel;
    private final StackPane currentPlayerPortrait;
    private PlayerEntry displayedActivePlayer;
    private PlayerEntry computerPlayer;
    private final Label timerLabel;
    private final Label messageLabel;
    private final Label diceLabel;
    private final Label extraRollBadge;
    private final Button rollButton;
    private final Button smartHintButton;
    private final Button saveGameButton;
    private final VBox rosterPanel;
    private final TeamBattlePanel teamBattlePanel;
    private final Button mainMenuButton;
    private final VBox rosterBox;
    private final List<RosterRow> rosterRows = new ArrayList<>();
    private final StackPane boardView;
    private final EasyBoardView easyBoardView;
    private final AdvancedBoardView advancedBoardView;
    private final DiceView graphicalDice;
    private final DiceView specialGraphicalDice;
    private Label specialName;
    private final GameDifficulty difficulty;
    private int elapsedSeconds = 0;
    private final Timeline timer;
    private final MovePreviewLayer movePreviewLayer;

    private final Popup boardGuidePopup = new Popup();

    private final PauseTransition movePreviewDelay =
            new PauseTransition(Duration.millis(350));

    // Smart Turn Timer (Assignment 7, Bonus 4): a fast ticker
    // that only asks the controller to look at the clock.
    private final Timeline turnTicker;

    private TurnTimerPanel turnTimerPanel;

    private Runnable turnTick;

    private Runnable turnSuspend;
    /** One player card in the roster. */
    private static final class RosterRow {
        final PlayerEntry player;
        final HBox card;
        final Label turnTag;
        final String hex;
        final StackPane avatar;
        RosterRow(PlayerEntry player, HBox card, Label turnTag, String hex, StackPane avatar) {
            this.player = player;
            this.card = card;
            this.turnTag = turnTag;
            this.hex = hex;
            this.avatar = avatar;
        }
    }
    public GameplayView() {
        this(null);
    }

    /** Uses the same GameState instance for gameplay and board rendering. */
    public GameplayView(GameState state) {
        this(state, Model.GameTheme.CLASSIC_PASTEL);
    }

    public GameplayView(
            GameState state, Model.GameTheme theme) {
        difficulty = state == null ? GameDifficulty.EASY : state.getDifficulty();
        root = new BorderPane();
        root.getStyleClass().addAll("menu-root", "gameplay-root");
        root.setPadding(new Insets(14, 20, 14, 20));
        // ---------------------------------------------- top bar
        currentPlayerPortrait = new StackPane(
                AvatarImages.portrait(PlayerAvatar.GIRAFFE, 34, "#E5A0BE"));
        currentPlayerLabel = new Label("Getting ready");
        currentPlayerLabel.getStyleClass().add("turn-label");
        HBox turnChip = new HBox(10, currentPlayerPortrait, currentPlayerLabel);
        turnChip.setAlignment(Pos.CENTER_LEFT);
        turnChip.getStyleClass().add("turn-chip");
        timerLabel = new Label("Time 00:00");
        timerLabel.getStyleClass().add("timer-label");
        HBox timerChip = new HBox(timerLabel);
        timerChip.setAlignment(Pos.CENTER);
        timerChip.getStyleClass().add("timer-chip");
        // Navigation stays disabled until a Controller registers
        // the application-level return action.
        mainMenuButton = new Button("Main Menu");
        mainMenuButton.getStyleClass().add("gameplay-menu-button");
        mainMenuButton.setMinWidth(Region.USE_PREF_SIZE);
        mainMenuButton.setDisable(true);
        UiEffects.interactive(mainMenuButton);
        smartHintButton = new Button("Smart Hint");
        smartHintButton.setId("smart-hint-button");
        smartHintButton.getStyleClass().add("gameplay-menu-button");
        smartHintButton.setMinWidth(Region.USE_PREF_SIZE);
        smartHintButton.setDisable(true);

        UiEffects.interactive(smartHintButton);
        // Assignment 7, Bonus 1: enabled only at a stable checkpoint.
        saveGameButton = new Button("Save Game");
        saveGameButton.setId("save-game-button");
        saveGameButton.getStyleClass().add("gameplay-menu-button");
        saveGameButton.setMinWidth(Region.USE_PREF_SIZE);
        saveGameButton.setDisable(true);
        UiEffects.interactive(saveGameButton);
        Region navigationSpacer = new Region();
        HBox.setHgrow(navigationSpacer, Priority.ALWAYS);
        turnChip.setMinWidth(Region.USE_PREF_SIZE);
        timerChip.setMinWidth(Region.USE_PREF_SIZE);
        HBox topBar = new HBox(
                10, turnChip, timerChip,
                navigationSpacer, smartHintButton,
                saveGameButton, mainMenuButton);
        topBar.setAlignment(Pos.CENTER_LEFT);
        topBar.getStyleClass().add("gameplay-top-bar");
        root.setTop(topBar);
        BorderPane.setMargin(topBar, new Insets(0, 0, 12, 0));
        // ------------------------------------- left: player roster
        Label rosterTitle = new Label(state != null && state.getTeamBattleRules().isPresent() ? "Teams" : "Players");
        rosterTitle.getStyleClass().add("panel-title");
        rosterBox = new VBox(10);
        rosterBox.setAlignment(Pos.TOP_CENTER);
        rosterPanel = new VBox(14, rosterTitle, rosterBox);
        rosterPanel.setAlignment(Pos.TOP_CENTER);
        rosterPanel.getStyleClass().add("side-panel");
        rosterPanel.setMinWidth(210);
        rosterPanel.setPrefWidth(210);
        rosterPanel.setMaxWidth(210);
        teamBattlePanel = state != null && state.getTeamBattleRules().isPresent()
                ? new TeamBattlePanel(state) : null;
        if (teamBattlePanel != null) {
            rosterPanel.getChildren().add(teamBattlePanel.getRoot());
            hideSaveGame();
        }

        // ------------------------------------------- center: board
        if (state == null || state.getDifficulty() == GameDifficulty.EASY) {
            easyBoardView = new EasyBoardView(theme);
            advancedBoardView = null;
            boardView = easyBoardView;
        } else {
            advancedBoardView = new AdvancedBoardView(state, theme);
            easyBoardView = null;
            boardView = advancedBoardView;
        }
        movePreviewLayer = new MovePreviewLayer(
                BOARD_SIZE_PIXELS,
                difficulty.getBoardSize());
        boardView.getChildren().add(movePreviewLayer);

        boardGuidePopup.setAutoHide(true);
        boardGuidePopup.setAutoFix(true);
        boardGuidePopup.setHideOnEscape(true);
        boardGuidePopup.setConsumeAutoHidingEvents(false);


        StackPane boardViewport = new StackPane();
        boardViewport.setMinSize(0, 0);
        boardViewport.setAlignment(Pos.CENTER);
        // The board is positioned and scaled by this view.
        boardView.setManaged(false);
        boardViewport.getChildren().add(boardView);
        boardViewport.widthProperty().addListener(
                (observable, oldValue, newValue) ->
                        fitBoardToViewport(boardViewport));
        boardViewport.heightProperty().addListener(
                (observable, oldValue, newValue) ->
                        fitBoardToViewport(boardViewport));
        // --------------------------------------- right: dice card
        Label diceTitle = new Label("Dice");
        diceTitle.getStyleClass().add("panel-title");
        graphicalDice = new DiceView(theme);
        graphicalDice.setValue(1);
        diceLabel = new Label("Ready to roll");
        diceLabel.getStyleClass().add("dice-caption");
        extraRollBadge = new Label("★  Extra roll");
        extraRollBadge.getStyleClass().add("extra-roll-badge");
        extraRollBadge.setVisible(false);
        extraRollBadge.setManaged(false);
        rollButton = new Button("Roll Dice");
        rollButton.getStyleClass().add("roll-button");
        rollButton.setPrefSize(160, 56);
        rollButton.setMinSize(160, 56);
        rollButton.setMaxWidth(160);
        UiEffects.interactive(rollButton);
        // Easy keeps its existing one-die layout. Advanced levels display
        // a second, independent dice graphic directly below Steps.
        VBox diceSection;
        if (difficulty == GameDifficulty.EASY) {
            specialGraphicalDice = null;
            diceSection = new VBox(
                    16, diceTitle, graphicalDice, diceLabel,
                    extraRollBadge, rollButton);
        } else {
            specialGraphicalDice = new DiceView(theme);
            specialGraphicalDice.setValue(1);

            Label stepsName = new Label("Steps (1–6)");
            stepsName.getStyleClass().add("dice-caption");
            specialName = new Label(difficulty == GameDifficulty.MEDIUM
                    ? "Boost (1–3)" : "UltraBoost (1–6)");
            specialName.getStyleClass().add("dice-caption");

            diceSection = new VBox(8, diceTitle, stepsName,
                    graphicalDice, specialName, specialGraphicalDice,
                    diceLabel, extraRollBadge, rollButton);
            diceLabel.setWrapText(true);
            diceLabel.setMaxWidth(185);
            diceLabel.setAlignment(Pos.CENTER);
            diceLabel.setStyle("-fx-text-alignment: center;");
        }
        Label keyboardHelp = new Label(
                "R: Roll dice\n"
                + "H: Smart hint\n"
                + "← →: Choose piece\n"
                + "Enter: Move piece");

        keyboardHelp.getStyleClass().add("dice-caption");

        keyboardHelp.setId("keyboard-help");

        keyboardHelp.setWrapText(true);
        keyboardHelp.setMaxWidth(180);

        diceSection.getChildren().add(keyboardHelp);

        KeyboardNavigation.install(
                root,
                rollButton,
                smartHintButton,
                keyboardHelp,
                this::isAnimating);
        diceSection.setAlignment(Pos.CENTER);
        diceSection.getStyleClass().add("side-panel");
        diceSection.setMinWidth(210);
        diceSection.setPrefWidth(210);
        diceSection.setMaxWidth(210);
        // Short windows scale the side panels down instead of overlapping.
        HBox gameArea = new HBox(
                20, new ScaleToFit(rosterPanel), boardViewport,
                new ScaleToFit(diceSection));
        gameArea.setAlignment(Pos.CENTER);
        gameArea.setMinHeight(0);
        HBox.setHgrow(boardViewport, Priority.ALWAYS);
        root.setCenter(gameArea);
        // ------------------------------------- bottom: messages
        messageLabel = new Label("Welcome to Giraffes Ludo");
        messageLabel.getStyleClass().add("message-text");
        messageLabel.setWrapText(true);
        messageLabel.setAlignment(Pos.CENTER);
        messageLabel.setMaxWidth(Double.MAX_VALUE);
        HBox messageBox = new HBox(messageLabel);
        messageBox.setAlignment(Pos.CENTER);
        messageBox.getStyleClass().add("message-bar");
        root.setBottom(messageBox);
        BorderPane.setMargin(messageBox, new Insets(12, 0, 0, 0));
        // ------------------------------------------------- timer
        timer = new Timeline(new KeyFrame(
                Duration.seconds(1), event -> updateTimer()));
        timer.setCycleCount(Timeline.INDEFINITE);
        turnTicker = new Timeline(new KeyFrame(
                Duration.millis(100), event -> {
                    if (turnTick != null) {
                        turnTick.run();
                    }
                }));
        turnTicker.setCycleCount(Timeline.INDEFINITE);
        // Never leave a ticker running once this screen has been replaced.
        root.sceneProperty().addListener((o, was, now) -> {
            if (now == null) {
                turnTicker.stop();
                if (turnTimerPanel != null) {
                    turnTimerPanel.stop();
                }
            }
        });
    }
    // ------------------------------------------------------ layout
    /**
     * Fits the board inside the available area. The board is only
     * scaled visually; its logical cell coordinates never change.
     */
    private void fitBoardToViewport(StackPane viewport) {
        double availableWidth = viewport.getWidth();
        double availableHeight = viewport.getHeight();
        if (availableWidth <= 0 || availableHeight <= 0) {
            return;
        }
        double scale = Math.min(MAX_BOARD_SCALE, Math.min(
                availableWidth / BOARD_SIZE_PIXELS,
                availableHeight / BOARD_SIZE_PIXELS));
        boardView.resize(BOARD_SIZE_PIXELS, BOARD_SIZE_PIXELS);
        boardView.setScaleX(scale);
        boardView.setScaleY(scale);
        boardView.relocate(
                (availableWidth - BOARD_SIZE_PIXELS) / 2.0,
                (availableHeight - BOARD_SIZE_PIXELS) / 2.0);
    }
    // ------------------------------------------------------ timer
    private void updateTimer() {
        elapsedSeconds++;
        timerLabel.setText(String.format("Time %02d:%02d",
                elapsedSeconds / 60, elapsedSeconds % 60));
    }
    /** Starts the game timer. */
    public void startTimer() {
        timer.play();
        startTurnTicker();
    }
    /** Stops the game timer. */
    public void stopTimer() {
        timer.stop();
        turnTicker.stop();
        if (turnTimerPanel != null) {
            turnTimerPanel.stop();
        }
    }
    /** Pauses elapsed time during a leave-game confirmation. */
    public void pauseTimer() {
        timer.pause();
        turnTicker.pause();
        if (turnSuspend != null) {
            turnSuspend.run();
        }
    }
    /** Resumes elapsed time if the player stays in the game. */
    public void resumeTimer() {
        timer.play();
        startTurnTicker();
    }

    private void startTurnTicker() {
        if (turnTick != null) {
            turnTicker.play();
        }
    }

    // ------------------------------------------- Smart Turn Timer
    /**
     * Shows the countdown card and registers what the 100 ms ticker calls.
     * Called once, only for matches that have a turn timer.
     */
    public void enableTurnTimer(Runnable tick, Runnable suspend) {
        if (turnTimerPanel == null) {
            turnTimerPanel = new TurnTimerPanel();
            // Directly below the players, above any challenge card.
            rosterPanel.getChildren().add(
                    Math.min(2, rosterPanel.getChildren().size()),
                    turnTimerPanel);
        }
        this.turnTick = tick;
        this.turnSuspend = suspend;
    }

    /** Updates the countdown card (does nothing without a timer). */
    public void showTurnTimer(Model.GameSetup.PlayerEntry player,
            long remainingMs, double fraction, boolean warning, boolean paused) {
        if (turnTimerPanel != null) {
            turnTimerPanel.show(player.name(),
                    PlayerPalette.hex(player.color()), remainingMs, fraction,
                    warning, paused);
        }
    }

    /** @return true if this match shows a turn timer */
    public boolean hasTurnTimer() {
        return turnTimerPanel != null;
    }

    /** True while the game window has a dialog or other window open on top. */
    public boolean hasOtherWindowOpen() {
        javafx.stage.Window mine = root.getScene() == null
                ? null : root.getScene().getWindow();
        for (javafx.stage.Window window : javafx.stage.Window.getWindows()) {
            if (window != mine && window.isShowing()) {
                return true;
            }
        }
        return mine instanceof javafx.stage.Stage stage && stage.isIconified();
    }
    // -------------------------------------------- status and input
    /**
     * @return the reaction manager of the visible board (faces, reactions)
     */
    public PieceReactionManager getPieceReactions() {
        return advancedBoardView == null
                ? easyBoardView.getPieceReactions()
                : advancedBoardView.getPieceReactions();
    }

    /**
     * Reports whether a piece-movement animation is running.
     *
     * **@return** true while the board animates a piece
     */
    public boolean isAnimating() {
        return advancedBoardView == null ? easyBoardView.isAnimating() : advancedBoardView.isAnimating();
    }
    /**
     * Returns the gameplay navigation button. The Controller
     * attaches its action so this View stays presentation-only.
     *
     * **@return** button for requesting a return to the main menu
     */
    public Button getMainMenuButton() {
        return mainMenuButton;
    }
    /**
     * Shows whose turn it is.
     *
     * **@param** playerName the active player's name
     */
    public void setCurrentPlayer(String playerName) {
        currentPlayerLabel.setText(playerName + "'s turn");
    }
    /**
     * Displays a short game message.
     *
     * **@param** message the text to show
     */
    public void showGameMessage(String message) {
        messageLabel.setText(message);
    }
    /** **@return** the Roll Dice button */
    public Button getRollButton() {
        return rollButton;
    }
    public Button getSmartHintButton() {
        return smartHintButton;
    }

    /** Solo mode identifies the computer by explicit identity, never by nickname alone. */
    public void setComputerPlayer(PlayerEntry computer) {
        computerPlayer = computer;
    }

    /** Adds a card (such as the challenge progress) under the roster. */
    public void addSidePanelCard(javafx.scene.Node card) {
        rosterPanel.getChildren().add(card);
    }

    /** Hides Save Game in modes that cannot be saved (Challenge Mode). */
    public void hideSaveGame() {
        saveGameButton.setVisible(false);
        saveGameButton.setManaged(false);
    }

    public Button getSaveGameButton() {
        return saveGameButton;
    }

    /**
     * Enables Save Game only when the game is at a stable checkpoint.
     * While disabled, the tooltip explains when saving is possible.
     */
    public void setSaveEnabled(boolean enabled) {
        saveGameButton.setDisable(!enabled);
        saveGameButton.setTooltip(new Tooltip(enabled
                ? "Save this game and continue it later from the main menu"
                : "You can save while waiting for a dice roll, "
                  + "not during a move, question or animation"));
    }

    /** Sets the on-screen timer, for example when a saved game resumes. */
    public void setElapsedSeconds(long seconds) {
        elapsedSeconds = (int) Math.max(0, Math.min(seconds, Integer.MAX_VALUE));
        timerLabel.setText(String.format("Time %02d:%02d",
                elapsedSeconds / 60, elapsedSeconds % 60));
    }

    public int getElapsedSeconds() {
        return elapsedSeconds;
    }

    public void setSmartHintEnabled(boolean enabled) {
        smartHintButton.setDisable(!enabled);
    }
    /**
     * Shows the die result under the die.
     *
     * **@param** result the rolled value
     */
    public void setDiceResult(int result) {
        diceLabel.setText("Rolled " + result);
    }

    /** Displays both dice and the calculated distance on a shared track. */
    public void setDiceResult(int steps, int specialValue) {

        if (difficulty == GameDifficulty.EASY) {
            setDiceResult(steps);
            return;
        }

        int trackSteps = steps * (specialValue - 1);

        String dieName = difficulty == GameDifficulty.MEDIUM
                ? "Boost" : "UltraBoost";

        specialName.setText(
                difficulty == GameDifficulty.MEDIUM
                ? "Boost (1–3)" : "UltraBoost (1–6)");

        diceLabel.setText(
                "Steps " + steps + " · " + dieName + " "
                + specialValue
                + "\nTrack movement: " + trackSteps);
    }

    public void setUltraBoostSurpriseDiceResult(
            int steps, int ultraBoost) {

        specialName.setText("Surprise UltraBoost (1–6)");

        diceLabel.setText(
                "Steps " + steps
                + " · UltraBoost " + ultraBoost
                + "\nTrack movement: "
                + (steps * (ultraBoost - 1)));
    }
    /**
     * Shows or hides the "Extra roll" badge next to the die.
     *
     * **@param** visible true while the same player rolls again
     */
    public void showExtraRoll(boolean visible) {
        extraRollBadge.setVisible(visible);
        extraRollBadge.setManaged(visible);
    }
    /**
     * Refreshes the pieces on the board and the player roster.
     *
     * **@param** gameState the current game
     */
    public void updateBoard(GameState gameState) {
        if (advancedBoardView == null) {
            easyBoardView.renderPieces(gameState);
        } else {
            advancedBoardView.renderPieces(gameState);
        }
        updateRoster(gameState);
        if (teamBattlePanel != null) teamBattlePanel.update(gameState);
    }
    /**
     * Hops a piece square by square after the Model moved it.
     *
     * **@param** gameState the game, already updated by the Model
     * **@param** piece the piece that moved
     * **@param** fromProgress progress before the move (-1 = castle)
     * **@param** onFinished called when the piece has arrived
     */
    public void animatePieceMove(
            GameState gameState,
            Piece piece,
            int fromProgress,
            Runnable onFinished) {
        if (advancedBoardView == null) {
            easyBoardView.animateMove(gameState, piece, fromProgress, onFinished);
        } else {
            advancedBoardView.animateMove(gameState, piece, fromProgress, onFinished);
        }
    }
    /**
     * Animates a model move, including any capture, before resolving landing effects.
     */
    public void animatePieceMove(GameState gameState, MoveResult move,
            Runnable onFinished) {
        Piece captured = move.captured().orElse(null);
        if (advancedBoardView == null) {
            easyBoardView.animateMove(gameState, move.piece(),
                    move.fromProgress(), captured, onFinished);
        } else {
            advancedBoardView.animateMove(gameState, move.piece(),
                    move.fromProgress(), captured, onFinished);
        }
    }

    /**
     * Registers piece selection from the board.
     *
     * **@param** handler called with the clicked piece
     */
    public void setOnPieceSelected(Consumer<Piece> handler) {
        if (advancedBoardView == null) {
            easyBoardView.setOnPieceSelected(handler);
        } else {
            advancedBoardView.setOnPieceSelected(handler);
        }
    }
    /**
     * Sets the pieces that can be selected.
     *
     * **@param** pieces the legal pieces
     */
    public void setSelectablePieces(List<Piece> pieces) {

        clearMovePreview();
        hideBoardGuide();

        if (advancedBoardView == null) {

            easyBoardView.setSelectablePieces(pieces);

        } else {

            advancedBoardView.setSelectablePieces(pieces);
        }
    }

/**
 * Highlights the recommended piece without moving it.
 */
public void showRecommendedPiece(
        GameState gameState, Piece piece) {

    if (advancedBoardView == null) {

        easyBoardView.setRecommendedPiece(piece);
        easyBoardView.renderPieces(gameState);

    } else {

        advancedBoardView.setRecommendedPiece(piece);
        advancedBoardView.renderPieces(gameState);
    }
}

    /**
     * Enables or disables the Roll Dice button.
     *
     * **@param** enabled true to allow rolling
     */
    public void setRollEnabled(boolean enabled) {
        rollButton.setDisable(!enabled);
    }
    /**
     * Animates the die before the result is applied.
     *
     * **@param** value the final die value
     * **@param** onFinished called when the animation ends
     */
    public void animateDiceRoll(int value, Runnable onFinished) {
        rollButton.setDisable(true);
        graphicalDice.animateRoll(value, onFinished);
    }

    /** Rolls Steps and the Boost/UltraBoost graphic simultaneously. */
    public void animateDiceRoll(int steps, int specialValue,
            Runnable onFinished) {
        if (specialGraphicalDice == null) {
            animateDiceRoll(steps, onFinished);
            return;
        }
        rollButton.setDisable(true);
        final int[] remaining = {2};
        Runnable onOneDieFinished = () -> {
            remaining[0]--;
            if (remaining[0] == 0 && onFinished != null) {
                onFinished.run();
            }
        };
        graphicalDice.animateRoll(steps, onOneDieFinished);
        specialGraphicalDice.animateRoll(specialValue, onOneDieFinished);
    }
    /** **@return** the root of the gameplay screen */
    public Parent getRoot() {
        return root;
    }
    // ------------------------------------------------------ roster
    private void updateRoster(GameState gameState) {
        if (rosterRows.size() != gameState.getPlayers().size()) {
            buildRoster(gameState);
        }
        PlayerEntry active = gameState.getActivePlayer();
        for (RosterRow row : rosterRows) {
            boolean isActive = row.player.equals(active);
            row.turnTag.setText(row.player.equals(computerPlayer) ? "▶  Computer" : "▶  Your Turn");
            if (teamBattlePanel != null && isActive && gameState.isAssisting(active)) {
                row.turnTag.setText("▶  Assisting");
            }
            row.card.getStyleClass().remove("roster-card-active");
            row.turnTag.setVisible(isActive);
            row.turnTag.setManaged(isActive);
            if (isActive) {
                // A soft tint of the player's own color, a clear
                // border and a gentle glow.
                row.card.getStyleClass().add("roster-card-active");
                row.card.setStyle(
                        "-fx-background-color: " + row.hex + "26;"
                        + "-fx-border-color: " + row.hex + ";"
                        + "-fx-border-width: 2.5;"
                        + "-fx-effect: dropshadow(gaussian, "
                        + row.hex + "73, 18, 0.25, 0, 4);");
            } else {
                row.card.setStyle(
                        "-fx-border-color: " + row.hex + "40;");
            }
        }
        // Only animate on an actual turn change, not on every dice/move refresh.
        if (!active.equals(displayedActivePlayer)) {
            displayedActivePlayer = active;
            currentPlayerPortrait.getChildren().setAll(
                    AvatarImages.portrait(active.avatar(), 34, PlayerPalette.hex(active.color())));

            var symbol = PlayerSymbols.badge(active.color(), 15);
            StackPane.setAlignment(symbol, Pos.BOTTOM_RIGHT);
            currentPlayerPortrait.getChildren().add(symbol);
            for (RosterRow row : rosterRows) {
                if (!row.player.equals(active)) continue;
                ScaleTransition pulse = new ScaleTransition(Motion.ms(160), row.avatar);
                pulse.setFromX(1); pulse.setFromY(1);
                pulse.setToX(1.12); pulse.setToY(1.12);
                pulse.setAutoReverse(true); pulse.setCycleCount(2);
                if (row.avatar.getScene() == null) {

                    ReducedMotion.playDecorative(row.avatar, pulse);

                } else if (!ReducedMotion.isEnabled(row.avatar)) {

                    pulse.play();
                }
            }
        }
    }
    private void buildRoster(GameState gameState) {
        rosterBox.getChildren().clear();
        rosterRows.clear();
        for (PlayerEntry player : gameState.getPlayers()) {
            String hex = PlayerPalette.hex(player.color());
            StackPane avatar = AvatarImages.portrait(player.avatar(), 40, hex);
            Label name = new Label(player.name());
            name.getStyleClass().add("roster-name");
            name.setMaxWidth(Double.MAX_VALUE);
            // "Your Turn" appears only on the active player's card.
            Label turnTag = new Label("▶  Your Turn");
            turnTag.getStyleClass().add("roster-turn-tag");
            turnTag.setMinWidth(Region.USE_PREF_SIZE);
            turnTag.setVisible(false);
            turnTag.setManaged(false);
            turnTag.setStyle(
                    "-fx-background-color: " + hex + ";"
                    + "-fx-text-fill: "
                    + (player.color()
                            == Model.GameSetup.PlayerColor.YELLOW
                            ? "#5A4200" : "#FFFFFF") + ";");
            HBox identity = new HBox(5,
                    PlayerSymbols.badge(player.color(), 15), name);
            identity.setAlignment(Pos.CENTER_LEFT);

            VBox text = new VBox(5, identity, turnTag);
            if (teamBattlePanel != null) {
                var team = gameState.getTeamBattleRules().orElseThrow().teamOf(player);
                Label membership = Theme.chip("Team " + team.id(),
                        team.id() == Model.TeamBattleRules.TeamId.A ? "pg-chip-pink" : "pg-chip-lilac");
                text.getChildren().add(1, membership);
            }
            text.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(text, Priority.ALWAYS);
            HBox card = new HBox(9, avatar, text);
            card.setAlignment(Pos.CENTER_LEFT);
            card.getStyleClass().add("roster-card");
            card.setStyle("-fx-border-color: " + hex + "40;");
            rosterRows.add(new RosterRow(player, card, turnTag, hex, avatar));
            rosterBox.getChildren().add(card);
        }
    }
    public void setOnPieceHovered(Consumer<Piece> handler) {

        Consumer<Piece> delayedHandler = piece -> {

            clearMovePreview();

            if (piece != null) {

                movePreviewDelay.setOnFinished(
                        event -> handler.accept(piece));

                movePreviewDelay.playFromStart();
            }
        };

        if (advancedBoardView == null) {

            easyBoardView.setOnPieceHovered(delayedHandler);

        } else {

            advancedBoardView.setOnPieceHovered(delayedHandler);
        }
    }

    public void showMovePreview(MovePathPreview preview) {

        hideBoardGuide();

        movePreviewLayer.show(preview);
    }
    public void clearMovePreview() {

        movePreviewDelay.stop();
        movePreviewDelay.setOnFinished(null);

        movePreviewLayer.clear();
    }
    public void setOnBoardCellSelected(
            Consumer<BoardCell> handler) {

        boardView.addEventHandler(
                MouseEvent.MOUSE_CLICKED, event -> {

            if (event.getButton() != MouseButton.PRIMARY
                    || isAnimating()) {

                return;
            }

            Point2D point = boardView.sceneToLocal(
                    event.getSceneX(),
                    event.getSceneY());

            int size = difficulty.getBoardSize();

            double cellSize = BOARD_SIZE_PIXELS / size;

            int row = (int) Math.floor(
                    point.getY() / cellSize);

            int col = (int) Math.floor(
                    point.getX() / cellSize);

            if (row >= 0 && row < size
                    && col >= 0 && col < size) {

                handler.accept(new BoardCell(row, col));
            }
        });
    }

    public void showBoardGuide(
            BoardCell cell, GuideInfo info) {

        clearMovePreview();
        hideBoardGuide();

        if (boardView.getScene() == null
                || boardView.getScene().getWindow() == null
                || !boardView.getScene()
                        .getWindow().isShowing()) {

            return;
        }

        double cellSize =
                BOARD_SIZE_PIXELS / difficulty.getBoardSize();

        Point2D anchor = boardView.localToScreen(
                (cell.col() + 1) * cellSize + 7,
                cell.row() * cellSize);

        if (anchor == null) {
            return;
        }

        BoardGuideCardView card =
                new BoardGuideCardView(
                        info,
                        this::hideBoardGuide,
                        PopupTheme.from(
                                boardView.getScene().getWindow()));

        boardGuidePopup.getContent().setAll(card);

        boardGuidePopup.show(
                boardView.getScene().getWindow(),
                anchor.getX(),
                anchor.getY());
        ReducedMotion.inherit(
                boardView.getScene().getWindow(), card);
        card.playReveal();
    }

    public void hideBoardGuide() {

        boardGuidePopup.hide();
    }
}
