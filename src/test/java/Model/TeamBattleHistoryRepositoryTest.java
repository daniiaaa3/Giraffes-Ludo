package Model;

import static org.junit.jupiter.api.Assertions.*;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.UUID;
import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleHistoryRecord.PlayerResult;
import Model.TeamBattleHistoryRecord.TeamResult;
import Model.TeamBattleRules.TeamId;
import Model.TurnRollRules.Outcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeamBattleHistoryRepositoryTest {
    @TempDir Path home;
    private static final Instant END = Instant.parse("2026-12-26T12:00:00Z");
    private static final TeamBattleRules TEAMS = new TeamBattleRules("Lions",
            List.of(new PlayerEntry("Yara", PlayerColor.RED, PlayerAvatar.PANDA),
                    new PlayerEntry("Nay", PlayerColor.YELLOW, PlayerAvatar.FOX)),
            "Giraffes", List.of(new PlayerEntry("Dania", PlayerColor.BLUE),
                    new PlayerEntry("Marwa", PlayerColor.GREEN)));

    private Path archive() { return home.resolve("team-battle-history"); }
    private TeamBattleHistoryRepository repository() { return new TeamBattleHistoryRepository(archive()); }

    private static TeamBattleHistoryRecord sample(UUID id, Instant end, TeamId winner) {
        boolean aWins = winner == TeamId.A;
        return new TeamBattleHistoryRecord(id, GameDifficulty.HARD, TurnTimerOption.SECONDS_60,
                Duration.ofSeconds(142), end,
                new TeamResult(TeamId.A, "أسود • אריות", List.of(
                        new PlayerResult("יארא", PlayerColor.RED, PlayerAvatar.PANDA, aWins ? 4 : 1),
                        new PlayerResult("Nay", PlayerColor.YELLOW, PlayerAvatar.FOX, aWins ? 4 : 3))),
                new TeamResult(TeamId.B, "Giraffes = friends", List.of(
                        new PlayerResult("Dania", PlayerColor.BLUE, PlayerAvatar.LION, aWins ? 2 : 4),
                        new PlayerResult("Marwa", PlayerColor.GREEN, PlayerAvatar.ELEPHANT, aWins ? 3 : 4))),
                winner);
    }

    private static TeamBattleHistoryRecord sample() {
        return sample(UUID.randomUUID(), END, TeamId.A);
    }

    @Test void missingFolderIsEmptyAndNotCreatedByRead() throws IOException {
        var result = repository().loadAll();
        assertTrue(result.records().isEmpty());
        assertEquals(0, result.unreadableCount());
        assertFalse(Files.exists(archive()));
    }

    @Test void roundTripPreservesUnicodeAvatarsTimerAndActualTeamProgress() throws IOException {
        var expected = sample();
        repository().save(expected);
        var loaded = repository().loadAll();
        assertEquals(List.of(expected), loaded.records());
        assertEquals(0, loaded.unreadableCount());
        assertEquals(8, loaded.records().get(0).winningTeam().finishedPieces());
        assertEquals(5, loaded.records().get(0).losingTeam().finishedPieces());
        assertEquals(PlayerAvatar.PANDA, loaded.records().get(0).teamA().members().get(0).avatar());
    }

    @Test void newestFirstAndBothTeamsCanWin() throws IOException {
        var older = sample(UUID.randomUUID(), END.minusSeconds(60), TeamId.A);
        var newer = sample(UUID.randomUUID(), END, TeamId.B);
        repository().save(newer);
        repository().save(older);
        assertEquals(List.of(newer, older), repository().loadAll().records());
        assertEquals(TeamId.B, repository().loadAll().records().get(0).winningTeam().id());
    }

    @Test void retryDoesNotDuplicateMatch() throws IOException {
        var record = sample();
        repository().save(record);
        repository().save(record);
        assertEquals(List.of(record), repository().loadAll().records());
        try (var entries = Files.list(archive())) {
            assertEquals(1, entries.count());
        }
    }

    @Test void sameIdWithDifferentDataIsRejectedWithoutOverwrite() throws IOException {
        var original = sample();
        repository().save(original);
        var conflict = sample(original.id(), END.plusSeconds(1), TeamId.B);
        assertThrows(IOException.class, () -> repository().save(conflict));
        assertEquals(List.of(original), repository().loadAll().records());
    }

    @Test void separateMatchesWithSamePlayersRemainSeparate() throws IOException {
        var first = sample();
        var second = sample();
        repository().save(first);
        repository().save(second);
        assertEquals(2, repository().loadAll().records().size());
        assertNotEquals(first.id(), second.id());
    }

    @Test void malformedEntriesAreReportedButHealthyRecordsRemain() throws IOException {
        var healthy = sample();
        var bad = sample();
        repository().save(healthy);
        repository().save(bad);
        edit(bad.id(), "team.A.player.0.finished", "9");
        Files.writeString(archive().resolve(UUID.randomUUID() + ".properties"), "bad=record");
        Files.writeString(archive().resolve("interrupted.tmp"), "partial write");
        var loaded = repository().loadAll();
        assertEquals(List.of(healthy), loaded.records());
        assertEquals(2, loaded.unreadableCount());
    }

    @Test void unsupportedVersionAndWrongFilenameAreRejected() throws IOException {
        var original = sample();
        var bad = sample();
        repository().save(original);
        repository().save(bad);
        edit(bad.id(), "version", "99");
        Files.copy(archive().resolve(original.id() + ".properties"),
                archive().resolve(UUID.randomUUID() + ".properties"));
        var loaded = repository().loadAll();
        assertEquals(List.of(original), loaded.records());
        assertEquals(2, loaded.unreadableCount());
    }

    @Test void invalidWinnerCountsAndDuplicatePlayersCannotBeArchived() {
        var record = sample();
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleHistoryRecord(
                record.id(), record.difficulty(), record.turnTimer(), record.duration(), END,
                record.teamA(), record.teamB(), TeamId.B));
        assertThrows(IllegalArgumentException.class, () -> new PlayerResult(
                "P", PlayerColor.RED, PlayerAvatar.LION, -1));
        var duplicate = new TeamResult(TeamId.B, "Other", List.of(
                new PlayerResult("Other", PlayerColor.RED, PlayerAvatar.LION, 2),
                record.teamB().members().get(1)));
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleHistoryRecord(
                record.id(), record.difficulty(), record.turnTimer(), record.duration(), END,
                record.teamA(), duplicate, TeamId.A));
        var bothFinished = new TeamResult(TeamId.B, "Other", List.of(
                new PlayerResult("Dania", PlayerColor.BLUE, PlayerAvatar.LION, 4),
                new PlayerResult("Marwa", PlayerColor.GREEN, PlayerAvatar.ELEPHANT, 4)));
        assertThrows(IllegalArgumentException.class, () -> new TeamBattleHistoryRecord(
                record.id(), record.difficulty(), record.turnTimer(), record.duration(), END,
                record.teamA(), bothFinished, TeamId.A));
    }

    @Test void memberListsAndLoadedRecordsAreImmutable() throws IOException {
        var record = sample();
        var mutable = new ArrayList<>(record.teamA().members());
        var copy = new TeamResult(TeamId.A, "A", mutable);
        mutable.clear();
        assertEquals(2, copy.members().size());
        assertThrows(UnsupportedOperationException.class, () -> copy.members().clear());
        repository().save(record);
        assertThrows(UnsupportedOperationException.class, () -> repository().loadAll().records().clear());
    }

    @Test void realCompletedTeamGameProducesSnapshotButUnfinishedAndNormalGamesDoNot() {
        GameState game = GameState.forTeamBattle(TEAMS, first(), GameDifficulty.EASY);
        game.setTurnTimer(TurnTimerOption.SECONDS_90, 0);
        assertThrows(IllegalArgumentException.class,
                () -> TeamBattleHistoryRecord.fromGame(UUID.randomUUID(), game));
        GameState ordinary = GameState.forDifficulty(TEAMS.getTurnOrder(), first(), GameDifficulty.EASY);
        assertThrows(IllegalArgumentException.class,
                () -> TeamBattleHistoryRecord.fromGame(UUID.randomUUID(), ordinary));
        PlayerEntry a1 = game.getActivePlayer();
        PlayerEntry a2 = TEAMS.partnerOf(a1);
        finish(game, a1);
        game.forfeitTurn(game.getActivePlayer());
        assertEquals(a2, game.getActivePlayer());
        finish(game, a2);
        var record = TeamBattleHistoryRecord.fromGame(UUID.randomUUID(), game);
        assertEquals(TeamId.A, record.winner());
        assertEquals(8, record.winningTeam().finishedPieces());
        assertEquals(0, record.losingTeam().finishedPieces());
        assertEquals(GameDifficulty.EASY, record.difficulty());
        assertEquals(TurnTimerOption.SECONDS_90, record.turnTimer());
        assertEquals(game.getResult().orElseThrow().completedAt(), record.completedAt());
        assertEquals(game.getResult().orElseThrow().duration(), record.duration());
    }

    @Test void storageFailureCanBeRetriedAndOtherArchivesStayUnchanged() throws IOException {
        Path normal = home.resolve("game-history.csv");
        Path tournament = home.resolve("tournament-history");
        Files.writeString(normal, "normal-history");
        Files.createDirectory(tournament);
        Path tournamentRecord = tournament.resolve("sentinel.properties");
        Files.writeString(tournamentRecord, "tournament-history");
        Files.writeString(archive(), "not a directory");
        var record = sample();
        assertThrows(IOException.class, () -> repository().save(record));
        Files.delete(archive());
        repository().save(record);
        assertEquals(List.of(record), repository().loadAll().records());
        assertEquals("normal-history", Files.readString(normal));
        assertEquals("tournament-history", Files.readString(tournamentRecord));
    }

    private static Random first() {
        return new Random(1) {
            @Override public int nextInt(int bound) { return 0; }
        };
    }

    private static void finish(GameState game, PlayerEntry actor) {
        int end = game.getFinishSteps(actor.color());
        for (int i = 0; i < 3; i++) game.placeAt(game.getPieces(actor).get(i), end);
        Piece last = game.getPieces(actor).get(3);
        game.placeAt(last, end - 1);
        assertEquals(Outcome.MOVE_REQUIRED, game.recordRoll(actor, 1));
        game.movePiece(actor, last);
    }

    private void edit(UUID id, String key, String value) throws IOException {
        Path path = archive().resolve(id + ".properties");
        Properties data = new Properties();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            data.load(reader);
        }
        data.setProperty(key, value);
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            data.store(writer, "test corruption");
        }
    }
}
