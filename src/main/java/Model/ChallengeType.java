package Model;

import java.util.List;
import java.util.Random;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * The challenges that can be played, and how to start each one.
 *
 * Factory for challenges and for the two-player match they are played in:
 * the challenger (Red) always goes first against a rival (Blue), using the
 * normal Ludo rules.
 *
 * Assignment 7 - Bonus 2 (Challenge Mode).
 */
public enum ChallengeType {

    CAPTURE("Capture Challenge",
            "Capture an opponent's piece within "
                    + CaptureChallenge.DEFAULT_TURN_LIMIT + " turns.",
            "Capture 1 piece", CaptureChallenge.DEFAULT_TURN_LIMIT + " turns",
            List.of("You play Red and go first against the Rival.",
                    "A turn counts when you finish it, extra rolls included.",
                    "A capture on your last allowed turn still counts.",
                    "Normal Ludo rules: you need a 6 to leave the castle."),
            ChallengeRules.ALL_DIFFICULTIES, GameDifficulty.EASY,
            (type, challenger, state) -> new CaptureChallenge(challenger)),

    QUIZ_MASTER("Quiz Master Challenge",
            "Answer " + QuizMasterChallenge.DEFAULT_GOAL
                    + " questions correctly during the game.",
            "3 correct answers", "No turn limit",
            List.of("Land on question squares to get questions from the "
                            + "question bank.",
                    "Only your answers count; wrong answers do not end it.",
                    "You fail only if the match ends first.",
                    "Needs Medium or Hard: Easy has no question squares."),
            // Easy boards have no question squares, so no questions.
            ChallengeRules.QUESTION_DIFFICULTIES, GameDifficulty.MEDIUM,
            (type, challenger, state) -> new QuizMasterChallenge(challenger)),

    DOUBLE_BLOCK("Double Block Master",
            "Form a legal Double Block with two of your pieces.",
            "Form 1 Double Block", ChallengeRules.DOUBLE_BLOCK_TURNS + " turns",
            List.of("Two of your pieces must share one track square.",
                    "Castle, home-path and finished pieces do not count.",
                    "The block is detected from the real board.",
                    "You fail if the turns run out first."),
            ChallengeRules.ALL_DIFFICULTIES, GameDifficulty.EASY,
            (type, challenger, state) -> new ObjectiveChallenge(type,
                    challenger,
                    "Put two of your pieces on the same track square within "
                            + ChallengeRules.DOUBLE_BLOCK_TURNS + " turns.",
                    "You formed a Double Block!",
                    "You ran out of turns before forming a Double Block.",
                    List.of(ChallengeObjectives.doubleBlock(
                            challenger, ChallengeRules.requireState(state))),
                    new TurnBudget(ChallengeRules.DOUBLE_BLOCK_TURNS))),

    HOME_SPRINT("Home Sprint",
            "Bring one piece onto its home path before time runs out.",
            "Reach the home path", "Turn limit by board",
            List.of("Release a piece with a 6, then run it to your home path.",
                    "A piece that reaches the finish counts too.",
                    "The turn limit depends on the board's route length.",
                    "Extra rolls from sixes do not use a turn."),
            ChallengeRules.ALL_DIFFICULTIES, GameDifficulty.EASY,
            (type, challenger, state) -> {
                int limit = ChallengeRules.homeSprintTurns(ChallengeRules.requireState(state), challenger);
                return new ObjectiveChallenge(type, challenger,
                        "Move one of your pieces onto its home path within "
                                + limit + " turns.",
                        "A piece of yours reached the home path!",
                        "You ran out of turns before reaching the home path.",
                        List.of(ChallengeObjectives.homePath(
                                challenger, state)),
                        new TurnBudget(limit));
            }),

    SAFE_ZONE("Safe Zone Mission",
            "Land two different pieces on protected squares.",
            "2 safe landings", ChallengeRules.SAFE_ZONE_TURNS + " turns",
            List.of("Land two DIFFERENT pieces on protected squares.",
                    "The same piece only counts once.",
                    "Protected squares follow the normal safe-square rules.",
                    "The board is checked to offer enough safe squares."),
            ChallengeRules.ALL_DIFFICULTIES, GameDifficulty.EASY,
            (type, challenger, state) -> {
                ChallengeRules.requireReachableSafeSquares(ChallengeRules.requireState(state), challenger);
                return new ObjectiveChallenge(type, challenger,
                        "Land two different pieces on protected squares "
                                + "within " + ChallengeRules.SAFE_ZONE_TURNS + " turns.",
                        "Two pieces are safe on protected squares!",
                        "You ran out of turns before two pieces landed "
                                + "safely.",
                        List.of(ChallengeObjectives.safeLandings(
                                challenger, state, 2)),
                        new TurnBudget(ChallengeRules.SAFE_ZONE_TURNS));
            }),

    QUIZ_STREAK("Perfect Quiz Streak",
            "Answer three questions correctly in a row.",
            "3 correct in a row", ChallengeRules.QUIZ_STREAK_TURNS + " turns",
            List.of("Three correct answers in a row from the question bank.",
                    "A wrong answer resets the streak to zero.",
                    "This differs from Quiz Master, which counts a total.",
                    "Needs Medium or Hard: Easy has no question squares."),
            ChallengeRules.QUESTION_DIFFICULTIES, GameDifficulty.MEDIUM,
            (type, challenger, state) -> new ObjectiveChallenge(type,
                    challenger,
                    "Answer three questions correctly in a row. A wrong "
                            + "answer resets your streak.",
                    "Perfect! Three correct answers in a row.",
                    "You ran out of turns before a streak of three.",
                    List.of(ChallengeObjectives.answerStreak(challenger, 3)),
                    new TurnBudget(ChallengeRules.QUIZ_STREAK_TURNS))),

    COMBO_HERO("Combo Hero",
            "Capture a piece and answer a question correctly.",
            "Capture + 1 correct answer", ChallengeRules.COMBO_TURNS + " turns",
            List.of("Capture an opponent's piece in this match.",
                    "Also answer one question correctly.",
                    "Both goals are tracked separately.",
                    "Needs Medium or Hard: Easy has no question squares."),
            ChallengeRules.QUESTION_DIFFICULTIES, GameDifficulty.MEDIUM,
            (type, challenger, state) -> new ObjectiveChallenge(type,
                    challenger,
                    "In the same match, capture an opponent's piece AND "
                            + "answer a question correctly.",
                    "Combo complete: a capture and a correct answer!",
                    "You ran out of turns before completing both goals.",
                    List.of(ChallengeObjectives.captures(challenger, 1),
                            ChallengeObjectives.correctAnswers(
                                    challenger, 1, "Correct answer")),
                    new TurnBudget(ChallengeRules.COMBO_TURNS)));

    public static final String RIVAL_NAME = "Rival";

    private final String title;
    private final String description;
    private final String shortGoal;
    private final String limitLabel;
    private final List<String> rules;
    private final Builder builder;
    private final List<GameDifficulty> difficulties;
    private final GameDifficulty defaultDifficulty;

    /** Builds the challenge for one match (Factory). */
    @FunctionalInterface
    interface Builder {
        Challenge build(ChallengeType type, PlayerEntry challenger,
                GameState state);
    }

    ChallengeType(String title, String description, String shortGoal,
            String limitLabel, List<String> rules,
            List<GameDifficulty> difficulties,
            GameDifficulty defaultDifficulty, Builder builder) {
        this.title = title;
        this.description = description;
        this.shortGoal = shortGoal;
        this.limitLabel = limitLabel;
        this.rules = rules;
        this.builder = builder;
        this.difficulties = difficulties;
        this.defaultDifficulty = defaultDifficulty;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    /** @return the difficulties on which this challenge can be won */
    public List<GameDifficulty> getDifficulties() {
        return difficulties;
    }

    public GameDifficulty getDefaultDifficulty() {
        return defaultDifficulty;
    }

    /** Creates a fresh, in-progress challenge for the challenger. */
    /** A few words naming the goal, for the challenge card. */
    public String getShortGoal() {
        return shortGoal;
    }

    /** The turn limit in a few words, for the challenge card. */
    public String getLimitLabel() {
        return limitLabel;
    }

    /** Short rule notes shown on the challenge card. */
    public List<String> getRules() {
        return rules;
    }

    public boolean isAvailableOn(GameDifficulty difficulty) {
        return difficulties.contains(difficulty);
    }

    /**
     * Creates the challenge for a match. Challenges that read the board
     * (Double Block, Home Sprint, Safe Zone) need the match's state.
     */
    public Challenge create(PlayerEntry challenger, GameState state) {
        return builder.build(this, challenger, state);
    }

    /** Creates a challenge that does not need the board. */
    public Challenge create(PlayerEntry challenger) {
        return create(challenger, null);
    }

    /** @return the two players of a challenge match: challenger, rival */
    public static List<PlayerEntry> players(String challengerName) {
        return List.of(
                new PlayerEntry(challengerName, PlayerColor.RED),
                new PlayerEntry(RIVAL_NAME, PlayerColor.BLUE));
    }

    /**
     * Creates the match for a challenge. The challenger plays first; the
     * board, dice, questions and surprises are the ordinary ones.
     *
     * @throws IllegalArgumentException if the difficulty does not suit
     *         this challenge
     */
    public GameState createMatch(
            List<PlayerEntry> players, GameDifficulty difficulty) {
        if (!difficulties.contains(difficulty)) {
            throw new IllegalArgumentException(
                    title + " cannot be played on " + difficulty + ".");
        }
        // TurnManager picks the first player with nextInt(2); 0 means the
        // first entry, which is the challenger.
        Random challengerFirst = new Random() {
            private static final long serialVersionUID = 1L;

            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
        return GameState.forDifficulty(players, challengerFirst, difficulty);
    }
}
