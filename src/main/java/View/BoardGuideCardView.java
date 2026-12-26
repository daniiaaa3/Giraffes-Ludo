package View;

import Model.BoardGuide.GuideInfo;
import Model.BoardGuide.Kind;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Displays a compact explanation of a board square.
 *
 * MVC Component: View
 */
public final class BoardGuideCardView extends VBox {

    private record CardDesign(
            String accent,
            String background,
            String symbol) {
    }

    public BoardGuideCardView(
            GuideInfo info, Runnable onClose) {

        this(info, onClose, PopupTheme.classic());
    }

    public BoardGuideCardView(
            GuideInfo info, Runnable onClose,
            PopupTheme colors) {

        CardDesign original = designFor(info.kind());

        CardDesign design = new CardDesign(
                colors.semanticAccent(original.accent()),
                colors.semanticBackground(original.background()),
                original.symbol());

        setId("board-guide-card");

        setSpacing(12);
        setPadding(new Insets(16));

        setPrefWidth(280);
        setMinWidth(280);
        setMaxWidth(280);

        setStyle(
                "-fx-background-color: "
                + design.background() + ";"
                + "-fx-background-radius: 18;"
                + "-fx-border-color: "
                + design.accent() + ";"
                + "-fx-border-radius: 18;"
                + "-fx-border-width: 1.5;");

        setEffect(new DropShadow(
                16, Color.web(design.accent(), 0.22)));

        Label symbol = new Label(design.symbol());

        symbol.setAlignment(Pos.CENTER);

        symbol.setMinSize(40, 40);
        symbol.setPrefSize(40, 40);
        symbol.setMaxSize(40, 40);

        symbol.setStyle(
                "-fx-background-color: "
                        + colors.surface("#FFFFFF") + ";"
                + "-fx-background-radius: 50;"
                + "-fx-font-size: 23;"
                + "-fx-text-fill: "
                + design.accent() + ";");

        Label title = new Label(info.title());

        title.setId("board-guide-title");
        title.setWrapText(true);
        title.setMaxWidth(Double.MAX_VALUE);

        title.setStyle(
                "-fx-font-size: 16;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: "
                + design.accent() + ";");

        HBox.setHgrow(title, Priority.ALWAYS);

        Button close = new Button("×");

        close.setId("board-guide-close");

        close.setAccessibleText("Close board guide");

        close.setStyle(
                "-fx-background-color: transparent;"
                + "-fx-font-size: 19;"
                + "-fx-text-fill: "
                + design.accent() + ";"
                + "-fx-cursor: hand;");

        close.setOnAction(event -> onClose.run());

        HBox header = new HBox(
                10, symbol, title, close);

        header.setAlignment(Pos.CENTER_LEFT);

        Label description =
                new Label(info.description());

        description.setId("board-guide-description");

        description.setWrapText(true);
        description.setMaxWidth(Double.MAX_VALUE);

        description.setStyle(
                "-fx-font-size: 13;"
                        + "-fx-text-fill: " + colors.text("#51404B") + ";");

        getChildren().addAll(header, description);
    }

    public void playReveal() {
        if (ReducedMotion.isEnabled(this)) {

            setOpacity(1);
            setScaleX(1);
            setScaleY(1);

            return;
        }

        FadeTransition fade =
                new FadeTransition(Motion.ms(160), this);

        fade.setFromValue(0);
        fade.setToValue(1);

        ScaleTransition scale =
                new ScaleTransition(Motion.ms(160), this);

        scale.setFromX(0.95);
        scale.setFromY(0.95);
        scale.setToX(1);
        scale.setToY(1);

        new ParallelTransition(fade, scale).play();
    }

    private CardDesign designFor(Kind kind) {

        return switch (kind) {

            case SAFE -> new CardDesign(
                    "#267651", "#E4F5EB", "★");

            case QUESTION -> new CardDesign(
                    "#3868C5", "#E3EDF9", "?");

            case SURPRISE -> new CardDesign(
                    "#9D498A", "#F8E5F4", "🎁");

            case DOUBLE_BLOCK -> new CardDesign(
                    "#8752AE", "#F1E7F9", "▣");

            case CASTLE -> new CardDesign(
                    "#B97743", "#FFF0DE", "⌂");

            case START -> new CardDesign(
                    "#B75A82", "#FBE8F0", "#");

            case HOME_PATH -> new CardDesign(
                    "#528E9B", "#E5F4F6", "➜");

            case FINISH -> new CardDesign(
                    "#AA841C", "#FFF4D5", "🏁");
        };
    }
}
