package View;

import java.util.function.Function;

import Model.GameSetup.PlayerColor;
import Model.EasyBoard.BoardCell;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * Color-independent player identification.
 * Shared by gameplay, setup, tutorials and replay boards.
 */
public final class PlayerSymbols {

    private static final Object ENABLED_KEY = new Object();

    private PlayerSymbols() {
    }

    private static BooleanProperty enabledProperty(Scene scene) {
        return (BooleanProperty) scene.getProperties()
                .computeIfAbsent(ENABLED_KEY,
                        key -> new SimpleBooleanProperty(false));
    }

    public static void setEnabled(Scene scene, boolean enabled) {
        enabledProperty(scene).set(enabled);
    }

    private static Canvas marker(double width, double height,
            String styleClass) {

        Canvas canvas = new Canvas(width, height);
        canvas.getStyleClass().add(styleClass);
        canvas.setMouseTransparent(true);
        canvas.setVisible(false);
        canvas.managedProperty().bind(canvas.visibleProperty());

        canvas.sceneProperty().addListener((obs, oldScene, scene) -> {
            canvas.visibleProperty().unbind();

            if (scene == null) {
                canvas.setVisible(false);
            } else {
                canvas.visibleProperty().bind(enabledProperty(scene));
            }
        });

        return canvas;
    }

    public static String symbolName(PlayerColor color) {
        return switch (color) {
            case RED -> "Triangle";
            case BLUE -> "Square";
            case GREEN -> "Circle";
            case YELLOW -> "Diamond";
        };
    }

    public static Canvas badge(PlayerColor color, double size) {
        Canvas canvas = marker(size, size, "player-symbol");
        canvas.setUserData(color);
        canvas.setAccessibleText(symbolName(color));

        drawBadge(canvas.getGraphicsContext2D(),
                color, size / 2, size / 2, size * 0.46);

        return canvas;
    }

    static Canvas pieceBadge(PlayerColor color, Circle body) {
        double r = body.getRadius();

        Canvas canvas = marker(2 * r, 2 * r,
                "player-piece-symbol");

        canvas.setUserData(color);
        canvas.setAccessibleText(symbolName(color));

        if (r <= 8) {
            drawBadge(canvas.getGraphicsContext2D(),
                    color, r, r, r * 0.82);
        } else {
            drawBadge(canvas.getGraphicsContext2D(),
                    color, r, r * 0.46, r * 0.43);
        }

        canvas.scaleXProperty().bind(body.scaleXProperty());
        canvas.scaleYProperty().bind(body.scaleYProperty());
        canvas.translateXProperty().bind(body.translateXProperty());
        canvas.translateYProperty().bind(body.translateYProperty());
        canvas.rotateProperty().bind(body.rotateProperty());

        return canvas;
    }

    static Canvas boardMarks(int size,
            Function<PlayerColor, BoardCell> startSquare) {

        double pixels = 525;
        double cell = pixels / size;
        int inset = (size - 15) / 2;

        Canvas canvas = marker(pixels, pixels,
                "player-board-symbols");

        GraphicsContext gc = canvas.getGraphicsContext2D();

        for (PlayerColor color : PlayerColor.values()) {

            double x = switch (color) {
                case GREEN, RED -> inset + 3;
                case BLUE, YELLOW -> inset + 12;
            };

            double y = switch (color) {
                case GREEN, YELLOW -> inset + 3;
                case RED, BLUE -> inset + 12;
            };

            // Castle identity.
            drawBadge(gc, color,
                    x * cell, y * cell, cell * 0.46);

            // Preserve the existing starting-square marker.
            BoardCell start = startSquare.apply(color);

            drawBadge(gc, color,
                    (start.col() + 0.80) * cell,
                    (start.row() + 0.20) * cell,
                    cell * 0.17);

            double middle = inset + 7.5;

            double finishX = middle + switch (color) {
                case BLUE -> 0.95;
                case GREEN -> -0.95;
                default -> 0;
            };

            double finishY = middle + switch (color) {
                case RED -> 0.95;
                case YELLOW -> -0.95;
                default -> 0;
            };

            drawBadge(gc, color, finishX * cell,
                    finishY * cell, cell * 0.28);
        }

        return canvas;
    }

    private static void drawBadge(GraphicsContext gc,
            PlayerColor color, double x, double y, double r) {

        Color ink = Color.web("#202124");

        gc.setFill(Color.WHITE);
        gc.fillOval(x - r, y - r, 2 * r, 2 * r);

        gc.setStroke(ink);
        gc.setLineWidth(Math.max(0.6, r * 0.10));
        gc.strokeOval(x - r, y - r, 2 * r, 2 * r);

        gc.setFill(ink);

        double s = r * 0.65;

        switch (color) {
            case RED -> gc.fillPolygon(
                    new double[]{x, x - s, x + s},
                    new double[]{y - s, y + s, y + s}, 3);

            case BLUE -> gc.fillRect(
                    x - s * 0.8, y - s * 0.8,
                    s * 1.6, s * 1.6);

            case GREEN -> gc.fillOval(
                    x - s, y - s, 2 * s, 2 * s);

            case YELLOW -> gc.fillPolygon(
                    new double[]{x, x + s, x, x - s},
                    new double[]{y - s, y, y + s, y}, 4);
        }
    }
}
