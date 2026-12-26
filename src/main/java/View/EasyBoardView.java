package View;



import java.util.ArrayList;

import java.util.HashMap;

import java.util.List;

import java.util.Map;

import java.util.function.Consumer;



import Model.EasyBoard;

import Model.EasyBoard.BoardCell;

import Model.GameSetup.PlayerColor;

import Model.GameSetup.PlayerEntry;

import Model.GameState;

import Model.Piece;



import javafx.geometry.Pos;

import javafx.scene.Cursor;

import javafx.scene.canvas.Canvas;

import javafx.scene.canvas.GraphicsContext;

import javafx.scene.paint.LinearGradient;

import javafx.animation.Interpolator;

import javafx.animation.KeyFrame;

import javafx.animation.KeyValue;

import javafx.animation.ScaleTransition;

import javafx.animation.Timeline;
import javafx.animation.PauseTransition;

import javafx.scene.layout.Pane;

import javafx.scene.text.Font;

import javafx.scene.text.FontWeight;

import javafx.util.Duration;

import javafx.scene.control.Label;

import javafx.scene.layout.GridPane;

import javafx.scene.layout.StackPane;

import javafx.scene.paint.Color;

import javafx.scene.shape.Circle;

import javafx.scene.effect.DropShadow;

import javafx.scene.paint.CycleMethod;

import javafx.scene.paint.RadialGradient;

import javafx.scene.paint.Stop;



/**

 * Visual representation of the Easy Ludo board.

 *

 * Board colors and castle positions are aligned

 * with the EasyBoard model.

 *

 * MVC Component: View

 * Iteration: 1

 */

public class EasyBoardView extends StackPane {



    private static final int BOARD_SIZE = 15;

    private static final int CELL_SIZE = 35;

    private static final int BOARD_PIXELS = BOARD_SIZE * CELL_SIZE;



    private final GridPane boardGrid;
    private GameThemePalette palette;
    private boolean highContrast;

    private final EasyBoard boardModel;

    /** Dynamic Safe-square backgrounds, aligned pixel-for-pixel to the base canvas. */
    private final Canvas safeArtwork = new Canvas(BOARD_PIXELS, BOARD_PIXELS);



    private final StackPane[][] cells =

            new StackPane[BOARD_SIZE][BOARD_SIZE];



    private Consumer<Piece> onPieceSelected;

    private List<Piece> selectablePieces = List.of();
    private Piece recommendedPiece;



    /** Transparent layer above the cells where a moving piece flies. */

    private final Pane movingLayer = new Pane();

    private final PieceReactionManager reactions =
            new PieceReactionManager(movingLayer, this::isAnimating);

    /** @return the manager that gives the pieces their faces and reactions */
    public PieceReactionManager getPieceReactions() {
        return reactions;
    }




    /** The piece currently being animated (drawn by the animation). */

    private Piece hiddenPiece;
    // View-only override: keep the victim on the landing cell until contact.
    private Piece pendingCapturedPiece;
    private BoardCell captureLanding;

    private boolean animating;

    private GameState lastState;
    private Consumer<Piece> onPieceHovered;


    /**

     * Builds a polished board background while retaining an

     * independent, interactive cell layer for game pieces.

     */

    public EasyBoardView() {
        this(Model.GameTheme.CLASSIC_PASTEL);
    }

    public EasyBoardView(Model.GameTheme theme) {
        this.palette = GameThemePalette.of(theme);

        boardModel = new EasyBoard();



        boardGrid = new GridPane();

        boardGrid.setAlignment(Pos.CENTER);
        boardGrid.setSnapToPixel(false);
        boardGrid.setMinSize(BOARD_PIXELS, BOARD_PIXELS);
        boardGrid.setPrefSize(BOARD_PIXELS, BOARD_PIXELS);
        boardGrid.setMaxSize(BOARD_PIXELS, BOARD_PIXELS);



        Canvas boardArtwork = new Canvas(BOARD_PIXELS, BOARD_PIXELS);

        boardArtwork.setMouseTransparent(true);

        paintBoard(boardArtwork.getGraphicsContext2D());



        createBoard();



        // The artwork never intercepts clicks. Pieces remain

        // inside their original 15x15 interactive cell grid.

        movingLayer.setMouseTransparent(true);

        movingLayer.setPickOnBounds(false);

        movingLayer.setMinSize(BOARD_PIXELS, BOARD_PIXELS);

        movingLayer.setPrefSize(BOARD_PIXELS, BOARD_PIXELS);

        movingLayer.setMaxSize(BOARD_PIXELS, BOARD_PIXELS);



        safeArtwork.setMouseTransparent(true);
        getChildren().addAll(boardArtwork, safeArtwork,
                PlayerSymbols.boardMarks(BOARD_SIZE,
                        color -> boardModel.getSharedTrackCell(
                                boardModel.getStartSquare(color))),
                boardGrid, movingLayer);
        setAlignment(Pos.CENTER);
        setMinSize(BOARD_PIXELS, BOARD_PIXELS);
        setPrefSize(BOARD_PIXELS, BOARD_PIXELS);
        setMaxSize(BOARD_PIXELS, BOARD_PIXELS);



        DropShadow boardShadow = new DropShadow();

        boardShadow.setRadius(15);

        boardShadow.setOffsetY(5);

        boardShadow.setColor(Color.rgb(105, 54, 85, 0.18));

        setEffect(boardShadow);
        HighContrast.observe(this, enabled -> {

            if (highContrast == enabled) {
                return;
            }

            highContrast = enabled;

            palette = GameThemePalette.of(theme, enabled);

            paintBoard(boardArtwork.getGraphicsContext2D());

            if (lastState != null) {
                paintSafeBackgrounds(lastState);
            }
        });

    }



    /**

     * Creates transparent cells over the artwork. Arrows, pieces,

     * and movement callbacks continue to use the original

     * model-aligned cell coordinates.

     */

    private void createBoard() {

        for (int row = 0; row < BOARD_SIZE; row++) {

            for (int col = 0; col < BOARD_SIZE; col++) {

                StackPane cell = new StackPane();

                cell.setMinSize(CELL_SIZE, CELL_SIZE);

                cell.setPrefSize(CELL_SIZE, CELL_SIZE);

                cell.setMaxSize(CELL_SIZE, CELL_SIZE);

                cell.setStyle("-fx-background-color: transparent;");



                addArrow(cell, row, col);

                addStartMarker(cell, row, col);

                cells[row][col] = cell;

                boardGrid.add(cell, col, row);

            }

        }

    }



    /**

     * Draws the complete board in a single pass, preventing

     * seams in the center and removing unnecessary grid lines

     * from the four colored castles.

     *

     * @param gc drawing surface behind the interactive pieces

     */

    private void paintBoard(GraphicsContext gc) {

        gc.save();

        clipRoundedBoard(gc);



        gc.setFill(Color.web(palette.boardSurface()));

        gc.fillRect(0, 0, BOARD_PIXELS, BOARD_PIXELS);



        drawCastle(gc, PlayerColor.GREEN, 0, 0);

        drawCastle(gc, PlayerColor.YELLOW, 0, 9);

        drawCastle(gc, PlayerColor.RED, 9, 0);

        drawCastle(gc, PlayerColor.BLUE, 9, 9);



        drawCrossTrack(gc);

        drawClassicFinish(gc);



        gc.restore();



        // Fine frame visible on both light and colored corners.

        gc.setStroke(Color.web(palette.frame()));

        gc.setLineWidth(2.0);

        gc.strokeRoundRect(

                1, 1, BOARD_PIXELS - 2, BOARD_PIXELS - 2,

                18, 18);

    }



    /**

     * Clips the board artwork to gently rounded corners.

     *

     * @param gc board drawing surface

     */

    private void clipRoundedBoard(GraphicsContext gc) {

        double size = BOARD_PIXELS;

        double r = 15;



        gc.beginPath();

        gc.moveTo(r, 0);

        gc.lineTo(size - r, 0);

        gc.quadraticCurveTo(size, 0, size, r);

        gc.lineTo(size, size - r);

        gc.quadraticCurveTo(size, size, size - r, size);

        gc.lineTo(r, size);

        gc.quadraticCurveTo(0, size, 0, size - r);

        gc.lineTo(0, r);

        gc.quadraticCurveTo(0, 0, r, 0);

        gc.closePath();

        gc.clip();

    }



    /**

     * Creates one elegant, uncluttered home zone with a white

     * inset panel and four subtle circular piece docks.

     * The dock centers exactly match getCastleCell().

     *

     * @param gc board drawing surface

     * @param color player color

     * @param baseRow top row of this 6x6 home zone

     * @param baseCol left column of this 6x6 home zone

     */

    private void drawCastle(

            GraphicsContext gc,

            PlayerColor color,

            int baseRow,

            int baseCol) {



        double x = baseCol * CELL_SIZE;

        double y = baseRow * CELL_SIZE;

        double zone = 6.0 * CELL_SIZE;

        Color base = Color.web(getPlayerColor(color));



        // A gentle gradient gives the home areas some depth.

        gc.setFill(new LinearGradient(

                0, 0, 1, 1, true, CycleMethod.NO_CYCLE,

                new Stop(0, base.interpolate(Color.web(palette.surface()), 0.80)),

                new Stop(1, base.interpolate(Color.web(palette.surface()), 0.88))));

        gc.fillRect(x, y, zone, zone);



        double inset = CELL_SIZE * 0.67;

        double innerX = x + inset;

        double innerY = y + inset;

        double innerSize = zone - 2 * inset;



        gc.setFill(Color.rgb(100, 55, 82, 0.09));

        gc.fillRoundRect(

                innerX, innerY + 3, innerSize, innerSize,

                24, 24);



        gc.setFill(Color.web(palette.surface()));

        gc.fillRoundRect(

                innerX, innerY, innerSize, innerSize,

                24, 24);

        gc.setStroke(highContrast
                ? Color.web(palette.frame())
                : base.interpolate(Color.WHITE, 0.47));

        gc.setLineWidth(2.0);

        gc.strokeRoundRect(

                innerX + 1, innerY + 1,

                innerSize - 2, innerSize - 2,

                24, 24);



        // These positions match IDs 0, 1, 2, 3 in the Model.

        for (int rowOffset : new int[] {1, 4}) {

            for (int colOffset : new int[] {1, 4}) {

                double cx = (baseCol + colOffset + 0.5) * CELL_SIZE;

                double cy = (baseRow + rowOffset + 0.5) * CELL_SIZE;



                gc.setFill(base.interpolate(Color.web(palette.surface()), 0.86));

                gc.fillOval(cx - 16, cy - 16, 32, 32);

                gc.setStroke(highContrast
                        ? Color.web(palette.frame())
                        : base.interpolate(Color.WHITE, 0.30));

                gc.setLineWidth(1.7);

                gc.strokeOval(cx - 16, cy - 16, 32, 32);

            }

        }

    }



    /**

     * Draws the cross-shaped track and colored home paths.

     * All colored path positions come from EasyBoard, so this

     * method cannot change movement rules or track order.

     *

     * @param gc board drawing surface

     */

    private void drawCrossTrack(GraphicsContext gc) {

        for (int row = 0; row < BOARD_SIZE; row++) {

            for (int col = 0; col < BOARD_SIZE; col++) {

                if (!isCrossCell(row, col) || isFinishCell(row, col)) {

                    continue;

                }



                double x = col * CELL_SIZE;

                double y = row * CELL_SIZE;



                gc.setFill(Color.web(getCellColor(row, col)));

                gc.fillRect(x, y, CELL_SIZE, CELL_SIZE);



                gc.setStroke(Color.web(palette.grid()));

                gc.setLineWidth(0.85);

                gc.strokeRect(

                        x + 0.4, y + 0.4,

                        CELL_SIZE - 0.8, CELL_SIZE - 0.8);

            }

        }

    }



    /**

     * Adds the # marker to each player's protected starting square

     * (FR-2.5, FR-3.2). The four squares come from the EasyBoard

     * model, the same squares where a released piece lands.

     *

     * @param cell the interactive cell being created

     * @param row board row

     * @param col board column

     */

    private void addStartMarker(StackPane cell, int row, int col) {

        for (PlayerColor color : PlayerColor.values()) {

            BoardCell start = boardModel.getSharedTrackCell(

                    boardModel.getStartSquare(color));



            if (start.row() == row && start.col() == col) {

                Label marker = new Label("#");

                marker.setMouseTransparent(true);

                marker.setFont(Font.font(

                        "Segoe UI", FontWeight.EXTRA_BOLD, 24));

                marker.setTextFill(Color.WHITE);

                marker.setEffect(new DropShadow(

                        2.5, 0, 1, Color.rgb(60, 30, 50, 0.55)));

                marker.getStyleClass().add("start-marker");

                marker.setUserData("start-marker:" + color.name());

                cell.getChildren().add(marker);

            }

        }

    }



    /**

     * Draws the classic seamless finish: yellow above, blue

     * right, red below, green left, all meeting at one point.

     * This covers the entire 3x3 central area.

     *

     * @param gc board drawing surface

     */

    private void drawClassicFinish(GraphicsContext gc) {

        double left = 6.0 * CELL_SIZE;

        double top = 6.0 * CELL_SIZE;

        double side = 3.0 * CELL_SIZE;

        double right = left + side;

        double bottom = top + side;

        double middleX = left + side / 2.0;

        double middleY = top + side / 2.0;



        paintTriangle(gc, PlayerColor.YELLOW,

                new double[] {left, right, middleX},

                new double[] {top, top, middleY});

        paintTriangle(gc, PlayerColor.BLUE,

                new double[] {right, right, middleX},

                new double[] {top, bottom, middleY});

        paintTriangle(gc, PlayerColor.RED,

                new double[] {left, right, middleX},

                new double[] {bottom, bottom, middleY});

        paintTriangle(gc, PlayerColor.GREEN,

                new double[] {left, left, middleX},

                new double[] {top, bottom, middleY});



        gc.setStroke(Color.web("#705467"));

        gc.setLineWidth(1.2);

        gc.strokeLine(left, top, middleX, middleY);

        gc.strokeLine(right, top, middleX, middleY);

        gc.strokeLine(left, bottom, middleX, middleY);

        gc.strokeLine(right, bottom, middleX, middleY);



        gc.setStroke(Color.web("#C7AEBE"));

        gc.setLineWidth(1.4);

        gc.strokeRect(left, top, side, side);

    }



    /**

     * Paints one wedge of the central finish.

     *

     * @param gc board drawing surface

     * @param color wedge player color

     * @param xs three X coordinates

     * @param ys three Y coordinates

     */

    private void paintTriangle(

            GraphicsContext gc,

            PlayerColor color,

            double[] xs,

            double[] ys) {

        gc.setFill(Color.web(getPlayerColor(color)));

        gc.fillPolygon(xs, ys, 3);

    }



    /**

     * Checks whether a cell lies in the middle cross.

     *

     * @param row board row

     * @param col board column

     * @return true for vertical or horizontal track lanes

     */

    private boolean isCrossCell(int row, int col) {

        return (row >= 6 && row <= 8)

                || (col >= 6 && col <= 8);

    }



    /**

     * Checks whether a cell is within the nine-cell finish.

     *

     * @param row board row

     * @param col board column

     * @return true for the 3x3 central finish

     */

    private boolean isFinishCell(int row, int col) {

        return row >= 6 && row <= 8 && col >= 6 && col <= 8;

    }



    /**

     * Adds a direction arrow at each player's home entry.

     *

     * @param cell transparent interactive cell

     * @param row board row

     * @param col board column

     */

    private void addArrow(StackPane cell, int row, int col) {

        for (PlayerColor color : PlayerColor.values()) {

            BoardCell arrow = boardModel.getArrowSquare(color);

            if (arrow.row() == row && arrow.col() == col) {

                Label label = new Label("\u279C");

                label.setMouseTransparent(true);

                label.setStyle(
                        "-fx-font-size: 23px;"
                        + "-fx-font-weight: bold;");

                label.setTextFill(Color.web(getPlayerColor(color)));
                label.getStyleClass().add("board-arrow-marker");

                switch (color) {

                    case RED -> label.setRotate(-90);

                    case GREEN -> label.setRotate(0);

                    case YELLOW -> label.setRotate(90);

                    case BLUE -> label.setRotate(180);

                }

                cell.getChildren().add(label);

            }

        }

    }



    /**

     * Reports whether a piece-movement animation is running.

     *

     * @return true while a piece is hopping across the board

     */

    public boolean isAnimating() {

        return animating;

    }



    /**

     * Animates a piece square by square after the Model has already

     * moved it. The piece hops through every square of its path, so

     * the number of hops always equals the die value (a release from

     * the castle is one hop onto the # start square). The Model is

     * never touched here; the animation only draws.

     *

     * @param gameState the game, already updated by the Model

     * @param piece the piece that just moved

     * @param fromProgress the piece's progress before the move

     *        (-1 when it was in the castle)

     * @param onFinished called once the piece has arrived

     */

    public void animateMove(GameState gameState, Piece piece,
            int fromProgress, Runnable onFinished) {
        animateMove(gameState, piece, fromProgress, null, onFinished);
    }

    /**
     * The Model already resolved the move. Render the victim at the collision
     * square until the mover arrives, then animate its return to the castle.
     * Input stays locked throughout both animations and the contact pause.
     */
    void animateMove(GameState gameState, Piece piece, int fromProgress,
            Piece captured, Runnable onFinished) {
        if (animating) return;
        if (ReducedMotion.isEnabled(this)) {

            animating = true;

            reactions.willLand(piece);

            if (captured != null) {
                reactions.captured(captured);
            }

            lastState = gameState;

            javafx.application.Platform.runLater(
                    () -> finishMove(onFinished));

            return;
        }

        List<BoardCell> path = new ArrayList<>();
        int toProgress = piece.getProgress();
        if (fromProgress < 0) {
            path.add(getCastleCell(piece.getColor(), piece.getId()));
            for (int progress = 0; progress <= toProgress; progress++) {
                path.add(gameState.getBoardCellAt(
                        piece.getColor(), progress).orElseThrow());
            }
        } else if (toProgress >= 0) {
            int direction = toProgress < fromProgress ? -1 : 1;
            for (int progress = fromProgress;
                    direction > 0 ? progress <= toProgress : progress >= toProgress;
                    progress += direction) {
                path.add(gameState.getBoardCellAt(
                        piece.getColor(), progress).orElseThrow());
            }
        }

        if (path.size() < 2) {
            renderPieces(gameState);
            reactions.settled();
            if (onFinished != null) onFinished.run();
            return;
        }

        BoardCell landing = path.get(path.size() - 1);
        pendingCapturedPiece = captured;
        captureLanding = captured == null ? null : landing;
        animating = true;
        reactions.willLand(piece);

        playPath(gameState, piece, path, Motion.STEP_MILLIS, () -> {
            if (captured == null) {
                finishMove(onFinished);
                return;
            }

            // Show both pieces together on the landing cell before the victim leaves.
            renderPieces(lastState);
            PauseTransition contact = new PauseTransition(Motion.ms(Motion.STEP_MILLIS));
            contact.setOnFinished(event -> {
                pendingCapturedPiece = null;
                captureLanding = null;
                reactions.captured(captured);
                playPath(lastState, captured, List.of(landing, getCastleCell(captured.getColor(), captured.getId())),
                        2 * Motion.STEP_MILLIS, () -> finishMove(onFinished));
            });
            contact.play();
        });
    }

    /** Draw a path without modifying any Model state or releasing the input lock. */
    private void playPath(GameState gameState, Piece piece, List<BoardCell> path,
            double stepMillis, Runnable afterPath) {
        hiddenPiece = piece;
        renderPieces(gameState);

        Circle flyer = createPieceGraphic(piece.getColor(), false);
        flyer.setMouseTransparent(true);
        flyer.setCenterX(centerX(path.get(0)));
        flyer.setCenterY(centerY(path.get(0)));
        flyer.setEffect(new DropShadow(
                9, 0, 4, Color.rgb(70, 35, 55, 0.45)));
        movingLayer.getChildren().add(flyer);
        Runnable removeFace = reactions.attachFlyerFace(piece, flyer);

        Timeline timeline = new Timeline();
        for (int i = 1; i < path.size(); i++) {
            double halfway = (i - 0.5) * stepMillis;
            double finished = i * stepMillis;
            BoardCell target = path.get(i);
            timeline.getKeyFrames().addAll(
                    new KeyFrame(Duration.millis(halfway),
                            new KeyValue(flyer.scaleXProperty(), 1.32),
                            new KeyValue(flyer.scaleYProperty(), 1.32)),
                    new KeyFrame(Duration.millis(finished),
                            new KeyValue(flyer.centerXProperty(),
                                    centerX(target), Interpolator.EASE_BOTH),
                            new KeyValue(flyer.centerYProperty(),
                                    centerY(target), Interpolator.EASE_BOTH),
                            new KeyValue(flyer.scaleXProperty(), 1.0),
                            new KeyValue(flyer.scaleYProperty(), 1.0)));
        }
        timeline.setRate(Motion.speed());
        timeline.setOnFinished(event -> {
            movingLayer.getChildren().remove(flyer);
            removeFace.run();
            hiddenPiece = null;
            afterPath.run();
        });
        timeline.play();
    }

    private void finishMove(Runnable onFinished) {
        pendingCapturedPiece = null;
        captureLanding = null;
        renderPieces(lastState);
        animating = false;
        reactions.settled();
        if (onFinished != null) onFinished.run();
    }

    private static double centerX(BoardCell cell) {

        return (cell.col() + 0.5) * CELL_SIZE;

    }



    private static double centerY(BoardCell cell) {

        return (cell.row() + 0.5) * CELL_SIZE;

    }



    /**

     * Registers the piece selection callback.

     */

    public void setOnPieceSelected(Consumer<Piece> handler) {

        this.onPieceSelected = handler;

    }



    /**

     * Defines the pieces that may legally move.

     */

    public void setSelectablePieces(List<Piece> pieces) {



        if (pieces == null) {

            throw new IllegalArgumentException(

                    "Selectable pieces cannot be null.");

        }



        selectablePieces = List.copyOf(pieces);
        recommendedPiece = null;

    }
    public void setRecommendedPiece(Piece piece) {

        recommendedPiece = selectablePieces.contains(piece)
                ? piece
                : null;
    }



    /**
     * Paints Safe squares on a dedicated canvas, using the exact coordinates
     * and the same cell borders as the Easy board artwork. The visual layer
     * does not influence the random locations or protection rules in Model.
     *
     * Painting the background on a Label instead made it cover grid lines and
     * depend on Label sizing, unlike the Medium/Hard board rendering.
     */
    private void paintSafeBackgrounds(GameState gameState) {
        GraphicsContext gc = safeArtwork.getGraphicsContext2D();
        gc.clearRect(0, 0, BOARD_PIXELS, BOARD_PIXELS);
        for (BoardCell safe : gameState.getBoardTopology().getSafeSquares()) {
            int row = safe.row();
            int col = safe.col();
            if (row < 0 || row >= BOARD_SIZE || col < 0 || col >= BOARD_SIZE) {
                throw new IllegalStateException("Safe square outside Easy board: " + safe);
            }

            double x = col * CELL_SIZE;
            double y = row * CELL_SIZE;
            gc.setFill(Color.web("#C6EBD8"));
            gc.fillRect(x, y, CELL_SIZE, CELL_SIZE);
            gc.setStroke(Color.web(palette.grid()));
            gc.setLineWidth(0.85);
            gc.strokeRect(x + 0.4, y + 0.4,
                    CELL_SIZE - 0.8, CELL_SIZE - 0.8);
        }

        // Restore the outer board frame above the dynamic Safe layer.
        // This also keeps the frame visible when Safe is on an edge cell.
        gc.setStroke(Color.web(palette.frame()));
        gc.setLineWidth(2.0);
        gc.strokeRoundRect(1, 1, BOARD_PIXELS - 2, BOARD_PIXELS - 2, 18, 18);
    }

    /**

     * Renders all pieces from GameState.

     */

    public void renderPieces(GameState gameState) {



        if (gameState == null) {

            throw new IllegalArgumentException(

                    "Game state cannot be null.");

        }



        lastState = gameState;
        paintSafeBackgrounds(gameState);



        // Remove previous Safe markers.

        for (StackPane[] row : cells) {

            for (StackPane cell : row) {

                cell.getChildren().removeIf(

                        node -> "safe-marker".equals(node.getUserData())

                );

            }

        }



        // Marker Labels stay transparent; Canvas supplies the mint background.
        // This also keeps the existing "safe-marker" tags for UI tests.
        for (BoardCell safe :
                gameState.getBoardTopology().getSafeSquares()) {

            Label marker = new Label("★");
            marker.getStyleClass().add("board-special-marker");
            marker.setUserData("safe-marker");
            marker.setMouseTransparent(true);
            marker.setAlignment(Pos.CENTER);
            marker.setFont(Font.font(
                    "Segoe UI", FontWeight.EXTRA_BOLD,
                    Math.max(12, CELL_SIZE * 0.55)));
            marker.setTextFill(Color.web("#267651"));
            marker.setMinSize(CELL_SIZE, CELL_SIZE);
            marker.setPrefSize(CELL_SIZE, CELL_SIZE);
            marker.setMaxSize(CELL_SIZE, CELL_SIZE);
            marker.setStyle("-fx-background-color: transparent; -fx-padding: 0;");

            cells[safe.row()][safe.col()].getChildren().add(marker);
        }



        reactions.beginRender();
        // Remove previous pieces, preserving arrows.

        for (StackPane[] row : cells) {

            for (StackPane cell : row) {



                cell.getChildren().removeIf(

                        node -> "pieces".equals(node.getUserData())

                );

            }

        }



        Map<BoardCell, List<Piece>> positions =

                new HashMap<>();



        for (PlayerEntry player : gameState.getPlayers()) {



            for (Piece piece : gameState.getPieces(player)) {



                // The animation draws this piece while it moves.

                if (piece == hiddenPiece) {

                    continue;

                }



                BoardCell position;



                if (piece == pendingCapturedPiece) {
                    position = captureLanding;
                } else if (piece.isInCastle()) {



                    position = getCastleCell(

                            piece.getColor(),

                            piece.getId()

                    );



                } else {



                    // The model determines the real

                    // location of a piece on the board.

                    position = gameState.getBoardCell(piece)

                            .orElse(null);



                    // Finished pieces may not have

                    // a regular board coordinate.

                    if (position == null) {

                        continue;

                    }

                }



                positions.computeIfAbsent(

                        position,

                        key -> new ArrayList<>()

                ).add(piece);

            }

        }



        // Draw pieces at their current positions.

        for (Map.Entry<BoardCell, List<Piece>> entry

                : positions.entrySet()) {



            BoardCell position = entry.getKey();



            GridPane pieceGroup = new GridPane();

            pieceGroup.setAlignment(Pos.CENTER);

            pieceGroup.setHgap(1);

            pieceGroup.setVgap(1);

            pieceGroup.setUserData("pieces");



            List<Piece> piecesHere = entry.getValue();



            for (int i = 0; i < piecesHere.size(); i++) {



                Piece piece = piecesHere.get(i);



                Circle graphic = createPieceGraphic(

                        piece.getColor(),

                        piecesHere.size() > 1

                );



                // Allow selection only for legal pieces.

                if (selectablePieces.contains(piece)) {



                    graphic.setStroke(Color.GOLD);

                    graphic.setStrokeWidth(3);

                    graphic.setCursor(Cursor.HAND);
                    if (piece == recommendedPiece) {

                        graphic.getStyleClass().add("recommended-piece");

                        graphic.setStrokeWidth(5);

                        graphic.setEffect(new DropShadow(
                                16, 0, 0, Color.web("#9333EA")));

                        graphic.setAccessibleText(
                                "Recommended piece " + (piece.getId() + 1));
                    }


                    KeyboardNavigation.registerPiece(
                            graphic, piece, () -> {

                                if (!animating && onPieceSelected != null) {
                                    onPieceSelected.accept(piece);
                                }
                            });
                    graphic.setOnMouseEntered(event -> {

                        animateSelectablePiece(graphic, 1.14);

                        if (!animating && onPieceHovered != null) {

                            onPieceHovered.accept(piece);
                        }
                    });

                    graphic.setOnMouseExited(event -> {

                        animateSelectablePiece(graphic, 1.0);

                        if (onPieceHovered != null) {

                            onPieceHovered.accept(null);
                        }
                    });



                    graphic.setOnMouseClicked(event -> {



                        if (onPieceSelected != null) {

                            onPieceSelected.accept(piece);

                        }



                        event.consume();

                    });

                }



                reactions.decorate(piece, graphic, pieceGroup, i % 2, i / 2);

            }



            cells[position.row()][position.col()]

                    .getChildren().add(pieceGroup);

        }

    }



    /**

     * Gently enlarges selectable pieces on hover without changing

     * the hit target, board position, or game rules.

     *

     * @param piece interactive piece graphic

     * @param size target scale multiplier

     */

    private void animateSelectablePiece(Circle piece, double size) {

        if (ReducedMotion.isEnabled(this)) {
            piece.setScaleX(1.0);
            piece.setScaleY(1.0);
            return;
        }

        ScaleTransition animation = new ScaleTransition(

                Duration.millis(125), piece);

        animation.setToX(size);

        animation.setToY(size);

        animation.play();

    }



    /**

     * Returns the castle cell for piece IDs 0-3.

     *

     * Castle positions match EasyBoard:

     *

     * GREEN  | YELLOW

     * -------+-------

     * RED    | BLUE

     */

    private BoardCell getCastleCell(

            PlayerColor color, int pieceId) {



        int baseRow = switch (color) {

            case GREEN, YELLOW -> 0;

            case RED, BLUE -> 9;

        };



        int baseCol = switch (color) {

            case GREEN, RED -> 0;

            case YELLOW, BLUE -> 9;

        };



        int rowOffset = pieceId / 2 == 0 ? 1 : 4;

        int colOffset = pieceId % 2 == 0 ? 1 : 4;



        return new BoardCell(

                baseRow + rowOffset,

                baseCol + colOffset

        );

    }





    /**

     * Creates a 3D-style Ludo piece with

     * a soft highlight and subtle shadow.

     */

    private Circle createPieceGraphic(

            PlayerColor color, boolean crowded) {



        double radius = crowded ? 6 : 11;



        Circle piece = new Circle(radius);



        Color baseColor =

                Color.web(getPlayerColor(color));



        // Create a soft 3D color gradient.

        RadialGradient gradient = new RadialGradient(

                0,

                0,

                0.30,

                0.25,

                0.85,

                true,

                CycleMethod.NO_CYCLE,

                new Stop(0.0,

                        baseColor.interpolate(Color.WHITE, 0.45)),

                new Stop(0.45, baseColor),

                new Stop(1.0, baseColor.darker())

        );



        piece.setFill(gradient);



        // White border keeps pieces visible

        // on matching colored squares.

        piece.setStroke(Color.WHITE);

        piece.setStrokeWidth(2);



        // Subtle shadow adds depth.

        DropShadow shadow = new DropShadow();

        shadow.setRadius(5);

        shadow.setOffsetY(2);

        shadow.setColor(

                Color.rgb(70, 35, 55, 0.30)

        );



        piece.setEffect(shadow);



        return piece;

    }





    /**

     * Determines the background color of each cell.

     *

     * Castle colors match the paths defined

     * by the EasyBoard model.

     */

    private String getCellColor(int row, int col) {



        // GREEN castle: top-left.

        if (row < 6 && col < 6) {

            return "#DFF1E6";

        }



        // YELLOW castle: top-right.

        if (row < 6 && col >= 9) {

            return "#FCF2C8";

        }



        // RED castle: bottom-left.

        if (row >= 9 && col < 6) {

            return "#F8DDE5";

        }



        // BLUE castle: bottom-right.

        if (row >= 9 && col >= 9) {

            return "#DDEBFB";

        }



        // Colored home paths.

        for (PlayerColor color : PlayerColor.values()) {



            for (BoardCell cell :

                    boardModel.getHomePathCells(color)) {



                if (cell.row() == row && cell.col() == col) {

                    return getPlayerColor(color);

                }

            }

        }



        // Colored starting squares.

        for (PlayerColor color : PlayerColor.values()) {



            BoardCell start = boardModel.getSharedTrackCell(

                    boardModel.getStartSquare(color)

            );



            if (start.row() == row && start.col() == col) {

                return getPlayerColor(color);

            }

        }



        // Shared track.

        if (isTrackCell(row, col)) {

            return palette.track();

        }



        return palette.boardSurface();

    }



    /**

     * Checks whether the cell is part of

     * the 52-square shared track.

     */

    private boolean isTrackCell(int row, int col) {



        for (BoardCell cell :

                boardModel.getSharedTrackCells()) {



            if (cell.row() == row && cell.col() == col) {

                return true;

            }

        }



        return false;

    }



    /**

     * Returns the visual color of a player.

     */

    private String getPlayerColor(PlayerColor color) {



        return switch (color) {

            case RED -> "#E85561";

            case BLUE -> "#4A90E2";

            case GREEN -> "#49B77C";

            case YELLOW -> "#F0C541";

        };

    }
    public void setOnPieceHovered(Consumer<Piece> handler) {

        onPieceHovered = handler;
    }
}
