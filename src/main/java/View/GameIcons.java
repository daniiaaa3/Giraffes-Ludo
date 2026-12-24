package View;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

/**
 * Small vector illustrations built from JavaFX shapes, so the game needs no
 * image files and every icon stays sharp at any window size. Every icon is
 * drawn in a 48 x 48 box.
 *
 * MVC Component: View.
 */
final class GameIcons {

    enum Kind {
        DICE, PLAY, TARGET, QUESTION, BLOCKS, HOUSE, SHIELD, BOLT, STAR,
        CLOCK, GEAR, FLAG
    }

    private static final double BOX = 48;

    private GameIcons() {
    }

    /** An icon of the given size, drawn in {@code ink} with a soft fill. */
    static Node create(Kind kind, double size, Color ink) {
        Color fill = ink.deriveColor(0, 0.55, 1.25, 0.22);
        Group art = new Group();
        Rectangle frame = new Rectangle(BOX, BOX);
        frame.setFill(Color.TRANSPARENT);   // fixes the group bounds at 48 x 48
        art.getChildren().add(frame);
        switch (kind) {
            case DICE -> {
                Rectangle body = round(new Rectangle(8, 8, 32, 32), 9, ink, fill);
                art.getChildren().add(body);
                double[][] dots = {{16, 16}, {32, 16}, {24, 24}, {16, 32}, {32, 32}};
                for (double[] d : dots) {
                    art.getChildren().add(new Circle(d[0], d[1], 2.8, ink));
                }
            }
            case PLAY -> {
                art.getChildren().add(ring(new Circle(24, 24, 18), ink, fill));
                Polygon triangle = new Polygon(20, 15, 20, 33, 34, 24);
                triangle.setFill(ink);
                triangle.setStroke(ink);
                triangle.setStrokeLineJoin(StrokeLineJoin.ROUND);
                triangle.setStrokeWidth(2);
                art.getChildren().add(triangle);
            }
            case TARGET -> {
                art.getChildren().addAll(
                        ring(new Circle(24, 24, 18), ink, fill),
                        ring(new Circle(24, 24, 11), ink, Color.TRANSPARENT),
                        new Circle(24, 24, 4.5, ink));
            }
            case QUESTION -> {
                art.getChildren().add(ring(new Circle(24, 24, 18), ink, fill));
                Text mark = new Text("?");
                mark.setFont(Font.font("Segoe UI", FontWeight.BOLD, 25));
                mark.setFill(ink);
                mark.setX(18.2);
                mark.setY(32.5);
                art.getChildren().add(mark);
            }
            case BLOCKS -> {
                art.getChildren().addAll(
                        round(new Rectangle(7, 7, 22, 22), 6, ink, fill),
                        round(new Rectangle(19, 19, 22, 22), 6, ink,
                                ink.deriveColor(0, 0.6, 1.2, 0.45)));
            }
            case HOUSE -> {
                Polygon roof = new Polygon(24, 6, 42, 22, 6, 22);
                roof.setFill(fill);
                roof.setStroke(ink);
                roof.setStrokeWidth(2.4);
                roof.setStrokeLineJoin(StrokeLineJoin.ROUND);
                Rectangle wall = round(new Rectangle(11, 22, 26, 19), 3, ink, fill);
                Rectangle door = new Rectangle(20, 29, 8, 12);
                door.setFill(ink);
                door.setArcWidth(3);
                door.setArcHeight(3);
                art.getChildren().addAll(wall, roof, door);
            }
            case SHIELD -> {
                SVGPath shield = new SVGPath();
                shield.setContent("M24 5 L40 11 V24 C40 33 33 40 24 44 "
                        + "C15 40 8 33 8 24 V11 Z");
                shield.setFill(fill);
                shield.setStroke(ink);
                shield.setStrokeWidth(2.4);
                shield.setStrokeLineJoin(StrokeLineJoin.ROUND);
                SVGPath check = new SVGPath();
                check.setContent("M16 24 L22 30 L33 17");
                check.setFill(null);
                check.setStroke(ink);
                check.setStrokeWidth(3);
                check.setStrokeLineCap(StrokeLineCap.ROUND);
                check.setStrokeLineJoin(StrokeLineJoin.ROUND);
                art.getChildren().addAll(shield, check);
            }
            case BOLT -> {
                Polygon bolt = new Polygon(28, 4, 11, 27, 22, 27, 19, 44,
                        37, 19, 26, 19);
                bolt.setFill(fill.deriveColor(0, 1, 1, 1.6));
                bolt.setStroke(ink);
                bolt.setStrokeWidth(2.4);
                bolt.setStrokeLineJoin(StrokeLineJoin.ROUND);
                art.getChildren().add(bolt);
            }
            case STAR -> {
                Polygon star = new Polygon();
                for (int i = 0; i < 10; i++) {
                    double radius = i % 2 == 0 ? 20 : 8.6;
                    double angle = Math.toRadians(-90 + i * 36);
                    star.getPoints().addAll(24 + radius * Math.cos(angle),
                            25 + radius * Math.sin(angle));
                }
                star.setFill(fill.deriveColor(0, 1, 1, 1.6));
                star.setStroke(ink);
                star.setStrokeWidth(2.4);
                star.setStrokeLineJoin(StrokeLineJoin.ROUND);
                art.getChildren().add(star);
            }
            case CLOCK -> {
                art.getChildren().add(ring(new Circle(24, 24, 18), ink, fill));
                art.getChildren().addAll(
                        stroke(new Line(24, 24, 24, 13), ink),
                        stroke(new Line(24, 24, 32, 28), ink));
            }
            case GEAR -> {
                for (int i = 0; i < 8; i++) {
                    Rectangle tooth = new Rectangle(20, 4, 8, 11);
                    tooth.setArcWidth(3);
                    tooth.setArcHeight(3);
                    tooth.setFill(ink);
                    art.getChildren().add(rotatedAboutCentre(tooth, i * 45));
                }
                art.getChildren().add(ring(new Circle(24, 24, 13.5), ink,
                        ink.deriveColor(0, 0.5, 1.35, 0.55)));
                art.getChildren().add(ring(new Circle(24, 24, 5), ink,
                        Color.WHITE));
            }
            case FLAG -> {
                art.getChildren().add(stroke(new Line(12, 7, 12, 42), ink));
                Polygon cloth = new Polygon(12, 8, 38, 8, 31, 18, 38, 28, 12, 28);
                cloth.setFill(fill.deriveColor(0, 1, 1, 1.6));
                cloth.setStroke(ink);
                cloth.setStrokeWidth(2.2);
                cloth.setStrokeLineJoin(StrokeLineJoin.ROUND);
                art.getChildren().add(cloth);
            }
        }
        double scale = size / BOX;
        art.setScaleX(scale);
        art.setScaleY(scale);
        // Group scaling keeps the 48-box origin; wrap so layout uses 'size'.
        javafx.scene.layout.StackPane holder = new javafx.scene.layout.StackPane(art);
        holder.setMinSize(size, size);
        holder.setPrefSize(size, size);
        holder.setMaxSize(size, size);
        holder.setMouseTransparent(true);
        return holder;
    }

    private static Node rotatedAboutCentre(Rectangle tooth, double degrees) {
        tooth.setRotate(0);
        javafx.scene.transform.Rotate rotate =
                new javafx.scene.transform.Rotate(degrees, 24, 24);
        tooth.getTransforms().add(rotate);
        return tooth;
    }

    private static Rectangle round(Rectangle r, double radius, Color ink, Color fill) {
        r.setArcWidth(radius * 2);
        r.setArcHeight(radius * 2);
        r.setFill(fill);
        r.setStroke(ink);
        r.setStrokeWidth(2.4);
        return r;
    }

    private static Circle ring(Circle c, Color ink, Color fill) {
        c.setFill(fill);
        c.setStroke(ink);
        c.setStrokeWidth(2.4);
        return c;
    }

    private static Line stroke(Line line, Color ink) {
        line.setStroke(ink);
        line.setStrokeWidth(3);
        line.setStrokeLineCap(StrokeLineCap.ROUND);
        return line;
    }
}
