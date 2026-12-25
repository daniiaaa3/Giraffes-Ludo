package View;

import Model.GameTheme;
import java.util.Locale;

import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;

/**
 * A selectable theme card with a miniature game preview.
 */
public final class ThemePreviewCard extends Button {

    private final GameTheme theme;
    private final GameThemePalette palette;
    private boolean themeSelected;

    public ThemePreviewCard(GameTheme theme) {

        this.theme = theme;
        this.palette = GameThemePalette.of(theme);

        setId("theme-" + theme.name()
                .toLowerCase(Locale.ROOT)
                .replace('_', '-'));

        setText(theme.getDisplayName());
        setContentDisplay(ContentDisplay.GRAPHIC_ONLY);

        getStyleClass().add("theme-preview-card");

        Canvas preview = new Canvas(210, 105);
        drawPreview(preview.getGraphicsContext2D());

        Label name = new Label(theme.getDisplayName());

        name.setStyle(
                "-fx-font-size: 13px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-fill: " + palette.text() + ";");

        VBox content = new VBox(8, preview, name);
        content.setAlignment(Pos.CENTER);

        setGraphic(content);
        setMaxWidth(Double.MAX_VALUE);
        setPrefHeight(150);

        hoverProperty().addListener(
                (o, oldValue, hovered) -> updateStyle());

        focusedProperty().addListener(
                (o, oldValue, focused) -> updateStyle());

        setThemeSelected(false);
    }

    public GameTheme getTheme() {
        return theme;
    }

    public boolean isThemeSelected() {
        return themeSelected;
    }

    public void setThemeSelected(boolean selected) {
        themeSelected = selected;

        setAccessibleText(theme.getDisplayName()
                + (selected ? ", selected" : ""));

        getStyleClass().remove("theme-card-selected");

        if (selected) {
            getStyleClass().add("theme-card-selected");
        }

        updateStyle();
    }

    private void updateStyle() {

        String borderColor =
                themeSelected || isHover() || isFocused()
                        ? palette.frame()
                        : palette.border();

        setStyle(
                "-fx-background-color: " + palette.surface() + ";"
                + "-fx-background-radius: 16;"
                + "-fx-border-radius: 16;"
                + "-fx-border-width: 2;"
                + "-fx-border-color: " + borderColor + ";"
                + "-fx-cursor: hand;"
                + "-fx-padding: 10;"
                + "-fx-effect: "
                + (themeSelected
                    ? "dropshadow(gaussian, "
                        + palette.frame()
                        + ", 12, 0.15, 0, 2);"
                    : "none;"));
    }

    private void drawPreview(GraphicsContext gc) {

        gc.setFill(new LinearGradient(
                0, 0, 1, 1, true,
                CycleMethod.NO_CYCLE,
                new Stop(0, Color.web(palette.background())),
                new Stop(1, Color.web(palette.backgroundEnd()))));

        gc.fillRoundRect(0, 0, 210, 105, 12, 12);

        // Top navigation bar
        fill(gc, palette.surface(), 7, 6, 196, 12, 5);
        fill(gc, palette.accent(), 12, 9, 37, 6, 3);

        // Players panel
        fill(gc, palette.surface(), 7, 23, 37, 75, 7);

        drawPlayer(gc, 12, 29, "#F44360");
        drawPlayer(gc, 12, 50, "#EFC128");

        // Board
        drawBoard(gc, 50, 23, 75);

        // Dice panel
        fill(gc, palette.surface(), 131, 23, 72, 75, 7);

        fill(gc, palette.track(), 154, 31, 26, 26, 6);

        gc.setStroke(Color.web(palette.frame()));
        gc.strokeRoundRect(154, 31, 26, 26, 6, 6);

        gc.setFill(Color.web(palette.text()));

        gc.fillOval(159, 36, 4, 4);
        gc.fillOval(171, 36, 4, 4);
        gc.fillOval(165, 42, 4, 4);
        gc.fillOval(159, 48, 4, 4);
        gc.fillOval(171, 48, 4, 4);

        // Roll button
        fill(gc, palette.accentEnd(),
                140, 73, 54, 15, 8);

        fill(gc, palette.accentText(),
                155, 79, 24, 3, 2);
    }

    private void drawPlayer(GraphicsContext gc,
            double x, double y, String color) {

        fill(gc, palette.softSurface(), x, y, 27, 17, 5);

        gc.setFill(Color.web(color));
        gc.fillOval(x + 3, y + 4, 9, 9);

        fill(gc, palette.mutedText(),
                x + 15, y + 7, 9, 3, 2);
    }

    private void drawBoard(GraphicsContext gc,
            double x, double y, double size) {

        double cell = size / 15.0;

        gc.setFill(Color.web(palette.track()));
        gc.fillRoundRect(x, y, size, size, 4, 4);

        gc.setStroke(Color.web(palette.grid()));
        gc.setLineWidth(0.35);

        for (int i = 0; i <= 15; i++) {

            gc.strokeLine(
                    x + i * cell, y,
                    x + i * cell, y + size);

            gc.strokeLine(
                    x, y + i * cell,
                    x + size, y + i * cell);
        }

        drawCastle(gc, x, y,
                cell * 6, "#16B981");

        drawCastle(gc, x + cell * 9, y,
                cell * 6, "#EFC128");

        drawCastle(gc, x, y + cell * 9,
                cell * 6, "#F44360");

        drawCastle(gc, x + cell * 9, y + cell * 9,
                cell * 6, "#3196E0");

        fill(gc, "#16B981", x, y + cell * 7,
                cell * 6, cell, 0);

        fill(gc, "#EFC128", x + cell * 7, y,
                cell, cell * 6, 0);

        fill(gc, "#F44360", x + cell * 7,
                y + cell * 9, cell, cell * 6, 0);

        fill(gc, "#3196E0", x + cell * 9,
                y + cell * 7, cell * 6, cell, 0);

        fill(gc, palette.accent(),
                x + cell * 6, y + cell * 6,
                cell * 3, cell * 3, 2);

        gc.setStroke(Color.web(palette.frame()));
        gc.setLineWidth(1);
        gc.strokeRoundRect(x, y, size, size, 4, 4);
    }

    private void drawCastle(GraphicsContext gc,
            double x, double y, double size, String color) {

        fill(gc, color, x, y, size, size, 3);

        fill(gc, palette.surface(),
                x + size * 0.16,
                y + size * 0.16,
                size * 0.68,
                size * 0.68, 4);

        gc.setFill(Color.web(color));

        double dot = size * 0.15;

        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {

                gc.fillOval(
                        x + size * (0.28 + col * 0.30),
                        y + size * (0.28 + row * 0.30),
                        dot, dot);
            }
        }
    }

    private static void fill(
            GraphicsContext gc, String color,
            double x, double y,
            double width, double height, double radius) {

        gc.setFill(Color.web(color));
        gc.fillRoundRect(
                x, y, width, height, radius, radius);
    }
}