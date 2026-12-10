package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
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
import javafx.scene.layout.Region;

/**
 * Edge cases for leaderboard rendering, storage errors and navigation.
 * Iteration 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public class LeaderboardEdgeCaseUiTest {

    @TempDir
    Path tempDir;

    private Path file;
    private GameHistoryRepository repository;

    @BeforeAll
    static void toolkit() throws Exception {
        FxSupport.init();
    }

    @BeforeEach
    void setUp() {
        file = tempDir.resolve("game-history.csv");
        repository = new GameHistoryRepository(file);
    }

    private void save(String first, String second) throws Exception {
        repository.save(new GameResult(List.of(
                new PlayerEntry(first, PlayerColor.RED),
                new PlayerEntry(second, PlayerColor.BLUE)),
                GameDifficulty.EASY, Duration.ofMinutes(10),
                Instant.parse("2026-12-10T10:00:00Z")));
    }

    private static TableView<?> table(Parent root) {
        return (TableView<?>) FxSupport.find(root,
                n -> "leaderboard-table".equals(n.getId())).get(0);
    }

    private static HBox podium(Parent root) {
        return (HBox) FxSupport.find(root,
                n -> "leaderboard-podium".equals(n.getId())).get(0);
    }

    private static boolean hasLabel(Parent root, String text) {
        return !FxSupport.find(root, n -> n instanceof Label label
                && text.equals(label.getText())).isEmpty();
    }

    private GameHistoryView historyView() {
        GameHistoryView history = new GameHistoryView();
        new GameHistoryController(history, repository, () -> {});
        return history;
    }

    // LBEC-01
    @Test
    void twoPlayersDoNotCreatePhantomThirdPlace() throws Exception {
        save("Yara", "Nay");
        var stats = PlayerStatisticsService.calculate(repository.loadAll());

        FxSupport.fx(() -> {
            LeaderboardView view = new LeaderboardView();
            view.setStatistics(stats);
            HBox podium = podium(view.getRoot());

            assertEquals(2, table(view.getRoot()).getItems().size());
            assertEquals(2, podium.getChildren().size());
            assertTrue(hasLabel(podium, "#1"));
            assertTrue(hasLabel(podium, "#2"));
            assertFalse(hasLabel(podium, "#3"));
            assertTrue(hasLabel(podium, "1 victory"));
            assertTrue(hasLabel(podium, "0 victories"));
        });
    }

    // LBEC-02
    @Test
    void longAndMultilingualNamesRemainAvailable() throws Exception {
        String arabic = "يارا ".repeat(25).trim();
        String hebrew = "נאי";
        save(arabic, hebrew);
        var stats = PlayerStatisticsService.calculate(repository.loadAll());

        FxSupport.fx(() -> {
            LeaderboardView view = new LeaderboardView();
            view.setStatistics(stats);
            Scene scene = new Scene(view.getRoot(), 1280, 720);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            TableView<?> table = table(scene.getRoot());

            assertEquals(arabic, table.getColumns().get(1).getCellData(0));
            assertEquals(hebrew, table.getColumns().get(1).getCellData(1));
            assertTrue(hasLabel(podium(scene.getRoot()), hebrew));
            assertFalse(FxSupport.find(podium(scene.getRoot()),
                    n -> n instanceof Label label
                            && arabic.equals(label.getText())
                            && label.getTooltip() != null
                            && arabic.equals(label.getTooltip().getText()))
                    .isEmpty());
        });
    }

    // LBEC-03
    @Test
    void corruptCsvShowsErrorWithoutOverwritingFile() throws Exception {
        String invalid = "invalid,header";
        Files.writeString(file, invalid);

        FxSupport.fx(() -> {
            GameHistoryView history = historyView();
            Scene scene = new Scene(history.getRoot(), 1280, 720);
            history.getLeaderboardButton().fire();

            assertEquals("leaderboard-screen", scene.getRoot().getId());
            assertTrue(table(scene.getRoot()).getItems().isEmpty());
            assertTrue(hasLabel(scene.getRoot(), "Rankings unavailable"));
            assertFalse(FxSupport.find(scene.getRoot(),
                    n -> n instanceof Label label && label.isVisible()
                            && "Unable to load player rankings.".equals(label.getText()))
                    .isEmpty());

            FxSupport.button(scene.getRoot(), "Back to History").fire();
            assertSame(history.getRoot(), scene.getRoot());
        });

        assertEquals(invalid, Files.readString(file));
    }

    // LBEC-04
    @Test
    void repeatedNavigationAndRapidClicksDoNotDuplicateRows() throws Exception {
        save("Yara", "Nay");
        save("Nay", "Yara");

        FxSupport.fx(() -> {
            GameHistoryView history = historyView();
            Scene scene = new Scene(history.getRoot(), 1280, 720);

            for (int i = 0; i < 5; i++) {
                history.getLeaderboardButton().fire();
                Parent leaderboard = scene.getRoot();
                assertEquals("leaderboard-screen", leaderboard.getId());

                // Simulates another click on the detached history button.
                history.getLeaderboardButton().fire();
                assertSame(leaderboard, scene.getRoot());
                assertEquals(2, table(leaderboard).getItems().size());
                assertEquals(2, podium(leaderboard).getChildren().size());

                FxSupport.button(leaderboard, "Back to History").fire();
                assertSame(history.getRoot(), scene.getRoot());
            }
        });
    }

    // LBEC-05
    @Test
    void resizingLayoutPreservesRankings() throws Exception {
        save("Yara", "Nay");
        var stats = PlayerStatisticsService.calculate(repository.loadAll());

        FxSupport.fx(() -> {
            LeaderboardView view = new LeaderboardView();
            view.setStatistics(stats);
            Scene scene = new Scene(view.getRoot(), 1280, 720);
            Region root = (Region) scene.getRoot();
            TableView<?> table = table(root);

            // Exercise layout at several sizes without depending on OS decorations.
            for (int[] size : new int[][] {
                    {1280, 720}, {850, 600}, {1280, 720}}) {
                root.resize(size[0], size[1]);
                root.applyCss();
                root.layout();

                assertEquals(size[0], root.getWidth(), 0.01);
                assertEquals(size[1], root.getHeight(), 0.01);
                assertEquals(8, table.getColumns().size());
                assertEquals(2, table.getItems().size());
                assertEquals("Yara", table.getColumns().get(1).getCellData(0));
                assertEquals(2, podium(root).getChildren().size());
                assertTrue(table.getWidth() > 0);
                assertTrue(table.getHeight() > 0);
                assertTrue(table.getWidth() <= root.getWidth());
            }
        });
    }
}
