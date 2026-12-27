package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import org.junit.jupiter.api.Test;
import Model.GameSnapshotCodec.CorruptSaveException;
import Model.GameSnapshotCodec.IncompatibleSaveException;

class TeamBattleSaveCodecTest {
    private static final Instant TIME = Instant.parse("2026-12-27T12:00:00Z");
    private static final PlayerEntry A1 = new PlayerEntry("Yara", PlayerColor.RED);
    private static final PlayerEntry B1 = new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry A2 = new PlayerEntry("Nay", PlayerColor.YELLOW);
    private static final PlayerEntry B2 = new PlayerEntry("Marwa", PlayerColor.GREEN);
    private static final TeamBattleRules RULES = new TeamBattleRules(
            "Golden Giraffes", List.of(A1, A2), "Royal Lions", List.of(B1, B2));

    private GameState game(GameDifficulty difficulty) {
        return GameState.forTeamBattle(RULES, new Random(7) {
            @Override public int nextInt(int bound) { return 0; }
        }, difficulty);
    }

    private TeamBattleSave sample(GameDifficulty difficulty) {
        GameState game = game(difficulty);
        game.forfeitTurn(A1);
        game.setTurnTimer(TurnTimerOption.SECONDS_90, 48000);
        return TeamBattleSave.capture(UUID.randomUUID(), game, TIME);
    }

    @Test void roundTripRetainsBoardAndMatchForAllDifficulties() throws Exception {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            TeamBattleSave original = sample(difficulty);
            TeamBattleSave copy = TeamBattleSaveCodec.decode(TeamBattleSaveCodec.encode(original));
            assertEquals(original, copy);
            assertEquals(B1, copy.restoreGame().getActivePlayer());
            assertEquals(1, copy.restoreGame().getCompletedTurns(A1));
            assertEquals(48000L, copy.restoreGame().getTurnTimerRemainingMillis());
            for (int i = 0; i < 4; i++) {
                assertEquals(original.checkpoint().board().players().get(i).avatar(),
                        copy.checkpoint().board().players().get(i).avatar());
            }
        }
    }

    @Test void preservesUnicodeAndPunctuationInTeamNames() throws Exception {
        TeamBattleRules teams = new TeamBattleRules("الزرافات = ★", List.of(A1,A2),
                "אריות: מלכותיים", List.of(B1,B2));
        GameState game = GameState.forTeamBattle(teams, new Random(3), GameDifficulty.EASY);
        TeamBattleSave original = TeamBattleSave.capture(UUID.randomUUID(), game, TIME);
        TeamBattleSave copy = TeamBattleSaveCodec.decode(TeamBattleSaveCodec.encode(original));
        assertEquals("الزرافات = ★", copy.checkpoint().teamAName());
        assertEquals("אריות: מלכותיים", copy.checkpoint().teamBName());
    }

    @Test void preservesAssistantAndBonusRollAfterDiskRoundTrip() throws Exception {
        GameState game = game(GameDifficulty.EASY);
        int finish = game.getFinishSteps(A1.color());
        for (Piece piece : game.getPieces(A1)) game.placeAt(piece, finish);
        assertEquals(TurnRollRules.Outcome.MOVE_REQUIRED, game.recordRoll(A1, 6));
        assertEquals(TurnRollRules.Outcome.BONUS_ROLL, game.movePiece(A1, game.getPieces(A2).get(0)));
        TeamBattleSave copy = TeamBattleSaveCodec.decode(TeamBattleSaveCodec.encode(
                TeamBattleSave.capture(UUID.randomUUID(), game, TIME)));
        GameState restored = copy.restoreGame();
        assertTrue(restored.isAssisting(A1));
        assertTrue(restored.isBonusRollPending());
        assertEquals(1, restored.getConsecutiveSixes());
        assertFalse(restored.getPieces(A2).get(0).isInCastle());
    }

    @Test void detectsChangedTeamNameAndTurnCounter() {
        String text = TeamBattleSaveCodec.encode(sample(GameDifficulty.EASY));
        assertTrue(text.contains("Golden Giraffes"));
        assertThrows(CorruptSaveException.class,
                () -> TeamBattleSaveCodec.decode(text.replace("Golden Giraffes", "Changed")));
        assertTrue(text.contains("turns.RED=1"));
        assertThrows(CorruptSaveException.class,
                () -> TeamBattleSaveCodec.decode(text.replace("turns.RED=1", "turns.RED=2")));
    }

    @Test void rejectsEmptyTruncatedAndOversizedFiles() {
        String text = TeamBattleSaveCodec.encode(sample(GameDifficulty.EASY));
        assertThrows(CorruptSaveException.class, () -> TeamBattleSaveCodec.decode(null));
        assertThrows(CorruptSaveException.class, () -> TeamBattleSaveCodec.decode(""));
        assertThrows(CorruptSaveException.class, () -> TeamBattleSaveCodec.decode(text.substring(0, text.length()/2)));
        assertThrows(CorruptSaveException.class, () -> TeamBattleSaveCodec.decode("x".repeat(512001)));
    }

    @Test void reportsUnsupportedVersionSeparately() {
        String text = TeamBattleSaveCodec.encode(sample(GameDifficulty.EASY));
        assertThrows(IncompatibleSaveException.class, () -> TeamBattleSaveCodec.decode(
                text.replace("format.version=1", "format.version=999")));
    }

    @Test void ordinaryAndTournamentFormatsAreNotTeamBattleSaves() {
        GameState ordinary = GameState.forDifficulty(List.of(A1,B1), new Random(3), GameDifficulty.EASY);
        String ordinaryText = GameSnapshotCodec.encode(ordinary.createSnapshot(), TIME);
        assertThrows(CorruptSaveException.class, () -> TeamBattleSaveCodec.decode(ordinaryText));
        String wrongKind = TeamBattleSaveCodec.encode(sample(GameDifficulty.EASY))
                .replace("kind=giraffes-team-battle-save", "kind=giraffes-tournament-save");
        assertThrows(CorruptSaveException.class, () -> TeamBattleSaveCodec.decode(wrongKind));
    }

    @Test void cannotDecodeTeamBattleAsOrdinarySnapshot() {
        String text = TeamBattleSaveCodec.encode(sample(GameDifficulty.EASY));
        assertThrows(CorruptSaveException.class, () -> GameSnapshotCodec.decode(text));
    }
}
