package View;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import Model.GameDifficulty;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TournamentHistoryRecord;
import Model.TournamentHistoryRepository;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Exercises actual JavaFX controls against an intentionally unsorted archive. */
class TournamentHistoryPolishUiTest {
    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }

    private static TournamentHistoryRecord record(GameDifficulty difficulty, String first, long date) {
        var players = List.of(new PlayerEntry(first, PlayerColor.RED),
                new PlayerEntry("Nay", PlayerColor.BLUE));
        var rounds = java.util.stream.LongStream.range(0, 3)
                .mapToObj(i -> new GameResult(players, difficulty, Duration.ofMinutes(2),
                        Instant.EPOCH.plusSeconds(date + i))).toList();
        return new TournamentHistoryRecord(UUID.randomUUID(), difficulty, players, rounds);
    }

    private static Parent screen(TournamentHistoryRecord... records) {
        return new TournamentHistoryView(
                new TournamentHistoryRepository.LoadResult(List.of(records), 0),
                null, () -> {}, record -> {}).getRoot();
    }

    private static VBox rows(Parent root) {
        var content = ((ScrollPane) ((BorderPane) root).getCenter()).getContent();
        return (VBox) content.lookup("#tournament-history-list");
    }

    @SuppressWarnings("unchecked")
    private static ComboBox<String> combo(Parent root, String id) {
        return (ComboBox<String>) root.lookup("#" + id);
    }

    private static void assertOrder(Parent root, TournamentHistoryRecord... records) {
        assertEquals(List.of(records).stream().map(r -> "tournament-record-" + r.id()).toList(),
                rows(root).getChildren().stream().map(n -> n.getId()).toList());
    }

    @Test void newestAndOldestUseRealCompletionDates() throws Exception {
        FxSupport.fx(() -> {
            var older = record(GameDifficulty.EASY, "Yara", 100);
            var newest = record(GameDifficulty.HARD, "Dania", 300);
            var middle = record(GameDifficulty.MEDIUM, "Marwa", 200);
            Parent root = screen(middle, older, newest);
            assertOrder(root, newest, middle, older);
            combo(root, "tournament-history-order").setValue("Oldest first");
            assertOrder(root, older, middle, newest);
        });
    }

    @Test void clearResetsSearchDifficultyAndSort() throws Exception {
        FxSupport.fx(() -> {
            var older = record(GameDifficulty.EASY, "Yara", 100);
            var newest = record(GameDifficulty.HARD, "Dania", 300);
            Parent root = screen(older, newest);
            TextField search = (TextField) root.lookup("#tournament-history-search");
            search.setText("YARA");
            combo(root, "tournament-history-difficulty").setValue("Easy");
            combo(root, "tournament-history-order").setValue("Oldest first");
            assertOrder(root, older);
            assertEquals("1 of 2 completed tournaments",
                    ((Label) root.lookup("#tournament-history-count")).getText());
            ((Button) root.lookup("#tournament-history-clear")).fire();
            assertEquals("", search.getText());
            assertEquals("All difficulties", combo(root, "tournament-history-difficulty").getValue());
            assertEquals("Newest first", combo(root, "tournament-history-order").getValue());
            assertOrder(root, newest, older);
        });
    }

    @Test void emptyFilterCanBeResetWithoutLosingArchive() throws Exception {
        FxSupport.fx(() -> {
            var entry = record(GameDifficulty.EASY, "Yara", 100);
            Parent root = screen(entry);
            ((TextField) root.lookup("#tournament-history-search")).setText("unknown");
            assertNotNull(rows(root).lookup("#tournament-history-empty"));
            ((Button) root.lookup("#tournament-history-clear")).fire();
            assertOrder(root, entry);
        });
    }
}
