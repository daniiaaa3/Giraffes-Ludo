package View;

import Model.EasyBoard.BoardCell;
import Model.MovePathPreview;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Point2D;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

/**
 * Displays animated move previews above the existing board.
 * Does not modify the model or intercept mouse clicks.
 *
 * MVC Component: View
 */
final class MovePreviewLayer extends Pane {

    private final double cellSize;
    private final Timeline animation = new Timeline();

    private MovePathPreview currentPreview;

    MovePreviewLayer(double boardPixels, int boardSize) {

        cellSize = boardPixels / boardSize;

        setId("move-preview-layer");

        setMinSize(boardPixels, boardPixels);
        setPrefSize(boardPixels, boardPixels);
        setMaxSize(boardPixels, boardPixels);

        setMouseTransparent(true);
        setPickOnBounds(false);
    }

    void show(MovePathPreview preview) {

        clear();

        currentPreview = preview;

        Color destinationColor = destinationColor(preview);

        double delay = Math.min(
                75,
                900.0 / preview.steps());

        for (int i = 0; i < preview.cells().size(); i++) {

            BoardCell cell = preview.cells().get(i);

            boolean destination =
                    i == preview.cells().size() - 1;

            Color color = destination
                    ? destinationColor
                    : Color.web("#9333EA");

            Rectangle marker = new Rectangle(
                    cell.col() * cellSize + 2,
                    cell.row() * cellSize + 2,
                    cellSize - 4,
                    cellSize - 4);

            marker.setArcWidth(9);
            marker.setArcHeight(9);

            marker.setFill(color.deriveColor(
                    0, 1, 1, destination ? 0.32 : 0.16));

            marker.setStroke(color);
            marker.setStrokeWidth(destination ? 3 : 1.5);

            marker.getStyleClass().add("move-preview-cell");

            if (destination) {
                marker.getStyleClass().add(
                        "move-preview-destination");
            }

            marker.setOpacity(
                    ReducedMotion.isEnabled(this) || i == 0
                            ? 1 : 0);

            getChildren().add(marker);

            if (i > 0 && !ReducedMotion.isEnabled(this)) {

                animation.getKeyFrames().add(
                        new KeyFrame(
                                Motion.ms(i * delay),
                                event -> marker.setOpacity(1)));
            }
        }

        if (!animation.getKeyFrames().isEmpty()) {
            animation.playFromStart();
        }
    }

    void clear() {

        animation.stop();
        animation.getKeyFrames().clear();

        getChildren().clear();

        currentPreview = null;
    }

    boolean containsPathCell(double sceneX, double sceneY) {

        if (currentPreview == null) {
            return false;
        }

        Point2D point = sceneToLocal(sceneX, sceneY);

        int row = (int) Math.floor(point.getY() / cellSize);
        int col = (int) Math.floor(point.getX() / cellSize);

        return currentPreview.cells()
                .contains(new BoardCell(row, col));
    }

    private Color destinationColor(MovePathPreview preview) {

        var landing = preview.landing();

        if (landing.finish()) {
            return Color.web("#D4A017");
        }

        if (landing.capture()) {
            return Color.web("#DC2626");
        }

        if (landing.questionSquare()) {
            return Color.web("#2563EB");
        }

        if (landing.surpriseSquare()) {
            return Color.web("#EA580C");
        }

        if (landing.protectedSquare()
                || landing.homePath()) {

            return Color.web("#16A34A");
        }

        return Color.web("#9333EA");
    }
}