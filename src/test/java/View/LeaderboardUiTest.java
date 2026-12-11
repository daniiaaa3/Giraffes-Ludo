package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameHistoryController;
import Model.GameDifficulty;
import Model.GameHistoryRepository;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.PlayerStatisticsService;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;

/**
 * UI tests for the animated leaderboard.
 *
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public class LeaderboardUiTest {

    @TempDir
    Path tempDir;

    private GameHistoryRepository repository;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxSupport.init();
    }

    @BeforeEach
    void setUp() throws Exception {

        repository = new GameHistoryRepository(
                tempDir.resolve("game-history.csv"));

        repository.save(new GameResult(
                List.of(
                        new PlayerEntry("Yara", PlayerColor.RED),
                        new PlayerEntry("Nay", PlayerColor.BLUE)),
                GameDifficulty.EASY,
                Duration.ofSeconds(750),
                Instant.parse("2026-12-09T10:00:00Z")));

        repository.save(new GameResult(
                List.of(
                        new PlayerEntry("Dania", PlayerColor.YELLOW),
                        new PlayerEntry("Yara", PlayerColor.RED),
                        new PlayerEntry("Marwa", PlayerColor.GREEN)),
                GameDifficulty.MEDIUM,
                Duration.ofSeconds(1122),
                Instant.parse("2026-12-09T11:00:00Z")));

        repository.save(new GameResult(
                List.of(
                        new PlayerEntry("Yara", PlayerColor.RED),
                        new PlayerEntry("Nay", PlayerColor.BLUE),
                        new PlayerEntry("Marwa", PlayerColor.GREEN),
                        new PlayerEntry("Dania", PlayerColor.YELLOW)),
                GameDifficulty.HARD,
                Duration.ofSeconds(1514),
                Instant.parse("2026-12-09T12:00:00Z")));
    }

    private TableView<?> table(Parent root) {

        return (TableView<?>) FxSupport.find(
                root,
                n -> "leaderboard-table".equals(n.getId()))
                .get(0);
    }

    private boolean hasLabel(
            Parent root, String text) {

        return !FxSupport.find(
                root,
                n -> n instanceof Label label
                        && text.equals(label.getText()))
                .isEmpty();
    }

    // LBUI-01
    @Test
    void leaderboardDisplaysAllPlayers()
            throws Exception {

        var stats = PlayerStatisticsService.calculate(
                repository.loadAll());

        FxSupport.fx(() -> {

            LeaderboardView view = new LeaderboardView();

            view.setStatistics(stats);

            TableView<?> table = table(view.getRoot());

            assertEquals(4, table.getItems().size());
            assertEquals(8, table.getColumns().size());

            assertEquals(
                    "Yara",
                    table.getColumns().get(1).getCellData(0));

            assertEquals(
                    "Dania",
                    table.getColumns().get(1).getCellData(1));

            assertEquals(
                    "Nay",
                    table.getColumns().get(1).getCellData(2));

            assertEquals(
                    "Marwa",
                    table.getColumns().get(1).getCellData(3));

            assertTrue(hasLabel(view.getRoot(), "4 players"));
        });
    }

    // LBUI-02
    @Test
    void podiumDisplaysTopThreePlayers()
            throws Exception {

        var stats = PlayerStatisticsService.calculate(
                repository.loadAll());

        FxSupport.fx(() -> {

            LeaderboardView view = new LeaderboardView();

            view.setStatistics(stats);

            HBox podium = (HBox) FxSupport.find(
                    view.getRoot(),
                    n -> "leaderboard-podium".equals(n.getId()))
                    .get(0);

            assertEquals(3, podium.getChildren().size());

            assertTrue(hasLabel(podium, "#1"));
            assertTrue(hasLabel(podium, "#2"));
            assertTrue(hasLabel(podium, "#3"));

            assertTrue(hasLabel(podium, "Yara"));
            assertTrue(hasLabel(podium, "Dania"));
            assertTrue(hasLabel(podium, "Nay"));

            assertFalse(hasLabel(podium, "Marwa"));
        });
    }

    // LBUI-03
    @Test
    void emptyLeaderboardShowsPlaceholder()
            throws Exception {

        FxSupport.fx(() -> {

            LeaderboardView view = new LeaderboardView();

            view.setStatistics(List.of());

            assertTrue(
                    table(view.getRoot()).getItems().isEmpty());

            assertTrue(hasLabel(
                    view.getRoot(),
                    "The Hall of Fame awaits!"));

            assertTrue(hasLabel(
                    view.getRoot(),
                    "0 players"));
        });
    }

    // LBUI-04
    @Test
    void navigationBetweenHistoryAndLeaderboardWorks()
            throws Exception {

        FxSupport.fx(() -> {

            GameHistoryView history =
                    new GameHistoryView();

            new GameHistoryController(
                    history,
                    repository,
                    () -> {});

            Scene scene = new Scene(
                    history.getRoot(), 1280, 720);

            history.getLeaderboardButton().fire();

            assertEquals(
                    "leaderboard-screen",
                    scene.getRoot().getId());

            assertEquals(
                    4,
                    table(scene.getRoot()).getItems().size());

            FxSupport.button(
                    scene.getRoot(),
                    "Back to History").fire();

            assertSame(
                    history.getRoot(),
                    scene.getRoot());
        });
    }
}