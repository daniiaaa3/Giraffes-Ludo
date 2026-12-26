package View;

import Model.GameTheme;
import javafx.scene.paint.Color;
import javafx.stage.Window;

public final class PopupTheme {

    private final GameTheme theme;
    private final GameThemePalette palette;
    private final boolean highContrast;

    public PopupTheme(GameTheme theme) {
        this(theme, false);
    }

    public PopupTheme(GameTheme theme, boolean highContrast) {
        this.theme = theme;
        this.highContrast = highContrast;
        this.palette = GameThemePalette.of(theme, highContrast);
    }

    public static PopupTheme from(Window owner) {
        return new PopupTheme(
                GameThemeStyler.themeOf(owner),
                GameThemeStyler.highContrastOf(owner));
    }

    public static PopupTheme classic() {
        return new PopupTheme(GameTheme.CLASSIC_PASTEL);
    }

    public boolean isClassic() {
        return theme == GameTheme.CLASSIC_PASTEL
                && !highContrast;
    }

    public String surface(String original) {
        return isClassic() ? original : palette.surface();
    }

    public String soft(String original) {
        return isClassic() ? original : palette.softSurface();
    }

    public String text(String original) {
        return isClassic() ? original : palette.text();
    }

    public String muted(String original) {
        return isClassic() ? original : palette.mutedText();
    }

    public String border(String original) {
        return isClassic() ? original : palette.border();
    }

    public String primary(String original) {
        return isClassic() ? original : palette.accent();
    }

    public String actionText(String original) {
        return isClassic() ? original : palette.accentText();
    }

    public String semanticBackground(String original) {

        if (isClassic()) {
            return original;
        }

        double amount;

        if (highContrast) {
            amount = theme == GameTheme.MIDNIGHT
                    ? 0.10 : 0.35;
        } else {
            amount = theme == GameTheme.MIDNIGHT
                    ? 0.14 : 0.55;
        }

        return hex(Color.web(palette.surface())
                .interpolate(Color.web(original), amount));
    }

    public String semanticAccent(String original) {

        if (highContrast) {
            if (theme == GameTheme.MIDNIGHT) {
                return hex(Color.web(original)
                        .interpolate(Color.WHITE, 0.75));
            }

            return hex(Color.web(original)
                    .interpolate(Color.BLACK, 0.35));
        }

        if (theme == GameTheme.MIDNIGHT) {
            return hex(Color.web(original)
                    .interpolate(Color.WHITE, 0.60));
        }

        return original;
    }

    private static String hex(Color color) {
        return String.format(
                "#%02X%02X%02X",
                Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255),
                Math.round(color.getBlue() * 255));
    }
}