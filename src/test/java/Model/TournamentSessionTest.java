package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TournamentSession.Phase;
import org.junit.jupiter.api.Test;

class TournamentSessionTest {

    private static final PlayerEntry A = new PlayerEntry("Yara", PlayerColor.RED, PlayerAvatar.FOX);
    private static final PlayerEntry B = new PlayerEntry("Nay", PlayerColor.BLUE);
    private static final PlayerEntry C = new PlayerEntry("Dania", PlayerColor.GREEN);
    private static final PlayerEntry D = new PlayerEntry("Marwa", PlayerColor.YELLOW);
    private static final List<PlayerEntry> ALL = List.of(A, B, C, D);

    private static GameResult result(GameDifficulty difficulty, PlayerEntry... players) {
        return new GameResult(List.of(players), difficulty, Duration.ofMinutes(4), Instant.EPOCH);
    }

    private static void play(TournamentSession session, PlayerEntry... ranking) {
        session.recordRound(session.startRound(), result(session.getDifficulty(), ranking));
    }

    @Test void validatesSetupAndRoundCount() {
        assertThrows(IllegalArgumentException.class, () -> new TournamentSession(List.of(A), GameDifficulty.EASY, 3));
        assertThrows(IllegalArgumentException.class, () -> new TournamentSession(ALL, null, 3));
        assertThrows(IllegalArgumentException.class, () -> new TournamentSession(ALL, GameDifficulty.EASY, 4));
        assertThrows(IllegalArgumentException.class, () -> new TournamentSession(List.of(A, A), GameDifficulty.EASY, 3));
        assertThrows(IllegalArgumentException.class, () -> new TournamentSession(
                List.of(A, new PlayerEntry(" yara ", PlayerColor.BLUE)), GameDifficulty.EASY, 3));
    }

    @Test void scoringIsDefinedForEveryPosition() {
        assertEquals(5, TournamentSession.pointsForPosition(1));
        assertEquals(3, TournamentSession.pointsForPosition(2));
        assertEquals(2, TournamentSession.pointsForPosition(3));
        assertEquals(1, TournamentSession.pointsForPosition(4));
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.pointsForPosition(0));
        assertThrows(IllegalArgumentException.class, () -> TournamentSession.pointsForPosition(5));
    }

    @Test void threeRoundsAccumulatePointsAndSelectChampion() {
        TournamentSession s = new TournamentSession(ALL, GameDifficulty.MEDIUM, 3);
        assertEquals(Phase.READY, s.getPhase());
        assertTrue(s.getChampions().isEmpty());
        play(s, A, B, C, D);
        assertEquals(Phase.BETWEEN_ROUNDS, s.getPhase());
        assertEquals(5, s.getStandings().get(0).points());
        play(s, B, A, C, D);
        play(s, A, C, B, D);
        assertEquals(Phase.COMPLETED, s.getPhase());
        assertEquals(3, s.getCompletedRounds());
        assertEquals(List.of(A), s.getChampions());
        assertEquals(List.of(13, 10, 7, 3), s.getStandings().stream().map(TournamentSession.Standing::points).toList());
        assertEquals(2, s.getStandings().get(0).wins());
        assertThrows(IllegalStateException.class, s::startRound);
        assertThrows(IllegalStateException.class, s::abandon);
    }

    @Test void supportsFiveRoundsWithTwoPlayers() {
        TournamentSession s = new TournamentSession(List.of(A, B), GameDifficulty.HARD, 5);
        for (int i=0; i<5; i++) {
            play(s, A, B);
            assertEquals(i+1, s.getCompletedRounds());
        }
        assertEquals(25, s.getStandings().get(0).points());
        assertEquals(15, s.getStandings().get(1).points());
        assertEquals(Phase.COMPLETED, s.getPhase());
    }

    @Test void exactTiesShareChampionship() {
        TournamentSession s = new TournamentSession(List.of(A,B,C), GameDifficulty.EASY, 3);
        play(s, A,B,C);
        play(s, B,C,A);
        play(s, C,A,B);
        assertEquals(List.of(A,B,C), s.getChampions());
        assertEquals(List.of(1,1,1), s.getStandings().stream().map(TournamentSession.Standing::rank).toList());
    }

    @Test void pointsTiedButMoreWinsRanksHigher() {
        TournamentSession s = new TournamentSession(ALL, GameDifficulty.EASY, 3);
        // A: 5+1 = 6 and one win; B: 3+3 = 6 and no wins.
        play(s, A,B,C,D);
        play(s, C,B,D,A);
        var tied = s.getStandings().stream().filter(x -> x.points() == 6).toList();
        assertEquals(List.of(A,B), tied.stream().map(TournamentSession.Standing::player).toList());
        assertTrue(tied.get(0).rank() < tied.get(1).rank());
    }

    @Test void rejectsDuplicateAndStaleRoundCallbacks() {
        TournamentSession s = new TournamentSession(List.of(A,B), GameDifficulty.EASY, 3);
        GameResult r = result(GameDifficulty.EASY, A,B);
        assertThrows(IllegalStateException.class, () -> s.recordRound(1,r));
        assertEquals(1, s.startRound());
        assertThrows(IllegalStateException.class, s::startRound);
        s.recordRound(1,r);
        assertThrows(IllegalStateException.class, () -> s.recordRound(1,r));
        assertEquals(2, s.startRound());
        assertThrows(IllegalStateException.class, () -> s.recordRound(1,r));
        assertEquals(1, s.getCompletedRounds());
        assertEquals(Phase.PLAYING, s.getPhase());
        s.recordRound(2,r);
        assertEquals(2, s.getCompletedRounds());
    }

    @Test void rejectsInvalidResultsWithoutChangingState() {
        TournamentSession s = new TournamentSession(List.of(A,B), GameDifficulty.EASY, 3);
        s.startRound();
        assertThrows(IllegalArgumentException.class, () -> s.recordRound(1, null));
        assertThrows(IllegalArgumentException.class, () -> s.recordRound(1,result(GameDifficulty.HARD,A,B)));
        assertThrows(IllegalArgumentException.class, () -> s.recordRound(1,result(GameDifficulty.EASY,A,A)));
        assertThrows(IllegalArgumentException.class, () -> s.recordRound(1,result(GameDifficulty.EASY,A,C)));
        assertThrows(IllegalArgumentException.class, () -> s.recordRound(1,result(GameDifficulty.EASY,A,B,C)));
        assertThrows(IllegalArgumentException.class, () -> s.recordRound(1,new GameResult(
                List.of(A,B), GameDifficulty.EASY, Duration.ofSeconds(-1), Instant.EPOCH)));
        assertEquals(0,s.getCompletedRounds());
        assertEquals(Phase.PLAYING,s.getPhase());
    }

    @Test void preservesAvatarAndProtectsImmutableLists() {
        var input = new ArrayList<>(List.of(A,B));
        TournamentSession s = new TournamentSession(input, GameDifficulty.EASY, 3);
        input.clear();
        play(s, new PlayerEntry(A.name(), A.color(), PlayerAvatar.LION), B);
        assertEquals(PlayerAvatar.FOX,s.getLastRound().orElseThrow().result().ranking().get(0).avatar());
        assertThrows(UnsupportedOperationException.class, () -> s.getPlayers().clear());
        assertThrows(UnsupportedOperationException.class, () -> s.getRounds().clear());
        assertThrows(UnsupportedOperationException.class, () -> s.getStandings().clear());
    }

    @Test void abandonedRoundDoesNotAwardPointsOrDeclareChampion() {
        TournamentSession s = new TournamentSession(List.of(A,B), GameDifficulty.EASY, 3);
        play(s,A,B);
        s.startRound();
        s.abandon();
        assertEquals(Phase.ABANDONED,s.getPhase());
        assertEquals(1,s.getCompletedRounds());
        assertTrue(s.getChampions().isEmpty());
        assertThrows(IllegalStateException.class,s::startRound);
        assertThrows(IllegalStateException.class,() -> s.recordRound(2,result(GameDifficulty.EASY,B,A)));
    }
}

