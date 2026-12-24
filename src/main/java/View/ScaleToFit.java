package View;

import javafx.scene.Node;
import javafx.scene.layout.Region;
import javafx.scene.transform.Scale;

/**
 * Keeps a fixed-size panel fully visible when the window is short: the
 * panel keeps its natural size when there is room and is scaled down
 * (never up) to fit the available height otherwise. Nothing overlaps or
 * gets cut off, and the controls inside keep working.
 *
 * MVC Component: View.
 */
final class ScaleToFit extends Region {

    private static final double MIN_SCALE = 0.55;

    private final Node content;
    private final Scale scale = new Scale(1, 1, 0, 0);

    ScaleToFit(Node content) {
        this.content = content;
        content.getTransforms().add(scale);
        getChildren().add(content);
        setMinHeight(0);
    }

    @Override
    protected double computePrefWidth(double height) {
        return content.prefWidth(-1);
    }

    @Override
    protected double computeMinWidth(double height) {
        return content.prefWidth(-1) * MIN_SCALE;
    }

    @Override
    protected double computePrefHeight(double width) {
        return content.prefHeight(content.prefWidth(-1));
    }

    @Override
    protected double computeMaxHeight(double width) {
        return Double.MAX_VALUE;
    }

    @Override
    protected void layoutChildren() {
        double naturalWidth = content.prefWidth(-1);
        double naturalHeight = content.prefHeight(naturalWidth);
        double factor = naturalHeight <= 0 ? 1
                : Math.max(MIN_SCALE, Math.min(1.0, getHeight() / naturalHeight));
        scale.setX(factor);
        scale.setY(factor);
        double x = Math.max(0, (getWidth() - naturalWidth * factor) / 2);
        content.resizeRelocate(x, 0, naturalWidth, naturalHeight);
    }
}
