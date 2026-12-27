package Model;

import java.time.Instant;
import java.util.UUID;

/**
 * A resumable 2v2 match with a stable save-slot ID and timestamp.
 * The checkpoint is the sole source of truth for board and team data.
 */
public record TeamBattleSave(UUID id, TeamBattleCheckpoint checkpoint, Instant savedAt) {
    public TeamBattleSave {
        if (id == null || checkpoint == null || savedAt == null) {
            throw new IllegalArgumentException("Incomplete Team Battle save.");
        }
        // Reject invalid or already completed matches before writing a slot.
        GameState.restoreTeamBattle(checkpoint);
    }

    /** Capture a settled game; the controller supplies the same ID on subsequent saves. */
    public static TeamBattleSave capture(UUID id, GameState game, Instant savedAt) {
        if (game == null) throw new IllegalArgumentException("Team Battle game is missing.");
        if (!game.isTeamBattleSaveCheckpoint()) {
            throw new IllegalStateException("Wait until Team Battle is ready to roll.");
        }
        return new TeamBattleSave(id, game.createTeamBattleCheckpoint(), savedAt);
    }

    public GameState restoreGame() {
        return GameState.restoreTeamBattle(checkpoint);
    }

    public GameDifficulty difficulty() {
        return checkpoint.board().difficulty();
    }

    public TurnTimerOption turnTimer() {
        return TurnTimerOption.fromSeconds(checkpoint.board().turnTimerSeconds());
    }
}
