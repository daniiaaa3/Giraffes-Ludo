package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import org.junit.jupiter.api.Test;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Assignment 7, Bonus 1: the state before saving must equal the state after
 * restoring, for every difficulty, and the restored game must keep playing
 * exactly like the original.
 */
class GameSnapshotTest {

    private static final InstantSource FIXED_CLOCK =
            InstantSource.fixed(Instant.parse("2027-01-01T10:00:00Z"));

    private static List<PlayerEntry> players(int count) {
        PlayerColor[] colors = PlayerColor.values();
        List<PlayerEntry> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(new PlayerEntry("Player " + (i + 1), colors[i]));
        }
        return list;
    }

    private static GameState newGame(GameDifficulty difficulty, int count,
            long seed) {
        GameState game = GameState.forDifficulty(
                players(count), new Random(seed), difficulty);
        game.useTimeSource(FIXED_CLOCK);
        return game;
    }

    /** Plays full turns with a seeded die until {@code turns} are done. */
    private static void play(GameState game, Random dice, int turns) {
        for (int i = 0; i < turns && !game.isGameOver(); i++) {
            PlayerEntry player = game.getActivePlayer();
            int steps = 1 + dice.nextInt(6);
            if (game.getDifficulty() == GameDifficulty.EASY) {
                game.recordRoll(player, steps);
            } else {
                int max = game.getDifficulty() == GameDifficulty.MEDIUM ? 3 : 6;
                game.recordAdvancedRoll(player, steps, 1 + dice.nextInt(max));
            }
            if (game.isAwaitingMove()) {
                List<Piece> choices = game.getSelectablePieces();
                game.movePiece(player, choices.get(dice.nextInt(choices.size())));
            }
        }
    }

    private static GameSnapshot withoutClock(GameSnapshot s) {
        return new GameSnapshot(s.difficulty(), s.players(), s.activeIndex(),
                s.finishedPlayers(), s.skippedPlayers(), s.consecutiveSixes(),
                s.bonusRollPending(), s.ranking(), 0, s.pieces(),
                s.safeSquares(), s.surpriseSquares(), s.questionSquares());
    }

    private static GameState throughFile(GameState game) throws Exception {
        String text = GameSnapshotCodec.encode(
                game.createSnapshot(), Instant.parse("2027-01-01T10:00:00Z"));
        return GameState.restore(GameSnapshotCodec.decode(text));
    }

    @Test
    void restoredStateEqualsSavedStateForEveryDifficulty() throws Exception {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            for (int seed = 0; seed < 25; seed++) {
                GameState game = newGame(difficulty, 2 + seed % 3, seed);
                play(game, new Random(seed * 31L), 20 + seed * 3);
                GameSnapshot before = game.createSnapshot();

                GameState restored = throughFile(game);

                assertEquals(withoutClock(before),
                        withoutClock(restored.createSnapshot()),
                        difficulty + " seed " + seed);
                assertEquals(game.getActivePlayer(), restored.getActivePlayer());
                assertTrue(restored.isAwaitingRoll());
            }
        }
    }

    @Test
    void restoredGameKeepsPlayingExactlyLikeTheOriginal() throws Exception {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState original = newGame(difficulty, 3, 7);
            play(original, new Random(99), 60);
            GameState restored = throughFile(original);
            restored.useTimeSource(FIXED_CLOCK);

            play(original, new Random(1234), 80);
            play(restored, new Random(1234), 80);

            assertEquals(
                    withoutClock(original.isSaveCheckpoint()
                            ? original.createSnapshot() : null),
                    withoutClock(restored.isSaveCheckpoint()
                            ? restored.createSnapshot() : null),
                    difficulty.name());
            for (PlayerEntry player : original.getPlayers()) {
                assertEquals(positions(original, player),
                        positions(restored, player));
            }
        }
    }

    private static List<String> positions(GameState game, PlayerEntry p) {
        return game.getPieces(p).stream().map(Piece::toString).toList();
    }

    @Test
    void boardLayoutIsRestoredExactly() throws Exception {
        for (GameDifficulty difficulty : GameDifficulty.values()) {
            GameState game = newGame(difficulty, 4, 3);
            GameState restored = throughFile(game);
            GameBoardTopology a = game.getBoardTopology();
            GameBoardTopology b = restored.getBoardTopology();
            assertEquals(a.getSafeSquares(), b.getSafeSquares());
            assertEquals(a.getSurpriseSquares(), b.getSurpriseSquares());
            assertEquals(a.getQuestionSquares(), b.getQuestionSquares());
            if (difficulty != GameDifficulty.EASY) {
                assertFalse(b.getQuestionSquares().isEmpty());
                assertFalse(b.getSurpriseSquares().isEmpty());
            }
        }
    }

    @Test
    void elapsedTimeIsCarriedOver() throws Exception {
        GameState game = newGame(GameDifficulty.EASY, 2, 1);
        game.useTimeSource(InstantSource.fixed(Instant.EPOCH));
        // A clock built from a source 95 seconds later shows 95 seconds.
        GameSnapshot saved = game.createSnapshot();
        GameSnapshot ninetyFive = new GameSnapshot(saved.difficulty(),
                saved.players(), saved.activeIndex(), saved.finishedPlayers(),
                saved.skippedPlayers(), saved.consecutiveSixes(),
                saved.bonusRollPending(), saved.ranking(), 95_000,
                saved.pieces(), saved.safeSquares(), saved.surpriseSquares(),
                saved.questionSquares());
        GameState restored = GameState.restore(ninetyFive);
        long elapsed = restored.getElapsedTime().toMillis();
        assertTrue(elapsed >= 95_000 && elapsed < 100_000, "elapsed " + elapsed);
    }

    @Test
    void skippedTurnsSurviveSaving() throws Exception {
        GameState game = newGame(GameDifficulty.MEDIUM, 3, 5);
        PlayerEntry other = game.getPlayers().stream()
                .filter(p -> !p.equals(game.getActivePlayer())).findFirst()
                .orElseThrow();
        game.skipNextTurn(other);
        GameState restored = throughFile(game);
        assertTrue(restored.mustSkipNextTurn(other));
        assertFalse(restored.mustSkipNextTurn(restored.getActivePlayer()));
    }

    @Test
    void rankingsAndFinishedPlayersSurviveSaving() throws Exception {
        GameState game = newGame(GameDifficulty.EASY, 3, 2);
        PlayerEntry runner = game.getPlayers().get(1);
        for (Piece piece : game.getPieces(runner)) {
            game.placeAt(piece, 5);
            game.sendToFinish(piece);
        }
        assertEquals(List.of(runner), game.getRanking());

        GameState restored = throughFile(game);

        assertEquals(List.of(runner), restored.getRanking());
        assertEquals(1, restored.getFinishingPosition(runner).getAsInt());
        assertTrue(restored.hasFinished(runner));
        assertEquals(withoutClock(game.createSnapshot()),
                withoutClock(restored.createSnapshot()));
    }

    @Test
    void savingIsRefusedOutsideStableCheckpoints() {
        GameState game = newGame(GameDifficulty.EASY, 2, 4);
        PlayerEntry player = game.getActivePlayer();
        assertTrue(game.isSaveCheckpoint());

        // A piece choice is pending: not stable.
        game.recordRoll(player, 6);
        assertTrue(game.isAwaitingMove());
        assertFalse(game.isSaveCheckpoint());
        assertThrows(IllegalStateException.class, game::createSnapshot);

        // A landing effect is being resolved: not stable.
        game.movePieceForLanding(player, game.getSelectablePieces().get(0));
        assertTrue(game.isResolvingLanding());
        assertFalse(game.isSaveCheckpoint());
        assertThrows(IllegalStateException.class, game::createSnapshot);

        // Once the effect is finished the game can be saved again.
        game.finishLanding(player);
        assertTrue(game.isSaveCheckpoint() || game.isAwaitingRoll());
    }

    @Test
    void savingIsRefusedAfterTheGameIsOver() {
        GameState game = newGame(GameDifficulty.EASY, 2, 4);
        PlayerEntry winner = game.getPlayers().get(0);
        for (Piece piece : game.getPieces(winner)) {
            game.placeAt(piece, 5);
            game.sendToFinish(piece);
        }
        assertTrue(game.isGameOver());
        assertFalse(game.isSaveCheckpoint());
        assertThrows(IllegalStateException.class, game::createSnapshot);
    }

    // ----------------------------------------------- invalid snapshots

    private static GameSnapshot valid() {
        GameState game = newGame(GameDifficulty.MEDIUM, 3, 11);
        play(game, new Random(5), 30);
        return game.createSnapshot();
    }

    private static GameSnapshot withPieces(GameSnapshot s,
            Map<PlayerColor, List<GameSnapshot.PiecePosition>> pieces) {
        return new GameSnapshot(s.difficulty(), s.players(), s.activeIndex(),
                s.finishedPlayers(), s.skippedPlayers(), s.consecutiveSixes(),
                s.bonusRollPending(), s.ranking(), s.elapsedMillis(), pieces,
                s.safeSquares(), s.surpriseSquares(), s.questionSquares());
    }

    @Test
    void aValidSnapshotIsAccepted() {
        GameState.restore(valid());
    }

    @Test
    void pieceBeyondTheFinishIsRejected() {
        GameSnapshot s = valid();
        Map<PlayerColor, List<GameSnapshot.PiecePosition>> bad =
                new EnumMap<>(s.pieces());
        PlayerColor color = s.players().get(0).color();
        List<GameSnapshot.PiecePosition> own = new ArrayList<>(bad.get(color));
        own.set(0, new GameSnapshot.PiecePosition(Piece.State.FINISHED, 9999));
        bad.put(color, own);
        assertThrows(IllegalArgumentException.class,
                () -> GameState.restore(withPieces(s, bad)));
    }

    @Test
    void pieceStateThatContradictsItsPositionIsRejected() {
        GameSnapshot s = valid();
        Map<PlayerColor, List<GameSnapshot.PiecePosition>> bad =
                new EnumMap<>(s.pieces());
        PlayerColor color = s.players().get(0).color();
        List<GameSnapshot.PiecePosition> own = new ArrayList<>(bad.get(color));
        own.set(0, new GameSnapshot.PiecePosition(Piece.State.CASTLE, 7));
        bad.put(color, own);
        assertThrows(IllegalArgumentException.class,
                () -> GameState.restore(withPieces(s, bad)));
    }

    @Test
    void activePlayerOutOfRangeIsRejected() {
        GameSnapshot s = valid();
        GameSnapshot bad = new GameSnapshot(s.difficulty(), s.players(), 9,
                s.finishedPlayers(), s.skippedPlayers(), s.consecutiveSixes(),
                s.bonusRollPending(), s.ranking(), s.elapsedMillis(),
                s.pieces(), s.safeSquares(), s.surpriseSquares(),
                s.questionSquares());
        assertThrows(IllegalArgumentException.class,
                () -> GameState.restore(bad));
    }

    @Test
    void rankingOfAnUnfinishedPlayerIsRejected() {
        GameSnapshot s = valid();
        GameSnapshot bad = new GameSnapshot(s.difficulty(), s.players(),
                s.activeIndex(), Set.of(s.players().get(0)), Set.of(),
                s.consecutiveSixes(), s.bonusRollPending(),
                List.of(s.players().get(0)), s.elapsedMillis(), s.pieces(),
                s.safeSquares(), s.surpriseSquares(), s.questionSquares());
        assertThrows(IllegalArgumentException.class,
                () -> GameState.restore(bad));
    }

    @Test
    void aBoardLayoutFromAnotherDifficultyIsRejected() {
        GameSnapshot s = valid();
        GameSnapshot bad = new GameSnapshot(GameDifficulty.HARD, s.players(),
                s.activeIndex(), s.finishedPlayers(), s.skippedPlayers(),
                s.consecutiveSixes(), s.bonusRollPending(), s.ranking(),
                s.elapsedMillis(), s.pieces(), s.safeSquares(),
                s.surpriseSquares(), s.questionSquares());
        assertThrows(IllegalArgumentException.class,
                () -> GameState.restore(bad));
    }

    @Test
    void nullSnapshotIsRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> GameState.restore(null));
    }
}
