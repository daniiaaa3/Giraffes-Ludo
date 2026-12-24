package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.Random;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Integration of two Assignment 7 bonuses: the animal avatar a player chose
 * (Learning bonus) must survive Smart Save and Resume (Marwa's bonus 1), and
 * saves written before avatars existed must still load.
 */
class AvatarSaveResumeTest {

    private static final Instant NOW = Instant.parse("2027-01-01T10:00:00Z");

    private static List<PlayerEntry> chosenAvatars() {
        return List.of(
                new PlayerEntry("Marwa", PlayerColor.RED, PlayerAvatar.PANDA),
                new PlayerEntry("Dania", PlayerColor.BLUE, PlayerAvatar.FOX),
                new PlayerEntry("Nay", PlayerColor.GREEN, PlayerAvatar.TIGER));
    }

    @Test
    void chosenAvatarsSurviveSaveAndResume() throws Exception {
        GameState game = GameState.forDifficulty(
                chosenAvatars(), new Random(7), GameDifficulty.MEDIUM);

        String text = GameSnapshotCodec.encode(game.createSnapshot(), NOW);
        GameState resumed = GameState.restore(GameSnapshotCodec.decode(text));

        List<PlayerEntry> players = resumed.getPlayers();
        assertEquals(PlayerAvatar.PANDA, players.get(0).avatar());
        assertEquals(PlayerAvatar.FOX, players.get(1).avatar());
        assertEquals(PlayerAvatar.TIGER, players.get(2).avatar());
        assertEquals("Marwa", players.get(0).name());
        assertEquals(PlayerColor.GREEN, players.get(2).color());
    }

    @Test
    void aSaveWithoutAvatarsStillLoadsWithTheDefaultAnimals() throws Exception {
        GameState game = GameState.forDifficulty(
                chosenAvatars(), new Random(7), GameDifficulty.EASY);
        String text = GameSnapshotCodec.encode(game.createSnapshot(), NOW);

        // Rewrite the save the way an older build wrote it: no avatar keys,
        // valid checksum.
        Properties p = new Properties();
        p.load(new java.io.StringReader(text));
        p.keySet().removeIf(key -> key.toString().endsWith(".avatar"));
        Method checksum = GameSnapshotCodec.class
                .getDeclaredMethod("checksum", Properties.class);
        checksum.setAccessible(true);
        p.setProperty(GameSnapshotCodec.CHECKSUM_KEY,
                (String) checksum.invoke(null, p));
        java.io.StringWriter legacy = new java.io.StringWriter();
        p.store(legacy, null);

        GameState resumed = GameState.restore(
                GameSnapshotCodec.decode(legacy.toString()));

        assertEquals(PlayerAvatar.defaultFor(PlayerColor.RED),
                resumed.getPlayers().get(0).avatar());
        assertEquals(PlayerAvatar.defaultFor(PlayerColor.BLUE),
                resumed.getPlayers().get(1).avatar());
        assertTrue(resumed.getPlayers().get(0).equals(
                new PlayerEntry("Marwa", PlayerColor.RED)),
                "avatars never affect player identity");
    }

    @Test
    void anAvatarNeverChangesWhoOwnsAPieceOrARanking() {
        PlayerEntry plain = new PlayerEntry("Marwa", PlayerColor.RED);
        PlayerEntry withAvatar =
                new PlayerEntry("Marwa", PlayerColor.RED, PlayerAvatar.LION);
        assertEquals(plain, withAvatar);
        assertEquals(plain.hashCode(), withAvatar.hashCode());
    }
}
