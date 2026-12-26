package View;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import Model.GameDifficulty;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.GameTheme;
import Model.TeamBattleRules.TeamId;
import Model.TurnTimerOption;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.GridPane;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TeamBattleSetupUiTest {
    @BeforeAll static void toolkit() throws Exception { FxSupport.init(); }
    @AfterEach void close() throws Exception { FxSupport.closeAllWindows(); }

    private static Scene mount(Parent root) {
        Stage stage = new Stage();
        Scene scene = new Scene(root, 1280, 720);
        for (String resource : List.of("/styles/theme.css", "/styles/game-themes.css")) {
            var css = TeamBattleSetupUiTest.class.getResource(resource);
            if (css != null) scene.getStylesheets().add(css.toExternalForm());
        }
        stage.setScene(scene);
        stage.show();
        root.applyCss();
        root.layout();
        return scene;
    }

    private static Node id(Parent root, String id) {
        return FxSupport.find(root, n -> id.equals(n.getId())).stream()
                .findFirst().orElseThrow(() -> new AssertionError("Missing " + id));
    }

    private static void fill(TeamBattleSetupView view) {
        String[] players = {"Yara", "Dania", "Nay", "Marwa"};
        for (int i = 0; i < players.length; i++) {
            view.getPlayerSetup().getNameField(i).setText(players[i]);
        }
    }

    @Test void layoutShowsFourFixedSeatsGroupedByTeam() throws Exception {
        FxSupport.fx(() -> {
            TeamBattleSetupView view = new TeamBattleSetupView();
            mount(view.getRoot());
            assertEquals("team-battle-setup", view.getRoot().getId());
            assertEquals(4, view.getPlayerSetup().getPlayerCount());
            ComboBox<?> count = (ComboBox<?>) id(view.getRoot(), "team-player-count");
            assertTrue(count.isDisable());
            assertEquals(List.of(4), count.getItems());
            for (int i = 0; i < 4; i++) {
                Node card = id(view.getRoot(), "team-player-" + (i + 1));
                assertTrue(card.isVisible());
                assertTrue(card.isManaged());
                assertEquals(i % 2, GridPane.getColumnIndex(card));
                assertEquals(i / 2, GridPane.getRowIndex(card));
                assertNotNull(id(view.getRoot(), "team-player-" + (i + 1) + "-avatar"));
            }
            assertEquals("Start Team Battle", view.getStartButton().getText());
            assertEquals("Back to Menu", view.getBackButton().getText());
        });
    }

    @Test void setupUsesTeamNamesAndUniqueDefaultColors() throws Exception {
        FxSupport.fx(() -> {
            TeamBattleSetupView view = new TeamBattleSetupView();
            fill(view);
            view.getTeamNameField(TeamId.A).setText(" Lions ");
            view.getTeamNameField(TeamId.B).setText("Giraffes");
            var setup = view.createSetup();
            assertEquals("Lions", setup.rules().getTeam(TeamId.A).name());
            assertEquals(List.of("Yara", "Nay"), setup.rules().getTeam(TeamId.A)
                    .members().stream().map(PlayerEntry::name).toList());
            assertEquals(List.of("Dania", "Marwa"), setup.rules().getTeam(TeamId.B)
                    .members().stream().map(PlayerEntry::name).toList());
            assertEquals(List.of(PlayerColor.RED, PlayerColor.BLUE,
                    PlayerColor.YELLOW, PlayerColor.GREEN),
                    setup.rules().getTurnOrder().stream().map(PlayerEntry::color).toList());
            assertEquals(view.getPlayerSetup().getSelectedAvatar(2),
                    setup.rules().getTeam(TeamId.A).members().get(1).avatar());
        });
    }

    @Test void difficultyAndTimerArePassedToValidatedSetup() throws Exception {
        FxSupport.fx(() -> {
            TeamBattleSetupView view = new TeamBattleSetupView(TurnTimerOption.SECONDS_60);
            mount(view.getRoot());
            fill(view);
            @SuppressWarnings("unchecked")
            ComboBox<String> difficulty = (ComboBox<String>) id(view.getRoot(), "team-difficulty-choice");
            difficulty.setValue("Hard");
            var setup = view.createSetup();
            assertEquals(GameDifficulty.HARD, setup.difficulty());
            assertEquals(TurnTimerOption.SECONDS_60, setup.turnTimer());
            GameState game = GameState.forTeamBattle(setup.rules(), new Random(1), setup.difficulty());
            assertEquals(setup.rules().getTurnOrder(), game.getPlayers());
            assertTrue(game.getTeamBattleRules().isPresent());
        });
    }

    @Test void invalidNamesDoNotStartUntilCorrected() throws Exception {
        FxSupport.fx(() -> {
            TeamBattleSetupView view = new TeamBattleSetupView();
            mount(view.getRoot());
            AtomicReference<TeamBattleSetupView.Setup> started = new AtomicReference<>();
            view.setOnStart(started::set);
            view.getStartButton().fire();
            assertNull(started.get());
            Label feedback = (Label) id(view.getRoot(), "team-setup-feedback");
            assertTrue(feedback.getText().contains("name"));
            fill(view);
            view.getPlayerSetup().getNameField(2).setText(" yara ");
            view.getStartButton().fire();
            assertNull(started.get());
            assertTrue(feedback.getText().contains("different"));
            view.getPlayerSetup().getNameField(2).setText("Nay");
            view.getStartButton().fire();
            assertNotNull(started.get());
        });
    }

    @Test void duplicateColorAndTeamNamesAreRejectedByModel() throws Exception {
        FxSupport.fx(() -> {
            TeamBattleSetupView view = new TeamBattleSetupView();
            mount(view.getRoot());
            fill(view);
            AtomicInteger count = new AtomicInteger();
            view.setOnStart(s -> count.incrementAndGet());
            ((ToggleButton) id(view.getRoot(), "team-player-2-color-red")).fire();
            view.getStartButton().fire();
            assertEquals(0, count.get());
            assertTrue(((Label) id(view.getRoot(), "team-setup-feedback")).getText().contains("color"));
            ((ToggleButton) id(view.getRoot(), "team-player-2-color-blue")).fire();
            view.getTeamNameField(TeamId.B).setText(" team a ");
            view.getStartButton().fire();
            assertEquals(0, count.get());
            view.getTeamNameField(TeamId.B).setText("Lions");
            view.getStartButton().fire();
            assertEquals(1, count.get());
        });
    }

    @Test void allFourThemesApplyToSameTeamLobby() throws Exception {
        FxSupport.fx(() -> {
            TeamBattleSetupView view = new TeamBattleSetupView();
            Scene scene = mount(view.getRoot());
            for (GameTheme theme : GameTheme.values()) {
                GameThemeStyler.apply(view.getRoot(), theme);
                view.getRoot().applyCss();
                view.getRoot().layout();
                assertEquals(theme, GameThemeStyler.themeOf(scene.getWindow()));
                assertEquals(4, view.getPlayerSetup().getPlayerCount());
                assertTrue(view.getStartButton().isVisible());
            }
        });
    }

    @Test void standardAndTournamentSetupRemainUnchanged() throws Exception {
        FxSupport.fx(() -> {
            GameSetupView normal = new GameSetupView();
            assertEquals(2, normal.getPlayerCount());
            assertEquals("Start Game", normal.getStartButton().getText());
            assertNull(normal.getSelectedColor(0));
            TournamentSetupView tournament = new TournamentSetupView();
            assertEquals(2, tournament.getPlayerSetup().getPlayerCount());
            assertEquals(3, tournament.getSelectedRounds());
            assertEquals("Start Tournament", tournament.getPlayerSetup().getStartButton().getText());
        });
    }
}
