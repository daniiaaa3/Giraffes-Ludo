package Model;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Converts a {@link GameSnapshot} to and from a small, versioned text
 * format (plain key=value lines, UTF-8).
 *
 * Every file carries {@link #FORMAT_VERSION} and a SHA-256 checksum of all
 * its other lines, so a truncated or edited file is detected instead of
 * being half-loaded. A file written by a newer program version is reported
 * as incompatible rather than guessed at.
 *
 * Assignment 7 - Bonus 1 (Smart Save and Resume).
 */
public final class GameSnapshotCodec {

    /** Version of the file layout written by this program. */
    public static final int FORMAT_VERSION = 1;

    static final String VERSION_KEY = "format.version";
    static final String CHECKSUM_KEY = "checksum";
    static final String SAVED_AT_KEY = "savedAt";

    /** The file is unreadable, damaged or inconsistent. */
    public static class CorruptSaveException extends Exception {
        public CorruptSaveException(String message) {
            super(message);
        }

        public CorruptSaveException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /** The file was written by a different, unsupported format version. */
    public static final class IncompatibleSaveException
            extends CorruptSaveException {
        public IncompatibleSaveException(String message) {
            super(message);
        }
    }

    private GameSnapshotCodec() {
    }

    // ------------------------------------------------------ writing

    /** @return the complete file text for the snapshot */
    public static String encode(GameSnapshot s, java.time.Instant savedAt) {
        Properties p = new Properties();
        p.setProperty(VERSION_KEY, Integer.toString(FORMAT_VERSION));
        p.setProperty(SAVED_AT_KEY, savedAt.toString());
        p.setProperty("difficulty", s.difficulty().name());
        p.setProperty("player.count", Integer.toString(s.players().size()));
        for (int i = 0; i < s.players().size(); i++) {
            p.setProperty("player." + i + ".name", s.players().get(i).name());
            p.setProperty("player." + i + ".color",
                    s.players().get(i).color().name());
            p.setProperty("player." + i + ".avatar",
                    s.players().get(i).avatar().name());
        }
        p.setProperty("timer.seconds", Integer.toString(s.turnTimerSeconds()));
        p.setProperty("timer.remainingMillis",
                Long.toString(s.turnTimerRemainingMillis()));
        p.setProperty("activeIndex", Integer.toString(s.activeIndex()));
        p.setProperty("finished", indices(s.players(), s.finishedPlayers()));
        p.setProperty("skipped", indices(s.players(), s.skippedPlayers()));
        p.setProperty("sixes", Integer.toString(s.consecutiveSixes()));
        p.setProperty("bonusRollPending",
                Boolean.toString(s.bonusRollPending()));
        List<String> ranked = new ArrayList<>();
        for (PlayerEntry player : s.ranking()) {
            ranked.add(Integer.toString(s.players().indexOf(player)));
        }
        p.setProperty("ranking", String.join(",", ranked));
        p.setProperty("elapsedMillis", Long.toString(s.elapsedMillis()));
        for (PlayerEntry player : s.players()) {
            List<GameSnapshot.PiecePosition> own =
                    s.pieces().get(player.color());
            for (int i = 0; i < own.size(); i++) {
                p.setProperty("piece." + player.color() + "." + i,
                        own.get(i).state() + ":" + own.get(i).progress());
            }
        }
        p.setProperty("board.safe", cells(s.safeSquares()));
        p.setProperty("board.surprise", cells(s.surpriseSquares()));
        List<String> questions = new ArrayList<>();
        new TreeMap<>(toKeys(s.questionSquares())).forEach(
                (key, level) -> questions.add(key + ":" + level));
        p.setProperty("board.question", String.join(";", questions));

        p.setProperty(CHECKSUM_KEY, checksum(p));
        try (StringWriter out = new StringWriter()) {
            p.store(out, "Giraffes Ludo saved game");
            return out.toString();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    // ------------------------------------------------------ reading

    /** @return the instant stored in a (verified) file */
    public static java.time.Instant readSavedAt(String text)
            throws CorruptSaveException {
        return java.time.Instant.parse(
                verified(text).getProperty(SAVED_AT_KEY, ""));
    }

    /**
     * Parses and verifies a save file.
     *
     * @throws IncompatibleSaveException for another format version
     * @throws CorruptSaveException for any damaged or inconsistent file
     */
    public static GameSnapshot decode(String text)
            throws CorruptSaveException {
        Properties p = verified(text);
        try {
            GameDifficulty difficulty =
                    GameDifficulty.valueOf(require(p, "difficulty"));
            int count = Integer.parseInt(require(p, "player.count"));
            List<PlayerEntry> players = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                PlayerColor color = PlayerColor.valueOf(
                        require(p, "player." + i + ".color"));
                // Saves written before avatars existed have no avatar key:
                // such players get the default animal for their colour.
                String avatar = p.getProperty("player." + i + ".avatar");
                players.add(new PlayerEntry(
                        require(p, "player." + i + ".name"),
                        color,
                        avatar == null ? null
                                : GameSetup.PlayerAvatar.valueOf(avatar)));
            }
            Map<PlayerColor, List<GameSnapshot.PiecePosition>> pieces =
                    new EnumMap<>(PlayerColor.class);
            for (PlayerEntry player : players) {
                List<GameSnapshot.PiecePosition> own = new ArrayList<>();
                for (int i = 0; i < Piece.PIECES_PER_PLAYER; i++) {
                    String[] parts = require(p,
                            "piece." + player.color() + "." + i).split(":");
                    own.add(new GameSnapshot.PiecePosition(
                            Piece.State.valueOf(parts[0]),
                            Integer.parseInt(parts[1])));
                }
                pieces.put(player.color(), own);
            }
            Map<BoardCell, GameDifficulty> questions = new HashMap<>();
            for (String item : split(p.getProperty("board.question", ""), ';')) {
                String[] parts = item.split(":");
                questions.put(cell(parts[0]), GameDifficulty.valueOf(parts[1]));
            }
            List<PlayerEntry> ranking = new ArrayList<>();
            for (String index : split(p.getProperty("ranking", ""), ',')) {
                ranking.add(players.get(Integer.parseInt(index)));
            }
            return new GameSnapshot(
                    difficulty,
                    players,
                    Integer.parseInt(require(p, "activeIndex")),
                    pick(players, p.getProperty("finished", "")),
                    pick(players, p.getProperty("skipped", "")),
                    Integer.parseInt(require(p, "sixes")),
                    parseBoolean(require(p, "bonusRollPending")),
                    ranking,
                    Long.parseLong(require(p, "elapsedMillis")),
                    pieces,
                    parseCells(p.getProperty("board.safe", "")),
                    parseCells(p.getProperty("board.surprise", "")),
                    questions,
                    Integer.parseInt(p.getProperty("timer.seconds", "0").trim()),
                    Long.parseLong(p.getProperty("timer.remainingMillis", "0").trim()));
        } catch (RuntimeException e) {
            throw new CorruptSaveException(
                    "The saved game contains invalid data.", e);
        }
    }

    // ------------------------------------------------------ helpers

    private static Properties verified(String text)
            throws CorruptSaveException {
        if (text == null || text.isBlank()) {
            throw new CorruptSaveException("The saved game file is empty.");
        }
        Properties p = new Properties();
        try {
            p.load(new StringReader(text));
        } catch (IOException | IllegalArgumentException e) {
            throw new CorruptSaveException(
                    "The saved game file cannot be read.", e);
        }
        String version = p.getProperty(VERSION_KEY);
        if (version == null) {
            throw new CorruptSaveException(
                    "The file is not a Giraffes Ludo saved game.");
        }
        int number;
        try {
            number = Integer.parseInt(version.trim());
        } catch (NumberFormatException e) {
            throw new CorruptSaveException(
                    "The saved game has an unreadable version.", e);
        }
        if (number != FORMAT_VERSION) {
            throw new IncompatibleSaveException(
                    "The saved game was made by a different version of "
                    + "Giraffes Ludo (format " + number + ").");
        }
        String stored = p.getProperty(CHECKSUM_KEY);
        if (stored == null || !stored.equals(checksum(p))) {
            throw new CorruptSaveException(
                    "The saved game file is damaged (checksum mismatch).");
        }
        return p;
    }

    /** Checksum over all lines except the checksum, in sorted key order. */
    private static String checksum(Properties p) {
        StringBuilder canonical = new StringBuilder();
        new TreeMap<String, String>(toMap(p)).forEach((key, value) -> {
            if (!CHECKSUM_KEY.equals(key)) {
                canonical.append(key).append('=').append(value).append('\n');
            }
        });
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(
                    canonical.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, String> toMap(Properties p) {
        Map<String, String> map = new HashMap<>();
        for (String key : p.stringPropertyNames()) {
            map.put(key, p.getProperty(key));
        }
        return map;
    }

    private static String require(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("Missing " + key);
        }
        return value;
    }

    private static boolean parseBoolean(String value) {
        if (!"true".equals(value) && !"false".equals(value)) {
            throw new IllegalArgumentException("Not a boolean: " + value);
        }
        return Boolean.parseBoolean(value);
    }

    private static List<String> split(String value, char separator) {
        List<String> parts = new ArrayList<>();
        if (!value.isBlank()) {
            for (String part : value.split(String.valueOf(separator))) {
                parts.add(part.trim());
            }
        }
        return parts;
    }

    private static String indices(
            List<PlayerEntry> players, Set<PlayerEntry> chosen) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            if (chosen.contains(players.get(i))) {
                out.add(Integer.toString(i));
            }
        }
        return String.join(",", out);
    }

    private static Set<PlayerEntry> pick(
            List<PlayerEntry> players, String indices) {
        Set<PlayerEntry> out = new HashSet<>();
        for (String index : split(indices, ',')) {
            out.add(players.get(Integer.parseInt(index)));
        }
        return out;
    }

    private static String cells(Set<BoardCell> set) {
        return String.join(";", new java.util.TreeSet<>(
                set.stream().map(GameSnapshotCodec::key).toList()));
    }

    private static Map<String, String> toKeys(Map<BoardCell, ?> map) {
        Map<String, String> out = new HashMap<>();
        map.forEach((cell, value) -> out.put(key(cell), String.valueOf(value)));
        return out;
    }

    private static String key(BoardCell cell) {
        return cell.row() + "," + cell.col();
    }

    private static Set<BoardCell> parseCells(String value) {
        Set<BoardCell> out = new HashSet<>();
        for (String item : split(value, ';')) {
            out.add(cell(item));
        }
        return out;
    }

    private static BoardCell cell(String text) {
        String[] parts = text.split(",");
        return new BoardCell(
                Integer.parseInt(parts[0].trim()),
                Integer.parseInt(parts[1].trim()));
    }
}
