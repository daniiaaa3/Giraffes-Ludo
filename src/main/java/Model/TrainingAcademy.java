package Model;

import java.util.*;
import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.Piece.State;
import Model.TurnRollRules.Outcome;

/**
 * Isolated, scripted practice scenarios. Each load creates a fresh GameState,
 * without a GameplayController, repository, history listener or achievements.
 * Answers predict the outcome; the real domain rules then demonstrate it.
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

    public record Token(PlayerColor color, int id, State state, int progress, BoardCell cell) {}
    public record Challenge(String prompt, String dice, List<String> options) {
        public Challenge { options = List.copyOf(options); }
    }
    public record Result(boolean correct, String explanation) {}

    private static final PlayerEntry RED = new PlayerEntry("Red", PlayerColor.RED);
    private static final PlayerEntry BLUE = new PlayerEntry("Blue", PlayerColor.BLUE);
    private final EnumMap<Lesson, Boolean> completed = new EnumMap<>(Lesson.class);
    private Lesson lesson;
    private GameState game;
    private Challenge challenge;
    private int correctAnswer;
    private Result result;
    private int target;
    private int surpriseProgress;
    private BoardCell practiceEffectCell;

    public TrainingAcademy() { load(Lesson.RELEASE); }
    public Lesson lesson() { return lesson; }
    public Challenge challenge() { return challenge; }
    public Optional<Result> result() { return Optional.ofNullable(result); }
    public GameBoardTopology board() { return game.getBoardTopology(); }
    public String activePlayer() { return game.isGameOver() ? "Match completed" : game.getActivePlayer().name(); }
    public int completedCount() { return completed.size(); }
    public int correctCount() { return (int) completed.values().stream().filter(Boolean::booleanValue).count(); }
    public boolean isCompleted(Lesson value) { return completed.containsKey(value); }
    public boolean isMastered(Lesson value) { return Boolean.TRUE.equals(completed.get(value)); }
    public List<Token> tokens() {
        List<Token> list = new ArrayList<>();
        for (PlayerEntry p : game.getPlayers()) {
            for (Piece piece : game.getPieces(p)) {
                list.add(new Token(piece.getColor(), piece.getId(), piece.getState(),
                    piece.getProgress(), game.getBoardCell(piece).orElse(null)));
            }
        }
        return List.copyOf(list);
    }
    public Optional<BoardCell> practiceEffectCell() { return Optional.ofNullable(practiceEffectCell); }
    public boolean isProtected(BoardCell cell) { return game.isProtectedSquare(cell); }
    public void resetProgress() { completed.clear(); load(Lesson.RELEASE); }
    public void retry() { load(lesson); }

    public void load(Lesson value) {
        lesson = Objects.requireNonNull(value);
        result = null;
        GameDifficulty difficulty = switch (lesson) {
            case BOOST, ZERO_BOOST, BOOST_RELEASE, HOME_DICE, EASY_QUESTION, QUESTION, SURPRISE_FINISH, SURPRISE_OPPONENT,
                 SURPRISE_CASTLE, SURPRISE_BACK, SURPRISE_SKIP, SURPRISE_ULTRA -> GameDifficulty.MEDIUM;
            case ULTRA, HARD_QUESTION -> GameDifficulty.HARD;
            default -> GameDifficulty.EASY;
        };
        // Only the starting seat is fixed; special squares remain genuinely generated by the board.
        game = GameState.forDifficulty(List.of(RED, BLUE), new Random(0) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
        target = 0; surpriseProgress = 0; practiceEffectCell = null;
        // Some generated outer-track squares are not on Red’s route. Regenerate
        // the isolated board until a useful matching square is available.
        for (int attempt = 0; attempt < 40 && specialCandidates().isEmpty(); attempt++) {
            game = GameState.forDifficulty(List.of(RED, BLUE), new Random(0) {
                @Override public int nextInt(int bound) { return 0; }
            }, difficulty);
        }
        switch (lesson) {
            case RELEASE -> set("All your pieces are in the red castle. A 6 appears. What can you do?",
                    "Steps 6", 0, "Release a piece onto Start", "Move a castle piece six squares");
            case MOVE -> {
                place(red(0), 2);
                set("Red 1 is already on the shared track. How far can it move?",
                    "Steps 3", 1, "Move one square", "Move three squares");
            }
            case CAPTURE -> {
                target = captureTarget();
                place(red(0), target - 3); opponentAt(0, target);
                set("Red 1 is three steps from a single blue piece on a normal, unprotected square. What happens on landing?",
                    "Steps 3", 1, "Both pieces stay on the square", "Blue 1 returns to its castle");
            }
            case SAFE -> {
                // Find an actual protected shared cell accessible to both players.
                target = sharedTarget(true);
                place(red(0), target - 3); opponentAt(0, target);
                set("Blue 1 stands on a protected square. Red 1 rolls exactly enough to land there. What happens?",
                    "Steps 3", 0, "Both pieces remain on the square", "Blue 1 is captured");
            }
            case BACKWARD_CAPTURE -> {
                target = captureTarget();
                place(red(0), target + 3); opponentAt(0, target);
                set("Red 1 receives a backward-three effect. A single blue piece occupies its unprotected destination. Does backward movement capture?",
                    "Effect −3", 1, "No, captures only work forward", "Yes, Blue 1 returns to its castle");
            }
            case FORM_BLOCK -> {
                place(red(0), 2); place(red(1), 5);
                set("Red 1 lands on Red 2. What does this create?",
                    "Steps 3", 1, "A capture", "A double block");
            }
            case STOP_BLOCK -> {
                place(red(0), 2); opponentAt(0, 5); opponentAt(1, 5);
                set("Two blue pieces block the route three spaces ahead. Red 1 is the only piece that can move. Where may it stop?",
                    "Steps 5", 1, "Cross the block and move five", "Stop one square before the block", "Capture both blue pieces");
            }
            case ALTERNATIVE -> {
                place(red(0), 2); place(red(1), 10); opponentAt(0, 5); opponentAt(1, 5);
                set("Red 1 is blocked, but Red 2 has a clear route. Which piece must you choose?",
                    "Steps 5", 1, "Red 1 — partial move", "Red 2 — full move");
            }
            case IMMEDIATE -> {
                place(red(0), 4); opponentAt(0, 5); opponentAt(1, 5);
                set("A blue double block is immediately in front of Red 1. No other red piece can move. What happens?",
                    "Steps 3", 1, "Jump over the double block", "No legal move; pass the turn");
            }
            case BREAK_BLOCK -> {
                place(red(0), 4); place(red(1), 4);
                set("Red 1 and Red 2 form your own double block. Your other pieces are in the castle. What must you do?",
                    "Steps 3", 0, "Move one red piece, breaking the block", "Pass to keep the block");
            }
            case BLOCK_START -> {
                opponentAt(0, 0); opponentAt(1, 0);
                set("A blue double block occupies Red's starting square. All red pieces are in the castle. What does a 6 allow?",
                    "Steps 6", 1, "Release and capture the block", "No release; roll again because of the 6");
            }
            case BACKWARD_BLOCK -> {
                place(red(0), 8); opponentAt(0, 6); opponentAt(1, 6);
                set("A backward-three effect pushes Red 1 toward a blue double block two squares behind it. Where does it stop?",
                    "Effect −3", 0, "One square before the block", "On or beyond the double block");
            }
            case SIX_STREAK -> {
                place(red(0), 0);
                // Complete the first two sixes with the real turn engine.
                rollMove(6, 0, 0); rollMove(6, 0, 0);
                set("Red already rolled two consecutive sixes and moved both times. A third 6 appears. What comes next?",
                    "6  →  6  →  6", 1, "Move another six", "Cancel this roll and pass to Blue");
            }
            case BOOST -> {
                place(red(0), 2);
                set("Medium uses Steps × (Boost − 1) for shared-track movement. What distance will Red 1 travel?",
                    "Steps 4   •   Boost 3", 1, "12 squares", "8 squares", "4 squares");
            }
            case ZERO_BOOST -> {
                place(red(0), 2);
                set("Red 1 is on the shared track. With Boost equal to 1, what is the track movement?",
                    "Steps 5   •   Boost 1", 0, "0 squares; no track move", "5 squares");
            }
            case BOOST_RELEASE -> set("Medium: all Red pieces are in the castle. Track multiplication would give zero. Can Red still release a piece?",
                    "Steps 6   •   Boost 1", 0, "Yes, the Steps 6 allows release", "No, the product is zero");
            case ULTRA -> {
                place(red(0), 2);
                set("Hard uses Steps × (UltraBoost − 1). Predict the movement from these dice.",
                    "Steps 3   •   UltraBoost 5", 2, "15 squares", "8 squares", "12 squares");
            }
            case HOME_DICE -> {
                place(red(0), game.getFinishSteps(PlayerColor.RED) - 4);
                set("Red 1 is already on its home path, four squares from the finish. How far will it move?",
                    "Steps 2   •   Boost 3", 0, "2 squares; Boost is ignored", "4 squares; reach the finish");
            }
            case EXACT -> {
                place(red(0), game.getFinishSteps(PlayerColor.RED) - 2);
                set("Red 1 needs exactly two steps to finish. A 3 is rolled, then the next red turn rolls a 2. What happens?",
                    "Steps 3, then 2", 1, "A 3 finishes the piece immediately", "3 cannot move it; 2 finishes it");
            }
            case RANKING -> {
                for (int i = 1; i < 4; i++) place(red(i), game.getFinishSteps(PlayerColor.RED));
                place(red(0), game.getFinishSteps(PlayerColor.RED) - 1);
                set("Three red pieces have finished; the last is one square away. This is a two-player game. What happens after the final piece reaches home?",
                    "Steps 1", 1, "The game waits for Blue to finish every piece", "Red ranks first, Blue second; the game ends");
            }
            case EASY_QUESTION -> {
                place(red(0), questionPosition(GameDifficulty.EASY));
                set("Red answers an Easy-level question correctly. How many bonus steps does the question award?",
                    "Easy question", 1, "Three forward", "One forward", "Two backward");
            }
            case QUESTION -> {
                place(red(0), questionPosition(GameDifficulty.MEDIUM));
                set("Medium question: In MVC, which component displays the user interface? Correct answers move +2; wrong answers move −2.",
                    "Question ±2", 0, "View", "Model", "Database");
            }
            case HARD_QUESTION -> {
                place(red(0), questionPosition(GameDifficulty.HARD));
                set("Red answers a Hard-level question incorrectly. What is the normal movement penalty?",
                    "Hard question", 1, "Back one step", "Back three steps", "Forward three steps");
            }
            case SURPRISE_FINISH, SURPRISE_OPPONENT, SURPRISE_CASTLE, SURPRISE_BACK, SURPRISE_SKIP, SURPRISE_ULTRA -> {
                surpriseProgress = surprisePosition();
                place(red(0), surpriseProgress);
                switch (lesson) {
                    case SURPRISE_FINISH -> set("A 10% surprise effect sends Red 1 directly to the finish. Is an exact roll needed?",
                            "Surprise · 10%", 1, "Yes, wait for an exact roll", "No, finish immediately");
                    case SURPRISE_OPPONENT -> {
                        place(blue(0), 9);
                        set("A 10% surprise lets Red choose an opponent to move backward by half the Steps result, rounded up. Blue 1 is selected. How far?",
                                "Surprise · 10%   •   Steps 5", 0, "3 squares backward", "2 squares backward", "5 squares backward");
                    }
                    case SURPRISE_CASTLE -> set("The 10% return-to-castle surprise is revealed. What happens to Red 1?",
                            "Surprise · 10%", 1, "Stay safely on the surprise square", "Return to the red castle");
                    case SURPRISE_BACK -> set("The 30% backward surprise is revealed. There are no double blocks on the route. What is the penalty?",
                            "Surprise · 30%", 0, "Move back up to 3 squares", "Move forward 3 squares");
                    case SURPRISE_SKIP -> set("The 30% skip-next-turn surprise is revealed. When it would be Red's next turn, what happens?",
                            "Surprise · 30%", 1, "Red rolls normally", "Red misses that turn");
                    case SURPRISE_ULTRA -> set("The 10% UltraBoost surprise grants an immediate extra roll, even in Medium. What is the shared-track distance?",
                            "Steps 2   •   UltraBoost 4", 0, "6 squares", "8 squares", "2 squares");
                    default -> throw new IllegalStateException();
                }
            }
        }
    }

    /** Demonstrates the actual outcome, regardless of prediction; the MVC answer changes its effect. */
    public Result answer(int choice) {
        if (result != null) throw new IllegalStateException("Retry or select another lesson first.");
        if (choice < 0 || choice >= challenge.options().size()) throw new IllegalArgumentException("Invalid option.");
        boolean correct = choice == correctAnswer;
        String explanation;
        SurpriseEventHandler surprise = new SurpriseEventHandler(game);
        switch (lesson) {
            case RELEASE -> { rollMove(6, 0, 0); explanation = "A Steps 6 releases Red 1 onto Start and grants another roll. It does not move six spaces out of the castle."; }
            case MOVE -> { rollMove(3, 0, 0); explanation = "Red 1 advances three track squares and the turn passes."; }
            case CAPTURE -> { rollMove(3, 0, 0); explanation = "Red 1 lands on the single opponent. Blue 1 is returned to its castle. Capture alone does not grant a bonus roll."; }
            case SAFE -> { rollMove(3, 0, 0); explanation = "A protected square allows opposing pieces to coexist. Blue 1 remains on the board."; }
            case BACKWARD_CAPTURE -> { game.moveBackward(red(0), 3); explanation = "Captures are evaluated on landing during backward movement too. The unprotected blue piece returns to its castle."; }
            case FORM_BLOCK -> { rollMove(3, 0, 0); explanation = "Two pieces of the same color on one square form a double block. Opponents cannot cross or land on it."; }
            case STOP_BLOCK -> { rollMove(5, 0, 0); explanation = "Red 1 moves only two squares and stops just before the block. Three unused steps are lost."; }
            case ALTERNATIVE -> { rollMove(5, 0, 1); explanation = "Red 2 must move the full five squares. A full legal move takes priority over stopping early at a block."; }
            case IMMEDIATE -> { requireOutcome(game.recordRoll(RED, 3), Outcome.TURN_PASSED); explanation = "Red cannot move even one square, no other piece is legal, and the turn passes."; }
            case BREAK_BLOCK -> { rollMove(3, 0, 0); explanation = "Move one member of your own block when there is no alternative legal move. Red 2 stays behind; the block is gone."; }
            case BLOCK_START -> { requireOutcome(game.recordRoll(RED, 6), Outcome.BONUS_ROLL); explanation = "An enemy block prevents release despite the 6. The ordinary bonus roll is still earned."; }
            case BACKWARD_BLOCK -> { game.moveBackward(red(0), 3); explanation = "Double blocks work in both directions. Red 1 moves back just one square and cannot cross the block."; }
            case SIX_STREAK -> { requireOutcome(game.recordRoll(RED, 6), Outcome.THIRD_SIX_FORFEIT); explanation = "The third consecutive six is cancelled and Blue becomes active. The first two moves are not undone."; }
            case BOOST -> { rollMove(4, 3, 0); explanation = "4 × (3 − 1) = 8 track squares."; }
            case ZERO_BOOST -> { requireOutcome(game.recordAdvancedRoll(RED, 5, 1), Outcome.TURN_PASSED); explanation = "5 × (1 − 1) = 0. There is no legal track move here, so the turn passes."; }
            case BOOST_RELEASE -> { rollMove(6, 1, 0); explanation = "The ordinary Steps 6 controls castle release even when the Boost product is zero. Red 1 enters Start and Red gets another roll."; }
            case ULTRA -> { rollMove(3, 5, 0); explanation = "3 × (5 − 1) = 12 track squares."; }
            case HOME_DICE -> { rollMove(2, 3, 0); explanation = "A piece already on the home path uses only the Steps die, so Red 1 moves two squares."; }
            case EXACT -> {
                requireOutcome(game.recordRoll(RED, 3), Outcome.TURN_PASSED);
                requireOutcome(game.recordRoll(BLUE, 1), Outcome.TURN_PASSED);
                rollMove(2, 0, 0);
                explanation = "An overshoot is illegal. The first roll cannot move Red 1; the exact 2 on the next red turn reaches home.";
            }
            case RANKING -> {
                rollMove(1, 0, 0);
                if (!game.isGameOver() || !game.getRanking().equals(List.of(RED, BLUE)))
                    throw new IllegalStateException("Expected Red first and Blue second.");
                explanation = "Red has completed all four pieces. In a two-player match, the remaining player receives second place and the match ends.";
            }
            case EASY_QUESTION -> { game.applyQuestionEffect(red(0), QuestionEffect.calculateSteps(QuestionDifficulty.EASY, true)); explanation = "A correct Easy answer moves the piece one square forward."; }
            case QUESTION -> {
                int steps = QuestionEffect.calculateSteps(QuestionDifficulty.MEDIUM, correct);
                game.applyQuestionEffect(red(0), steps);
                explanation = (correct ? "View is correct. Red 1 advances two squares." : "View displays the UI. The wrong answer moves Red 1 back up to two squares.");
            }
            case HARD_QUESTION -> { game.applyQuestionEffect(red(0), QuestionEffect.calculateSteps(QuestionDifficulty.HARD, false)); explanation = "A wrong Hard answer applies −3; backward movement cannot go before the piece's own start."; }
            case SURPRISE_FINISH -> { surprise.applyDirectToFinish(red(0)); explanation = "The surprise sends Red 1 straight to its final home square, without an exact roll."; }
            case SURPRISE_OPPONENT -> { surprise.applyOpponentBackward(RED, blue(0), 5); explanation = "Half of 5 rounds up to 3. The chosen eligible blue piece walks backward three squares."; }
            case SURPRISE_CASTLE -> { surprise.applyReturnToCastle(red(0)); explanation = "The affected piece returns to its castle and must roll a 6 to leave again."; }
            case SURPRISE_BACK -> { surprise.applyBackwardThree(red(0)); explanation = "The piece moves backward three squares unless it reaches its own start or a double block first."; }
            case SURPRISE_SKIP -> {
                surprise.applySkipNextTurn(RED);
                requireOutcome(game.recordAdvancedRoll(RED, 1, 1), Outcome.TURN_PASSED);
                requireOutcome(game.recordAdvancedRoll(BLUE, 1, 1), Outcome.TURN_PASSED);
                if (!game.getActivePlayer().equals(BLUE)) throw new IllegalStateException("Expected Red to be skipped.");
                explanation = "Red's current turn ends; when Blue finishes, Red's scheduled turn is skipped and Blue remains active.";
            }
            case SURPRISE_ULTRA -> {
                requireOutcome(surprise.applyUltraBoostBonusTurn(RED, 2, 4), Outcome.MOVE_REQUIRED);
                game.movePiece(RED, red(0));
                explanation = "The immediate surprise roll uses UltraBoost, even on Medium: 2 × (4 − 1) = 6 squares.";
            }
            default -> throw new IllegalStateException();
        }
        result = new Result(correct, explanation);
        // A retry can improve mastery but never erases a previously correct answer.
        completed.merge(lesson, correct, (oldValue, newValue) -> oldValue || newValue);
        return result;
    }

    private void set(String prompt, String dice, int correct, String... options) {
        challenge = new Challenge(prompt, dice, List.of(options)); correctAnswer = correct;
    }
    private Piece red(int id) { return game.getPieces(RED).get(id); }
    private Piece blue(int id) { return game.getPieces(BLUE).get(id); }
    private void place(Piece piece, int progress) {
        State state = progress == game.getFinishSteps(piece.getColor()) ? State.FINISHED :
                progress > game.getEntrySteps(piece.getColor()) ? State.HOME_PATH : State.TRACK;
        piece.moveTo(progress, state);
    }
    private void opponentAt(int id, int redProgress) {
        BoardCell cell = game.getBoardCellAt(PlayerColor.RED, redProgress).orElseThrow();
        int blueProgress = game.getBoardTopology().getPlayerPath(PlayerColor.BLUE).indexOf(cell);
        if (blueProgress < 0 || blueProgress > game.getEntrySteps(PlayerColor.BLUE))
            throw new IllegalStateException("Fixture cell must be shared.");
        place(blue(id), blueProgress);
    }
    private int captureTarget() { return sharedTarget(false); }
    private int sharedTarget(boolean protection) {
        for (int i = 3; i <= game.getEntrySteps(PlayerColor.RED); i++) {
            BoardCell c = game.getBoardCellAt(PlayerColor.RED, i).orElseThrow();
            int blueProgress = game.getBoardTopology().getPlayerPath(PlayerColor.BLUE).indexOf(c);
            if (blueProgress >= 0 && blueProgress <= game.getEntrySteps(PlayerColor.BLUE)
                    && game.isProtectedSquare(c) == protection) return i;
        }
        throw new IllegalStateException("No suitable shared square.");
    }
    private int questionPosition(GameDifficulty level) {
        // Choose a matching actual question square, preferably enough room for the effect.
        return specialPosition(game.getBoardTopology().getQuestionSquares().entrySet().stream()
                .filter(e -> e.getValue() == level).map(Map.Entry::getKey).toList(), 3);
    }
    private int surprisePosition() {
        return specialPosition(game.getBoardTopology().getSurpriseSquares(), 6);
    }
    private List<BoardCell> specialCandidates() {
        Collection<BoardCell> cells;
        int margin;
        if (lesson == Lesson.EASY_QUESTION || lesson == Lesson.QUESTION || lesson == Lesson.HARD_QUESTION) {
            GameDifficulty level = lesson == Lesson.EASY_QUESTION ? GameDifficulty.EASY :
                    lesson == Lesson.QUESTION ? GameDifficulty.MEDIUM : GameDifficulty.HARD;
            cells = board().getQuestionSquares().entrySet().stream().filter(e -> e.getValue() == level)
                    .map(Map.Entry::getKey).toList();
            margin = 3;
        } else if (lesson.group().equals("Surprises")) {
            cells = board().getSurpriseSquares(); margin = 6;
        } else return List.of(new BoardCell(0, 0));
        List<BoardCell> route = board().getPlayerPath(PlayerColor.RED);
        int entry = game.getEntrySteps(PlayerColor.RED);
        return cells.stream().filter(c -> route.indexOf(c) >= margin && route.indexOf(c) <= entry - margin).toList();
    }
    private int specialPosition(Collection<BoardCell> cells, int margin) {
        List<BoardCell> route = game.getBoardTopology().getPlayerPath(PlayerColor.RED);
        int entry = game.getEntrySteps(PlayerColor.RED);
        int chosen = cells.stream().mapToInt(route::indexOf)
                .filter(i -> i >= margin && i <= entry - margin).min().orElse(-1);
        // Bounded regeneration fallback: an explicit practice-only effect trigger.
        if (chosen < 0) { chosen = 10; practiceEffectCell = route.get(chosen); }
        return chosen;
    }
    private void rollMove(int steps, int special, int id) {
        Outcome outcome = special == 0 ? game.recordRoll(RED, steps) : game.recordAdvancedRoll(RED, steps, special);
        requireOutcome(outcome, Outcome.MOVE_REQUIRED);
        game.movePiece(RED, red(id));
    }
    private static void requireOutcome(Outcome actual, Outcome expected) {
        if (actual != expected) throw new IllegalStateException("Expected " + expected + ", got " + actual);
    }
}
