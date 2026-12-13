package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Random;

import org.junit.jupiter.api.Test;
import java.util.List;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;

/**
 * Tests surprise event probabilities and selection.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public class SurpriseEventTest {

    private SurpriseEvent selectAt(int value) {
        Random fixedRandom = new Random() {
            @Override
            public int nextInt(int bound) {
                assertEquals(100, bound);
                return value;
            }
        };

        return new SurpriseEventSelector(fixedRandom)
                .selectEvent();
    }

    @Test
    void totalProbabilityIs100() {
        int total = Arrays.stream(SurpriseEvent.values())
                .mapToInt(SurpriseEvent::getProbability)
                .sum();

        assertEquals(100, total);
    }

    @Test
    void selectsDirectToFinish() {
        assertEquals(SurpriseEvent.DIRECT_TO_FINISH,
                selectAt(0));
        assertEquals(SurpriseEvent.DIRECT_TO_FINISH,
                selectAt(9));
    }

    @Test
    void selectsOpponentBackward() {
        assertEquals(SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                selectAt(10));
        assertEquals(SurpriseEvent.MOVE_OPPONENT_BACKWARD,
                selectAt(19));
    }

    @Test
    void selectsReturnToCastle() {
        assertEquals(SurpriseEvent.RETURN_TO_CASTLE,
                selectAt(20));
        assertEquals(SurpriseEvent.RETURN_TO_CASTLE,
                selectAt(29));
    }

    @Test
    void selectsBackwardThree() {
        assertEquals(SurpriseEvent.MOVE_BACKWARD_THREE,
                selectAt(30));
        assertEquals(SurpriseEvent.MOVE_BACKWARD_THREE,
                selectAt(59));
    }

    @Test
    void selectsSkipNextTurn() {
        assertEquals(SurpriseEvent.SKIP_NEXT_TURN,
                selectAt(60));
        assertEquals(SurpriseEvent.SKIP_NEXT_TURN,
                selectAt(89));
    }

    @Test
    void selectsUltraBoostBonusTurn() {
        assertEquals(SurpriseEvent.ULTRABOOST_BONUS_TURN,
                selectAt(90));
        assertEquals(SurpriseEvent.ULTRABOOST_BONUS_TURN,
                selectAt(99));
    }

    @Test
    void rejectsNullRandom() {
        assertThrows(NullPointerException.class,
                () -> new SurpriseEventSelector(null));
    }

    @Test
    void everyPossibleValueSelectsAnEvent() {
        for (int value = 0; value < 100; value++) {
            assertNotNull(selectAt(value));
        }
    }

    @Test
    void selectionMatchesRequiredDistribution() {
        int[] counts = new int[6];

        for (int value = 0; value < 100; value++) {
            SurpriseEvent event = selectAt(value);
            counts[event.ordinal()]++;
        }

        assertArrayEquals(
                new int[]{10, 10, 10, 30, 30, 10},
                counts);
    }
    @Test
    void directToFinishMovesPieceToFinalSquare() {

        PlayerEntry red =
                new PlayerEntry("Player 1", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Player 2", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);

        piece.moveTo(5, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result =
                handler.applyDirectToFinish(piece);

        assertTrue(piece.isFinished());

        assertEquals(
                game.getFinishSteps(PlayerColor.RED),
                result.toProgress());

        assertFalse(result.isCapture());
    }
    @Test
    void returnToCastleResetsPiecePosition() {

        PlayerEntry red =
                new PlayerEntry("Player 1", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Player 2", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);
        piece.moveTo(12, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result =
                handler.applyReturnToCastle(piece);

        assertTrue(piece.isInCastle());
        assertEquals(Piece.State.CASTLE, piece.getState());
        assertEquals(-1, piece.getProgress());
        assertEquals(12, result.fromProgress());
        assertEquals(-1, result.toProgress());
        assertFalse(result.isCapture());
    }

    @Test
    void cannotReturnPieceAlreadyInCastle() {

        PlayerEntry red =
                new PlayerEntry("Player 1", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Player 2", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyReturnToCastle(piece));
    }
    @Test
    void backwardSurpriseMovesExactlyThreeSteps() {

        GameState game = new GameState(
                List.of(
                    new PlayerEntry("Red", PlayerColor.RED),
                    new PlayerEntry("Green", PlayerColor.GREEN)
                ),
                new Random(42));

        Piece piece = game.getPieces(PlayerColor.RED).get(0);
        piece.moveTo(20, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result = handler.applyBackwardThree(piece);

        assertEquals(17, piece.getProgress());
        assertEquals(20, result.fromProgress());
        assertEquals(17, result.toProgress());
        assertFalse(result.isCapture());
    }

    @Test
    void backwardSurpriseStopsAtStartSquare() {

        GameState game = new GameState(
                List.of(
                    new PlayerEntry("Red", PlayerColor.RED),
                    new PlayerEntry("Green", PlayerColor.GREEN)
                ),
                new Random(42));

        Piece piece = game.getPieces(PlayerColor.RED).get(0);
        piece.moveTo(2, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        handler.applyBackwardThree(piece);

        assertEquals(0, piece.getProgress());
        assertFalse(piece.isInCastle());
    }

    @Test
    void backwardSurpriseStopsBeforeDoubleBlock() {

        GameState game = new GameState(
                List.of(
                    new PlayerEntry("Red", PlayerColor.RED),
                    new PlayerEntry("Blue", PlayerColor.BLUE)
                ),
                new Random(42));

        Piece red = game.getPieces(PlayerColor.RED).get(0);
        Piece blue1 = game.getPieces(PlayerColor.BLUE).get(0);
        Piece blue2 = game.getPieces(PlayerColor.BLUE).get(1);

        red.moveTo(6, Piece.State.TRACK);

        var blockCell = game.getBoardCellAt(
                PlayerColor.RED, 3).orElseThrow();

        int blueProgress = game.getBoardTopology()
                .getPlayerPath(PlayerColor.BLUE)
                .indexOf(blockCell);

        assertTrue(blueProgress >= 0);

        blue1.moveTo(blueProgress, Piece.State.TRACK);
        blue2.moveTo(blueProgress, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result = handler.applyBackwardThree(red);

        assertEquals(4, red.getProgress());
        assertFalse(result.isCapture());
        assertFalse(blue1.isInCastle());
        assertFalse(blue2.isInCastle());
    }

    @Test
    void backwardSurpriseCapturesSingleOpponent() {

        GameState game = new GameState(
                List.of(
                    new PlayerEntry("Red", PlayerColor.RED),
                    new PlayerEntry("Green", PlayerColor.GREEN)
                ),
                new Random(42));

        Piece red = game.getPieces(PlayerColor.RED).get(0);
        Piece green = game.getPieces(PlayerColor.GREEN).get(0);

        EasyBoard board = new EasyBoard();

        int target = java.util.stream.IntStream
                .rangeClosed(14, 40)
                .filter(i -> !game.isProtectedSquare(
                        board.getSharedTrackCell(i)))
                .findFirst()
                .orElseThrow();

        red.moveTo(target + 3, Piece.State.TRACK);
        green.moveTo(target - 13, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        MoveResult result = handler.applyBackwardThree(red);

        assertEquals(target, red.getProgress());
        assertTrue(green.isInCastle());
        assertTrue(result.isCapture());
        assertEquals(green, result.captured().orElseThrow());
    }
    @Test
    void opponentBackwardRoundsDiceResultUp() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        Piece opponent = game.getPieces(blue).get(0);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        int[] expected = {1, 1, 2, 2, 3, 3};

        for (int dice = 1; dice <= 6; dice++) {

            opponent.moveTo(20, Piece.State.TRACK);

            handler.applyOpponentBackward(
                    red, opponent, dice);

            assertEquals(
                    20 - expected[dice - 1],
                    opponent.getProgress());
        }
    }

    @Test
    void noMovableOpponentsCancelsSurprise() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertTrue(
                handler.getMovableOpponentPieces(red).isEmpty());
    }

    @Test
    void onlyEligibleOpponentPiecesCanBeSelected() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        Piece own = game.getPieces(red).get(0);
        Piece opponent = game.getPieces(blue).get(0);
        Piece finished = game.getPieces(blue).get(1);
        Piece atStart = game.getPieces(blue).get(2);

        own.moveTo(10, Piece.State.TRACK);
        opponent.moveTo(20, Piece.State.TRACK);

        finished.moveTo(
                game.getFinishSteps(PlayerColor.BLUE),
                Piece.State.FINISHED);

        atStart.moveTo(0, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertEquals(
                List.of(opponent),
                handler.getMovableOpponentPieces(red));

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyOpponentBackward(red, own, 3));

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyOpponentBackward(
                        red, finished, 3));
    }

    @Test
    void opponentBackwardRejectsInvalidDiceValues() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        Piece opponent = game.getPieces(blue).get(0);
        opponent.moveTo(20, Piece.State.TRACK);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyOpponentBackward(
                        red, opponent, 0));

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyOpponentBackward(
                        red, opponent, 7));

        assertEquals(20, opponent.getProgress());
    }
    @Test
    void skipSurpriseSkipsNextTurnOnlyOnce() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        Random firstPlayer = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };

        GameState game = new GameState(
                List.of(red, blue), firstPlayer);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        handler.applySkipNextTurn(red);

        assertTrue(game.mustSkipNextTurn(red));

        game.recordRoll(red, 2);
        assertEquals(blue, game.getActivePlayer());

        game.recordRoll(blue, 2);

        // Red loses the next turn.
        assertEquals(blue, game.getActivePlayer());
        assertFalse(game.mustSkipNextTurn(red));

        game.recordRoll(blue, 2);

        // Red can play again.
        assertEquals(red, game.getActivePlayer());
    }

    @Test
    void skipSurpriseDoesNotAccumulate() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        Random firstPlayer = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };

        GameState game = new GameState(
                List.of(red, blue), firstPlayer);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        handler.applySkipNextTurn(red);
        handler.applySkipNextTurn(red);

        game.recordRoll(red, 2);
        game.recordRoll(blue, 2);

        assertEquals(blue, game.getActivePlayer());

        game.recordRoll(blue, 2);

        assertEquals(red, game.getActivePlayer());
        assertFalse(game.mustSkipNextTurn(red));
    }
    @Test
    void skipSurpriseCancelsEarnedBonusRoll() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        Random firstPlayer = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };

        GameState game = new GameState(
                List.of(red, blue), firstPlayer);

        Piece piece = game.getPieces(red).get(0);

        game.recordRoll(red, 6);

        assertEquals(
                TurnRollRules.Outcome.BONUS_ROLL,
                game.movePiece(red, piece));

        assertEquals(red, game.getActivePlayer());
        assertEquals(1, game.getConsecutiveSixes());

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        handler.applySkipNextTurn(red);

        assertEquals(blue, game.getActivePlayer());
        assertEquals(0, game.getConsecutiveSixes());
        assertTrue(game.mustSkipNextTurn(red));
        assertTrue(game.isAwaitingRoll());

        game.recordRoll(blue, 2);

        assertEquals(blue, game.getActivePlayer());
        assertFalse(game.mustSkipNextTurn(red));
    }

    @Test
    void skipSurpriseCancelsPendingBonusAfterMovement() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        Random firstPlayer = new Random() {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        };

        GameState game = new GameState(
                List.of(red, blue), firstPlayer);

        Piece piece = game.getPieces(red).get(0);

        game.recordRoll(red, 6);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        handler.applySkipNextTurn(red);

        assertTrue(game.isAwaitingMove());

        assertEquals(
                TurnRollRules.Outcome.TURN_PASSED,
                game.movePiece(red, piece));

        assertEquals(blue, game.getActivePlayer());
        assertEquals(0, game.getConsecutiveSixes());
        assertTrue(game.mustSkipNextTurn(red));
        assertFalse(piece.isInCastle());
    }
    @Test
    void ultraBoostSurpriseSixDoesNotIncreaseCounter() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        TurnManager manager = new TurnManager(
                List.of(red, blue), new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });

        TurnRollRules rules = new TurnRollRules(manager);

        assertEquals(
                TurnRollRules.Outcome.BONUS_ROLL,
                rules.recordUltraBoostSurpriseRoll(
                        red, 6, false));

        assertEquals(0, rules.getConsecutiveSixes());
        assertEquals(red, rules.getActivePlayer());
    }

    @Test
    void ultraBoostSurpriseDoesNotResetCounter() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        TurnManager manager = new TurnManager(
                List.of(red, blue), new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });

        TurnRollRules rules = new TurnRollRules(manager);

        rules.recordRoll(red, 6, false);

        assertEquals(1, rules.getConsecutiveSixes());

        assertEquals(
                TurnRollRules.Outcome.MOVE_REQUIRED,
                rules.recordUltraBoostSurpriseRoll(
                        red, 3, true));

        assertEquals(1, rules.getConsecutiveSixes());
    }

    @Test
    void ultraBoostSurpriseIsAllowedAfterTwoSixes() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        TurnManager manager = new TurnManager(
                List.of(red, blue), new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });

        TurnRollRules rules = new TurnRollRules(manager);

        rules.recordRoll(red, 6, false);
        rules.recordRoll(red, 6, false);

        assertEquals(2, rules.getConsecutiveSixes());

        assertEquals(
                TurnRollRules.Outcome.MOVE_REQUIRED,
                rules.recordUltraBoostSurpriseRoll(
                        red, 6, true));

        assertEquals(2, rules.getConsecutiveSixes());

        rules.completeMove(red);

        assertEquals(
                TurnRollRules.Outcome.THIRD_SIX_FORFEIT,
                rules.recordRoll(red, 6, false));
    }
    @Test
    void ultraBoostSurpriseWorksInMediumAndHard() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            PlayerEntry red =
                    new PlayerEntry("Red", PlayerColor.RED);

            PlayerEntry blue =
                    new PlayerEntry("Blue", PlayerColor.BLUE);

            Random firstPlayer = new Random() {
                @Override
                public int nextInt(int bound) {
                    return 0;
                }
            };

            GameState game = GameState.forDifficulty(
                    List.of(red, blue),
                    firstPlayer, difficulty);

            Piece piece = game.getPieces(red).get(0);
            piece.moveTo(5, Piece.State.TRACK);

            SurpriseEventHandler handler =
                    new SurpriseEventHandler(game);

            assertEquals(
                    TurnRollRules.Outcome.MOVE_REQUIRED,
                    handler.applyUltraBoostBonusTurn(red, 2, 6));

            assertTrue(
                    game.getSelectablePieces().contains(piece));

            game.movePiece(red, piece);

            assertEquals(15, piece.getProgress());
            assertEquals(difficulty, game.getDifficulty());
            assertEquals(0, game.getPendingRoll());
        }
    }

    @Test
    void regularMediumRollStillRejectsUltraBoostValue() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        assertThrows(IllegalArgumentException.class,
                () -> game.recordAdvancedRoll(
                        game.getActivePlayer(), 2, 6));
    }

    @Test
    void easyDifficultyRejectsUltraBoostSurprise() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertThrows(IllegalStateException.class,
                () -> handler.applyUltraBoostBonusTurn(
                        game.getActivePlayer(), 2, 6));
    }
    @Test
    void detectsSurpriseSquaresInMediumAndHard() {

        for (GameDifficulty difficulty : List.of(
                GameDifficulty.MEDIUM,
                GameDifficulty.HARD)) {

            GameBoardTopology topology =
                    new GameBoardTopology(difficulty);

            assertFalse(topology.getSurpriseSquares().isEmpty());

            for (var cell : topology.getSurpriseSquares()) {

                assertTrue(
                        SurpriseSquareResolver.atCell(
                                topology, cell));

                assertTrue(topology.isProtectedSquare(cell));
            }
        }
    }

    @Test
    void easyBoardHasNoSurpriseSquares() {

        GameBoardTopology topology =
                new GameBoardTopology(GameDifficulty.EASY);

        for (var cell : topology.getPlayerPath(PlayerColor.RED)) {

            assertFalse(
                    SurpriseSquareResolver.atCell(
                            topology, cell));
        }
    }

    @Test
    void actualLandingTriggersSurpriseDetection() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        Piece piece = game.getPieces(red).get(0);

        var path = game.getBoardTopology()
                .getPlayerPath(PlayerColor.RED);

        int target = java.util.stream.IntStream
                .rangeClosed(1, game.getEntrySteps(PlayerColor.RED))
                .filter(i -> SurpriseSquareResolver.atCell(
                        game.getBoardTopology(), path.get(i)))
                .findFirst()
                .orElseThrow();

        piece.moveTo(target - 1, Piece.State.TRACK);

        MoveResult move = game.moveForward(piece, 1);

        assertEquals(target, piece.getProgress());

        assertTrue(
                SurpriseSquareResolver.isSurpriseLanding(
                        game, move));
    }

    @Test
    void zeroMovementDoesNotRetriggerSurprise() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.HARD);

        Piece piece = game.getPieces(red).get(0);

        var path = game.getBoardTopology()
                .getPlayerPath(PlayerColor.RED);

        int target = java.util.stream.IntStream
                .rangeClosed(1, game.getEntrySteps(PlayerColor.RED))
                .filter(i -> SurpriseSquareResolver.atCell(
                        game.getBoardTopology(), path.get(i)))
                .findFirst()
                .orElseThrow();

        piece.moveTo(target, Piece.State.TRACK);

        assertTrue(
                SurpriseSquareResolver.forPiece(game, piece));

        MoveResult move = game.moveBackward(piece, 0);

        assertFalse(
                SurpriseSquareResolver.isSurpriseLanding(
                        game, move));
    } 
    @Test
    void landingResolutionKeepsOriginalPlayerActive() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });

        Piece piece = game.getPieces(red).get(0);
        piece.moveTo(5, Piece.State.TRACK);

        game.recordRoll(red, 2);

        MoveResult move = game.movePieceForLanding(red, piece);

        assertEquals(7, move.toProgress());
        assertEquals(red, game.getActivePlayer());
        assertTrue(game.isResolvingLanding());
        assertFalse(game.isAwaitingRoll());
        assertFalse(game.isAwaitingMove());
        assertEquals(0, game.getPendingRoll());

        assertThrows(IllegalStateException.class,
                () -> game.recordRoll(red, 2));

        assertEquals(
                TurnRollRules.Outcome.TURN_PASSED,
                game.finishLanding(red));

        assertEquals(blue, game.getActivePlayer());
        assertFalse(game.isResolvingLanding());
    }

    @Test
    void landingResolutionPreservesEarnedBonusRoll() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });

        Piece piece = game.getPieces(red).get(0);

        game.recordRoll(red, 6);
        game.movePieceForLanding(red, piece);

        assertTrue(game.isResolvingLanding());
        assertEquals(1, game.getConsecutiveSixes());

        assertEquals(
                TurnRollRules.Outcome.BONUS_ROLL,
                game.finishLanding(red));

        assertEquals(red, game.getActivePlayer());
        assertTrue(game.isAwaitingRoll());
        assertEquals(1, game.getConsecutiveSixes());
    }

    @Test
    void skipDuringLandingCancelsBonusBeforeTurnEnds() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random() {
                    @Override
                    public int nextInt(int bound) {
                        return 0;
                    }
                });

        Piece piece = game.getPieces(red).get(0);

        game.recordRoll(red, 6);
        game.movePieceForLanding(red, piece);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        handler.applySkipNextTurn(red);

        assertEquals(red, game.getActivePlayer());
        assertTrue(game.isResolvingLanding());

        assertEquals(
                TurnRollRules.Outcome.TURN_PASSED,
                game.finishLanding(red));

        assertEquals(blue, game.getActivePlayer());
        assertTrue(game.mustSkipNextTurn(red));
        assertEquals(0, game.getConsecutiveSixes());
    }
    @Test
    void ultraBoostSurpriseStartsDuringLanding() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);
        piece.moveTo(5, Piece.State.TRACK);

        game.recordAdvancedRoll(player, 2, 2);
        game.movePieceForLanding(player, piece);

        assertEquals(7, piece.getProgress());
        assertTrue(game.isResolvingLanding());

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertEquals(
                TurnRollRules.Outcome.MOVE_REQUIRED,
                handler.applyUltraBoostBonusTurn(
                        player, 2, 6));

        assertEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingMove());
        assertFalse(game.isResolvingLanding());

        game.movePieceForLanding(player, piece);

        assertEquals(17, piece.getProgress());

        assertEquals(
                TurnRollRules.Outcome.TURN_PASSED,
                game.finishLanding(player));
    }

    @Test
    void ultraBoostWithoutLegalMoveFinishesTurn() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.MEDIUM);

        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);
        piece.moveTo(5, Piece.State.TRACK);

        game.recordAdvancedRoll(player, 2, 2);
        game.movePieceForLanding(player, piece);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertEquals(
                TurnRollRules.Outcome.TURN_PASSED,
                handler.applyUltraBoostBonusTurn(
                        player, 2, 1));

        assertNotEquals(player, game.getActivePlayer());
        assertTrue(game.isAwaitingRoll());
        assertEquals(7, piece.getProgress());
        assertEquals(0, game.getPendingRoll());
    }

    @Test
    void immediateUltraBoostPreservesEarnedBonusAndSixCounter() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        TurnManager manager = new TurnManager(
                List.of(red, blue), new Random(42));

        PlayerEntry player = manager.getActivePlayer();

        TurnRollRules rules = new TurnRollRules(manager);

        rules.recordRoll(player, 6, false);
        rules.recordRoll(player, 6, true);

        rules.beginLandingResolution(player);

        assertEquals(2, rules.getConsecutiveSixes());

        assertEquals(
                TurnRollRules.Outcome.MOVE_REQUIRED,
                rules.recordUltraBoostSurpriseRoll(
                        player, 3, true));

        assertEquals(2, rules.getConsecutiveSixes());

        rules.beginLandingResolution(player);

        assertEquals(
                TurnRollRules.Outcome.BONUS_ROLL,
                rules.completeLandingResolution(player));

        assertEquals(
                TurnRollRules.Outcome.THIRD_SIX_FORFEIT,
                rules.recordRoll(player, 6, false));
    }

    @Test
    void invalidUltraBoostRollPreservesLandingState() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = GameState.forDifficulty(
                List.of(red, blue),
                new Random(42),
                GameDifficulty.HARD);

        PlayerEntry player = game.getActivePlayer();

        Piece piece = game.getPieces(player).get(0);
        piece.moveTo(5, Piece.State.TRACK);

        game.recordAdvancedRoll(player, 2, 2);
        game.movePieceForLanding(player, piece);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertThrows(IllegalArgumentException.class,
                () -> handler.applyUltraBoostBonusTurn(
                        player, 2, 7));

        assertTrue(game.isResolvingLanding());
        assertEquals(player, game.getActivePlayer());
        assertEquals(7, piece.getProgress());
    }
    @Test
    void ultraBoostWithoutMovePreservesAvailableBonus() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        TurnManager manager = new TurnManager(
                List.of(red, blue), new Random(42));

        PlayerEntry player = manager.getActivePlayer();

        TurnRollRules rules = new TurnRollRules(manager);

        rules.recordRoll(player, 6, true);

        rules.beginLandingResolution(player);

        assertEquals(
                TurnRollRules.Outcome.BONUS_ROLL,
                rules.recordUltraBoostSurpriseRoll(
                        player, 2, false));

        assertTrue(rules.isAwaitingRoll());
        assertFalse(rules.isResolvingLanding());

        assertEquals(player, rules.getActivePlayer());
        assertEquals(1, rules.getConsecutiveSixes());
    }
    @Test
    void opponentHomePathPieceCannotBeSelected() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        Piece trackPiece = game.getPieces(blue).get(0);
        Piece homePiece = game.getPieces(blue).get(1);

        trackPiece.moveTo(20, Piece.State.TRACK);

        homePiece.moveTo(
                game.getFinishSteps(PlayerColor.BLUE) - 2,
                Piece.State.HOME_PATH);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertEquals(
                List.of(trackPiece),
                handler.getMovableOpponentPieces(red));
    }
    @Test
    void opponentHomePathPieceCannotBeMovedBackward() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        Piece homePiece = game.getPieces(blue).get(0);

        int originalProgress =
                game.getFinishSteps(PlayerColor.BLUE) - 2;

        homePiece.moveTo(
                originalProgress, Piece.State.HOME_PATH);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertThrows(
                IllegalArgumentException.class,
                () -> handler.applyOpponentBackward(
                        red, homePiece, 6));

        assertEquals(
                originalProgress, homePiece.getProgress());

        assertEquals(
                Piece.State.HOME_PATH, homePiece.getState());
    }
    @Test
    void onlyHomePathOpponentsCancelsSurprise() {

        PlayerEntry red =
                new PlayerEntry("Red", PlayerColor.RED);

        PlayerEntry blue =
                new PlayerEntry("Blue", PlayerColor.BLUE);

        GameState game = new GameState(
                List.of(red, blue), new Random(42));

        Piece homePiece = game.getPieces(blue).get(0);

        homePiece.moveTo(
                game.getFinishSteps(PlayerColor.BLUE) - 1,
                Piece.State.HOME_PATH);

        SurpriseEventHandler handler =
                new SurpriseEventHandler(game);

        assertTrue(
                handler.getMovableOpponentPieces(red).isEmpty());
    }
}