package View;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.QuadCurveTo;
import javafx.scene.shape.StrokeLineCap;

/**
 * The face drawn over a Ludo piece: two eyes, a mouth, optional brows and
 * blush, and a glossy highlight. Everything is plain JavaFX vector shapes
 * centred on (0, 0). The whole face is mouse transparent, so it can never
 * block selecting a piece.
 *
 * MVC Component: View
 */
public final class PieceFace extends Group {

    private static final Color INK = Color.web("#3A2433");

    private final double radius;
    private final Ellipse leftEye;
    private final Ellipse rightEye;
    private final Line leftBrow = new Line();
    private final Line rightBrow = new Line();
    private final Ellipse leftBlush;
    private final Ellipse rightBlush;
    private final Path mouth = new Path();
    private final boolean showMouth;
    private final DoubleProperty blink = new SimpleDoubleProperty(1.0);
    private PieceExpression expression = PieceExpression.NEUTRAL;

    /**
     * @param radius radius of the piece body this face sits on
     */
    public PieceFace(double radius) {
        this.radius = radius;
        showMouth = radius >= 8;
        setMouseTransparent(true);

        double eyeX = 0.36 * radius;
        double eyeY = -0.15 * radius;
        double rx = Math.max(1.2, 0.13 * radius);
        double ry = Math.max(1.6, 0.19 * radius);
        leftEye = eye(-eyeX, eyeY, rx, ry);
        rightEye = eye(eyeX, eyeY, rx, ry);

        for (Line brow : new Line[] {leftBrow, rightBrow}) {
            brow.setStroke(INK);
            brow.setStrokeWidth(Math.max(0.8, 0.07 * radius));
            brow.setStrokeLineCap(StrokeLineCap.ROUND);
            brow.setMouseTransparent(true);
        }
        leftBlush = blush(-0.62 * radius);
        rightBlush = blush(0.62 * radius);

        mouth.setMouseTransparent(true);
        mouth.setStrokeLineCap(StrokeLineCap.ROUND);

        Ellipse gloss = new Ellipse(-0.33 * radius, -0.55 * radius,
                0.30 * radius, 0.17 * radius);
        gloss.setRotate(-28);
        gloss.setFill(Color.rgb(255, 255, 255, 0.60));
        gloss.setMouseTransparent(true);

        getChildren().addAll(leftBlush, rightBlush, leftBrow, rightBrow,
                leftEye, rightEye, mouth, gloss);
        leftEye.scaleYProperty().bind(blink.multiply(1.0));
        rightEye.scaleYProperty().bind(blink.multiply(1.0));
        apply();
    }

    private Ellipse eye(double x, double y, double rx, double ry) {
        Ellipse eye = new Ellipse(x, y, rx, ry);
        eye.setFill(INK);
        eye.setMouseTransparent(true);
        return eye;
    }

    private Ellipse blush(double x) {
        Ellipse e = new Ellipse(x, 0.12 * radius, 0.16 * radius, 0.10 * radius);
        e.setFill(Color.web("#FF7FA8"));
        e.setMouseTransparent(true);
        return e;
    }

    /** Shows another expression immediately. */
    public void setExpression(PieceExpression next) {
        expression = next == null ? PieceExpression.NEUTRAL : next;
        apply();
    }

    /** @return the expression currently shown */
    public PieceExpression getExpression() {
        return expression;
    }

    /** @return 1 = eyes open, near 0 = closed (blink); driven by the manager */
    public DoubleProperty blinkProperty() {
        return blink;
    }

    /** @return true if the (small) face draws a mouth, false when crowded */
    public boolean hasMouth() {
        return showMouth;
    }

    private void apply() {
        double open = expression.eyeOpen();
        double ry = Math.max(1.6, 0.19 * radius);
        leftEye.setRadiusY(ry * open);
        rightEye.setRadiusY(ry * open);

        double tilt = expression.browTilt();
        boolean brows = tilt > 0 && showMouth;
        for (Line brow : new Line[] {leftBrow, rightBrow}) {
            brow.setVisible(brows);
        }
        if (brows) {
            double y = -0.15 * radius - 0.36 * radius;
            double inner = y - tilt * 0.14 * radius;
            leftBrow.setStartX(-0.55 * radius);
            leftBrow.setStartY(y + tilt * 0.06 * radius);
            leftBrow.setEndX(-0.18 * radius);
            leftBrow.setEndY(inner);
            rightBrow.setStartX(0.18 * radius);
            rightBrow.setStartY(inner);
            rightBrow.setEndX(0.55 * radius);
            rightBrow.setEndY(y + tilt * 0.06 * radius);
        }
        leftBlush.setOpacity(expression.blush() * 0.55);
        rightBlush.setOpacity(expression.blush() * 0.55);
        leftBlush.setVisible(showMouth);
        rightBlush.setVisible(showMouth);
        drawMouth();
    }

    private void drawMouth() {
        mouth.getElements().clear();
        mouth.setVisible(showMouth);
        if (!showMouth) {
            return;
        }
        double curve = expression.mouthCurve();
        double openAmount = expression.mouthOpen();
        double y = 0.34 * radius;
        double half = (0.20 + 0.10 * Math.abs(curve) + 0.06 * openAmount) * radius;
        mouth.setStrokeWidth(Math.max(1.0, 0.08 * radius));
        if (openAmount > 0.3 && curve > 0) {
            // Open smile: a filled "D" shape.
            double depth = (0.25 + 0.55 * openAmount) * radius;
            mouth.getElements().addAll(
                    new MoveTo(-half, y - 0.05 * radius),
                    new LineTo(half, y - 0.05 * radius),
                    new QuadCurveTo(0, y - 0.05 * radius + depth * 1.6,
                            -half, y - 0.05 * radius));
            mouth.setFill(INK);
            mouth.setStroke(INK);
        } else {
            double endY = y - curve * 0.08 * radius;
            double controlY = y + curve * 0.40 * radius;
            mouth.getElements().addAll(
                    new MoveTo(-half, endY),
                    new QuadCurveTo(0, controlY, half, endY));
            mouth.setFill(null);
            mouth.setStroke(INK);
        }
    }
}
