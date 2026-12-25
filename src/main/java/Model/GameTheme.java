package Model;

/**
 * Available visual themes for the game.
 */
public enum GameTheme {

    CLASSIC_PASTEL("Classic Pastel"),
    SAFARI_ADVENTURE("Safari Adventure"),
    MIDNIGHT("Midnight"),
    OCEAN_BREEZE("Ocean Breeze");

    private final String displayName;

    GameTheme(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}