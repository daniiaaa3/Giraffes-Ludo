package View;

import Model.EasyBoard.BoardCell;
import Model.GameEventListener;
import Model.GameSetup.PlayerEntry;
import Model.GameState;
import Model.Piece;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.util.Duration;

/**
 * Keeps track of which piece shows which expression and plays the matching
 * reaction when a real game event happens.
 *
 * One manager belongs to one board view. The board asks it to wrap each
 * piece circle with a face while rendering; the controller registers
 * {@link #listenerFor(GameState)} so that dice, landing and question events
 * trigger reactions. Reactions that arrive while a piece is still hopping
 * are held back and played when the hop is finished, so the face never fights
 * the movement animation and no movement rule is duplicated here.
 *
 * MVC Component: View
 */
public final class PieceReactionManager {

    private final Pane layer;
    private final BooleanSupplier boardBusy;
    private final PieceAnimationController animations;
    private final DoubleProperty blink = new SimpleDoubleProperty(1.0);
    private final Timeline blinkTimer = new Timeline();

    /** Faces and reactions currently held, per piece (identity). */
    private final Map<Piece, PieceReaction> active = new IdentityHashMap<>();
    private final Map<Piece, ExpressivePieceView> live = new IdentityHashMap<>();
    private final Map<Piece, PauseTransition> expiries = new IdentityHashMap<>();
    private final Map<Piece, PieceReaction> pending = new LinkedHashMap<>();
    private final Map<PieceReaction, Integer> played = new EnumMap<>(PieceReaction.class);
    private final List<PieceReaction> history = new ArrayList<>();
    private Piece landingPiece;
    private boolean enabled = true;

    PieceReactionManager(Pane layer, BooleanSupplier boardBusy) {
        this.layer = layer;
        this.boardBusy = boardBusy;
        this.animations = new PieceAnimationController(layer);
        blinkTimer.getKeyFrames().addAll(
                new KeyFrame(Duration.ZERO, new KeyValue(blink, 1.0)),
                new KeyFrame(Duration.millis(3000), new KeyValue(blink, 1.0)),
                new KeyFrame(Duration.millis(3070), new KeyValue(blink, 0.1)),
                new KeyFrame(Duration.millis(3170), new KeyValue(blink, 1.0)),
                new KeyFrame(Duration.millis(3400)));
        blinkTimer.setCycleCount(Timeline.INDEFINITE);
        // The blink timer only runs while the board is on screen.
        layer.sceneProperty().addListener((obs, old, scene) -> {
            if (scene == null) {
                shutDown();
            }
        });

        ReducedMotion.observe(layer, reduced -> {

            blinkTimer.stop();
            blink.set(1.0);

            if (reduced) {

                animations.stopAll();

                live.values().forEach(view -> {

                    Node body = view.getBody();

                    body.setTranslateY(0);
                    body.setScaleX(1);
                    body.setScaleY(1);
                    body.setRotate(0);
                });

            } else if (layer.getScene() != null && enabled) {

                blinkTimer.playFromStart();
            }
        });
    }

    // ------------------------------------------------------------ Rendering

    /** Called by the board before it rebuilds its piece nodes. */
    void beginRender() {
        live.clear();
    }

    /** Wraps a piece circle with a face showing the piece's current mood. */
    void decorate(Piece piece, Circle body,
            javafx.scene.layout.GridPane group, int column, int row) {
        PieceFace face = new PieceFace(body.getRadius());
        face.blinkProperty().bind(blink);
        PieceReaction reaction = active.get(piece);
        face.setExpression(reaction == null
                ? PieceExpression.NEUTRAL : reaction.expression());
        ExpressivePieceView view = new ExpressivePieceView(body, face);
        live.put(piece, view);
        view.addTo(group, column, row);

        var symbol = PlayerSymbols.pieceBadge(piece.getColor(), body);
        group.add(symbol, column, row);

        javafx.scene.layout.GridPane.setHalignment(
                symbol, javafx.geometry.HPos.CENTER);

        javafx.scene.layout.GridPane.setValignment(
                symbol, javafx.geometry.VPos.CENTER);
    }

    /**
     * Adds a face that follows a flying piece circle and returns the action
     * that removes it again. A captured piece keeps its sad face on the way home.
     */
    Runnable attachFlyerFace(Piece piece, Circle flyer) {
        PieceFace face = new PieceFace(flyer.getRadius());
        face.blinkProperty().bind(blink);
        PieceReaction reaction = active.get(piece);
        face.setExpression(reaction == null
                ? PieceReaction.WALKING.expression() : reaction.expression());
        face.layoutXProperty().bind(flyer.centerXProperty());
        face.layoutYProperty().bind(flyer.centerYProperty());
        face.scaleXProperty().bind(flyer.scaleXProperty());
        face.scaleYProperty().bind(flyer.scaleYProperty());
        var symbol = PlayerSymbols.pieceBadge(piece.getColor(), flyer);

        symbol.layoutXProperty().bind(
                flyer.centerXProperty().subtract(flyer.getRadius()));

        symbol.layoutYProperty().bind(
                flyer.centerYProperty().subtract(flyer.getRadius()));

        layer.getChildren().addAll(face, symbol);

        return () -> layer.getChildren().removeAll(face, symbol);
    }

    // ------------------------------------------------------------ Reactions

    /**
     * Requests a reaction for a piece. If the board is animating a move the
     * reaction waits until the move is finished.
     */
    public void react(Piece piece, PieceReaction reaction) {
        if (piece == null || reaction == null || !enabled) {
            return;
        }
        if (boardBusy.getAsBoolean()) {
            pending.put(piece, reaction);
            return;
        }
        play(piece, reaction);
    }

    /** The piece was captured: keep the sad face until it is back in the castle. */
    void captured(Piece piece) {
        hold(piece, PieceReaction.CAPTURED);
        record(PieceReaction.CAPTURED);
    }

    /** Remember the piece that is about to settle so it can squash on landing. */
    void willLand(Piece piece) {
        landingPiece = piece;
    }

    /** Called by the board when a move is completely finished and re-rendered. */
    void settled() {
        Piece landed = landingPiece;
        landingPiece = null;
        if (landed != null && live.get(landed) != null && enabled) {
            animations.squash(live.get(landed));
        }
        Map<Piece, PieceReaction> queued = new LinkedHashMap<>(pending);
        pending.clear();
        queued.forEach(this::play);
        // A captured piece is home again: let its sad face fade with its timer.
    }

    private void play(Piece piece, PieceReaction reaction) {
        hold(piece, reaction);
        record(reaction);
        ExpressivePieceView view = live.get(piece);
        if (view == null) {
            return;
        }
        Point2D center = centerInLayer(view.getBody());
        double radius = view.getBody().getRadius();
        switch (reaction) {
            case HAPPY_DICE_SIX -> animations.bounce(view, radius * 0.9, 2);
            case SAFE_SQUARE_SPARKLE -> animations.sparkle(center.getX(),
                    center.getY(), Color.web("#FDE68A"));
            case CORRECT_ANSWER -> {
                animations.bounce(view, radius * 0.7, 1);
                animations.sparkle(center.getX(), center.getY(),
                        Color.web("#C4B5FD"));
            }
            case WRONG_ANSWER, CAPTURED -> animations.droop(view);
            case HOME_VICTORY -> {
                animations.bounce(view, radius * 1.1, 2);
                animations.crown(center.getX(), center.getY(), radius);
                animations.confetti(center.getX(), center.getY());
            }
            default -> { }
        }
    }

    private void hold(Piece piece, PieceReaction reaction) {
        active.put(piece, reaction);
        ExpressivePieceView view = live.get(piece);
        if (view != null) {
            view.getFace().setExpression(reaction.expression());
        }
        PauseTransition old = expiries.remove(piece);
        if (old != null) {
            old.stop();
        }
        PauseTransition pause = new PauseTransition(
                Motion.ms(reaction.holdMillis()));
        pause.setOnFinished(event -> {
            expiries.remove(piece);
            if (active.get(piece) == reaction) {
                active.remove(piece);
                ExpressivePieceView v = live.get(piece);
                if (v != null) {
                    v.getFace().setExpression(PieceExpression.NEUTRAL);
                }
            }
        });
        expiries.put(piece, pause);
        pause.play();
    }

    private void record(PieceReaction reaction) {
        played.merge(reaction, 1, Integer::sum);
        history.add(reaction);
    }

    private Point2D centerInLayer(Node node) {
        Bounds b = node.getBoundsInLocal();
        Point2D scene = node.localToScene(b.getCenterX(), b.getCenterY());
        return layer.sceneToLocal(scene);
    }

    // -------------------------------------------------------------- Queries

    /** @return the reaction a piece is currently showing, or null */
    public PieceReaction activeReaction(Piece piece) {
        return active.get(piece);
    }

    /** @return the face currently shown for a piece on the board, or null */
    public PieceFace faceOf(Piece piece) {
        ExpressivePieceView v = live.get(piece);
        return v == null ? null : v.getFace();
    }

    /** @return how many times a reaction has been started */
    public int playedCount(PieceReaction reaction) {
        return played.getOrDefault(reaction, 0);
    }

    /** @return every reaction started so far, in order */
    public List<PieceReaction> history() {
        return List.copyOf(history);
    }

    /** @return the effect animator (for tests and clean-up) */
    public PieceAnimationController animations() {
        return animations;
    }

    /** Turns reactions off (faces stay neutral) or back on. */
    public void setEnabled(boolean on) {
        enabled = on;
        if (!on) {
            shutDown();
        }
    }

    /** Stops every timer and effect; safe to call more than once. */
    public void shutDown() {
        blinkTimer.stop();
        blink.set(1.0);
        expiries.values().forEach(PauseTransition::stop);
        expiries.clear();
        active.clear();
        pending.clear();
        landingPiece = null;
        animations.stopAll();
        live.values().forEach(v ->
                v.getFace().setExpression(PieceExpression.NEUTRAL));
    }

    // ------------------------------------------------------- Event bridge

    /**
     * Creates the listener that turns real game events into reactions.
     * Rules stay in the Model: the listener only reads state.
     */
    public GameEventListener listenerFor(GameState state) {
        return new GameEventListener() {
            private final Map<PlayerEntry, Piece> lastLanded = new LinkedHashMap<>();

            @Override
            public void onDiceRolled(PlayerEntry player, int steps) {
                if (steps != 6) {
                    return;
                }
                for (Piece piece : state.getPieces(player)) {
                    if (!piece.isFinished()) {
                        react(piece, PieceReaction.HAPPY_DICE_SIX);
                    }
                }
            }

            @Override
            public void onPieceLanded(PlayerEntry mover, Piece piece) {
                lastLanded.put(mover, piece);
                willLand(piece);
                if (piece.isFinished()) {
                    react(piece, PieceReaction.HOME_VICTORY);
                    return;
                }
                if (piece.isInCastle()) {
                    return;
                }
                BoardCell cell = state.getBoardCell(piece).orElse(null);
                if (cell != null && state.isProtectedSquare(cell)) {
                    react(piece, PieceReaction.SAFE_SQUARE_SPARKLE);
                }
            }

            @Override
            public void onQuestionAnswered(PlayerEntry player, boolean correct) {
                Piece piece = lastLanded.get(player);
                if (piece == null) {
                    // A question without a landing this session (resumed
                    // game): use the player's furthest piece on the board.
                    for (Piece candidate : state.getPieces(player)) {
                        if (!candidate.isInCastle() && !candidate.isFinished()
                                && (piece == null || candidate.getProgress()
                                        > piece.getProgress())) {
                            piece = candidate;
                        }
                    }
                }
                if (piece == null) {
                    return;
                }
                react(piece, correct ? PieceReaction.CORRECT_ANSWER
                        : PieceReaction.WRONG_ANSWER);
            }
        };
    }
}
