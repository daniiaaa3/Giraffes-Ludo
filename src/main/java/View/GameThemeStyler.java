package View;

import Model.GameTheme;
import javafx.scene.Parent;
import javafx.stage.Window;

public final class GameThemeStyler {

    private GameThemeStyler() {
    }

    public static void apply(Parent root, GameTheme theme) {
        apply(root, theme, false);
    }

    public static void apply(
            Parent root, GameTheme theme, boolean highContrast) {

        if (root == null || theme == null) {
            return;
        }

        root.getProperties().put("active-game-theme", theme);

        root.getProperties().put(
                "high-contrast-active", highContrast);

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

        root.getStyleClass().removeAll(
                "game-theme-active", "high-contrast-active");

        if (theme == GameTheme.CLASSIC_PASTEL && !highContrast) {

            root.setStyle((String) root.getProperties()
                    .get("original-theme-style"));

            return;
        }

        GameThemePalette p =
                GameThemePalette.of(theme, highContrast);

        root.getStyleClass().add("game-theme-active");

        if (highContrast) {
            root.getStyleClass().add("high-contrast-active");
        }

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

    public static GameTheme themeOf(Window owner) {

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

    public static boolean highContrastOf(Window owner) {

        if (owner == null || owner.getScene() == null) {
            return false;
        }

        return Boolean.TRUE.equals(owner.getScene()
                .getRoot()
                .getProperties()
                .get("high-contrast-active"));
    }
}