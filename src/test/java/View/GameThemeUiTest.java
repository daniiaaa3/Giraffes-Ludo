package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Model.GameDifficulty;
import Model.GameState;
import Model.GameTheme;
import Model.Question;
import Model.QuestionDifficulty;
import Model.QuestionResultEvent;
import Model.SettingsRepository;
import Model.SurpriseEvent;

import javafx.application.Platform;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.LinearGradient;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.stage.Window;

public class GameThemeUiTest {

    @TempDir
    Path home;

    private String previousHome;

    @BeforeAll
    static void startToolkit() throws Exception {
        FxSupport.init();
    }

    @BeforeEach
    void isolateUserData() {
        previousHome = System.getProperty("user.home");
        System.setProperty("user.home", home.toString());
    }

    @AfterEach
    void cleanup() throws Exception {
        try {
            FxSupport.closeAllWindows();
            FxSupport.fx(() -> Motion.setUserFactor(1.0));
        } finally {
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

    private Scene openSettings() throws Exception {
        Scene scene = launch();
        clickId(scene, "settings-button");
        return scene;
    }

    private void clickId(Scene scene, String id)
            throws Exception {

        FxSupport.fx(() -> {
            Button button = (Button) scene.getRoot()
                    .lookup("#" + id);

            assertNotNull(button, "Missing button: " + id);
            button.fire();
        });

        FxSupport.settle(scene);
    }

    private ThemePreviewCard card(
            Scene scene, GameTheme theme) {

        String id = "#theme-" + theme.name()
                .toLowerCase(Locale.ROOT)
                .replace('_', '-');

        ThemePreviewCard card =
                (ThemePreviewCard) scene.getRoot().lookup(id);

        assertNotNull(card);
        return card;
    }

    private GameTheme storedTheme() {
        return new SettingsRepository(
                home.resolve(".giraffes-ludo")
                    .resolve("settings.properties"))
                .load().theme();
    }

    private void selectTheme(Scene scene, GameTheme theme)
            throws Exception {

        FxSupport.fx(() -> card(scene, theme).fire());
        FxSupport.settle(scene);
    }

    private void assertActiveTheme(
            Scene scene, GameTheme expected) {

        assertEquals(expected,
                GameThemeStyler.themeOf(scene.getWindow()));
    }

    private void assertThemedBackground(
            Scene scene, GameTheme theme) {

        Region root = (Region) scene.getRoot();

        Color expected = Color.web(
                GameThemePalette.of(theme).background());

        assertNotNull(root.getBackground());

        boolean matching = root.getBackground()
                .getFills().stream()
                .anyMatch(fill ->
                    fill.getFill() instanceof LinearGradient gradient
                    && gradient.getStops().stream()
                        .anyMatch(stop ->
                            expected.equals(stop.getColor())));

        assertTrue(matching,
                "Missing background color for " + theme);
    }

    private static Label labelById(Parent root, String id) {
        return (Label) FxSupport.find(
                root, node -> id.equals(node.getId()))
                .get(0);
    }

    private static boolean containsColor(
            Canvas canvas, Color expected) {

        WritableImage image = canvas.snapshot(null, null);

        for (int y = 8; y < image.getHeight() - 8; y += 8) {
            for (int x = 8; x < image.getWidth() - 8; x += 8) {

                if (expected.equals(
                        image.getPixelReader().getColor(x, y))) {
                    return true;
                }
            }
        }

        return false;
    }

    // 1. Four different preview cards and one default selection.

    @Test
    void fourDifferentThemeCardsAreAvailable()
            throws Exception {

        Scene scene = openSettings();

        FxSupport.fx(() -> {
            Set<Color> previewColors = new HashSet<>();
            int selected = 0;

            for (GameTheme theme : GameTheme.values()) {

                ThemePreviewCard card = card(scene, theme);

                assertEquals(theme, card.getTheme());

                if (card.isThemeSelected()) {
                    selected++;
                }

                Canvas canvas = (Canvas) FxSupport.find(
                        card, node -> node instanceof Canvas)
                        .get(0);

                WritableImage image =
                        canvas.snapshot(null, null);

                previewColors.add(image.getPixelReader()
                        .getColor(105, 20));
            }

            assertEquals(4, previewColors.size());
            assertEquals(1, selected);

            assertTrue(card(scene, GameTheme.CLASSIC_PASTEL)
                    .isThemeSelected());
        });
    }

    // 2. Selecting themes changes the real rendered interface.

    @Test
    void selectingThemesUpdatesAppearanceAndPreferences()
            throws Exception {

        Scene scene = openSettings();

        for (GameTheme theme : GameTheme.values()) {

            selectTheme(scene, theme);

            assertEquals(theme, storedTheme());

            FxSupport.fx(() -> {
                assertActiveTheme(scene, theme);

                for (GameTheme candidate : GameTheme.values()) {
                    assertEquals(candidate == theme,
                            card(scene, candidate)
                                .isThemeSelected());
                }

                if (theme != GameTheme.CLASSIC_PASTEL) {
                    assertThemedBackground(scene, theme);
                }
            });
        }
    }

    // 3. The selected theme survives an application restart.

    @Test
    void themePersistsAfterClosingAndReopening()
            throws Exception {

        Scene scene = openSettings();

        selectTheme(scene, GameTheme.MIDNIGHT);

        FxSupport.closeAllWindows();

        Scene reopened = openSettings();

        FxSupport.fx(() -> {
            assertActiveTheme(reopened, GameTheme.MIDNIGHT);

            assertTrue(card(reopened, GameTheme.MIDNIGHT)
                    .isThemeSelected());

            assertThemedBackground(
                    reopened, GameTheme.MIDNIGHT);
        });
    }

    // 4. Reset restores the original theme.

    @Test
    void resetRestoresClassicPastel()
            throws Exception {

        Scene scene = openSettings();

        String originalStyle = FxSupport.fx(
                () -> scene.getRoot().getStyle());

        selectTheme(scene, GameTheme.OCEAN_BREEZE);

        FxSupport.click(
                scene.getRoot(), "Reset to Defaults");

        FxSupport.settle(scene);

        assertEquals(GameTheme.CLASSIC_PASTEL, storedTheme());

        FxSupport.fx(() -> {
            assertActiveTheme(
                    scene, GameTheme.CLASSIC_PASTEL);

            assertEquals(originalStyle,
                    scene.getRoot().getStyle());

            assertFalse(scene.getRoot().getStyleClass()
                    .contains("game-theme-active"));
        });
    }

    // 5. The theme remains active when navigating between screens.

    @Test
    void themeRemainsActiveAcrossApplicationScreens()
            throws Exception {

        Scene scene = openSettings();

        selectTheme(scene, GameTheme.OCEAN_BREEZE);

        FxSupport.click(
                scene.getRoot(), "Back to Main Menu");

        FxSupport.settle(scene);

        FxSupport.fx(() ->
                assertThemedBackground(
                        scene, GameTheme.OCEAN_BREEZE));

        clickId(scene, "new-game-button");

        FxSupport.fx(() -> {
            assertActiveTheme(
                    scene, GameTheme.OCEAN_BREEZE);

            assertThemedBackground(
                    scene, GameTheme.OCEAN_BREEZE);
        });

        FxSupport.click(scene.getRoot(), "Back to Menu");

        clickId(scene, "how-to-play-button");

        FxSupport.fx(() -> {
            assertActiveTheme(
                    scene, GameTheme.OCEAN_BREEZE);

            assertThemedBackground(
                    scene, GameTheme.OCEAN_BREEZE);

            DiceView dice = (DiceView) FxSupport.find(
                    scene.getRoot(),
                    node -> node instanceof DiceView)
                    .get(0);

            assertTrue(dice.getStyle().contains(
                    GameThemePalette.of(
                            GameTheme.OCEAN_BREEZE).surface()));
        });

        FxSupport.click(scene.getRoot(), "Main menu");

        clickId(scene, "learning-lab-button");

        FxSupport.fx(() -> {
            assertActiveTheme(
                    scene, GameTheme.OCEAN_BREEZE);

            assertThemedBackground(
                    scene, GameTheme.OCEAN_BREEZE);

            assertFalse(FxSupport.find(
                    scene.getRoot(),
                    node -> node instanceof Label label
                            && "Learning Lab".equals(
                                    label.getText()))
                    .isEmpty());
        });
    }

    // 6. All difficulty levels render the selected board theme.

    @Test
    void allDifficultyLevelsUseTheSelectedBoardTheme()
            throws Exception {

        FxSupport.fx(() -> {
            for (GameTheme theme : GameTheme.values()) {

                for (GameDifficulty difficulty :
                        GameDifficulty.values()) {

                    GameState state = GameState.forDifficulty(
                            GameplayFixture.PLAYERS.subList(0, 2),
                            new Random(123),
                            difficulty);

                    GameplayView view =
                            new GameplayView(state, theme);

                    Parent root = view.getRoot();

                    new Scene(root, 1280, 720);

                    GameThemeStyler.apply(root, theme);

                    root.applyCss();
                    root.layout();

                    Parent board = (Parent) FxSupport.find(
                            root,
                            node -> node instanceof EasyBoardView
                                || node instanceof AdvancedBoardView)
                            .get(0);

                    Canvas artwork =
                            (Canvas) FxSupport.find(
                                    board,
                                    node -> node instanceof Canvas)
                                    .get(0);

                    Color track = Color.web(
                            GameThemePalette.of(theme).track());

                    assertTrue(containsColor(artwork, track),
                            theme + " / " + difficulty);

                    assertTrue(containsColor(
                            artwork, Color.web("#E85561")));

                    assertTrue(containsColor(
                            artwork, Color.web("#4A90E2")));
                }
            }
        });
    }

    // 7. Dice keep the correct values and readable pips.

    @Test
    void dicePreserveFacesAndUseThemeColors()
            throws Exception {

        FxSupport.fx(() -> {
            for (GameTheme theme : GameTheme.values()) {

                DiceView dice = new DiceView(theme);

                new Scene(new StackPane(dice));

                String pipColor =
                        theme == GameTheme.CLASSIC_PASTEL
                            ? "#63324F"
                            : GameThemePalette.of(theme).text();

                for (int value = 1; value <= 6; value++) {

                    dice.setValue(value);

                    List<javafx.scene.Node> pips =
                            FxSupport.find(dice,
                                    node -> node instanceof Circle);

                    assertEquals(value, pips.size());

                    for (var node : pips) {
                        assertEquals(
                                Color.web(pipColor),
                                ((Circle) node).getFill());
                    }
                }
            }
        });
    }

    // 8. Question and surprise cards have readable themed text.

    @Test
    void animatedCardsUseThemeColorsAndPreserveResults()
            throws Exception {

        FxSupport.fx(() -> {
            GameTheme theme = GameTheme.MIDNIGHT;
            PopupTheme colors = new PopupTheme(theme);

            Question question = new Question(
                    "theme-question",
                    "Which answer is correct?",
                    QuestionDifficulty.MEDIUM,
                    List.of("A", "B", "C", "D"),
                    0,
                    "Test source");

            QuestionCardView questionCard =
                    new QuestionCardView(question, colors);

            SurpriseCardView surprise =
                    new SurpriseCardView(
                            SurpriseEvent.ULTRABOOST_BONUS_TURN,
                            "An extra roll.",
                            colors);

            QuestionResultCardView correct =
                    new QuestionResultCardView(colors);

            QuestionResultCardView wrong =
                    new QuestionResultCardView(colors);

            correct.showResult(
                    new QuestionResultEvent(question, 0));

            wrong.showResult(
                    new QuestionResultEvent(question, 1));

            VBox root = new VBox(
                    questionCard, surprise, correct, wrong);

            new Scene(root);

            root.applyCss();

            Color expected = Color.web(
                    GameThemePalette.of(theme).text());

            assertEquals(expected,
                    labelById(questionCard, "question-card-text")
                            .getTextFill());

            assertTrue(labelById(
                    surprise, "surprise-card-message")
                    .getStyle()
                    .contains(GameThemePalette.of(theme).text()));

            assertEquals("+2 STEPS",
                    labelById(correct, "question-result-movement")
                            .getText());

            assertEquals("-2 STEPS",
                    labelById(wrong, "question-result-movement")
                            .getText());

            assertNotEquals(
                    labelById(correct, "question-result-title")
                            .getTextFill(),
                    labelById(wrong, "question-result-title")
                            .getTextFill());
        });
    }

    // 9. A real modal dialog inherits the owner's theme.

    @Test
    void modalDialogInheritsSelectedTheme()
            throws Exception {

        Scene scene = launch();

        FxSupport.fx(() ->
                GameThemeStyler.apply(
                        scene.getRoot(),
                        GameTheme.SAFARI_ADVENTURE));

        FxSupport.fx(() -> {
            Platform.runLater(() ->
                    GameDialog.showInfo(
                            scene.getWindow(),
                            "Theme test",
                            "Dialog appearance test."));
        });

        try {
            FxSupport.waitUntil(
                    "themed information dialog",
                    () -> FxSupport.dialogHasButton(
                            scene.getWindow(), "Got It"),
                    5000);

            FxSupport.fx(() -> {
                Window dialog = Window.getWindows().stream()
                        .filter(window ->
                                window != scene.getWindow()
                                && window.isShowing()
                                && window.getScene() != null)
                        .findFirst()
                        .orElseThrow();

                Parent root = dialog.getScene().getRoot();

                root.applyCss();

                assertEquals(GameTheme.SAFARI_ADVENTURE,
                        GameThemeStyler.themeOf(dialog));

                Region card = (Region) FxSupport.find(
                        root,
                        node -> node.getStyleClass()
                                .contains("game-dialog-card"))
                        .get(0);

                assertTrue(card.getBackground()
                        .getFills().stream()
                        .anyMatch(fill ->
                                Color.web(GameThemePalette.of(
                                        GameTheme.SAFARI_ADVENTURE)
                                        .surface())
                                .equals(fill.getFill())));
            });

        } finally {
            FxSupport.closeDialogs("Got It");
        }
    }
}