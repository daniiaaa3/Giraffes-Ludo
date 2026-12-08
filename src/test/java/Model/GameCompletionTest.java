package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.Piece.State;
import Model.TurnRollRules.Outcome;

/**
 * US-09, game completion and rankings: FR-8.1 to FR-8.4 and FR-6.7.
 *
 * Iteration: 3
 */
public class GameCompletionTest {

    private static final PlayerEntry A =
            new PlayerEntry("Marwa", PlayerColor.RED);
    private static final PlayerEntry B =
            new PlayerEntry("Dania", PlayerColor.BLUE);
    private static final PlayerEntry C =
            new PlayerEntry("Nay", PlayerColor.GREEN);
    private static final PlayerEntry D =
            new PlayerEntry("Yara", PlayerColor.YELLOW);
    private static final List<PlayerEntry> ALL = List.of(A, B, C, D);

    /** Always starts the first listed player. */
    private static Random firstSeat() {
        return new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };
    }

    private static GameState game(int players) {
        return new GameState(ALL.subList(0, players), firstSeat());
    }

    private static Piece piece(GameState g, PlayerEntry p, int id) {
        return g.getPieces(p).get(id);
    }

    private static void place(GameState g, Piece p, int progress) {
        p.moveTo(progress, progress >= g.getFinishSteps(p.getColor())
                ? State.FINISHED
                : progress > g.getEntrySteps(p.getColor())
                        ? State.HOME_PATH : State.TRACK);
    }

    /**
     * Three pieces finished, the fourth {@code away} steps from the
     * finish. Returns that fourth piece.
     */
    private static Piece almostFinished(GameState g, PlayerEntry p,
                                        int away) {
        int finish = g.getFinishSteps(p.color());
        for (int i = 0; i < 3; i++) {
            place(g, piece(g, p, i), finish);
        }
        Piece last = piece(g, p, 3);
        place(g, last, finish - away);
        return last;
    }

    private static Outcome play(GameState g, PlayerEntry p, int roll,
                                Piece moved) {
        assertEquals(Outcome.MOVE_REQUIRED, g.recordRoll(p, roll));
        return g.movePiece(p, moved);
    }

    // ---------- FR-8.1: a piece finishes ----------

    @Test
    void anExactMoveFinishesThePiece() {
        GameState g = game(2);
        Piece red = piece(g, A, 0);
        place(g, red, g.getFinishSteps(PlayerColor.RED) - 3);

        play(g, A, 3, red);

        assertTrue(red.isFinished());
        assertEquals(g.getFinishSteps(PlayerColor.RED), red.getProgress());
        assertFalse(g.hasFinished(A), "only one of four pieces");
        assertTrue(g.getRanking().isEmpty());
        assertFalse(g.isGameOver());
    }

    @Test
    void aTooLargeRollCannotFinishThePiece() {
        GameState g = game(2);
        Piece red = almostFinished(g, A, 2);

        assertEquals(Outcome.TURN_PASSED, g.recordRoll(A, 3));

        assertFalse(red.isFinished());
        assertTrue(g.getRanking().isEmpty());
    }

    @Test
    void finishingAPieceGivesNoExtraTurn() {
        GameState g = game(2);
        Piece red = piece(g, A, 0);
        place(g, red, g.getFinishSteps(PlayerColor.RED) - 2);

        assertEquals(Outcome.TURN_PASSED, play(g, A, 2, red));
        assertEquals(B, g.getActivePlayer());
    }

    @Test
    void aSixThatFinishesOneOfSeveralPiecesKeepsTheNormalBonus() {
        GameState g = game(2);
        Piece red = piece(g, A, 0);
        place(g, red, g.getFinishSteps(PlayerColor.RED) - 6);

        assertEquals(Outcome.BONUS_ROLL, play(g, A, 6, red));
        assertEquals(A, g.getActivePlayer());
    }

    // ---------- FR-8.2 / FR-8.3 with two players ----------

    @Test
    void twoPlayersTheFirstToFinishWinsAndTheOtherIsLast() {
        GameState g = game(2);
        Piece last = almostFinished(g, A, 4);

        Outcome outcome = play(g, A, 4, last);

        assertTrue(g.hasFinished(A));
        assertFalse(g.hasFinished(B));
        assertTrue(g.isGameOver());
        assertEquals(List.of(A, B), g.getRanking());
        assertEquals(OptionalInt.of(1), g.getFinishingPosition(A));
        assertEquals(OptionalInt.of(2), g.getFinishingPosition(B));
        assertEquals(Outcome.TURN_PASSED, outcome);
    }

    @Test
    void nothingCanBeRolledOrMovedAfterTheGameEnds() {
        GameState g = game(2);
        Piece last = almostFinished(g, A, 4);
        play(g, A, 4, last);
        Piece blue = piece(g, B, 0);
        place(g, blue, 10);
        PlayerEntry active = g.getActivePlayer();

        assertFalse(g.isAwaitingRoll());
        assertFalse(g.isAwaitingMove());
        assertTrue(g.getSelectablePieces().isEmpty());
        assertThrows(IllegalStateException.class,
                () -> g.recordRoll(active, 3));
        assertThrows(IllegalStateException.class,
                () -> g.movePiece(active, blue));
        assertEquals(10, blue.getProgress());
    }

    @Test
    void aSixThatFinishesTheLastPieceEndsTheGameWithoutABonus() {
        GameState g = game(2);
        Piece last = almostFinished(g, A, 6);

        assertEquals(Outcome.TURN_PASSED, play(g, A, 6, last));
        assertTrue(g.isGameOver());
        assertFalse(g.isAwaitingRoll());
        assertEquals(0, g.getPendingRoll());
    }

    @Test
    void noEffectMovementChangesTheBoardAfterTheGameEnds() {
        GameState g = game(2);
        Piece blue = piece(g, B, 0);
        place(g, blue, 10);
        Piece last = almostFinished(g, A, 4);
        play(g, A, 4, last);
        MoveResult finalMove = g.getLastMoveResult().orElseThrow();
        GameResult result = g.getResult().orElseThrow();

        assertThrows(IllegalStateException.class,
                () -> g.moveBackward(blue, 3));
        assertThrows(IllegalStateException.class,
                () -> g.moveForward(blue, 3));
        assertThrows(IllegalStateException.class,
                () -> g.moveByEffect(blue, 2));
        assertThrows(IllegalStateException.class,
                () -> g.moveByEffect(blue, -2));
        assertThrows(IllegalStateException.class,
                () -> g.moveByEffect(blue, 0));
        assertThrows(IllegalStateException.class,
                () -> g.applyQuestionEffect(blue, 2));
        assertThrows(IllegalStateException.class,
                () -> g.applyQuestionEffect(blue, -2));

        assertEquals(10, blue.getProgress());
        assertEquals(State.TRACK, blue.getState());
        assertSame(finalMove, g.getLastMoveResult().orElseThrow());
        assertSame(result, g.getResult().orElseThrow());
        assertEquals(List.of(A, B), g.getRanking());
    }

    @Test
    void noPieceIsReportedAsMovableAfterTheGameEnds() {
        GameState g = game(2);
        Piece blue = piece(g, B, 0);
        place(g, blue, 10);
        assertTrue(g.canMoveBackward(blue));
        assertTrue(g.canMoveForward(blue, 3));
        assertTrue(g.canSendToFinish(blue));

        g.sendToFinish(almostFinished(g, A, 3));

        assertFalse(g.canMoveBackward(blue));
        assertFalse(g.canMoveForward(blue, 3));
        assertFalse(g.canSendToFinish(blue));
    }

    @Test
    void effectMovementStillWorksWhileTheGameContinues() {
        GameState g = game(3);
        g.sendToFinish(almostFinished(g, A, 3));    // one finisher of three
        Piece blue = piece(g, B, 0);
        place(g, blue, 10);

        g.moveForward(blue, 3);
        g.moveBackward(blue, 2);
        g.applyQuestionEffect(blue, 1);
        g.applyQuestionEffect(blue, -1);

        assertFalse(g.isGameOver());
        assertEquals(11, blue.getProgress());
    }

    // ---------- three and four players ----------

    @Test
    void threePlayersTheGameContinuesUntilOnlyOneIsLeft() {
        GameState g = game(3);
        play(g, A, 4, almostFinished(g, A, 4));

        assertFalse(g.isGameOver());
        assertEquals(List.of(A), g.getRanking());
        assertEquals(OptionalInt.of(1), g.getFinishingPosition(A));
        assertEquals(OptionalInt.empty(), g.getFinishingPosition(B));
        assertTrue(g.getResult().isEmpty());
        assertEquals(B, g.getActivePlayer());

        play(g, B, 5, almostFinished(g, B, 5));

        assertTrue(g.isGameOver());
        assertEquals(List.of(A, B, C), g.getRanking());
        assertEquals(OptionalInt.of(3), g.getFinishingPosition(C));
        assertFalse(g.hasFinished(C), "last place did not finish");
    }

    @Test
    void fourPlayersRankingFollowsFinishingOrderNotSeating() {
        GameState g = game(4);
        Piece c = almostFinished(g, C, 3);

        // C completes first through the surprise entry point
        g.sendToFinish(c);
        assertEquals(List.of(C), g.getRanking());
        assertEquals(A, g.getActivePlayer(), "it was not C's turn");

        g.sendToFinish(almostFinished(g, D, 3));
        assertEquals(List.of(C, D), g.getRanking());
        assertFalse(g.isGameOver());

        play(g, A, 2, almostFinished(g, A, 2));

        assertTrue(g.isGameOver());
        assertEquals(List.of(C, D, A, B), g.getRanking());
        assertEquals(OptionalInt.of(4), g.getFinishingPosition(B));
    }

    // ---------- FR-6.7: finished players get no turns ----------

    @Test
    void aFinishedPlayerIsSkippedInEveryFollowingRound() {
        GameState g = game(4);
        g.sendToFinish(almostFinished(g, B, 3));   // B is second in order

        List<PlayerEntry> seen = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            seen.add(g.getActivePlayer());
            g.recordRoll(g.getActivePlayer(), 3);  // castle pieces: passes
        }

        assertEquals(List.of(A, C, D, A, C, D, A, C, D), seen);
        assertThrows(IllegalStateException.class,
                () -> g.recordRoll(B, 3));
    }

    @Test
    void severalConsecutiveFinishedPlayersAreAllSkipped() {
        GameState g = game(4);
        g.sendToFinish(almostFinished(g, B, 3));
        g.sendToFinish(almostFinished(g, C, 3));

        g.recordRoll(A, 3);
        assertEquals(D, g.getActivePlayer());
        g.recordRoll(D, 3);
        assertEquals(A, g.getActivePlayer());
    }

    @Test
    void aSixThatCompletesAPlayerPassesTheTurnInsteadOfABonus() {
        GameState g = game(3);
        Piece last = almostFinished(g, A, 6);

        assertEquals(Outcome.TURN_PASSED, play(g, A, 6, last));

        assertEquals(B, g.getActivePlayer());
        assertEquals(0, g.getConsecutiveSixes());
        assertTrue(g.isAwaitingRoll());
        assertFalse(g.isGameOver());
    }

    // ---------- direct-to-finish entry point (FR-8.1) ----------

    @Test
    void sendToFinishNeedsNoExactNumberAndIsNotATurnAction() {
        GameState g = game(3);
        Piece green = piece(g, C, 0);
        place(g, green, 7);
        g.recordRoll(A, 6);

        MoveResult r = g.sendToFinish(green);

        assertTrue(green.isFinished());
        assertEquals(7, r.fromProgress());
        assertEquals(g.getFinishSteps(PlayerColor.GREEN), r.toProgress());
        assertFalse(r.isCapture());
        assertEquals(A, g.getActivePlayer());
        assertEquals(6, g.getPendingRoll());
    }

    @Test
    void sendToFinishIgnoresADoubleBlockOnTheWay() {
        GameState g = game(2);
        Piece red = piece(g, A, 0);
        place(g, red, 5);
        // two blue pieces on one track square ahead of red: (39+23)%52 = 10
        place(g, piece(g, B, 0), 23);
        place(g, piece(g, B, 1), 23);

        g.sendToFinish(red);

        assertTrue(red.isFinished());
    }

    @Test
    void completingTheActivePlayerThroughASurprisePassesTheTurn() {
        GameState g = game(3);
        Piece last = almostFinished(g, A, 20);
        Piece other = piece(g, B, 0);
        place(g, other, 5);
        // a six is waiting for a move, so a bonus roll would follow
        assertEquals(Outcome.MOVE_REQUIRED, g.recordRoll(A, 6));

        g.sendToFinish(last);

        assertTrue(g.hasFinished(A));
        assertEquals(B, g.getActivePlayer());
        assertTrue(g.isAwaitingRoll());
        assertEquals(0, g.getPendingRoll());
    }

    @Test
    void repeatedAndInvalidCompletionAttemptsChangeNothing() {
        GameState g = game(3);
        Piece last = almostFinished(g, A, 3);
        g.sendToFinish(last);
        Piece castle = piece(g, B, 0);
        GameState other = game(2);

        assertFalse(g.canSendToFinish(last));
        assertFalse(g.canSendToFinish(castle));
        assertThrows(IllegalArgumentException.class,
                () -> g.sendToFinish(last));
        assertThrows(IllegalArgumentException.class,
                () -> g.sendToFinish(castle));
        assertThrows(IllegalArgumentException.class,
                () -> g.sendToFinish(null));
        assertThrows(IllegalArgumentException.class,
                () -> g.sendToFinish(piece(other, A, 0)));

        assertEquals(List.of(A), g.getRanking());
        assertTrue(castle.isInCastle());
    }

    @Test
    void sendToFinishIsRejectedOnceTheGameIsOver() {
        GameState g = game(2);
        g.sendToFinish(almostFinished(g, A, 3));
        Piece blue = piece(g, B, 0);
        place(g, blue, 10);

        assertFalse(g.canSendToFinish(blue));
        assertThrows(IllegalArgumentException.class,
                () -> g.sendToFinish(blue));
        assertEquals(10, blue.getProgress());
        assertEquals(List.of(A, B), g.getRanking());
    }

    @Test
    void aQuestionRewardThatReachesTheFinishAlsoCompletes() {
        GameState g = game(2);
        Piece last = almostFinished(g, A, 2);

        g.applyQuestionEffect(last, 2);

        assertTrue(g.isGameOver());
        assertEquals(List.of(A, B), g.getRanking());
    }

    // ---------- FR-8.4: final results ----------

    private static final class FakeTime implements InstantSource {
        Instant now = Instant.parse("2026-12-04T10:00:00Z");

        @Override
        public Instant instant() {
            return now;
        }

        void pass(long seconds) {
            now = now.plusSeconds(seconds);
        }
    }

    @ParameterizedTest
    @EnumSource(GameDifficulty.class)
    void theResultHoldsOrderDurationAndDifficulty(GameDifficulty level) {
        GameState g = GameState.forDifficulty(ALL.subList(0, 2),
                firstSeat(), level);
        FakeTime time = new FakeTime();
        g.useTimeSource(time);
        time.pass(754);

        g.sendToFinish(almostFinished(g, A, 3));
        GameResult result = g.getResult().orElseThrow();

        assertEquals(List.of(A, B), result.ranking());
        assertEquals(level, result.difficulty());
        assertEquals(Duration.ofSeconds(754), result.duration());
        assertEquals(time.now, result.completedAt());
        assertThrows(UnsupportedOperationException.class,
                () -> result.ranking().add(C));
    }

    @Test
    void pausedTimeIsNotCountedAndTheClockStopsWithTheGame() {
        GameState g = game(2);
        FakeTime time = new FakeTime();
        g.useTimeSource(time);

        time.pass(60);
        g.pauseClock();
        time.pass(500);
        assertEquals(Duration.ofSeconds(60), g.getElapsedTime());
        g.resumeClock();
        time.pass(30);

        g.sendToFinish(almostFinished(g, A, 3));
        time.pass(1000);

        assertEquals(Duration.ofSeconds(90), g.getElapsedTime());
        assertEquals(Duration.ofSeconds(90),
                g.getResult().orElseThrow().duration());
    }

    @Test
    void theGameOverListenerRunsExactlyOnce() {
        GameState g = game(3);
        List<GameResult> received = new ArrayList<>();
        g.addGameOverListener(received::add);

        g.sendToFinish(almostFinished(g, A, 3));
        assertTrue(received.isEmpty(), "one finisher of three");

        g.sendToFinish(almostFinished(g, B, 3));
        assertEquals(1, received.size());
        assertEquals(g.getResult().orElseThrow(), received.get(0));

        Piece c = piece(g, C, 0);
        place(g, c, 20);
        assertThrows(IllegalStateException.class,
                () -> g.moveBackward(c, 3));
        assertEquals(1, received.size());
        assertThrows(IllegalArgumentException.class,
                () -> g.addGameOverListener(null));
    }

    // ---------- failing game-over listeners ----------

    @Test
    void aThrowingListenerDoesNotInterruptTheFinalMove() {
        GameState g = game(2);
        g.addGameOverListener(result -> {
            throw new IllegalStateException("listener failed");
        });
        Piece last = almostFinished(g, A, 4);
        g.recordRoll(A, 4);

        Outcome outcome = assertDoesNotThrow(() -> g.movePiece(A, last));

        assertEquals(Outcome.TURN_PASSED, outcome);
        assertTrue(last.isFinished());
        assertTrue(g.isGameOver());
        assertEquals(List.of(A, B), g.getRanking());
        assertEquals(List.of(A, B),
                g.getResult().orElseThrow().ranking());
        assertEquals(last, g.getLastMoveResult().orElseThrow().piece());
        assertFalse(g.isAwaitingRoll());
        assertFalse(g.isAwaitingMove());
        assertEquals(0, g.getPendingRoll());
    }

    @Test
    void laterListenersStillRunAndTheFailureIsReported() {
        GameState g = game(2);
        List<String> calls = new ArrayList<>();
        UncheckedIOException failure = new UncheckedIOException(
                new IOException("history file is read-only"));
        g.addGameOverListener(result -> calls.add("first"));
        g.addGameOverListener(result -> {
            calls.add("failing");
            throw failure;
        });
        g.addGameOverListener(result -> {
            assertEquals(List.of(A, B), result.ranking());
            calls.add("last");
        });

        g.sendToFinish(almostFinished(g, A, 3));

        assertEquals(List.of("first", "failing", "last"), calls);
        assertEquals(1, g.getGameOverListenerErrors().size());
        assertSame(failure, g.getGameOverListenerErrors().get(0));
    }

    @Test
    void everyFailureIsKeptInOrderAndListenersRunOnlyOnce() {
        GameState g = game(2);
        List<String> calls = new ArrayList<>();
        for (String name : List.of("one", "two")) {
            g.addGameOverListener(result -> {
                calls.add(name);
                throw new IllegalStateException(name);
            });
        }
        Piece last = almostFinished(g, A, 3);

        g.sendToFinish(last);
        assertThrows(IllegalArgumentException.class,
                () -> g.sendToFinish(last));

        assertEquals(List.of("one", "two"), calls);
        assertEquals(List.of("one", "two"), g.getGameOverListenerErrors()
                .stream().map(Throwable::getMessage).toList());
        assertThrows(UnsupportedOperationException.class,
                () -> g.getGameOverListenerErrors().clear());
    }

    @Test
    void noFailuresAreReportedWhenEveryListenerSucceeds() {
        GameState g = game(2);
        g.addGameOverListener(result -> { });

        assertTrue(g.getGameOverListenerErrors().isEmpty());
        g.sendToFinish(almostFinished(g, A, 3));

        assertTrue(g.getGameOverListenerErrors().isEmpty());
    }

    @Test
    void anIncompleteResultCannotBeCreated() {
        assertThrows(IllegalArgumentException.class,
                () -> new GameResult(List.of(A), GameDifficulty.EASY,
                        Duration.ZERO, Instant.EPOCH));
        assertThrows(IllegalArgumentException.class,
                () -> new GameResult(null, GameDifficulty.EASY,
                        Duration.ZERO, Instant.EPOCH));
    }

    // ---------- the ranking tracker on its own ----------

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    void theLastRemainingPlayerAlwaysReceivesTheLastPosition(int count) {
        List<PlayerEntry> players = ALL.subList(0, count);
        RankingTracker tracker = new RankingTracker(players);

        for (int i = count - 1; i >= 1; i--) {
            assertFalse(tracker.isGameOver());
            assertTrue(tracker.complete(players.get(i)));
            assertFalse(tracker.complete(players.get(i)), "repeated");
        }

        assertTrue(tracker.isGameOver());
        assertEquals(count, tracker.getRanking().size());
        assertEquals(OptionalInt.of(count), tracker.positionOf(A));
        assertFalse(tracker.complete(A), "already over");
    }

    @Test
    void theTrackerRejectsUnknownPlayers() {
        RankingTracker tracker = new RankingTracker(ALL.subList(0, 2));

        assertThrows(IllegalArgumentException.class,
                () -> tracker.complete(D));
    }

    // ---------- complete games played to the end ----------

    @ParameterizedTest
    @CsvSource({"2,EASY", "3,EASY", "4,EASY", "2,MEDIUM", "4,MEDIUM",
            "3,HARD", "4,HARD"})
    void randomGamesAlwaysEndWithAFullRanking(int count,
                                              GameDifficulty level) {
        for (int seed = 1; seed <= 3; seed++) {
            Random random = new Random(seed * 31L + count);
            GameState g = GameState.forDifficulty(ALL.subList(0, count),
                    random, level);
            int turns = 0;

            while (!g.isGameOver() && turns++ < 200_000) {
                PlayerEntry p = g.getActivePlayer();
                assertFalse(g.hasFinished(p), "finished player got a turn");
                int steps = 1 + random.nextInt(6);
                if (level == GameDifficulty.EASY) {
                    g.recordRoll(p, steps);
                } else {
                    int top = level == GameDifficulty.MEDIUM ? 3 : 6;
                    g.recordAdvancedRoll(p, steps, 1 + random.nextInt(top));
                }
                if (g.isAwaitingMove()) {
                    List<Piece> legal = g.getSelectablePieces();
                    g.movePiece(p, legal.get(random.nextInt(legal.size())));
                }
            }

            assertTrue(g.isGameOver(), "game " + seed + " did not end");
            assertEquals(count, new HashSet<>(g.getRanking()).size());
            for (int i = 0; i < count - 1; i++) {
                assertTrue(g.hasFinished(g.getRanking().get(i)));
            }
            assertFalse(g.hasFinished(g.getRanking().get(count - 1)));
        }
    }
}
