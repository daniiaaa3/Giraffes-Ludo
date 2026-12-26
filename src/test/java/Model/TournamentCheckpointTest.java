package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TournamentSession.Checkpoint;
import Model.TournamentSession.Phase;
import Model.TournamentSession.RoundResult;
import org.junit.jupiter.api.Test;

class TournamentCheckpointTest {
    private static final PlayerEntry A = new PlayerEntry("Yara", PlayerColor.RED, PlayerAvatar.FOX);
    private static final PlayerEntry B = new PlayerEntry("Nay", PlayerColor.BLUE);
    private static final List<PlayerEntry> PLAYERS = List.of(A, B);

    private GameResult result(PlayerEntry... ranking) {
        return new GameResult(List.of(ranking), GameDifficulty.EASY,
                Duration.ofMinutes(3), Instant.EPOCH);
    }

    private TournamentSession session() {
        return new TournamentSession(PLAYERS, GameDifficulty.EASY, 3);
    }

    private void play(TournamentSession s, PlayerEntry... ranking) {
        s.recordRound(s.startRound(), result(ranking));
    }

    @Test void restoresFirstActiveRoundWithoutAddingPoints() {
        TournamentSession s = session();
        s.startRound();
        TournamentSession copy = TournamentSession.restore(s.createCheckpoint());
        assertEquals(s.getId(), copy.getId());
        assertEquals(Phase.PLAYING, copy.getPhase());
        assertEquals(0, copy.getCompletedRounds());
        assertEquals(s.getStandings(), copy.getStandings());
        copy.recordRound(1, result(A, B));
        assertEquals(1, copy.getCompletedRounds());
        assertEquals(0, s.getCompletedRounds());
    }

    @Test void restoresBetweenRoundsAndPreservesStandings() {
        TournamentSession s = session();
        play(s, B, A);
        TournamentSession copy = TournamentSession.restore(s.createCheckpoint());
        assertEquals(s.getId(), copy.getId());
        assertEquals(s.getPlayers(), copy.getPlayers());
        assertEquals(PlayerAvatar.FOX, copy.getPlayers().get(0).avatar());
        assertEquals(s.getRounds(), copy.getRounds());
        assertEquals(s.getStandings(), copy.getStandings());
        assertEquals(Phase.BETWEEN_ROUNDS, copy.getPhase());
        assertEquals(2, copy.startRound());
    }

    @Test void resumesActiveLaterRoundAndCompletesExactlyOnce() {
        TournamentSession s = session();
        play(s, A, B);
        play(s, B, A);
        assertEquals(3, s.startRound());
        TournamentSession copy = TournamentSession.restore(s.createCheckpoint());
        assertThrows(IllegalStateException.class, () -> copy.recordRound(2, result(A,B)));
        copy.recordRound(3, result(A,B));
        assertEquals(Phase.COMPLETED, copy.getPhase());
        assertEquals(List.of(A), copy.getChampions());
        assertEquals(13, copy.getStandings().get(0).points());
        assertThrows(IllegalStateException.class, () -> copy.recordRound(3, result(A,B)));
    }

    @Test void checkpointIsImmutableAndIndependentOfLaterRounds() {
        TournamentSession s = session();
        play(s, A,B);
        Checkpoint snapshot = s.createCheckpoint();
        play(s, B,A);
        assertEquals(1, snapshot.rounds().size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.rounds().clear());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.players().clear());
        var input = new ArrayList<>(PLAYERS);
        Checkpoint c = new Checkpoint(UUID.randomUUID(), input, GameDifficulty.EASY,
                3, Phase.PLAYING, List.of());
        input.clear();
        assertEquals(2, c.players().size());
    }

    @Test void rejectsNonResumablePhases() {
        TournamentSession s = session();
        assertThrows(IllegalStateException.class, s::createCheckpoint);
        s.startRound();
        s.abandon();
        assertThrows(IllegalStateException.class, s::createCheckpoint);
        TournamentSession done = session();
        for (int i=0; i<3; i++) play(done,A,B);
        assertThrows(IllegalStateException.class, done::createCheckpoint);
        for (Phase phase : List.of(Phase.READY, Phase.ABANDONED, Phase.COMPLETED)) {
            Checkpoint c = new Checkpoint(UUID.randomUUID(), PLAYERS, GameDifficulty.EASY,
                    3, phase, List.of());
            assertThrows(IllegalArgumentException.class, () -> TournamentSession.restore(c));
        }
    }

    @Test void rejectsInvalidRoundSequenceAndInvalidRanking() {
        UUID id = UUID.randomUUID();
        Checkpoint wrongNumber = new Checkpoint(id, PLAYERS, GameDifficulty.EASY, 3,
                Phase.PLAYING, List.of(new RoundResult(2, result(A,B))));
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.restore(wrongNumber));
        Checkpoint wrongRanking = new Checkpoint(id, PLAYERS, GameDifficulty.EASY, 3,
                Phase.PLAYING, List.of(new RoundResult(1, result(A,A))));
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.restore(wrongRanking));
    }

    @Test void rejectsImpossibleCountsAndMissingCheckpoint() {
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.restore(null));
        UUID id = UUID.randomUUID();
        Checkpoint empty = new Checkpoint(id, PLAYERS, GameDifficulty.EASY, 3,
                Phase.BETWEEN_ROUNDS, List.of());
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.restore(empty));
        Checkpoint full = new Checkpoint(id, PLAYERS, GameDifficulty.EASY, 3, Phase.PLAYING,
                List.of(new RoundResult(1,result(A,B)), new RoundResult(2,result(B,A)),
                        new RoundResult(3,result(A,B))));
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.restore(full));
    }

    @Test void restoresFiveRoundFormat() {
        TournamentSession s = new TournamentSession(PLAYERS, GameDifficulty.EASY, 5);
        for (int i=0;i<4;i++) play(s,A,B);
        TournamentSession copy = TournamentSession.restore(s.createCheckpoint());
        assertEquals(5, copy.getTotalRounds());
        assertEquals(4, copy.getCompletedRounds());
        play(copy,B,A);
        assertEquals(Phase.COMPLETED,copy.getPhase());
        assertEquals(23,copy.getStandings().get(0).points());
    }
}
