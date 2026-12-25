package Controller;

import View.GameDialog;
import View.MainMenuView;

/**
 * Handles main menu navigation.
 * MVC Component: Controller
 * Iteration 3: Question Management and Game History integration.
 */
public class MainMenuController {

    public MainMenuController(MainMenuView view, Runnable onNewGame) {
        this(view, onNewGame, () -> GameDialog.showInfo(
                view.getQuestionsButton().getScene().getWindow(),
                "Question Management", "Question management is coming soon"));
    }

    public MainMenuController(MainMenuView view, Runnable onNewGame,
            Runnable onQuestionManagement) {
        this(view, onNewGame, onQuestionManagement, () -> GameDialog.showInfo(
                view.getHistoryButton().getScene().getWindow(),
                "Game History", "Game history is coming soon"));
    }

    public MainMenuController(MainMenuView view, Runnable onNewGame,
            Runnable onQuestionManagement, Runnable onGameHistory) {
        this(view, onNewGame, onQuestionManagement, onGameHistory,
                () -> { });
    }

    /** Adds Continue Game (Assignment 7, Bonus 1: Save and Resume). */
    public MainMenuController(MainMenuView view, Runnable onNewGame,
            Runnable onQuestionManagement, Runnable onGameHistory,
            Runnable onContinueGame) {
        this(view, onNewGame, onQuestionManagement, onGameHistory,
                onContinueGame, () -> { });
    }

    /** Adds Challenge Mode (Assignment 7, Bonus 2). */
    public MainMenuController(MainMenuView view, Runnable onNewGame,
            Runnable onQuestionManagement, Runnable onGameHistory,
            Runnable onContinueGame, Runnable onChallengeMode) {
        this(view, onNewGame, onQuestionManagement, onGameHistory,
                onContinueGame, onChallengeMode, () -> { });
    }

    /** Adds Settings (Assignment 7, Bonus 3). */
    public MainMenuController(MainMenuView view, Runnable onNewGame,
            Runnable onQuestionManagement, Runnable onGameHistory,
            Runnable onContinueGame, Runnable onChallengeMode,
            Runnable onSettings) {
        if (view == null || onNewGame == null || onQuestionManagement == null
                || onGameHistory == null || onContinueGame == null
                || onChallengeMode == null || onSettings == null) {
            throw new IllegalArgumentException("Main menu dependencies cannot be null.");
        }
        view.getContinueButton().setOnAction(event -> onContinueGame.run());
        view.getChallengeButton().setOnAction(event -> onChallengeMode.run());
        view.getSettingsButton().setOnAction(event -> onSettings.run());
        view.getNewGameButton().setOnAction(event -> onNewGame.run());
        view.getQuestionsButton().setOnAction(event -> onQuestionManagement.run());
        view.getHistoryButton().setOnAction(event -> onGameHistory.run());
    }
}
