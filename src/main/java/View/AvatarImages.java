package View;

import Model.GameSetup.PlayerAvatar;
import java.net.URL;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.effect.Effect;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.input.KeyCode;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Window;
import javafx.stage.Stage;
import javafx.stage.Modality;
import javafx.stage.StageStyle;

/** Original animal illustrations, shared by setup, gameplay and final results. */
final class AvatarImages {
    private static final Image SHEET = loadSheet();
    private static final String TILE_STYLE = "-fx-background-radius:12;-fx-border-radius:12;"
            + "-fx-padding:8;-fx-text-fill:#592A42;-fx-font-weight:bold;-fx-cursor:hand;";

    private AvatarImages() {}

    private static Image loadSheet() {
        URL resource = AvatarImages.class.getResource("/images/player-avatars.png");
        if (resource == null) return null;
        try {
            Image image = new Image(resource.toExternalForm());
            return image.isError() || image.getWidth() < 4 || image.getHeight() < 2 ? null : image;
        } catch (RuntimeException e) {
            return null; // Missing artwork must never prevent playing the game.
        }
    }

    static StackPane portrait(PlayerAvatar avatar, double size, String borderColor) {
        PlayerAvatar animal = avatar == null ? PlayerAvatar.GIRAFFE : avatar;
        Node content;
        if (SHEET != null) {
            double cellWidth = SHEET.getWidth() / 4.0;
            double cellHeight = SHEET.getHeight() / 2.0;
            double side = Math.min(cellWidth, cellHeight);
            double x = (animal.ordinal() % 4) * cellWidth + (cellWidth - side) / 2;
            double y = (animal.ordinal() / 4) * cellHeight + (cellHeight - side) / 2;
            ImageView view = new ImageView(SHEET);
            view.setViewport(new Rectangle2D(x, y, side, side));
            view.setFitWidth(size); view.setFitHeight(size); view.setSmooth(true);
            view.setClip(new Circle(size / 2, size / 2, size / 2 - 1));
            content = view;
        } else {
            // A label fallback keeps the optional feature usable if a resource is missing.
            Label initial = new Label(animal.displayName().substring(0, 1));
            initial.setStyle("-fx-font-size:" + Math.round(size * .43)
                    + "px;-fx-font-weight:bold;-fx-text-fill:#592A42;");
            content = initial;
        }
        Circle background = new Circle(size / 2 - 1, Color.web("#F9E5EF"));
        Circle outline = new Circle(size / 2 - 1, Color.TRANSPARENT);
        outline.setStroke(Color.web(borderColor)); outline.setStrokeWidth(2);
        StackPane portrait = new StackPane(background, content, outline);
        portrait.setMinSize(size, size); portrait.setPrefSize(size, size); portrait.setMaxSize(size, size);
        portrait.setAccessibleText(animal.displayName() + " avatar");
        return portrait;
    }

    /** Match the existing GameDialog style rather than the native OS dialog chrome. */
    static Optional<PlayerAvatar> choose(Window owner, PlayerAvatar current) {
        PopupTheme colors = PopupTheme.from(owner);
        Stage popup = new Stage(StageStyle.TRANSPARENT);
        if (owner != null) {
            popup.initOwner(owner);
            popup.initModality(Modality.WINDOW_MODAL);
        } else {
            popup.initModality(Modality.APPLICATION_MODAL);
        }
        popup.setTitle("Choose an animal avatar");
        popup.setResizable(false);

        Label heading = new Label("Choose your animal");
        heading.getStyleClass().add("dialog-heading");
        Label hint = new Label("Your avatar is used for this match only.");
        hint.getStyleClass().add("dialog-description");
        VBox header = new VBox(4, heading, hint);

        PlayerAvatar initial = current == null ? PlayerAvatar.GIRAFFE : current;
        ToggleGroup group = new ToggleGroup();
        GridPane grid = new GridPane();
        grid.setHgap(10); grid.setVgap(10); grid.setAlignment(Pos.CENTER);
        for (PlayerAvatar avatar : PlayerAvatar.values()) {
            ToggleButton tile = new ToggleButton(avatar.displayName());
            tile.setContentDisplay(ContentDisplay.TOP);
            tile.setGraphic(portrait(avatar, 66, "#E8C4D5"));
            tile.setGraphicTextGap(7);
            boolean large = LargeText.isEnabledFor(owner);

            tile.setMinSize(large ? 110 : 101, large ? 118 : 105);
            tile.setPrefSize(large ? 110 : 101, large ? 118 : 105);
            tile.setToggleGroup(group); tile.setUserData(avatar);
            tile.setAccessibleText("Choose " + avatar.displayName());
            tile.setSelected(avatar == initial);
            setTileStyle(tile, colors);
            tile.selectedProperty().addListener((obs, before, after) -> setTileStyle(tile, colors));
            tile.focusedProperty().addListener((obs, before, after) -> setTileStyle(tile, colors));
            tile.setOnAction(event -> { if (!tile.isSelected()) tile.setSelected(true); });
            grid.add(tile, avatar.ordinal() % 4, avatar.ordinal() / 4);
        }

        AtomicReference<PlayerAvatar> result = new AtomicReference<>();
        Button cancel = new Button("Cancel");
        cancel.getStyleClass().add("dialog-secondary-action");
        cancel.setMinSize(112, 42);
        cancel.setCancelButton(true);
        cancel.setOnAction(event -> popup.close());

        Button apply = new Button("Use avatar");
        apply.getStyleClass().add("dialog-action");
        apply.setMinSize(128, 42);
        apply.setDefaultButton(true);
        apply.disableProperty().bind(group.selectedToggleProperty().isNull());
        apply.setOnAction(event -> {
            if (group.getSelectedToggle() == null) return;
            result.set((PlayerAvatar) group.getSelectedToggle().getUserData());
            popup.close();
        });
        UiEffects.interactive(cancel);
        UiEffects.interactive(apply);

        Label selection = new Label(initial.displayName() + " selected");
        selection.setStyle(
                "-fx-font-size:12px;"
                + "-fx-font-weight:bold;"
                + "-fx-text-fill: "
                + colors.muted("#955579") + ";");
        group.selectedToggleProperty().addListener((obs, before, selected) -> {
            if (selected != null) selection.setText(
                    ((PlayerAvatar) selected.getUserData()).displayName() + " selected");
        });
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox actions = new HBox(10, selection, spacer, cancel, apply);
        actions.setAlignment(Pos.CENTER_LEFT);
        actions.setPadding(new Insets(11, 0, 0, 0));

        VBox card = new VBox(15, header, grid, actions);
        card.setPadding(new Insets(23, 25, 22, 25));
        card.getStyleClass().add("game-dialog-card");
        card.setMinWidth(LargeText.isEnabledFor(owner) ? 520 : 484);
        card.setPrefWidth(LargeText.isEnabledFor(owner) ? 520 : 484);

        // The rounded surface and its shadow sit inside transparent padding.
        StackPane root = new StackPane(card);
        root.setPadding(new Insets(24));
        root.setStyle("-fx-background-color:transparent;");
        Scene scene = new Scene(root);
        scene.setFill(Color.TRANSPARENT);
        URL css = AvatarImages.class.getResource("/styles/game-dialog.css");
        if (css == null) throw new IllegalStateException("Missing stylesheet: /styles/game-dialog.css");
        scene.getStylesheets().add(css.toExternalForm());
        GameThemeStyler.apply(
                root,
                GameThemeStyler.themeOf(owner),
                GameThemeStyler.highContrastOf(owner));

        root.setStyle(root.getStyle()
                + "-fx-background-color: transparent;");
        scene.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                popup.close();
                event.consume();
            }
        });
        popup.setScene(scene);
        LargeText.inherit(owner, root);
        ReducedMotion.inherit(owner, root);

        card.setOpacity(0);
        card.setScaleX(0.97);
        card.setScaleY(0.97);
        popup.setOnShown(event -> {
            if (owner != null) {
                popup.setX(owner.getX() + (owner.getWidth() - popup.getWidth()) / 2);
                popup.setY(owner.getY() + (owner.getHeight() - popup.getHeight()) / 2);
            } else {
                popup.centerOnScreen();
            }
            if (ReducedMotion.isEnabledFor(owner)) {

                card.setOpacity(1);
                card.setScaleX(1);
                card.setScaleY(1);

                Platform.runLater(apply::requestFocus);

                return;
            }
            FadeTransition fade = new FadeTransition(Motion.ms(180), card);
            fade.setToValue(1);
            ScaleTransition scale = new ScaleTransition(Motion.ms(180), card);
            scale.setToX(1);
            scale.setToY(1);
            new ParallelTransition(fade, scale).play();
            Platform.runLater(apply::requestFocus);
        });

        Parent ownerRoot = owner != null && owner.getScene() != null
                ? owner.getScene().getRoot() : null;
        Effect previousEffect = ownerRoot == null ? null : ownerRoot.getEffect();
        try {
            if (ownerRoot != null) ownerRoot.setEffect(new GaussianBlur(3.5));
            popup.showAndWait();
        } finally {
            if (ownerRoot != null) ownerRoot.setEffect(previousEffect);
        }
        // Cancel, Escape or window close always leave the previous selection unchanged.
        return Optional.ofNullable(result.get());
    }

    private static void setTileStyle(
            ToggleButton tile, PopupTheme colors) {

        String background = tile.isSelected()
                ? colors.soft("#FCE7F0")
                : colors.surface("#FFFFFF");

        String border = tile.isSelected()
                ? colors.primary("#B9648D")
                : colors.border("#EBD5DF");

        tile.setStyle(
                TILE_STYLE
                + "-fx-background-color: " + background + ";"
                + "-fx-border-color: " + border + ";"
                + "-fx-border-width: 2;"
                + "-fx-text-fill: "
                + colors.text("#592A42") + ";"
                + (tile.isFocused()
                    ? "-fx-effect: dropshadow(gaussian, "
                        + colors.primary("#C989AA")
                        + ", 5, 0.25, 0, 1);"
                    : ""));
    }
}
