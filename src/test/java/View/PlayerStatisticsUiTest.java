
package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameHistoryController;
import Model.*;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;

/**
 * Player Statistics dashboard UI and edge-case tests.
 *
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public class PlayerStatisticsUiTest {

    @TempDir
    Path tempDir;

    @BeforeAll
    static void init() throws Exception {
        FxSupport.init();
    }

    private static Node node(Node root, String id) {

        var matches = FxSupport.find(
                root, n -> id.equals(n.getId()));

        if (!matches.isEmpty()) {
            return matches.get(0);
        }

        // ScrollPane content may not be attached
        // until its skin is initialized.
        for (Node n : FxSupport.find(
                root,
                candidate -> candidate instanceof ScrollPane)) {

            var content = ((ScrollPane) n).getContent();

            if (content == null) {
                continue;
            }

            var inside = FxSupport.find(
                    content,
                    candidate -> id.equals(candidate.getId()));

            if (!inside.isEmpty()) {
                return inside.get(0);
            }
        }

        throw new AssertionError("Node not found: " + id);
    }

    private static String text(Node root, String id) {

        return ((Label) node(root, id)).getText();
    }

    private static TableView<?> table(Node root) {

        return (TableView<?>) node(
                root, "ps-recent-table");
    }

    private static List<PlayerProfileService.PlayerProfile>
            profiles() {

        return PlayerProfileService.calculate(List.of(

                new GameHistoryRecord(
                        1,
                        GameDifficulty.EASY,
                        LocalDateTime.of(2026, 12, 1, 10, 0),
                        List.of("Yara", "Nay"),
                        Duration.ofMinutes(10)),

                new GameHistoryRecord(
                        2,
                        GameDifficulty.HARD,
                        LocalDateTime.of(2026, 12, 2, 10, 0),
                        List.of("Yara", "Dania", "Nay"),
                        Duration.ofMinutes(10)),

                new GameHistoryRecord(
                        3,
                        GameDifficulty.MEDIUM,
                        LocalDateTime.of(2026, 12, 3, 10, 0),
                        List.of("Dania", "Yara"),
                        Duration.ofMinutes(10))));
    }

    // PSUI-01
    @Test
    void psui01DefaultSelectionAndMetrics()
            throws Exception {

        FxSupport.fx(() -> {

            var view = new PlayerStatisticsView();

            view.setProfiles(profiles());

            var root = view.getRoot();

            assertEquals("Yara", text(root, "ps-name"));

            assertEquals("RANK #1", text(root, "ps-rank"));

            assertEquals("3", text(root, "ps-games"));

            assertEquals("2", text(root, "ps-wins"));

            assertEquals("66.7%", text(root, "ps-rate"));

            assertEquals("1.33", text(root, "ps-average"));

            assertEquals("3", text(root, "ps-podiums"));

            assertEquals(3, table(root).getItems().size());

            assertEquals(
                    "1 / 1", text(root, "ps-easy-value"));

            assertEquals(
                    "0 / 1", text(root, "ps-medium-value"));
        });
    }

    // PSUI-02
    @Test
    void psui02SwitchToPlayerWithoutWinsAndMissingDifficulty()
            throws Exception {

        FxSupport.fx(() -> {

            var view = new PlayerStatisticsView();

            view.setProfiles(profiles());

            view.getPlayerSelector().setValue(
                    profiles().stream()
                            .filter(p -> p.stats()
                                    .name().equals("Nay"))
                            .findFirst()
                            .orElseThrow());

            var root = view.getRoot();

            assertEquals("Nay", text(root, "ps-name"));

            assertEquals("0.0%", text(root, "ps-rate"));

            assertEquals(
                    "0 / 0 · Not played",
                    text(root, "ps-medium-value"));

            assertEquals(
                    0.0,
                    ((ProgressBar) node(
                            root, "ps-medium-bar"))
                            .getProgress());

            assertEquals(2, table(root).getItems().size());
        });
    }

    // PSUI-03
    @Test
    void psui03EmptyAndErrorStatesClearPreviousData()
            throws Exception {

        FxSupport.fx(() -> {

            var view = new PlayerStatisticsView();

            view.setProfiles(profiles());

            view.setProfiles(List.of());

            assertTrue(
                    view.getPlayerSelector().isDisable());

            assertTrue(
                    table(view.getRoot())
                            .getItems().isEmpty());

            assertTrue(
                    node(view.getRoot(), "ps-empty")
                            .isVisible());

            assertFalse(
                    node(view.getRoot(), "ps-scroll")
                            .isVisible());

            view.showError("Test error");

            assertFalse(FxSupport.find(
                    view.getRoot(),
                    n -> n instanceof Label l
                            && "Test error".equals(l.getText()))
                    .isEmpty());

            view.setProfiles(profiles());

            assertFalse(
                    view.getPlayerSelector().isDisable());
        });
    }

    // PSUI-04
    @Test
    void psui04RapidSwitchingAndResize()
            throws Exception {

        FxSupport.fx(() -> {

            var view = new PlayerStatisticsView();

            var scene = new Scene(
                    view.getRoot(), 1280, 720);

            view.setProfiles(profiles());

            for (int i = 0; i < 10; i++) {

                view.getPlayerSelector()
                        .getSelectionModel()
                        .select(i % 3);
            }

            view.getPlayerSelector()
                    .getSelectionModel()
                    .selectFirst();

            var root = (Region) scene.getRoot();

            for (int[] size : new int[][] {
                    {1280, 720},
                    {850, 600},
                    {1280, 720}
            }) {

                root.resize(size[0], size[1]);

                root.applyCss();
                root.layout();

                assertEquals(
                        "Yara", text(root, "ps-name"));

                assertEquals(
                        3, table(root).getItems().size());

                assertTrue(
                        node(root, "ps-scroll")
                                .getBoundsInParent()
                                .getWidth() > 0);
            }
        });
    }

    // PSUI-05
    @Test
    void psui05NavigationRoundTripAndDetachedButton()
            throws Exception {

        var repo = new GameHistoryRepository(
                tempDir.resolve("history.csv"));

        repo.save(new GameResult(

                List.of(
                        new PlayerEntry(
                                "Yara", PlayerColor.RED),

                        new PlayerEntry(
                                "Nay", PlayerColor.BLUE)),

                GameDifficulty.EASY,

                Duration.ofMinutes(1),

                Instant.parse("2026-12-10T10:00:00Z")));

        FxSupport.fx(() -> {

            var history = new GameHistoryView();

            new GameHistoryController(
                    history, repo, () -> {});

            var scene = new Scene(
                    history.getRoot(), 1280, 720);

            history.getLeaderboardButton().fire();

            var leaderboard = scene.getRoot();

            var button = FxSupport.button(
                    leaderboard, "Player Statistics");

            button.fire();

            var statistics = scene.getRoot();

            assertEquals(
                    "player-statistics-screen",
                    statistics.getId());

            button.fire();

            assertSame(statistics, scene.getRoot());

            assertEquals(
                    "Yara", text(statistics, "ps-name"));

            FxSupport.button(
                    statistics, "Back to Leaderboard")
                    .fire();

            assertSame(
                    leaderboard, scene.getRoot());

            FxSupport.button(
                    leaderboard, "Back to History")
                    .fire();

            assertSame(
                    history.getRoot(), scene.getRoot());
        });
    }

    // PSUI-06
    @Test
    void psui06CorruptHistoryRemainsUnchanged()
            throws Exception {

        var file = tempDir.resolve("history.csv");

        Files.writeString(file, "invalid,header");

        var repo = new GameHistoryRepository(file);

        FxSupport.fx(() -> {

            var history = new GameHistoryView();

            new GameHistoryController(
                    history, repo, () -> {});

            var scene = new Scene(
                    history.getRoot(), 1280, 720);

            history.getLeaderboardButton().fire();

            FxSupport.button(
                    scene.getRoot(), "Player Statistics")
                    .fire();

            assertEquals(
                    "player-statistics-screen",
                    scene.getRoot().getId());

            assertFalse(FxSupport.find(
                    scene.getRoot(),
                    n -> n instanceof Label l
                            && "Unable to load player statistics. Check the history file."
                                    .equals(l.getText()))
                    .isEmpty());
        });

        assertEquals(
                "invalid,header",
                Files.readString(file));
    }

    // PSUI-07
    // Direct navigation and repeated clicks.
    @Test
    void psui07DirectHistoryNavigationAndRepeatedClicks()
            throws Exception {

        var repo = new GameHistoryRepository(
                tempDir.resolve("direct.csv"));

        repo.save(new GameResult(

                List.of(
                        new PlayerEntry(
                                "Yara", PlayerColor.RED),

                        new PlayerEntry(
                                "Nay", PlayerColor.BLUE)),

                GameDifficulty.EASY,

                Duration.ofMinutes(1),

                Instant.parse("2026-12-10T10:00:00Z")));

        FxSupport.fx(() -> {

            var history = new GameHistoryView();

            new GameHistoryController(
                    history, repo, () -> {});

            var scene = new Scene(
                    history.getRoot(), 1280, 720);

            var button = history.getStatisticsButton();

            assertEquals(
                    "history-player-statistics",
                    button.getId());

            for (int i = 0; i < 5; i++) {

                button.fire();

                var statistics = scene.getRoot();

                assertEquals(
                        "player-statistics-screen",
                        statistics.getId());

                assertEquals(
                        "Yara", text(statistics, "ps-name"));

                assertEquals(
                        1,
                        table(statistics).getItems().size());

                // Repeated click on a detached button.
                button.fire();

                assertSame(
                        statistics, scene.getRoot());

                var back = FxSupport.button(
                        statistics, "Back to History");

                back.fire();

                assertSame(
                        history.getRoot(), scene.getRoot());

                // Repeated Back click.
                back.fire();

                assertSame(
                        history.getRoot(), scene.getRoot());
            }

            // Existing Leaderboard navigation must still work.
            history.getLeaderboardButton().fire();

            assertEquals(
                    "leaderboard-screen",
                    scene.getRoot().getId());

            FxSupport.button(
                    scene.getRoot(), "Back to History")
                    .fire();

            assertSame(
                    history.getRoot(), scene.getRoot());
        });
    }

    // PSUI-08
    // Direct navigation with empty or corrupted history.
    @Test
    void psui08DirectHistoryEmptyAndCorruptFile()
            throws Exception {

        var file = tempDir.resolve("direct-empty.csv");

        var repo = new GameHistoryRepository(file);

        // Empty history.
        FxSupport.fx(() -> {

            var history = new GameHistoryView();

            new GameHistoryController(
                    history, repo, () -> {});

            var scene = new Scene(
                    history.getRoot(), 1280, 720);

            history.getStatisticsButton().fire();

            assertEquals(
                    "player-statistics-screen",
                    scene.getRoot().getId());

            assertTrue(
                    node(scene.getRoot(), "ps-empty")
                            .isVisible());

            assertTrue(
                    table(scene.getRoot())
                            .getItems().isEmpty());

            FxSupport.button(
                    scene.getRoot(), "Back to History")
                    .fire();

            assertSame(
                    history.getRoot(), scene.getRoot());
        });

        assertFalse(Files.exists(file));

        // Corrupt CSV.
        Files.writeString(file, "invalid,header");

        FxSupport.fx(() -> {

            var history = new GameHistoryView();

            new GameHistoryController(
                    history, repo, () -> {});

            var scene = new Scene(
                    history.getRoot(), 1280, 720);

            history.getStatisticsButton().fire();

            assertEquals(
                    "player-statistics-screen",
                    scene.getRoot().getId());

            assertFalse(FxSupport.find(
                    scene.getRoot(),
                    n -> n instanceof Label l
                            && "Unable to load player statistics. Check the history file."
                                    .equals(l.getText()))
                    .isEmpty());

            FxSupport.button(
                    scene.getRoot(), "Back to History")
                    .fire();

            assertSame(
                    history.getRoot(), scene.getRoot());
        });

        // Corrupted data must not be overwritten.
        assertEquals(
                "invalid,header",
                Files.readString(file));
    }
}
