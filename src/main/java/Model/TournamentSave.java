package Model;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import Model.GameSetup.PlayerEntry;
import Model.TournamentSession.Checkpoint;
import Model.TournamentSession.Phase;

/**
 * A resumable tournament, independent of the regular Continue Game slot.
 * The checkpoint contains championship metadata and completed rounds;
 * the optional board snapshot contains the current, unfinished round.
 * Only stable, ordinary-game roll checkpoints can be captured.
 */
public record TournamentSave(
        Checkpoint checkpoint,
        TurnTimerOption turnTimer,
        GameSnapshot activeRoundSnapshot,
        Instant savedAt) {

    public TournamentSave {
        if (checkpoint == null || turnTimer == null || savedAt == null) {
            throw new IllegalArgumentException("Incomplete tournament save.");
        }

        // Rebuild the tournament to validate round numbers, results and phase.
        TournamentSession tournament = TournamentSession.restore(checkpoint);
        checkpoint = tournament.createCheckpoint();
        if (checkpoint.phase() == Phase.PLAYING) {
            if (activeRoundSnapshot == null) {
                throw new IllegalArgumentException("The active round is missing.");
            }
            if (activeRoundSnapshot.difficulty() != checkpoint.difficulty()
                    || !samePlayers(checkpoint.players(), activeRoundSnapshot.players())
                    || activeRoundSnapshot.turnTimerSeconds() != turnTimer.getSeconds()) {
                throw new IllegalArgumentException(
                        "The active round does not match the tournament setup.");
            }
            // Use the existing board validator, including pieces and turn state.
            GameState.restore(activeRoundSnapshot);
        } else if (activeRoundSnapshot != null) {
            throw new IllegalArgumentException("There is no active round between rounds.");
        }
    }

    /** Capture only when the controller has settled all animations and effects. */
    public static TournamentSave captureActive(TournamentSession tournament,
            TurnTimerOption timer, GameState game, Instant savedAt) {
        if (tournament == null || game == null) {
            throw new IllegalArgumentException("Tournament and active game are required.");
        }
        if (tournament.getPhase() != Phase.PLAYING
                || !game.isSaveCheckpoint() || game.isPendingSurpriseUltraBoost()) {
            throw new IllegalStateException("Wait until the active round is ready to roll.");
        }
        return new TournamentSave(tournament.createCheckpoint(), timer,
                game.createSnapshot(), savedAt);
    }

    /** Retains results and the timer selection without starting a new match. */
    public static TournamentSave captureBetweenRounds(TournamentSession tournament,
            TurnTimerOption timer, Instant savedAt) {
        if (tournament == null) {
            throw new IllegalArgumentException("Tournament is required.");
        }
        if (tournament.getPhase() != Phase.BETWEEN_ROUNDS) {
            throw new IllegalStateException("The tournament is not between rounds.");
        }
        return new TournamentSave(tournament.createCheckpoint(), timer, null, savedAt);
    }

    public TournamentSession restoreTournament() {
        return TournamentSession.restore(checkpoint);
    }

    public Optional<GameState> restoreActiveRound() {
        return Optional.ofNullable(activeRoundSnapshot).map(GameState::restore);
    }

    /** The one-based active or upcoming round number. */
    public int nextRoundNumber() {
        return checkpoint.rounds().size() + 1;
    }

    /** Identity, seating order AND avatar choices must agree with the board. */
    private static boolean samePlayers(List<PlayerEntry> expected, List<PlayerEntry> actual) {
        if (expected.size() != actual.size()) return false;
        for (int i = 0; i < expected.size(); i++) {
            PlayerEntry first = expected.get(i);
            PlayerEntry second = actual.get(i);
            if (!first.equals(second) || first.avatar() != second.avatar()) return false;
        }
        return true;
    }
}
