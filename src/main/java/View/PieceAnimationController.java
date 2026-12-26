package View;

import java.util.ArrayList;
import java.util.List;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

/**
 * Plays the short, lightweight effects of the expressive pieces: bounce,
 * squash and stretch, sparkles, confetti and the little victory crown.
 *
 * Effects live on a transparent, mouse-transparent layer above the board,
 * run at the player's animation speed (via {@link Motion}) and are all
 * removed by {@link #stopAll()}, so nothing is left behind when the game is
 * left, restarted or re-rendered.
 *
 * MVC Component: View
 */
public final class PieceAnimationController {

    private final Pane layer;
    private final List<Animation> running = new ArrayList<>();
    private final List<Node> temporary = new ArrayList<>();

    PieceAnimationController(Pane layer) {
        this.layer = layer;
    }

    /** @return number of effect animations that are currently playing */
    public int runningCount() {
        running.removeIf(a -> a.getStatus() != Animation.Status.RUNNING);
        return running.size();
    }

    /** Two quick hops with a squash on every landing. */
    void bounce(ExpressivePieceView piece, double height, int hops) {
        if (ReducedMotion.isEnabled(layer)) {
            return;
        }
        Node node = piece.getBody();
        Timeline t = new Timeline();
        double step = 190;
        for (int i = 0; i < hops; i++) {
            double start = i * step * 2;
            t.getKeyFrames().addAll(
                    new KeyFrame(Duration.millis(start),
                            new KeyValue(node.translateYProperty(), 0),
                            new KeyValue(node.scaleXProperty(), 1),
                            new KeyValue(node.scaleYProperty(), 1)),
                    // Stretch while rising.
                    new KeyFrame(Duration.millis(start + step * 0.9),
                            new KeyValue(node.translateYProperty(), -height,
                                    Interpolator.EASE_OUT),
                            new KeyValue(node.scaleXProperty(), 0.92),
                            new KeyValue(node.scaleYProperty(), 1.12)),
                    // Squash when landing.
                    new KeyFrame(Duration.millis(start + step * 1.8),
                            new KeyValue(node.translateYProperty(), 0,
                                    Interpolator.EASE_IN),
                            new KeyValue(node.scaleXProperty(), 1.14),
                            new KeyValue(node.scaleYProperty(), 0.84)),
                    new KeyFrame(Duration.millis(start + step * 2),
                            new KeyValue(node.scaleXProperty(), 1),
                            new KeyValue(node.scaleYProperty(), 1)));
        }
        play(t, node);
    }

    /** A single small squash, used when a piece settles on its square. */
    void squash(ExpressivePieceView piece) {
        if (ReducedMotion.isEnabled(layer)) {
            return;
        }
        Node node = piece.getBody();
        Timeline t = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(node.scaleXProperty(), 1.0),
                        new KeyValue(node.scaleYProperty(), 1.0)),
                new KeyFrame(Duration.millis(90),
                        new KeyValue(node.scaleXProperty(), 1.16),
                        new KeyValue(node.scaleYProperty(), 0.82)),
                new KeyFrame(Duration.millis(260),
                        new KeyValue(node.scaleXProperty(), 1.0,
                                Interpolator.EASE_OUT),
                        new KeyValue(node.scaleYProperty(), 1.0,
                                Interpolator.EASE_OUT)));
        play(t, node);
    }

    /** A slow droop and a small shake for sad or disappointed pieces. */
    void droop(ExpressivePieceView piece) {
        if (ReducedMotion.isEnabled(layer)) {
            return;
        }
        Node node = piece.getBody();
        Timeline t = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(node.rotateProperty(), 0)),
                new KeyFrame(Duration.millis(120),
                        new KeyValue(node.rotateProperty(), -9)),
                new KeyFrame(Duration.millis(240),
                        new KeyValue(node.rotateProperty(), 9)),
                new KeyFrame(Duration.millis(360),
                        new KeyValue(node.rotateProperty(), -6)),
                new KeyFrame(Duration.millis(520),
                        new KeyValue(node.rotateProperty(), 0,
                                Interpolator.EASE_OUT)));
        play(t, node);
    }

    /** Six small four-point stars that burst outwards and fade. */
    void sparkle(double x, double y, Color color) {
        if (ReducedMotion.isEnabled(layer)) {
            return;
        }
        for (int i = 0; i < 6; i++) {
            double angle = Math.toRadians(i * 60 + 15);
            Polygon star = star(4.5, color);
            star.setLayoutX(x);
            star.setLayoutY(y);
            star.setScaleX(0.2);
            star.setScaleY(0.2);
            addTemporary(star);
            double dx = Math.cos(angle) * 20;
            double dy = Math.sin(angle) * 20;
            Timeline t = new Timeline(
                    new KeyFrame(Duration.ZERO,
                            new KeyValue(star.translateXProperty(), 0),
                            new KeyValue(star.translateYProperty(), 0),
                            new KeyValue(star.opacityProperty(), 1),
                            new KeyValue(star.scaleXProperty(), 0.2),
                            new KeyValue(star.scaleYProperty(), 0.2)),
                    new KeyFrame(Duration.millis(260),
                            new KeyValue(star.scaleXProperty(), 1.1),
                            new KeyValue(star.scaleYProperty(), 1.1)),
                    new KeyFrame(Duration.millis(750),
                            new KeyValue(star.translateXProperty(), dx,
                                    Interpolator.EASE_OUT),
                            new KeyValue(star.translateYProperty(), dy,
                                    Interpolator.EASE_OUT),
                            new KeyValue(star.opacityProperty(), 0),
                            new KeyValue(star.rotateProperty(), 90)));
            play(t, star);
        }
    }

    /** Lightweight confetti: a dozen small rectangles drifting down. */
    void confetti(double x, double y) {
        if (ReducedMotion.isEnabled(layer)) {
            return;
        }
        Color[] palette = {Color.web("#F472B6"), Color.web("#A78BFA"),
                Color.web("#FBBF24"), Color.web("#34D399"),
                Color.web("#60A5FA")};
        int pieces = 14;
        for (int i = 0; i < pieces; i++) {
            Rectangle r = new Rectangle(3.5, 6);
            r.setFill(palette[i % palette.length]);
            r.setLayoutX(x);
            r.setLayoutY(y - 8);
            r.setMouseTransparent(true);
            addTemporary(r);
            double spread = (i - (pieces - 1) / 2.0) * 3.4;
            double fall = 26 + (i % 4) * 7;
            Timeline t = new Timeline(
                    new KeyFrame(Duration.ZERO,
                            new KeyValue(r.opacityProperty(), 1),
                            new KeyValue(r.translateXProperty(), 0),
                            new KeyValue(r.translateYProperty(), 0),
                            new KeyValue(r.rotateProperty(), 0)),
                    new KeyFrame(Duration.millis(1400),
                            new KeyValue(r.translateXProperty(), spread,
                                    Interpolator.EASE_OUT),
                            new KeyValue(r.translateYProperty(), fall,
                                    Interpolator.EASE_IN),
                            new KeyValue(r.rotateProperty(), 260 + i * 25),
                            new KeyValue(r.opacityProperty(), 0)));
            play(t, r);
        }
    }

    /** A tiny crown that pops above the piece, bobs and fades out. */
    void crown(double x, double y, double pieceRadius) {
        if (ReducedMotion.isEnabled(layer)) {
            return;
        }
        double w = pieceRadius * 1.2;
        double h = pieceRadius * 0.8;
        Polygon crown = new Polygon(
                -w / 2, 0, -w / 2, -h * 0.6, -w / 4, -h * 0.25,
                0, -h, w / 4, -h * 0.25, w / 2, -h * 0.6, w / 2, 0);
        crown.setFill(Color.web("#FBBF24"));
        crown.setStroke(Color.web("#B45309"));
        crown.setStrokeWidth(1);
        crown.setMouseTransparent(true);
        crown.setLayoutX(x);
        crown.setLayoutY(y - pieceRadius * 0.75);
        crown.setScaleX(0.1);
        crown.setScaleY(0.1);
        addTemporary(crown);
        Timeline pop = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(crown.scaleXProperty(), 0.1),
                        new KeyValue(crown.scaleYProperty(), 0.1),
                        new KeyValue(crown.translateYProperty(), 0),
                        new KeyValue(crown.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(220),
                        new KeyValue(crown.scaleXProperty(), 1.15,
                                Interpolator.EASE_OUT),
                        new KeyValue(crown.scaleYProperty(), 1.15,
                                Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(380),
                        new KeyValue(crown.scaleXProperty(), 1.0),
                        new KeyValue(crown.scaleYProperty(), 1.0)),
                new KeyFrame(Duration.millis(1300),
                        new KeyValue(crown.translateYProperty(), -3,
                                Interpolator.EASE_BOTH)),
                new KeyFrame(Duration.millis(2200),
                        new KeyValue(crown.opacityProperty(), 0)));
        play(pop, crown);
    }

    /** Stops every effect and removes its nodes from the layer. */
    void stopAll() {
        for (Animation a : new ArrayList<>(running)) {
            a.stop();
        }
        running.clear();
        layer.getChildren().removeAll(temporary);
        temporary.clear();
    }

    private void addTemporary(Node node) {
        node.setMouseTransparent(true);
        temporary.add(node);
        layer.getChildren().add(node);
    }

    private void play(Timeline timeline, Node node) {
        timeline.setRate(Motion.speed());
        running.add(timeline);
        timeline.setOnFinished(event -> {
            running.remove(timeline);
            if (temporary.remove(node)) {
                layer.getChildren().remove(node);
            }
        });
        timeline.play();
    }

    private static Polygon star(double size, Color color) {
        double s = size;
        double i = size * 0.28;
        Polygon star = new Polygon(0, -s, i, -i, s, 0, i, i,
                0, s, -i, i, -s, 0, -i, -i);
        star.setFill(color);
        star.setStroke(Color.WHITE);
        star.setStrokeWidth(0.6);
        return star;
    }

}
