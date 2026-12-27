package View;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.List;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Random;
import Controller.ChallengeSelectionController;
import Controller.GameSetupController;
import Controller.LearningLabController;
import Controller.GameplayController;
import Controller.MainMenuController;
import Controller.QuestionManagementController;
import Controller.SettingsController;
import Controller.GameHistoryController;
import Controller.GameHistorySaveController;
import Controller.CustomBoardLibraryController;
import Controller.CustomBoardStudioController;
import Model.CustomBoardDefinition;
import Model.CustomBoardRepository;
import Model.AdminAuthenticationService;
import Model.Challenge;
import Model.ChallengeType;
import Model.ClipSoundOutput;
import Model.GameDifficulty;
import Model.GameEventListener;
import Model.LearningRepository;
import Model.GameSetup;
import Model.SoloMatch;
import Model.SoloMatchRepository;
import Model.MatchReview;
import Model.MatchReviewRepository;
import Model.TurnTimerOption;
import Model.GameSetup.PlayerEntry;
import Model.GameResult;
import Model.GameSnapshot;
import Model.GameState;
import Model.SavedGameRepository;
import Model.GameHistoryRepository;
import Model.QuestionDatabaseInitializer;
import Model.QuestionDatabaseStorage;
import Model.QuestionManagementService;
import Model.QuestionRepository;
import Model.SettingsRepository;
import Model.SettingsService;
import Model.SoundEffect;
import Model.SoundManager;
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
    private GameplayController activeController;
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
    // Assignment 7, Bonus 1: one resumable save, kept apart from history.
    private final SavedGameRepository savedGames =
            new SavedGameRepository(
                    Path.of(
                            System.getProperty("user.home"),
                            ".giraffes-ludo",
                            "saved-game.properties"));
    // Assignment 7, Bonus 3: saved preferences and the sound system.
    private final SettingsService settings = new SettingsService(
            new SettingsRepository(
                    Path.of(
                            System.getProperty("user.home"),
                            ".giraffes-ludo",
                            "settings.properties")));
    private final SoundManager sound =
            new SoundManager(settings, new ClipSoundOutput());
    // Solo checkpoints/history have their own database and never enter
    // the normal match history, tournament archive or multiplayer leaderboard.
    private final SoloMatchRepository soloRepository = new SoloMatchRepository(
            Path.of(System.getProperty("user.home"), ".giraffes-ludo", "solo.db"));
    private final MatchReviewRepository reviewRepository = new MatchReviewRepository(
            Path.of(System.getProperty("user.home"), ".giraffes-ludo", "match-reviews.db"));
    private java.util.UUID lastRecordedReviewId;
    private boolean activeGameWasResumed;
    private Model.TournamentSession activeTournament;
    private final Model.TournamentSaveRepository tournamentSaves =
            new Model.TournamentSaveRepository(Path.of(System.getProperty("user.home"),
                    ".giraffes-ludo", "saved-tournaments"));
    private final Model.TournamentHistoryRepository tournamentHistory =
            new Model.TournamentHistoryRepository(Path.of(System.getProperty("user.home"),
                    ".giraffes-ludo", "tournament-history"));
    private final Model.TeamBattleSaveRepository teamBattleSaves =
            new Model.TeamBattleSaveRepository(Path.of(System.getProperty("user.home"),
                    ".giraffes-ludo", "saved-team-battles"));
    private final Model.TeamBattleHistoryRepository teamBattleHistory =
            new Model.TeamBattleHistoryRepository(Path.of(System.getProperty("user.home"),
                    ".giraffes-ludo", "team-battle-history"));
    private final CustomBoardRepository customBoardRepository =

            new CustomBoardRepository(

                    Path.of(

                            System.getProperty("user.home"),

                            ".giraffes-ludo",

                            "custom-boards"));

    @Override
    public void start(Stage primaryStage) {
        loadOptionalFonts();
        applyAnimationSpeed();
        settings.addListener(current -> applyAnimationSpeed());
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
        URL theme = LudoApplication.class
                .getResource("/styles/theme.css");
        if (theme != null) {
            scene.getStylesheets().add(theme.toExternalForm());
        }

        URL gameThemes = LudoApplication.class
                .getResource("/styles/game-themes.css");

        if (gameThemes != null) {
            scene.getStylesheets().add(
                    gameThemes.toExternalForm());
        }

        scene.rootProperty().addListener(
                (observable, previous, current) ->
                        GameThemeStyler.apply(
                                current,
                                settings.getSettings().theme(),
                                settings.getSettings()
                                        .accessibility().highContrast()));

        settings.addListener(current ->
                GameThemeStyler.apply(
                        scene.getRoot(),
                        current.theme(),
                        current.accessibility().highContrast()));
        HighContrast.setEnabled(scene,
                settings.getSettings().accessibility().highContrast());

        settings.addListener(current ->
                HighContrast.setEnabled(scene,
                        current.accessibility().highContrast()));
        LargeText.setEnabled(scene,
                settings.getSettings().accessibility().largeText());

        settings.addListener(current ->
                LargeText.setEnabled(scene,
                        current.accessibility().largeText()));
        KeyboardNavigation.setEnabled(scene,
                settings.getSettings().accessibility().keyboardNavigation());

        settings.addListener(current ->
                KeyboardNavigation.setEnabled(scene,
                        current.accessibility().keyboardNavigation()));
        ReducedMotion.setEnabled(scene,
                settings.getSettings()
                        .accessibility().reducedMotion());

        settings.addListener(current ->
                ReducedMotion.setEnabled(scene,
                        current.accessibility().reducedMotion()));
        showMainMenu(scene);
        PlayerSymbols.setEnabled(scene,
                settings.getSettings().accessibility().playerSymbols());

        settings.addListener(current ->
                PlayerSymbols.setEnabled(scene,
                        current.accessibility().playerSymbols()));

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
                () -> showGameHistory(scene),
                () -> continueSavedGame(scene),
                () -> showChallengeSelection(scene),
                () -> showSettings(scene));
        refreshContinueButton(view);
        view.getHowToPlayButton().setOnAction(event -> showHowToPlay(scene));
        view.getLearningLabButton().setOnAction(event -> showLearningLab(scene));
        view.getTournamentButton().setOnAction(event -> showTournamentSetup(scene));
        view.getTeamBattleButton().setOnAction(event -> showTeamBattleSetup(scene));
        view.getSoloButton().setOnAction(event -> showSoloSetup(scene));
        view.getReviewButton().setOnAction(event -> showReviewArchive(scene));
        view.getCustomBoardButton().setOnAction(
                event -> showCustomBoardLibrary(scene));
        scene.setRoot(view.getRoot());
    }

    // ------------------------------------------------------------------
    // Play Against Gigi: human vs local computer
    // ------------------------------------------------------------------
    private void showReviewArchive(Scene scene) {
        MatchReviewArchiveView archive = new MatchReviewArchiveView(reviewRepository,
                () -> showMainMenu(scene));
        scene.setRoot(archive.getRoot());
    }

    /**
     * Record only completed standard, solo and tournament rounds. A
     * resumed match is explicitly a segment starting at the checkpoint.
     * Recording never touches the normal save or learning repositories.
     */
    private void attachMatchReview(Scene scene, GameplayController controller, GameState state,
                                   MatchReview.Mode mode, String title, int botSeat, boolean resumed) {
        lastRecordedReviewId = null;
        try {
            controller.enableMatchReview(new MatchReview.Recorder(state, mode, title, botSeat, resumed),
                    recording -> {
                        try {
                            reviewRepository.save(recording);
                            lastRecordedReviewId = recording.summary().id();
                        } catch (IOException | RuntimeException failure) {
                            System.getLogger(LudoApplication.class.getName()).log(
                                    System.Logger.Level.WARNING, "Could not save match replay", failure);
                            Platform.runLater(() -> GameDialog.showError(scene.getWindow(),
                                    "Replay not saved",
                                    "The match finished normally but its replay could not be archived."));
                        }
                    });
        } catch (RuntimeException failure) {
            System.getLogger(LudoApplication.class.getName()).log(
                    System.Logger.Level.WARNING, "Replay recording could not start", failure);
        }
    }

    private void attachResultReview(Scene scene, javafx.scene.control.Button button,
                                    javafx.scene.Parent results) {
        java.util.UUID reviewId = lastRecordedReviewId;
        button.setVisible(reviewId != null);
        button.setManaged(reviewId != null);
        if (reviewId == null) return;
        button.setOnAction(e -> {
            try {
                MatchReview.Recording recording = reviewRepository.load(reviewId)
                        .orElseThrow(() -> new IOException("Replay not found."));
                MatchReviewView replay = new MatchReviewView(recording, () -> scene.setRoot(results),
                        settings.getSettings().theme());
                scene.setRoot(replay.getRoot());
            } catch (IOException | RuntimeException failure) {
                GameDialog.showError(scene.getWindow(), "Replay unavailable",
                        "The completed match result is still available.");
            }
        });
    }

    private void showSoloSetup(Scene scene) {
        SoloSetupView lobby = new SoloSetupView(settings.getSettings().turnTimer());
        try {
            lobby.showSaved(soloRepository.load().orElse(null));
        } catch (IOException | RuntimeException failure) {
            lobby.showSaveWarning("Saved solo match unavailable. A new match can still be started.");
        }
        lobby.getBackButton().setOnAction(event -> showMainMenu(scene));
        lobby.getHistoryButton().setOnAction(event ->
                showSoloHistory(scene, () -> scene.setRoot(lobby.getRoot())));
        lobby.getStartButton().setOnAction(event -> {
            try {
                SoloMatch match = lobby.createMatch();
                startSolo(scene, match, match.newGame(new Random(), lobby.getTurnTimer()), false);
            } catch (RuntimeException error) {
                lobby.showError(error.getMessage() == null ? "Could not start the solo match." : error.getMessage());
            }
        });
        lobby.getResumeButton().setOnAction(event -> {
            try {
                SoloMatchRepository.SavedMatch saved = soloRepository.load()
                        .orElseThrow(() -> new IOException("No saved solo match."));
                startSolo(scene, saved.match(), GameState.restore(saved.snapshot()), true);
            } catch (IOException | RuntimeException error) {
                lobby.showSaveWarning("Could not resume the saved match. Your saved data was not changed.");
            }
        });
        scene.setRoot(lobby.getRoot());
    }

    private void startSolo(Scene scene, SoloMatch match, GameState state, boolean resumed) {
        GameplayView view = new GameplayView(state, settings.getSettings().theme());
        GameplayController controller = new GameplayController(view, state, new StepsDice(),
                () -> leaveSolo(scene, view));
        attachMatchReview(scene, controller, state, MatchReview.Mode.SOLO,
                "Against Gigi · " + match.skill(), 1, resumed);
        SoloOpponentPanel panel = new SoloOpponentPanel(match);
        view.addSidePanelCard(panel.getRoot());
        controller.addEventListener(sound);
        Model.QuestionObserver recordHuman = learningRepository.gameObserver(
                () -> match.human().name(), failure -> {
                    System.getLogger(LudoApplication.class.getName()).log(System.Logger.Level.WARNING,
                            "Could not record solo learning progress", failure);
                    Platform.runLater(() -> view.showGameMessage("Learning progress could not be saved."));
                });
        controller.setLearningObserver(event -> {
            if (!match.isOpponent(state.getActivePlayer())) recordHuman.onQuestionAnswered(event);
        });
        controller.setOnSaveGame(snapshot -> soloRepository.save(match, snapshot, Instant.now()));
        controller.setOnGameOver(result -> showSoloResult(scene, view, match, result,
                TurnTimerOption.fromSeconds(state.getTurnTimerSeconds())));
        if (resumed) {
            view.setElapsedSeconds(state.getElapsedTime().toSeconds());
            view.showExtraRoll(state.isBonusRollPending());
            view.showGameMessage("Solo match resumed. " + state.getActivePlayer().name() + "'s turn.");
        }
        activeGameWasResumed = false;
        activeGameState = state;
        activeController = controller;
        activeGameplayView = view;
        scene.setRoot(view.getRoot());
        controller.enableSolo(match, new Random(), panel::show);
        view.startTimer();
    }

    private void leaveSolo(Scene scene, GameplayView view) {
        if (activeGameplayView != view || activeController == null) return;
        GameplayController controller = activeController;
        controller.suspendSolo();
        view.pauseTimer();
        pauseGameClock();
        boolean leave = false;
        try {
            leave = GameDialog.confirmLeaveGame(scene.getWindow());
        } finally {
            if (!leave) {
                resumeGameClock();
                view.resumeTimer();
                controller.resumeSolo();
            }
        }
        if (!leave) return;
        controller.disposeSolo();
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;
        activeController = null;
        showMainMenu(scene);
    }

    private void showSoloResult(Scene scene, GameplayView view, SoloMatch match,
                                GameResult result, TurnTimerOption timer) {
        if (activeGameplayView != view) return;
        activeController.disposeSolo();
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;
        activeController = null;
        sound.play(match.humanWon(result) ? SoundEffect.VICTORY : SoundEffect.DEFEAT);
        SoloResultsView results = new SoloResultsView(match, result);
        attachResultReview(scene, results.getReplayButton(), results.getRoot());
        Runnable archive = () -> {
            try {
                soloRepository.complete(match, result);
                results.showArchiveStatus(true);
            } catch (IOException | RuntimeException failure) {
                results.showArchiveStatus(false);
            }
        };
        archive.run();
        results.getRetryButton().setOnAction(e -> archive.run());
        results.getMenuButton().setOnAction(e -> showMainMenu(scene));
        results.getHistoryButton().setOnAction(e ->
                showSoloHistory(scene, () -> scene.setRoot(results.getRoot())));
        results.getRematchButton().setOnAction(e -> {
            SoloMatch next = SoloMatch.create(match.human().name(), match.human().color(),
                    match.human().avatar(), match.board(), match.skill());
            startSolo(scene, next, next.newGame(new Random(), timer), false);
        });
        scene.setRoot(results.getRoot());
    }

    private void showSoloHistory(Scene scene, Runnable back) {
        List<SoloMatchRepository.Result> data;
        String warning = null;
        try {
            data = soloRepository.history();
        } catch (IOException | RuntimeException failure) {
            data = List.of();
            warning = "Solo history could not be opened. Your records were not changed.";
        }
        SoloHistoryView history = new SoloHistoryView(data, warning);
        history.getBackButton().setOnAction(e -> back.run());
        scene.setRoot(history.getRoot());
    }

    // ------------------------------------------------------------------
    // Assignment 7, Bonus 3: Game Settings

    /** Applies the saved animation speed now and whenever it changes. */
    private void applyAnimationSpeed() {
        Motion.setUserFactor(settings.getSettings().animationSpeed().getFactor());
    }

    private void showSettings(Scene scene) {
        SettingsView view = new SettingsView();
        new SettingsController(view, settings, sound,
                () -> showMainMenu(scene));
        view.showSettings(settings.getSettings());
        scene.setRoot(view.getRoot());
    }

    // ------------------------------------------------------------------
    // Assignment 7, Bonus 2: Challenge Mode
    // ------------------------------------------------------------------

    /** Displays the challenge cards. */
    private void showChallengeSelection(Scene scene) {
        ChallengeSelectionView view = new ChallengeSelectionView();
        new ChallengeSelectionController(
                view,
                () -> showMainMenu(scene),
                (type, difficulty, name) ->
                        startChallenge(scene, type, difficulty, name));
        scene.setRoot(view.getRoot());
    }

    /**
     * Starts a challenge: an ordinary two-player match plus a
     * {@link Challenge} that follows the real game events. Challenge matches
     * are not added to the game history and cannot be saved.
     */
    private void startChallenge(
            Scene scene,
            ChallengeType type,
            GameDifficulty difficulty,
            String challengerName) {
        var players = ChallengeType.players(challengerName);
        GameState state = type.createMatch(players, difficulty);
        // Challenges use the default turn timer from Settings.
        state.setTurnTimer(settings.getSettings().turnTimer(), 0);
        Challenge challenge = type.create(players.get(0), state);

        GameplayView view = new GameplayView(
                state, settings.getSettings().theme());
        GameplayController controller = new GameplayController(
                view,
                state,
                new StepsDice(),
                () -> confirmReturnToMenu(scene, view));
        view.hideSaveGame();

        ChallengePanelView panel = new ChallengePanelView(challenge);
        panel.getRestartButton().setOnAction(event -> {
            view.stopTimer();
            startChallenge(scene, type, difficulty, challengerName);
        });
        view.addSidePanelCard(panel.getRoot());

        Runnable showResult = () -> showChallengeResult(
                scene, view, state, challenge, difficulty,
                () -> startChallenge(scene, type, difficulty, challengerName));
        controller.addEventListener(challenge);
        controller.addEventListener(sound);
        // Educational progress: only the challenger's answers count. The
        // Rival is a stand-in opponent, so its answers must not create a
        // learning profile. Each answer is recorded once, by this observer;
        // the challenge itself listens on a different channel.
        Model.QuestionObserver recorder = learningRepository.gameObserver(
                () -> state.getActivePlayer().name(), failure ->
                        System.getLogger(LudoApplication.class.getName())
                                .log(System.Logger.Level.WARNING,
                                        "Could not record educational progress",
                                        failure));
        controller.setLearningObserver(event -> {
            if (state.getActivePlayer().equals(players.get(0))) {
                recorder.onQuestionAnswered(event);
            }
        });
        controller.addEventListener(new GameEventListener() {
            @Override
            public void onEffectsSettled() {
                if (challenge.isFinished()) {
                    Platform.runLater(showResult);
                }
            }
        });
        // A match that ends first has already failed the challenge.
        controller.setOnGameOver(result -> showResult.run());

        activeGameWasResumed = false;
        activeGameState = state;
        activeController = controller;
        activeGameplayView = view;
        scene.setRoot(view.getRoot());
        view.startTimer();
    }

    /** Shows the success or failure card, once, after play has settled. */
    private void showChallengeResult(
            Scene scene,
            GameplayView view,
            GameState state,
            Challenge challenge,
            GameDifficulty difficulty,
            Runnable restart) {
        if (activeGameplayView != view || !challenge.isFinished()) {
            return;
        }
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;

        sound.play(challenge.isSuccess()
                ? SoundEffect.VICTORY : SoundEffect.DEFEAT);
        ChallengeResultView result = new ChallengeResultView(
                challenge, difficulty, state.getElapsedTime());
        result.getRestartButton().setOnAction(event -> restart.run());
        result.getMenuButton().setOnAction(
                event -> showMainMenu(scene));
        scene.setRoot(result.getRoot());
    }

    /** Enables Continue Game only if a save exists. */
    private void refreshContinueButton(MainMenuView view) {
        if (!savedGames.exists()) {
            view.setContinueAvailable(false, null);
            return;
        }
        SavedGameRepository.LoadResult found = savedGames.load();
        if (found.status() == SavedGameRepository.Status.VALID) {
            GameSnapshot saved = found.snapshot();
            view.setContinueAvailable(true,
                    "Resume your " + saved.difficulty().name().toLowerCase()
                    + " game with " + saved.players().size()
                    + " players, saved "
                    + DateTimeFormatter.ofPattern("d MMM, HH:mm")
                            .withZone(ZoneId.systemDefault())
                            .format(found.savedAt()));
        } else {
            view.setContinueAvailable(true,
                    "The saved game cannot be opened. Click for details.");
        }
    }

    /** Loads the save and starts it, or explains why it cannot. */
    private void continueSavedGame(Scene scene) {
        SavedGameRepository.LoadResult found = savedGames.load();
        switch (found.status()) {
            case VALID -> {
                GameState state;
                try {
                    state = GameState.restore(found.snapshot());
                } catch (RuntimeException error) {
                    GameDialog.showError(scene.getWindow(),
                            "Saved Game Damaged",
                            "The saved game cannot be continued. "
                            + "Its file was left unchanged.");
                    return;
                }
                startGameplay(scene, state, true,
                        found.snapshot().bonusRollPending());
            }
            case NONE -> {
                GameDialog.showInfo(scene.getWindow(), "No Saved Game",
                        "There is no saved game yet. Use Save Game "
                        + "during a match to continue it later.");
                showMainMenu(scene);
            }
            case INCOMPATIBLE -> GameDialog.showError(scene.getWindow(),
                    "Saved Game Not Compatible",
                    found.message() + " The file was left unchanged.");
            case CORRUPT -> GameDialog.showError(scene.getWindow(),
                    "Saved Game Damaged",
                    found.message() + " The file was left unchanged.");
        }
    }

    private void showLearningLab(Scene scene) {
        try {
            Path folder = Path.of(System.getProperty("user.home"), ".giraffes-ludo");
            QuestionDatabaseStorage database = QuestionDatabaseInitializer.initializeForApplication(
                    folder.resolve("questions.db"), folder.resolve("questions.properties"));
            QuestionRepository questions = new QuestionRepository(database);
            LearningLabView view = new LearningLabView(settings.getSettings().theme());
            new LearningLabController(view, learningRepository, questions.getAllQuestions(), () -> showMainMenu(scene));
            scene.setRoot(view.getRoot());
        } catch (IOException | RuntimeException e) {
            GameDialog.showError(scene.getWindow(), "Learning Lab unavailable",
                    "The Learning Lab could not be opened. Your existing data was not reset.");
        }
    }

    private void showHowToPlay(Scene scene) {
        HowToPlayView view = new HowToPlayView(() -> showMainMenu(scene), settings.getSettings().theme());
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

    /** Opens the validated two-versus-two lobby. */
    private void showTeamBattleSetup(Scene scene) {
        TeamBattleSetupView lobby = new TeamBattleSetupView(settings.getSettings().turnTimer());
        lobby.getBackButton().setOnAction(event -> showMainMenu(scene));
        lobby.getHistoryButton().setOnAction(event -> showTeamBattleHistory(scene,
                () -> scene.setRoot(lobby.getRoot())));
        lobby.getSavedButton().setOnAction(event -> showSavedTeamBattles(scene,
                () -> scene.setRoot(lobby.getRoot())));
        lobby.setOnStart(setup -> startTeamBattle(scene, setup));
        scene.setRoot(lobby.getRoot());
    }

    /** A new match owns one unique save-slot ID for its entire lifetime. */
    private void startTeamBattle(Scene scene, TeamBattleSetupView.Setup setup) {
        GameState state = GameState.forTeamBattle(setup.rules(), new Random(), setup.difficulty());
        state.setTurnTimer(setup.turnTimer(), 0);
        startTeamBattleGameplay(scene, setup, java.util.UUID.randomUUID(), state, false);
    }

    /** Both new and restored team matches use the existing cooperative engine. */
    private void startTeamBattleGameplay(Scene scene, TeamBattleSetupView.Setup setup,
            java.util.UUID id, GameState state, boolean resumed) {
        GameplayView view = new GameplayView(state, settings.getSettings().theme());
        GameplayController controller = new GameplayController(view, state, new StepsDice(),
                () -> leaveTeamBattle(scene, view));
        // The generic view is save-disabled for team matches until this dedicated
        // handler is attached. Never wire it to the ordinary save repository.
        var saveButton = view.getSaveGameButton();
        saveButton.setVisible(true);
        saveButton.setManaged(true);
        saveButton.setText("Save Team Battle");
        saveButton.setAccessibleText("Save Team Battle checkpoint");
        controller.setOnTeamBattleSave(checkpoint -> {
            if (activeGameplayView != view || activeGameState != state) {
                throw new IOException("This Team Battle is no longer active.");
            }
            teamBattleSaves.save(new Model.TeamBattleSave(id, checkpoint, Instant.now()));
        }, "Team Battle saved. Open Team Battle → Saved Team Battles to continue.");
        controller.addEventListener(sound);
        controller.setLearningObserver(learningRepository.gameObserver(
                () -> state.getActivePlayer().name(), failure ->
                        System.getLogger(LudoApplication.class.getName()).log(
                                System.Logger.Level.WARNING, "Could not record educational progress", failure)));
        controller.setOnGameOver(result -> showTeamBattleResult(scene, view, state, setup, id));
        activeGameWasResumed = false;
        activeGameState = state;
        activeGameplayView = view;
        activeController = controller;
        if (resumed) {
            view.setElapsedSeconds(state.getElapsedTime().toSeconds());
            view.showExtraRoll(state.isBonusRollPending());
            var actor = state.getActivePlayer();
            String next = state.isAssisting(actor)
                    ? actor.name() + " is assisting " + state.getControlledPlayer(actor).orElseThrow().name()
                    : actor.name() + "'s turn";
            view.showGameMessage("Team Battle resumed. " + next);
        }
        scene.setRoot(view.getRoot());
        view.startTimer();
    }

    private void leaveTeamBattle(Scene scene, GameplayView view) {
        if (activeGameplayView != view) return;
        view.pauseTimer();
        pauseGameClock();
        boolean leave = false;
        try {
            leave = GameDialog.confirmLeaveTeamBattle(scene.getWindow());
        } finally {
            if (!leave && activeGameplayView == view) {
                view.resumeTimer();
                resumeGameClock();
            }
        }
        if (!leave || activeGameplayView != view) return;
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;
        activeController = null;
        showMainMenu(scene);
    }

    private void showSavedTeamBattles(Scene scene, Runnable back) {
        List<Model.TeamBattleSaveRepository.LoadResult> entries;
        String warning = null;
        try {
            entries = teamBattleSaves.loadAll();
        } catch (IOException | RuntimeException failure) {
            entries = List.of();
            warning = "Saved Team Battles could not be opened. Please try again.";
        }
        final SavedTeamBattlesView[] screen = new SavedTeamBattlesView[1];
        screen[0] = new SavedTeamBattlesView(entries, warning, back,
                id -> resumeTeamBattle(scene, id, screen[0]),
                id -> {
                    if (scene.getRoot() != screen[0].getRoot()) return;
                    try {
                        teamBattleSaves.delete(id);
                        screen[0].setEntries(teamBattleSaves.loadAll(), null);
                    } catch (IOException | RuntimeException failure) {
                        screen[0].showError("Could not update saved Team Battles. Please try again.");
                    }
                });
        scene.setRoot(screen[0].getRoot());
    }

    private void resumeTeamBattle(Scene scene, java.util.UUID id, SavedTeamBattlesView screen) {
        if (scene.getRoot() != screen.getRoot()) return;
        var loaded = teamBattleSaves.load(id);
        if (loaded.status() != Model.TeamBattleSaveRepository.Status.VALID) {
            screen.showError("This Team Battle is no longer available. Return and reopen Saved Team Battles.");
            return;
        }
        Model.TeamBattleSave save = loaded.save();
        GameState state;
        TeamBattleSetupView.Setup setup;
        try {
            // A completed match may have a stale save if cleanup previously failed.
            if (teamBattleHistory.loadAll().records().stream().anyMatch(r -> r.id().equals(id))) {
                teamBattleSaves.delete(id);
                screen.setEntries(teamBattleSaves.loadAll(), "This Team Battle was already completed.");
                return;
            }
            state = save.restoreGame();
            setup = new TeamBattleSetupView.Setup(state.getTeamBattleRules().orElseThrow(),
                    save.difficulty(), save.turnTimer());
        } catch (IOException | RuntimeException failure) {
            screen.showError("The saved Team Battle could not be recovered. Its data was left unchanged.");
            return;
        }
        startTeamBattleGameplay(scene, setup, id, state, true);
    }

    private void showTeamBattleResult(Scene scene, GameplayView view, GameState state,
                                      TeamBattleSetupView.Setup setup, java.util.UUID id) {
        if (activeGameplayView != view || activeGameState != state || !state.isGameOver()) return;
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;
        activeController = null;
        sound.play(SoundEffect.VICTORY);
        // Reuse the save-slot ID so a completed match cannot be resumed or archived twice.
        Model.TeamBattleHistoryRecord record = Model.TeamBattleHistoryRecord.fromGame(id, state);
        TeamBattleResultsView results = new TeamBattleResultsView(record);
        saveCompletedTeamBattle(record, results);
        results.getRetryButton().setOnAction(event -> saveCompletedTeamBattle(record, results));
        results.getHistoryButton().setOnAction(event -> showTeamBattleHistory(scene,
                () -> scene.setRoot(results.getRoot())));
        results.getMenuButton().setOnAction(event -> {
            if (scene.getRoot() == results.getRoot()) showMainMenu(scene);
        });
        results.getRematchButton().setOnAction(event -> {
            if (scene.getRoot() != results.getRoot()) return;
            results.getRematchButton().setDisable(true);
            startTeamBattle(scene, setup);
        });
        scene.setRoot(results.getRoot());
    }

    private void saveCompletedTeamBattle(Model.TeamBattleHistoryRecord record,
                                         TeamBattleResultsView results) {
        try {
            teamBattleHistory.save(record);
            // Archive first, then remove only this match's checkpoint.
            teamBattleSaves.delete(record.id());
            results.showArchiveStatus(true, "Team Battle saved to history");
        } catch (IOException | RuntimeException failure) {
            System.getLogger(LudoApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not finish saving Team Battle", failure);
            results.showArchiveStatus(false, "Could not finish saving this match. Retry before leaving.");
        }
    }

    private void showTeamBattleHistory(Scene scene, Runnable back) {
        Model.TeamBattleHistoryRepository.LoadResult data;
        String warning = null;
        try {
            data = teamBattleHistory.loadAll();
        } catch (IOException | RuntimeException failure) {
            data = new Model.TeamBattleHistoryRepository.LoadResult(List.of(), 0);
            warning = "Team Battle history could not be opened. Please try again.";
        }
        TeamBattleHistoryView view = new TeamBattleHistoryView(data, warning, back, record -> {
            // Preserve filters and scroll position by returning to the same archive root.
            var archiveRoot = scene.getRoot();
            TeamBattleResultsView detail = new TeamBattleResultsView(record);
            detail.setArchiveReadOnly();
            detail.getMenuButton().setOnAction(event -> scene.setRoot(archiveRoot));
            scene.setRoot(detail.getRoot());
        });
        // Statistics use the same immutable archive snapshot and return to the same filtered list.
        final var statisticsData = data;
        final String statisticsWarning = warning;
        view.getStatisticsButton().setOnAction(event -> {
            TeamBattleStatisticsView statistics = new TeamBattleStatisticsView(
                    statisticsData, statisticsWarning, () -> scene.setRoot(view.getRoot()));
            scene.setRoot(statistics.getRoot());
        });
        scene.setRoot(view.getRoot());
    }

    /** Opens a tournament lobby using the same validated setup as a normal game. */
    private void showTournamentSetup(Scene scene) {
        TournamentSetupView view = new TournamentSetupView();
        view.setSelectedTurnTimer(settings.getSettings().turnTimer());
        GameSetupView lobby = view.getPlayerSetup();
        view.getHistoryButton().setOnAction(event -> showTournamentHistory(scene,
                () -> scene.setRoot(view.getRoot())));
        view.getSavedButton().setOnAction(event -> showSavedTournaments(scene,
                () -> scene.setRoot(view.getRoot())));
        new GameSetupController(lobby, new GameSetup(),
                () -> showMainMenu(scene),
                players -> {
                    Model.TournamentSession tournament = new Model.TournamentSession(
                            players, GameDifficulty.fromSelection(lobby.getSelectedDifficulty()),
                            view.getSelectedRounds());
                    activeTournament = tournament;
                    startTournamentRound(scene, tournament, lobby.getSelectedTurnTimer());
                });
        scene.setRoot(view.getRoot());
    }

    /** Every new round uses the existing real board, dice and question engine. */
    private void startTournamentRound(Scene scene, Model.TournamentSession tournament,
                                      Model.TurnTimerOption timer) {
        if (activeTournament != tournament) return;
        int round = tournament.startRound();
        GameState state = GameState.forDifficulty(tournament.getPlayers(),
                new Random(), tournament.getDifficulty());
        state.setTurnTimer(timer, 0);
        startTournamentGameplay(scene, tournament, round, timer, state, false);
    }

    /** Resumed rounds reuse the same controller without starting a second round. */
    private void startTournamentGameplay(Scene scene, Model.TournamentSession tournament,
            int round, Model.TurnTimerOption timer, GameState state, boolean resumed) {
        GameplayView view = new GameplayView(state, settings.getSettings().theme());
        GameplayController controller = new GameplayController(view, state, new StepsDice(),
                () -> leaveTournamentRound(scene, view, tournament));
        attachMatchReview(scene, controller, state, MatchReview.Mode.TOURNAMENT,
                "Tournament round " + round, -1, resumed);
        // The existing save control writes only into this tournament's own slot.
        view.getSaveGameButton().setText("Save Tournament");
        view.getSaveGameButton().setAccessibleText("Save tournament checkpoint");
        controller.setOnSaveGame(snapshot -> {
            if (activeTournament != tournament || activeGameplayView != view) {
                throw new IOException("This tournament is no longer active.");
            }
            tournamentSaves.save(new Model.TournamentSave(tournament.createCheckpoint(),
                    timer, snapshot, Instant.now()));
        }, "Tournament saved. Open Tournament Mode → Saved Tournaments to continue.");
        javafx.scene.control.Label roundLabel = Theme.chip(
                "TOURNAMENT • " + round + " / " + tournament.getTotalRounds(), "pg-chip-cream");
        roundLabel.setId("tournament-round-indicator");
        roundLabel.setWrapText(true);
        view.addSidePanelCard(roundLabel);
        controller.addEventListener(sound);
        controller.setLearningObserver(learningRepository.gameObserver(
                () -> state.getActivePlayer().name(), failure ->
                        System.getLogger(LudoApplication.class.getName()).log(
                                System.Logger.Level.WARNING, "Could not record educational progress", failure)));
        controller.setOnGameOver(result ->
                showTournamentRoundResult(scene, view, tournament, round, timer, result));

        activeGameWasResumed = false; // Never delete the regular game save.
        activeGameState = state;
        activeController = controller;
        activeGameplayView = view;
        if (resumed) {
            view.setElapsedSeconds(state.getElapsedTime().toSeconds());
            view.showExtraRoll(state.isBonusRollPending());
            view.showGameMessage("Tournament resumed. " + state.getActivePlayer().name() + "'s turn");
        }
        scene.setRoot(view.getRoot());
        view.startTimer();
    }

    /** Leaving discards only unsaved progress, not the tournament's disk slot. */
    private void leaveTournamentRound(Scene scene, GameplayView view,
            Model.TournamentSession tournament) {
        if (activeGameplayView != view || activeTournament != tournament) return;
        view.pauseTimer();
        pauseGameClock();
        boolean leave;
        try {
            leave = GameDialog.confirmLeaveTournament(scene.getWindow());
        } finally {
            if (activeGameplayView == view) {
                view.resumeTimer();
                resumeGameClock();
            }
        }
        if (!leave || activeGameplayView != view || activeTournament != tournament) return;
        view.stopTimer();
        tournament.abandon();
        activeGameplayView = null;
        activeGameState = null;
        activeController = null;
        activeTournament = null;
        showMainMenu(scene);
    }

    private void showTournamentRoundResult(Scene scene, GameplayView view,
            Model.TournamentSession tournament, int round,
            Model.TurnTimerOption timer, GameResult result) {
        if (activeGameplayView != view || activeTournament != tournament) return;
        tournament.recordRound(round, result);
        view.stopTimer();
        activeGameplayView = null;
        activeGameState = null;
        activeController = null;
        sound.play(SoundEffect.VICTORY);
        showTournamentStandings(scene, tournament, timer, false);
    }

    private void showTournamentStandings(Scene scene, Model.TournamentSession tournament,
            Model.TurnTimerOption timer, boolean resumed) {
        boolean completed = tournament.getPhase() == Model.TournamentSession.Phase.COMPLETED;
        TournamentStandingsView standings = new TournamentStandingsView(tournament);
        if (completed) {
            saveCompletedTournament(tournament, standings);
            standings.getRetryButton().setOnAction(event -> saveCompletedTournament(tournament, standings));
            standings.getHistoryButton().setOnAction(event -> showTournamentHistory(scene,
                    () -> scene.setRoot(standings.getRoot())));
        } else {
            if (resumed) {
                standings.showCheckpointStatus("Tournament resumed • your points are preserved");
            } else {
                saveTournamentBetweenRounds(tournament, timer, standings);
            }
            standings.getSaveExitButton().setOnAction(event -> {
                if (activeTournament != tournament || scene.getRoot() != standings.getRoot()) return;
                if (saveTournamentBetweenRounds(tournament, timer, standings)) {
                    activeTournament = null;
                    showMainMenu(scene);
                }
            });
        }
        standings.getNextButton().setOnAction(event -> {
            if (activeTournament == tournament && scene.getRoot() == standings.getRoot()
                    && tournament.getPhase() == Model.TournamentSession.Phase.BETWEEN_ROUNDS) {
                standings.getNextButton().setDisable(true);
                startTournamentRound(scene, tournament, timer);
            }
        });
        standings.getMenuButton().setOnAction(event -> {
            if (activeTournament != tournament || scene.getRoot() != standings.getRoot()) return;
            if (!completed) {
                if (!GameDialog.confirmEndTournament(scene.getWindow())) return;
                try {
                    tournamentSaves.delete(tournament.getId());
                } catch (IOException | RuntimeException failure) {
                    standings.showCheckpointStatus("Could not delete the save. Please try again.");
                    return;
                }
                tournament.abandon();
            }
            activeTournament = null;
            showMainMenu(scene);
        });
        scene.setRoot(standings.getRoot());
    }

    private boolean saveTournamentBetweenRounds(Model.TournamentSession tournament,
            Model.TurnTimerOption timer, TournamentStandingsView standings) {
        try {
            tournamentSaves.save(Model.TournamentSave.captureBetweenRounds(tournament, timer, Instant.now()));
            standings.showCheckpointStatus("Tournament saved • continue whenever you like");
            return true;
        } catch (IOException | RuntimeException failure) {
            System.getLogger(LudoApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not save tournament checkpoint", failure);
            standings.showCheckpointStatus("Could not save this checkpoint. Try Save & Exit again.");
            return false;
        }
    }

    private void saveCompletedTournament(Model.TournamentSession tournament, TournamentStandingsView standings) {
        try {
            tournamentHistory.save(tournament);
            // Archive first so a failed archive write can still be retried.
            tournamentSaves.delete(tournament.getId());
            standings.showArchiveStatus(true, "Tournament saved to history");
        } catch (IOException | RuntimeException failure) {
            System.getLogger(LudoApplication.class.getName()).log(System.Logger.Level.WARNING,
                    "Could not finish saving tournament", failure);
            standings.showArchiveStatus(false, "Could not finish saving tournament. You can retry before leaving.");
        }
    }

    private void showSavedTournaments(Scene scene, Runnable back) {
        List<Model.TournamentSaveRepository.LoadResult> entries;
        String warning = null;
        try {
            entries = tournamentSaves.loadAll();
        } catch (IOException | RuntimeException failure) {
            entries = List.of();
            warning = "Saved tournaments could not be opened. Please try again.";
        }
        final SavedTournamentsView[] screen = new SavedTournamentsView[1];
        screen[0] = new SavedTournamentsView(entries, warning, back,
                id -> resumeTournament(scene, id, screen[0]),
                id -> {
                    if (scene.getRoot() != screen[0].getRoot()) return;
                    try {
                        tournamentSaves.delete(id);
                        screen[0].setEntries(tournamentSaves.loadAll(), null);
                    } catch (IOException | RuntimeException failure) {
                        screen[0].showError("Could not update saved tournaments. Please try again.");
                    }
                });
        scene.setRoot(screen[0].getRoot());
    }

    private void resumeTournament(Scene scene, java.util.UUID id, SavedTournamentsView screen) {
        if (scene.getRoot() != screen.getRoot()) return;
        var loaded = tournamentSaves.load(id);
        if (loaded.status() != Model.TournamentSaveRepository.Status.VALID) {
            screen.showError("This tournament is no longer available. Return and reopen Saved Tournaments.");
            return;
        }
        Model.TournamentSave save = loaded.save();
        Model.TournamentSession tournament;
        GameState state;
        try {
            // An archived tournament must never be replayed from a stale save.
            if (tournamentHistory.loadAll().records().stream().anyMatch(r -> r.id().equals(id))) {
                tournamentSaves.delete(id);
                screen.setEntries(tournamentSaves.loadAll(), "This championship was already completed.");
                return;
            }
            tournament = save.restoreTournament();
            state = save.restoreActiveRound().orElse(null);
        } catch (IOException | RuntimeException failure) {
            screen.showError("The saved tournament could not be recovered. Its data was left unchanged.");
            return;
        }
        activeTournament = tournament;
        if (state != null) {
            startTournamentGameplay(scene, tournament, save.nextRoundNumber(), save.turnTimer(), state, true);
        } else {
            showTournamentStandings(scene, tournament, save.turnTimer(), true);
        }
    }

    private void showTournamentHistory(Scene scene, Runnable back) {
        Model.TournamentHistoryRepository.LoadResult data;
        String warning = null;
        try {
            data = tournamentHistory.loadAll();
        } catch (IOException | RuntimeException failure) {
            data = new Model.TournamentHistoryRepository.LoadResult(List.of(), 0);
            warning = "Tournament history could not be opened. Please try again.";
        }
        TournamentHistoryView view = new TournamentHistoryView(data, warning, back, record -> {
            // Keep the actual archive screen, including search, filters and sort order.
            var archiveRoot = scene.getRoot();
            var scroll = (javafx.scene.control.ScrollPane)
                    archiveRoot.lookup("#tournament-history-scroll");
            double scrollPosition = scroll.getVvalue();

            TournamentStandingsView detail = new TournamentStandingsView(record.toSession());
            detail.setArchiveReadOnly();
            detail.getMenuButton().setOnAction(event -> {
                if (scene.getRoot() != detail.getRoot()) return;
                scene.setRoot(archiveRoot);
                // Restore the position after the original archive has been laid out again.
                archiveRoot.applyCss();
                archiveRoot.layout();
                scroll.setVvalue(scrollPosition);
            });
            scene.setRoot(detail.getRoot());
        });
        scene.setRoot(view.getRoot());
    }

    /**
     * Displays the game setup screen.
     */
    private void showGameSetup(Scene scene) {
        GameSetupView view = new GameSetupView();
        view.setSelectedTurnTimer(settings.getSettings().turnTimer());
        GameSetup model = new GameSetup();
        new GameSetupController(
                view,
                model,
                () -> showMainMenu(scene),
                players -> showGameplay(
                        scene,
                        players,
                        view.getSelectedDifficulty(),
                        view.getSelectedTurnTimer()));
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
            String selectedDifficulty,
            Model.TurnTimerOption turnTimer) {
        GameDifficulty difficulty =
                GameDifficulty.fromSelection(
                        selectedDifficulty);
        GameState state =
                GameState.forDifficulty(
                        players,
                        new Random(),
                        difficulty);
        state.setTurnTimer(turnTimer, 0);
        startGameplay(scene, state, false, false);
    }

    /**
     * Shows a match, either brand new or resumed from a save.
     */
    private void startGameplay(
            Scene scene,
            GameState state,
            boolean resumed,
            boolean extraRollPending) {
        activeGameWasResumed = resumed;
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
        GameplayView view = new GameplayView(
                state, settings.getSettings().theme());
        GameplayController controller = new GameplayController(
                view,
                state,
                new StepsDice(),
                () -> confirmReturnToMenu(scene, view));

        attachMatchReview(scene, controller, state, MatchReview.Mode.MULTIPLAYER,
                "Local multiplayer", -1, resumed);
        controller.addEventListener(sound);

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

        controller.setOnSaveGame(
                snapshot -> savedGames.save(snapshot, Instant.now()));
        if (resumed) {
            view.setElapsedSeconds(state.getElapsedTime().toSeconds());
            view.showExtraRoll(extraRollPending);
            view.showGameMessage("Game resumed. "
                    + state.getActivePlayer().name() + "'s turn");
        }

        activeGameState = state;
        activeController = controller;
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
        discardSaveOfFinishedGame();

        sound.play(SoundEffect.VICTORY);
        GameResultsView results = new GameResultsView(result);
        attachResultReview(scene, results.getReplayButton(), results.getRoot());
        results.getMainMenuButton().setOnAction(
                event -> showMainMenu(scene));
        scene.setRoot(results.getRoot());
    }
    /**
     * A finished match must not stay resumable. Only the save that this
     * very match was resumed from is removed; the completed-game history is
     * separate and untouched.
     */
    private void discardSaveOfFinishedGame() {
        if (!activeGameWasResumed) {
            return;
        }
        activeGameWasResumed = false;
        try {
            savedGames.delete();
        } catch (IOException ignored) {
            // A leftover save is harmless; it can be overwritten later.
        }
    }

    /**
     * Cleans up gameplay resources when closing.
     */
    @Override
    public void stop() {
        if (activeController != null) activeController.disposeSolo();
        if (activeGameplayView != null) {
            activeGameplayView.stopTimer();
        }
    }
    public static void main(String[] args) {
        launch(args);
    }
    /**
     * Opens the saved custom board library.
     */
    private void showCustomBoardLibrary(Scene scene) {

        CustomBoardLibraryController controller =

                new CustomBoardLibraryController(
                        customBoardRepository);

        CustomBoardLibraryView view =

                new CustomBoardLibraryView(

                        controller,

                        settings.getSettings().theme(),

                        () -> showNewCustomBoard(scene),

                        board -> showExistingCustomBoard(
                                scene, board),

                        () -> showMainMenu(scene));
        view.setOnPlay(
                board -> showCustomBoardSetup(scene, board));

        scene.setRoot(view.getRoot());
    }

    /**
     * Creates a new custom board draft.
     */
    private void showNewCustomBoard(Scene scene) {

        CustomBoardStudioController controller =

                new CustomBoardStudioController(

                        customBoardRepository,

                        GameDifficulty.EASY);

        CustomBoardStudioView view =

                new CustomBoardStudioView(

                        controller,

                        settings.getSettings().theme(),

                        () -> showCustomBoardLibrary(scene));

        scene.setRoot(view.getRoot());
    }

    /**
     * Opens a previously saved custom board.
     */
    private void showExistingCustomBoard(

            Scene scene,

            CustomBoardDefinition board) {

        CustomBoardStudioController controller =

                new CustomBoardStudioController(

                        customBoardRepository,

                        board);

        CustomBoardStudioView view =

                new CustomBoardStudioView(

                        controller,

                        settings.getSettings().theme(),

                        () -> showCustomBoardLibrary(scene));

        scene.setRoot(view.getRoot());
    }
    /**
     * Opens the player setup for a selected custom board.
     */
    private void showCustomBoardSetup(
            Scene scene,
            CustomBoardDefinition board) {

        GameSetupView view = new GameSetupView(board);

        view.setSelectedTurnTimer(
                settings.getSettings().turnTimer());

        new GameSetupController(
                view,
                new GameSetup(),
                () -> showCustomBoardLibrary(scene),
                players -> {

                    GameState state =
                            GameState.forCustomBoard(
                                    players,
                                    new Random(),
                                    board);

                    state.setTurnTimer(
                            view.getSelectedTurnTimer(), 0);

                    startGameplay(
                            scene,
                            state,
                            false,
                            false);
                });

        scene.setRoot(view.getRoot());
    }
}
