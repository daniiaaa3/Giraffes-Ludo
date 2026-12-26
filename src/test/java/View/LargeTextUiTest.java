package View;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import Model.GameTheme;
import Model.SettingsRepository;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.Window;

public class LargeTextUiTest {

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

    @Test
    void largeTextIsDisabledByDefault() throws Exception {

        FxSupport.fx(() -> {

            Label label = new Label("Example");

            label.setStyle("-fx-font-size: 15px;");

            StackPane root = new StackPane(label);
            Scene scene = new Scene(root);

            root.applyCss();

            assertFalse(LargeText.isEnabled(scene));

            assertEquals(
                    15.0, label.getFont().getSize(), 0.1);
        });
    }

    @Test
    void labelsButtonsAndInputsGrowByTwentyPercent()
            throws Exception {

        FxSupport.fx(() -> {

            Label label = new Label("Player");

            Button button = new Button("Start Game");

            TextField input = new TextField("Nay");

            label.setStyle("-fx-font-size: 15px;");
            button.setStyle("-fx-font-size: 15px;");
            input.setStyle("-fx-font-size: 15px;");

            VBox root = new VBox(label, button, input);
            Scene scene = new Scene(root);

            root.applyCss();

            LargeText.setEnabled(scene, true);

            root.applyCss();

            assertEquals(
                    18.0, label.getFont().getSize(), 0.1);

            assertEquals(
                    18.0, button.getFont().getSize(), 0.1);

            assertEquals(
                    18.0, input.getFont().getSize(), 0.1);
        });
    }

    @Test
    void repeatedActivationDoesNotMultiplyFontSize()
            throws Exception {

        FxSupport.fx(() -> {

            Label label = new Label("Example");

            String original = "-fx-font-size: 20px;";

            label.setStyle(original);

            StackPane root = new StackPane(label);
            Scene scene = new Scene(root);

            root.applyCss();

            for (int i = 0; i < 5; i++) {

                LargeText.setEnabled(scene, true);
                LargeText.setEnabled(scene, true);

                root.applyCss();

                assertEquals(
                        24.0, label.getFont().getSize(), 0.1);

                LargeText.setEnabled(scene, false);

                root.applyCss();

                assertEquals(
                        20.0, label.getFont().getSize(), 0.1);

                assertEquals(original, label.getStyle());
            }
        });
    }

    @Test
    void largeTextIsIndependentBetweenScenes()
            throws Exception {

        FxSupport.fx(() -> {

            Label first = new Label("First");
            Label second = new Label("Second");

            first.setStyle("-fx-font-size: 15px;");
            second.setStyle("-fx-font-size: 15px;");

            StackPane root1 = new StackPane(first);
            StackPane root2 = new StackPane(second);

            Scene scene1 = new Scene(root1);
            Scene scene2 = new Scene(root2);

            root1.applyCss();
            root2.applyCss();

            LargeText.setEnabled(scene1, true);

            root1.applyCss();
            root2.applyCss();

            assertTrue(LargeText.isEnabled(scene1));
            assertFalse(LargeText.isEnabled(scene2));

            assertEquals(
                    18.0, first.getFont().getSize(), 0.1);

            assertEquals(
                    15.0, second.getFont().getSize(), 0.1);

            scene1.setRoot(new StackPane());

            assertEquals(
                    "-fx-font-size: 15px;",
                    first.getStyle());

            assertFalse(root1.getStyleClass()
                    .contains("large-text-active"));
        });
    }

    @Test
    void dynamicControlsAndStyleChangesRemainEnlarged()
            throws Exception {

        VBox root = FxSupport.fx(() -> {

            VBox container = new VBox();

            Stage stage = new Stage();

            Scene scene = new Scene(container, 500, 300);

            stage.setScene(scene);
            stage.show();

            LargeText.setEnabled(scene, true);

            return container;
        });

        Label label = FxSupport.fx(() -> {

            Label dynamic = new Label("New content");

            dynamic.setStyle("-fx-font-size: 15px;");

            root.getChildren().add(dynamic);

            Platform.requestNextPulse();

            return dynamic;
        });

        FxSupport.waitUntil(
                "New control is enlarged",
                () -> Math.abs(
                        label.getFont().getSize() - 18.0) < 0.1,
                5000);

        String newStyle =
                "-fx-font-size: 20px; -fx-text-fill: red;";

        FxSupport.fx(() -> {

            label.setStyle(newStyle);

            Platform.requestNextPulse();
        });

        FxSupport.waitUntil(
                "Updated control stays enlarged",
                () -> Math.abs(
                        label.getFont().getSize() - 24.0) < 0.1,
                5000);

        FxSupport.fx(() -> {

            LargeText.setEnabled(root.getScene(), false);

            root.applyCss();

            assertEquals(
                    20.0, label.getFont().getSize(), 0.1);

            assertEquals(newStyle, label.getStyle());
        });
    }

    @Test
    void largeTextAndHighContrastCanWorkTogether()
            throws Exception {

        FxSupport.fx(() -> {

            Label label = new Label("Accessible text");

            label.setStyle("-fx-font-size: 15px;");

            StackPane root = new StackPane(label);

            Scene scene = new Scene(root);

            for (GameTheme theme : GameTheme.values()) {

                GameThemeStyler.apply(root, theme, true);

                LargeText.setEnabled(scene, true);

                root.applyCss();

                assertTrue(root.getStyleClass()
                        .contains("high-contrast-active"));

                assertTrue(root.getStyleClass()
                        .contains("large-text-active"));

                assertEquals(
                        18.0, label.getFont().getSize(), 0.1);

                LargeText.setEnabled(scene, false);

                root.applyCss();

                assertEquals(
                        15.0, label.getFont().getSize(), 0.1);

                assertTrue(root.getStyleClass()
                        .contains("high-contrast-active"));
            }
        });
    }

    @Test
    void realGameDialogInheritsLargeText()
            throws Exception {

        Stage owner = FxSupport.fx(() -> {

            Stage stage = new Stage();

            Scene scene =
                    new Scene(new StackPane(), 700, 500);

            stage.setScene(scene);
            stage.show();

            LargeText.setEnabled(scene, true);

            return stage;
        });

        FxSupport.fx(() -> {

            Platform.runLater(() ->
                    GameDialog.showInfo(
                            owner,
                            "Large text test",
                            "Accessible dialog."));
        });

        try {

            FxSupport.waitUntil(
                    "Dialog opened",
                    () -> FxSupport.dialogHasButton(
                            owner, "Got It"),
                    5000);

            FxSupport.fx(() -> {

                Window popup = Window.getWindows().stream()
                        .filter(window ->
                                window != owner
                                && window.isShowing()
                                && window.getScene() != null)
                        .findFirst()
                        .orElseThrow();

                assertTrue(LargeText.isEnabled(
                        popup.getScene()));

                assertTrue(popup.getScene().getRoot()
                        .getStyleClass()
                        .contains("large-text-active"));
            });

        } finally {
            FxSupport.closeDialogs("Got It");
        }
    }

    @Test
    void largeTextPreferencePersistsAfterRestart()
            throws Exception {

        String previousHome =
                System.getProperty("user.home");

        try {

            System.setProperty(
                    "user.home", home.toString());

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
                        .lookup("#accessibility-large-text");

                assertNotNull(check);

                assertFalse(check.isSelected());

                check.fire();

                assertTrue(LargeText.isEnabled(scene));
            });

            SettingsRepository repository =
                    new SettingsRepository(
                            home.resolve(".giraffes-ludo")
                                .resolve("settings.properties"));

            assertTrue(repository.load()
                    .accessibility().largeText());

            FxSupport.closeAllWindows();

            FxSupport.fx(() -> {

                Stage stage = new Stage();

                new LudoApplication().start(stage);

                assertTrue(
                        LargeText.isEnabled(stage.getScene()));
            });

        } finally {

            FxSupport.closeAllWindows();

            FxSupport.fx(() -> Motion.setUserFactor(1.0));

            System.setProperty("user.home", previousHome);
        }
    }
}