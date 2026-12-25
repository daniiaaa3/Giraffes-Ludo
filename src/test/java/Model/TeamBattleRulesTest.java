package Model;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules.TeamId;
import org.junit.jupiter.api.Test;

class TeamBattleRulesTest {
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED, PlayerAvatar.FOX);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private final TeamBattleRules rules = new TeamBattleRules(
            "Team A", List.of(A1, A2), "Team B", List.of(B1, B2));
    private final Map<PlayerEntry, Integer> pieces = new HashMap<>();
    private final ToIntFunction<PlayerEntry> count = p -> pieces.getOrDefault(p, 0);

    @Test void alternatesTeamsInTurnOrder() {
        assertEquals(List.of(A1, B1, A2, B2), rules.getTurnOrder());
    }

    @Test void preservesAvatarsAndNormalizesNames() {
        TeamBattleRules r = new TeamBattleRules("  Lions  ",
                List.of(new PlayerEntry(" Yara ", PlayerColor.RED, PlayerAvatar.FOX), A2),
                "Giraffes", List.of(B1, B2));
        assertEquals("Lions", r.getTeam(TeamId.A).name());
        assertEquals(A1, r.getTurnOrder().get(0));
        assertEquals(PlayerAvatar.FOX, r.getTurnOrder().get(0).avatar());
    }

    @Test void requiresExactlyTwoMembersPerTeam() {
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules("A", List.of(A1), "B", List.of(B1, B2)));
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules("A", List.of(A1, A2, B2), "B", List.of(B1, B2)));
    }

    @Test void rejectsDuplicateNamesColorsAndMembersAcrossTeams() {
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules("A", List.of(A1, A2), "B", List.of(A1, B2)));
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules("A", List.of(A1, A2), "B",
                        List.of(new PlayerEntry(" yara ", PlayerColor.BLUE), B2)));
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules("A", List.of(A1, A2), "B",
                        List.of(new PlayerEntry("Other", PlayerColor.RED), B2)));
    }

    @Test void rejectsBlankOrIdenticalTeamNames() {
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules(" ", List.of(A1, A2), "B", List.of(B1, B2)));
        assertThrows(IllegalArgumentException.class, () ->
                new TeamBattleRules("Lions", List.of(A1, A2), " lions ", List.of(B1, B2)));
    }

    @Test void rosterIsImmutableAndDefensivelyCopied() {
        List<PlayerEntry> input = new ArrayList<>(List.of(A1, A2));
        TeamBattleRules r = new TeamBattleRules("A", input, "B", List.of(B1, B2));
        input.clear();
        assertEquals(List.of(A1, A2), r.getTeam(TeamId.A).members());
        assertThrows(UnsupportedOperationException.class, () -> r.getTurnOrder().clear());
        assertThrows(UnsupportedOperationException.class, () -> r.getTeam(TeamId.A).members().clear());
    }

    @Test void identifiesPartnersAndOpponents() {
        assertEquals(A2, rules.partnerOf(A1));
        assertEquals(A1, rules.partnerOf(A2));
        assertEquals(B2, rules.partnerOf(B1));
        assertEquals(TeamId.B, rules.teamOf(B2).id());
        assertTrue(rules.areTeammates(A1, A2));
        assertFalse(rules.areTeammates(A1, B1));
    }

    @Test void forbidsFriendlyCaptureAndAllowsOpponentCapturePermission() {
        assertFalse(rules.canCapture(A1, A2));
        assertFalse(rules.canCapture(A1, A1));
        assertTrue(rules.canCapture(A2, B2));
        assertTrue(rules.canCapture(B1, A1));
    }

    @Test void controlsOwnPiecesUntilAllFourFinish() {
        pieces.put(A1, 3);
        assertEquals(A1, rules.controlledPlayer(A1, count).orElseThrow());
        assertFalse(rules.isAssisting(A1, count));
    }

    @Test void completedPlayerAssistsOnlyTheirOwnPartner() {
        pieces.put(A1, 4);
        pieces.put(A2, 1);
        assertEquals(A2, rules.controlledPlayer(A1, count).orElseThrow());
        assertTrue(rules.isAssisting(A1, count));
        assertEquals(A2, rules.controlledPlayer(A2, count).orElseThrow());
        assertFalse(rules.isAssisting(A2, count));
        assertEquals(B1, rules.controlledPlayer(B1, count).orElseThrow());
    }

    @Test void progressIsDerivedFromActualPieceCounts() {
        pieces.put(A1, 4);
        pieces.put(A2, 2);
        pieces.put(B1, 1);
        assertEquals(6, rules.finishedPieces(TeamId.A, count));
        assertEquals(1, rules.finishedPieces(TeamId.B, count));
        assertTrue(rules.winningTeam(count).isEmpty());
        pieces.put(A2, 3);
        assertEquals(7, rules.finishedPieces(TeamId.A, count));
        assertTrue(rules.winningTeam(count).isEmpty());
    }

    @Test void eightPiecesWinAndStopAllControl() {
        pieces.put(A1, 4);
        pieces.put(A2, 4);
        assertEquals(TeamId.A, rules.winningTeam(count).orElseThrow().id());
        for (PlayerEntry p : rules.getTurnOrder()) {
            assertTrue(rules.controlledPlayer(p, count).isEmpty());
            assertFalse(rules.isAssisting(p, count));
        }
    }

    @Test void secondTeamCanWinEvenWhenFirstPlayerAlreadyFinished() {
        pieces.put(A1, 4);
        pieces.put(B1, 4);
        assertTrue(rules.winningTeam(count).isEmpty());
        pieces.put(B2, 4);
        assertEquals(TeamId.B, rules.winningTeam(count).orElseThrow().id());
    }

    @Test void rejectsInvalidProgressAndUnknownPlayers() {
        assertThrows(IllegalArgumentException.class, () -> rules.teamOf(null));
        assertThrows(IllegalArgumentException.class, () ->
                rules.partnerOf(new PlayerEntry("Unknown", PlayerColor.RED)));
        pieces.put(A1, 5);
        assertThrows(IllegalArgumentException.class, () -> rules.winningTeam(count));
        pieces.put(A1, -1);
        assertThrows(IllegalArgumentException.class, () -> rules.finishedPieces(TeamId.A, count));
    }

    @Test void rejectsImpossibleSimultaneousCompletion() {
        assertThrows(IllegalStateException.class, () -> rules.winningTeam(p -> 4));
    }
}
