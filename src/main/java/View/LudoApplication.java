package View;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import Controller.GameSetupController;
import Controller.LearningLabController;
import Controller.GameplayController;
import Controller.MainMenuController;
import Controller.QuestionManagementController;
import Controller.GameHistoryController;
import Controller.GameHistorySaveController;
import Model.AdminAuthenticationService;
import Model.GameDifficulty;
import Model.LearningRepository;
import Model.GameSetup;
import Model.GameSetup.PlayerEntry;
import Model.GameResult;
import Model.GameState;
import Model.GameHistoryRepository;
import Model.QuestionDatabaseInitializer;
import Model.QuestionDatabaseStorage;
import Model.QuestionManagementService;
import Model.QuestionRepository;
import Model.StepsDice;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.scene.text.Font;
import javafx.stage.Stage;
/**
 * Entry point and screen navigation for Giraffes Ludo.
 *
 * Iteration 2: Supports Easy, Medium and Hard gameplay.
 * Iteration 3: Adds administrator login, protected
 * Question Management, Game History navigation
 * and automatic history saving.
 */
public class LudoApplication extends Application {
    private GameplayView activeGameplayView;
    private GameState activeGameState;
    // Independent, lazily opened local educational history.
    private final LearningRepository learningRepository = new LearningRepository(
            Path.of(System.getProperty("user.home"), ".giraffes-ludo", "learning.db"));
    // Persistent game history storage.
    private final GameHistoryRepository historyRepository =
            new GameHistoryRepository(
                    Path.of(
                            System.getProperty("user.home"),
                            ".giraffes-ludo",
                            "game-history.csv"));
    @Override
    public void start(Stage primaryStage) {
        loadOptionalFonts();
        Scene scene = new Scene(
                new StackPane(), 1280, 720);
        URL stylesheet = LudoApplication.class
                .getResource("/styles/game.css");
        if (stylesheet == null) {
            throw new IllegalStateException(
                    "Missing stylesheet: /styles/game.css");
        }
        scene.getStylesheets().add(
                stylesheet.toExternalForm());
        showMainMenu(scene);
        primaryStage.setTitle("Giraffes Ludo");
        primaryStage.setScene(scene);
        primaryStage.setMinWidth(850);
        primaryStage.setMinHeight(600);
        primaryStage.show();
    }
    /**
     * Loads optional application fonts.
     */
    private static void loadOptionalFonts() {
        String[] files = {
                "Nunito-Regular",
                "Nunito-SemiBold",
                "Nunito-Bold",
                "Nunito-ExtraBold",
                "Fredoka-Regular",
                "Fredoka-SemiBold"
        };
        for (String file : files) {
            try (InputStream in = LudoApplication.class
                    .getResourceAsStream(
                            "/fonts/" + file + ".ttf")) {
                if (in != null) {
                    Font.loadFont(in, 14);
                }
            } catch (IOException ignored) {
                // Optional fonts may be missing.
            }
        }
    }
    /**
     * Displays the main menu.
     */
    private void showMainMenu(Scene scene) {
        MainMenuView view = new MainMenuView();
        new MainMenuController(
                view,
                () -> showGameSetup(scene),
                () -> showAdminLogin(scene),
                () -> showGameHistory(scene));
        view.getHowToPlayButton().setOnAction(event -> showHowToPlay(scene));
        view.getLearningLabButton().setOnAction(event -> showLearningLab(scene));
        scene.setRoot(view.getRoot());
    }

    private void showLearningLab(Scene scene) {
        try {
            Path folder = Path.of(System.getProperty("user.home"), ".giraffes-ludo");
            QuestionDatabaseStorage database = QuestionDatabaseInitializer.initializeForApplication(
                    folder.resolve("questions.db"), folder.resolve("questions.properties"));
            QuestionRepository questions = new QuestionRepository(database);
            LearningLabView view = new LearningLabView();
            new LearningLabController(view, learningRepository, questions.getAllQuestions(), () -> showMainMenu(scene));
            scene.setRoot(view.getRoot());
        } catch (IOException | RuntimeException e) {
            GameDialog.showError(scene.getWindow(), "Learning Lab unavailable",
                    "The Learning Lab could not be opened. Your existing data was not reset.");
        }
    }

    private void showHowToPlay(Scene scene) {
        HowToPlayView view = new HowToPlayView(() -> showMainMenu(scene));
        scene.setRoot(view.getRoot());
    }

    /**
     * Displays completed game history in the same window.
     *
     * SRS Requirements: FR-9.4, FR-9.5
     * User Story: US-10
     * Iteration: 3
     * Developer: Yara Jaber
     */
    private void showGameHistory(Scene scene) {
        GameHistoryView view = new GameHistoryView();
        new GameHistoryController(
                view,
                historyRepository,
                () -> showMainMenu(scene));
        scene.setRoot(view.getRoot());
    }
    /**
     * Displays administrator login in the same window.
     */
    private void showAdminLogin(Scene scene) {
        AdminAuthenticationService authentication =
                new AdminAuthenticationService();
        AdminLoginView view = new AdminLoginView();
        view.getLoginButton().setOnAction(event -> {
            boolean success = authentication.login(
                    view.getUsernameField().getText(),
                    view.getPasswordField().getText());
            if (success) {
                view.clearPassword();
                try {
                    showQuestionManagement(
                            scene, authentication);
                } catch (RuntimeException ex) {
                    authentication.logout();
                    view.showError(
                            "Unable to open Question Management: "
                            + ex.getMessage());
                }
            } else {
                view.showError(
                        "Incorrect username or password.");
                view.clearPassword();
            }
        });
        view.getBackButton().setOnAction(event -> {
            authentication.logout();
            showMainMenu(scene);
        });
        scene.setRoot(view.getRoot());
    }
    /**
     * Opens the protected Question Management screen.
     *
     * Uses writable storage outside the packaged JAR
     * so administrator changes can persist.
     */
    private void showQuestionManagement(
            Scene scene,
            AdminAuthenticationService authentication) {
        if (!authentication.isAuthenticated()) {
            throw new SecurityException(
                    "Administrator login is required.");
        }
        Path dataFolder = Path.of(
                System.getProperty("user.home"),
                ".giraffes-ludo");
        Path databasePath = dataFolder.resolve("questions.db");
        Path legacyPath = dataFolder.resolve("questions.properties");
        QuestionDatabaseStorage database;
        try {
            database = QuestionDatabaseInitializer.initializeForApplication(
                    databasePath, legacyPath);
        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Unable to initialize question database.", e);
        }
        QuestionManagementService service =
                new QuestionManagementService(
                        authentication,
                        new QuestionRepository(database),
                        database);
        QuestionManagementView view =
                new QuestionManagementView();
        new QuestionManagementController(
                view,
                service,
                authentication,
                () -> showMainMenu(scene));
        scene.setRoot(view.getRoot());
    }
    /**
     * Displays the game setup screen.
     */
    private void showGameSetup(Scene scene) {
        GameSetupView view = new GameSetupView();
        GameSetup model = new GameSetup();
        new GameSetupController(
                view,
                model,
                () -> showMainMenu(scene),
                players -> showGameplay(
                        scene,
                        players,
                        view.getSelectedDifficulty()));
        scene.setRoot(view.getRoot());
    }
    /**
     * Starts gameplay at the selected difficulty.
     *
     * Registers automatic history saving for completed games.
     * Unfinished games are not saved.
     *
     * SRS Requirements: FR-9.1, FR-9.7
     * User Story: US-10
     * Iteration: 3
     */
    private void showGameplay(
            Scene scene,
            List<PlayerEntry> players,
            String selectedDifficulty) {
        GameDifficulty difficulty =
                GameDifficulty.fromSelection(
                        selectedDifficulty);
        GameState state =
                GameState.forDifficulty(
                        players,
                        new Random(),
                        difficulty);
        // Automatically save officially completed games.
        // FR-9.1, FR-9.7 | US-10
        GameHistorySaveController.register(
                state,
                historyRepository,
                failure -> Platform.runLater(() ->
                        GameDialog.showError(
                                scene.getWindow(),
                                "History Save Failed",
                                "The game was completed, but its "
                                + "results could not be saved.")));
        // The View and Controller share the same GameState.
        GameplayView view = new GameplayView(state);
        GameplayController controller = new GameplayController(
                view,
                state,
                new StepsDice(),
                () -> confirmReturnToMenu(scene, view));

        controller.setLearningObserver(learningRepository.gameObserver(
                () -> state.getActivePlayer().name(), failure -> {
                    System.getLogger(LudoApplication.class.getName()).log(
                            System.Logger.Level.WARNING, "Could not record educational progress", failure);
                    Platform.runLater(() -> view.showGameMessage(
                            "Learning progress could not be saved. Your match continues."));
                }));
        // US-09 / FR-8.4: show the final results when the game ends.
        controller.setOnGameOver(
                result -> showResults(scene, view, result));

        activeGameState = state;
        activeGameplayView = view;
        scene.setRoot(view.getRoot());
        view.startTimer();
    }
    /**
     * Confirms whether the player wants to leave
     * an active game.
     */
    private void confirmReturnToMenu(
            Scene scene,
            GameplayView view) {
        if (activeGameplayView != view) {
            return;
        }
        view.pauseTimer();
        pauseGameClock();
        boolean leaveGame;
        try {
            leaveGame = GameDialog.confirmLeaveGame(
                    scene.getWindow());
        } catch (RuntimeException ex) {
            view.resumeTimer();
            resumeGameClock();
            throw ex;
        }
        if (!leaveGame) {
            view.resumeTimer();
            resumeGameClock();
            return;
        }
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;
        showMainMenu(scene);
    }

    // The model clock follows the on-screen timer (FR-8.4).
    private void pauseGameClock() {
        if (activeGameState != null) {
            activeGameState.pauseClock();
        }
    }

    private void resumeGameClock() {
        if (activeGameState != null) {
            activeGameState.resumeClock();
        }
    }

    /**
     * Shows the final results screen when a game ends (FR-8.4).
     * Ignored if the player has already left this game.
     */
    private void showResults(
            Scene scene,
            GameplayView view,
            GameResult result) {
        if (activeGameplayView != view) {
            return;
        }
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;

        GameResultsView results = new GameResultsView(result);
        results.getMainMenuButton().setOnAction(
                event -> showMainMenu(scene));
        scene.setRoot(results.getRoot());
    }
    /**
     * Cleans up gameplay resources when closing.
     */
    @Override
    public void stop() {
        if (activeGameplayView != null) {
            activeGameplayView.stopTimer();
        }
    }
    public static void main(String[] args) {
        launch(args);
    }
}