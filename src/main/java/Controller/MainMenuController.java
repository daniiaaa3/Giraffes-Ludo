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
        if (view == null || onNewGame == null || onQuestionManagement == null
                || onGameHistory == null) {
            throw new IllegalArgumentException("Main menu dependencies cannot be null.");
        }
        view.getNewGameButton().setOnAction(event -> onNewGame.run());
        view.getQuestionsButton().setOnAction(event -> onQuestionManagement.run());
        view.getHistoryButton().setOnAction(event -> onGameHistory.run());
    }
}
