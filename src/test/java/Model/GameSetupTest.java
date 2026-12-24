
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerEntry;

/**
 * Unit tests for game setup validation.
 *
 * Verifies valid player configurations and rejects
 * invalid names, colors, and player counts.
 *
 * SRS Requirements: FR-1.2, FR-1.4, FR-1.5
 * Iteration: 1
 */
public class GameSetupTest {

    private final GameSetup setup = new GameSetup();

    /**
     * Verifies that two players with unique names
     * and colors are accepted.
     */
    @Test
    void validTwoPlayers() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry("Dania", PlayerColor.RED),
            new PlayerEntry("Marwa", PlayerColor.BLUE)
        );

        assertEquals(2, setup.validate(players).size());
    }

    /**
     * Verifies that four players are accepted.
     */
    @Test
    void validFourPlayers() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry("Dania", PlayerColor.RED),
            new PlayerEntry("Marwa", PlayerColor.BLUE),
            new PlayerEntry("Nay", PlayerColor.GREEN),
            new PlayerEntry("Yara", PlayerColor.YELLOW)
        );

        assertEquals(4, setup.validate(players).size());
    }

    /**
     * Rejects fewer than two players.
     */
    @Test
    void rejectsOnePlayer() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry("Dania", PlayerColor.RED)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> setup.validate(players)
        );
    }

    /**
     * Rejects empty player names.
     */
    @Test
    void rejectsEmptyName() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry("", PlayerColor.RED),
            new PlayerEntry("Marwa", PlayerColor.BLUE)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> setup.validate(players)
        );
    }

    /**
     * Rejects duplicate names regardless of case
     * or extra spaces.
     */
    @Test
    void rejectsDuplicateNames() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry("Dania", PlayerColor.RED),
            new PlayerEntry(" dania ", PlayerColor.BLUE)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> setup.validate(players)
        );
    }

    /**
     * Rejects two players choosing the same color.
     */
    @Test
    void rejectsDuplicateColors() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry("Dania", PlayerColor.RED),
            new PlayerEntry("Marwa", PlayerColor.RED)
        );

        assertThrows(
            IllegalArgumentException.class,
            () -> setup.validate(players)
        );
    }

    /**
     * Verifies that valid names are trimmed.
     */
    @Test
    void trimsPlayerNames() {
        List<PlayerEntry> players = List.of(
            new PlayerEntry(" Dania ", PlayerColor.RED),
            new PlayerEntry("Marwa", PlayerColor.BLUE)
        );

        List<PlayerEntry> result = setup.validate(players);

        assertEquals("Dania", result.get(0).name());
    }
    @Test
    void avatarsAreOptionalAndDefaultsAreAvailable() {
        for (PlayerColor color : PlayerColor.values()) {
            assertNotNull(new PlayerEntry("Player", color).avatar());
            assertEquals(PlayerAvatar.defaultFor(color), new PlayerEntry("Player", color, null).avatar());
        }
        assertEquals(8, PlayerAvatar.values().length);
    }

    @Test
    void validationPreservesChosenAvatarAndAllowsSameAnimal() {
        List<PlayerEntry> result = setup.validate(List.of(
                new PlayerEntry(" Dania ", PlayerColor.RED, PlayerAvatar.FOX),
                new PlayerEntry("Marwa", PlayerColor.BLUE, PlayerAvatar.FOX)));
        assertEquals("Dania", result.get(0).name());
        assertEquals(PlayerAvatar.FOX, result.get(0).avatar());
        assertEquals(PlayerAvatar.FOX, result.get(1).avatar());
    }
    @Test
    void avatarDoesNotChangePlayerIdentityOrTurnEligibility() {
        PlayerEntry player = new PlayerEntry("Dania", PlayerColor.RED, PlayerAvatar.FOX);
        PlayerEntry original = new PlayerEntry("Dania", PlayerColor.RED);
        assertEquals(original, player);
        assertEquals(original.hashCode(), player.hashCode());
        GameState state = new GameState(List.of(player, new PlayerEntry("Marwa", PlayerColor.BLUE)),
                new java.util.Random(1));
        assertEquals(4, state.getPieces(original).size());
        assertEquals(PlayerAvatar.FOX, state.getPlayers().get(0).avatar());
    }
    @Test
    void avatarsReachFinalResultsAtEveryDifficultyWithoutChangingHistory() {
        PlayerEntry first = new PlayerEntry("Dania", PlayerColor.RED, PlayerAvatar.FOX);
        PlayerEntry second = new PlayerEntry("Marwa", PlayerColor.BLUE, PlayerAvatar.PANDA);
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState game = GameState.forDifficulty(List.of(first, second), new java.util.Random(1), difficulty);
            int finish = game.getFinishSteps(first.color());
            List<Piece> pieces = game.getPieces(first);
            for (int i = 0; i < 3; i++) {
                pieces.get(i).moveTo(finish, Piece.State.FINISHED);
            }
            pieces.get(3).moveTo(finish - 1, Piece.State.HOME_PATH);
            game.sendToFinish(pieces.get(3));
            GameResult result = game.getResult().orElseThrow();
            assertEquals(PlayerAvatar.FOX, result.ranking().get(0).avatar());
            assertEquals(PlayerAvatar.PANDA, result.ranking().get(1).avatar());
            assertEquals(List.of("Dania", "Marwa"),
                    GameHistoryRecord.fromResult(1, result, java.time.ZoneId.of("UTC")).ranking());
        }
    }
}
