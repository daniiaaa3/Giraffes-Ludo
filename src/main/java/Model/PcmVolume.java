package Model;

/**
 * Scales 16-bit signed little-endian PCM audio to a lower volume. Doing
 * this on the samples works on every system, whether or not the sound card
 * offers a gain control.
 *
 * Assignment 7 - Bonus 3 (Game Settings).
 */
public final class PcmVolume {

    private PcmVolume() {
    }

    /**
     * @param pcm   16-bit signed little-endian samples
     * @param factor 0.0 (silence) to 1.0 (unchanged)
     * @return a scaled copy; the input is not changed
     */
    public static byte[] scale(byte[] pcm, double factor) {
        if (factor < 0 || factor > 1 || Double.isNaN(factor)) {
            throw new IllegalArgumentException(
                    "Volume factor must be between 0 and 1.");
        }
        byte[] out = new byte[pcm.length];
        for (int i = 0; i + 1 < pcm.length; i += 2) {
            int sample = (short) ((pcm[i] & 0xFF) | (pcm[i + 1] << 8));
            int scaled = (int) Math.round(sample * factor);
            out[i] = (byte) scaled;
            out[i + 1] = (byte) (scaled >> 8);
        }
        return out;
    }
}
