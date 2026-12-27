package Model;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Properties;
import java.util.TreeSet;
import java.util.UUID;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameSnapshotCodec.CorruptSaveException;
import Model.GameSnapshotCodec.IncompatibleSaveException;
import Model.TournamentSession.Checkpoint;
import Model.TournamentSession.Phase;
import Model.TournamentSession.RoundResult;

/**
 * Versioned UTF-8 text format for tournament saves. It reuses the existing
 * board snapshot codec, but has its own file kind, metadata and checksum.
 * Completed results are stored once; standings are reconstructed on load.
 */
public final class TournamentSaveCodec {
    public static final int FORMAT_VERSION = 1;
    private static final String KIND = "giraffes-tournament-save";
    private static final String CHECKSUM = "checksum";
    private static final int MAX_TEXT_LENGTH = 512_000;

    private TournamentSaveCodec() { }

    public static String encode(TournamentSave save) {
        if (save == null) throw new IllegalArgumentException("Tournament save is missing.");
        Checkpoint c = save.checkpoint();
        Properties p = new Properties();
        p.setProperty("kind", KIND);
        p.setProperty("format.version", Integer.toString(FORMAT_VERSION));
        p.setProperty("savedAt", save.savedAt().toString());
        p.setProperty("tournament.id", c.id().toString());
        p.setProperty("difficulty", c.difficulty().name());
        p.setProperty("totalRounds", Integer.toString(c.totalRounds()));
        p.setProperty("phase", c.phase().name());
        p.setProperty("timer", save.turnTimer().name());
        p.setProperty("player.count", Integer.toString(c.players().size()));
        for (int i = 0; i < c.players().size(); i++) {
            PlayerEntry player = c.players().get(i);
            String key = "player." + i + ".";
            p.setProperty(key + "name", player.name());
            p.setProperty(key + "color", player.color().name());
            p.setProperty(key + "avatar", player.avatar().name());
        }
        p.setProperty("round.count", Integer.toString(c.rounds().size()));
        for (int i = 0; i < c.rounds().size(); i++) {
            RoundResult round = c.rounds().get(i);
            GameResult result = round.result();
            String key = "round." + i + ".";
            p.setProperty(key + "number", Integer.toString(round.number()));
            p.setProperty(key + "duration", result.duration().toString());
            p.setProperty(key + "completedAt", result.completedAt().toString());
            for (int rank = 0; rank < result.ranking().size(); rank++) {
                p.setProperty(key + "rank." + rank, result.ranking().get(rank).color().name());
            }
        }
        if (save.activeRoundSnapshot() != null) {
            p.setProperty("board.snapshot",
                    GameSnapshotCodec.encode(save.activeRoundSnapshot(), save.savedAt()));
        }
        p.setProperty(CHECKSUM, checksum(p));
        try (StringWriter out = new StringWriter()) {
            p.store(out, "Giraffes Ludo Tournament Save");
            return out.toString();
        } catch (IOException impossible) {
            throw new IllegalStateException("Could not encode tournament save.", impossible);
        }
    }

    /** Reject damaged, inconsistent or unsupported files without partially restoring them. */
    public static TournamentSave decode(String text) throws CorruptSaveException {
        Properties p = verified(text);
        try {
            Instant savedAt = Instant.parse(required(p, "savedAt"));
            UUID id = UUID.fromString(required(p, "tournament.id"));
            GameDifficulty difficulty = GameDifficulty.valueOf(required(p, "difficulty"));
            int totalRounds = Integer.parseInt(required(p, "totalRounds"));
            Phase phase = Phase.valueOf(required(p, "phase"));
            TurnTimerOption timer = TurnTimerOption.valueOf(required(p, "timer"));
            int playerCount = Integer.parseInt(required(p, "player.count"));
            int roundCount = Integer.parseInt(required(p, "round.count"));
            if (playerCount < 2 || playerCount > 4
                    || (totalRounds != 3 && totalRounds != 5)
                    || roundCount < 0 || roundCount >= totalRounds) {
                throw new IllegalArgumentException("Invalid tournament dimensions.");
            }
            List<PlayerEntry> players = new ArrayList<>();
            for (int i = 0; i < playerCount; i++) {
                String key = "player." + i + ".";
                players.add(new PlayerEntry(required(p, key + "name"),
                        PlayerColor.valueOf(required(p, key + "color")),
                        PlayerAvatar.valueOf(required(p, key + "avatar"))));
            }
            List<PlayerEntry> validated = new GameSetup().validate(players);
            List<RoundResult> rounds = new ArrayList<>();
            for (int i = 0; i < roundCount; i++) {
                String key = "round." + i + ".";
                List<PlayerEntry> ranking = new ArrayList<>();
                for (int rank = 0; rank < playerCount; rank++) {
                    PlayerColor color = PlayerColor.valueOf(required(p, key + "rank." + rank));
                    ranking.add(validated.stream().filter(player -> player.color() == color)
                            .findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown ranked player.")));
                }
                GameResult result = new GameResult(ranking, difficulty,
                        Duration.parse(required(p, key + "duration")),
                        Instant.parse(required(p, key + "completedAt")));
                rounds.add(new RoundResult(Integer.parseInt(required(p, key + "number")), result));
            }

            GameSnapshot board = null;
            if (p.containsKey("board.snapshot")) {
                String nested = required(p, "board.snapshot");
                board = GameSnapshotCodec.decode(nested);
                if (!savedAt.equals(GameSnapshotCodec.readSavedAt(nested))) {
                    throw new IllegalArgumentException("Board and tournament save dates do not match.");
                }
            }
            return new TournamentSave(new Checkpoint(id, validated, difficulty, totalRounds,
                    phase, rounds), timer, board, savedAt);
        } catch (RuntimeException invalid) {
            throw new CorruptSaveException("The tournament save contains invalid data.", invalid);
        }
    }

    private static Properties verified(String text) throws CorruptSaveException {
        if (text == null || text.isBlank() || text.length() > MAX_TEXT_LENGTH) {
            throw new CorruptSaveException("Empty or oversized tournament save.");
        }
        Properties p = new Properties();
        try {
            p.load(new StringReader(text));
        } catch (IOException | IllegalArgumentException invalid) {
            throw new CorruptSaveException("The tournament save could not be read.", invalid);
        }
        if (!KIND.equals(p.getProperty("kind"))) {
            throw new CorruptSaveException("This file is not a Giraffes Ludo tournament save.");
        }
        int version;
        try {
            version = Integer.parseInt(required(p, "format.version"));
        } catch (RuntimeException invalid) {
            throw new CorruptSaveException("Unreadable tournament save version.", invalid);
        }
        if (version != FORMAT_VERSION) {
            throw new IncompatibleSaveException("Unsupported tournament save format " + version + ".");
        }
        if (!checksum(p).equals(p.getProperty(CHECKSUM))) {
            throw new CorruptSaveException("The tournament save is damaged (checksum mismatch).");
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
