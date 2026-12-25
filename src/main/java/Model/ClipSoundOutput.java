package Model;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Plays the packaged WAV files through the computer's speakers using the
 * Java Sound API (part of Java itself, so nothing extra is installed).
 *
 * Playback runs on its own background thread so the game never waits for
 * the sound system. A computer without audio output simply stays silent:
 * the failure is logged once and the game carries on.
 *
 * Set the system property {@code giraffes.sound.disabled=true} to turn the
 * output off (used by the automated tests so they stay quiet).
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public final class ClipSoundOutput implements SoundOutput {

    private static final System.Logger LOG =
            System.getLogger(ClipSoundOutput.class.getName());

    /** Decoded audio of one effect. */
    private record Sound(AudioFormat format, byte[] pcm) {
    }

    private final Map<SoundEffect, Sound> cache =
            new EnumMap<>(SoundEffect.class);
    private final ExecutorService worker = Executors.newSingleThreadExecutor(
            runnable -> {
                Thread thread = new Thread(runnable, "giraffes-sound");
                thread.setDaemon(true);
                return thread;
            });
    private volatile boolean unavailable =
            Boolean.getBoolean("giraffes.sound.disabled");

    @Override
    public void play(SoundEffect effect, double volume) {
        if (unavailable || volume <= 0) {
            return;
        }
        double clamped = Math.min(1.0, volume);
        worker.execute(() -> playNow(effect, clamped));
    }

    private void playNow(SoundEffect effect, double volume) {
        try {
            Sound sound = load(effect);
            byte[] data = sound.format().getSampleSizeInBits() == 16
                    && !sound.format().isBigEndian()
                    ? PcmVolume.scale(sound.pcm(), volume) : sound.pcm();
            Clip clip = AudioSystem.getClip();
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    clip.close();
                }
            });
            clip.open(sound.format(), data, 0, data.length);
            clip.start();
        } catch (Exception | LinkageError error) {
            // No sound card, busy device, or unsupported mixer.
            unavailable = true;
            LOG.log(System.Logger.Level.WARNING,
                    "Sound is not available on this computer: "
                    + error.getMessage());
        }
    }

    private Sound load(SoundEffect effect)
            throws IOException, UnsupportedAudioFileException {
        Sound cached = cache.get(effect);
        if (cached != null) {
            return cached;
        }
        try (InputStream raw = ClipSoundOutput.class
                .getResourceAsStream(effect.getResourcePath())) {
            if (raw == null) {
                throw new IOException("Missing sound " + effect.getResourcePath());
            }
            try (AudioInputStream in = AudioSystem.getAudioInputStream(
                    new BufferedInputStream(raw))) {
                Sound sound = new Sound(in.getFormat(), in.readAllBytes());
                cache.put(effect, sound);
                return sound;
            }
        }
    }
}
