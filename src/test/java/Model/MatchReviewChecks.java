package Model;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.MatchReview.Decision;
import Model.MatchReview.Dice;
import Model.MatchReview.Event;
import Model.MatchReview.Fact;
import Model.MatchReview.Frame;
import Model.MatchReview.Mode;
import Model.MatchReview.Option;
import Model.MatchReview.Recording;
import Model.MatchReview.Summary;
import Model.MatchReviewAnalysis.Focus;
import Model.MatchReviewAnalysis.PlayerMetrics;
import Model.TurnRollRules.Outcome;

/**
 * Executable test fixtures exercising the actual GameState rather than
 * fabricating a match's winner. Shared between JUnit and the smoke runner.
 */
public final class MatchReviewChecks {
    private MatchReviewChecks() {}

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    @FunctionalInterface
    private interface Checked { void run() throws Exception; }

    private static void rejects(Class<? extends Throwable> type, Checked action, String message) {
        try {
            action.run();
            throw new AssertionError(message);
        } catch (Throwable error) {
            if (!type.isInstance(error)) throw new AssertionError(message, error);
        }
    }

    private static final PlayerEntry HUMAN = new PlayerEntry("Dania", PlayerColor.RED, PlayerAvatar.PANDA);
    private static final PlayerEntry FRIEND = new PlayerEntry("Marwa", PlayerColor.BLUE, PlayerAvatar.LION);
    private static final PlayerEntry GIGI = new PlayerEntry("Gigi", PlayerColor.BLUE, PlayerAvatar.GIRAFFE);

    private static GameState fresh(GameDifficulty board, PlayerEntry first, PlayerEntry second) {
        GameState game = GameState.forDifficulty(List.of(first, second), new Random(42), board);
        if (!game.getActivePlayer().equals(first)) game.forfeitTurn(game.getActivePlayer());
        return game;
    }

    private static void completeTurn(GameState game, MatchReview.Recorder recorder, PlayerEntry actor, int before) {
        if (!game.isGameOver() && game.isResolvingLanding()) game.finishLanding(actor);
        if (game.getCompletedTurns(actor) > before) recorder.turnCompleted(actor);
    }

    private static Outcome roll(GameState game, MatchReview.Recorder recorder, int steps, int special) {
        PlayerEntry actor = game.getActivePlayer();
        int before = game.getCompletedTurns(actor);
        Outcome outcome = game.getDifficulty() == GameDifficulty.EASY
                ? game.recordRoll(actor, steps) : game.recordAdvancedRoll(actor, steps, special);
        recorder.roll(actor, new Dice(steps, special, false), outcome);
        if (outcome != Outcome.MOVE_REQUIRED) completeTurn(game, recorder, actor, before);
        return outcome;
    }

    private static MoveResult move(GameState game, MatchReview.Recorder recorder, int id) {
        PlayerEntry actor = game.getActivePlayer();
        Piece selected = game.getPieces(actor).get(id);
        recorder.decision(actor, selected);
        MoveResult result = game.movePieceForLanding(actor, selected);
        recorder.movement(actor, result);
        return result;
    }

    private static void finishMove(GameState game, MatchReview.Recorder recorder, int id) {
        PlayerEntry actor = game.getActivePlayer();
        int before = game.getCompletedTurns(actor);
        move(game, recorder, id);
        completeTurn(game, recorder, actor, before);
    }

    /**
     * Starts from a deterministic near-end test position. Every subsequent
     * roll and move is made by the real rules, ending in a real result.
     */
    public static Recording completeRecording(GameDifficulty difficulty, Mode mode, boolean resumed) {
        PlayerEntry opponent = mode == Mode.SOLO ? GIGI : FRIEND;
        return completeRecording(difficulty, mode, resumed, HUMAN, opponent);
    }

    private static Recording completeRecording(GameDifficulty difficulty, Mode mode, boolean resumed,
                                               PlayerEntry human, PlayerEntry opponent) {
        GameState game = fresh(difficulty, human, opponent);
        List<Piece> pieces = game.getPieces(human);
        int end = game.getFinishSteps(human.color());
        game.placeAt(pieces.get(0), end - 3);
        game.placeAt(pieces.get(1), end - 1);
        game.placeAt(pieces.get(2), end);
        game.placeAt(pieces.get(3), end);
        var recorder = new MatchReview.Recorder(game, mode, "Test recording",
                mode == Mode.SOLO ? 1 : -1, resumed);
        int special = difficulty == GameDifficulty.EASY ? 0 : 2;

        check(roll(game, recorder, 1, special) == Outcome.MOVE_REQUIRED, "Two valid choices");
        // A non-finishing choice is intentional to create a useful exercise.
        finishMove(game, recorder, 0);
        check(game.getActivePlayer().equals(opponent), "Opponent receives turn");
        check(roll(game, recorder, 1, special) == Outcome.TURN_PASSED, "No castle release on one");
        check(roll(game, recorder, 1, special) == Outcome.MOVE_REQUIRED, "Piece can now finish");
        finishMove(game, recorder, 1);
        check(roll(game, recorder, 1, special) == Outcome.TURN_PASSED, "Second opponent pass");
        check(roll(game, recorder, 2, special) == Outcome.MOVE_REQUIRED, "Final legal move");
        finishMove(game, recorder, 0);
        check(game.isGameOver(), "Real match completion");
        Recording recording = recorder.finish(game.getResult().orElseThrow());
        check(recorder.finish(game.getResult().orElseThrow()) == recording, "Finish is idempotent");
        return recording;
    }

    public static void recordingsAcrossBoards() {
        for (GameDifficulty board : GameDifficulty.values()) {
            for (Mode mode : Mode.values()) {
                Recording r = completeRecording(board, mode, false);
                check(r.summary().board() == board, "Board preserved");
                check(r.summary().mode() == mode, "Mode preserved");
                check(r.summary().winner().equals(HUMAN), "Actual winner recorded");
                check(r.summary().ranking().equals(List.of(0, 1)), "Actual finishing order");
                check(r.at(0).event() == Event.START, "First frame starting position");
                check(r.at(r.size() - 1).event() == Event.FINISH, "Last frame finish");
                check(r.summary().frameCount() == r.frames().size(), "Frame count");
                long previous = -1;
                GameSnapshot first = r.at(0).position();
                for (Frame frame : r.frames()) {
                    check(frame.elapsedMillis() >= previous, "Monotonic elapsed time");
                    previous = frame.elapsedMillis();
                    GameState copy = GameState.restore(frame.position());
                    check(copy.getDifficulty() == board, "Recorded board can be recreated");
                    check(copy.captureReplayPosition().pieces().equals(frame.position().pieces()),
                            "Piece progress/state round trip");
                    check(copy.getBoardTopology().getSafeSquares().equals(first.safeSquares()),
                            "Original safe squares retained");
                    check(copy.getBoardTopology().getQuestionSquares().equals(first.questionSquares()),
                            "Original questions retained");
                    check(copy.getBoardTopology().getSurpriseSquares().equals(first.surpriseSquares()),
                            "Original surprises retained");
                }
                check(r.at(r.size() - 1).position().pieces().get(HUMAN.color()).stream()
                        .allMatch(p -> p.state() == Piece.State.FINISHED), "Final board shows all winning pieces home");
                check(r.summary().isComputer(1) == (mode == Mode.SOLO), "Explicit mode-dependent bot identity");
            }
        }
    }

    public static void decisionPractice() {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            Recording recording = completeRecording(difficulty, Mode.MULTIPLAYER, false);
            Frame frame = recording.frames().stream().filter(Frame::isReviewableDecision).findFirst().orElseThrow();
            Decision d = frame.decision();
            check(d.options().size() == 2, "Both actual legal pieces recorded");
            check(d.selectedPiece() == 0, "Original choice preserved");
            check(d.recommended().pieceId() == 1, "Finish is recommended by original hint strategy");
            check(d.recommended().has(Fact.FINISH), "Finish fact");
            check(d.opportunityGap() > 0, "Alternative comparison");
            GameSnapshot before = frame.position();
            GameState copy = MatchReview.openDecision(frame);
            check(copy.getPendingRoll() == d.dice().steps(), "Exact original Steps die restored");
            check(copy.getPendingSpecialDie() == d.dice().special(), "Exact original special die restored");
            check(copy.getMoveCandidates().size() == d.options().size(), "Legal alternatives reconstructed");
            MatchReview.Trial alternative = MatchReview.tryMove(frame, 1);
            check(alternative.matchesAdvisor(), "Alternative agrees with advisor");
            check(alternative.actual().piece().isFinished(), "Real alternative reaches home");
            check(alternative.landing().pieces().get(HUMAN.color()).get(1).state() == Piece.State.FINISHED,
                    "Trial board shows actual landing");
            MatchReview.Trial original = MatchReview.tryMove(frame, 0);
            check(!original.matchesAdvisor(), "Original choice differs");
            check(!original.actual().piece().isFinished(), "Original piece does not finish");
            check(original.difference() == d.opportunityGap(), "Difference based on recorded scores");
            check(frame.position().equals(before), "Replay frame not mutated");
            check(frame.position().pieces().get(HUMAN.color()).get(1).state() != Piece.State.FINISHED,
                    "Practicing cannot change original piece");
            rejects(IllegalArgumentException.class, () -> MatchReview.tryMove(frame, 3),
                    "A piece not originally offered cannot be selected");
            rejects(NullPointerException.class, () -> MatchReview.openDecision(recording.at(0)),
                    "Non-decision cannot open as a trial");
        }
    }

    public static void viewOnlyPosition() {
        GameState game = fresh(GameDifficulty.EASY, HUMAN, FRIEND);
        GameSnapshot normal = game.createSnapshot();
        game.recordRoll(HUMAN, 6);
        check(game.isAwaitingMove(), "Roll is pending");
        rejects(IllegalStateException.class, game::createSnapshot, "Normal save still requires a checkpoint");
        GameSnapshot review = game.captureReplayPosition();
        check(review.consecutiveSixes() == 0 && !review.bonusRollPending(), "Preview has neutral bookkeeping");
        check(review.pieces().equals(normal.pieces()), "Preview has exact board position");
        GameState copy = GameState.restore(review);
        check(copy.isAwaitingRoll(), "Preview is an isolated neutral state");
        check(game.isAwaitingMove() && game.getPendingRoll() == 6, "Original game untouched");
        var recorder = new MatchReview.Recorder(game, Mode.MULTIPLAYER, "Started for test", -1, true);
        rejects(IllegalArgumentException.class,
                () -> recorder.finish(new GameResult(List.of(HUMAN, FRIEND), GameDifficulty.EASY,
                        Duration.ZERO, Instant.now())), "Unfinished match may not masquerade as a complete recording");
    }

    /** Real bot question fixture; classifier excludes the computer, not a string name. */
    private static Recording questionRecording(boolean correct, Mode mode) {
        GameState game = fresh(GameDifficulty.MEDIUM, HUMAN, GIGI);
        int end = game.getFinishSteps(HUMAN.color());
        for (int i = 0; i < 3; i++) game.placeAt(game.getPieces(HUMAN).get(i), end);
        game.placeAt(game.getPieces(HUMAN).get(3), end - 1);
        var path = game.getBoardTopology().getPlayerPath(GIGI.color());
        int questionIndex = java.util.stream.IntStream.range(4, game.getEntrySteps(GIGI.color()) - 3)
                .filter(i -> game.getBoardTopology().getQuestionSquares().containsKey(path.get(i)))
                .findFirst().orElseGet(() -> java.util.stream.IntStream
                        .range(1, game.getEntrySteps(GIGI.color()))
                        .filter(i -> game.getBoardTopology().getQuestionSquares().containsKey(path.get(i)))
                        .findFirst().orElseThrow());
        var squareDifficulty = game.getBoardTopology().getQuestionSquares().get(path.get(questionIndex));
        game.placeAt(game.getPieces(GIGI).get(0), questionIndex - 1);
        game.forfeitTurn(HUMAN);
        var recorder = new MatchReview.Recorder(game, mode, "Question fixture", mode == Mode.SOLO ? 1 : -1, false);
        int before = game.getCompletedTurns(GIGI);
        check(roll(game, recorder, 1, 2) == Outcome.MOVE_REQUIRED, "Bot can land on question");
        MoveResult landing = move(game, recorder, 0);
        check(QuestionSquareResolver.forPiece(game, landing.piece()).isPresent(), "Question landing is real");
        Question q = new Question("archived-q", "What does separation of concerns achieve?",
                QuestionDifficulty.valueOf(squareDifficulty.name()),
                List.of("Separation", "Duplication", "No interfaces", "One giant class"), 0, "Original source");
        QuestionResultEvent result = new QuestionResultEvent(q, correct ? 0 : 1);
        recorder.question(GIGI, result);
        recorder.movement(GIGI, game.applyQuestionEffect(landing.piece(), result.getMovementSteps()));
        completeTurn(game, recorder, GIGI, before);
        check(game.getActivePlayer().equals(HUMAN), "The real turn returns to human");
        check(roll(game, recorder, 1, 2) == Outcome.MOVE_REQUIRED, "Human finish available");
        finishMove(game, recorder, 3);
        return recorder.finish(game.getResult().orElseThrow());
    }

    public static void questionPayloadAndHumanProfiles() {
        Recording solo = questionRecording(false, Mode.SOLO);
        Frame f = solo.frames().stream().filter(frame -> frame.quiz() != null).findFirst().orElseThrow();
        check(f.quiz().questionId().equals("archived-q"), "Question ID stored");
        check(f.quiz().question().contains("separation of concerns"), "Original question stored");
        check(f.quiz().chosenAnswer().equals("Duplication"), "Chosen answer preserved");
        check(f.quiz().correctAnswer().equals("Separation"), "Correct answer preserved");
        check(f.quiz().source().equals("Original source"), "Source citation preserved");
        check(!f.quiz().correct() && f.quiz().effectSteps() < 0, "Incorrect penalty preserved");
        List<PlayerMetrics> p = MatchReviewAnalysis.summarize(solo);
        check(p.get(0).questions() == 0, "Bot quiz not attributed to human");
        check(p.get(1).questions() == 1 && p.get(1).rightAnswers() == 0, "Bot quiz available for replay");
        check(p.get(1).computer(), "Explicit computer marker");
        var onlyHuman = MatchReviewAnalysis.profiles(List.of(solo));
        check(onlyHuman.size() == 1 && onlyHuman.get(0).nickname().equals("Dania"),
                "Computer does not enter human analytics");
        check(onlyHuman.get(0).accuracy().isEmpty(), "Empty accuracy is not zero percent");

        Recording multiplayer = questionRecording(true, Mode.MULTIPLAYER);
        var humanNamedGigi = MatchReviewAnalysis.profiles(List.of(multiplayer));
        var named = humanNamedGigi.stream().filter(profile -> profile.nickname().equals("Gigi")).findFirst().orElseThrow();
        check(named.questions() == 1 && named.rightAnswers() == 1, "Multiplayer player Gigi remains human");
        check(named.accuracy().orElseThrow() == 1, "Correct answer accuracy");
        var aggregate = MatchReviewAnalysis.profiles(List.of(solo, multiplayer, solo));
        check(aggregate.stream().filter(x -> x.nickname().equals("Dania")).findFirst().orElseThrow().matches() == 2,
                "Same replay is not aggregated twice");
    }

    /**
     * An actual surprise UltraBoost roll, with a decision taken at its
     * landing-resolution boundary. Reconstructing this choice must not
     * accidentally use the ordinary Medium Boost rule.
     */
    public static void surpriseDecision() {
        GameState game = fresh(GameDifficulty.MEDIUM, HUMAN, FRIEND);
        var path = game.getBoardTopology().getPlayerPath(HUMAN.color());
        int target = java.util.stream.IntStream.range(1, game.getEntrySteps(HUMAN.color()))
                .filter(i -> game.getBoardTopology().getSurpriseSquares().contains(path.get(i)))
                .findFirst().orElseThrow();
        Piece mover = game.getPieces(HUMAN).get(0);
        game.placeAt(mover, target - 1);
        var recorder = new MatchReview.Recorder(game, Mode.MULTIPLAYER, "Surprise fixture", -1, false);
        check(roll(game, recorder, 1, 2) == Outcome.MOVE_REQUIRED, "Surprise landing can be reached");
        MoveResult result = move(game, recorder, 0);
        check(SurpriseSquareResolver.isSurpriseLanding(game, result), "Actual surprise square");
        recorder.surprise(HUMAN, SurpriseEvent.ULTRABOOST_BONUS_TURN, "Extra Steps and UltraBoost");
        Outcome surprise = new SurpriseEventHandler(game).applyUltraBoostBonusTurn(HUMAN, 1, 5);
        check(surprise == Outcome.MOVE_REQUIRED, "UltraBoost value 5 legal on Medium");
        Dice extra = new Dice(1, 5, true);
        recorder.surpriseRoll(HUMAN, extra, "Surprise roll");
        Decision choice = new Decision(extra, MatchReview.legalOptions(game), 0);
        Frame frame = new Frame(Event.DECISION, 0, game.captureReplayPosition(), "Choose", extra,
                null, choice, null, null, null);
        GameState copy = MatchReview.openDecision(frame);
        check(copy.isPendingSurpriseUltraBoost(), "Surprise movement mode retained");
        check(copy.getPendingSpecialDie() == 5, "Special die is not forced into normal range");
        var trial = MatchReview.tryMove(frame, 0);
        check(trial.actual().toProgress() == choice.selected().to(), "Exact original destination applied");
        check(game.isAwaitingMove(), "Live surprise decision is not disturbed");
    }

    public static void timelineAndAnalytics() {
        Recording recording = completeRecording(GameDifficulty.EASY, Mode.MULTIPLAYER, false);
        var timeline = new MatchReviewAnalysis.Timeline(recording);
        check(timeline.frameIndex() == 0, "Start from first frame");
        check(!timeline.hasPrevious() && timeline.hasNext(), "First controls");
        check(timeline.next() && timeline.frameIndex() == 1, "Next frame");
        check(timeline.previous() && timeline.frameIndex() == 0, "Previous frame");
        timeline.filter(Focus.QUESTIONS, -1);
        check(timeline.empty() && timeline.frameIndex() == -1, "Empty filter has no frame");
        check(!timeline.next() && !timeline.previous(), "Empty filter navigation safe");
        rejects(IllegalStateException.class, timeline::current, "Cannot claim a frame on empty filter");
        timeline.filter(Focus.DECISIONS, 0);
        check(timeline.visiblePositions().size() == 3, "Three recorded decisions");
        check(timeline.current().actorSeat() == 0, "Actor filter");
        timeline.filter(Focus.ROLLS, 1);
        check(timeline.visiblePositions().size() == 2, "Opponent's two ordinary rolls");
        timeline.jumpToFrame(recording.size() - 1);
        check(timeline.current().event() == Event.FINISH && !timeline.hasNext(), "Jump to finish");
        rejects(IndexOutOfBoundsException.class, () -> timeline.seek(recording.size()), "Invalid seek rejected");
        rejects(IllegalArgumentException.class, () -> timeline.filter(Focus.ALL, 5), "Unknown player filter");
        List<PlayerMetrics> stats = MatchReviewAnalysis.summarize(recording);
        PlayerMetrics human = stats.get(0), opponent = stats.get(1);
        check(human.rolls() == 3, "Human ordinary rolls");
        check(human.movements() == 3, "Human actual moves");
        check(human.piecesHome() == 2, "Only observed finishes count");
        check(human.placement() == 1 && opponent.placement() == 2, "Finishing places");
        check(opponent.noMoveRolls() == 2 && opponent.movements() == 0, "No moves on castle passes");
        check(human.dieFaces().equals(List.of(2, 1, 0, 0, 0, 0)), "Real dice histogram");
        check(human.sixes() == 0, "No fabricated sixes");
        check(human.averageStepsRoll().orElseThrow() > 1, "Mean observed Steps value");
        check(human.meaningfulDecisions() >= 1 && human.missedFinishes() >= 1, "Alternative finish observed");
        check(human.advisorAgreement().isPresent(), "Advisor agreement has observed denominator");
        check(opponent.advisorAgreement().isEmpty(), "No choices is not zero agreement");
        var highlights = MatchReviewAnalysis.highlights(recording, 0, 10);
        check(highlights.stream().anyMatch(h -> h.kind() == MatchReviewAnalysis.HighlightKind.HOME),
                "Finish moments");
        check(highlights.stream().anyMatch(h -> h.kind() == MatchReviewAnalysis.HighlightKind.MISSED_OPPORTUNITY),
                "Alternative choice moments");
        check(highlights.stream().allMatch(h -> h.player().equals("Dania")), "Highlight filter");
        check(!MatchReviewAnalysis.studyTips(human).isEmpty(), "Actionable tips");
    }

    public static void resumedAndCsv() {
        Recording full = completeRecording(GameDifficulty.EASY, Mode.MULTIPLAYER, false);
        Recording segment = completeRecording(GameDifficulty.HARD, Mode.TOURNAMENT, true,
                new PlayerEntry("dania", PlayerColor.RED), FRIEND);
        check(segment.summary().resumed(), "Resumed tag");
        check(segment.summary().completeness().contains("Resumed"), "UI completeness label");
        check(segment.at(0).detail().contains("earlier events were not recorded"), "Explicit partial-history note");
        List<MatchReviewAnalysis.Profile> profiles = MatchReviewAnalysis.profiles(List.of(full, segment));
        var dania = profiles.stream().filter(p -> p.nickname().equalsIgnoreCase("Dania")).findFirst().orElseThrow();
        check(dania.matches() == 2 && dania.fullRecordings() == 1, "Unique nickname with case folding");
        check(dania.wins() == 2, "Result counts even if replay segment is partial");
        check(dania.boards().get(GameDifficulty.EASY) == 1 && dania.boards().get(GameDifficulty.HARD) == 1,
                "Board counts");
        check(dania.modes().get(Mode.TOURNAMENT) == 1, "Mode counts");
        check(dania.recordedDuration().compareTo(full.summary().duration().plus(segment.summary().duration())) <= 0,
                "Observed elapsed time is not inflated");

        Recording unsafeName = completeRecording(GameDifficulty.EASY, Mode.MULTIPLAYER, false,
                new PlayerEntry("=1+1", PlayerColor.RED), FRIEND);
        String csv = MatchReviewAnalysis.exportEvents(unsafeName);
        check(csv.contains("event_number,elapsed_ms"), "Event export header");
        check(csv.contains("\"'=1+1\""), "Formula-like nickname escaped");
        check(csv.split("\r\n").length == unsafeName.size() + 1, "CSV event row count");
        check(MatchReviewAnalysis.csvCell("a,b\"c").equals("\"a,b\"\"c\""), "CSV quote escaping");
        check(MatchReviewAnalysis.csvCell("  @SUM(A1)").startsWith("\"'"), "Leading-space formula protection");
        String exported = MatchReviewAnalysis.exportProfiles(profiles);
        check(exported.contains("complete_recordings") && exported.contains("recorded_seconds"), "Profile export labels");
    }

    public static void rejectsBadFrames() {
        Recording recording = completeRecording(GameDifficulty.EASY, Mode.MULTIPLAYER, false);
        Frame first = recording.at(0);
        rejects(IllegalArgumentException.class,
                () -> new Frame(Event.ROLL, 0, first.position(), "No dice", Dice.NONE,
                        Outcome.MOVE_REQUIRED, null, null, null, null),
                "Roll must include dice");
        rejects(IllegalArgumentException.class,
                () -> new Frame(Event.START, 0, first.position(), "Wrong seat", Dice.NONE,
                        null, null, null, null, null),
                "Start and finish have no actor");
        rejects(IllegalArgumentException.class, () -> new Dice(7, 0, false), "Impossible Steps value");
        rejects(IllegalArgumentException.class, () -> new Dice(0, 2, false), "Special without Steps");
        Option invalidSource = new Option(0, 3, 4, 10, List.of(Fact.PROTECTED));
        rejects(IllegalArgumentException.class,
                () -> new Decision(new Dice(1, 0, false), List.of(invalidSource), 1), "Selected piece must exist");
        rejects(IllegalArgumentException.class,
                () -> new Decision(new Dice(1, 0, false), List.of(invalidSource, invalidSource), 0),
                "Duplicate choices rejected");
        rejects(IllegalArgumentException.class,
                () -> new Option(0, 3, 2, 10, List.of()), "Illegal forward destination");
        Frame decision = recording.frames().stream().filter(Frame::isReviewableDecision).findFirst().orElseThrow();
        Frame changed = new Frame(Event.DECISION, 0, decision.position(), "Changed destination",
                decision.dice(), null,
                new Decision(decision.dice(), List.of(invalidSource), 0), null, null, null);
        rejects(IllegalArgumentException.class, () -> MatchReview.openDecision(changed), "Rule change detected");
        List<Frame> reversed = new ArrayList<>(recording.frames());
        java.util.Collections.reverse(reversed);
        rejects(IllegalArgumentException.class, () -> new Recording(recording.summary(), reversed),
                "Archive boundary and order not valid");
        Summary s = recording.summary();
        rejects(IllegalArgumentException.class,
                () -> new Summary(s.id(), Mode.SOLO, s.title(), s.board(), s.players(), 1,
                        s.resumed(), s.truncated(), s.startedAt(), s.completedAt(), s.duration(),
                        s.ranking(), s.frameCount()), "Invalid computer identity");
    }

    public static void repository(Path file) throws Exception {
        MatchReviewRepository store = new MatchReviewRepository(file);
        Recording one = completeRecording(GameDifficulty.EASY, Mode.MULTIPLAYER, false);
        Recording two = questionRecording(false, Mode.SOLO);
        check(store.list().matches().isEmpty(), "New archive empty");
        check(store.load(UUID.randomUUID()).isEmpty(), "Unknown ID not found");
        check(!store.delete(UUID.randomUUID()), "Unknown ID cannot delete anything");
        store.save(one);
        store.save(two);
        store.save(one);
        var catalog = new MatchReviewRepository(file).list();
        check(catalog.matches().size() == 2 && catalog.unreadable() == 0, "Idempotent saving");
        Recording restored = store.load(one.summary().id()).orElseThrow();
        check(restored.equals(one), "Complete recording round trip");
        check(restored.at(0).position().players().get(0).avatar() == PlayerAvatar.PANDA,
                "Exact player avatar persisted");
        check(store.load(two.summary().id()).orElseThrow().equals(two), "Quiz recording round trip");
        byte[] header = MatchReviewRepository.encodeSummary(one.summary());
        check(MatchReviewRepository.decodeSummary(header).equals(one.summary()), "Summary round trip");
        byte[] damaged = header.clone();
        damaged[0] = 0;
        rejects(IOException.class, () -> MatchReviewRepository.decodeSummary(damaged), "Bad format magic");
        byte[] futureVersion = header.clone();
        futureVersion[7] = 99;
        rejects(IOException.class, () -> MatchReviewRepository.decodeSummary(futureVersion), "Unsupported version");
        byte[] truncated = java.util.Arrays.copyOf(header, header.length - 3);
        rejects(IOException.class, () -> MatchReviewRepository.decodeSummary(truncated), "Truncated header");
        // Damage one payload. Its healthy summary remains visible, but the
        // player cannot open it; other recordings remain readable.
        try (var conn = DriverManager.getConnection("jdbc:sqlite:" + file);
             var update = conn.prepareStatement("UPDATE match_reviews SET payload = ? WHERE id = ?")) {
            update.setBytes(1, new byte[]{1, 2, 3});
            update.setString(2, one.summary().id().toString());
            update.executeUpdate();
        }
        rejects(IOException.class, () -> store.load(one.summary().id()), "Corrupt body detected via checksum");
        rejects(IOException.class, () -> store.save(one), "A corrupt existing recording cannot be silently accepted");
        check(store.load(two.summary().id()).isPresent(), "One corrupt payload preserves another");
        try (var conn = DriverManager.getConnection("jdbc:sqlite:" + file);
             var update = conn.prepareStatement("UPDATE match_reviews SET summary = ? WHERE id = ?")) {
            update.setBytes(1, new byte[]{0});
            update.setString(2, one.summary().id().toString());
            update.executeUpdate();
        }
        var healthy = store.list();
        check(healthy.matches().size() == 1 && healthy.unreadable() == 1, "Invalid summary isolated");
        check(store.delete(one.summary().id()), "Delete a specific recording");
        check(!store.delete(one.summary().id()), "Delete is idempotent");
        check(store.load(two.summary().id()).isPresent(), "Delete does not touch other recording");
        check(store.list().matches().size() == 1 && store.list().unreadable() == 0, "Catalog after delete");
    }

    /**
     * Run the checks without requiring the JavaFX toolkit or JUnit. This
     * is also handy on machines that only have the packaged dependencies.
     */
    public static void main(String[] args) throws Exception {
        recordingsAcrossBoards();
        decisionPractice();
        viewOnlyPosition();
        questionPayloadAndHumanProfiles();
        surpriseDecision();
        timelineAndAnalytics();
        resumedAndCsv();
        rejectsBadFrames();
        Path directory = Files.createTempDirectory(Path.of("."), "match-review-check-");
        Path file = directory.resolve("reviews.db").toAbsolutePath();
        try {
            repository(file);
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(directory);
        }
        System.out.println("All replay, strategy practice, analytics and persistence checks passed.");
    }
}
