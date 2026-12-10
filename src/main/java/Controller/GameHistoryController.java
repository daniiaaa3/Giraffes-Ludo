package Controller;

import java.io.IOException;
import java.util.Objects;

import Model.GameHistoryRepository;
import Model.PlayerStatisticsService;

import View.GameHistoryView;
import View.LeaderboardView;

import javafx.scene.Scene;

/**
 * Loads game history and handles navigation.
 *
 * SRS: FR-9.4, FR-9.5 | US-10
 * Iteration: 3
 * Enhancement: Leaderboard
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

        refresh();
    }

    private void refresh() {

        try {

            view.setRecords(repository.loadAll());

        } catch (IOException | SecurityException ex) {

            view.showError(
                    "Game history could not be read. "
                    + "Check the CSV file and try again.");

            System.getLogger(
                    GameHistoryController.class.getName())
                    .log(
                            System.Logger.Level.WARNING,
                            "Unable to read game history",
                            ex);
        }
    }

    private void openLeaderboard() {

        Scene scene = view.getRoot().getScene();

        if (scene == null) {
            return;
        }

        LeaderboardView leaderboard =
                new LeaderboardView();

        leaderboard.getBackButton().setOnAction(
                event -> {

                    scene.setRoot(view.getRoot());

                    refresh();
                });

        try {

            leaderboard.setStatistics(
                    PlayerStatisticsService.calculate(
                            repository.loadAll()));

        } catch (IOException | SecurityException ex) {

            leaderboard.showError(
                    "Unable to load player rankings.");

            System.getLogger(
                    GameHistoryController.class.getName())
                    .log(
                            System.Logger.Level.WARNING,
                            "Unable to load leaderboard",
                            ex);
        }

        scene.setRoot(leaderboard.getRoot());
    }
}