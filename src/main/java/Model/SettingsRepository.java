package Model;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.Properties;

/**
 * Stores {@link GameSettings} in a small versioned properties file.
 *
 * Loading never fails: a missing, unreadable or partly invalid file gives
 * the default for each value that cannot be understood. Saving is atomic
 * (temporary file, flush, replace) so a crash cannot leave a half-written
 * settings file. The file is separate from saved games and history.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public final class SettingsRepository {

    public static final int FORMAT_VERSION = 1;

    private final Path file;

    public SettingsRepository(Path file) {
        this.file = Objects.requireNonNull(file);
    }

    public Path getFile() {
        return file;
    }

    /** @return the stored settings, or defaults where nothing valid is stored */
    public GameSettings load() {
        GameSettings defaults = GameSettings.defaults();
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException e) {
            return defaults;
        }
        Properties p = new Properties();
        try {
            p.load(new StringReader(text));
        } catch (IOException | IllegalArgumentException e) {
            return defaults;
        }
        if (!Integer.toString(FORMAT_VERSION)
                .equals(p.getProperty("settings.version", "").trim())) {
            return defaults;   // another version: do not guess
        }
        boolean sound = defaults.soundEnabled();
        String soundText = p.getProperty("sound.enabled", "").trim();
        if ("true".equals(soundText) || "false".equals(soundText)) {
            sound = Boolean.parseBoolean(soundText);
        }
        int volume = defaults.volume();
        try {
            int parsed = Integer.parseInt(p.getProperty("sound.volume", "").trim());
            if (parsed >= GameSettings.MIN_VOLUME
                    && parsed <= GameSettings.MAX_VOLUME) {
                volume = parsed;
            }
        } catch (NumberFormatException ignored) {
            // keep the default volume
        }
        AnimationSpeed speed = defaults.animationSpeed();
        try {
            speed = AnimationSpeed.valueOf(
                    p.getProperty("animation.speed", "").trim());
        } catch (IllegalArgumentException ignored) {
            // keep the default speed
        }
        TurnTimerOption timer = defaults.turnTimer();
        try {
            timer = TurnTimerOption.valueOf(
                    p.getProperty("turn.timer", "").trim());
        } catch (IllegalArgumentException ignored) {
            // missing or damaged: keep the default (30 seconds); a saved "OFF" is a choice and is kept
        }
        GameTheme theme = defaults.theme();

        try {
            theme = GameTheme.valueOf(
                    p.getProperty("appearance.theme", "").trim());
        } catch (IllegalArgumentException ignored) {
            // Keep the default theme if missing or invalid.
        }

        AccessibilitySettings accessibility =
                new AccessibilitySettings(
                        readBoolean(p, "accessibility.player.symbols", false),
                        readBoolean(p, "accessibility.high.contrast", false),
                        readBoolean(p, "accessibility.large.text", false),
                        readBoolean(p, "accessibility.keyboard.navigation", false),
                        readBoolean(p, "accessibility.reduced.motion", false));

        return new GameSettings(
                sound, volume, speed, timer, theme, accessibility);
    }

    private static boolean readBoolean(
            Properties properties, String key, boolean fallback) {

        return switch (properties.getProperty(key, "").trim()) {
            case "true" -> true;
            case "false" -> false;
            default -> fallback;
        };
    }

    /** Writes the settings atomically, replacing the previous file. */
    public void save(GameSettings settings) throws IOException {
        Objects.requireNonNull(settings);
        Properties p = new Properties();
        p.setProperty("settings.version", Integer.toString(FORMAT_VERSION));
        p.setProperty("sound.enabled", Boolean.toString(settings.soundEnabled()));
        p.setProperty("sound.volume", Integer.toString(settings.volume()));
        p.setProperty("animation.speed", settings.animationSpeed().name());
        p.setProperty("turn.timer", settings.turnTimer().name());
        p.setProperty("appearance.theme", settings.theme().name());

        AccessibilitySettings accessibility = settings.accessibility();

        p.setProperty("accessibility.player.symbols",
                Boolean.toString(accessibility.playerSymbols()));

        p.setProperty("accessibility.high.contrast",
                Boolean.toString(accessibility.highContrast()));

        p.setProperty("accessibility.large.text",
                Boolean.toString(accessibility.largeText()));

        p.setProperty("accessibility.keyboard.navigation",
                Boolean.toString(accessibility.keyboardNavigation()));

        p.setProperty("accessibility.reduced.motion",
                Boolean.toString(accessibility.reducedMotion()));
        StringWriter out = new StringWriter();
        p.store(out, "Giraffes Ludo settings");
        byte[] bytes = out.toString().getBytes(StandardCharsets.UTF_8);

        Path folder = file.toAbsolutePath().getParent();
        Files.createDirectories(folder);
        Path temp = Files.createTempFile(folder, "settings", ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(
                    temp, StandardOpenOption.WRITE)) {
                ByteBuffer buffer = ByteBuffer.wrap(bytes);
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
