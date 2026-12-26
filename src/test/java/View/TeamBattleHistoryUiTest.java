package View;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import Model.GameDifficulty;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.TeamBattleHistoryRecord;
import Model.TeamBattleHistoryRecord.PlayerResult;
import Model.TeamBattleHistoryRecord.TeamResult;
import Model.TeamBattleHistoryRepository;
import Model.TeamBattleRules.TeamId;
import Model.TurnTimerOption;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.junit.jupiter.api.*;

class TeamBattleHistoryUiTest {
    private LudoApplication app;
    private Scene scene;
    private Path home;
    private String previousHome;
    private static final Instant END = Instant.parse("2026-12-26T12:00:00Z");

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }

    @BeforeEach void launch() throws Exception {
        previousHome = System.getProperty("user.home");
        home = Files.createTempDirectory("giraffes-team-archive-ui");
        System.setProperty("user.home", home.toString());
        FxSupport.fx(() -> {
            app = new LudoApplication();
            Stage stage = new Stage();
            app.start(stage);
            scene = stage.getScene();
        });
        FxSupport.settle(scene);
    }

    @AfterEach void close() throws Exception {
        try {
            if (app != null) FxSupport.fx(app::stop);
            FxSupport.closeAllWindows();
        } finally {
            System.setProperty("user.home", previousHome);
            if (home != null) {
                Path nativeCache = home.resolve(".openjfx");
                try (var children = Files.list(home)) {
                    for (Path child : children.toList()) {
                        if (child.equals(nativeCache)) continue;
                        try (var paths = Files.walk(child)) {
                            for (Path path : paths.sorted(java.util.Comparator.reverseOrder()).toList())
                                Files.deleteIfExists(path);
                        }
                    }
                }
                if (!Files.exists(nativeCache)) Files.deleteIfExists(home);
            }
        }
    }

    @Test void emptyArchiveCanReturnToUnchangedLobby() throws Exception {
        openLobby();
        FxSupport.fx(() -> ((TextField) id("team-name-a")).setText("My saved setup"));
        openArchive();
        FxSupport.fx(() -> {
            assertEquals("0 of 0 completed team matches", count());
            assertTrue(((Label) id("team-history-empty")).getText().contains("first completed"));
        });
        FxSupport.click(scene.getRoot(), "Back");
        FxSupport.fx(() -> {
            assertEquals("team-battle-setup", scene.getRoot().getId());
            assertEquals("My saved setup", ((TextField) id("team-name-a")).getText());
        });
    }

    @Test void searchMatchesBothTeamNamesAndAllPlayersIgnoringCase() throws Exception {
        seed();
        openLobby();
        openArchive();
        FxSupport.fx(() -> {
            search().setText("  gIrAfFeS  ");
            assertEquals("1 of 3 completed team matches", count());
            search().setText("marwa");
            assertEquals("3 of 3 completed team matches", count());
            search().setText("missing");
            assertEquals("0 of 3 completed team matches", count());
            assertNotNull(id("team-history-empty"));
        });
    }

    @Test void combinedDifficultyFilterAndClearRestoreAllResults() throws Exception {
        seed();
        openLobby();
        openArchive();
        FxSupport.fx(() -> {
            search().setText("Yara");
            combo("team-history-difficulty").setValue("Hard");
            assertEquals("1 of 3 completed team matches", count());
            combo("team-history-difficulty").setValue("Medium");
            assertEquals("0 of 3 completed team matches", count());
            combo("team-history-order").setValue("Oldest first");
            ((Button) id("team-history-clear")).fire();
            assertEquals("", search().getText());
            assertEquals("All difficulties", combo("team-history-difficulty").getValue());
            assertEquals("Newest first", combo("team-history-order").getValue());
            assertEquals("3 of 3 completed team matches", count());
        });
    }

    @Test void sortingUsesRealCompletionDates() throws Exception {
        List<TeamBattleHistoryRecord> data = seed();
        openLobby();
        openArchive();
        FxSupport.fx(() -> {
            VBox rows = (VBox) id("team-history-list");
            assertEquals("team-record-" + data.get(2).id(), rows.getChildren().get(0).getId());
            combo("team-history-order").setValue("Oldest first");
            assertEquals("team-record-" + data.get(0).id(), rows.getChildren().get(0).getId());
        });
    }

    @Test void readOnlyDetailsPreserveSearchAndDoNotSaveAgain() throws Exception {
        List<TeamBattleHistoryRecord> data = seed();
        TeamBattleHistoryRecord selected = data.get(2);
        openLobby();
        openArchive();
        Parent archiveRoot = FxSupport.fx(() -> {
            search().setText("Giraffes");
            Parent original = scene.getRoot();
            ((Button) id("view-team-match-" + selected.id())).fire();
            return original;
        });
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("team-battle-archived-results", scene.getRoot().getId());
            assertEquals(selected.winningTeam().name() + " wins!",
                    ((Label) id("team-battle-winner")).getText());
            assertFalse(id("team-results-rematch").isVisible());
            assertFalse(id("team-results-retry-save").isVisible());
            assertFalse(id("team-results-history").isVisible());
            Node winners = id("team-champions-card");
            for (var p : selected.winningTeam().members())
                assertFalse(FxSupport.find(winners, n -> n instanceof Label l
                        && p.name().equals(l.getText())).isEmpty());
        });
        FxSupport.click(scene.getRoot(), "Back to Team Battle History");
        FxSupport.fx(() -> {
            assertSame(archiveRoot, scene.getRoot());
            assertEquals("Giraffes", search().getText());
            assertEquals("1 of 3 completed team matches", count());
        });
        assertEquals(3, archive().loadAll().records().size());
        assertFalse(Files.exists(home.resolve(".giraffes-ludo/game-history.csv")));
    }

    @Test void badRecordShowsWarningWithoutHidingValidMatches() throws Exception {
        seed();
        Files.writeString(folder().resolve(UUID.randomUUID() + ".properties"), "bad=data");
        openLobby();
        openArchive();
        FxSupport.fx(() -> {
            assertEquals("3 of 3 completed team matches", count());
            assertTrue(((Label) id("team-history-warning")).getText().contains("1 archive file"));
        });
    }

    @Test void statisticsUsesRealArchiveAndDifficultyAndSearchFilters() throws Exception {
        seed();
        openLobby();
        openArchive();
        FxSupport.fx(() -> search().setText("Yara"));
        Parent historyRoot = FxSupport.fx(() -> scene.getRoot());
        FxSupport.click(scene.getRoot(), "Team Statistics");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("team-battle-statistics-screen", scene.getRoot().getId());
            assertEquals("3", ((Label) id("team-stats-matches")).getText());
            assertEquals("6", ((Label) id("team-stats-teams")).getText());
            assertEquals("20:00", ((Label) id("team-stats-average-duration")).getText());
            assertEquals("1", ((Label) id("team-stats-difficulty-count-hard")).getText());
            combo("team-stats-difficulty").setValue("Hard");
            assertEquals("1", ((Label) id("team-stats-matches")).getText());
            assertEquals("2", ((Label) id("team-stats-teams")).getText());
            assertEquals("0", ((Label) id("team-stats-difficulty-count-easy")).getText());
            ((TextField) id("team-stats-search")).setText("Giraffes");
            assertEquals(1, FxSupport.find(scene.getRoot(),
                    n -> n.getStyleClass().contains("team-stats-row")).size());
            ((TextField) id("team-stats-search")).setText("not a team");
            assertNotNull(id("team-stats-empty"));
        });
        FxSupport.click(scene.getRoot(), "Back to Team Battle History");
        FxSupport.fx(() -> {
            assertSame(historyRoot, scene.getRoot());
            assertEquals("Yara", search().getText());
        });
        assertEquals(3, archive().loadAll().records().size());
    }

    @Test void emptyStatisticsShowsZeroRatherThanInventedData() throws Exception {
        openLobby();
        openArchive();
        FxSupport.click(scene.getRoot(), "Team Statistics");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("0", ((Label) id("team-stats-matches")).getText());
            assertEquals("0", ((Label) id("team-stats-teams")).getText());
            assertEquals("—", ((Label) id("team-stats-average-duration")).getText());
            assertNotNull(id("team-stats-empty"));
        });
    }

    @Test void statisticsWarnsOfUnreadableRecordsAndCountsOnlyValidMatches() throws Exception {
        seed();
        Files.writeString(folder().resolve(UUID.randomUUID() + ".properties"), "bad=data");
        openLobby();
        openArchive();
        FxSupport.click(scene.getRoot(), "Team Statistics");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("3", ((Label) id("team-stats-matches")).getText());
            assertTrue(((Label) id("team-stats-warning")).getText().contains("1 archive file"));
        });
    }

    private void openLobby() throws Exception {
        FxSupport.click(scene.getRoot(), "Team Battle");
        FxSupport.settle(scene);
    }

    private void openArchive() throws Exception {
        FxSupport.click(scene.getRoot(), "Team Battle History");
        FxSupport.settle(scene);
        FxSupport.fx(() -> assertEquals("team-battle-history-screen", scene.getRoot().getId()));
    }

    private Path folder() { return home.resolve(".giraffes-ludo/team-battle-history"); }
    private TeamBattleHistoryRepository archive() { return new TeamBattleHistoryRepository(folder()); }

    private List<TeamBattleHistoryRecord> seed() throws Exception {
        var records = List.of(
                sample("Lions", "Foxes", "Yara", GameDifficulty.EASY, TeamId.A, 0),
                sample("Pandas", "Zebras", "Rana", GameDifficulty.MEDIUM, TeamId.B, 1),
                sample("Giraffes", "Tigers", "Yara", GameDifficulty.HARD, TeamId.B, 2));
        for (var record : records) archive().save(record);
        return records;
    }

    private static TeamBattleHistoryRecord sample(String a, String b, String first,
            GameDifficulty difficulty, TeamId winner, int day) {
        boolean wonA = winner == TeamId.A;
        return new TeamBattleHistoryRecord(UUID.randomUUID(), difficulty, TurnTimerOption.SECONDS_60,
                Duration.ofMinutes(20), END.plusSeconds(day * 86400L),
                new TeamResult(TeamId.A, a, List.of(
                        new PlayerResult(first, PlayerColor.RED, PlayerAvatar.GIRAFFE, wonA ? 4 : 2),
                        new PlayerResult("Nay", PlayerColor.YELLOW, PlayerAvatar.FOX, wonA ? 4 : 3))),
                new TeamResult(TeamId.B, b, List.of(
                        new PlayerResult("Dania", PlayerColor.BLUE, PlayerAvatar.LION, wonA ? 3 : 4),
                        new PlayerResult("Marwa", PlayerColor.GREEN, PlayerAvatar.ELEPHANT, wonA ? 2 : 4))),
                winner);
    }

    private Node id(String name) {
        return FxSupport.find(scene.getRoot(), n -> name.equals(n.getId())).stream()
                .findFirst().orElseThrow(() -> new AssertionError("Missing node: " + name));
    }
    private String count() { return ((Label) id("team-history-count")).getText(); }
    private TextField search() { return (TextField) id("team-history-search"); }
    @SuppressWarnings("unchecked")
    private ComboBox<String> combo(String id) { return (ComboBox<String>) id(id); }
}
