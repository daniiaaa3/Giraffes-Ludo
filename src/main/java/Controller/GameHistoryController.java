
package Controller;

import java.io.IOException;
import java.util.Objects;

import Model.GameHistoryRepository;
import Model.PlayerProfileService;
import Model.PlayerStatisticsService;

import View.GameHistoryView;
import View.LeaderboardView;
import View.PlayerStatisticsView;

import javafx.scene.Parent;
import javafx.scene.Scene;

/**
 * Loads game history and handles analytics navigation.
 *
 * MVC Component: Controller
 * SRS: FR-9.4, FR-9.5 | US-10
 * Iteration: 3
 * Enhancement: Leaderboard and Player Statistics
 * Developer: Yara Jaber
 */
public final class GameHistoryController {

    private final GameHistoryView view;

    private final GameHistoryRepository repository;

    public GameHistoryController(
            GameHistoryView view,
            GameHistoryRepository repository,
            Runnable onBack) {

        this.view = Objects.requireNonNull(view);

        this.repository =
                Objects.requireNonNull(repository);

        Objects.requireNonNull(onBack);

        view.getBackButton().setOnAction(
                event -> onBack.run());

        view.getRefreshButton().setOnAction(
                event -> refresh());

        view.getLeaderboardButton().setOnAction(
                event -> openLeaderboard());

        // Direct access from Game History.
        view.getStatisticsButton().setOnAction(
                event -> openStatistics(
                        view.getRoot().getScene(),
                        view.getRoot(),
                        this::refresh,
                        "Back to History"));

        refresh();
    }

    private void refresh() {

        try {

            view.setRecords(repository.loadAll());

        } catch (IOException | SecurityException ex) {

            view.showError(
                    "Game history could not be read. "
                    + "Check the CSV file and try again.");

            log("Unable to read game history", ex);
        }
    }

    private void openLeaderboard() {

        Scene scene = view.getRoot().getScene();

        // Prevent navigation from a detached screen.
        if (scene == null
                || scene.getRoot() != view.getRoot()) {
            return;
        }

        LeaderboardView leaderboard =
                new LeaderboardView();

        leaderboard.getBackButton().setOnAction(
                event -> {

                    if (scene.getRoot()
                            != leaderboard.getRoot()) {
                        return;
                    }

                    scene.setRoot(view.getRoot());

                    refresh();
                });

        // Keep the existing shortcut from Leaderboard.
        leaderboard.getStatisticsButton().setOnAction(
                event -> openStatistics(
                        scene,
                        leaderboard.getRoot(),
                        () -> loadLeaderboard(leaderboard),
                        "Back to Leaderboard"));

        loadLeaderboard(leaderboard);

        scene.setRoot(leaderboard.getRoot());
    }

    private void loadLeaderboard(
            LeaderboardView leaderboard) {

        try {

            leaderboard.setStatistics(
                    PlayerStatisticsService.calculate(
                            repository.loadAll()));

        } catch (IOException | SecurityException ex) {

            leaderboard.showError(
                    "Unable to load player rankings.");

            log("Unable to load leaderboard", ex);
        }
    }

    /**
     * Opens the dashboard from History or Leaderboard.
     * Back navigation returns to the original screen.
     */
    private void openStatistics(
            Scene scene,
            Parent origin,
            Runnable refreshOrigin,
            String backText) {

        // Prevent duplicate navigation and rapid clicks
        // on a detached screen.
        if (scene == null
                || scene.getRoot() != origin) {
            return;
        }

        PlayerStatisticsView statistics =
                new PlayerStatisticsView();

        statistics.getBackButton().setText(backText);

        statistics.getBackButton().setOnAction(
                event -> {

                    if (scene.getRoot()
                            != statistics.getRoot()) {
                        return;
                    }

                    refreshOrigin.run();

                    scene.setRoot(origin);
                });

        try {

            statistics.setProfiles(
                    PlayerProfileService.calculate(
                            repository.loadAll()));

        } catch (IOException | SecurityException ex) {

            statistics.showError(
                    "Unable to load player statistics. "
                    + "Check the history file.");

            log("Unable to load player statistics", ex);
        }

        scene.setRoot(statistics.getRoot());
    }

    private static void log(
            String message, Exception ex) {

        System.getLogger(
                GameHistoryController.class.getName())
                .log(
                        System.Logger.Level.WARNING,
                        message,
                        ex);
    }
}
