package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameHistoryController;
import Model.GameDifficulty;
import Model.GameHistoryRecord;
import Model.GameHistoryRepository;
import Model.GameResult;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;

/**
 * UI tests for completed game history.
 *
 * SRS: FR-9.4, FR-9.5, FR-9.6
 * User Story: US-10
 * Iteration: 3
 * Developer: Yara Jaber
 */
public class GameHistoryUiTest {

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
                tempDir.resolve("game-history.csv"),
                ZoneId.of("UTC"));

        repository.save(new GameResult(
                List.of(
                        new PlayerEntry("Yara", PlayerColor.RED),
                        new PlayerEntry("Nay", PlayerColor.BLUE)),
                GameDifficulty.EASY,
                Duration.ofSeconds(750),
                Instant.parse("2026-12-09T10:00:00Z")));

        repository.save(new GameResult(
                List.of(
                        new PlayerEntry("Marwa", PlayerColor.GREEN),
                        new PlayerEntry("Dania", PlayerColor.YELLOW),
                        new PlayerEntry("Nay", PlayerColor.BLUE)),
                GameDifficulty.HARD,
                Duration.ofSeconds(1514),
                Instant.parse("2026-12-09T11:00:00Z")));
    }

    private GameHistoryView createView(Runnable onBack) {

        GameHistoryView view = new GameHistoryView();

        new GameHistoryController(
                view, repository, onBack);

        return view;
    }

    @SuppressWarnings("unchecked")
    private TableView<GameHistoryRecord> table(
            GameHistoryView view) {

        return (TableView<GameHistoryRecord>)
                FxSupport.find(
                        view.getRoot(),
                        n -> "history-table".equals(n.getId()))
                .get(0);
    }

    private boolean hasLabel(
            GameHistoryView view, String text) {

        return !FxSupport.find(
                view.getRoot(),
                n -> n instanceof Label label
                        && text.equals(label.getText()))
                .isEmpty();
    }

    // GHUI-01
    @Test
    void savedGamesAndStatisticsAreDisplayed()
            throws Exception {

        FxSupport.fx(() -> {

            GameHistoryView view = createView(() -> {});

            TableView<GameHistoryRecord> table = table(view);

            assertEquals(2, table.getItems().size());
            assertEquals(8, table.getColumns().size());

            assertEquals("Marwa",
                    table.getItems().get(0).playerNameAt(1));

            assertTrue(hasLabel(view, "2"));
            assertTrue(hasLabel(view, "Marwa"));
            assertTrue(hasLabel(view, "00:12:30"));
            assertTrue(hasLabel(view, "2 of 2 games"));
        });
    }

    // GHUI-02
    @Test
    void searchFiltersGamesByPlayerName()
            throws Exception {

        FxSupport.fx(() -> {

            GameHistoryView view = createView(() -> {});

            TextField search = (TextField)
                    FxSupport.find(
                            view.getRoot(),
                            n -> "history-search".equals(n.getId()))
                    .get(0);

            search.setText("yara");

            assertEquals(1, table(view).getItems().size());

            assertEquals("Yara",
                    table(view).getItems()
                            .get(0).playerNameAt(1));

            search.setText("Unknown");

            assertTrue(table(view).getItems().isEmpty());

            search.clear();

            assertEquals(2, table(view).getItems().size());
        });
    }

    // GHUI-03
    @Test
    @SuppressWarnings("unchecked")
    void difficultyFilterDisplaysMatchingGames()
            throws Exception {

        FxSupport.fx(() -> {

            GameHistoryView view = createView(() -> {});

            ComboBox<String> filter = (ComboBox<String>)
                    FxSupport.find(
                            view.getRoot(),
                            n -> "history-difficulty".equals(n.getId()))
                    .get(0);

            filter.setValue("Hard");

            assertEquals(1, table(view).getItems().size());

            assertEquals(GameDifficulty.HARD,
                    table(view).getItems().get(0).difficulty());

            filter.setValue("Medium");

            assertTrue(table(view).getItems().isEmpty());

            filter.setValue("All levels");

            assertEquals(2, table(view).getItems().size());
        });
    }

    // GHUI-04
    @Test
    void refreshLoadsNewGamesAndBackButtonWorks()
            throws Exception {

        AtomicBoolean returned = new AtomicBoolean(false);

        GameHistoryView view = FxSupport.fx(
                () -> createView(() -> returned.set(true)));

        repository.save(new GameResult(
                List.of(
                        new PlayerEntry("Dania", PlayerColor.RED),
                        new PlayerEntry("Yara", PlayerColor.BLUE)),
                GameDifficulty.MEDIUM,
                Duration.ofSeconds(600),
                Instant.parse("2026-12-09T12:00:00Z")));

        FxSupport.fx(() -> {

            view.getRefreshButton().fire();

            assertEquals(3, table(view).getItems().size());

            assertTrue(hasLabel(view, "3 of 3 games"));
            assertTrue(hasLabel(view, "Dania"));
            assertTrue(hasLabel(view, "00:10:00"));

            view.getBackButton().fire();

            assertTrue(returned.get());
        });
    }
}