package View;

import javafx.animation.ScaleTransition;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;

/**
 * Helpers for the shared visual theme (see {@code styles/theme.css}): style
 * classes instead of per-screen inline colours, so every screen gets the
 * same cards, buttons, hover and focus states.
 *
 * MVC Component: View.
 */
final class Theme {

    static final String PLUM = "#4B2542";
    static final String ROSE = "#A66C87";

    private Theme() {
    }

    static <T extends Node> T styled(T node, String... classes) {
        node.getStyleClass().addAll(classes);
        return node;
    }

    static Label label(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().add(styleClass);
        return label;
    }

    static Label chip(String text, String colourClass) {
        Label chip = new Label(text);
        chip.getStyleClass().addAll("pg-chip", colourClass);
        return chip;
    }

    static Button primary(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("pg-btn-primary");
        lift(button, 1.03);
        return button;
    }

    static Button secondary(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("pg-btn-secondary");
        lift(button, 1.02);
        return button;
    }

    static Button ghost(String text) {
        Button button = new Button(text);
        button.getStyleClass().add("pg-btn-ghost");
        return button;
    }

    /** A gentle grow-on-hover and press-in animation. */
    static void lift(ButtonBase control, double hoverScale) {
        control.hoverProperty().addListener((o, was, hovered) ->
                scale(control, hovered && !control.isDisabled() ? hoverScale : 1.0));
        control.pressedProperty().addListener((o, was, pressed) ->
                scale(control, pressed ? 0.975
                        : control.isHover() ? hoverScale : 1.0));
    }

    static void scale(Node node, double target) {
        if (ReducedMotion.isEnabled(node)) {
            node.setScaleX(1.0);
            node.setScaleY(1.0);
            return;
        }
        ScaleTransition animation = new ScaleTransition(Motion.ms(130), node);
        animation.setToX(target);
        animation.setToY(target);
        animation.play();
    }

    static void fixedSize(Region region, double width, double height) {
        region.setMinSize(width, height);
        region.setPrefSize(width, height);
        region.setMaxSize(width, height);
    }
}
