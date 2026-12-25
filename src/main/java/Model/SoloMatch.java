package Model;

import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/** Explicit solo identity. A multiplayer nickname "Gigi" is NOT a computer. */
public record SoloMatch(UUID id, PlayerEntry human, PlayerEntry opponent,
                        GameDifficulty board, SoloDifficulty skill) {
    public static final String OPPONENT_NAME = "Gigi";

    public SoloMatch {
        Objects.requireNonNull(id);
        Objects.requireNonNull(board);
        Objects.requireNonNull(skill);
        List<PlayerEntry> players = new GameSetup().validate(List.of(human, opponent));
        human = players.get(0);
        opponent = players.get(1);
        if (!OPPONENT_NAME.equals(opponent.name()) || opponent.avatar() != PlayerAvatar.GIRAFFE) {
            throw new IllegalArgumentException("Solo matches require the Gigi opponent.");
        }
    }

    public static SoloMatch create(String name, PlayerColor color, PlayerAvatar avatar,
                                   GameDifficulty board, SoloDifficulty skill) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Enter your nickname.");
        if (OPPONENT_NAME.equalsIgnoreCase(name.trim())) {
            throw new IllegalArgumentException("Choose a nickname other than Gigi for a solo match.");
        }
        Objects.requireNonNull(color, "Choose your piece colour.");
        PlayerColor opposite = switch (color) {
            case RED -> PlayerColor.BLUE;
            case BLUE -> PlayerColor.RED;
            case GREEN -> PlayerColor.YELLOW;
            case YELLOW -> PlayerColor.GREEN;
        };
        return new SoloMatch(UUID.randomUUID(), new PlayerEntry(name.trim(), color, avatar),
                new PlayerEntry(OPPONENT_NAME, opposite, PlayerAvatar.GIRAFFE), board, skill);
    }

    public List<PlayerEntry> players() { return List.of(human, opponent); }
    public boolean isOpponent(PlayerEntry player) { return opponent.equals(player); }

    public GameState newGame(Random random, TurnTimerOption timer) {
        GameState state = GameState.forDifficulty(players(), Objects.requireNonNull(random), board);
        state.setTurnTimer(Objects.requireNonNull(timer), 0);
        return state;
    }

    public void validateSnapshot(GameSnapshot snapshot) {
        Objects.requireNonNull(snapshot);
        if (snapshot.difficulty() != board || !snapshot.players().equals(players())
                || snapshot.players().get(0).avatar() != human.avatar()
                || snapshot.players().get(1).avatar() != opponent.avatar()) {
            throw new IllegalArgumentException("The checkpoint does not belong to this solo match.");
        }
    }

    public boolean humanWon(GameResult result) {
        Objects.requireNonNull(result);
        if (result.difficulty() != board || result.ranking().size() != 2
                || !result.ranking().containsAll(players())) {
            throw new IllegalArgumentException("The result does not belong to this solo match.");
        }
        return human.equals(result.ranking().get(0));
    }
}
