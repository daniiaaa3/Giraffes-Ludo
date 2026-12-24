package Model;

import java.util.HashSet;
import java.util.Set;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerEntry;
import Model.Piece.State;

/**
 * The objectives the seven challenges are built from. Each one only counts
 * what the challenger really does in the match; opponents' actions are
 * ignored and every real event is counted at most once.
 */
public final class ChallengeObjectives {

    private ChallengeObjectives() {
    }

    private abstract static class ForChallenger implements ChallengeObjective {
        final PlayerEntry challenger;

        ForChallenger(PlayerEntry challenger) {
            this.challenger = java.util.Objects.requireNonNull(challenger);
        }

        final boolean isChallenger(PlayerEntry player) {
            return challenger.equals(player);
        }
    }

    /** Capture {@code target} opponent pieces. */
    public static ChallengeObjective captures(
            PlayerEntry challenger, int target) {
        return new ForChallenger(challenger) {
            private int count;

            @Override
            public String label() {
                return "Captures";
            }

            @Override
            public int current() {
                return Math.min(count, target());
            }

            @Override
            public int target() {
                return target;
            }

            @Override
            public void onPieceCaptured(PlayerEntry capturer,
                    PlayerEntry victim) {
                if (isChallenger(capturer) && !isChallenger(victim)) {
                    count++;
                }
            }
        };
    }

    /** Answer {@code target} questions correctly, in total. */
    public static ChallengeObjective correctAnswers(
            PlayerEntry challenger, int target, String label) {
        return new ForChallenger(challenger) {
            private int count;

            @Override
            public String label() {
                return label;
            }

            @Override
            public int current() {
                return Math.min(count, target());
            }

            @Override
            public int target() {
                return target;
            }

            @Override
            public void onQuestionAnswered(PlayerEntry player,
                    boolean correct) {
                if (isChallenger(player) && correct) {
                    count++;
                }
            }
        };
    }

    /** Answer {@code target} questions correctly in a row. */
    public static ChallengeObjective answerStreak(
            PlayerEntry challenger, int target) {
        return new ForChallenger(challenger) {
            private int streak;

            @Override
            public String label() {
                return "Streak";
            }

            @Override
            public int current() {
                return Math.min(streak, target());
            }

            @Override
            public int target() {
                return target;
            }

            @Override
            public void onQuestionAnswered(PlayerEntry player,
                    boolean correct) {
                if (!isChallenger(player)) {
                    return;
                }
                streak = correct ? streak + 1 : 0;
            }
        };
    }

    /**
     * Land {@code target} different pieces on protected squares. A piece
     * only counts once, even if it lands on protection again.
     */
    public static ChallengeObjective safeLandings(PlayerEntry challenger,
            GameState state, int target) {
        java.util.Objects.requireNonNull(state, "A game state is required.");
        return new ForChallenger(challenger) {
            private final Set<Integer> landedPieces = new HashSet<>();

            @Override
            public String label() {
                return "Safe landings";
            }

            @Override
            public int current() {
                return Math.min(landedPieces.size(), target());
            }

            @Override
            public int target() {
                return target;
            }

            @Override
            public void onPieceLanded(PlayerEntry mover, Piece piece) {
                if (piece.getColor() != challenger.color()
                        || piece.getState() != State.TRACK) {
                    return;
                }
                state.getBoardCell(piece)
                        .filter(state::isProtectedSquare)
                        .ifPresent(cell -> landedPieces.add(piece.getId()));
            }
        };
    }

    /** Hold a legal Double Block of two of the challenger's pieces. */
    public static ChallengeObjective doubleBlock(PlayerEntry challenger,
            GameState state) {
        java.util.Objects.requireNonNull(state, "A game state is required.");
        return new ForChallenger(challenger) {
            private boolean achieved;

            @Override
            public String label() {
                return "Double Block";
            }

            @Override
            public int current() {
                return achieved ? 1 : 0;
            }

            @Override
            public int target() {
                return 1;
            }

            @Override
            public void evaluate() {
                if (!achieved) {
                    achieved = hasBlock();
                }
            }

            /**
             * Only pieces on the main track count; castle, home path and
             * finished pieces can never form a Double Block.
             */
            private boolean hasBlock() {
                var cells = new HashSet<BoardCell>();
                for (Piece piece : state.getPieces(challenger)) {
                    if (piece.getState() != State.TRACK) {
                        continue;
                    }
                    BoardCell cell = state.getBoardCell(piece).orElse(null);
                    if (cell != null && !cells.add(cell)) {
                        return true;
                    }
                }
                return false;
            }

            @Override
            public void onEffectsSettled() {
                evaluate();
            }
        };
    }

    /** Bring one piece onto its home path (or beyond, to the finish). */
    public static ChallengeObjective homePath(PlayerEntry challenger,
            GameState state) {
        java.util.Objects.requireNonNull(state, "A game state is required.");
        return new ForChallenger(challenger) {
            private boolean achieved;

            @Override
            public String label() {
                return "Piece on home path";
            }

            @Override
            public int current() {
                return achieved ? 1 : 0;
            }

            @Override
            public int target() {
                return 1;
            }

            @Override
            public void evaluate() {
                if (achieved) {
                    return;
                }
                for (Piece piece : state.getPieces(challenger)) {
                    if (piece.getState() == State.HOME_PATH
                            || piece.getState() == State.FINISHED) {
                        achieved = true;
                        return;
                    }
                }
            }

            @Override
            public void onEffectsSettled() {
                evaluate();
            }
        };
    }
}
