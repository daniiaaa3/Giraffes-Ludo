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
            List.of(GameDifficulty.EASY, GameDifficulty.MEDIUM,
                    GameDifficulty.HARD),
            GameDifficulty.EASY) {
        @Override
        public Challenge create(PlayerEntry challenger) {
            return new CaptureChallenge(challenger);
        }
    },

    QUIZ_MASTER("Quiz Master Challenge",
            "Answer " + QuizMasterChallenge.DEFAULT_GOAL
                    + " questions correctly during the game.",
            // Easy boards have no question squares, so no questions.
            List.of(GameDifficulty.MEDIUM, GameDifficulty.HARD),
            GameDifficulty.MEDIUM) {
        @Override
        public Challenge create(PlayerEntry challenger) {
            return new QuizMasterChallenge(challenger);
        }
    };

    /** Name of the opponent in a challenge match. */
    public static final String RIVAL_NAME = "Rival";

    private final String title;
    private final String description;
    private final List<GameDifficulty> difficulties;
    private final GameDifficulty defaultDifficulty;

    ChallengeType(String title, String description,
            List<GameDifficulty> difficulties,
            GameDifficulty defaultDifficulty) {
        this.title = title;
        this.description = description;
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
    public abstract Challenge create(PlayerEntry challenger);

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
