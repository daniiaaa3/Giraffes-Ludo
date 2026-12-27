package View;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

import Model.CustomBoardEditor;
import Model.CustomBoardEditor.SquareType;
import Model.EasyBoard;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameTheme;
import Model.HardBoard;
import Model.MediumBoard;

import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Interactive board preview for Custom Board Studio.
 *
 * Displays the existing board geometry without changing
 * movement rules or modifying the editor directly.
 *
 * MVC Component: View
 */
public final class CustomBoardGridView extends Region {

    private final CustomBoardEditor editor;
    private final GameTheme theme;

    private GameThemePalette palette;

    private final int size;
    private final int inset;

    private final Canvas artwork = new Canvas();
    private final Canvas playerMarks;

    private final Set<BoardCell> sharedTrack;

    private final Map<BoardCell, PlayerColor> starts =
            new HashMap<>();

    private final Map<BoardCell, PlayerColor> arrows =
            new HashMap<>();

    private final Map<BoardCell, PlayerColor> home =
            new HashMap<>();

    private final Map<BoardCell, Button> editableButtons =
            new HashMap<>();

    private Consumer<BoardCell> onCellSelected =
            cell -> {};

    public CustomBoardGridView(
            CustomBoardEditor editor,
            GameTheme theme) {

        this.editor = Objects.requireNonNull(editor);
        this.theme = Objects.requireNonNull(theme);

        this.palette = GameThemePalette.of(theme);

        this.size = editor.getRules().getBoardSize();
        this.inset = (size - 15) / 2;

        this.sharedTrack = new HashSet<>(
                editor.getRules().getSharedTrack());

        setId("custom-board-grid");

        setMinSize(380, 380);
        setPrefSize(525, 525);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);

        setAccessibleText(
                "Custom " + editor.getDifficulty()
                        + " board editor");

        indexGeometry();

        artwork.setMouseTransparent(true);

        getChildren().add(artwork);

        createEditableButtons();

        playerMarks = PlayerSymbols.boardMarks(
                size,
                color -> starts.entrySet()
                        .stream()
                        .filter(entry ->
                                entry.getValue() == color)
                        .map(Map.Entry::getKey)
                        .findFirst()
                        .orElseThrow());

        getChildren().add(playerMarks);

        HighContrast.observe(this, enabled -> {

            palette = GameThemePalette.of(
                    this.theme, enabled);

            refresh();
        });

        refresh();
    }

    /**
     * Reuses the original board coordinate definitions.
     */
    private void indexGeometry() {

        switch (editor.getDifficulty()) {

            case EASY -> {

                EasyBoard board = new EasyBoard();

                for (PlayerColor color
                        : PlayerColor.values()) {

                    starts.put(
                            board.getSharedTrackCell(
                                    board.getStartSquare(color)),
                            color);

                    arrows.put(
                            board.getArrowSquare(color),
                            color);

                    addHome(
                            board.getHomePathCells(color),
                            color);
                }
            }

            case MEDIUM -> {

                MediumBoard board =
                        new MediumBoard(new Random(0));

                for (PlayerColor color
                        : PlayerColor.values()) {

                    starts.put(
                            board.getStartSquareCell(color),
                            color);

                    arrows.put(
                            board.getOuterArrowSquare(color),
                            color);

                    arrows.put(
                            board.getInnerArrowSquare(color),
                            color);

                    addHome(
                            board.getHomePathCells(color),
                            color);
                }
            }

            case HARD -> {

                HardBoard board =
                        new HardBoard(new Random(0));

                for (PlayerColor color
                        : PlayerColor.values()) {

                    starts.put(
                            board.getStartSquareCell(color),
                            color);

                    arrows.put(
                            board.getOuterArrowSquare(color),
                            color);

                    arrows.put(
                            board.getMiddleArrowSquare(color),
                            color);

                    arrows.put(
                            board.getInnerArrowSquare(color),
                            color);

                    addHome(
                            board.getHomePathCells(color),
                            color);
                }
            }
        }
    }

    private void addHome(
            List<BoardCell> cells,
            PlayerColor color) {

        for (BoardCell cell : cells) {
            home.put(cell, color);
        }
    }

    private void createEditableButtons() {

        for (BoardCell cell
                : editor.getRules().getEditableCells()) {

            Button button = new Button();

            button.setId(
                    "custom-cell-"
                            + cell.row() + "-"
                            + cell.col());

            button.getStyleClass()
                    .add("custom-board-cell");

            button.setUserData(cell);

            button.setMinSize(0, 0);

            button.setMaxSize(
                    Double.MAX_VALUE,
                    Double.MAX_VALUE);

            button.setFocusTraversable(true);

            button.setOnAction(event ->
                    onCellSelected.accept(cell));

            button.focusedProperty().addListener(
                    (observable, previous, focused) ->
                            updateButton(cell, button));

            editableButtons.put(cell, button);

            getChildren().add(button);
        }
    }

    public void setOnCellSelected(
            Consumer<BoardCell> handler) {

        onCellSelected =
                Objects.requireNonNull(handler);
    }

    /**
     * Refreshes the visible layout after an editor operation.
     * Existing buttons are retained to preserve keyboard focus.
     */
    public void refresh() {

        editableButtons.forEach(this::updateButton);

        paintBoard();

        requestLayout();
    }

    public int getBoardSize() {
        return size;
    }

    Button getCellButton(BoardCell cell) {
        return editableButtons.get(cell);
    }

    private void updateButton(
            BoardCell cell, Button button) {

        SquareType type = editor.getSquareType(cell);

        String symbol = switch (type) {

            case EMPTY -> "";
            case SAFE -> "\u2605";
            case QUESTION_EASY -> "?E";
            case QUESTION_MEDIUM -> "?M";
            case QUESTION_HARD -> "?H";
            case SURPRISE -> "\uD83C\uDF81";
        };

        String background = switch (type) {

            case EMPTY -> palette.track();
            case SAFE -> "#C6EBD8";
            case QUESTION_EASY -> "#D8F3DF";
            case QUESTION_MEDIUM -> "#FFE9A6";
            case QUESTION_HARD -> "#F8C6CB";
            case SURPRISE -> "#F3D5F1";
        };

        String foreground = switch (type) {

            case EMPTY -> palette.text();
            case SAFE -> "#005A38";
            case QUESTION_EASY -> "#205F39";
            case QUESTION_MEDIUM -> "#624600";
            case QUESTION_HARD -> "#842638";
            case SURPRISE -> "#6B285F";
        };

        String border = button.isFocused()
                ? palette.frame()
                : palette.grid();

        double borderWidth = button.isFocused()
                ? 2.5 : 0.7;

        button.setText(symbol);

        button.setAccessibleText(
                "Row " + (cell.row() + 1)
                        + ", column " + (cell.col() + 1)
                        + ": " + description(type));

        button.setStyle(
                "-fx-background-color: "
                        + background + ";"
                + "-fx-text-fill: "
                        + foreground + ";"
                + "-fx-border-color: "
                        + border + ";"
                + "-fx-border-width: "
                        + borderWidth + ";"
                + "-fx-background-radius: 0;"
                + "-fx-border-radius: 0;"
                + "-fx-background-insets: 0;"
                + "-fx-border-insets: 0;"
                + "-fx-padding: 0;"
                + "-fx-font-size: 12px;"
                + "-fx-font-weight: bold;"
                + "-fx-cursor: hand;"
                + "-fx-text-overrun: clip;");
    }

    private static String description(SquareType type) {

        return switch (type) {

            case EMPTY -> "Empty square";
            case SAFE -> "Safe square";

            case QUESTION_EASY ->
                    "Easy question square";

            case QUESTION_MEDIUM ->
                    "Medium question square";

            case QUESTION_HARD ->
                    "Hard question square";

            case SURPRISE -> "Surprise square";
        };
    }

    /**
     * Keeps the board square when its container is resized.
     */
    @Override
    protected void layoutChildren() {

        double side = Math.min(getWidth(), getHeight());

        if (side <= 0) {
            return;
        }

        double left = (getWidth() - side) / 2;

        double top = (getHeight() - side) / 2;

        double cellSize = side / size;

        artwork.setWidth(side);
        artwork.setHeight(side);

        artwork.relocate(left, top);

        editableButtons.forEach((cell, button) -> {

            button.resizeRelocate(

                    left + cell.col() * cellSize,

                    top + cell.row() * cellSize,

                    cellSize,

                    cellSize);
        });

        double scale = side / 525.0;

        playerMarks.setScaleX(scale);
        playerMarks.setScaleY(scale);

        playerMarks.relocate(

                left + (side - 525) / 2,

                top + (side - 525) / 2);

        paintBoard();
    }

    private void paintBoard() {

        double side = artwork.getWidth();

        if (side <= 0) {
            return;
        }

        double cellSize = side / size;

        GraphicsContext gc =
                artwork.getGraphicsContext2D();

        gc.clearRect(0, 0, side, side);

        gc.setFill(Color.web(palette.boardSurface()));

        gc.fillRect(0, 0, side, side);

        for (BoardCell cell : sharedTrack) {

            paintCell(
                    gc,
                    cell,
                    palette.track(),
                    cellSize);
        }

        home.forEach((cell, color) -> {

            paintCell(
                    gc,
                    cell,
                    PlayerPalette.hex(color),
                    cellSize);
        });

        starts.forEach((cell, color) -> {

            paintCell(
                    gc,
                    cell,
                    PlayerPalette.hex(color),
                    cellSize);

            paintMarker(
                    gc, cell, "#",
                    "#111111", cellSize);
        });

        arrows.forEach((cell, color) -> {

            paintMarker(
                    gc,
                    cell,
                    arrowFor(color),
                    palette.text(),
                    cellSize);
        });

        drawCastle(
                gc, PlayerColor.GREEN,
                inset, inset, cellSize);

        drawCastle(
                gc, PlayerColor.YELLOW,
                inset, inset + 9, cellSize);

        drawCastle(
                gc, PlayerColor.RED,
                inset + 9, inset, cellSize);

        drawCastle(
                gc, PlayerColor.BLUE,
                inset + 9, inset + 9, cellSize);

        drawFinish(gc, cellSize);

        gc.setStroke(Color.web(palette.frame()));
        gc.setLineWidth(1.5);

        gc.strokeRect(
                0.75, 0.75,
                side - 1.5,
                side - 1.5);
    }

    private void paintCell(
            GraphicsContext gc,
            BoardCell cell,
            String background,
            double cellSize) {

        double x = cell.col() * cellSize;
        double y = cell.row() * cellSize;

        gc.setFill(Color.web(background));

        gc.fillRect(x, y, cellSize, cellSize);

        gc.setStroke(Color.web(palette.grid()));

        gc.setLineWidth(0.7);

        gc.strokeRect(x, y, cellSize, cellSize);
    }

    private void paintMarker(
            GraphicsContext gc,
            BoardCell cell,
            String marker,
            String color,
            double cellSize) {

        gc.setFill(Color.web(color));

        gc.setFont(Font.font(
                "System",
                FontWeight.BOLD,
                cellSize * 0.56));

        gc.setTextAlign(TextAlignment.CENTER);

        gc.setTextBaseline(VPos.CENTER);

        gc.fillText(
                marker,
                (cell.col() + 0.5) * cellSize,
                (cell.row() + 0.5) * cellSize);
    }

    private static String arrowFor(PlayerColor color) {

        return switch (color) {

            case RED -> "\u2191";
            case GREEN -> "\u2192";
            case YELLOW -> "\u2193";
            case BLUE -> "\u2190";
        };
    }

    private void drawCastle(
            GraphicsContext gc,
            PlayerColor color,
            int row,
            int col,
            double cellSize) {

        double x = col * cellSize;
        double y = row * cellSize;

        double zone = 6 * cellSize;

        Color playerColor =
                Color.web(PlayerPalette.hex(color));

        Color surface = Color.web(palette.surface());

        gc.setFill(
                playerColor.interpolate(surface, 0.80));

        gc.fillRect(x, y, zone, zone);

        double margin = cellSize * 0.65;

        double inner = zone - 2 * margin;

        gc.setFill(surface);

        gc.fillRoundRect(

                x + margin,

                y + margin,

                inner, inner,

                cellSize * 0.6,

                cellSize * 0.6);

        gc.setStroke(Color.web(palette.frame()));

        gc.setLineWidth(1.5);

        gc.strokeRoundRect(

                x + margin,

                y + margin,

                inner, inner,

                cellSize * 0.6,

                cellSize * 0.6);

        for (int rowOffset : new int[] {1, 4}) {

            for (int colOffset : new int[] {1, 4}) {

                double cx =
                        (col + colOffset + 0.5)
                                * cellSize;

                double cy =
                        (row + rowOffset + 0.5)
                                * cellSize;

                double radius = cellSize * 0.45;

                gc.setFill(playerColor.interpolate(
                        surface, 0.84));

                gc.fillOval(

                        cx - radius,

                        cy - radius,

                        radius * 2,

                        radius * 2);

                gc.setStroke(playerColor);

                gc.strokeOval(

                        cx - radius,

                        cy - radius,

                        radius * 2,

                        radius * 2);
            }
        }
    }

    private void drawFinish(
            GraphicsContext gc,
            double cellSize) {

        double left = (inset + 6) * cellSize;
        double top = (inset + 6) * cellSize;

        double right = left + 3 * cellSize;
        double bottom = top + 3 * cellSize;

        double cx = (left + right) / 2;
        double cy = (top + bottom) / 2;

        triangle(gc, PlayerColor.YELLOW,
                new double[] {left, right, cx},
                new double[] {top, top, cy});

        triangle(gc, PlayerColor.BLUE,
                new double[] {right, right, cx},
                new double[] {top, bottom, cy});

        triangle(gc, PlayerColor.RED,
                new double[] {left, right, cx},
                new double[] {bottom, bottom, cy});

        triangle(gc, PlayerColor.GREEN,
                new double[] {left, left, cx},
                new double[] {top, bottom, cy});
    }

    private void triangle(
            GraphicsContext gc,
            PlayerColor color,
            double[] x,
            double[] y) {

        gc.setFill(Color.web(
                PlayerPalette.hex(color)));

        gc.fillPolygon(x, y, 3);

        gc.setStroke(Color.web(palette.grid()));

        gc.setLineWidth(0.7);

        gc.strokePolygon(x, y, 3);
    }
}