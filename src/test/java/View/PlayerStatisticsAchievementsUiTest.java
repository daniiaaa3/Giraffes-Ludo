package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameHistoryController;
import Model.GameDifficulty;
import Model.GameHistoryRecord;
import Model.GameHistoryRepository;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.PlayerProfileService;
import Model.PlayerProfileService.PlayerProfile;
import javafx.event.Event;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;

/**
 * Search and Trophy Room integration in Player Statistics.
 * Iteration 3 - Bonus Enhancement. Developer: Yara Jaber.
 * Uses JavaFX event dispatch and isolated history files, not an OS keyboard robot.
 */
public class PlayerStatisticsAchievementsUiTest {
    @TempDir Path tempDir;

    @BeforeAll static void init() throws Exception {
        FxSupport.init();
    }

    private static GameHistoryRecord game(long id, GameDifficulty difficulty,
                                            String... names) {
        return new GameHistoryRecord(id, difficulty,
                LocalDateTime.of(2026, 12, 1, 10, 0).plusMinutes(id),
                List.of(names), Duration.ofMinutes(10));
    }

    private static List<PlayerProfile> profiles() {
        return PlayerProfileService.calculate(List.of(
                game(1, GameDifficulty.EASY, "Yara", "Nay"),
                game(2, GameDifficulty.MEDIUM, "Dania", "Yara", "Marwa"),
                game(3, GameDifficulty.HARD, "Yara", "Nay"),
                game(4, GameDifficulty.EASY, "Yara Ahmad", "Sara"),
                game(5, GameDifficulty.EASY, "Maryara", "Yasmin"),
                game(6, GameDifficulty.EASY, "يارا", "נאי")));
    }

    private static PlayerStatisticsView view() throws Exception {
        return FxSupport.fx(() -> {
            var v = new PlayerStatisticsView();
            v.setProfiles(profiles());
            return v;
        });
    }

    private static Node node(Node root, String id) {
        var matches = FxSupport.find(root, n -> id.equals(n.getId()));
        if (!matches.isEmpty()) return matches.get(0);
        for (Node n : FxSupport.find(root, x -> x instanceof ScrollPane)) {
            Node content = ((ScrollPane) n).getContent();
            if (content != null) {
                var inside = FxSupport.find(content, x -> id.equals(x.getId()));
                if (!inside.isEmpty()) return inside.get(0);
            }
        }
        throw new AssertionError("Missing node: " + id);
    }

    private static String text(Node root, String id) {
        return ((Label) node(root, id)).getText();
    }

    private static List<String> names(PlayerStatisticsView view) {
        return view.getPlayerSelector().getItems().stream()
                .map(p -> p.stats().name()).toList();
    }

    private static void drain() throws Exception {
        FxSupport.fx(() -> {});
        FxSupport.fx(() -> {});
    }

    private static void type(PlayerStatisticsView view, String query) throws Exception {
        FxSupport.fx(() -> { view.getPlayerSelector().getEditor().setText(query); });
        drain();
    }

    private static void pressOnFx(ComboBox<?> selector, KeyCode code) {
        Event.fireEvent(selector, new KeyEvent(KeyEvent.KEY_PRESSED,
                "", "", code, false, false, false, false));
    }

    private static void press(PlayerStatisticsView view, KeyCode code) throws Exception {
        FxSupport.fx(() -> pressOnFx(view.getPlayerSelector(), code));
        drain();
    }

    // PSA-01: exact matches before prefix matches, then substring matches.
    @Test void psa01SearchOrderingAndNormalization() throws Exception {
        var v = view();
        type(v, "  yArA  ");
        FxSupport.fx(() -> {
            assertEquals(List.of("Yara", "Yara Ahmad", "Maryara"), names(v));
            assertEquals("3 of " + profiles().size() + " players",
                    text(v.getRoot(), "ps-search-feedback"));
            assertEquals("Yara", v.getSelectedPlayerName());
        });
        type(v, "ahm");
        FxSupport.fx(() -> assertEquals(List.of("Yara Ahmad"), names(v)));
    }

    // PSA-02: search is not selection; a missing match never clears the dashboard.
    @Test void psa02NoMatchAndClearQuery() throws Exception {
        var v = view();
        type(v, "unknown-player");
        FxSupport.fx(() -> {
            assertTrue(names(v).isEmpty());
            assertEquals("No matching players", text(v.getRoot(), "ps-search-feedback"));
            assertEquals("Yara", text(v.getRoot(), "ps-name"));
            assertEquals("3", text(v.getRoot(), "ps-games"));
            assertFalse(v.getAchievementsButton().isDisable());
        });
        type(v, "");
        FxSupport.fx(() -> {
            assertEquals(profiles().size(), names(v).size());
            assertEquals("Yara", v.getSelectedPlayerName());
        });
    }

    // PSA-03: arrows highlight candidates; Enter commits the candidate.
    @Test void psa03KeyboardNavigationAndSelection() throws Exception {
        var v = view();
        type(v, "yara");
        press(v, KeyCode.DOWN);
        press(v, KeyCode.DOWN);
        FxSupport.fx(() -> {
            assertEquals("Yara", text(v.getRoot(), "ps-name"));
            assertTrue(text(v.getRoot(), "ps-search-feedback").endsWith("Yara Ahmad"));
        });
        press(v, KeyCode.ENTER);
        FxSupport.fx(() -> {
            assertEquals("Yara Ahmad", v.getSelectedPlayerName());
            assertEquals("Yara Ahmad", text(v.getRoot(), "ps-name"));
            assertEquals("1", text(v.getRoot(), "ps-games"));
            assertEquals(profiles().size(), names(v).size());
        });
    }

    // PSA-04: queued searches cannot override newer input or Escape.
    @Test void psa04RapidTypingAndImmediateEscape() throws Exception {
        var v = view();
        FxSupport.fx(() -> {
            v.getPlayerSelector().getEditor().setText("a");
            v.getPlayerSelector().getEditor().setText("dan");
            v.getPlayerSelector().getEditor().setText("nay");
        });
        drain();
        FxSupport.fx(() -> assertEquals(List.of("Nay"), names(v)));
        type(v, "Yara");
        FxSupport.fx(() -> assertEquals(List.of("Yara", "Yara Ahmad", "Maryara"), names(v)));
        FxSupport.fx(() -> {
            v.getPlayerSelector().getEditor().setText("missing");
            pressOnFx(v.getPlayerSelector(), KeyCode.ESCAPE);
        });
        drain();
        FxSupport.fx(() -> {
            assertEquals(profiles().size(), names(v).size());
            assertEquals("Yara", v.getPlayerSelector().getEditor().getText());
            assertEquals("Yara", v.getSelectedPlayerName());
        });
    }

    // PSA-05: multilingual names and a large list are searchable.
    @Test void psa05MultilingualAndOneThousandPlayers() throws Exception {
        var v = view();
        type(v, "يار");
        FxSupport.fx(() -> assertEquals(List.of("يارا"), names(v)));
        type(v, "נאי");
        press(v, KeyCode.ENTER);
        FxSupport.fx(() -> assertEquals("נאי", v.getSelectedPlayerName()));
        List<GameHistoryRecord> history = new ArrayList<>();
        for (int i = 0; i < 500; i++) {
            history.add(game(i + 1, GameDifficulty.EASY,
                    String.format(Locale.ROOT, "Player%04d", i * 2),
                    String.format(Locale.ROOT, "Player%04d", i * 2 + 1)));
        }
        var large = PlayerProfileService.calculate(history);
        assertEquals(1000, large.size());
        FxSupport.fx(() -> v.setProfiles(large));
        type(v, "Player0999");
        FxSupport.fx(() -> {
            assertEquals(List.of("Player0999"), names(v));
            assertEquals("1 of 1000 players", text(v.getRoot(), "ps-search-feedback"));
        });
        press(v, KeyCode.ENTER);
        FxSupport.fx(() -> assertEquals("Player0999", v.getSelectedPlayerName()));
    }

    // PSA-06: a refresh preserves a valid selection and clears invalid/empty state.
    @Test void psa06RefreshEmptyAndError() throws Exception {
        var v = view();
        FxSupport.fx(() -> {
            v.selectPlayer("Nay");
            v.setProfiles(profiles());
            assertEquals("Nay", v.getSelectedPlayerName());
            v.setProfiles(List.of());
            assertNull(v.getSelectedPlayerName());
            assertTrue(v.getPlayerSelector().isDisable());
            assertTrue(v.getAchievementsButton().isDisable());
            assertTrue(node(v.getRoot(), "ps-empty").isVisible());
            v.showError("Test error");
            assertFalse(FxSupport.find(v.getRoot(), n -> n instanceof Label l
                    && "Test error".equals(l.getText())).isEmpty());
            v.setProfiles(profiles());
            assertEquals("Yara", v.getSelectedPlayerName());
            assertFalse(v.getAchievementsButton().isDisable());
        });
    }

    private GameHistoryRepository repo(Path file) throws Exception {
        var repo = new GameHistoryRepository(file);
        repo.save(new GameResult(List.of(new PlayerEntry("Yara", PlayerColor.RED),
                new PlayerEntry("Nay", PlayerColor.BLUE)), GameDifficulty.EASY,
                Duration.ofMinutes(1), Instant.parse("2026-12-10T10:00:00Z")));
        return repo;
    }

    private static void select(Node root, String id, String name) {
        var selector = (ComboBox<?>) node(root, id);
        for (int i = 0; i < selector.getItems().size(); i++) {
            if (name.equals(selector.getItems().get(i).toString())) {
                selector.getSelectionModel().select(i);
                return;
            }
        }
        fail("Player not found: " + name);
    }

    // PSA-07: statistics -> trophy room -> statistics preserves the original player.
    @Test void psa07HistoryRoundTripPreservesPlayerAndFile() throws Exception {
        Path file = tempDir.resolve("history.csv");
        var repo = repo(file);
        byte[] original = Files.readAllBytes(file);
        FxSupport.fx(() -> {
            var history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            var scene = new Scene(history.getRoot(), 1280, 720);
            history.getStatisticsButton().fire();
            var statistics = scene.getRoot();
            select(statistics, "ps-player-selector", "Nay");
            assertEquals("Nay", text(statistics, "ps-name"));
            var open = FxSupport.button(statistics, "Trophy Room");
            open.fire();
            var trophy = scene.getRoot();
            assertEquals("trophy-room-screen", trophy.getId());
            assertEquals("Nay", text(trophy, "tr-name"));
            open.fire(); // detached button cannot navigate twice
            assertSame(trophy, scene.getRoot());
            select(trophy, "tr-player-selector", "Yara");
            assertEquals("Yara", text(trophy, "tr-name"));
            var back = FxSupport.button(trophy, "Back to Statistics");
            back.fire();
            assertSame(statistics, scene.getRoot());
            assertEquals("Nay", text(statistics, "ps-name"));
            back.fire();
            assertSame(statistics, scene.getRoot());
            FxSupport.button(statistics, "Back to History").fire();
            assertSame(history.getRoot(), scene.getRoot());
        });
        assertArrayEquals(original, Files.readAllBytes(file));
    }

    // PSA-08: the existing Leaderboard route and back destinations still work.
    @Test void psa08LeaderboardRoundTrip() throws Exception {
        var repo = repo(tempDir.resolve("leaderboard.csv"));
        FxSupport.fx(() -> {
            var history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            var scene = new Scene(history.getRoot(), 1280, 720);
            history.getLeaderboardButton().fire();
            var leaderboard = scene.getRoot();
            FxSupport.button(leaderboard, "Player Statistics").fire();
            var statistics = scene.getRoot();
            select(statistics, "ps-player-selector", "Nay");
            FxSupport.button(statistics, "Trophy Room").fire();
            assertEquals("Nay", text(scene.getRoot(), "tr-name"));
            FxSupport.button(scene.getRoot(), "Back to Statistics").fire();
            assertSame(statistics, scene.getRoot());
            assertEquals("Nay", text(statistics, "ps-name"));
            FxSupport.button(statistics, "Back to Leaderboard").fire();
            assertSame(leaderboard, scene.getRoot());
            FxSupport.button(leaderboard, "Back to History").fire();
            assertSame(history.getRoot(), scene.getRoot());
        });
    }

    // PSA-09: even a filtered-out selected player is retained when navigating away.
    @Test void psa09PendingSearchAndCommittedPlayerNavigation() throws Exception {
        var repo = repo(tempDir.resolve("pending.csv"));
        Scene scene = FxSupport.fx(() -> {
            var history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            var s = new Scene(history.getRoot(), 1280, 720);
            history.getStatisticsButton().fire();
            return s;
        });
        var statistics = FxSupport.fx(() -> scene.getRoot());
        FxSupport.fx(() -> {
            select(statistics, "ps-player-selector", "Nay");
        });
        drain();
        FxSupport.fx(() -> {
            var selector = (ComboBox<?>) node(statistics, "ps-player-selector");
            selector.getEditor().setText("Yara");
        });
        drain();
        FxSupport.fx(() -> {
            assertEquals("Nay", text(statistics, "ps-name"));
            // Queue another search and immediately navigate, before its callback.
            ((ComboBox<?>) node(statistics, "ps-player-selector"))
                    .getEditor().setText("not-found");
            FxSupport.button(statistics, "Trophy Room").fire();
            assertEquals("Nay", text(scene.getRoot(), "tr-name"));
        });
        drain();
        FxSupport.fx(() -> {
            FxSupport.button(scene.getRoot(), "Back to Statistics").fire();
            assertSame(statistics, scene.getRoot());
            assertEquals("Nay", text(statistics, "ps-name"));
            var selector = (ComboBox<?>) node(statistics, "ps-player-selector");
            assertEquals("Nay", selector.getEditor().getText());
            assertEquals(2, selector.getItems().size());
        });
    }

    // PSA-10: corrupted history on return produces an error without overwriting it.
    @Test void psa10CorruptHistoryOnReturn() throws Exception {
        Path file = tempDir.resolve("corrupt.csv");
        var repo = repo(file);
        Scene scene = FxSupport.fx(() -> {
            var history = new GameHistoryView();
            new GameHistoryController(history, repo, () -> {});
            var s = new Scene(history.getRoot(), 1280, 720);
            history.getStatisticsButton().fire();
            FxSupport.button(s.getRoot(), "Trophy Room").fire();
            return s;
        });
        Files.writeString(file, "invalid,header");
        FxSupport.fx(() -> {
            FxSupport.button(scene.getRoot(), "Back to Statistics").fire();
            var statistics = scene.getRoot();
            assertEquals("player-statistics-screen", statistics.getId());
            assertTrue(FxSupport.button(statistics, "Trophy Room").isDisable());
            assertTrue(node(statistics, "ps-empty").isVisible());
            assertFalse(FxSupport.find(statistics, n -> n instanceof Label l
                    && "Unable to load player statistics. Check the history file."
                            .equals(l.getText())).isEmpty());
        });
        assertEquals("invalid,header", Files.readString(file));
    }
}
