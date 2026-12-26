package View;

import Model.GameTheme;

/**
 * Shared visual colors for each game theme.
 * Presentation-only: does not change game rules.
 */
public record GameThemePalette(
        String background,
        String backgroundEnd,
        String surface,
        String softSurface,
        String text,
        String mutedText,
        String accent,
        String accentEnd,
        String accentText,
        String border,
        String boardSurface,
        String track,
        String grid,
        String frame) {
	public static GameThemePalette of(
	        GameTheme theme, boolean highContrast) {

	    if (!highContrast) {
	        return of(theme);
	    }

	    if (theme == GameTheme.MIDNIGHT) {
	        return new GameThemePalette(
	                "#000000", "#000000",
	                "#111111", "#202020",
	                "#FFFFFF", "#E4E4E4",
	                "#E1CDFF", "#E1CDFF", "#000000",
	                "#D0D0D0",
	                "#111111", "#1C1C1C",
	                "#C2C2C2", "#FFFFFF");
	    }

	    String accent = switch (theme) {
	        case CLASSIC_PASTEL -> "#8B174C";
	        case SAFARI_ADVENTURE -> "#68470C";
	        case OCEAN_BREEZE -> "#00556B";
	        case MIDNIGHT -> "#000000";
	    };

	    return new GameThemePalette(
	            "#FFFFFF", "#FFFFFF",
	            "#FFFFFF", "#F2F2F2",
	            "#111111", "#303030",
	            accent, accent, "#FFFFFF",
	            "#202020",
	            "#FFFFFF", "#FFFFFF",
	            "#404040", "#101010");
	}

    public static GameThemePalette of(GameTheme theme) {

        return switch (theme) {

            case CLASSIC_PASTEL -> new GameThemePalette(
                    "#FFF0F7", "#FFF7EC",
                    "#FFFFFF", "#FFF8FB",
                    "#512B45", "#806B79",
                    "#F9B9D2", "#E58AB0", "#4A1F3B",
                    "#F1DCE8",
                    "#FFFCFE", "#F2EDF5",
                    "#D5CCD6", "#B9819E");

            case SAFARI_ADVENTURE -> new GameThemePalette(
                    "#E3E9D2", "#F4E5C8",
                    "#FFF9EB", "#F2F0DF",
                    "#364D33", "#667054",
                    "#D8BE78", "#C49A54", "#382B15",
                    "#CBD0AD",
                    "#F9F5E6", "#E7E2CE",
                    "#BBBCA2", "#748757");

            case MIDNIGHT -> new GameThemePalette(
                    "#151A2C", "#24213F",
                    "#252C43", "#303850",
                    "#E9EAF5", "#BBC3DA",
                    "#AB97ED", "#8874CC", "#201B38",
                    "#48526C",
                    "#293148", "#35405B",
                    "#505E7A", "#9984DF");

            case OCEAN_BREEZE -> new GameThemePalette(
                    "#DDF3F8", "#D9E9FF",
                    "#F5FCFF", "#E9F5FA",
                    "#15566F", "#486F80",
                    "#8DD7E4", "#479DB3", "#103F50",
                    "#B9DCE8",
                    "#F0FAFD", "#DEEDF3",
                    "#A6C8D6", "#479DB3");
        };
    }
}