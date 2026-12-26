package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import Model.GameDifficulty;
import Model.GameState;
import Model.GameTheme;
import Model.Question;
import Model.QuestionDifficulty;
import Model.QuestionResultEvent;
import Model.SettingsRepository;

import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;

public class HighContrastUiTest {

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

    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed())
                + 0.7152 * linear(color.getGreen())
                + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double value) {
        return value <= 0.04045
                ? value / 12.92
                : Math.pow((value + 0.055) / 1.055, 2.4);
    }

    private static double contrast(String first, String second) {

        double a = luminance(Color.web(first));
        double b = luminance(Color.web(second));

        return (Math.max(a, b) + 0.05)
                / (Math.min(a, b) + 0.05);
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

    @Test
    void disabledModePreservesEveryOriginalTheme() {

        for (GameTheme theme : GameTheme.values()) {
            assertEquals(
                    GameThemePalette.of(theme),
                    GameThemePalette.of(theme, false));
        }
    }

    @Test
    void highContrastPalettesProvideReadableText() {

        for (GameTheme theme : GameTheme.values()) {

            GameThemePalette palette =
                    GameThemePalette.of(theme, true);

            assertTrue(contrast(
                    palette.text(),
                    palette.surface()) >= 4.5);

            assertTrue(contrast(
                    palette.mutedText(),
                    palette.softSurface()) >= 4.5);

            assertTrue(contrast(
                    palette.accentText(),
                    palette.accent()) >= 4.5);

            assertTrue(contrast(
                    palette.grid(),
                    palette.track()) >= 3.0);
        }
    }

    @Test
    void lightAndDarkContrastRemainDistinct() {

        for (GameTheme theme : GameTheme.values()) {

            GameThemePalette palette =
                    GameThemePalette.of(theme, true);

            if (theme == GameTheme.MIDNIGHT) {
                assertEquals("#000000", palette.background());
                assertEquals("#FFFFFF", palette.text());

            } else {
                assertEquals("#FFFFFF", palette.background());
                assertEquals("#111111", palette.text());
            }
        }
    }

    @Test
    void highContrastCanBeEnabledAndDisabled()
            throws Exception {

        FxSupport.fx(() -> {

            StackPane root = new StackPane();
            new Scene(root);

            for (GameTheme theme : GameTheme.values()) {

                GameThemeStyler.apply(root, theme, false);
                String original = root.getStyle();

                GameThemeStyler.apply(root, theme, true);

                assertTrue(root.getStyleClass()
                        .contains("high-contrast-active"));

                GameThemeStyler.apply(root, theme, false);

                assertFalse(root.getStyleClass()
                        .contains("high-contrast-active"));

                assertEquals(original, root.getStyle());
            }
        });
    }

    @Test
    void allBoardDifficultiesSupportHighContrast()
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
                    Scene scene = new Scene(root, 1280, 720);

                    try {
                        GameThemeStyler.apply(root, theme, true);
                        HighContrast.setEnabled(scene, true);

                        root.applyCss();
                        root.layout();

                        Parent board = (Parent) FxSupport.find(
                                root,
                                node -> node instanceof EasyBoardView
                                    || node instanceof AdvancedBoardView)
                                .get(0);

                        Canvas artwork = (Canvas) FxSupport.find(
                                board,
                                node -> node instanceof Canvas)
                                .get(0);

                        assertTrue(containsColor(
                                artwork,
                                Color.web(GameThemePalette
                                        .of(theme, true).track())),
                                theme + " / " + difficulty);

                        HighContrast.setEnabled(scene, false);
                        GameThemeStyler.apply(root, theme, false);

                        assertTrue(containsColor(
                                artwork,
                                Color.web(GameThemePalette
                                        .of(theme).track())));

                    } finally {
                        view.stopTimer();
                        scene.setRoot(new StackPane());
                    }
                }
            }
        });
    }

    @Test
    void diceKeepCorrectValuesWhenContrastChanges()
            throws Exception {

        FxSupport.fx(() -> {

            for (GameTheme theme : GameTheme.values()) {

                DiceView dice = new DiceView(theme);
                Scene scene = new Scene(new StackPane(dice));

                for (int value = 1; value <= 6; value++) {

                    HighContrast.setEnabled(scene, false);
                    dice.setValue(value);

                    HighContrast.setEnabled(scene, true);

                    var pips = FxSupport.find(
                            dice, node -> node instanceof Circle);

                    assertEquals(value, pips.size());

                    for (var node : pips) {
                        assertEquals(
                                Color.web(GameThemePalette
                                        .of(theme, true).text()),
                                ((Circle) node).getFill());
                    }

                    HighContrast.setEnabled(scene, false);

                    String expected =
                            theme == GameTheme.CLASSIC_PASTEL
                                    ? "#63324F"
                                    : GameThemePalette.of(theme).text();

                    for (var node : pips) {
                        assertEquals(
                                Color.web(expected),
                                ((Circle) node).getFill());
                    }
                }
            }
        });
    }

    @Test
    void questionCardsRemainReadableAndPreserveResults()
            throws Exception {

        FxSupport.fx(() -> {

            for (GameTheme theme : GameTheme.values()) {

                PopupTheme colors = new PopupTheme(theme, true);

                Question question = new Question(
                        "contrast-question",
                        "Which answer is correct?",
                        QuestionDifficulty.MEDIUM,
                        List.of("A", "B", "C", "D"),
                        0,
                        "Test source");

                QuestionCardView card =
                        new QuestionCardView(question, colors);

                QuestionResultCardView result =
                        new QuestionResultCardView(colors);

                VBox root = new VBox(card, result);
                new Scene(root);

                root.applyCss();

                Label text = (Label) card.lookup(
                        "#question-card-text");

                assertNotNull(text);

                assertEquals(
                        Color.web(GameThemePalette
                                .of(theme, true).text()),
                        text.getTextFill());

                result.showResult(
                        new QuestionResultEvent(question, 0));

                Label movement = (Label) result.lookup(
                        "#question-result-movement");

                assertEquals("+2 STEPS", movement.getText());

                result.showResult(
                        new QuestionResultEvent(question, 1));

                assertEquals("-2 STEPS", movement.getText());
            }
        });
    }

    @Test
    void settingsApplyAndPersistHighContrast()
            throws Exception {

        String previousHome = System.getProperty("user.home");

        try {
            System.setProperty("user.home", home.toString());

            Scene scene = FxSupport.fx(() -> {

                Stage stage = new Stage();
                new LudoApplication().start(stage);

                Scene current = stage.getScene();

                ((Button) current.getRoot()
                        .lookup("#settings-button")).fire();

                return current;
            });

            FxSupport.settle(scene);

            FxSupport.fx(() -> {

                CheckBox check = (CheckBox) scene.getRoot()
                        .lookup("#accessibility-high-contrast");

                assertNotNull(check);
                assertFalse(check.isSelected());

                check.fire();

                assertTrue(scene.getRoot().getStyleClass()
                        .contains("high-contrast-active"));

                assertTrue(GameThemeStyler.highContrastOf(
                        scene.getWindow()));

                PopupTheme popup =
                        PopupTheme.from(scene.getWindow());

                assertFalse(popup.isClassic());

                assertEquals("#111111",
                        popup.text("#592A42"));
            });

            SettingsRepository repository =
                    new SettingsRepository(
                            home.resolve(".giraffes-ludo")
                                .resolve("settings.properties"));

            assertTrue(repository.load()
                    .accessibility().highContrast());

            FxSupport.closeAllWindows();

            FxSupport.fx(() -> {

                Stage stage = new Stage();

                new LudoApplication().start(stage);

                assertTrue(stage.getScene().getRoot()
                        .getStyleClass()
                        .contains("high-contrast-active"));
            });

        } finally {
            FxSupport.closeAllWindows();
            FxSupport.fx(() -> Motion.setUserFactor(1.0));
            System.setProperty("user.home", previousHome);
        }
    }
}