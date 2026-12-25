package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import Model.GameDifficulty;
import Model.MatchReview;
import Model.MatchReviewChecks;
import Model.MatchReviewAnalysis;
import Model.MatchReviewRepository;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Real JavaFX screen interaction. The model fixture ends a real near-win
 * game, so the tests do not require playing an entire match manually.
 */
class MatchReviewUiTest {
    @TempDir Path temp;

    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }
    @AfterEach void closeWindows() throws Exception { FxSupport.closeAllWindows(); }

    private static Scene display(Parent root) {
        Scene scene = new Scene(root, 1280, 720);
        scene.getStylesheets().add(MatchReviewUiTest.class.getResource("/styles/game.css").toExternalForm());
        scene.getStylesheets().add(MatchReviewUiTest.class.getResource("/styles/theme.css").toExternalForm());
        Stage stage = new Stage();
        stage.setScene(scene);
        stage.show();
        root.applyCss();
        root.layout();
        return scene;
    }

    private static Node id(Scene scene, String id) {
        Node node = scene.lookup("#" + id);
        assertNotNull(node, "Missing control: " + id);
        return node;
    }

    @Test void archiveFiltersAndOpensARecordedMatch() throws Exception {
        var repo = new MatchReviewRepository(temp.resolve("review.db"));
        var original = MatchReviewChecks.completeRecording(GameDifficulty.EASY, MatchReview.Mode.MULTIPLAYER, false);
        var solo = MatchReviewChecks.completeRecording(GameDifficulty.HARD, MatchReview.Mode.SOLO, false);
        repo.save(original);
        repo.save(solo);
        Scene scene = FxSupport.fx(() -> {
            MatchReviewArchiveView archive = new MatchReviewArchiveView(repo, () -> {});
            return display(archive.getRoot());
        });
        FxSupport.fx(() -> {
            TableView<?> table = (TableView<?>) id(scene, "review-archive-table");
            assertEquals(2, table.getItems().size());
            assertTrue(((Button) id(scene, "open-match-replay")).isDisable());
            ((TextField) id(scene, "review-search")).setText("Marwa");
            assertEquals(1, table.getItems().size());
            table.getSelectionModel().selectFirst();
            assertFalse(((Button) id(scene, "open-match-replay")).isDisable());
            ((Button) id(scene, "open-match-replay")).fire();
        });
        FxSupport.waitUntil("real replay loaded", () -> scene.lookup("#replay-progress") != null, 15000);
        FxSupport.fx(() -> {
            assertTrue(((Label) id(scene, "replay-progress")).getText().contains("Event 1"));
            assertNotNull(id(scene, "replay-next"));
        });
        FxSupport.click(scene.getRoot(), "Back");
        FxSupport.settle(scene);
        FxSupport.fx(() -> {
            assertEquals("Marwa", ((TextField) id(scene, "review-search")).getText());
            assertEquals(1, ((TableView<?>) id(scene, "review-archive-table")).getItems().size());
        });
    }

    @Test void replayNavigationAndEmptyEventFilter() throws Exception {
        var recording = MatchReviewChecks.completeRecording(GameDifficulty.MEDIUM, MatchReview.Mode.SOLO, false);
        AtomicBoolean returned = new AtomicBoolean();
        Scene scene = FxSupport.fx(() -> display(new MatchReviewView(recording, () -> returned.set(true)).getRoot()));
        FxSupport.fx(() -> {
            Button previous = (Button) id(scene, "replay-previous");
            assertTrue(previous.isDisable());
            ((Button) id(scene, "replay-next")).fire();
            assertFalse(previous.isDisable());
            assertTrue(((Label) id(scene, "replay-progress")).getText().contains("Event 2"));
            ((Button) id(scene, "replay-last")).fire();
            assertTrue(((Button) id(scene, "replay-next")).isDisable());
            @SuppressWarnings("unchecked") ComboBox<MatchReviewAnalysis.Focus> focus =
                    (ComboBox<MatchReviewAnalysis.Focus>) id(scene, "review-event-filter");
            focus.setValue(MatchReviewAnalysis.Focus.MISSED_QUESTIONS);
            assertTrue(((Label) id(scene, "replay-progress")).getText().contains("No events"));
            assertTrue(((Button) id(scene, "replay-play")).isDisable());
            focus.setValue(MatchReviewAnalysis.Focus.DECISIONS);
            assertFalse(((Button) id(scene, "replay-play")).isDisable());
        });
        FxSupport.click(scene.getRoot(), "Back");
        assertTrue(returned.get());
    }

    @Test void replayAutoplayStopsAtTheEnd() throws Exception {
        RecordingHolder holder = FxSupport.fx(() -> {
            var recording = MatchReviewChecks.completeRecording(GameDifficulty.EASY, MatchReview.Mode.MULTIPLAYER, false);
            Scene scene = display(new MatchReviewView(recording, () -> {}).getRoot());
            @SuppressWarnings("unchecked") ComboBox<MatchReviewAnalysis.Focus> focus =
                    (ComboBox<MatchReviewAnalysis.Focus>) id(scene, "review-event-filter");
            focus.setValue(MatchReviewAnalysis.Focus.HOME);
            ((Button) id(scene, "replay-first")).fire();
            ((Button) id(scene, "replay-play")).fire();
            return new RecordingHolder(scene, recording);
        });
        FxSupport.waitUntil("autoplay stops", () -> ((Button) id(holder.scene(), "replay-play")).getText().equals("Play")
                && ((Button) id(holder.scene(), "replay-next")).isDisable(), 8000);
        FxSupport.fx(() -> assertTrue(((Label) id(holder.scene(), "replay-progress")).getText().contains("Event 2")));
    }

    private record RecordingHolder(Scene scene, MatchReview.Recording recording) {}

    @Test void practiceUsesRealOptionsAndCountsFirstAttemptOnly() throws Exception {
        var recording = MatchReviewChecks.completeRecording(GameDifficulty.EASY, MatchReview.Mode.MULTIPLAYER, false);
        int event = java.util.stream.IntStream.range(0, recording.size())
                .filter(i -> recording.at(i).isReviewableDecision()).findFirst().orElseThrow();
        var immutablePosition = recording.at(event).position();
        Scene scene = FxSupport.fx(() -> display(new MatchReviewPracticeView(recording, event, () -> {}).getRoot()));
        FxSupport.fx(() -> {
            assertTrue(((Button) id(scene, "strategy-next")).isDisable());
            ((Button) id(scene, "strategy-piece-0")).fire();
            assertFalse(((Button) id(scene, "strategy-next")).isDisable());
            ((Button) id(scene, "strategy-retry")).fire();
            ((Button) id(scene, "strategy-piece-1")).fire();
            ((Button) id(scene, "strategy-summary")).fire();
            assertTrue(FxSupport.find(scene.getRoot(), n -> n instanceof Label l
                    && l.getText().equals("Strategy practice summary")).size() == 1);
            assertTrue(FxSupport.find(scene.getRoot(), n -> n instanceof Label l
                    && l.getText().equals("0 / 1")).size() >= 1,
                    "A better retry must not overwrite the first decision statistics");
        });
        assertEquals(immutablePosition, recording.at(event).position(), "No original board mutation");
    }

    @Test void completedMatchAnalysisAndLearningTrendsExcludeComputer() throws Exception {
        var recording = MatchReviewChecks.completeRecording(GameDifficulty.HARD, MatchReview.Mode.SOLO, false);
        Scene scene = FxSupport.fx(() -> {
            var profiles = MatchReviewAnalysis.profiles(List.of(recording));
            return display(MatchReviewStatsView.trends(profiles, 0, () -> {}).getRoot());
        });
        FxSupport.fx(() -> {
            TableView<?> table = (TableView<?>) id(scene, "review-trends-table");
            assertEquals(1, table.getItems().size());
            assertEquals("Dania", ((MatchReviewAnalysis.Profile)table.getItems().get(0)).nickname());
            ((TextField) id(scene, "review-trend-search")).setText("Gigi");
            assertTrue(table.getItems().isEmpty());
            assertTrue(((Button) id(scene, "export-trend-profiles")).isDisable());
        });
    }

    @Test void resultReviewButtonIsHiddenUntilActualRecordingExists() throws Exception {
        var r = MatchReviewChecks.completeRecording(GameDifficulty.EASY, MatchReview.Mode.MULTIPLAYER, false);
        FxSupport.fx(() -> {
            var s = r.summary();
            var result = new Model.GameResult(s.ranking().stream().map(s.players()::get).toList(),
                    s.board(), s.duration(), s.completedAt());
            GameResultsView view = new GameResultsView(result);
            assertFalse(view.getReplayButton().isVisible());
            assertFalse(view.getReplayButton().isManaged());
            assertNotNull(view.getMainMenuButton());
        });
    }
}
