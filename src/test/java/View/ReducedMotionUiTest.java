package View;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import Model.AccessibilitySettings;
import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameSettings;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.MovePathPreview;
import Model.MoveResult;
import Model.Piece;
import Model.SettingsRepository;
import Model.SurpriseEvent;

import javafx.animation.Animation;
import javafx.animation.ScaleTransition;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;

public class ReducedMotionUiTest {

    @TempDir
    Path home;

    private static final PlayerEntry RED =
            new PlayerEntry("Red", PlayerColor.RED);

    private static final PlayerEntry GREEN =
            new PlayerEntry("Green", PlayerColor.GREEN);

    @BeforeAll
    static void initializeJavaFx() throws Exception {
        FxSupport.init();
    }

    @AfterEach
    void cleanup() throws Exception {
        FxSupport.closeAllWindows();
    }

    // -------------------------------------------------
    // Accessibility preference
    // -------------------------------------------------

    @Test
    void reducedMotionIsDisabledByDefaultAndSceneIndependent()
            throws Exception {

        FxSupport.fx(() -> {

            Scene first = new Scene(new StackPane());
            Scene second = new Scene(new StackPane());

            double speed = Motion.speed();
            double factor = Motion.userFactor();

            assertFalse(ReducedMotion.isEnabled(first));
            assertFalse(ReducedMotion.isEnabled(second));

            ReducedMotion.setEnabled(first, true);

            assertTrue(ReducedMotion.isEnabled(first));
            assertTrue(
                    ReducedMotion.isEnabled(first.getRoot()));

            assertFalse(ReducedMotion.isEnabled(second));

            assertEquals(speed, Motion.speed(), 0.001);
            assertEquals(factor, Motion.userFactor(), 0.001);

            ReducedMotion.setEnabled(first, false);

            assertFalse(ReducedMotion.isEnabled(first));
        });
    }

    @Test
    void decorativeAnimationsStopAndRestoreStaticAppearance()
            throws Exception {

        FxSupport.fx(() -> {

            StackPane target = new StackPane();
            StackPane root = new StackPane(target);

            Scene scene = new Scene(root);

            ReducedMotion.setEnabled(scene, true);

            target.setOpacity(0.3);
            target.setTranslateY(20);
            target.setScaleX(1.4);
            target.setScaleY(1.4);

            ScaleTransition animation =
                    new ScaleTransition(
                            Duration.seconds(4), target);

            animation.setFromX(1);
            animation.setFromY(1);
            animation.setToX(1.5);
            animation.setToY(1.5);
            animation.setCycleCount(Animation.INDEFINITE);

            ReducedMotion.playDecorative(target, animation);

            assertEquals(
                    Animation.Status.STOPPED,
                    animation.getStatus());

            assertEquals(1.0, target.getOpacity(), 0.001);
            assertEquals(0.0, target.getTranslateY(), 0.001);
            assertEquals(1.0, target.getScaleX(), 0.001);
            assertEquals(1.0, target.getScaleY(), 0.001);

            ReducedMotion.setEnabled(scene, false);

            assertEquals(
                    Animation.Status.RUNNING,
                    animation.getStatus());

            ReducedMotion.setEnabled(scene, true);

            assertEquals(
                    Animation.Status.STOPPED,
                    animation.getStatus());

            assertEquals(1.0, target.getScaleX(), 0.001);
            assertEquals(1.0, target.getScaleY(), 0.001);

            root.getChildren().clear();
        });
    }

    @Test
    void popupInheritsReducedMotionFromOwner()
            throws Exception {

        FxSupport.fx(() -> {

            Stage owner = new Stage();

            Scene ownerScene = new Scene(new StackPane());

            owner.setScene(ownerScene);

            ReducedMotion.setEnabled(ownerScene, true);

            StackPane popup = new StackPane();

            ReducedMotion.inherit(owner, popup);

            Scene popupScene = new Scene(popup);

            assertTrue(
                    ReducedMotion.isEnabled(popupScene));

            assertTrue(
                    ReducedMotion.isEnabled(popup));

            owner.close();
        });
    }

    // -------------------------------------------------
    // Dice
    // -------------------------------------------------

    @Test
    void reducedMotionDisplaysFinalDiceValueImmediately()
            throws Exception {

        AtomicInteger completed = new AtomicInteger();

        DiceView die = FxSupport.fx(() -> {

            DiceView view = new DiceView();

            Scene scene = new Scene(new StackPane(view));

            ReducedMotion.setEnabled(scene, true);

            view.setValue(1);

            view.animateRoll(6, completed::incrementAndGet);

            assertEquals(6,
                    FxSupport.find(
                            view,
                            node -> node instanceof Circle)
                            .size());

            assertEquals(0.0, view.getRotate(), 0.001);

            assertTrue(view.isRolling());

            assertEquals(0, completed.get());

            // A second roll must not interrupt the first.
            view.animateRoll(3, completed::incrementAndGet);

            return view;
        });

        FxSupport.waitUntil(
                "reduced motion dice completed",
                () -> !die.isRolling()
                        && completed.get() == 1,
                5000);

        FxSupport.fx(() -> {

            assertEquals(1, completed.get());

            assertEquals(6,
                    FxSupport.find(
                            die,
                            node -> node instanceof Circle)
                            .size());

            assertEquals(0.0, die.getRotate(), 0.001);
        });
    }

    // -------------------------------------------------
    // Gameplay
    // -------------------------------------------------

    @Test
    void reducedMotionPreservesRealGameplayAndLegalMoves()
            throws Exception {

        GameplayFixture game = new GameplayFixture(
                GameplayFixture.firstSeat(),
                new GameplayFixture.ScriptedRandom(6),
                2);

        try {

            FxSupport.fx(() ->
                    ReducedMotion.setEnabled(game.scene, true));

            assertEquals(6, game.roll());

            FxSupport.waitUntil(
                    "legal pieces highlighted",
                    () -> game.state.isAwaitingMove()
                            && !game.highlightedCircles().isEmpty(),
                    5000);

            game.clickHighlighted(0);

            game.waitIdle();

            FxSupport.fx(() -> {

                long released = game.state
                        .getPieces(game.state.getPlayers().get(0))
                        .stream()
                        .filter(piece -> !piece.isInCastle())
                        .count();

                assertEquals(1, released);

                assertEquals(
                        game.expected(),
                        game.displayed());

                assertFalse(game.view.isAnimating());

                assertEquals(0,
                        game.view.getPieceReactions()
                                .animations().runningCount());
            });

        } finally {

            FxSupport.fx(() -> {
                game.view.stopTimer();
                game.scene.setRoot(new StackPane());
            });
        }
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void captureCompletesCorrectlyWithoutMovementAnimation(
            GameDifficulty difficulty) throws Exception {

        GameState state = GameState.forDifficulty(
                List.of(RED, GREEN),
                new Random(17),
                difficulty);

        Piece mover = state.getPieces(RED).get(0);
        Piece victim = state.getPieces(GREEN).get(0);

        List<BoardCell> redPath =
                state.getBoardTopology()
                        .getPlayerPath(PlayerColor.RED);

        List<BoardCell> greenPath =
                state.getBoardTopology()
                        .getPlayerPath(PlayerColor.GREEN);

        int target = java.util.stream.IntStream
                .range(3, redPath.size() - 9)
                .filter(i ->
                        !state.isProtectedSquare(redPath.get(i)))
                .filter(i ->
                        greenPath.indexOf(redPath.get(i)) >= 0
                        && greenPath.indexOf(redPath.get(i))
                                < greenPath.size() - 6)
                .findFirst()
                .orElseThrow();

        BoardCell landing = redPath.get(target);

        place(mover, target - 3);
        place(victim, greenPath.indexOf(landing));

        GameplayView view = FxSupport.fx(() ->
                new GameplayView(state));

        Scene scene = FxSupport.fx(() -> {

            Scene s = new Scene(
                    view.getRoot(), 1280, 720);

            ReducedMotion.setEnabled(s, true);

            view.updateBoard(state);

            return s;
        });

        AtomicInteger completed = new AtomicInteger();

        try {

            FxSupport.settle(scene);

            FxSupport.fx(() -> {

                MoveResult move =
                        state.moveForward(mover, 3);

                assertSame(
                        victim,
                        move.captured().orElseThrow());

                assertTrue(victim.isInCastle());

                view.animatePieceMove(
                        state,
                        move,
                        completed::incrementAndGet);
            });

            FxSupport.waitUntil(
                    "capture completed without movement",
                    () -> !view.isAnimating()
                            && completed.get() == 1,
                    5000);

            FxSupport.fx(() -> {

                assertEquals(target, mover.getProgress());

                assertTrue(victim.isInCastle());

                assertEquals(1,
                        countAt(
                                scene,
                                landing,
                                PlayerColor.RED));

                assertEquals(0,
                        countAt(
                                scene,
                                landing,
                                PlayerColor.GREEN));

                assertEquals(1, completed.get());

                assertEquals(0,
                        view.getPieceReactions()
                                .animations().runningCount());
            });

        } finally {

            FxSupport.fx(() -> {
                view.stopTimer();
                scene.setRoot(new StackPane());
            });
        }
    }

    // -------------------------------------------------
    // Move preview
    // -------------------------------------------------

    @Test
    void movePreviewAppearsImmediatelyWithoutChangingModel()
            throws Exception {

        FxSupport.fx(() -> {

            GameState game = GameState.forDifficulty(
                    List.of(RED, GREEN),
                    GameplayFixture.firstSeat(),
                    GameDifficulty.EASY);

            PlayerEntry player = game.getActivePlayer();

            Piece piece = game.getPieces(player).get(0);

            int entry = game.getEntrySteps(player.color());

            Method placeAt = GameState.class.getDeclaredMethod(
                    "placeAt", Piece.class, int.class);

            placeAt.setAccessible(true);

            placeAt.invoke(game, piece, entry + 1);

            game.recordRoll(player, 2);

            int before = piece.getProgress();

            MovePathPreview preview =
                    MovePathPreview.forPiece(game, piece)
                            .orElseThrow();

            MovePreviewLayer layer =
                    new MovePreviewLayer(600, 15);

            Scene scene = new Scene(new StackPane(layer));

            ReducedMotion.setEnabled(scene, true);

            layer.show(preview);

            List<Node> markers = FxSupport.find(
                    layer,
                    node -> node.getStyleClass()
                            .contains("move-preview-cell"));

            assertEquals(2, markers.size());

            assertTrue(markers.stream()
                    .allMatch(node ->
                            node.getOpacity() == 1.0));

            assertTrue(layer.isMouseTransparent());

            assertEquals(before, piece.getProgress());

            assertTrue(game.isAwaitingMove());

            assertEquals(2, game.getPendingRoll());

            layer.clear();

            assertTrue(layer.getChildren().isEmpty());

            return null;
        });
    }

    // -------------------------------------------------
    // Expressive pieces
    // -------------------------------------------------

    @Test
    void reactionsRemainAvailableWithoutDecorativeEffects()
            throws Exception {

        FxSupport.fx(() -> {

            GameState state = GameState.forDifficulty(
                    List.of(RED, GREEN),
                    new Random(17),
                    GameDifficulty.EASY);

            GameplayView view = new GameplayView(state);

            Scene scene = new Scene(
                    view.getRoot(), 1280, 720);

            ReducedMotion.setEnabled(scene, true);

            view.updateBoard(state);

            scene.getRoot().applyCss();
            scene.getRoot().layout();

            try {

                Piece piece = state.getPieces(RED).get(0);

                PieceReactionManager manager =
                        view.getPieceReactions();

                int before = manager.playedCount(
                        PieceReaction.HOME_VICTORY);

                manager.react(
                        piece,
                        PieceReaction.HOME_VICTORY);

                assertEquals(before + 1,
                        manager.playedCount(
                                PieceReaction.HOME_VICTORY));

                assertEquals(
                        PieceReaction.HOME_VICTORY,
                        manager.activeReaction(piece));

                assertEquals(0,
                        manager.animations().runningCount());

            } finally {

                view.stopTimer();

                scene.setRoot(new StackPane());
            }
        });
    }

    // -------------------------------------------------
    // Surprise cards
    // -------------------------------------------------

    @Test
    void surpriseCardRevealsImmediatelyAndOnlyOnce()
            throws Exception {

        FxSupport.fx(() -> {

            SurpriseCardView card =
                    new SurpriseCardView(
                            SurpriseEvent.DIRECT_TO_FINISH,
                            "The piece goes directly to the finish!");

            Scene scene = new Scene(new StackPane(card));

            ReducedMotion.setEnabled(scene, true);

            AtomicInteger completed = new AtomicInteger();

            assertFalse(card.isRevealed());

            card.playReveal(completed::incrementAndGet);

            assertTrue(card.isRevealed());

            assertFalse(card.isRevealing());

            assertEquals(1, completed.get());

            assertEquals(1.0, card.getScaleX(), 0.001);

            assertFalse(
                    findNode(card, "surprise-card-back")
                            .isVisible());

            assertTrue(
                    findNode(card, "surprise-card-front")
                            .isVisible());

            card.playReveal(completed::incrementAndGet);

            assertEquals(1, completed.get());
        });
    }

    // -------------------------------------------------
    // Settings persistence
    // -------------------------------------------------

    @Test
    void reducedMotionPreferenceIsAppliedAfterRestart()
            throws Exception {

        String previousHome =
                System.getProperty("user.home");

        double previousFactor = Motion.userFactor();

        try {

            System.setProperty("user.home", home.toString());

            SettingsRepository repository =
                    new SettingsRepository(
                            home.resolve(".giraffes-ludo")
                                    .resolve("settings.properties"));

            repository.save(
                    GameSettings.defaults().withAccessibility(
                            AccessibilitySettings.defaults()
                                    .withReducedMotion(true)));

            Scene scene = launch();

            FxSupport.fx(() -> {

                assertTrue(
                        ReducedMotion.isEnabled(scene));

                Button settings = (Button) scene.getRoot()
                        .lookup("#settings-button");

                assertNotNull(settings);

                settings.fire();
            });

            FxSupport.settle(scene);

            FxSupport.fx(() -> {

                CheckBox reducedMotion =
                        (CheckBox) scene.getRoot()
                                .lookup(
                                    "#accessibility-reduced-motion");

                assertNotNull(reducedMotion);

                assertTrue(reducedMotion.isSelected());

                reducedMotion.fire();

                assertFalse(
                        ReducedMotion.isEnabled(scene));
            });

            assertFalse(repository.load()
                    .accessibility().reducedMotion());

            FxSupport.closeAllWindows();

            Scene reopened = launch();

            FxSupport.fx(() ->
                    assertFalse(
                            ReducedMotion.isEnabled(reopened)));

        } finally {

            FxSupport.closeAllWindows();

            FxSupport.fx(() ->
                    Motion.setUserFactor(previousFactor));

            System.setProperty("user.home", previousHome);
        }
    }

    // -------------------------------------------------
    // Test helpers
    // -------------------------------------------------

    private static Scene launch() throws Exception {

        return FxSupport.fx(() -> {

            Stage stage = new Stage();

            new LudoApplication().start(stage);

            return stage.getScene();
        });
    }

    private static Node findNode(Node root, String id) {

        return FxSupport.find(
                root,
                node -> id.equals(node.getId()))
                .stream()
                .findFirst()
                .orElseThrow();
    }

    private static void place(Piece piece, int progress)
            throws Exception {

        Method method = Piece.class.getDeclaredMethod(
                "moveTo",
                int.class,
                Piece.State.class);

        method.setAccessible(true);

        method.invoke(piece, progress, Piece.State.TRACK);
    }

    private static long countAt(
            Scene scene,
            BoardCell cell,
            PlayerColor color) {

        return FxSupport.find(scene.getRoot(), node -> {

            if (!(node instanceof Circle circle)
                    || !(circle.getParent()
                            instanceof GridPane group)
                    || !("pieces".equals(group.getUserData())
                    || "advanced-pieces".equals(
                            group.getUserData()))) {

                return false;
            }

            Node square = group.getParent();

            Integer row = GridPane.getRowIndex(square);
            Integer col = GridPane.getColumnIndex(square);

            return cell.row() == (row == null ? 0 : row)
                    && cell.col() == (col == null ? 0 : col)
                    && color.name().equals(
                            GameplayFixture.colorOf(circle));

        }).size();
    }
}