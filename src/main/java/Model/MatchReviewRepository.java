package Model;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.MatchReview.Decision;
import Model.MatchReview.Dice;
import Model.MatchReview.Event;
import Model.MatchReview.Fact;
import Model.MatchReview.Frame;
import Model.MatchReview.Mode;
import Model.MatchReview.Movement;
import Model.MatchReview.Option;
import Model.MatchReview.Quiz;
import Model.MatchReview.Recording;
import Model.MatchReview.Summary;
import Model.TurnRollRules.Outcome;

/**
 * Independent SQLite archive for replay and analysis. No live game can be
 * resumed from this database. A corrupt review must not damage an existing
 * save, game history, learning profile or other replay.
 */
public final class MatchReviewRepository {
    private static final int MAX_PAYLOAD = 48 * 1024 * 1024;
    private static final int MAX_UNCOMPRESSED = 128 * 1024 * 1024;
    private static final int MAX_TEXT = 2 * 1024 * 1024;
    private static final int FORMAT = 1;
    private static final int MAGIC = 0x47475256; // GGRV
    private final Path file;

    /** The archive can still display every healthy summary if a row is invalid. */
    public record Catalog(List<Summary> matches, int unreadable) {
        public Catalog {
            matches = List.copyOf(matches);
            if (unreadable < 0) throw new IllegalArgumentException("Invalid unavailable count.");
        }
    }

    public MatchReviewRepository(Path file) {
        this.file = Objects.requireNonNull(file).toAbsolutePath();
    }

    private Connection open() throws SQLException, IOException {
        Files.createDirectories(file.getParent());
        Connection connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (Statement s = connection.createStatement()) {
            s.execute("PRAGMA busy_timeout=3000");
            s.execute("""
                    CREATE TABLE IF NOT EXISTS match_reviews (
                        id TEXT PRIMARY KEY,
                        completed_at TEXT NOT NULL,
                        summary BLOB NOT NULL,
                        payload BLOB NOT NULL,
                        digest BLOB NOT NULL
                    )
                    """);
            return connection;
        } catch (SQLException e) {
            try { connection.close(); } catch (SQLException close) { e.addSuppressed(close); }
            throw e;
        }
    }

    /** Atomically commit one completed game, exactly once per recording ID. */
    public void save(Recording recording) throws IOException {
        Objects.requireNonNull(recording);
        Summary summary = recording.summary();
        byte[] header = encodeSummary(summary);
        byte[] payload = encodeRecording(recording);
        byte[] digest = digest(header, payload);
        try (Connection c = open();
             PreparedStatement insert = c.prepareStatement("""
                     INSERT OR IGNORE INTO match_reviews(id, completed_at, summary, payload, digest)
                     VALUES (?, ?, ?, ?, ?)
                     """)) {
            insert.setString(1, summary.id().toString());
            insert.setString(2, summary.completedAt().toString());
            insert.setBytes(3, header);
            insert.setBytes(4, payload);
            insert.setBytes(5, digest);
            if (insert.executeUpdate() == 0) {
                try (PreparedStatement existing = c.prepareStatement(
                        "SELECT summary, payload, digest FROM match_reviews WHERE id = ?")) {
                    existing.setString(1, summary.id().toString());
                    try (ResultSet rows = existing.executeQuery()) {
                        if (!rows.next()) throw new IOException("The existing review could not be read.");
                        byte[] savedHeader = rows.getBytes(1);
                        byte[] savedBody = rows.getBytes(2);
                        byte[] savedDigest = rows.getBytes(3);
                        if (savedHeader == null || savedBody == null || savedDigest == null
                                || savedBody.length > MAX_PAYLOAD
                                || !MessageDigest.isEqual(savedDigest, digest(savedHeader, savedBody))) {
                            throw new IOException("The existing review is damaged.");
                        }
                        Summary savedSummary = decodeSummary(savedHeader);
                        if (!savedSummary.equals(summary)
                                || !decodeRecording(savedSummary, savedBody).equals(recording)) {
                            throw new IOException("A different review already uses this ID.");
                        }
                    }
                }
            }
        } catch (SQLException | RuntimeException e) {
            throw new IOException("Could not save the match review.", e);
        }
    }

    /** Summaries are inexpensive to read; the archive does not load all boards. */
    public Catalog list() throws IOException {
        if (!Files.isRegularFile(file)) return new Catalog(List.of(), 0);
        List<Summary> data = new ArrayList<>();
        int invalid = 0;
        try (Connection c = open();
             Statement query = c.createStatement();
             ResultSet rows = query.executeQuery(
                     "SELECT id, summary FROM match_reviews ORDER BY completed_at DESC, rowid DESC")) {
            while (rows.next()) {
                try {
                    Summary summary = decodeSummary(rows.getBytes("summary"));
                    if (!summary.id().toString().equals(rows.getString("id"))) {
                        throw new IOException("Archived ID mismatch.");
                    }
                    data.add(summary);
                } catch (IOException | RuntimeException error) {
                    invalid++;
                }
            }
        } catch (SQLException e) {
            throw new IOException("Could not open the replay archive.", e);
        }
        return new Catalog(data, invalid);
    }

    /** Decode a single requested recording and verify its identity and checksum. */
    public Optional<Recording> load(UUID id) throws IOException {
        Objects.requireNonNull(id);
        if (!Files.isRegularFile(file)) return Optional.empty();
        try (Connection c = open();
             PreparedStatement p = c.prepareStatement(
                     "SELECT summary, payload, digest FROM match_reviews WHERE id = ?")) {
            p.setString(1, id.toString());
            try (ResultSet rows = p.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                byte[] summary = rows.getBytes("summary");
                byte[] payload = rows.getBytes("payload");
                byte[] expected = rows.getBytes("digest");
                if (summary == null || payload == null || expected == null
                        || payload.length > MAX_PAYLOAD
                        || !MessageDigest.isEqual(expected, digest(summary, payload))) {
                    throw new IOException("The recording is damaged.");
                }
                Summary decoded = decodeSummary(summary);
                if (!decoded.id().equals(id)) throw new IOException("Archived ID mismatch.");
                return Optional.of(decodeRecording(decoded, payload));
            }
        } catch (SQLException | RuntimeException e) {
            throw new IOException("Could not open this recording.", e);
        }
    }

    /** Deleting a replay does not affect wins, learning answers or the saved game. */
    public boolean delete(UUID id) throws IOException {
        Objects.requireNonNull(id);
        if (!Files.isRegularFile(file)) return false;
        try (Connection c = open();
             PreparedStatement p = c.prepareStatement("DELETE FROM match_reviews WHERE id = ?")) {
            p.setString(1, id.toString());
            return p.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IOException("Could not delete this recording.", e);
        }
    }

    private static byte[] digest(byte[] summary, byte[] body) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(summary);
            return sha.digest(body);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    /** Serialized summary and frame payload use a versioned, bounded format. */
    static byte[] encodeSummary(Summary value) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(MAGIC);
            out.writeInt(FORMAT);
            writeString(out, value.id().toString());
            writeEnum(out, value.mode());
            writeString(out, value.title());
            writeEnum(out, value.board());
            out.writeInt(value.players().size());
            for (PlayerEntry player : value.players()) {
                writeString(out, player.name());
                writeEnum(out, player.color());
                writeEnum(out, player.avatar());
            }
            out.writeInt(value.computerSeat());
            out.writeBoolean(value.resumed());
            out.writeBoolean(value.truncated());
            writeString(out, value.startedAt().toString());
            writeString(out, value.completedAt().toString());
            out.writeLong(value.duration().toMillis());
            out.writeInt(value.ranking().size());
            for (int seat : value.ranking()) out.writeInt(seat);
            out.writeInt(value.frameCount());
        }
        return bytes.toByteArray();
    }

    static Summary decodeSummary(byte[] bytes) throws IOException {
        if (bytes == null || bytes.length > MAX_TEXT) {
            throw new IOException("Review summary is too large or missing.");
        }
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            readVersion(in);
            UUID id = UUID.fromString(readString(in));
            Mode mode = readEnum(in, Mode.class);
            String title = readString(in);
            GameDifficulty board = readEnum(in, GameDifficulty.class);
            int count = bounded(in.readInt(), 2, 4, "player count");
            List<PlayerEntry> players = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                players.add(new PlayerEntry(readString(in), readEnum(in, PlayerColor.class),
                        readEnum(in, PlayerAvatar.class)));
            }
            int computer = in.readInt();
            boolean resumed = in.readBoolean();
            boolean truncated = in.readBoolean();
            Instant started = Instant.parse(readString(in));
            Instant completed = Instant.parse(readString(in));
            Duration duration = Duration.ofMillis(in.readLong());
            int rankCount = bounded(in.readInt(), count, count, "rank count");
            List<Integer> ranking = new ArrayList<>();
            for (int i = 0; i < rankCount; i++) ranking.add(in.readInt());
            int frames = bounded(in.readInt(), 2, MatchReview.MAX_FRAMES, "frame count");
            if (in.read() != -1) throw new IOException("Unexpected review summary data.");
            return new Summary(id, mode, title, board, players, computer, resumed, truncated,
                    started, completed, duration, ranking, frames);
        } catch (RuntimeException e) {
            throw new IOException("Invalid review summary.", e);
        }
    }

    private static byte[] encodeRecording(Recording recording) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(bytes))) {
            out.writeInt(MAGIC);
            out.writeInt(FORMAT);
            out.writeInt(recording.size());
            for (Frame frame : recording.frames()) writeFrame(out, frame, recording.summary().startedAt());
        }
        if (bytes.size() > MAX_PAYLOAD) throw new IOException("Recording is too large to archive.");
        return bytes.toByteArray();
    }

    private static Recording decodeRecording(Summary summary, byte[] payload) throws IOException {
        try (DataInputStream in = new DataInputStream(new LimitedInputStream(
                new GZIPInputStream(new ByteArrayInputStream(payload)), MAX_UNCOMPRESSED))) {
            readVersion(in);
            int count = bounded(in.readInt(), 2, MatchReview.MAX_FRAMES, "frame count");
            if (count != summary.frameCount()) throw new IOException("Review frame count mismatch.");
            List<Frame> frames = new ArrayList<>(count);
            for (int i = 0; i < count; i++) frames.add(readFrame(in));
            if (in.read() != -1) throw new IOException("Unexpected replay data.");
            return new Recording(summary, frames);
        } catch (RuntimeException e) {
            throw new IOException("Invalid playback data.", e);
        }
    }

    private static void writeFrame(DataOutputStream out, Frame frame, Instant time) throws IOException {
        writeEnum(out, frame.event());
        out.writeInt(frame.actorSeat());
        writeString(out, GameSnapshotCodec.encode(frame.position(), time));
        writeString(out, frame.detail());
        writeDice(out, frame.dice());
        writeOptionalEnum(out, frame.outcome());
        out.writeBoolean(frame.decision() != null);
        if (frame.decision() != null) writeDecision(out, frame.decision());
        out.writeBoolean(frame.movement() != null);
        if (frame.movement() != null) writeMovement(out, frame.movement());
        out.writeBoolean(frame.quiz() != null);
        if (frame.quiz() != null) writeQuiz(out, frame.quiz());
        writeOptionalEnum(out, frame.surprise());
    }

    private static Frame readFrame(DataInputStream in) throws IOException {
        Event event = readEnum(in, Event.class);
        int actor = in.readInt();
        GameSnapshot position;
        try {
            position = GameSnapshotCodec.decode(readString(in));
        } catch (GameSnapshotCodec.CorruptSaveException error) {
            throw new IOException("Invalid archived board.", error);
        }
        String detail = readString(in);
        Dice dice = readDice(in);
        Outcome outcome = readOptionalEnum(in, Outcome.class);
        Decision decision = in.readBoolean() ? readDecision(in) : null;
        Movement movement = in.readBoolean() ? readMovement(in) : null;
        Quiz quiz = in.readBoolean() ? readQuiz(in) : null;
        SurpriseEvent surprise = readOptionalEnum(in, SurpriseEvent.class);
        return new Frame(event, actor, position, detail, dice, outcome, decision, movement, quiz, surprise);
    }

    private static void writeDice(DataOutputStream out, Dice dice) throws IOException {
        out.writeInt(dice.steps());
        out.writeInt(dice.special());
        out.writeBoolean(dice.ultraSurprise());
    }

    private static Dice readDice(DataInputStream in) throws IOException {
        return new Dice(in.readInt(), in.readInt(), in.readBoolean());
    }

    private static void writeDecision(DataOutputStream out, Decision decision) throws IOException {
        writeDice(out, decision.dice());
        out.writeInt(decision.selectedPiece());
        out.writeInt(decision.options().size());
        for (Option option : decision.options()) {
            out.writeInt(option.pieceId());
            out.writeInt(option.from());
            out.writeInt(option.to());
            out.writeInt(option.score());
            out.writeInt(option.facts().size());
            for (Fact fact : option.facts()) writeEnum(out, fact);
        }
    }

    private static Decision readDecision(DataInputStream in) throws IOException {
        Dice dice = readDice(in);
        int selected = in.readInt();
        int count = bounded(in.readInt(), 1, Piece.PIECES_PER_PLAYER, "legal pieces");
        List<Option> options = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int id = in.readInt();
            int from = in.readInt();
            int to = in.readInt();
            int score = in.readInt();
            int factsCount = bounded(in.readInt(), 0, Fact.values().length, "move facts");
            List<Fact> facts = new ArrayList<>();
            for (int j = 0; j < factsCount; j++) facts.add(readEnum(in, Fact.class));
            options.add(new Option(id, from, to, score, facts));
        }
        return new Decision(dice, options, selected);
    }

    private static void writeMovement(DataOutputStream out, Movement movement) throws IOException {
        writeEnum(out, movement.color());
        out.writeInt(movement.pieceId());
        out.writeInt(movement.from());
        out.writeInt(movement.to());
        writeOptionalEnum(out, movement.capturedColor());
        out.writeInt(movement.capturedId());
        out.writeBoolean(movement.finished());
    }

    private static Movement readMovement(DataInputStream in) throws IOException {
        return new Movement(readEnum(in, PlayerColor.class), in.readInt(), in.readInt(), in.readInt(),
                readOptionalEnum(in, PlayerColor.class), in.readInt(), in.readBoolean());
    }

    private static void writeQuiz(DataOutputStream out, Quiz quiz) throws IOException {
        writeString(out, quiz.questionId());
        writeEnum(out, quiz.difficulty());
        writeString(out, quiz.question());
        for (String answer : quiz.answers()) writeString(out, answer);
        out.writeInt(quiz.correctIndex());
        out.writeInt(quiz.selectedIndex());
        out.writeInt(quiz.effectSteps());
        writeString(out, quiz.source());
    }

    private static Quiz readQuiz(DataInputStream in) throws IOException {
        String id = readString(in);
        QuestionDifficulty difficulty = readEnum(in, QuestionDifficulty.class);
        String question = readString(in);
        List<String> answers = new ArrayList<>();
        for (int i = 0; i < 4; i++) answers.add(readString(in));
        int correct = in.readInt();
        int selected = in.readInt();
        int effect = in.readInt();
        String source = readString(in);
        return new Quiz(id, difficulty, question, answers, correct, selected, effect, source);
    }

    private static void readVersion(DataInputStream in) throws IOException {
        if (in.readInt() != MAGIC) throw new IOException("Not a Giraffes replay.");
        int version = in.readInt();
        if (version != FORMAT) throw new IOException("Unsupported replay format: " + version);
    }

    private static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = Objects.requireNonNull(value).getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_TEXT) throw new IOException("Archived text exceeds size limit.");
        out.writeInt(bytes.length);
        out.write(bytes);
    }

    private static String readString(DataInputStream in) throws IOException {
        int length = bounded(in.readInt(), 0, MAX_TEXT, "text size");
        byte[] bytes = in.readNBytes(length);
        if (bytes.length != length) throw new EOFException("Incomplete archived text.");
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static <E extends Enum<E>> void writeEnum(DataOutputStream out, E value) throws IOException {
        writeString(out, value.name());
    }

    private static <E extends Enum<E>> E readEnum(DataInputStream in, Class<E> type) throws IOException {
        return Enum.valueOf(type, readString(in));
    }

    private static <E extends Enum<E>> void writeOptionalEnum(DataOutputStream out, E value) throws IOException {
        out.writeBoolean(value != null);
        if (value != null) writeEnum(out, value);
    }

    private static <E extends Enum<E>> E readOptionalEnum(DataInputStream in, Class<E> type) throws IOException {
        return in.readBoolean() ? readEnum(in, type) : null;
    }

    private static int bounded(int value, int min, int max, String description) throws IOException {
        if (value < min || value > max) throw new IOException("Invalid archived " + description + ".");
        return value;
    }

    /** Avoid unbounded decompression if a malformed file is placed into the database. */
    private static final class LimitedInputStream extends FilterInputStream {
        private long remaining;

        LimitedInputStream(InputStream source, long limit) {
            super(source);
            remaining = limit;
        }

        @Override public int read() throws IOException {
            int value = in.read();
            if (value >= 0 && --remaining < 0) throw new IOException("Replay exceeds expanded size limit.");
            return value;
        }

        @Override public int read(byte[] bytes, int offset, int length) throws IOException {
            int amount = (int) Math.min(length, remaining + 1);
            int read = in.read(bytes, offset, amount);
            if (read > 0 && (remaining -= read) < 0) throw new IOException("Replay exceeds expanded size limit.");
            return read;
        }
    }
}
