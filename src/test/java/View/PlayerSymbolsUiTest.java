package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import Model.AccessibilitySettings;
import Model.GameDifficulty;
import Model.GameSettings;
import Model.GameState;
import Model.GameTheme;
import Model.GameSetup.PlayerColor;
import Model.Piece;
import Model.SettingsRepository;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

public class PlayerSymbolsUiTest {

	@TempDir
	Path home;

	@BeforeAll
	static void initializeJavaFx() throws Exception {
		FxSupport.init();
	}

	@AfterEach
	void cleanup() throws Exception {
		FxSupport.closeAllWindows();
	}

	private List<Node> markers(Scene scene, String styleClass) {
		return FxSupport.find(scene.getRoot(), node -> node.getStyleClass().contains(styleClass));
	}

	private GameState state(GameDifficulty difficulty) {
		return GameState.forDifficulty(GameplayFixture.PLAYERS, new Random(123), difficulty);
	}

	@Test
	void fourPlayerColorsHaveDistinctSymbols() {

		assertEquals("Triangle", PlayerSymbols.symbolName(PlayerColor.RED));

		assertEquals("Square", PlayerSymbols.symbolName(PlayerColor.BLUE));

		assertEquals("Circle", PlayerSymbols.symbolName(PlayerColor.GREEN));

		assertEquals("Diamond", PlayerSymbols.symbolName(PlayerColor.YELLOW));
	}

	@Test
	void symbolsAppearAcrossAllDifficultiesAndThemes() throws Exception {

		FxSupport.fx(() -> {
			for (GameTheme theme : GameTheme.values()) {
				for (GameDifficulty difficulty : GameDifficulty.values()) {

					GameState state = state(difficulty);

					GameplayView view = new GameplayView(state, theme);

					Scene scene = new Scene(view.getRoot());

					try {
						PlayerSymbols.setEnabled(scene, true);
						view.updateBoard(state);

						List<Node> pieces = markers(scene, "player-piece-symbol");

						assertEquals(16, pieces.size());

						for (PlayerColor color : PlayerColor.values()) {
							assertEquals(4, pieces.stream().filter(n -> n.getUserData() == color).count());
						}

						assertTrue(pieces.stream().allMatch(Node::isVisible));

						assertTrue(pieces.stream().allMatch(Node::isMouseTransparent));

						List<Node> board = markers(scene, "player-board-symbols");

						assertEquals(1, board.size());
						assertTrue(board.get(0).isVisible());

						assertEquals(5, markers(scene, "player-symbol").size());

					} finally {
						view.stopTimer();
						scene.setRoot(new StackPane());
					}
				}
			}
		});
	}

	@Test
	void symbolsAreDisabledByDefaultAndCanBeToggled() throws Exception {

		FxSupport.fx(() -> {
			GameState state = state(GameDifficulty.EASY);

			GameplayView view = new GameplayView(state);
			Scene scene = new Scene(view.getRoot());

			try {
				view.updateBoard(state);

				assertEquals(16, markers(scene, "player-piece-symbol").size());

				assertTrue(markers(scene, "player-piece-symbol").stream().noneMatch(Node::isVisible));

				PlayerSymbols.setEnabled(scene, true);

				assertTrue(markers(scene, "player-piece-symbol").stream().allMatch(Node::isVisible));

				view.updateBoard(state);

				assertTrue(markers(scene, "player-piece-symbol").stream().allMatch(Node::isVisible));

				PlayerSymbols.setEnabled(scene, false);

				assertTrue(markers(scene, "player-piece-symbol").stream().noneMatch(Node::isVisible));

				assertTrue(markers(scene, "player-board-symbols").stream().noneMatch(Node::isVisible));

				assertTrue(markers(scene, "player-symbol").stream().noneMatch(Node::isVisible));

			} finally {
				view.stopTimer();
				scene.setRoot(new StackPane());
			}
		});
	}

	@Test
	void setupScreensUseTheSameFourSymbols() throws Exception {

		FxSupport.fx(() -> {
			var timer = GameSettings.defaults().turnTimer();

			List<javafx.scene.Parent> screens = List.of(new GameSetupView().getRoot(),
					new SoloSetupView(timer).getRoot(), new TeamBattleSetupView(timer).getRoot());

			for (var root : screens) {
				Scene scene = new Scene(root);

				try {
					PlayerSymbols.setEnabled(scene, true);

					root.applyCss();
					root.layout();

					List<Node> symbols = markers(scene, "player-symbol");

					Set<Object> colors = symbols.stream().map(Node::getUserData).collect(Collectors.toSet());

					assertEquals(Set.of(PlayerColor.values()), colors);

					assertTrue(symbols.stream().allMatch(Node::isVisible));

				} finally {
					scene.setRoot(new StackPane());
				}
			}
		});
	}

	@Test
	void symbolFollowsFlyingPieceAndIsRemovedAfterMovement() throws Exception {

		FxSupport.fx(() -> {
			GameState state = state(GameDifficulty.EASY);

			Piece piece = state.getPieces(state.getPlayers().get(0)).get(0);

			Pane layer = new Pane();

			PieceReactionManager manager = new PieceReactionManager(layer, () -> false);

			Scene scene = new Scene(new StackPane(layer));

			try {
				PlayerSymbols.setEnabled(scene, true);

				Circle flyer = new Circle(11);
				flyer.setCenterX(50);
				flyer.setCenterY(60);

				layer.getChildren().add(flyer);

				Runnable remove = manager.attachFlyerFace(piece, flyer);

				List<Node> symbols = markers(scene, "player-piece-symbol");

				assertEquals(1, symbols.size());

				Node symbol = symbols.get(0);

				assertTrue(symbol.isVisible());
				assertTrue(symbol.isMouseTransparent());

				flyer.setCenterX(80);
				flyer.setCenterY(90);
				flyer.setScaleX(1.20);

				assertEquals(69.0, symbol.getLayoutX(), 0.001);
				assertEquals(79.0, symbol.getLayoutY(), 0.001);
				assertEquals(1.20, symbol.getScaleX(), 0.001);

				remove.run();

				assertTrue(markers(scene, "player-piece-symbol").isEmpty());

			} finally {
				manager.shutDown();
				scene.setRoot(new StackPane());
			}
		});
	}

	@Test
	void symbolsDoNotInterfereWithLegalPieceSelection() throws Exception {

		GameplayFixture game = new GameplayFixture(GameplayFixture.firstSeat(), new GameplayFixture.ScriptedRandom(6),
				2);

		try {
			FxSupport.fx(() -> PlayerSymbols.setEnabled(game.scene, true));

			assertEquals(6, game.roll());

			FxSupport.waitUntil("selectable pieces", () -> !game.highlightedCircles().isEmpty(), 8000);

			game.clickHighlighted(0);
			game.waitIdle();

			FxSupport.fx(() -> {
				assertEquals(game.expected(), game.displayed());

				assertTrue(game.state.getPieces(game.state.getPlayers().get(0)).stream()
						.anyMatch(piece -> !piece.isInCastle()));

				assertTrue(markers(game.scene, "player-piece-symbol").stream().allMatch(Node::isVisible));
			});

		} finally {
			FxSupport.fx(() -> {
				game.view.stopTimer();
				game.scene.setRoot(new StackPane());
			});
		}
	}

	@Test
	void savedPreferenceIsAppliedAfterApplicationRestart() throws Exception {

		String previousHome = System.getProperty("user.home");

		try {
			System.setProperty("user.home", home.toString());

			SettingsRepository repository = new SettingsRepository(
					home.resolve(".giraffes-ludo").resolve("settings.properties"));

			repository.save(GameSettings.defaults()
					.withAccessibility(AccessibilitySettings.defaults().withPlayerSymbols(true)));

			Scene scene = launch();

			clickId(scene, "new-game-button");

			FxSupport.fx(() -> {
				assertFalse(markers(scene, "player-symbol").isEmpty());

				assertTrue(markers(scene, "player-symbol").stream().allMatch(Node::isVisible));
			});

			FxSupport.click(scene.getRoot(), "Back to Menu");
			FxSupport.settle(scene);

			clickId(scene, "settings-button");

			FxSupport.fx(() -> {
				CheckBox control = (CheckBox) scene.getRoot().lookup("#accessibility-player-symbols");

				assertNotNull(control);
				assertTrue(control.isSelected());

				control.fire();
			});

			assertFalse(repository.load().accessibility().playerSymbols());

			FxSupport.closeAllWindows();

			Scene reopened = launch();

			clickId(reopened, "new-game-button");

			FxSupport.fx(() -> {
				assertFalse(markers(reopened, "player-symbol").isEmpty());

				assertTrue(markers(reopened, "player-symbol").stream().noneMatch(Node::isVisible));
			});

		} finally {
			FxSupport.closeAllWindows();
			System.setProperty("user.home", previousHome);
		}
	}

	private Scene launch() throws Exception {
		return FxSupport.fx(() -> {
			Stage stage = new Stage();
			new LudoApplication().start(stage);
			return stage.getScene();
		});
	}

	private void clickId(Scene scene, String id) throws Exception {

		FxSupport.fx(() -> {
			Button button = (Button) scene.getRoot().lookup("#" + id);

			assertNotNull(button, "Missing button: " + id);
			button.fire();
		});

		FxSupport.settle(scene);
	}
}