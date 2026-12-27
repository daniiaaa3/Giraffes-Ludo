package Model;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;
import java.util.TreeSet;
import java.util.UUID;

import Model.GameSetup.PlayerColor;
import Model.GameSnapshotCodec.CorruptSaveException;
import Model.GameSnapshotCodec.IncompatibleSaveException;

/** Versioned Team Battle format with a nested board snapshot and SHA-256 checksum. */
public final class TeamBattleSaveCodec {
    public static final int FORMAT_VERSION = 1;
    private static final String KIND = "giraffes-team-battle-save";
    private static final String CHECKSUM = "checksum";
    private static final int MAX_TEXT_LENGTH = 512_000;

    private TeamBattleSaveCodec() { }

    public static String encode(TeamBattleSave save) {
        if (save == null) throw new IllegalArgumentException("Team Battle save is missing.");
        TeamBattleCheckpoint c = save.checkpoint();
        Properties p = new Properties();
        p.setProperty("kind", KIND);
        p.setProperty("format.version", Integer.toString(FORMAT_VERSION));
        p.setProperty("savedAt", save.savedAt().toString());
        p.setProperty("match.id", save.id().toString());
        p.setProperty("team.a.name", c.teamAName());
        p.setProperty("team.b.name", c.teamBName());
        for (PlayerColor color : PlayerColor.values()) {
            p.setProperty("turns." + color.name(), Integer.toString(c.completedTurns().get(color)));
        }
        p.setProperty("board.snapshot", GameSnapshotCodec.encode(c.board(), save.savedAt()));
        p.setProperty(CHECKSUM, checksum(p));
        try (StringWriter out = new StringWriter()) {
            p.store(out, "Giraffes Ludo Team Battle Save");
            String text = out.toString();
            if (text.length() > MAX_TEXT_LENGTH) {
                throw new IllegalArgumentException("Team Battle save is too large.");
            }
            return text;
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode Team Battle save.", impossible);
        }
    }

    /** The inner codec validates board data; the save model validates team-specific rules. */
    public static TeamBattleSave decode(String text) throws CorruptSaveException {
        Properties p = verified(text);
        try {
            Instant savedAt = Instant.parse(required(p, "savedAt"));
            UUID id = UUID.fromString(required(p, "match.id"));
            if (!id.toString().equals(required(p, "match.id"))) {
                throw new IllegalArgumentException("Invalid match ID.");
            }
            Map<PlayerColor, Integer> turns = new EnumMap<>(PlayerColor.class);
            for (PlayerColor color : PlayerColor.values()) {
                turns.put(color, Integer.parseInt(required(p, "turns." + color.name())));
            }
            String nested = required(p, "board.snapshot");
            GameSnapshot board = GameSnapshotCodec.decode(nested);
            if (!savedAt.equals(GameSnapshotCodec.readSavedAt(nested))) {
                throw new IllegalArgumentException("Board and match save dates do not match.");
            }
            TeamBattleCheckpoint checkpoint = new TeamBattleCheckpoint(
                    required(p, "team.a.name"), required(p, "team.b.name"), board, turns);
            return new TeamBattleSave(id, checkpoint, savedAt);
        } catch (RuntimeException invalid) {
            throw new CorruptSaveException("The Team Battle save contains invalid data.", invalid);
        }
    }

    private static Properties verified(String text) throws CorruptSaveException {
        if (text == null || text.isBlank() || text.length() > MAX_TEXT_LENGTH) {
            throw new CorruptSaveException("Empty or oversized Team Battle save.");
        }
        Properties p = new Properties();
        try {
            p.load(new StringReader(text));
        } catch (IOException | IllegalArgumentException invalid) {
            throw new CorruptSaveException("The Team Battle save could not be read.", invalid);
        }
        if (!KIND.equals(p.getProperty("kind"))) {
            throw new CorruptSaveException("This file is not a Giraffes Ludo Team Battle save.");
        }
        int version;
        try {
            version = Integer.parseInt(required(p, "format.version"));
        } catch (RuntimeException invalid) {
            throw new CorruptSaveException("Unreadable Team Battle save version.", invalid);
        }
        if (version != FORMAT_VERSION) {
            throw new IncompatibleSaveException("Unsupported Team Battle save format " + version + ".");
        }
        if (!checksum(p).equals(p.getProperty(CHECKSUM))) {
            throw new CorruptSaveException("The Team Battle save is damaged (checksum mismatch).");
        }
        return p;
    }

    private static String required(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null) throw new IllegalArgumentException("Missing " + key);
        return value;
    }

    /**
     * Length-prefixed UTF-8 keys and values avoid ambiguity from Unicode,
     * delimiters or newlines. The checksum detects accidental corruption.
     */
    private static String checksum(Properties p) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String key : new TreeSet<>(p.stringPropertyNames())) {
                if (CHECKSUM.equals(key)) continue;
                update(digest, key);
                update(digest, p.getProperty(key));
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable.", impossible);
        }
    }

    private static void update(MessageDigest digest, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }
}
