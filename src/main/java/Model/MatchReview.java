package Model;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.MoveRiskEvaluator.LandingEvaluation;
import Model.TurnRollRules.Outcome;

/**
 * An educational recording of a real completed game. Frames are immutable
 * board positions, rather than instructions that replay a game with new
 * random dice, questions or surprises.
 *
 * The review domain is intentionally independent of JavaFX, the normal
 * save slot, achievements and individual Learning Lab profiles.
 */
public final class MatchReview {
    private MatchReview() {}
    public static final int MAX_FRAMES = 12_000;

    public enum Mode {
        MULTIPLAYER("Multiplayer"), SOLO("Against Gigi"), TOURNAMENT("Tournament");
        private final String label;
        Mode(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    public enum Event {
        START("Starting position"),
        ROLL("Dice roll"),
        DECISION("Piece selection"),
        MOVE("Piece movement"),
        QUESTION("Quiz answer"),
        SURPRISE("Surprise square"),
        SURPRISE_ROLL("Surprise dice"),
        TURN_END("Turn completed"),
        TIMEOUT("Turn timer expired"),
        FINISH("Match finished");

        private final String label;
        Event(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Bits stored in the archive are stable, named facts—not private scores. */
    public enum Fact {
        CAPTURE("Capture an opponent"),
        PROTECTED("Land on a protected square"),
        HOME("Advance on the home path"),
        FINISH("Bring a piece home"),
        RELEASE("Release from the castle"),
        QUESTION("Question square"),
        SURPRISE("Surprise square"),
        THREAT("Possible immediate capture");

        private final String description;
        Fact(String description) { this.description = description; }
        public String description() { return description; }
    }

    /**
     * Score from the existing balanced Smart Hint strategy. This is an
     * educational comparison of immediate consequences, not proof that a
     * move was optimal or a prediction of future random rolls.
     */
    public record Option(int pieceId, int from, int to, int score, List<Fact> facts) {
        public Option {
            if (pieceId < 0 || pieceId >= Piece.PIECES_PER_PLAYER
                    || from < Piece.CASTLE_PROGRESS || to <= from || to > 1000
                    || score < -1000 || score > 1000) {
                throw new IllegalArgumentException("Invalid archived legal move.");
            }
            facts = List.copyOf(facts);
            if (new HashSet<>(facts).size() != facts.size()) {
                throw new IllegalArgumentException("Duplicate move facts.");
            }
        }

        public boolean has(Fact f) { return facts.contains(f); }

        public String pieceName() { return "Piece " + (pieceId + 1); }

        public String describe() {
            String motion = from == Piece.CASTLE_PROGRESS
                    ? "Leave the castle" : "Advance " + (to - from) + " spaces";
            if (facts.isEmpty()) return motion;
            return motion + " · " + String.join(" · ", facts.stream()
                    .map(Fact::description).toList());
        }
    }

    /** The actual roll that led to a decision, including special surprise dice. */
    public record Dice(int steps, int special, boolean ultraSurprise) {
        public static final Dice NONE = new Dice(0, 0, false);
        public Dice {
            if (steps < 0 || steps > 6 || special < 0 || special > 6
                    || (steps == 0 && (special != 0 || ultraSurprise))
                    || (ultraSurprise && special == 0)) {
                throw new IllegalArgumentException("Invalid recorded dice.");
            }
        }

        public boolean present() { return steps > 0; }

        public String description(GameDifficulty board) {
            if (!present()) return "No roll recorded";
            String label = "Steps " + steps;
            if (special > 0) {
                label += " · " + (ultraSurprise || board == GameDifficulty.HARD
                        ? "UltraBoost " : "Boost ") + special;
            }
            return label;
        }
    }

    /** Exactly which legal choices were offered and which piece really moved. */
    public record Decision(Dice dice, List<Option> options, int selectedPiece) {
        public Decision {
            Objects.requireNonNull(dice);
            if (!dice.present()) throw new IllegalArgumentException("A decision needs dice.");
            options = List.copyOf(options);
            if (options.isEmpty() || options.size() > Piece.PIECES_PER_PLAYER
                    || options.stream().map(Option::pieceId).distinct().count() != options.size()) {
                throw new IllegalArgumentException("Invalid decision options.");
            }
            if (options.stream().noneMatch(o -> o.pieceId() == selectedPiece)) {
                throw new IllegalArgumentException("Chosen piece was not a legal option.");
            }
        }

        public Option selected() {
            return options.stream().filter(o -> o.pieceId() == selectedPiece)
                    .findFirst().orElseThrow();
        }

        public Option recommended() {
            return options.stream().max(Comparator.comparingInt(Option::score)
                    .thenComparingInt(o -> -o.pieceId())).orElseThrow();
        }

        public int opportunityGap() { return recommended().score() - selected().score(); }

        public boolean hasAlternative() { return options.size() > 1; }

        public boolean matchesAdvisor() { return opportunityGap() == 0; }
    }

    /** A movement can be caused by the actor or by an effect on another piece. */
    public record Movement(PlayerColor color, int pieceId, int from, int to,
                           PlayerColor capturedColor, int capturedId, boolean finished) {
        public Movement {
            Objects.requireNonNull(color);
            if (pieceId < 0 || pieceId >= Piece.PIECES_PER_PLAYER
                    || from < Piece.CASTLE_PROGRESS || to < Piece.CASTLE_PROGRESS
                    || from > 1000 || to > 1000
                    || (capturedColor == null && capturedId != -1)
                    || (capturedColor != null && (capturedColor == color || capturedId < 0
                            || capturedId >= Piece.PIECES_PER_PLAYER))) {
                throw new IllegalArgumentException("Invalid archived movement.");
            }
        }

        public boolean capture() { return capturedColor != null; }
        public int distance() { return to - from; }
    }

    /**
     * A frozen question, so an administrator can later edit the question
     * bank without changing what the players actually saw in the match.
     */
    public record Quiz(String questionId, QuestionDifficulty difficulty, String question,
                       List<String> answers, int correctIndex, int selectedIndex,
                       int effectSteps, String source) {
        public Quiz {
            Question validated = new Question(questionId, question, difficulty,
                    answers, correctIndex, source);
            questionId = validated.getId();
            question = validated.getText();
            answers = validated.getAnswers();
            source = validated.getSource();
            if (selectedIndex < 0 || selectedIndex > 3
                    || QuestionEffect.calculateSteps(difficulty, selectedIndex == correctIndex) != effectSteps) {
                throw new IllegalArgumentException("Invalid archived quiz answer.");
            }
        }

        public boolean correct() { return selectedIndex == correctIndex; }
        public String chosenAnswer() { return answers.get(selectedIndex); }
        public String correctAnswer() { return answers.get(correctIndex); }

        public static Quiz from(QuestionResultEvent result) {
            Question q = result.getQuestion();
            return new Quiz(q.getId(), q.getDifficulty(), q.getText(), q.getAnswers(),
                    q.getCorrectAnswerIndex(), result.getSelectedAnswerIndex(),
                    result.getMovementSteps(), q.getSource());
        }
    }

    /**
     * The board's active seat may have changed when a roll ends a turn;
     * actorSeat identifies the person who actually caused the event.
     */
    public record Frame(Event event, int actorSeat, GameSnapshot position, String detail,
                        Dice dice, Outcome outcome, Decision decision, Movement movement,
                        Quiz quiz, SurpriseEvent surprise) {
        public Frame {
            Objects.requireNonNull(event);
            Objects.requireNonNull(position);
            Objects.requireNonNull(dice);
            detail = Objects.requireNonNull(detail);
            int count = position.players().size();
            if (count < 2 || count > 4 || actorSeat < -1 || actorSeat >= count
                    || position.activeIndex() < 0 || position.activeIndex() >= count
                    || position.elapsedMillis() < 0 || detail.length() > 2048) {
                throw new IllegalArgumentException("Invalid replay event.");
            }
            if (!position.finishedPlayers().isEmpty() || !position.skippedPlayers().isEmpty()
                    || !position.ranking().isEmpty() || position.consecutiveSixes() != 0
                    || position.bonusRollPending() || position.turnTimerSeconds() != 0) {
                throw new IllegalArgumentException("A recording frame must be view-only.");
            }
            if ((event == Event.START || event == Event.FINISH) != (actorSeat == -1)
                    || (event == Event.DECISION) != (decision != null)
                    || (event == Event.MOVE) != (movement != null)
                    || (event == Event.QUESTION) != (quiz != null)
                    || (event == Event.SURPRISE) != (surprise != null)
                    || (event == Event.ROLL) != (outcome != null)) {
                throw new IllegalArgumentException("Replay event and payload disagree.");
            }
            if (event == Event.ROLL || event == Event.SURPRISE_ROLL || event == Event.DECISION) {
                if (!dice.present()) throw new IllegalArgumentException("Missing recorded dice.");
            } else if (dice.present()) {
                throw new IllegalArgumentException("Unexpected dice on this event.");
            }
            if (decision != null && (!decision.dice().equals(dice)
                    || position.activeIndex() != actorSeat)) {
                throw new IllegalArgumentException("Decision must belong to the active player.");
            }
            if (movement != null) {
                List<GameSnapshot.PiecePosition> pieces = position.pieces().get(movement.color());
                if (pieces == null || pieces.get(movement.pieceId()).progress() != movement.to()
                        || (pieces.get(movement.pieceId()).state() == Piece.State.FINISHED)
                                != movement.finished()) {
                    throw new IllegalArgumentException("Movement does not match its recorded position.");
                }
                if (movement.capture()) {
                    var captured = position.pieces().get(movement.capturedColor());
                    if (captured == null || captured.get(movement.capturedId()).progress()
                            != Piece.CASTLE_PROGRESS) {
                        throw new IllegalArgumentException("Captured piece must be in its castle.");
                    }
                }
            }
        }

        public String actorName() {
            return actorSeat < 0 ? "" : position.players().get(actorSeat).name();
        }

        public long elapsedMillis() { return position.elapsedMillis(); }
        public boolean isCapture() { return movement != null && movement.capture(); }
        public boolean isFinishedPiece() { return movement != null && movement.finished(); }
        public boolean isReviewableDecision() { return decision != null && decision.hasAlternative(); }
    }

    /** Summary information used by the archive without opening every frame. */
    public record Summary(UUID id, Mode mode, String title, GameDifficulty board,
                          List<PlayerEntry> players, int computerSeat, boolean resumed,
                          boolean truncated, Instant startedAt, Instant completedAt,
                          Duration duration, List<Integer> ranking, int frameCount) {
        public Summary {
            Objects.requireNonNull(id);
            Objects.requireNonNull(mode);
            Objects.requireNonNull(board);
            Objects.requireNonNull(startedAt);
            Objects.requireNonNull(completedAt);
            Objects.requireNonNull(duration);
            if (duration.isNegative()) throw new IllegalArgumentException("Negative match duration.");
            duration = Duration.ofMillis(duration.toMillis());
            title = Objects.requireNonNull(title).strip();
            players = new GameSetup().validate(players);
            int seats = players.size();
            ranking = List.copyOf(ranking);
            if (title.isBlank() || title.length() > 256 || frameCount < 2 || frameCount > MAX_FRAMES
                    || duration.isNegative() || completedAt.isBefore(startedAt)
                    || ranking.size() != players.size()
                    || new HashSet<>(ranking).size() != players.size()
                    || ranking.stream().anyMatch(i -> i < 0 || i >= seats)) {
                throw new IllegalArgumentException("Invalid match review metadata.");
            }
            if (mode == Mode.SOLO) {
                if (players.size() != 2 || computerSeat != 1
                        || !SoloMatch.OPPONENT_NAME.equals(players.get(computerSeat).name())) {
                    throw new IllegalArgumentException("Solo recording has no explicit computer.");
                }
            } else if (computerSeat != -1) {
                throw new IllegalArgumentException("Computer assigned to a human match.");
            }
        }

        public PlayerEntry winner() { return players.get(ranking.get(0)); }
        public boolean isComputer(int seat) { return computerSeat >= 0 && seat == computerSeat; }
        public String playerNames() { return String.join(" vs ", players.stream().map(PlayerEntry::name).toList()); }
        public String completeness() {
            if (resumed && truncated) return "Resumed segment · shortened";
            if (resumed) return "Resumed segment";
            if (truncated) return "Shortened recording";
            return "Full recording";
        }
    }

    /** A fully completed and immutable archive. */
    public record Recording(Summary summary, List<Frame> frames) {
        public Recording {
            Objects.requireNonNull(summary);
            frames = List.copyOf(frames);
            if (frames.size() != summary.frameCount()
                    || frames.get(0).event() != Event.START
                    || frames.get(frames.size() - 1).event() != Event.FINISH) {
                throw new IllegalArgumentException("Recording has no complete event boundaries.");
            }
            GameSnapshot first = frames.get(0).position();
            long previous = -1;
            for (int i = 0; i < frames.size(); i++) {
                Frame frame = frames.get(i);
                GameSnapshot p = frame.position();
                if (p.difficulty() != summary.board()
                        || !p.players().equals(summary.players())
                        || !sameAvatars(p.players(), summary.players())
                        || !p.safeSquares().equals(first.safeSquares())
                        || !p.questionSquares().equals(first.questionSquares())
                        || !p.surpriseSquares().equals(first.surpriseSquares())
                        || frame.elapsedMillis() < previous
                        || (i != 0 && frame.event() == Event.START)
                        || (i != frames.size() - 1 && frame.event() == Event.FINISH)) {
                    throw new IllegalArgumentException("Inconsistent replay frames.");
                }
                previous = frame.elapsedMillis();
            }
            // Validate the layout once; subsequent replay frames use that
            // exact layout and independently validated piece positions.
            GameState layout = GameState.restore(first);
            for (Frame frame : frames) {
                for (PlayerEntry player : summary.players()) {
                    var pieces = frame.position().pieces().get(player.color());
                    if (pieces == null || pieces.size() != Piece.PIECES_PER_PLAYER) {
                        throw new IllegalArgumentException("Missing pieces in replay.");
                    }
                    int finish = layout.getFinishSteps(player.color());
                    int entry = layout.getEntrySteps(player.color());
                    for (var piece : pieces) {
                        int progress = piece.progress();
                        if (progress < Piece.CASTLE_PROGRESS || progress > finish) {
                            throw new IllegalArgumentException("Piece outside replay board.");
                        }
                        Piece.State expected = progress == Piece.CASTLE_PROGRESS ? Piece.State.CASTLE
                                : progress == finish ? Piece.State.FINISHED
                                : progress > entry ? Piece.State.HOME_PATH : Piece.State.TRACK;
                        if (piece.state() != expected) throw new IllegalArgumentException("Replay piece state mismatch.");
                    }
                }
            }
        }

        public Frame at(int index) { return frames.get(index); }

        public int size() { return frames.size(); }
    }

    private static boolean sameAvatars(List<PlayerEntry> a, List<PlayerEntry> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (a.get(i).avatar() != b.get(i).avatar()) return false;
        }
        return true;
    }

    /** Builds all move facts with the original legal-move and scoring engines. */
    public static List<Option> legalOptions(GameState game) {
        var evaluator = new MoveRiskEvaluator();
        var strategy = new BalancedMoveScoringStrategy();
        List<Option> result = new ArrayList<>();
        for (MoveCandidate candidate : game.getMoveCandidates()) {
            LandingEvaluation e = evaluator.evaluate(game, candidate);
            List<Fact> facts = new ArrayList<>();
            if (e.capture()) facts.add(Fact.CAPTURE);
            if (e.protectedSquare()) facts.add(Fact.PROTECTED);
            if (e.homePath()) facts.add(Fact.HOME);
            if (e.finish()) facts.add(Fact.FINISH);
            if (e.castleRelease()) facts.add(Fact.RELEASE);
            if (e.questionSquare()) facts.add(Fact.QUESTION);
            if (e.surpriseSquare()) facts.add(Fact.SURPRISE);
            if (e.captureRisk()) facts.add(Fact.THREAT);
            result.add(new Option(candidate.piece().getId(), candidate.fromProgress(),
                    candidate.toProgress(), strategy.score(candidate, e), facts));
        }
        return List.copyOf(result);
    }

    /**
     * Opens an isolated copy of a recorded decision. The real original roll
     * is injected into the copy—not the live match—and options must match
     * the recorded legal destinations. No new question or surprise is drawn.
     */
    public static GameState openDecision(Frame frame) {
        Decision decision = Objects.requireNonNull(frame.decision(), "Not a decision frame");
        GameState copy = GameState.restore(frame.position());
        PlayerEntry player = copy.getActivePlayer();
        Dice dice = decision.dice();
        Outcome outcome;
        if (dice.ultraSurprise()) {
            outcome = copy.recordUltraBoostSurpriseRoll(player, dice.steps(), dice.special());
        } else if (copy.getDifficulty() == GameDifficulty.EASY) {
            outcome = copy.recordRoll(player, dice.steps());
        } else {
            outcome = copy.recordAdvancedRoll(player, dice.steps(), dice.special());
        }
        if (outcome != Outcome.MOVE_REQUIRED) throw new IllegalArgumentException("Archived roll no longer has legal moves.");
        List<Option> current = legalOptions(copy);
        // Ignore score changes in future editions, but do not let the
        // drill claim an option is legal if the actual rules disagree.
        for (Option option : decision.options()) {
            if (current.stream().noneMatch(o -> o.pieceId() == option.pieceId()
                    && o.from() == option.from() && o.to() == option.to())) {
                throw new IllegalArgumentException("The rules for this archived decision have changed.");
            }
        }
        if (current.size() != decision.options().size()) {
            throw new IllegalArgumentException("The recorded legal moves do not match the current rules.");
        }
        return copy;
    }

    public record Trial(Option selected, Option advisor, MoveResult actual, GameSnapshot landing) {
        public Trial {
            Objects.requireNonNull(selected);
            Objects.requireNonNull(advisor);
            Objects.requireNonNull(actual);
            Objects.requireNonNull(landing);
        }

        public boolean matchesAdvisor() { return selected.score() == advisor.score(); }
        public int difference() { return advisor.score() - selected.score(); }
    }

    /** Exercises only the first landing; uncertain chain effects remain unexplored. */
    public static Trial tryMove(Frame frame, int pieceId) {
        GameState copy = openDecision(frame);
        Decision decision = frame.decision();
        Option option = decision.options().stream().filter(o -> o.pieceId() == pieceId)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Piece is not selectable."));
        PlayerEntry player = copy.getActivePlayer();
        Piece piece = copy.getPieces(player).get(pieceId);
        MoveResult result = copy.movePieceForLanding(player, piece);
        return new Trial(option, decision.recommended(), result, copy.captureReplayPosition());
    }

    /** Called by the real GameplayController, never by practice or replay screens. */
    public static final class Recorder {
        private final UUID id;
        private final GameState state;
        private final Mode mode;
        private final String title;
        private final int computerSeat;
        private final boolean resumed;
        private final Instant startedAt;
        private final List<Frame> frames = new ArrayList<>();
        private boolean truncated;
        private Recording completed;

        public Recorder(GameState state, Mode mode, String title, int computerSeat, boolean resumed) {
            this(state, mode, title, computerSeat, resumed, UUID.randomUUID(), Instant.now());
        }

        Recorder(GameState state, Mode mode, String title, int computerSeat, boolean resumed,
                 UUID id, Instant startedAt) {
            this.state = Objects.requireNonNull(state);
            this.mode = Objects.requireNonNull(mode);
            this.title = Objects.requireNonNull(title);
            this.computerSeat = computerSeat;
            this.resumed = resumed;
            this.id = Objects.requireNonNull(id);
            this.startedAt = Objects.requireNonNull(startedAt);
            add(Event.START, null, resumed ? "Resume checkpoint — earlier events were not recorded."
                    : "The match begins.", Dice.NONE, null, null, null, null, null);
        }

        public UUID id() { return id; }

        private void add(Event event, PlayerEntry actor, String detail, Dice dice,
                         Outcome outcome, Decision decision, Movement movement, Quiz quiz,
                         SurpriseEvent surprise) {
            if (completed != null) throw new IllegalStateException("Recording is already complete.");
            // Reserve one slot for FINISH. No unbounded memory growth in
            // unusually long games; the recording is labelled if shortened.
            if (event != Event.FINISH && frames.size() >= MAX_FRAMES - 1) {
                truncated = true;
                return;
            }
            int seat = actor == null ? -1 : state.getPlayers().indexOf(actor);
            if (actor != null && seat < 0) throw new IllegalArgumentException("Unknown recording player.");
            frames.add(new Frame(event, seat, state.captureReplayPosition(),
                    detail, dice, outcome, decision, movement, quiz, surprise));
        }

        public void roll(PlayerEntry player, Dice dice, Outcome outcome) {
            String detail = switch (outcome) {
                case MOVE_REQUIRED -> "A legal piece can be selected.";
                case BONUS_ROLL -> "An extra roll was earned.";
                case TURN_PASSED -> "No move was available; turn passed.";
                case THIRD_SIX_FORFEIT -> "Third consecutive six; turn forfeited.";
            };
            add(Event.ROLL, player, detail, dice, outcome, null, null, null, null);
        }

        public void decision(PlayerEntry player, Piece selected) {
            if (frames.size() >= MAX_FRAMES - 1) { truncated = true; return; }
            Dice dice = new Dice(state.getPendingRoll(), state.getPendingSpecialDie(),
                    state.isPendingSurpriseUltraBoost());
            Decision decision = new Decision(dice, legalOptions(state), selected.getId());
            add(Event.DECISION, player, "Selected " + decision.selected().pieceName(),
                    dice, null, decision, null, null, null);
        }

        public void movement(PlayerEntry player, MoveResult result) {
            Piece p = result.piece();
            Piece captured = result.captured().orElse(null);
            Movement m = new Movement(p.getColor(), p.getId(), result.fromProgress(),
                    result.toProgress(), captured == null ? null : captured.getColor(),
                    captured == null ? -1 : captured.getId(), p.isFinished());
            String detail;
            if (p.isFinished()) detail = p.getColor() + " piece " + (p.getId() + 1) + " reached home.";
            else if (p.isInCastle()) detail = p.getColor() + " piece " + (p.getId() + 1) + " returned to castle.";
            else if (result.fromProgress() == Piece.CASTLE_PROGRESS) detail = "A piece left the castle.";
            else if (m.distance() > 0) detail = "A piece advanced " + m.distance() + " spaces.";
            else if (m.distance() < 0) detail = "A piece moved back " + (-m.distance()) + " spaces.";
            else detail = "The piece could not advance.";
            if (m.capture()) detail += " Captured " + m.capturedColor() + " piece " + (m.capturedId() + 1) + ".";
            add(Event.MOVE, player, detail, Dice.NONE, null, null, m, null, null);
        }

        public void question(PlayerEntry player, QuestionResultEvent answer) {
            Quiz quiz = Quiz.from(answer);
            String detail = (quiz.correct() ? "Correct answer" : "Incorrect answer")
                    + " · " + (quiz.effectSteps() > 0 ? "+" : "") + quiz.effectSteps() + " steps.";
            add(Event.QUESTION, player, detail, Dice.NONE, null, null, null, quiz, null);
        }

        public void surprise(PlayerEntry player, SurpriseEvent event, String detail) {
            add(Event.SURPRISE, player, detail, Dice.NONE, null, null, null, null, event);
        }

        public void surpriseRoll(PlayerEntry player, Dice dice, String detail) {
            add(Event.SURPRISE_ROLL, player, detail, dice, null, null, null, null, null);
        }

        public void turnCompleted(PlayerEntry player) {
            add(Event.TURN_END, player, "Turn ended.", Dice.NONE, null, null, null, null, null);
        }

        public void timedOut(PlayerEntry player) {
            add(Event.TIMEOUT, player, "Turn timer expired.", Dice.NONE, null, null, null, null, null);
        }

        public Recording finish(GameResult result) {
            if (completed != null) return completed;
            if (!state.isGameOver() || !state.getResult().filter(result::equals).isPresent()) {
                throw new IllegalArgumentException("Only a real completed match may be recorded.");
            }
            add(Event.FINISH, null, result.ranking().get(0).name() + " won the match.",
                    Dice.NONE, null, null, null, null, null);
            List<Integer> ranking = result.ranking().stream().map(state.getPlayers()::indexOf).toList();
            Summary summary = new Summary(id, mode, title, state.getDifficulty(), state.getPlayers(),
                    computerSeat, resumed, truncated, startedAt, result.completedAt(),
                    result.duration(), ranking, frames.size());
            completed = new Recording(summary, frames);
            return completed;
        }

        public Optional<Recording> completed() { return Optional.ofNullable(completed); }
    }
}
