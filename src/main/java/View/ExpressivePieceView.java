package View;

import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import javafx.geometry.HPos;
import javafx.geometry.VPos;
import javafx.scene.shape.Circle;

/**
 * A Ludo piece body together with its {@link PieceFace}. The body is the
 * original circle and keeps all the original selection behaviour (gold ring,
 * hover, click). The face is a mouse-transparent sibling drawn on top of it
 * in the same grid cell, so the structure the board and its tests rely on
 * (circle directly inside the square's piece group) does not change.
 *
 * MVC Component: View
 */
public final class ExpressivePieceView {

    private final Circle body;
    private final PieceFace face;

    ExpressivePieceView(Circle body, PieceFace face) {
        this.body = body;
        this.face = face;
        // The face follows the body when the body is scaled (hover/selection).
        face.scaleXProperty().bind(body.scaleXProperty());
        face.scaleYProperty().bind(body.scaleYProperty());
        face.translateXProperty().bind(body.translateXProperty());
        face.translateYProperty().bind(body.translateYProperty());
        face.rotateProperty().bind(body.rotateProperty());
    }

    /** Adds body and face to the same cell of a piece group. */
    void addTo(GridPane group, int column, int row) {
        group.add(body, column, row);
        group.add(face, column, row);
        GridPane.setHalignment(face, HPos.CENTER);
        GridPane.setValignment(face, VPos.CENTER);
        GridPane.setHalignment(body, HPos.CENTER);
        GridPane.setValignment(body, VPos.CENTER);
    }

    /** @return the original piece circle (the clickable part) */
    public Circle getBody() {
        return body;
    }

    /** @return the face overlay */
    public PieceFace getFace() {
        return face;
    }

    /** @return both nodes, for effects that move the whole piece */
    Node[] nodes() {
        return new Node[] {body, face};
    }
}
