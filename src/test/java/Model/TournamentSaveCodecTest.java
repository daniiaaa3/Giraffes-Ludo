package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.StringReader;
import java.io.StringWriter;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Properties;
import java.util.Random;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.GameSnapshotCodec.CorruptSaveException;
import Model.GameSnapshotCodec.IncompatibleSaveException;
import Model.TournamentSession.Phase;
import org.junit.jupiter.api.Test;

class TournamentSaveCodecTest {
    private static final PlayerEntry A = new PlayerEntry("يارا = יارا", PlayerColor.RED, PlayerAvatar.FOX);
    private static final PlayerEntry B = new PlayerEntry("Nay: #1", PlayerColor.BLUE, PlayerAvatar.PANDA);
    private static final List<PlayerEntry> PLAYERS = List.of(A, B);
    private static final Instant SAVED_AT = Instant.parse("2026-12-27T10:30:00Z");

    private TournamentSession tournament(GameDifficulty level, int rounds) {
        return new TournamentSession(PLAYERS, level, rounds);
    }

    private void finish(TournamentSession s) {
        s.recordRound(s.startRound(), new GameResult(List.of(B,A), s.getDifficulty(),
                Duration.ofMinutes(8).plusSeconds(17), SAVED_AT.minusSeconds(60)));
    }

    private TournamentSave between() {
        TournamentSession s = tournament(GameDifficulty.MEDIUM, 5);
        finish(s);
        finish(s);
        return TournamentSave.captureBetweenRounds(s, TurnTimerOption.SECONDS_90, SAVED_AT);
    }

    private TournamentSave active(GameDifficulty level) {
        TournamentSession s = tournament(level, 3);
        finish(s);
        s.startRound();
        GameState game = GameState.forDifficulty(PLAYERS, new Random(7), level);
        game.setTurnTimer(TurnTimerOption.SECONDS_60, 23000);
        return TournamentSave.captureActive(s, TurnTimerOption.SECONDS_60, game, SAVED_AT);
    }

    private String changed(String text, String key, String value) throws Exception {
        Properties p = new Properties();
        p.load(new StringReader(text));
        if (value == null) p.remove(key); else p.setProperty(key, value);
        try (StringWriter writer = new StringWriter()) {
            p.store(writer, "test");
            return writer.toString();
        }
    }

    @Test void roundTripsBetweenRoundsIncludingUnicodeAndAvatars() throws Exception {
        TournamentSave original = between();
        TournamentSave restored = TournamentSaveCodec.decode(TournamentSaveCodec.encode(original));
        assertEquals(original, restored);
        assertEquals(Phase.BETWEEN_ROUNDS, restored.checkpoint().phase());
        assertEquals(5, restored.checkpoint().totalRounds());
        assertEquals(3, restored.nextRoundNumber());
        assertEquals(A.name(), restored.checkpoint().players().get(0).name());
        assertEquals(PlayerAvatar.FOX, restored.checkpoint().players().get(0).avatar());
        assertEquals(PlayerAvatar.PANDA, restored.checkpoint().players().get(1).avatar());
        assertEquals(original.restoreTournament().getStandings(), restored.restoreTournament().getStandings());
        assertTrue(restored.restoreActiveRound().isEmpty());
    }

    @Test void roundTripsActiveBoardAcrossAllDifficulties() throws Exception {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            TournamentSave original = active(difficulty);
            TournamentSave restored = TournamentSaveCodec.decode(TournamentSaveCodec.encode(original));
            assertEquals(original, restored);
            assertEquals(Phase.PLAYING, restored.checkpoint().phase());
            assertEquals(2, restored.nextRoundNumber());
            assertEquals(original.activeRoundSnapshot(), restored.activeRoundSnapshot());
            GameState board = restored.restoreActiveRound().orElseThrow();
            assertEquals(23000, board.getTurnTimerRemainingMillis());
            assertEquals(60, board.getTurnTimerSeconds());
            assertEquals(original.activeRoundSnapshot().pieces(), board.createSnapshot().pieces());
        }
    }

    @Test void savesRoundNumberRankingDurationAndTimestamp() throws Exception {
        TournamentSave original = between();
        TournamentSave restored = TournamentSaveCodec.decode(TournamentSaveCodec.encode(original));
        assertEquals(SAVED_AT, restored.savedAt());
        assertEquals(original.checkpoint().id(), restored.checkpoint().id());
        for (int i=0; i<2; i++) {
            TournamentSession.RoundResult round = restored.checkpoint().rounds().get(i);
            assertEquals(i+1, round.number());
            assertEquals(List.of(B,A), round.result().ranking());
            assertEquals(Duration.ofMinutes(8).plusSeconds(17), round.result().duration());
            assertEquals(SAVED_AT.minusSeconds(60), round.result().completedAt());
        }
    }

    @Test void rejectsTamperedMetadataAndBoard() throws Exception {
        String text = TournamentSaveCodec.encode(active(GameDifficulty.HARD));
        assertThrows(CorruptSaveException.class, () ->
                TournamentSaveCodec.decode(changed(text, "player.0.name", "Other")));
        assertThrows(CorruptSaveException.class, () ->
                TournamentSaveCodec.decode(changed(text, "board.snapshot", "broken")));
        assertThrows(CorruptSaveException.class, () ->
                TournamentSaveCodec.decode(changed(text, "round.0.number", "4")));
    }

    @Test void rejectsMissingChecksumAndTruncatedText() throws Exception {
        String text = TournamentSaveCodec.encode(between());
        assertThrows(CorruptSaveException.class, () ->
                TournamentSaveCodec.decode(changed(text, "checksum", null)));
        assertThrows(CorruptSaveException.class, () ->
                TournamentSaveCodec.decode(text.substring(0, text.length()/2)));
        assertThrows(CorruptSaveException.class, () -> TournamentSaveCodec.decode(null));
        assertThrows(CorruptSaveException.class, () -> TournamentSaveCodec.decode(" "));
    }

    @Test void distinguishesUnsupportedVersion() throws Exception {
        String text = TournamentSaveCodec.encode(between());
        assertThrows(IncompatibleSaveException.class, () ->
                TournamentSaveCodec.decode(changed(text, "format.version", "999")));
        assertThrows(CorruptSaveException.class, () ->
                TournamentSaveCodec.decode(changed(text, "format.version", "oops")));
    }

    @Test void regularSavedGameCannotBeLoadedAsTournament() {
        GameSnapshot board = active(GameDifficulty.EASY).activeRoundSnapshot();
        String regular = GameSnapshotCodec.encode(board, SAVED_AT);
        assertThrows(CorruptSaveException.class, () -> TournamentSaveCodec.decode(regular));
        String tournament = TournamentSaveCodec.encode(between());
        assertThrows(CorruptSaveException.class, () -> GameSnapshotCodec.decode(tournament));
    }

    @Test void decodingDoesNotMutateSavedRoundsAndSupportsRepeatedRecovery() throws Exception {
        String text = TournamentSaveCodec.encode(between());
        TournamentSession a = TournamentSaveCodec.decode(text).restoreTournament();
        TournamentSession b = TournamentSaveCodec.decode(text).restoreTournament();
        finish(a);
        assertEquals(3, a.getCompletedRounds());
        assertEquals(2, b.getCompletedRounds());
        assertEquals(2, TournamentSaveCodec.decode(text).checkpoint().rounds().size());
    }
}
