package Model;

/** Immutable and independently configurable accessibility preferences. */
public record AccessibilitySettings(
        boolean playerSymbols,
        boolean highContrast,
        boolean largeText,
        boolean keyboardNavigation,
        boolean reducedMotion) {

    public static AccessibilitySettings defaults() {
        return new AccessibilitySettings(false, false, false, false, false);
    }

    public AccessibilitySettings withPlayerSymbols(boolean enabled) {
        return new AccessibilitySettings(enabled, highContrast, largeText, keyboardNavigation, reducedMotion);
    }

    public AccessibilitySettings withHighContrast(boolean enabled) {
        return new AccessibilitySettings(playerSymbols, enabled, largeText, keyboardNavigation, reducedMotion);
    }

    public AccessibilitySettings withLargeText(boolean enabled) {
        return new AccessibilitySettings(playerSymbols, highContrast, enabled, keyboardNavigation, reducedMotion);
    }

    public AccessibilitySettings withKeyboardNavigation(boolean enabled) {
        return new AccessibilitySettings(playerSymbols, highContrast, largeText, enabled, reducedMotion);
    }

    public AccessibilitySettings withReducedMotion(boolean enabled) {
        return new AccessibilitySettings(playerSymbols, highContrast, largeText, keyboardNavigation, enabled);
    }

}
