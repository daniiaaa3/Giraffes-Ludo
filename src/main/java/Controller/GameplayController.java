package Controller;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
import java.util.Objects;
import java.util.Random;
import Model.GigiOpponent;
import Model.SoloMatch;

import Model.BoostDiceCreator;
import Model.GameDifficulty;
import Model.GameEventListener;
import Model.GameResult;
import Model.GameSetup.PlayerEntry;
import Model.GameSnapshot;
import Model.TeamBattleCheckpoint;
import Model.GameState;
import Model.MatchReview;
import Model.MoveResult;
import Model.Piece;
import Model.QuestionDatabaseInitializer;
import Model.QuestionDatabaseStorage;
import Model.QuestionDifficulty;
import Model.QuestionEngine;
import Model.QuestionObserver;
import Model.QuestionRepository;
import Model.QuestionResultEvent;
import Model.QuestionSquareResolver;
import Model.StepsDice;
import Model.SpecialDiceCreator;
import Model.SurpriseEvent;
import Model.SurpriseEventHandler;
import Model.SurpriseEventSelector;
import Model.SurpriseSquareResolver;
import Model.TurnRollRules.Outcome;
import Model.UltraBoostDiceCreator;
import Model.SmartMoveAdvisor;
import Model.MoveRecommendation;
import Model.MovePathPreview;
import Model.BoardGuide;
import Model.EasyBoard.BoardCell;

import View.GameDialog;
import View.GameplayView;
import View.QuestionDialog;
import View.SurpriseDialog;

import javafx.application.Platform;
import javafx.stage.Window;

/**
 * Connects the gameplay UI to the game model.
 * Preserves the question bank and dice factories from Iteration 2/3.
 * Resolves chained special-square effects before ending the turn.
 * MVC: Controller. SRS: FR-3.6, FR-3.7, FR-6.9, FR-6.10.
 */
public class GameplayController {
    private final GameplayView view;
    private final GameState gameState;
    private final SmartMoveAdvisor smartMoveAdvisor =
            new SmartMoveAdvisor();
    private final StepsDice dice;
    private final SpecialDiceCreator specialDiceCreator;
    private final SpecialDiceCreator surpriseDiceCreator;
    private final SurpriseEventSelector surpriseSelector;
   
    private final SurpriseEventHandler surpriseHandler;

    private QuestionDialog questionDialog;
    private QuestionEngine questionEngine;
    // Solo is opt-in. Ordinary games and all existing challenge/tournament
    // controllers continue to use exactly their original human input path.
    private SoloMatch soloMatch;
    private GigiOpponent gigi;
    private GigiTurnScheduler gigiScheduler;
    private BiConsumer<String, String> gigiStatus;
    private boolean soloSuspended;
    private boolean soloDisposed;
    private static final double GIGI_DELAY = 420;
    private boolean gigiWasActive;

    /**
     * Enable an autonomous opponent for this two-player match.
     * Attach the view to its scene and register completion/save callbacks first.
     */
    public void enableSolo(SoloMatch match, Random random,
                           BiConsumer<String, String> status) {
        if (soloMatch != null) throw new IllegalStateException("Solo already enabled.");
        Objects.requireNonNull(match);
        if (!gameState.getPlayers().equals(match.players())
                || gameState.getDifficulty() != match.board()) {
            throw new IllegalArgumentException("Solo configuration does not match the board.");
        }
        Objects.requireNonNull(random);
        Objects.requireNonNull(status);
        soloMatch = match;
        gigi = new GigiOpponent(match.skill(), random);
        gigiStatus = status;
        gigiScheduler = new GigiTurnScheduler();
        view.setComputerPlayer(match.opponent());
        view.getRoot().sceneProperty().addListener((o, old, current) -> {
            if (current == null && old != null) disposeSolo();
            else if (current != null && !soloDisposed) refreshView();
        });
        refreshView();
    }

    /** Stop the pending decision while the leave confirmation is open. */
    public void suspendSolo() {
        if (soloMatch == null || soloDisposed) return;
        soloSuspended = true;
        gigiScheduler.cancel();
    }

    public void resumeSolo() {
        if (soloMatch == null || soloDisposed) return;
        soloSuspended = false;
        refreshView();
    }

    /** Prevent callbacks from an abandoned match reaching a later screen. */
    public void disposeSolo() {
        if (soloMatch == null || soloDisposed) return;
        soloDisposed = true;
        gigiScheduler.close();
    }

    private boolean isComputerTurn() {
        return soloMatch != null && soloMatch.isOpponent(gameState.getActivePlayer());
    }

    private boolean isComputerPlayer(PlayerEntry player) {
        return soloMatch != null && soloMatch.isOpponent(player);
    }

    private boolean humanInputAllowed() {
        return soloMatch == null || (!soloSuspended && !soloDisposed && !isComputerTurn());
    }

    private void gigiSay(String title, String detail) {
        if (gigiStatus != null && !soloDisposed) gigiStatus.accept(title, detail);
    }

    /** Called only after the real rule engine/view have settled. */
    private void updateSoloTurn() {
        if (soloMatch == null || soloDisposed || soloSuspended) return;
        if (gameState.isGameOver()) { gigiScheduler.cancel(); return; }
        if (questionInProgress || diceRolling || view.isAnimating()) return;
        gigiScheduler.cancel();
        boolean botTurn = isComputerTurn();
        if (!botTurn) {
            if (gigiWasActive) gigiSay("Your turn", "Over to you. Choose your next move!");
            gigiWasActive = false;
            return;
        }
        if (!gigiWasActive) gigiSay("Gigi's turn", "Let's see what the dice bring.");
        gigiWasActive = true;
        if (!matchCanActNow() || view.getRoot().getScene() == null) return;
        gigiScheduler.after(GIGI_DELAY, () -> {
            if (soloDisposed || soloSuspended || !isComputerTurn() || !matchCanActNow()
                    || view.getRoot().getScene() == null) return;
            if (gameState.isAwaitingRoll()) {
                gigiSay("Rolling the dice", "I'm ready!");
                handleRoll();
            } else {
                GigiOpponent.Decision decision;
                try {
                    decision = gigi.chooseMove(gameState).orElseThrow();
                } catch (RuntimeException error) {
                    System.getLogger(GameplayController.class.getName()).log(
                            System.Logger.Level.WARNING, "Gigi move evaluation failed", error);
                    List<Piece> legal = gameState.getSelectablePieces();
                    if (legal.isEmpty()) return;
                    decision = new GigiOpponent.Decision(legal.get(0), "Taking an available legal move.");
                }
                gigiSay("Choosing a piece", decision.reason());
                handlePieceSelection(decision.piece());
            }
        });
    }
    // Optional read-only recorder. All ordinary game rules and event
    // observers remain independent of the archive.
    private MatchReview.Recorder reviewRecorder;
    private Consumer<MatchReview.Recording> reviewCompletion;

    public void enableMatchReview(MatchReview.Recorder recorder,
                                  Consumer<MatchReview.Recording> completion) {
        if (reviewRecorder != null) throw new IllegalStateException("A review is already attached.");
        reviewRecorder = Objects.requireNonNull(recorder);
        reviewCompletion = Objects.requireNonNull(completion);
    }

    private void trace(Consumer<MatchReview.Recorder> action) {
        if (reviewRecorder == null) return;
        try {
            action.accept(reviewRecorder);
        } catch (RuntimeException error) {
            // A review failure must never stop a match or change its rules.
            reviewRecorder = null;
            System.getLogger(GameplayController.class.getName()).log(
                    System.Logger.Level.WARNING, "Match review recording stopped", error);
        }
    }

    private void finishReview(GameResult result) {
        trace(recorder -> reviewCompletion.accept(recorder.finish(result)));
    }

    private QuestionObserver learningObserver;
    // Smart Turn Timer (Assignment 7, Bonus 4); null when the match has none.
    private TurnTimerController turnTimer;

    /** Optional educational-history observer; attach before the first real question. */
    public void setLearningObserver(QuestionObserver observer) {
        if (questionDialog != null) throw new IllegalStateException("Attach learning observer before gameplay questions.");
        learningObserver = observer;
    }
    // Locks input during all special-square effects, including questions.
    private boolean questionInProgress;
    private final List<String> pendingCaptureMessages = new ArrayList<>();

    // US-09 / FR-8.4: told once, after the last move has been resolved.
    private Consumer<GameResult> onGameOver;
    private SaveGameHandler saveHandler;
    private TeamBattleSaveHandler teamBattleSaveHandler;
    private String saveSuccessMessage;
    private boolean diceRolling;
    private final List<GameEventListener> eventListeners = new ArrayList<>();
    private final Map<PlayerEntry, Integer> reportedTurns = new HashMap<>();

    /** Writes a snapshot somewhere durable (Bonus 1: Save and Resume). */
    @FunctionalInterface
    public interface SaveGameHandler {
        void save(GameSnapshot snapshot) throws IOException;
    }

    /** Separate save payload; team checkpoints never enter ordinary save slots. */
    @FunctionalInterface
    public interface TeamBattleSaveHandler {
        void save(TeamBattleCheckpoint checkpoint) throws IOException;
    }

    public GameplayController(
            GameplayView view,
            GameState gameState,
            StepsDice dice) {

        this(view, gameState, dice, null);
    }

    public GameplayController(
            GameplayView view,
            GameState gameState,
            StepsDice dice,
            Runnable onReturnToMenu) {

        this(view, gameState, dice, onReturnToMenu,
                new SurpriseEventSelector());
    }

    GameplayController(
            GameplayView view,
            GameState gameState,
            StepsDice dice,
            Runnable onReturnToMenu,
            SurpriseEventSelector surpriseSelector) {

        this(view, gameState, dice, onReturnToMenu,
                surpriseSelector, new UltraBoostDiceCreator());
    }

    GameplayController(
            GameplayView view,
            GameState gameState,
            StepsDice dice,
            Runnable onReturnToMenu,
            SurpriseEventSelector surpriseSelector,
            SpecialDiceCreator surpriseDiceCreator) {

        if (view == null || gameState == null
                || dice == null || surpriseSelector == null) {

            throw new IllegalArgumentException(
                    "Gameplay components cannot be null");
        }

        this.view = view;
        this.gameState = gameState;
        this.dice = dice;
        this.surpriseSelector = surpriseSelector;
        this.surpriseDiceCreator =
                java.util.Objects.requireNonNull(surpriseDiceCreator);

        this.surpriseHandler =
                new SurpriseEventHandler(gameState);

        this.specialDiceCreator =
                switch (gameState.getDifficulty()) {
                    case EASY -> null;
                    case MEDIUM -> new BoostDiceCreator();
                    case HARD -> new UltraBoostDiceCreator();
                };

        view.getRollButton().setOnAction(
                event -> { if (humanInputAllowed()) handleRoll(); });
        view.getSmartHintButton().setOnAction(
                event -> { if (humanInputAllowed()) handleSmartHint(); });

        view.setOnPieceSelected(
                piece -> { if (humanInputAllowed()) handlePieceSelection(piece); });
        view.setOnPieceHovered(
                this::handleMovePreview);

        view.setOnBoardCellSelected(
                this::handleBoardCellSelection);

        view.getSaveGameButton().setOnAction(
                event -> handleSaveGame());

        if (onReturnToMenu != null) {

            view.getMainMenuButton().setDisable(false);

            view.getMainMenuButton().setOnAction(
                    event -> onReturnToMenu.run());
        }

        for (PlayerEntry player : gameState.getPlayers()) {
            reportedTurns.put(player, gameState.getCompletedTurns(player));
        }
        useTurnTimerClock(() -> System.nanoTime() / 1_000_000L);
        // Expressive pieces: faces react to real game events only.
        addEventListener(view.getPieceReactions().listenerFor(gameState));
        refreshView();

        view.showGameMessage(
                gameState.getActivePlayer().name()
                + " goes first");
    }

private void handleSmartHint() {

    if (questionInProgress
            || view.isAnimating()
            || !gameState.isAwaitingMove()
            || gameState.isGameOver()) {

        return;
    }

    Optional<MoveRecommendation> recommendation =
            smartMoveAdvisor.recommend(gameState);

    if (recommendation.isEmpty()) {

        view.showGameMessage(
                "No legal move to recommend.");

        return;
    }

    MoveRecommendation hint =
            recommendation.orElseThrow();
    view.clearMovePreview();
    view.showRecommendedPiece(gameState, hint.piece());

    view.showGameMessage(
            "Smart Hint: Piece "
            + (hint.piece().getId() + 1)
            + " — "
            + hint.explanation());
}


    /**
     * Registers an observer of real match events (captures, answers,
     * completed turns, game over). Challenge Mode uses this; ordinary games
     * simply have no listeners.
     */
    public void addEventListener(GameEventListener listener) {
        eventListeners.add(java.util.Objects.requireNonNull(listener));
    }

    // A faulty observer must never break the game itself.
    private void fire(java.util.function.Consumer<GameEventListener> event) {
        for (GameEventListener listener : List.copyOf(eventListeners)) {
            try {
                event.accept(listener);
            } catch (RuntimeException error) {
                System.getLogger(GameplayController.class.getName()).log(
                        System.Logger.Level.ERROR,
                        "A game event listener failed", error);
            }
        }
    }

    /** Reports each newly completed turn exactly once. */
    private void reportCompletedTurns() {
        for (PlayerEntry player : gameState.getPlayers()) {
            int done = gameState.getCompletedTurns(player);
            int seen = reportedTurns.getOrDefault(player, 0);
            reportedTurns.put(player, done);
            for (int i = seen; i < done; i++) {
                trace(recorder -> recorder.turnCompleted(player));
                fire(listener -> listener.onTurnCompleted(player));
            }
        }
    }

    // ------------------------------------------------------------------
    // Assignment 7, Bonus 4: Smart Turn Timer
    // ------------------------------------------------------------------

    /**
     * (Re)builds the turn timer from the match's saved limit with the given
     * millisecond clock. The application uses the real clock; tests pass a
     * clock they move by hand. Does nothing when the match has no timer.
     */
    public void useTurnTimerClock(java.util.function.LongSupplier clock) {
        turnTimer = new TurnTimerController(gameState, view, clock,
                this::playerCanActNow, this::endTurnBecauseTimeRanOut);
        if (!turnTimer.isEnabled()) {
            turnTimer = null;
        }
    }

    /** Looks at the clock once; the view's ticker calls this every 100 ms. */
    public void tickTurnTimer() {
        if (turnTimer != null) {
            turnTimer.tick();
        }
    }

    /** @return the time left on the turn countdown, or -1 without a timer */
    public long getTurnTimerRemainingMillis() {
        return turnTimer == null ? -1 : turnTimer.getRemainingMillis();
    }

    /**
     * True only while the active player could really act: waiting for a roll
     * or a piece choice, with no question, surprise, dice roll, animation or
     * landing effect in progress.
     */
    private boolean playerCanActNow() {
        return humanInputAllowed() && matchCanActNow();
    }

    private boolean matchCanActNow() {
        return !soloDisposed && !gameState.isGameOver()
                && !questionInProgress
                && !diceRolling
                && !view.isAnimating()
                && !gameState.isResolvingLanding()
                && (gameState.isAwaitingRoll() || gameState.isAwaitingMove());
    }

    /** The countdown ended: end this player's turn, once, safely. */
    private void endTurnBecauseTimeRanOut() {
        if (!playerCanActNow()) {
            return;   // never skip a turn while something is in progress
        }
        PlayerEntry player = gameState.getActivePlayer();
        PlayerEntry next = gameState.forfeitTurn(player);
        pendingCaptureMessages.clear();
        view.showExtraRoll(false);
        view.showGameMessage("Time's up! " + player.name()
                + "'s turn is over. It is " + next.name() + "'s turn");
        trace(recorder -> recorder.timedOut(player));
        fire(listener -> listener.onTurnTimedOut(player));
        refreshView();
        fire(GameEventListener::onEffectsSettled);
    }

    /** Registers where "Save Game" writes to; without it saving is off. */
    public void setOnSaveGame(SaveGameHandler handler) {
        setOnSaveGame(handler, null);
    }

    /** A mode may supply its own navigation hint without altering save rules. */
    public void setOnSaveGame(SaveGameHandler handler, String successMessage) {
        this.saveHandler = handler;
        this.teamBattleSaveHandler = null;
        this.saveSuccessMessage = successMessage;
        refreshView();
    }

    /** Enable the dedicated Team Battle save action, preserving ordinary handlers. */
    public void setOnTeamBattleSave(TeamBattleSaveHandler handler, String successMessage) {
        if (gameState.getTeamBattleRules().isEmpty()) {
            throw new IllegalStateException("Team Battle save handlers require a team match.");
        }
        this.teamBattleSaveHandler = Objects.requireNonNull(handler);
        this.saveHandler = null;
        this.saveSuccessMessage = successMessage;
        refreshView();
    }

    /**
     * Saves the game, but only at a stable checkpoint: no question,
     * dice roll, piece movement or landing effect may be in progress.
     */
    private void handleSaveGame() {
        if (!canSaveNow()) {
            view.showGameMessage(
                    "You can save while waiting for a dice roll");
            return;
        }
        try {
            if (turnTimer != null) {
                turnTimer.rememberForSave();
            }
            if (teamBattleSaveHandler != null) {
                teamBattleSaveHandler.save(gameState.createTeamBattleCheckpoint());
            } else {
                saveHandler.save(gameState.createSnapshot());
            }
            view.showGameMessage(
                    saveSuccessMessage != null ? saveSuccessMessage
                    : soloMatch == null
                    ? "Game saved. Choose Continue Game in the main menu to resume it later"
                    : "Solo match saved. Open Play Against Gigi → Resume Solo Match later");
        } catch (IOException | RuntimeException error) {
            GameDialog.showError(ownerWindow(), "Game Not Saved",
                    "The game could not be saved: " + error.getMessage()
                    + ". Your current game continues normally.");
        }
    }

    private boolean canSaveNow() {
        return humanInputAllowed() && !questionInProgress && !diceRolling && !view.isAnimating()
                && (teamBattleSaveHandler != null ? gameState.isTeamBattleSaveCheckpoint()
                        : saveHandler != null && gameState.isSaveCheckpoint());
    }

    private void handleRoll() {
        if (soloDisposed || soloSuspended || gameState.isGameOver()) return;
        if (questionInProgress || diceRolling || view.isAnimating()) {
            return;
        }
        if (!gameState.isAwaitingRoll()) {
            view.showGameMessage("Choose a highlighted piece first");
            return;
        }
        PlayerEntry player = gameState.getActivePlayer();
        int steps = dice.roll();
        GameDifficulty difficulty = gameState.getDifficulty();
        int special = specialDiceCreator == null ? 0 : specialDiceCreator.roll();
        view.showExtraRoll(false);
        diceRolling = true;
        if (soloMatch != null || gameState.getTeamBattleRules().isPresent()) view.getMainMenuButton().setDisable(true);
        view.setSaveEnabled(false);
        fire(listener -> listener.onDiceRolled(player, steps));
        view.animateDiceRoll(steps, special, () -> {
            if (soloDisposed) return;
            diceRolling = false;
            boolean hasLegalMove;
            Outcome outcome;
            if (difficulty == GameDifficulty.EASY) {
                hasLegalMove = gameState.hasLegalMove(player, steps);
                outcome = gameState.recordRoll(player, steps);
                view.setDiceResult(steps);
            } else {
                hasLegalMove = gameState.hasLegalMove(player, steps, special);
                outcome = gameState.recordAdvancedRoll(player, steps, special);
                view.setDiceResult(steps, special);
            }
            trace(recorder -> recorder.roll(player, new MatchReview.Dice(steps, special, false), outcome));
            handleRollOutcome(outcome, player, hasLegalMove, steps);
            refreshView();
            fire(GameEventListener::onEffectsSettled);
        });
    }



    private void handlePieceSelection(Piece piece) {
        if (soloDisposed || soloSuspended || gameState.isGameOver()) return;
        if (questionInProgress
                || view.isAnimating()
                || !gameState.isAwaitingMove()
                || !gameState.getSelectablePieces().contains(piece)) {

            return;
        }

        view.clearMovePreview();

        PlayerEntry mover = gameState.getActivePlayer();

        pendingCaptureMessages.clear();
        trace(recorder -> recorder.decision(mover, piece));
        MoveResult move =
                gameState.movePieceForLanding(mover, piece);

        lockLandingInput();

        animateLanding(move, mover, false);
    }

    /**
     * Registers what happens when the game ends, for example showing
     * the final results (FR-8.4). The handler is called once, after the
     * final move and all its effects have been resolved, never earlier.
     */
    public void setOnGameOver(Consumer<GameResult> handler) {
        this.onGameOver = handler;
    }

    private void reportGameOver() {
        if (!gameState.isGameOver() || onGameOver == null) {
            return;
        }
        Consumer<GameResult> handler = onGameOver;
        onGameOver = null;
        if (gigiScheduler != null) gigiScheduler.cancel();
        finishReview(gameState.getResult().orElseThrow());
        fire(GameEventListener::onGameOver);
        view.setSelectablePieces(List.of());
        view.setRollEnabled(false);
        view.setSmartHintEnabled(false);
        handler.accept(gameState.getResult().orElseThrow());
    }

    private void lockLandingInput() {

        questionInProgress = true;
        if (soloMatch != null || gameState.getTeamBattleRules().isPresent()) view.getMainMenuButton().setDisable(true);
        view.setSaveEnabled(false);

        view.setSelectablePieces(List.of());
        view.setRollEnabled(false);
        view.setSmartHintEnabled(false);
    }

    /** A real movement may trigger another question or surprise (FR-3.7). */
    private void animateLanding(MoveResult move, PlayerEntry turnOwner, boolean directJump) {
        trace(recorder -> recorder.movement(turnOwner, move));
        rememberCapture(move, ownerOf(move.piece()));
        Runnable afterMove = () -> checkLanding(move, turnOwner);
        if (directJump || move.fromProgress() == move.toProgress()) {
            view.updateBoard(gameState);
            afterMove.run();
        } else {
            fire(listener -> listener.onPieceMoved(turnOwner));
            view.animatePieceMove(gameState, move, afterMove);
        }
    }

    private void checkLanding(MoveResult move, PlayerEntry turnOwner) {
        if (soloDisposed) return;
        Piece piece = move.piece();
        if (gameState.isGameOver() || !gameState.isResolvingLanding()
                || move.fromProgress() == move.toProgress()
                || piece.isInCastle() || piece.isFinished()) {
            finishLanding(turnOwner);
            return;
        }
        fire(listener -> listener.onPieceLanded(turnOwner, piece));
        if (SurpriseSquareResolver.isSurpriseLanding(gameState, move)) {
            Platform.runLater(() -> resolveSurprise(piece, turnOwner));
            return;
        }
        Optional<QuestionDifficulty> difficulty = QuestionSquareResolver.forPiece(gameState, piece);
        if (difficulty.isPresent()) {
            view.showGameMessage(ownerOf(piece).name() + " landed on a question square!");
            Platform.runLater(() -> resolveQuestion(piece, turnOwner, difficulty.get()));
        } else {
            finishLanding(turnOwner);
        }
    }

    private QuestionEngine questionEngine() throws IOException {
        if (questionEngine == null) {
            Path dataFolder = Path.of(System.getProperty("user.home"), ".giraffes-ludo");
            QuestionDatabaseStorage database = QuestionDatabaseInitializer.initializeForApplication(
                    dataFolder.resolve("questions.db"), dataFolder.resolve("questions.properties"));
            questionEngine = new QuestionEngine(new QuestionRepository(database));
        }
        return questionEngine;
    }

    private void resolveQuestion(Piece piece, PlayerEntry turnOwner, QuestionDifficulty difficulty) {
        if (soloDisposed) return;
        try {
            if (isComputerPlayer(turnOwner)) {
                // Use the same question bank and movement calculation, but do
                // not publish a fabricated learning answer to the human observer.
                var question = questionEngine().selectQuestion(difficulty);
                QuestionResultEvent answer = new QuestionResultEvent(question, gigi.chooseAnswer(question));
                trace(recorder -> recorder.question(turnOwner, answer));
                String feedback = (answer.isCorrect() ? "Gigi answered correctly." : "Gigi made a mistake.")
                        + " " + (answer.getMovementSteps() >= 0 ? "+" : "")
                        + answer.getMovementSteps() + " steps.";
                gigiSay("Quiz challenge", feedback);
                view.showGameMessage(feedback);
                fire(listener -> listener.onQuestionAnswered(turnOwner, answer.isCorrect()));
                gigiScheduler.after(700, () -> {
                    if (soloDisposed) return;
                    try {
                        MoveResult move = gameState.applyQuestionEffect(piece, answer.getMovementSteps());
                        animateLanding(move, turnOwner, false);
                    } catch (RuntimeException error) {
                        recoverLanding(turnOwner, "Could not complete Gigi's question.");
                    }
                });
                return;
            }
            if (questionDialog == null) {
                QuestionController questionController = new QuestionController(questionEngine());
                if (learningObserver != null) questionController.addObserver(learningObserver);
                questionDialog = new QuestionDialog(questionController);
            }
            Optional<QuestionResultEvent> result = questionDialog.showQuestion(difficulty, ownerWindow());
            if (result.isEmpty()) {
                finishLanding(turnOwner);
                return;
            }
            trace(recorder -> recorder.question(turnOwner, result.get()));
            fire(listener -> listener.onQuestionAnswered(
                    turnOwner, result.get().isCorrect()));
            MoveResult move = gameState.applyQuestionEffect(piece, result.get().getMovementSteps());
            animateLanding(move, turnOwner, false);
        } catch (IOException | RuntimeException error) {
            recoverLanding(turnOwner, "Could not complete the question: " + error.getMessage());
        }
    }

    private void resolveSurprise(Piece piece, PlayerEntry turnOwner) {
        if (soloDisposed) return;
        if (gameState.isGameOver() || !gameState.isResolvingLanding()) {
            finishLanding(turnOwner);
            return;
        }
        try {
            SurpriseEvent event = surpriseSelector.selectEvent();
            fire(listener -> listener.onSurpriseTriggered(turnOwner));
            String message = switch (event) {
                case DIRECT_TO_FINISH -> "The piece goes directly to the finish!";
                case MOVE_OPPONENT_BACKWARD -> isComputerPlayer(turnOwner)
                        ? "Gigi will choose an opposing piece and roll Steps."
                        : "Choose an opponent and a piece. Roll Steps to move it backward.";
                case RETURN_TO_CASTLE -> "The piece returns to its castle.";
                case MOVE_BACKWARD_THREE -> "The piece moves three steps backward.";
                case SKIP_NEXT_TURN -> "You lose your next turn and any earned bonus roll.";
                case ULTRABOOST_BONUS_TURN -> "You receive an immediate Steps + UltraBoost roll!";
            };
            trace(recorder -> recorder.surprise(turnOwner, event, message));
            showSurprise(event, message);
            switch (event) {
                case DIRECT_TO_FINISH -> animateLanding(surpriseHandler.applyDirectToFinish(piece), turnOwner, true);
                case RETURN_TO_CASTLE -> animateLanding(surpriseHandler.applyReturnToCastle(piece), turnOwner, true);
                case MOVE_BACKWARD_THREE -> animateLanding(surpriseHandler.applyBackwardThree(piece), turnOwner, false);
                case SKIP_NEXT_TURN -> {
                    surpriseHandler.applySkipNextTurn(turnOwner);
                    finishLanding(turnOwner);
                }
     
                case MOVE_OPPONENT_BACKWARD -> resolveOpponentBackward(turnOwner);
                case ULTRABOOST_BONUS_TURN -> rollSurpriseUltraBoost(turnOwner);
            }
        } catch (RuntimeException error) {
            recoverLanding(turnOwner, "Could not complete the surprise: " + error.getMessage());
        }
    }

    private void resolveOpponentBackward(PlayerEntry turnOwner) {

        List<Piece> eligible =
                surpriseHandler.getMovableOpponentPieces(turnOwner);

        if (eligible.isEmpty()) {

            showSurprise(
                    "No opponent has a movable piece. The surprise is cancelled.");

            finishLanding(turnOwner);
            return;
        }

        if (isComputerPlayer(turnOwner)) {
            Piece target = gigi.chooseBackwardTarget(eligible).orElseThrow();
            gigiSay("Surprise!", "Sending an opposing piece backward.");
            rollOpponentBackward(turnOwner, target);
            return;
        }

        List<PlayerEntry> opponents = gameState.getPlayers().stream()
                .filter(p -> eligible.stream()
                        .anyMatch(piece -> piece.getColor() == p.color()))
                .toList();

        List<String> names = opponents.stream()
                .map(p -> p.name() + " (" + p.color() + ")")
                .toList();

        String selected = chooseRequired("Choose opponent", names);

        PlayerEntry opponent = opponents.get(names.indexOf(selected));

        List<Piece> choices = eligible.stream()
                .filter(piece -> piece.getColor() == opponent.color())
                .toList();

        List<String> labels = choices.stream()
                .map(piece -> "Piece " + (piece.getId() + 1)
                        + " — position " + piece.getProgress())
                .toList();

        Piece target = choices.get(
                labels.indexOf(chooseRequired("Choose piece", labels)));
        rollOpponentBackward(turnOwner, target);
    }

    private void rollOpponentBackward(PlayerEntry turnOwner, Piece target) {
        int steps = dice.roll();
        view.animateDiceRoll(steps, () -> {
            Platform.runLater(() -> {
                if (soloDisposed) return;
                try {

                    view.setDiceResult(steps);
                    trace(recorder -> recorder.surpriseRoll(turnOwner,
                            new MatchReview.Dice(steps, 0, false),
                            "Opponent backward roll; " + ((steps + 1) / 2) + " steps back, subject to blocks."));

                    showSurprise(
                            "Steps: " + steps
                            + ". Move the selected piece backward "
                            + ((steps + 1) / 2)
                            + " step(s), subject to blocks.");

                    MoveResult move =
                            surpriseHandler.applyOpponentBackward(
                                    turnOwner, target, steps);

                    animateLanding(move, turnOwner, false);

                } catch (RuntimeException error) {

                    recoverLanding(
                            turnOwner,
                            "Could not move the opponent: "
                            + error.getMessage());
                }
            });
        });
    }
        
    private String chooseRequired(
            String title,
            List<String> options) {

        return SurpriseDialog.choose(
                title,
                options,
                ownerWindow());
    }

    private void rollSurpriseUltraBoost(PlayerEntry turnOwner) {
        int steps = dice.roll();
        int ultraBoost = surpriseDiceCreator.roll();
        view.showExtraRoll(false);
        view.animateDiceRoll(steps, ultraBoost, () -> {
            if (soloDisposed) return;
            try {
                Outcome outcome = surpriseHandler.applyUltraBoostBonusTurn(turnOwner, steps, ultraBoost);
                view.setUltraBoostSurpriseDiceResult(steps, ultraBoost);
                trace(recorder -> recorder.surpriseRoll(turnOwner,
                        new MatchReview.Dice(steps, ultraBoost, true),
                        "UltraBoost surprise: " + outcome.name().replace('_', ' ').toLowerCase(java.util.Locale.ROOT)));
                finishEffects(outcome);
                if (outcome == Outcome.MOVE_REQUIRED) {
                    view.showGameMessage(isComputerPlayer(turnOwner)
                            ? "UltraBoost surprise! Gigi is choosing a piece."
                            : "UltraBoost surprise! Choose a highlighted piece.");
                }
            } catch (RuntimeException error) {
                recoverLanding(turnOwner, "Could not complete UltraBoost: " + error.getMessage());
            }
        });
    }

    private Window ownerWindow() {
        return view.getRoot().getScene() == null ? null : view.getRoot().getScene().getWindow();
    }

    private void showSurprise(String message) {

        view.showGameMessage(message);
        if (isComputerTurn()) {
            gigiSay("Surprise!", message);
        } else {
            SurpriseDialog.show(message, ownerWindow());
        }
    }
    private void showSurprise(
            SurpriseEvent event,
            String message) {

        if (isComputerTurn()) {
            gigiSay("Surprise!", message);
        } else {
            SurpriseDialog.show(event, message, ownerWindow());
        }
        view.showGameMessage(message);
    }

    private PlayerEntry ownerOf(Piece piece) {
        return gameState.getPlayers().stream()
                .filter(p -> p.color() == piece.getColor()).findFirst().orElseThrow();
    }

    private void finishLanding(PlayerEntry turnOwner) {
        Outcome outcome = gameState.isResolvingLanding()
                ? gameState.finishLanding(turnOwner) : Outcome.TURN_PASSED;
        finishEffects(outcome);
    }

    private void recoverLanding(PlayerEntry turnOwner, String message) {
        if (gameState.isResolvingLanding()) {
            finishLanding(turnOwner);
        } else {
            questionInProgress = false;
            refreshView();
            fire(GameEventListener::onEffectsSettled);
            reportGameOver();
        }
        view.showGameMessage(message);
    }

    private void finishEffects(Outcome outcome) {
        questionInProgress = false;
        if (!gameState.isGameOver()) handleOutcome(outcome);
        refreshView();
        if (!pendingCaptureMessages.isEmpty()) {
            view.showGameMessage(String.join(" | ", pendingCaptureMessages));
            pendingCaptureMessages.clear();
        }
        fire(GameEventListener::onEffectsSettled);
        reportGameOver();
    }

    private void rememberCapture(MoveResult move, PlayerEntry mover) {
        if (move == null || !move.isCapture()) return;
        Piece victim = move.captured().orElseThrow();
        PlayerEntry victimOwner = ownerOf(victim);
        fire(listener -> listener.onPieceCaptured(mover, victimOwner));
        String victimName = gameState.getPlayers().stream()
                .filter(player -> player.color() == victim.getColor())
                .map(PlayerEntry::name).findFirst().orElse(victim.getColor().name());
        pendingCaptureMessages.add("Capture! " + mover.name() + " sent " + victimName + "'s piece back to the castle");
    }

    private void handleRollOutcome(Outcome outcome, PlayerEntry roller, boolean hasLegalMove, int rolled) {
        if (outcome == Outcome.THIRD_SIX_FORFEIT) {
            handleOutcome(outcome);
            return;
        }
        if (!hasLegalMove) {
            if (outcome == Outcome.TURN_PASSED) {
                view.showExtraRoll(false);
                view.showGameMessage(noMoveMessage(roller, rolled));
                return;
            }
            if (outcome == Outcome.BONUS_ROLL) {
                view.showExtraRoll(true);
                view.showGameMessage("No available moves for " + roller.name() + ", but a 6 earns an extra roll");
                return;
            }
        }
        if (outcome == Outcome.MOVE_REQUIRED && rolled == 6 && hasPieceInCastle(roller)) {
            view.showGameMessage(gameState.isAssisting(roller)
                    ? assistMessage(roller) + " — choose a piece to release or move"
                    : isComputerPlayer(roller)
                    ? "Gigi rolled a 6 and is choosing a piece."
                    : "You rolled a 6, so choose a piece to release or move");
            return;
        }
        handleOutcome(outcome);
    }

    private String noMoveMessage(PlayerEntry roller, int rolled) {
        String next = gameState.getActivePlayer().name();
        if (rolled != 6 && !hasPieceOnBoard(roller)) {
            return roller.name() + " needs a 6 to release a piece, so it is " + next + "'s turn";
        }
        return "No available moves for " + roller.name() + ", so it is " + next + "'s turn";
    }

    private boolean hasPieceInCastle(PlayerEntry player) {
        return controlledPieces(player).stream().anyMatch(Piece::isInCastle);
    }

    private boolean hasPieceOnBoard(PlayerEntry player) {
        return controlledPieces(player).stream().anyMatch(piece -> !piece.isInCastle() && !piece.isFinished());
    }

    private List<Piece> controlledPieces(PlayerEntry actor) {
        return gameState.getControlledPlayer(actor).map(gameState::getPieces).orElse(List.of());
    }

    private String assistMessage(PlayerEntry actor) {
        return actor.name() + " assists " + gameState.getControlledPlayer(actor).orElseThrow().name();
    }

    private void handleOutcome(Outcome outcome) {
        view.showExtraRoll(outcome == Outcome.BONUS_ROLL);
        PlayerEntry active = gameState.getActivePlayer();
        if (gameState.isAssisting(active)) {
            if (outcome == Outcome.MOVE_REQUIRED || outcome == Outcome.BONUS_ROLL
                    || outcome == Outcome.TURN_PASSED) {
                view.showGameMessage(assistMessage(active) + switch (outcome) {
                    case MOVE_REQUIRED -> " — choose a highlighted piece";
                    case BONUS_ROLL -> " — extra roll!";
                    default -> " — roll the dice";
                });
                return;
            }
        }
        switch (outcome) {
            case MOVE_REQUIRED -> view.showGameMessage(isComputerTurn()
                    ? "Gigi is choosing a piece to move" : "Choose a highlighted piece to move");
            case BONUS_ROLL -> view.showGameMessage(isComputerTurn()
                    ? "Gigi earned an extra roll!" : "Extra roll! Roll the dice again");
            case TURN_PASSED -> view.showGameMessage(gameState.getActivePlayer().name() + "'s turn");
            case THIRD_SIX_FORFEIT -> view.showGameMessage("Three sixes in a row, so the turn is lost. " + gameState.getActivePlayer().name() + " plays next");
        }
    }


private void refreshView() {
    reportCompletedTurns();

    view.setCurrentPlayer(
            gameState.getActivePlayer().name());

    boolean humanCanPlay = humanInputAllowed();
    view.setSelectablePieces(
            questionInProgress || !humanCanPlay
            ? List.of()
            : gameState.getSelectablePieces());

    view.setRollEnabled(
            humanCanPlay && !questionInProgress && !diceRolling
            && gameState.isAwaitingRoll());

    view.setSaveEnabled(canSaveNow());
    view.setSmartHintEnabled(
            humanCanPlay && !questionInProgress
            && gameState.isAwaitingMove()
            && !gameState.isGameOver()
            && !gameState.getSelectablePieces().isEmpty());

    view.updateBoard(gameState);
    if (gameState.getTeamBattleRules().isPresent()) {
        view.getMainMenuButton().setDisable(questionInProgress || diceRolling || view.isAnimating());
    }
    if (soloMatch != null) {
        view.getMainMenuButton().setDisable(questionInProgress || diceRolling || view.isAnimating());
        view.getRollButton().setText(isComputerTurn() ? "Gigi plays" : "Roll Dice");
        updateSoloTurn();
    }
}
private void handleBoardCellSelection(BoardCell cell) {

    if (questionInProgress
            || view.isAnimating()
            || gameState.isGameOver()) {

        view.hideBoardGuide();

        return;
    }

    var info = BoardGuide.describe(gameState, cell);

    if (info.isPresent()) {

        view.showBoardGuide(
                cell, info.orElseThrow());

    } else {

        view.hideBoardGuide();
    }
}

private void handleMovePreview(Piece piece) {

    if (piece == null
            || !humanInputAllowed()
            || questionInProgress
            || view.isAnimating()
            || gameState.isGameOver()
            || !gameState.isAwaitingMove()) {

        return;
    }

    MovePathPreview.forPiece(gameState, piece)
            .ifPresent(view::showMovePreview);
}
}
