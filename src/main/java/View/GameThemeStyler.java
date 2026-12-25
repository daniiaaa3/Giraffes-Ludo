package View;

import Model.GameTheme;
import javafx.scene.Parent;

public final class GameThemeStyler {

    private GameThemeStyler() {
    }

    public static void apply(Parent root, GameTheme theme) {

        if (root == null || theme == null) {
            return;
        }
        root.getProperties().put("active-game-theme", theme);

        var stylesheet = GameThemeStyler.class
                .getResource("/styles/game-themes.css");

        if (stylesheet != null) {

            String url = stylesheet.toExternalForm();

            if (!root.getStylesheets().contains(url)) {
                root.getStylesheets().add(url);
            }
        }

        root.getProperties().putIfAbsent(
                "original-theme-style", root.getStyle());

        root.getStyleClass().remove("game-theme-active");

        if (theme == GameTheme.CLASSIC_PASTEL) {

            root.setStyle((String) root.getProperties()
                    .get("original-theme-style"));

            return;
        }

        GameThemePalette p = GameThemePalette.of(theme);

        root.getStyleClass().add("game-theme-active");

        root.setStyle(
                "-fx-background-color: linear-gradient("
                + "to bottom right, "
                + p.background() + ", "
                + p.backgroundEnd() + ");"

                + "-gt-surface: " + p.surface() + ";"
                + "-gt-soft: " + p.softSurface() + ";"
                + "-gt-heading: " + p.text() + ";"
                + "-gt-muted: " + p.mutedText() + ";"
                + "-gt-eyebrow: " + p.mutedText() + ";"
                + "-gt-accent: " + p.accent() + ";"
                + "-gt-accent-end: " + p.accentEnd() + ";"
                + "-gt-accent-text: " + p.accentText() + ";"
                + "-gt-border: " + p.border() + ";"
                + "-gt-frame: " + p.frame() + ";"
                + "-gt-value: " + p.text() + ";"
                + "-gt-menu-tagline: " + p.mutedText() + ";"
                + "-gt-menu-tile: " + p.text() + ";");
    }
    public static GameTheme themeOf(javafx.stage.Window owner) {

        if (owner != null && owner.getScene() != null) {

            Object value = owner.getScene()
                    .getRoot()
                    .getProperties()
                    .get("active-game-theme");

            if (value instanceof GameTheme theme) {
                return theme;
            }
        }

        return GameTheme.CLASSIC_PASTEL;
    }
}