package Model;

import java.util.*;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.Piece.State;
import Model.TurnRollRules.Outcome;

/**
 * Scripted, guided tutorial using the original game rules and a fresh,
 * isolated GameState per lesson. No repositories or match listeners.
 */
public final class TrainingAcademy {
    public enum Lesson {
        RELEASE("Basics", "Leave the castle"),
        MOVE("Basics", "Move along the track"),
        CAPTURE("Tactics", "Capture an opponent"),
        SAFE("Tactics", "Protected square"),
        BACKWARD_CAPTURE("Tactics", "Capture while moving backward"),
        FORM_BLOCK("Double blocks", "Create a double block"),
        STOP_BLOCK("Double blocks", "Stop before a block"),
        ALTERNATIVE("Double blocks", "Choose the full move"),
        IMMEDIATE("Double blocks", "Blocked from the first step"),
        BREAK_BLOCK("Double blocks", "Break your own block"),
        BLOCK_START("Double blocks", "Blocked starting square"),
        BACKWARD_BLOCK("Double blocks", "Blocked in reverse"),
        SIX_STREAK("Dice", "Three consecutive sixes"),
        BOOST("Dice", "Boost multiplication"),
        ZERO_BOOST("Dice", "Zero movement"),
        BOOST_RELEASE("Dice", "Release despite zero Boost movement"),
        ULTRA("Dice", "UltraBoost multiplication"),
        HOME_DICE("Finish", "Home path ignores Boost"),
        EXACT("Finish", "An exact finish"),
        RANKING("Finish", "Complete all four pieces"),
        EASY_QUESTION("Questions", "Easy question reward"),
        QUESTION("Questions", "Medium question"),
        HARD_QUESTION("Questions", "Hard question penalty"),
        SURPRISE_FINISH("Surprises", "Direct to finish"),
        SURPRISE_OPPONENT("Surprises", "Move an opponent backward"),
        SURPRISE_CASTLE("Surprises", "Return to castle"),
        SURPRISE_BACK("Surprises", "Move backward three"),
        SURPRISE_SKIP("Surprises", "Skip your next turn"),
        SURPRISE_ULTRA("Surprises", "UltraBoost bonus turn");
        private final String group, title;
        Lesson(String group, String title) { this.group = group; this.title = title; }
        public String group() { return group; }
        public String title() { return title; }
        @Override public String toString() { return group + "  /  " + title; }
    }

    public enum Phase { ROLL, SELECT_PIECE, REVEAL_EFFECT, QUESTION, COMPLETE }
    private enum RollKind { NORMAL, LANDING, OPPONENT_EFFECT, ULTRA_SURPRISE }
    public record Roll(int steps, int special, String specialName) {
        public boolean hasSpecial() { return special > 0; }
    }
    private static final PlayerEntry RED = new PlayerEntry("Red", PlayerColor.RED);
    private static final PlayerEntry BLUE = new PlayerEntry("Blue", PlayerColor.BLUE);
    private final EnumSet<Lesson> completed = EnumSet.noneOf(Lesson.class);
    private GameState game;
    private Lesson lesson;
    private Phase phase;
    private Roll roll;
    private Roll lastRoll;
    private RollKind kind;
    private String introduction;
    private String guidance;
    private String feedback;
    private List<Piece> guidedPieces = List.of();
    private Piece opponentTarget;
    private int normalRolls;
    private int specialProgress;

    public TrainingAcademy() { load(Lesson.RELEASE); }
    /** Read-only use by existing board views (which require a GameState instance). */
    public GameState practiceState() { return game; }
    public Lesson lesson() { return lesson; }
    public Phase phase() { return phase; }
    public String introduction() { return introduction; }
    public String guidance() { return guidance; }
    public String feedback() { return feedback; }
    public Optional<Roll> upcomingRoll() { return phase == Phase.ROLL ? Optional.of(roll) : Optional.empty(); }
    public Optional<Roll> lastRoll() { return Optional.ofNullable(lastRoll); }
    public List<Piece> guidedPieces() { return guidedPieces; }
    public int completedCount() { return completed.size(); }
    public boolean isCompleted(Lesson l) { return completed.contains(l); }
    public String activePlayer() { return game.isGameOver() ? "Match complete" : game.getActivePlayer().name(); }
    public void restartAll() { completed.clear(); load(Lesson.RELEASE); }
    public void replay() { load(lesson); }

    public void load(Lesson value) {
        lesson = Objects.requireNonNull(value);
        normalRolls = 0; specialProgress = -1; opponentTarget = null;
        lastRoll = null; roll = null; guidedPieces = List.of(); feedback = "";
        GameDifficulty difficulty = switch (lesson) {
            case BOOST, ZERO_BOOST, BOOST_RELEASE, HOME_DICE, EASY_QUESTION, QUESTION,
                 SURPRISE_FINISH, SURPRISE_OPPONENT, SURPRISE_CASTLE, SURPRISE_BACK,
                 SURPRISE_SKIP, SURPRISE_ULTRA -> GameDifficulty.MEDIUM;
            case ULTRA, HARD_QUESTION -> GameDifficulty.HARD;
            default -> GameDifficulty.EASY;
        };
        game = fresh(difficulty);
        // Choose a real special square on Red's route, with room for the shown effect.
        // Random boards sometimes place both surprise squares off Red's usable route.
        if (isSpecialLanding()) {
            for (int attempt = 0; attempt < 128; attempt++) {
                specialProgress = locateSpecial();
                if (specialProgress >= 0) break;
                game = fresh(difficulty);
            }
            if (specialProgress < 0) throw new IllegalStateException("Could not generate a suitable practice board. Replay the lesson.");
        }
        switch (lesson) {
            case RELEASE -> start("All four red pieces begin in their castle. A Steps roll of 6 lets one leave onto the # starting square and earns another roll.", 6, 0);
            case MOVE -> { place(red(0), 2); start("On Easy, the Steps die tells you exactly how many spaces your selected piece advances.", 3, 0); }
            case CAPTURE -> {
                int target = sharedTarget(false, 3, false);
                place(red(0), target - 3); opponentAt(0, target);
                start("Land exactly on a single opponent on an unprotected square to capture it. The captured piece returns to its castle.", 3, 0);
            }
            case SAFE -> {
                int target = sharedTarget(true, 3, true);
                place(red(0), target - 3); opponentAt(0, target);
                start("A protected square prevents capture. The star marks a safe square; start squares are also protected.", 3, 0);
            }
            case BACKWARD_CAPTURE -> {
                int target = sharedTarget(false, 3, false);
                place(red(0), target + 3); opponentAt(0, target);
                introduction = "A backward effect can capture a single opponent if the landing square is unprotected.";
                effect("Apply the backward-three effect.");
            }
            case FORM_BLOCK -> {
                place(red(0), 2); place(red(1), 5);
                start("When two of your pieces occupy one square, they form a double block. Opponents cannot cross or land on it.", 3, 0);
            }
            case STOP_BLOCK -> {
                place(red(0), 2); opponentAt(0, 5); opponentAt(1, 5);
                start("The blue pair creates a double block. If no other piece can make the full move, Red stops immediately before the block and loses unused steps.", 5, 0);
            }
            case ALTERNATIVE -> {
                place(red(0), 2); place(red(1), 10); opponentAt(0, 5); opponentAt(1, 5);
                start("When a full move is available, you must use it instead of a partial move stopped by a double block.", 5, 0);
            }
            case IMMEDIATE -> {
                place(red(0), 4); opponentAt(0, 5); opponentAt(1, 5);
                start("An opponent double block immediately ahead prevents even a one-square move. If no other piece can move, the turn passes.", 3, 0);
            }
            case BREAK_BLOCK -> {
                place(red(0), 4); place(red(1), 4);
                start("You may move a member of your own double block. When no other legal piece can move, you must break your block.", 3, 0);
            }
            case BLOCK_START -> {
                opponentAt(0, 0); opponentAt(1, 0);
                start("Even a roll of 6 cannot release a piece if an opponent double block occupies your start. The 6 still earns another roll.", 6, 0);
            }
            case BACKWARD_BLOCK -> {
                place(red(0), 8); opponentAt(0, 6); opponentAt(1, 6);
                introduction = "Double blocks stop an opponent moving backward as well as forward.";
                effect("Apply the backward-three effect.");
            }
            case SIX_STREAK -> {
                place(red(0), 0);
                start("A 6 earns an extra roll. If you roll three consecutive sixes, only the third is cancelled and the turn passes. Try the entire sequence.", 6, 0);
            }
            case BOOST -> {
                place(red(0), ordinaryTrackStart(8)); start("Medium uses both dice on the shared track: Steps × (Boost − 1). Boost has values 1 through 3.", 4, 3);
            }
            case ZERO_BOOST -> { place(red(0), 2); start("A Boost of 1 multiplies shared-track movement by zero. Here Red has no other legal move.", 5, 1); }
            case BOOST_RELEASE -> start("Castle release depends on the Steps die alone. A 6 can release a piece even when Boost produces zero track movement.", 6, 1);
            case ULTRA -> { place(red(0), ordinaryTrackStart(12)); start("Hard uses Steps × (UltraBoost − 1) on the shared track. UltraBoost has values 1 through 6.", 3, 5); }
            case HOME_DICE -> {
                place(red(0), game.getFinishSteps(PlayerColor.RED) - 4);
                start("On the six-square personal home path, only the Steps die counts. Boost and UltraBoost do not multiply movement here.", 2, 3);
            }
            case EXACT -> {
                place(red(0), game.getFinishSteps(PlayerColor.RED) - 2);
                start("A piece needs an exact roll to finish. Red needs two steps. Watch what happens when Red rolls three first.", 3, 0);
            }
            case RANKING -> {
                for (int i = 1; i < 4; i++) place(red(i), game.getFinishSteps(PlayerColor.RED));
                place(red(0), game.getFinishSteps(PlayerColor.RED) - 1);
                start("Finish all four pieces. In this two-player example, completing Red's final piece also determines the match rankings.", 1, 0);
            }
            case EASY_QUESTION, QUESTION, HARD_QUESTION -> {
                place(red(0), specialProgress - 1);
                introduction = "Landing on a colored ? square triggers a question. Correct answers move forward; incorrect answers move backward by the question difficulty.";
                prepare(1, 2, RollKind.LANDING, "Roll both dice to land on the question square.");
            }
            case SURPRISE_FINISH, SURPRISE_OPPONENT, SURPRISE_CASTLE, SURPRISE_BACK, SURPRISE_SKIP, SURPRISE_ULTRA -> {
                place(red(0), specialProgress - 1);
                if (lesson == Lesson.SURPRISE_OPPONENT) place(blue(0), opponentBackwardStart());
                introduction = "Landing on a gift square triggers a surprise. It is also protected against capture. This lesson demonstrates one of the six possible events.";
                prepare(1, 2, RollKind.LANDING, "Roll both dice and land on the gift square.");
            }
        }
    }

    /** The view animates the supplied fixed roll first, then calls this method. */
    public Optional<MoveResult> rollDice() {
        require(Phase.ROLL);
        lastRoll = roll;
        if (kind == RollKind.OPPONENT_EFFECT) {
            MoveResult move = new SurpriseEventHandler(game).applyOpponentBackward(RED, opponentTarget, roll.steps());
            game.finishLanding(RED);
            complete("The selected blue piece moves backward by ceil(5 ÷ 2) = 3 squares.");
            return Optional.of(move);
        }
        Outcome outcome;
        if (kind == RollKind.ULTRA_SURPRISE) {
            outcome = new SurpriseEventHandler(game).applyUltraBoostBonusTurn(RED, roll.steps(), roll.special());
        } else {
            normalRolls++;
            PlayerEntry player = game.getActivePlayer();
            outcome = roll.hasSpecial() ? game.recordAdvancedRoll(player, roll.steps(), roll.special())
                                       : game.recordRoll(player, roll.steps());
        }
        if (outcome == Outcome.MOVE_REQUIRED) {
            List<Piece> legal = game.getSelectablePieces();
            // Highlight a deliberate demonstration move, using only pieces legal for this roll.
            // Release and breaking a block allow the learner to choose either equivalent pawn.
            if (lesson == Lesson.RELEASE || lesson == Lesson.BOOST_RELEASE || lesson == Lesson.BREAK_BLOCK) {
                guidedPieces = legal;
            } else {
                Piece example = red(lesson == Lesson.ALTERNATIVE ? 1 : 0);
                if (!legal.contains(example)) throw new IllegalStateException("Practice piece is not legal: " + lesson);
                guidedPieces = List.of(example);
            }
            phase = Phase.SELECT_PIECE;
            guidance = lesson == Lesson.ALTERNATIVE
                    ? "Only the red piece with the full move is highlighted. Click it."
                    : "Click a gold-outlined piece on the board to make the guided move.";
            feedback = rollDescription();
            return Optional.empty();
        }
        switch (lesson) {
            case ZERO_BOOST -> complete("5 × (1 − 1) = 0. No piece can move, so Blue's turn begins.");
            case IMMEDIATE -> complete("The double block stops Red immediately. There is no legal move, so the turn passes.");
            case BLOCK_START -> complete("No release is possible through a double block. Because the Steps die is 6, Red may roll again.");
            case SIX_STREAK -> {
                if (outcome != Outcome.THIRD_SIX_FORFEIT) throw new IllegalStateException("Expected third six cancellation");
                complete("The third 6 is cancelled. The two earlier moves remain, and Blue is now active.");
            }
            case EXACT -> {
                if (normalRolls == 1) {
                    feedback = "Three would overshoot the finish. Red cannot move, and the turn passes.";
                    prepare(1, 0, RollKind.NORMAL, "Roll Blue's turn. Blue has no released pieces.");
                } else if (normalRolls == 2) {
                    feedback = "Blue cannot release on 1. Red gets another turn.";
                    prepare(2, 0, RollKind.NORMAL, "Roll Red's next turn for the exact finish.");
                } else throw new IllegalStateException("Expected exact move");
            }
            case SURPRISE_SKIP -> {
                if (!game.getActivePlayer().equals(BLUE)) throw new IllegalStateException("Expected Red's turn to be skipped");
                complete("After Blue's turn ends, Red's skipped turn is consumed. Blue is active again.");
            }
            default -> throw new IllegalStateException("Unexpected practice roll outcome: " + lesson + " " + outcome);
        }
        return Optional.empty();
    }

    /** Called by the original board's click handler, or an accessible action button. */
    public Optional<MoveResult> selectPiece(Piece piece) {
        require(Phase.SELECT_PIECE);
        if (!guidedPieces.contains(piece)) throw new IllegalArgumentException("Select a highlighted practice piece.");
        guidedPieces = List.of();
        if (lesson == Lesson.SURPRISE_OPPONENT && kind == RollKind.LANDING && game.isResolvingLanding()) {
            opponentTarget = piece;
            prepare(5, 0, RollKind.OPPONENT_EFFECT, "Roll the Steps die to move the chosen blue piece backward.");
            feedback = "This effect uses half the roll, rounded up.";
            return Optional.empty();
        }
        MoveResult move;
        if (kind == RollKind.LANDING) {
            move = game.movePieceForLanding(RED, piece);
            if (isQuestion()) {
                if (QuestionSquareResolver.forPiece(game, piece).isEmpty()) throw new IllegalStateException("Expected question square");
                phase = Phase.QUESTION;
                guidance = "The question opens. Choose which answer result to demonstrate; no guessing is required.";
                feedback = "The question difficulty controls how far the piece moves.";
            } else {
                if (!SurpriseSquareResolver.isSurpriseLanding(game, move)) throw new IllegalStateException("Expected surprise square");
                effect("Open the surprise to reveal and apply its effect.");
                feedback = "Red landed on a protected gift square.";
            }
            return Optional.of(move);
        }
        game.movePiece(game.getActivePlayer(), piece);
        move = game.getLastMoveResult().orElseThrow();
        if (lesson == Lesson.SIX_STREAK && normalRolls < 3) {
            feedback = "Six number " + normalRolls + ": the move is complete and Red earns an extra roll.";
            prepare(6, 0, RollKind.NORMAL, "Roll again to continue the consecutive-six demonstration.");
        } else {
            complete(switch (lesson) {
                case RELEASE -> "The selected piece is on its # start square. A 6 also earns a bonus roll.";
                case MOVE -> "The piece advances exactly three spaces. The turn passes to Blue.";
                case CAPTURE -> "Blue is captured and returns to its castle. Capturing alone does not grant another roll.";
                case SAFE -> "Both pieces remain on the protected square. Blue is not captured.";
                case FORM_BLOCK -> "Both red pieces form a double block, preventing opponents from passing or landing there.";
                case STOP_BLOCK -> "Red advances two spaces and stops before the double block. Three unused steps are lost.";
                case ALTERNATIVE -> "The other red piece makes the full five-step move. A partial move is not allowed when a full move exists.";
                case BREAK_BLOCK -> "One red piece moves away from the other. The double block is broken.";
                case BOOST -> "4 × (3 − 1) = 8 spaces on the shared track.";
                case BOOST_RELEASE -> "The Steps die is 6, so release is legal despite zero track movement. Red earns a bonus roll.";
                case ULTRA -> "3 × (5 − 1) = 12 spaces on the shared track.";
                case HOME_DICE -> "Red moves two squares, not four. Home-path movement ignores Boost.";
                case EXACT -> "The exact roll of two reaches the finish. The earlier three could not move this piece.";
                case RANKING -> "All four red pieces have reached home. Red ranks first and Blue second. This two-player match is complete.";
                case SURPRISE_ULTRA -> "The immediate UltraBoost roll moves Red 2 × (4 − 1) = 6 shared-track spaces.";
                default -> throw new IllegalStateException("Unexpected move: " + lesson);
            });
        }
        return Optional.of(move);
    }

    /** Non-question effects are deliberately selected, not randomized, in training. */
    public Optional<MoveResult> revealEffect() {
        require(Phase.REVEAL_EFFECT);
        SurpriseEventHandler handler = new SurpriseEventHandler(game);
        MoveResult move;
        switch (lesson) {
            case BACKWARD_CAPTURE -> {
                move = game.moveBackward(red(0), 3);
                complete("Captures also happen on backward landings. Blue returns to its castle.");
            }
            case BACKWARD_BLOCK -> {
                move = game.moveBackward(red(0), 3);
                complete("Red moves backward one square and stops before the double block. The block remains intact.");
            }
            case SURPRISE_FINISH -> {
                move = handler.applyDirectToFinish(red(0)); finishLanding();
                complete("Direct to finish (10%): Red jumps directly home. No exact roll is needed.");
            }
            case SURPRISE_CASTLE -> {
                move = handler.applyReturnToCastle(red(0)); finishLanding();
                complete("Return to castle (10%): Red must roll a 6 to release this piece again.");
            }
            case SURPRISE_BACK -> {
                move = handler.applyBackwardThree(red(0)); finishLanding();
                complete("Move backward three (30%): the piece moves back up to three spaces, subject to blocks and its own start.");
            }
            case SURPRISE_OPPONENT -> {
                guidedPieces = List.copyOf(handler.getMovableOpponentPieces(RED));
                phase = Phase.SELECT_PIECE;
                guidance = "Choose the highlighted blue piece.";
                feedback = "Move opponent backward (10%): choose an eligible opponent, then roll one Steps die.";
                return Optional.empty();
            }
            case SURPRISE_SKIP -> {
                handler.applySkipNextTurn(RED); finishLanding();
                feedback = "Skip next turn (30%): Red's next turn is marked to be skipped.";
                prepare(1, 1, RollKind.NORMAL, "Roll Blue's turn to see the penalty take effect.");
                return Optional.empty();
            }
            case SURPRISE_ULTRA -> {
                feedback = "UltraBoost bonus (10%): take an immediate roll with UltraBoost, even in Medium.";
                prepare(2, 4, RollKind.ULTRA_SURPRISE, "Roll the bonus Steps and UltraBoost dice.");
                return Optional.empty();
            }
            default -> throw new IllegalStateException("Not an effect lesson.");
        }
        return Optional.of(move);
    }

    /** Explicit demonstration choices — not a prediction quiz or a scored question. */
    public MoveResult demonstrateQuestion(boolean correct) {
        require(Phase.QUESTION);
        QuestionDifficulty level = questionLevel();
        int distance = QuestionEffect.calculateSteps(level, correct);
        MoveResult move = game.applyQuestionEffect(red(0), distance);
        finishLanding();
        complete((correct ? "Correct answer: move " : "Incorrect answer: move ")
                + Math.abs(distance) + (Math.abs(distance) == 1 ? " space " : " spaces ")
                + (distance > 0 ? "forward." : "backward.")
                + " The movement follows capture and double-block rules.");
        return move;
    }

    public int questionDistance() {
        if (!isQuestion()) throw new IllegalStateException("Not a question lesson");
        return QuestionEffect.calculateSteps(questionLevel(), true);
    }
    private String rollDescription() {
        if (roll.hasSpecial()) {
            return "Rolled " + roll.steps() + " and " + roll.special()
                    + (lesson == Lesson.HOME_DICE ? " — use Steps only on the home path."
                    : lesson == Lesson.BOOST_RELEASE ? " — Steps 6 releases a castle piece."
                    : " — shared-track movement: " + (roll.steps() * (roll.special() - 1)) + " spaces.");
        }
        return "Steps rolled: " + roll.steps() + ".";
    }
    private void finishLanding() { if (game.isResolvingLanding()) game.finishLanding(RED); }
    private void complete(String message) {
        feedback = message; guidance = "Lesson complete. Replay or continue to the next lesson.";
        phase = Phase.COMPLETE; guidedPieces = List.of(); completed.add(lesson);
    }
    private void effect(String text) { phase = Phase.REVEAL_EFFECT; guidance = text; }
    private void start(String intro, int steps, int special) {
        introduction = intro; prepare(steps, special, RollKind.NORMAL, "Roll the dice to begin the demonstration.");
    }
    private void prepare(int steps, int special, RollKind rollKind, String instruction) {
        kind = rollKind; roll = new Roll(steps, special,
                special == 0 ? "" : rollKind == RollKind.ULTRA_SURPRISE || game.getDifficulty() == GameDifficulty.HARD ? "UltraBoost" : "Boost");
        phase = Phase.ROLL; guidance = instruction;
    }
    private void require(Phase expected) {
        if (phase != expected) throw new IllegalStateException("Expected " + expected + ", got " + phase);
    }
    private boolean isQuestion() { return lesson.group().equals("Questions"); }
    private boolean isSpecialLanding() { return isQuestion() || lesson.group().equals("Surprises"); }
    private QuestionDifficulty questionLevel() {
        return switch (lesson) { case EASY_QUESTION -> QuestionDifficulty.EASY; case QUESTION -> QuestionDifficulty.MEDIUM; case HARD_QUESTION -> QuestionDifficulty.HARD; default -> throw new IllegalStateException(); };
    }
    private GameState fresh(GameDifficulty difficulty) {
        return GameState.forDifficulty(List.of(RED, BLUE), new Random(0) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
    }
    private Piece red(int id) { return game.getPieces(RED).get(id); }
    private Piece blue(int id) { return game.getPieces(BLUE).get(id); }
    private void place(Piece piece, int progress) {
        State state = progress == game.getFinishSteps(piece.getColor()) ? State.FINISHED
                : progress > game.getEntrySteps(piece.getColor()) ? State.HOME_PATH : State.TRACK;
        piece.moveTo(progress, state);
    }
    private void opponentAt(int id, int redProgress) {
        BoardCell cell = game.getBoardCellAt(PlayerColor.RED, redProgress).orElseThrow();
        int blueProgress = game.getBoardTopology().getPlayerPath(PlayerColor.BLUE).indexOf(cell);
        if (blueProgress < 0 || blueProgress > game.getEntrySteps(PlayerColor.BLUE)) throw new IllegalStateException("Not a shared cell");
        place(blue(id), blueProgress);
    }
    private int sharedTarget(boolean protectedSquare, int min, boolean preferStar) {
        List<BoardCell> bluePath = game.getBoardTopology().getPlayerPath(PlayerColor.BLUE);
        int fallback = -1;
        for (int i = min; i <= game.getEntrySteps(PlayerColor.RED) - 3; i++) {
            BoardCell cell = game.getBoardCellAt(PlayerColor.RED, i).orElseThrow();
            int b = bluePath.indexOf(cell);
            if (b < 0 || b > game.getEntrySteps(PlayerColor.BLUE) || game.isProtectedSquare(cell) != protectedSquare) continue;
            if (!preferStar || game.getBoardTopology().getSafeSquares().contains(cell)) return i;
            if (fallback < 0) fallback = i;
        }
        if (fallback >= 0) return fallback;
        throw new IllegalStateException("No matching shared square");
    }
    private int ordinaryTrackStart(int distance) {
        GameBoardTopology topology = game.getBoardTopology();
        List<BoardCell> path = topology.getPlayerPath(PlayerColor.RED);
        for (int start = 2; start + distance <= topology.getEntrySteps(PlayerColor.RED); start++) {
            BoardCell dest = path.get(start + distance);
            if (!topology.getQuestionSquares().containsKey(dest) && !topology.getSurpriseSquares().contains(dest)) return start;
        }
        throw new IllegalStateException("No ordinary destination");
    }
    private boolean isEffectSquare(BoardCell cell) {
        GameBoardTopology topology = game.getBoardTopology();
        return topology.getQuestionSquares().containsKey(cell) || topology.getSurpriseSquares().contains(cell);
    }
    private int opponentBackwardStart() {
        List<BoardCell> path = game.getBoardTopology().getPlayerPath(PlayerColor.BLUE);
        BoardCell gift = game.getBoardCellAt(PlayerColor.RED, specialProgress).orElseThrow();
        for (int i = 6; i <= game.getEntrySteps(PlayerColor.BLUE); i++) {
            if (!isEffectSquare(path.get(i-3)) && !path.get(i).equals(gift)) return i;
        }
        throw new IllegalStateException("No eligible opponent destination.");
    }
    private int locateSpecial() {
        GameBoardTopology board = game.getBoardTopology();
        List<BoardCell> path = board.getPlayerPath(PlayerColor.RED);
        int entry = board.getEntrySteps(PlayerColor.RED);
        int margin = isQuestion() ? 4 : 7;
        for (int i = margin; i <= entry - margin; i++) {
            BoardCell cell = path.get(i);
            // Do not accidentally trigger a second special-square landing
            // during a focused, single-effect demonstration.
            if (lesson == Lesson.SURPRISE_ULTRA && isEffectSquare(path.get(i+6))) continue;
            if (lesson == Lesson.SURPRISE_BACK && isEffectSquare(path.get(i-3))) continue;
            if (isQuestion()) {
                int distance = QuestionEffect.calculateSteps(questionLevel(), true);
                if (isEffectSquare(path.get(i-distance)) || isEffectSquare(path.get(i+distance))) continue;
            }
            if (isQuestion() ?
                    board.getQuestionSquares().get(cell) == GameDifficulty.valueOf(questionLevel().name())
                    : board.getSurpriseSquares().contains(cell)) return i;
        }
        return -1;
    }
}
