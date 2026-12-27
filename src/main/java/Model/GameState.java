package Model;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

/**
 * State and rules for one Ludo match.
 * Iteration 2: supports Easy, Medium and Hard board geometry.
 * The existing turn, movement, capture and backward-movement logic is retained.
 */
public class GameState {

    private static final System.Logger LOG =
            System.getLogger(GameState.class.getName());

    private final EasyBoard board;
    private final GameBoardTopology topology;
    private final CastleReleaseRules castleRules;
    private final TurnManager turnManager;
    private final TurnRollRules rules;
    // Null for all existing game modes. Only the team factory supplies rules.
    private final TeamBattleRules teamBattleRules;

    private final Map<PlayerColor, List<Piece>> pieces =
            new EnumMap<>(PlayerColor.class);
    private final Map<PlayerColor, Integer> entrySteps =
            new EnumMap<>(PlayerColor.class);
    private final Set<BoardCell> fixedProtectedSquares = new HashSet<>();
    private final ProtectedSquares additionalProtection;

    // The ordinary Steps die is kept separate from the Boost/UltraBoost result.
    // TurnRollRules must only ever see the ordinary 1..6 value.
    private int pendingRoll = 0;
    private int pendingSpecialDie = 0; // 0 means legacy / Easy roll
    private boolean pendingUltraBoostSurprise = false;
    private MoveResult lastMove;

    // Completion and rankings (FR-8.1 - FR-8.4, FR-6.7).
    private final RankingTracker ranking;
    private final List<Consumer<GameResult>> gameOverListeners =
            new ArrayList<>();
    private final List<RuntimeException> gameOverListenerErrors =
            new ArrayList<>();
    private InstantSource timeSource = InstantSource.system();
    private GameClock clock;
    private GameResult result;
    private TeamBattleRules.Team winningTeam;
    // Snapshot of control at the start of a deferred landing.
    private boolean landingWasAssist;

    /** Existing Iteration 1 constructor: an ordinary Easy match. */
    public GameState(List<PlayerEntry> players, Random random) {
        this(players, random, ProtectedSquares.none());
    }

    /** Existing Iteration 1 constructor with additional protected squares. */
    public GameState(List<PlayerEntry> players, Random random,
            ProtectedSquares additionalProtection) {
        this(new EasyBoard(), new TurnManager(players, random),
                additionalProtection);
    }

    /** Existing constructor used by older tests and integration code. */
    public GameState(EasyBoard board, TurnManager turnManager) {
        this(board, turnManager, ProtectedSquares.none());
    }

    /** Existing constructor: preserves custom EasyBoard test doubles. */
    public GameState(EasyBoard board, TurnManager turnManager,
            ProtectedSquares additionalProtection) {
        this(board, createEasyTopology(board), turnManager,
                additionalProtection);
    }

    /**
     * Iteration 2 factory: explicitly creates a match for the chosen level.
     * A named factory avoids ambiguous old constructor calls using null.
     */
    public static GameState forDifficulty(List<PlayerEntry> players,
            Random random, GameDifficulty difficulty) {
        if (difficulty == null) {
            throw new IllegalArgumentException("Difficulty cannot be null.");
        }
        if (difficulty == GameDifficulty.EASY) {
            return new GameState(players, random);
        }
        return new GameState(new EasyBoard(),
                new GameBoardTopology(difficulty),
                new TurnManager(players, random), ProtectedSquares.none());
    }
    /**
     * Creates a local multiplayer match using a saved custom board.
     */
    public static GameState forCustomBoard(
            List<PlayerEntry> players,
            Random random,
            CustomBoardDefinition customBoard) {

        if (customBoard == null) {
            throw new IllegalArgumentException(
                    "Custom board is required.");
        }

        EasyBoard board = new EasyBoard();

        GameBoardTopology topology = new GameBoardTopology(
                customBoard.difficulty(),
                board,
                new FixedSpecialSquarePlacementStrategy(
                        customBoard.placement()));

        return new GameState(
                board,
                topology,
                new TurnManager(players, random),
                ProtectedSquares.none());
    }

    /**
     * Team Battle factory. The UI must opt in explicitly; ordinary factories
     * retain the standard individual turn and ranking rules.
     */
    public static GameState forTeamBattle(TeamBattleRules teams,
            Random random, GameDifficulty difficulty) {
        if (teams == null || difficulty == null) {
            throw new IllegalArgumentException("Teams and difficulty are required.");
        }
        EasyBoard board = new EasyBoard();
        GameBoardTopology topology = difficulty == GameDifficulty.EASY
                ? createEasyTopology(board) : new GameBoardTopology(difficulty);
        return new GameState(board, topology,
                new TurnManager(teams.getTurnOrder(), random),
                ProtectedSquares.none(), teams);
    }

    public Optional<TeamBattleRules> getTeamBattleRules() {
        return Optional.ofNullable(teamBattleRules);
    }

    public Optional<TeamBattleRules.Team> getWinningTeam() {
        return Optional.ofNullable(winningTeam);
    }

    public int getFinishedPieceCount(PlayerEntry player) {
        return (int) getPieces(player).stream().filter(Piece::isFinished).count();
    }

    /** Piece owner for this actor; TurnManager still authorizes the turn. */
    public Optional<PlayerEntry> getControlledPlayer(PlayerEntry actor) {
        requireKnown(actor);
        if (teamBattleRules == null) return Optional.of(actor);
        return teamBattleRules.controlledPlayer(actor, this::getFinishedPieceCount);
    }

    public boolean isAssisting(PlayerEntry actor) {
        return teamBattleRules != null && getControlledPlayer(actor)
                .map(owner -> !owner.equals(actor)).orElse(false);
    }

    public boolean canControlPiece(PlayerEntry actor, Piece piece) {
        return piece != null && getControlledPlayer(actor)
                .map(owner -> getPieces(owner).contains(piece)).orElse(false);
    }

    /** True when the colors belong to different sides of this match. */
    public boolean areOpponents(PlayerColor first, PlayerColor second) {
        if (first == null || second == null) {
            throw new IllegalArgumentException("Player colors are required.");
        }
        if (first == second) return false;
        if (teamBattleRules == null) return true;
        PlayerEntry a = getPlayers().stream()
                .filter(p -> p.color() == first).findFirst().orElseThrow();
        PlayerEntry b = getPlayers().stream()
                .filter(p -> p.color() == second).findFirst().orElseThrow();
        return teamBattleRules.canCapture(a, b);
    }

    private static GameBoardTopology createEasyTopology(EasyBoard board) {
        if (board == null) {
            throw new IllegalArgumentException(
                    "Board, turn manager and protection cannot be null.");
        }
        return new GameBoardTopology(GameDifficulty.EASY, board);
    }

    private GameState(EasyBoard board, GameBoardTopology topology,
            TurnManager turnManager, ProtectedSquares additionalProtection) {
        this(board, topology, turnManager, additionalProtection, null);
    }

    private GameState(EasyBoard board, GameBoardTopology topology,
            TurnManager turnManager, ProtectedSquares additionalProtection,
            TeamBattleRules teamBattleRules) {
        if (board == null || topology == null || turnManager == null
                || additionalProtection == null) {
            throw new IllegalArgumentException(
                    "Board, turn manager and protection cannot be null.");
        }

        this.board = board;
        this.topology = topology;
        this.castleRules = new CastleReleaseRules(board);
        this.turnManager = turnManager;
        this.rules = new TurnRollRules(turnManager);
        this.teamBattleRules = teamBattleRules;
        this.additionalProtection = additionalProtection;
        this.ranking = new RankingTracker(turnManager.getPlayers());
        this.clock = new GameClock(timeSource);

        for (PlayerEntry player : turnManager.getPlayers()) {
            PlayerColor color = player.color();
            if (pieces.containsKey(color)) {
                throw new IllegalArgumentException(
                        "Each player must have a unique color.");
            }

            List<Piece> own = new ArrayList<>();
            for (int i = 0; i < Piece.PIECES_PER_PLAYER; i++) {
                own.add(new Piece(color, i));
            }
            pieces.put(color, List.copyOf(own));

            int entry = topology.getEntrySteps(color);
            if (topology.getDifficulty() == GameDifficulty.EASY
                    && entry != verifyAndGetEntrySteps(color)) {
                throw new IllegalStateException(
                        "Easy board path is inconsistent for " + color);
            }
            entrySteps.put(color, entry);
        }

        for (PlayerColor color : PlayerColor.values()) {
            List<BoardCell> path = topology.getPlayerPath(color);
            fixedProtectedSquares.add(path.get(0));
            fixedProtectedSquares.add(path.get(path.size() - 1));
        }
    }

    public GameDifficulty getDifficulty() {
        return topology.getDifficulty();
    }

    public GameBoardTopology getBoardTopology() {
        return topology;
    }

    public List<PlayerEntry> getPlayers() {
        return turnManager.getPlayers();
    }

    /**
     * @return how many complete turns the player has finished. A turn that
     *         is skipped by a surprise is not counted.
     */
    public int getCompletedTurns(PlayerEntry player) {
        return turnManager.getCompletedTurns(requireKnown(player));
    }

    public PlayerEntry getActivePlayer() {
        return rules.getActivePlayer();
    }

    public boolean isAwaitingRoll() {
        return !isGameOver() && rules.isAwaitingRoll();
    }

    public boolean isAwaitingMove() {
        return !isGameOver() && rules.isAwaitingMove();
    }

    public int getConsecutiveSixes() {
        return rules.getConsecutiveSixes();
    }

    public int getPendingRoll() {
        return pendingRoll;
    }

    /** Value of the pending Boost or UltraBoost die; 0 for ordinary rolls. */
    public int getPendingSpecialDie() {
        return pendingSpecialDie;
    }

    public List<Piece> getPieces(PlayerColor color) {
        List<Piece> own = color == null ? null : pieces.get(color);
        if (own == null) {
            throw new IllegalArgumentException("No player uses this color.");
        }
        return own;
    }

    public List<Piece> getPieces(PlayerEntry player) {
        return getPieces(requireKnown(player).color());
    }

    public int getEntrySteps(PlayerColor color) {
        getPieces(color);
        return entrySteps.get(color);
    }

    public int getFinishSteps(PlayerColor color) {
        getPieces(color);
        return topology.getFinishSteps(color);
    }

    public Optional<BoardCell> getBoardCell(Piece piece) {
        requireOwnedPiece(piece);
        if (piece.isInCastle()) {
            return Optional.empty();
        }
        return getBoardCellAt(piece.getColor(), piece.getProgress());
    }

    /** All movement and animation coordinates now come from the chosen board. */
    public Optional<BoardCell> getBoardCellAt(PlayerColor color, int progress) {
        getPieces(color);
        return topology.getCellAt(color, progress);
    }

    public boolean isProtectedSquare(BoardCell cell) {
        return cell != null && (
                fixedProtectedSquares.contains(cell)
                || topology.isProtectedSquare(cell)
                || additionalProtection.isProtected(cell));
    }

    public Optional<MoveResult> getLastMoveResult() {
        return Optional.ofNullable(lastMove);
    }

    public boolean canMoveBackward(Piece piece) {
        requireOwnedPiece(piece);
        return !isGameOver()
                && (piece.getState() == Piece.State.TRACK
                    || piece.getState() == Piece.State.HOME_PATH);
    }

    // ------------------------------------------------------
    // FR-8.1 - FR-8.4: completion, rankings and results
    // ------------------------------------------------------

    /**
     * @return true if a piece can be sent straight to the finish: the
     *         game is running and the piece is on the board
     * @throws IllegalArgumentException if the piece is null or foreign
     */
    public boolean canSendToFinish(Piece piece) {
        return canMoveBackward(piece);
    }

    /**
     * Entry point for the direct-to-finish surprise (FR-8.1): moves a
     * piece that is on the board to its final home square. No exact
     * number is needed and Double Blocks do not stop it. It is not a
     * dice move; completion, rankings and turn skipping follow exactly
     * as for a normal finish.
     *
     * Call it between rolls, normally after the regular move has been
     * completed and before the next roll, so that no roll is left waiting
     * for a piece that this call takes off the board.
     *
     * @param piece a piece of this game that is on the board
     * @return what the move did
     * @throws IllegalArgumentException if the piece is null, foreign, in
     *         the castle or already finished, or the game is over
     */
    public MoveResult sendToFinish(Piece piece) {
        return new DirectFinishMove(this).execute(piece);
    }

    /** @return true once all four pieces of the player are finished */
    public boolean hasFinished(PlayerEntry player) {
        return getPieces(player).stream().allMatch(Piece::isFinished);
    }

    /**
     * @return the player's 1-based finishing position, or empty while
     *         it is not decided
     */
    public OptionalInt getFinishingPosition(PlayerEntry player) {
        requireKnown(player);
        if (teamBattleRules != null) {
            if (winningTeam == null) return OptionalInt.empty();
            return OptionalInt.of(winningTeam.members().contains(player) ? 1 : 2);
        }
        return ranking.positionOf(player);
    }

    /** @return the players ranked so far, first place first */
    public List<PlayerEntry> getRanking() {
        if (teamBattleRules != null) {
            return result == null ? List.of() : result.ranking();
        }
        return ranking.getRanking();
    }

    /** @return true once all players but one have finished (FR-8.3) */
    public boolean isGameOver() {
        return teamBattleRules == null ? ranking.isGameOver() : winningTeam != null;
    }

    /** @return the final results, or empty while the game is running */
    public Optional<GameResult> getResult() {
        return Optional.ofNullable(result);
    }

    /**
     * Registers code to run exactly once, when the game ends. Register
     * before the game is over, for example to show the results or to
     * save the match.
     *
     * A listener that throws does not interrupt the final move and does
     * not stop the other listeners. The failure is logged and kept in
     * {@link #getGameOverListenerErrors}; it is not rethrown. The game
     * cannot tell whether a listener did its work, so code that saves the
     * match must report its own success and must not assume it from the
     * game having ended.
     *
     * @throws IllegalArgumentException if the listener is null
     */
    public void addGameOverListener(Consumer<GameResult> listener) {
        if (listener == null) {
            throw new IllegalArgumentException("Listener cannot be null.");
        }
        gameOverListeners.add(listener);
    }

    /**
     * Failures thrown by game-over listeners, in the order they ran, for
     * example a history file that could not be written. Check this after
     * the game ends before telling the user that anything was saved.
     *
     * @return the failures; empty if no listener threw
     */
    public List<RuntimeException> getGameOverListenerErrors() {
        return List.copyOf(gameOverListenerErrors);
    }

    /** @return playing time so far; fixed once the game is over */
    public Duration getElapsedTime() {
        return clock.elapsed();
    }

    /** Stops counting time, for example while a dialog pauses play. */
    public void pauseClock() {
        clock.pause();
    }

    /** Continues counting time after {@link #pauseClock}. */
    public void resumeClock() {
        clock.resume();
    }

    // ------------------------------------------------------
    // Assignment 7, Bonus 1: Smart Save and Resume
    // ------------------------------------------------------

    /**
     * A match can only be saved at a stable checkpoint: nobody has rolled
     * yet this step, no move is waiting for a piece choice, and no landing
     * effect (question, surprise, capture) is still being resolved.
     *
     * @return true when {@link #createSnapshot()} is allowed
     */
    public boolean isSaveCheckpoint() {
        // The ordinary save format does not yet encode team membership.
        return teamBattleRules == null && !isGameOver() && rules.isAwaitingRoll();
    }

    /** Separate save eligibility: ordinary and team save formats cannot mix. */
    public boolean isTeamBattleSaveCheckpoint() {
        return teamBattleRules != null && !isGameOver()
                && rules.isAwaitingRoll() && !pendingUltraBoostSurprise
                && teamBattleRules.winningTeam(this::getFinishedPieceCount).isEmpty();
    }

    /** Snapshot only a fully settled, unfinished team turn. */
    public TeamBattleCheckpoint createTeamBattleCheckpoint() {
        if (!isTeamBattleSaveCheckpoint()) {
            throw new IllegalStateException("Team Battle must be waiting for a dice roll.");
        }
        Map<PlayerColor, Integer> counts = new EnumMap<>(PlayerColor.class);
        for (PlayerEntry player : getPlayers()) {
            counts.put(player.color(), turnManager.getCompletedTurns(player));
        }
        return new TeamBattleCheckpoint(
                teamBattleRules.getTeam(TeamBattleRules.TeamId.A).name(),
                teamBattleRules.getTeam(TeamBattleRules.TeamId.B).name(),
                snapshotPosition(false), counts);
    }

    /**
     * Captures the complete state of this match.
     *
     * @throws IllegalStateException if the match is not at a stable
     *         checkpoint, so that no half-finished effect can be saved
     */
    public GameSnapshot createSnapshot() {
        if (!isSaveCheckpoint()) {
            throw new IllegalStateException(
                    "The game can only be saved while it waits for a dice roll.");
        }
        return snapshotPosition(false);
    }

    /**
     * Captures board appearance, even between a roll and a move or after
     * the finish. This is a read-only replay position, NOT a resumable save.
     * Turn bookkeeping is intentionally reset: a replay never executes
     * the original turn sequence or writes to the game's save slot.
     */
    public GameSnapshot captureReplayPosition() {
        return snapshotPosition(true);
    }

    /** Whether the current pending extra roll uses the surprise UltraBoost die. */
    public boolean isPendingSurpriseUltraBoost() {
        return pendingUltraBoostSurprise;
    }

    private GameSnapshot snapshotPosition(boolean replay) {
        Map<PlayerColor, List<GameSnapshot.PiecePosition>> positions =
                new EnumMap<>(PlayerColor.class);
        for (PlayerEntry player : turnManager.getPlayers()) {
            List<GameSnapshot.PiecePosition> own = new ArrayList<>();
            for (Piece piece : pieces.get(player.color())) {
                own.add(new GameSnapshot.PiecePosition(
                        piece.getState(), piece.getProgress()));
            }
            positions.put(player.color(), own);
        }
        return new GameSnapshot(
                topology.getDifficulty(),
                turnManager.getPlayers(),
                turnManager.getActiveIndex(),
                replay ? java.util.Set.of() : turnManager.getFinishedPlayers(),
                replay ? java.util.Set.of() : turnManager.getSkippedPlayers(),
                replay ? 0 : rules.getConsecutiveSixes(),
                !replay && rules.isBonusRollPending(),
                replay ? List.of() : ranking.getRanking(),
                clock.elapsed().toMillis(),
                positions,
                topology.getSafeSquares(),
                topology.getSurpriseSquares(),
                topology.getQuestionSquares(),
                replay ? 0 : turnTimerSeconds,
                replay ? 0 : turnTimerRemainingMillis);
    }

    /**
     * Rebuilds a match from a snapshot. Everything is validated, so a
     * damaged or inconsistent snapshot is rejected with an
     * {@link IllegalArgumentException} instead of producing a broken game.
     */
    public static GameState restore(GameSnapshot snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("Saved game is missing.");
        }
        try {
            return restoreChecked(snapshot, null);
        } catch (IllegalStateException | NullPointerException
                | IndexOutOfBoundsException error) {
            throw new IllegalArgumentException(
                    "The saved game is not consistent: "
                    + error.getMessage(), error);
        }
    }

    /**
     * Restore a team match with cooperative rules intact. Personal finishers
     * are deliberately not marked as finished in TurnManager or RankingTracker.
     */
    public static GameState restoreTeamBattle(TeamBattleCheckpoint checkpoint) {
        if (checkpoint == null) {
            throw new IllegalArgumentException("Saved Team Battle is missing.");
        }
        try {
            GameState game = restoreChecked(checkpoint.board(), checkpoint.rules());
            game.turnManager.restoreTeamTurnCounts(checkpoint.completedTurns());
            if (!game.isTeamBattleSaveCheckpoint()) {
                throw new IllegalArgumentException("The saved Team Battle is not resumable.");
            }
            return game;
        } catch (IllegalStateException | NullPointerException | IndexOutOfBoundsException error) {
            throw new IllegalArgumentException("The saved Team Battle is inconsistent.", error);
        }
    }

    private static GameState restoreChecked(GameSnapshot s, TeamBattleRules teams) {
        Map<BoardCell, SpecialSquarePlacementStrategy.QuestionDifficulty>
                questions = new java.util.HashMap<>();
        s.questionSquares().forEach((cell, level) -> questions.put(cell,
                SpecialSquarePlacementStrategy.QuestionDifficulty
                        .valueOf(level.name())));
        SpecialSquarePlacementStrategy.Placement placement =
                new SpecialSquarePlacementStrategy.Placement(
                        s.safeSquares(), questions, s.surpriseSquares());

        EasyBoard easy = new EasyBoard();
        GameBoardTopology topology = new GameBoardTopology(
                s.difficulty(), easy,
                new FixedSpecialSquarePlacementStrategy(placement));
        TurnManager turns = new TurnManager(s.players(), new Random());
        turns.restore(s.activeIndex(), s.finishedPlayers(),
                s.skippedPlayers());

        GameState game = new GameState(
                easy, topology, turns, ProtectedSquares.none(), teams);
        game.rules.restoreAwaitingRoll(
                s.consecutiveSixes(), s.bonusRollPending());

        for (PlayerEntry player : s.players()) {
            List<GameSnapshot.PiecePosition> saved =
                    s.pieces().get(player.color());
            List<Piece> own = game.pieces.get(player.color());
            if (saved == null || saved.size() != own.size()) {
                throw new IllegalArgumentException(
                        "Saved pieces are missing for " + player.color() + ".");
            }
            for (int i = 0; i < own.size(); i++) {
                GameSnapshot.PiecePosition position = saved.get(i);
                int progress = position.progress();
                if (progress < Piece.CASTLE_PROGRESS
                        || progress > game.getFinishSteps(player.color())) {
                    throw new IllegalArgumentException(
                            "A saved piece is outside the board.");
                }
                game.placeAt(own.get(i), progress);
                if (own.get(i).getState() != position.state()) {
                    throw new IllegalArgumentException(
                            "A saved piece state does not match its position.");
                }
            }
        }

        if (teams != null) {
            if (!s.ranking().isEmpty() || !s.finishedPlayers().isEmpty()
                    || teams.winningTeam(game::getFinishedPieceCount).isPresent()) {
                throw new IllegalArgumentException(
                        "A completed team match or individual ranking cannot be resumed.");
            }
        } else {
            for (PlayerEntry ranked : s.ranking()) {
                if (!game.hasFinished(ranked) || !game.ranking.complete(ranked)) {
                    throw new IllegalArgumentException(
                            "The saved ranking is not consistent.");
                }
            }
            if (game.isGameOver()) {
                throw new IllegalArgumentException(
                        "The saved game was already finished.");
            }
            if (!new java.util.HashSet<>(game.ranking.getRanking())
                    .equals(s.finishedPlayers())) {
                throw new IllegalArgumentException(
                        "The saved finished players do not match the ranking.");
            }
            if (s.finishedPlayers().contains(turns.getActivePlayer())) {
                throw new IllegalArgumentException(
                        "A finished player cannot be the active player.");
            }
        }
        if (s.elapsedMillis() < 0) {
            throw new IllegalArgumentException(
                    "The saved playing time is negative.");
        }
        game.clock = new GameClock(
                game.timeSource, Duration.ofMillis(s.elapsedMillis()));
        game.setTurnTimer(
                TurnTimerOption.fromSeconds(s.turnTimerSeconds()),
                s.turnTimerRemainingMillis());
        return game;
    }

    /** Replaces the time source and restarts the clock (for tests). */
    void useTimeSource(InstantSource source) {
        this.timeSource = source;
        this.clock = new GameClock(source);
    }

    public MoveResult moveBackward(Piece piece, int steps) {
        requireGameInProgress();   // FR-8.3: nothing moves after the end
        return new BackwardMove(this, steps).execute(piece);
    }


    /**
     * Applies the movement reward or penalty from a question.
     * This action does not change the active player or pending dice.
     */
    public MoveResult applyQuestionEffect(Piece piece, int movementSteps) {
        requireGameInProgress();
        if (movementSteps == 0 || movementSteps < -3 || movementSteps > 3) {
            throw new IllegalArgumentException(
                    "Question movement must be between -3 and 3, excluding 0.");
        }

        if (movementSteps < 0) {
            return moveBackward(piece, -movementSteps);
        }

        return new QuestionForwardMove(this, movementSteps).execute(piece);
    }

    /**
     * Checks whether a piece can move forward due to an effect,
     * without going beyond its finish square.
     */
    public boolean canMoveForward(Piece piece, int steps) {
        requireOwnedPiece(piece);

        return !isGameOver()
                && steps >= 0
                && (piece.getState() == Piece.State.TRACK
                    || piece.getState() == Piece.State.HOME_PATH)
                && steps <= getFinishSteps(piece.getColor())
                        - piece.getProgress();
    }

    /**
     * Moves a piece forward due to an effect without consuming a roll.
     */
    public MoveResult moveForward(Piece piece, int steps) {
        requireGameInProgress();
        return new EffectForwardMove(this, steps).execute(piece);
    }

    /**
     * Applies a signed movement effect.
     * Positive values move forward; negative values move backward.
     */
    public MoveResult moveByEffect(Piece piece, int signedSteps) {
        return signedSteps < 0
                ? moveBackward(piece, -signedSteps)
                : moveForward(piece, signedSteps);
    }



     public List<Piece> getLegalPieces(
        PlayerEntry player, int steps) {

    return getLegalPiecesWithBlocks(player, steps, 0);
     }

/**
 * FR-5.7: Prefer full moves over partial moves
 * stopped by an opponent Double Block.
 *
 * Supports normal and advanced dice.
 */
     private List<Piece> getLegalPiecesWithBlocks(
    	        PlayerEntry player, int steps, int specialDieValue) {

    	    return getLegalPiecesWithBlocks(
    	            player, steps, specialDieValue, false);
    	}

    	List<Piece> getLegalPiecesWithBlocks(
    	        PlayerEntry player, int steps,
    	        int specialDieValue, boolean ultraBoostSurprise) {

            requireKnown(player);
            requireDieValue(steps);
            Optional<PlayerEntry> controlled = getControlledPlayer(player);
            if (controlled.isEmpty()) return List.of();
            PlayerColor color = controlled.orElseThrow().color();

    	    List<Piece> fullMoves = new ArrayList<>();
    	    List<Piece> partialMoves = new ArrayList<>();

    	    for (Piece piece : pieces.get(color)) {

    	        if (!isLegalWithDice(piece, steps,
    	                specialDieValue, ultraBoostSurprise)) {
    	            continue;
    	        }

    	        if (canCompleteFullMove(piece, steps,
    	                specialDieValue, ultraBoostSurprise)) {

    	            fullMoves.add(piece);
    	            continue;
    	        }

    	        if (piece.isInCastle()) {
    	            continue;
    	        }

    	        int target = piece.getProgress()
    	                + movementDistance(
    	                        piece, steps, specialDieValue,
    	                        ultraBoostSurprise);

    	        DoubleBlockRules.MoveDecision decision =
    	                DoubleBlockGameAdapter.evaluateMovement(
    	                        this, piece, target, false);

    	        if (decision.status()
    	                == DoubleBlockRules.MoveStatus.STOP_BEFORE_BLOCK) {

    	            partialMoves.add(piece);
    	        }
    	    }

    	    if (!fullMoves.isEmpty()) {
    	        return List.copyOf(fullMoves);
    	    }

    	    return List.copyOf(partialMoves);
    	}

    public boolean hasLegalMove(PlayerEntry player, int steps) {
        return !getLegalPieces(player, steps).isEmpty();
    }

    /**
     * Preview legal moves for BOTH dice. The Steps die still controls
     * castle release and three-sixes turn rules.
     */

public List<Piece> getLegalPieces(
        PlayerEntry player, int steps, int specialDieValue) {

    requireKnown(player);
    requireDieValue(steps);
    requireAdvancedDice(specialDieValue);

    return getLegalPiecesWithBlocks(
            player, steps, specialDieValue);
}

    public boolean hasLegalMove(
            PlayerEntry player, int steps, int specialDieValue) {
        return !getLegalPieces(player, steps, specialDieValue).isEmpty();
    }

    public List<Piece> getSelectablePieces() {

        if (pendingRoll == 0) {
            return List.of();
        }

        if (pendingUltraBoostSurprise) {
            return getLegalPiecesWithBlocks(
                    getActivePlayer(),
                    pendingRoll,
                    pendingSpecialDie,
                    true);
        }

        if (pendingSpecialDie != 0) {
            return getLegalPieces(
                    getActivePlayer(),
                    pendingRoll,
                    pendingSpecialDie);
        }

        return getLegalPieces(getActivePlayer(), pendingRoll);
    }

    /**
     * Previews the destination of a selectable piece
     * without changing the current game state.
     *
     * Supports regular, Boost, UltraBoost and
     * surprise UltraBoost rolls.
     *
     * MVC Component: Model
     * Iteration: 3 - Smart Move Advisor
     *
     * @param piece the piece to preview
     * @return destination progress, or empty if not selectable
     */
    public OptionalInt previewMoveDestination(Piece piece) {

        if (piece == null || isGameOver()
                || pendingRoll == 0
                || !getSelectablePieces().contains(piece)) {

            return OptionalInt.empty();
        }

        ForwardMove move = new ForwardMove(
                this,
                getActivePlayer(),
                pendingRoll,
                pendingSpecialDie,
                pendingUltraBoostSurprise);

        return OptionalInt.of(move.destination(piece));
    }

    /**
     * Returns all legal move candidates for the
     * current pending dice roll.
     *
     * Does not modify the game state.
     */
    public List<MoveCandidate> getMoveCandidates() {

        List<MoveCandidate> candidates = new ArrayList<>();

        for (Piece piece : getSelectablePieces()) {

            OptionalInt destination =
                    previewMoveDestination(piece);

            if (destination.isPresent()) {

                candidates.add(new MoveCandidate(
                        piece,
                        piece.getProgress(),
                        destination.getAsInt()));
            }
        }

        return List.copyOf(candidates);
    }



    /**
     * Records a Medium/Hard roll without confusing movement distance
     * with the ordinary Steps die value used by TurnRollRules.
     *
     * A Boost/UltraBoost value of 1 may yield zero track movement,
     * while a Steps 6 can still release a castle piece.
     */
    public Outcome recordAdvancedRoll(
            PlayerEntry player, int steps, int specialDieValue) {
        requireGameInProgress();
        turnManager.requireActivePlayer(player);
        requireDieValue(steps);
        requireAdvancedDice(specialDieValue);

        boolean legal = hasLegalMove(player, steps, specialDieValue);
        Outcome outcome = rules.recordRoll(player, steps, legal);
        pendingRoll = outcome == Outcome.MOVE_REQUIRED ? steps : 0;
        pendingSpecialDie = outcome == Outcome.MOVE_REQUIRED
                ? specialDieValue : 0;
        pendingUltraBoostSurprise = false;
        return outcome;
    }
    public Outcome recordRoll(PlayerEntry player, int value) {
        requireGameInProgress();
        turnManager.requireActivePlayer(player);
        requireDieValue(value);

        boolean legal = hasLegalMove(player, value);
        Outcome outcome = rules.recordRoll(player, value, legal);

        pendingRoll = outcome == Outcome.MOVE_REQUIRED ? value : 0;
        pendingSpecialDie = 0;
        pendingUltraBoostSurprise = false;

        return outcome;
    }
    /** Validate a special die before changing any turn or pending state. */
    private void requireAdvancedDice(int specialDieValue) {
        if (getDifficulty() == GameDifficulty.EASY) {
            throw new IllegalStateException(
                    "Easy difficulty has no Boost/UltraBoost die.");
        }
        AdvancedDiceMovementCalculator.calculateTrackSteps(
                getDifficulty(), 1, specialDieValue);
    }

    public Outcome movePiece(PlayerEntry player, Piece piece) {
        // Team moves use the deferred path so personal completion ends the
        // current turn consistently, regardless of the API used.
        if (teamBattleRules != null) {
            movePieceForLanding(player, piece);
            return finishLanding(player);
        }
        requireGameInProgress();
        turnManager.requireActivePlayer(player);

        if (pendingRoll == 0) {
            throw new IllegalStateException(
                    "There is no roll to move with.");
        }

        if (piece == null
                || !pieces.get(player.color()).contains(piece)) {
            throw new IllegalArgumentException(
                    "You can only move your own pieces.");
        }

        ForwardMove move = new ForwardMove(
                this, player, pendingRoll,
                pendingSpecialDie,
                pendingUltraBoostSurprise);

        move.execute(piece);

        if (move.outcome() == Outcome.BONUS_ROLL
                && (isGameOver() || hasFinished(player))) {
            return Outcome.TURN_PASSED;
        }

        return move.outcome();
    }

/**
 * FR-5.6: An opponent Double Block on the start
 * square prevents a piece from leaving the castle.
 */
private boolean canReleaseWithoutOpponentBlock(
        PlayerColor color, int steps) {

    if (!castleRules.canRelease(steps, true)) {
        return false;
    }

    BoardCell startSquare =
            topology.getCellAt(color, 0).orElseThrow();

    return DoubleBlockRules.canReleaseOnStart(
            DoubleBlockGameAdapter.getBoardPositions(this),
            color,
            startSquare
    );
}


    /**
     * Legal move after both dice have been rolled. Never treat a zero
     * track-distance roll as a move; castle release is the exception.
     */
boolean isLegalWithDice(
        Piece piece, int steps, int specialDieValue) {

    return isLegalWithDice(
            piece, steps, specialDieValue, false);
}

boolean isLegalWithDice(
        Piece piece, int steps,
        int specialDieValue, boolean ultraBoostSurprise) {

    if (specialDieValue == 0) {
        return isLegal(piece, steps);
    }

    return switch (piece.getState()) {
        case FINISHED -> false;

        case CASTLE -> canReleaseWithoutOpponentBlock(
                piece.getColor(), steps);

        case TRACK, HOME_PATH -> {
            int distance = movementDistance(
                    piece, steps, specialDieValue,
                    ultraBoostSurprise);

            yield distance > 0
                    && piece.getProgress() + distance
                    <= getFinishSteps(piece.getColor());
        }
    };
}
  

    /** Distance for a selected piece, based on WHERE it begins its move. */
    int movementDistance(
            Piece piece, int steps, int specialDieValue) {

        return movementDistance(
                piece, steps, specialDieValue, false);
    }

    int movementDistance(
            Piece piece, int steps,
            int specialDieValue, boolean ultraBoostSurprise) {

        if (piece.isInCastle()) {
            return 0;
        }

        if (specialDieValue == 0) {
            return steps;
        }

        if (piece.getState() == Piece.State.HOME_PATH) {
            return AdvancedDiceMovementCalculator
                    .calculateHomeSteps(steps);
        }

        GameDifficulty diceDifficulty = ultraBoostSurprise
                ? GameDifficulty.HARD : getDifficulty();

        return AdvancedDiceMovementCalculator.calculateTrackSteps(
                diceDifficulty, steps, specialDieValue);
    }

/**
 * FR-5.7: Checks whether a piece can complete
 * its entire movement without crossing an
 * opponent's Double Block.
 *
 * Supports Easy, Medium and Hard dice.
 */
    boolean canCompleteFullMove(
            Piece piece, int steps, int specialDieValue) {

        return canCompleteFullMove(
                piece, steps, specialDieValue, false);
    }

    boolean canCompleteFullMove(
            Piece piece, int steps,
            int specialDieValue, boolean ultraBoostSurprise) {

        if (!isLegalWithDice(piece, steps,
                specialDieValue, ultraBoostSurprise)) {
            return false;
        }

        if (piece.isInCastle()) {
            return true;
        }

        int target = piece.getProgress()
                + movementDistance(
                        piece, steps, specialDieValue,
                        ultraBoostSurprise);

        DoubleBlockRules.MoveDecision decision =
                DoubleBlockGameAdapter.evaluateMovement(
                        this, piece, target, false);

        return decision.status()
                == DoubleBlockRules.MoveStatus.FULL_MOVE;
    }


    boolean isLegal(Piece piece, int steps) {
        return switch (piece.getState()) {
            case FINISHED -> false;
            case CASTLE -> canReleaseWithoutOpponentBlock(
                    piece.getColor(), steps);
            case TRACK, HOME_PATH -> piece.getProgress() + steps
                    <= getFinishSteps(piece.getColor());
        };
    }

    
    Outcome consumePendingRoll(PlayerEntry player) {

        Outcome outcome = rules.completeMove(player);

        pendingRoll = 0;
        pendingSpecialDie = 0;
        pendingUltraBoostSurprise = false;

        return outcome;
    }

    /** Release only on a six; progress zero is the selected board's start. */
    void requireReleaseOnStartSquare(PlayerColor color, int steps) {

        if (!castleRules.canRelease(steps, true)) {
            throw new IllegalStateException(
                    "Piece cannot leave the castle.");
        }

        if (topology.getDifficulty() == GameDifficulty.EASY) {

            int square = castleRules.getReleaseSquare(
                    color, steps, true);

            BoardCell expectedStart = board.getSharedTrackCell(square);

            BoardCell actualStart = topology.getCellAt(
                    color, 0).orElseThrow();

            if (!expectedStart.equals(actualStart)) {
                throw new IllegalStateException(
                        "Release square is not the start.");
            }

        } else {

            // Medium/Hard start squares are encoded in their own board paths.
            topology.getCellAt(color, 0).orElseThrow();
        }
    }


    void placeAt(Piece piece, int progress) {
        PlayerColor color = piece.getColor();
        Piece.State state;

        if (progress == Piece.CASTLE_PROGRESS) {
            state = Piece.State.CASTLE;
        } else if (progress >= getFinishSteps(color)) {
            state = Piece.State.FINISHED;
        } else if (progress > entrySteps.get(color)) {
            state = Piece.State.HOME_PATH;
        } else {
            state = Piece.State.TRACK;
        }

        piece.moveTo(progress, state);
    }
    MoveResult record(MoveResult result) {
        lastMove = result;
        updateCompletion(result.piece());
        return result;
    }
    /**
     * Returns a piece to its castle as a surprise effect.
     *
     * SRS Requirements: FR-3.6
     */
    public MoveResult returnToCastle(Piece piece) {
        return new ReturnToCastleMove(this).execute(piece);
    }

    /**
     * FR-8.1 - FR-8.3 and FR-6.7: every kind of move ends here, so a
     * piece that reaches the finish is noticed however it got there.
     */
    private void updateCompletion(Piece moved) {

        if (isGameOver() || !moved.isFinished()) {
            return;
        }
        if (teamBattleRules != null) {
            updateTeamCompletion(moved);
            return;
        }

        PlayerEntry owner = turnManager.getPlayers().stream()
                .filter(p -> p.color() == moved.getColor())
                .findFirst()
                .orElseThrow();

        if (!hasFinished(owner) || !ranking.complete(owner)) {
            return;
        }

        turnManager.markFinished(owner);

        if (isGameOver()) {

            pendingRoll = 0;
            pendingSpecialDie = 0;
            pendingUltraBoostSurprise = false;

            Instant completedAt = clock.stop();

            this.result = new GameResult(
                    ranking.getRanking(),
                    getDifficulty(),
                    clock.elapsed(),
                    completedAt);

            notifyGameOver();

        } else if (turnManager.isActivePlayer(owner)) {

            rules.endFinishedPlayersTurn();

            pendingRoll = 0;
            pendingSpecialDie = 0;
            pendingUltraBoostSurprise = false;
        }
    }

    /**
     * Individual completion does not remove a team player from rotation.
     * The same four actors keep taking turns until a team wins.
     */
    private void updateTeamCompletion(Piece moved) {
        Optional<TeamBattleRules.Team> winner =
                teamBattleRules.winningTeam(this::getFinishedPieceCount);
        if (winner.isPresent()) {
            winningTeam = winner.orElseThrow();
            pendingRoll = 0;
            pendingSpecialDie = 0;
            pendingUltraBoostSurprise = false;
            // Compatibility ordering for existing completion listeners.
            // Both winners share first place; this is not an individual ranking.
            List<PlayerEntry> order = new ArrayList<>(winningTeam.members());
            for (TeamBattleRules.Team team : teamBattleRules.getTeams()) {
                if (team.id() != winningTeam.id()) order.addAll(team.members());
            }
            Instant completedAt = clock.stop();
            result = new GameResult(order, getDifficulty(), clock.elapsed(), completedAt);
            notifyGameOver();
            return;
        }

        // A standalone effect outside deferred landing ends the actor's
        // turn on personal completion, as in ordinary games.
        PlayerEntry actor = getActivePlayer();
        if (actor.color() == moved.getColor() && hasFinished(actor)
                && !rules.isResolvingLanding()) {
            rules.endFinishedPlayersTurn();
            pendingRoll = 0;
            pendingSpecialDie = 0;
            pendingUltraBoostSurprise = false;
        }
    }

    // The game is already complete here, so one failing listener must
    // neither break the move nor hide the result from the others.
    private void notifyGameOver() {
        for (Consumer<GameResult> listener
                : List.copyOf(gameOverListeners)) {
            try {
                listener.accept(result);
            } catch (RuntimeException error) {
                gameOverListenerErrors.add(error);
                LOG.log(System.Logger.Level.ERROR,
                        "A game-over listener failed", error);
            }
        }
    }

    private void requireGameInProgress() {
        if (isGameOver()) {
            throw new IllegalStateException("The game is over.");
        }
    }


    Optional<Piece> resolveCapture(Piece mover) {

        if (mover.isInCastle() || mover.isFinished()) {
            return Optional.empty();
        }

        BoardCell landing =
                getBoardCell(mover).orElseThrow();

        Optional<Piece> target =
                findCaptureTarget(mover.getColor(), landing);

        target.ifPresent(victim ->
                victim.moveTo(
                        Piece.CASTLE_PROGRESS,
                        Piece.State.CASTLE));

        return target;
    }

    /**
     * Identifies a possible capture without moving any piece.
     */
    Optional<Piece> findCaptureTarget(
            PlayerColor moverColor, BoardCell landing) {

        if (isProtectedSquare(landing)) {
            return Optional.empty();
        }

        List<Piece> opponentsThere = new ArrayList<>();

        for (Map.Entry<PlayerColor, List<Piece>> entry
                : pieces.entrySet()) {

            if (!areOpponents(moverColor, entry.getKey())) {
                continue;
            }

            for (Piece other : entry.getValue()) {

                if (!other.isInCastle()
                        && !other.isFinished()
                        && landing.equals(
                            getBoardCell(other).orElseThrow())) {

                    opponentsThere.add(other);
                }
            }
        }

        if (opponentsThere.size() != 1) {
            return Optional.empty();
        }

        return Optional.of(opponentsThere.get(0));
    }


    /** Preserves Iteration 1 validation of the original Easy geometry. */
    private int verifyAndGetEntrySteps(PlayerColor color) {
        List<BoardCell> track = board.getSharedTrackCells();
        BoardCell arrow = board.getArrowSquare(color);
        int arrowIndex = track.indexOf(arrow);
        if (arrowIndex < 0) {
            throw new IllegalStateException(
                    color + " arrow is not on the shared track.");
        }

        List<BoardCell> home = board.getHomePathCells(color);
        if (home.size() != EasyBoard.HOME_PATH_SIZE
                || !touches(arrow, home.get(0))) {
            throw new IllegalStateException(
                    color + " home path does not start next to its arrow.");
        }
        for (int i = 1; i < home.size(); i++) {
            if (!touches(home.get(i - 1), home.get(i))) {
                throw new IllegalStateException(
                        color + " home path is not connected.");
            }
        }
        return Math.floorMod(arrowIndex - board.getStartSquare(color),
                EasyBoard.TRACK_SIZE);
    }

    private static boolean touches(BoardCell a, BoardCell b) {
        return Math.abs(a.row() - b.row())
                + Math.abs(a.col() - b.col()) == 1;
    }

    private PlayerEntry requireKnown(PlayerEntry player) {
        if (player == null || !turnManager.getPlayers().contains(player)) {
            throw new IllegalArgumentException("Unknown player.");
        }
        return player;
    }

    private void requireOwnedPiece(Piece piece) {
        if (piece == null) {
            throw new IllegalArgumentException("Piece cannot be null.");
        }
        List<Piece> own = pieces.get(piece.getColor());
        if (own == null || !own.contains(piece)) {
            throw new IllegalArgumentException(
                    "Piece does not belong to this game.");
        }
    }

    private static void requireDieValue(int value) {
        if (value < 1 || value > TurnRollRules.BONUS_VALUE) {
            throw new IllegalArgumentException(
                    "Die value must be between 1 and 6.");
        }
    }
    /**
     * Ends the active player's turn without a move (used when a turn time
     * limit runs out). The pending roll, bonus roll and six streak are
     * dropped and the turn passes through the normal turn rules, so turn
     * counting, skipped players and finished players behave as usual.
     *
     * @return the player whose turn starts next
     * @throws IllegalStateException if the game is over, it is not the
     *         player's turn, or a landing is still being resolved
     */
    public PlayerEntry forfeitTurn(PlayerEntry player) {
        requireGameInProgress();
        turnManager.requireActivePlayer(player);
        rules.forfeitActiveTurn(player);
        pendingRoll = 0;
        pendingSpecialDie = 0;
        pendingUltraBoostSurprise = false;
        return getActivePlayer();
    }

    /** @return true while the active player's extra roll is waiting */
    public boolean isBonusRollPending() {
        return rules.isBonusRollPending();
    }

    // ---- Assignment 7, Bonus 4: Smart Turn Timer settings of this match
    private int turnTimerSeconds;
    private long turnTimerRemainingMillis;

    /** @return the per-turn limit in seconds; 0 means no timer */
    public int getTurnTimerSeconds() {
        return turnTimerSeconds;
    }

    /** @return the time left on the saved countdown; 0 if none was saved */
    public long getTurnTimerRemainingMillis() {
        return turnTimerRemainingMillis;
    }

    /**
     * Chooses the per-turn limit of this match and the remaining time of the
     * current countdown (used by Save and Resume).
     */
    public void setTurnTimer(TurnTimerOption option, long remainingMillis) {
        this.turnTimerSeconds = option.getSeconds();
        this.turnTimerRemainingMillis = option.isOn()
                ? Math.max(0, Math.min(remainingMillis,
                        option.getSeconds() * 1000L))
                : 0;
    }

    public void skipNextTurn(PlayerEntry player) {
        requireGameInProgress();
        rules.skipNextTurn(player);
    }

    public boolean mustSkipNextTurn(PlayerEntry player) {
        return turnManager.mustSkipNextTurn(player);
    }
    /**
     * Records a special UltraBoost surprise roll
     * in Medium or Hard difficulty.
     *
     * SRS Requirements: FR-6.9, FR-6.10
     * Iteration: 3
     */
    public Outcome recordUltraBoostSurpriseRoll(
            PlayerEntry player, int steps, int ultraBoost) {

        requireGameInProgress();
        turnManager.requireActivePlayer(player);
        requireDieValue(steps);

        if (getDifficulty() == GameDifficulty.EASY) {
            throw new IllegalStateException(
                    "Easy difficulty has no surprise squares.");
        }

        AdvancedDiceMovementCalculator.calculateTrackSteps(
                GameDifficulty.HARD, steps, ultraBoost);

        boolean legal = !getLegalPiecesWithBlocks(
                player, steps, ultraBoost, true).isEmpty();

        Outcome outcome = rules.recordUltraBoostSurpriseRoll(
                player, steps, legal);

        pendingRoll = outcome == Outcome.MOVE_REQUIRED
                ? steps : 0;

        pendingSpecialDie = outcome == Outcome.MOVE_REQUIRED
                ? ultraBoost : 0;

        pendingUltraBoostSurprise =
                outcome == Outcome.MOVE_REQUIRED;

        return outcome;
    }
    /**
     * Moves a piece while keeping the current turn open
     * for special-square effects.
     *
     * SRS Requirements: FR-3.7, FR-6.9
     */
    public MoveResult movePieceForLanding(
            PlayerEntry player, Piece piece) {

        requireGameInProgress();
        turnManager.requireActivePlayer(player);

        if (pendingRoll == 0) {
            throw new IllegalStateException(
                    "There is no roll to move with.");
        }

        if (!canControlPiece(player, piece)) {
            throw new IllegalArgumentException(teamBattleRules == null
                    ? "You can only move your own pieces."
                    : "This piece cannot be controlled on your turn.");
        }

        ForwardMove move = new ForwardMove(
                this, player, pendingRoll,
                pendingSpecialDie,
                pendingUltraBoostSurprise,
                true);

        return move.execute(piece);
    }

    void consumePendingRollForLanding(PlayerEntry player) {

        // Record before placement: the move can finish the actor's fourth piece.
        boolean assist = isAssisting(player);
        rules.beginLandingResolution(player);
        landingWasAssist = assist;

        pendingRoll = 0;
        pendingSpecialDie = 0;
        pendingUltraBoostSurprise = false;
    }

    public boolean isResolvingLanding() {
        return !isGameOver() && rules.isResolvingLanding();
    }

    /**
     * Finishes the current turn after landing effects.
     */
    public Outcome finishLanding(PlayerEntry player) {

        requireKnown(player);

        if (isGameOver()) return Outcome.TURN_PASSED;

        if (teamBattleRules != null) {
            turnManager.requireActivePlayer(player);
            if (!rules.isResolvingLanding()) {
                throw new IllegalStateException("There is no landing to resolve.");
            }
            // Assistance starts on the actor's next scheduled turn, not an
            // extra roll during the turn that completed their own pieces.
            if (!landingWasAssist && hasFinished(player)) {
                rules.endFinishedPlayersTurn();
                return Outcome.TURN_PASSED;
            }
            return rules.completeLandingResolution(player);
        }

        if (hasFinished(player)) return Outcome.TURN_PASSED;
        return rules.completeLandingResolution(player);
    }
}
