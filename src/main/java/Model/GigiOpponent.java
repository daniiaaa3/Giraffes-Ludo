package Model;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

import Model.EasyBoard.BoardCell;
import Model.MoveRiskEvaluator.LandingEvaluation;

/**
 * Read-only computer decisions. The same real model/controller executes every
 * roll, move and effect; this class never changes a piece or chooses a die value.
 */
public final class GigiOpponent {
    private final SoloDifficulty skill;
    private final Random random;
    private final MoveRiskEvaluator evaluator = new MoveRiskEvaluator();

    public record Decision(Piece piece, String reason) {}

    public GigiOpponent(SoloDifficulty skill, Random random) {
        this.skill = Objects.requireNonNull(skill);
        this.random = Objects.requireNonNull(random);
    }

    public Optional<Decision> chooseMove(GameState state) {
        Objects.requireNonNull(state);
        if (state.isGameOver() || !state.isAwaitingMove()) return Optional.empty();
        List<Piece> legal = state.getSelectablePieces();
        if (legal.isEmpty()) return Optional.empty();
        if (skill == SoloDifficulty.BEGINNER) {
            return Optional.of(new Decision(legal.get(random.nextInt(legal.size())),
                    "Trying a legal move."));
        }
        // Only model-supplied candidates qualify, including a stop-before-block
        // or the extra UltraBoost roll from a surprise.
        List<MoveCandidate> candidates = state.getMoveCandidates();
        if (candidates.isEmpty()) {
            return Optional.of(new Decision(legal.get(0), "Taking a legal move."));
        }
        MoveCandidate chosen = null;
        String reason = "";
        int highest = Integer.MIN_VALUE;
        for (MoveCandidate candidate : candidates) {
            LandingEvaluation facts = evaluator.evaluate(state, candidate);
            boolean block = formsBlock(state, candidate);
            int score = score(state, candidate, facts, block);
            if (chosen == null || score > highest
                    || (score == highest && candidate.piece().getId() < chosen.piece().getId())) {
                chosen = candidate;
                highest = score;
                reason = explain(facts, block);
            }
        }
        return Optional.of(new Decision(chosen.piece(), reason));
    }

    private int score(GameState state, MoveCandidate move, LandingEvaluation facts, boolean block) {
        int score = Math.min(move.movementDistance(), 30);
        if (facts.finish()) score += 150;
        if (facts.capture()) score += 42;
        if (facts.castleRelease()) score += 19;
        if (facts.homePath()) score += 20;
        if (facts.protectedSquare()) score += 17;
        if (facts.surpriseSquare()) score -= 8;
        if (block) score += skill == SoloDifficulty.EXPERT ? 25 : 12;
        if (facts.captureRisk()) score -= skill == SoloDifficulty.EXPERT ? 65 : 12;
        if (skill == SoloDifficulty.EXPERT) {
            // Prefer strategic progress toward home over exposed advances.
            score += 18 * move.toProgress() / Math.max(1, state.getFinishSteps(move.piece().getColor()));
            if (facts.questionSquare()) score += 6;
            if (facts.capture() && state.getBoardCellAt(move.piece().getColor(), move.toProgress())
                    .flatMap(cell -> state.findCaptureTarget(move.piece().getColor(), cell))
                    .filter(p -> p.getProgress() > state.getEntrySteps(p.getColor()) / 2).isPresent()) {
                score += 22;
            }
            if (facts.castleRelease() && state.getPieces(state.getActivePlayer()).stream()
                    .noneMatch(p -> !p.isInCastle() && !p.isFinished())) score += 20;
        }
        return score;
    }

    private boolean formsBlock(GameState state, MoveCandidate move) {
        if (move.toProgress() >= state.getEntrySteps(move.piece().getColor())) return false;
        Optional<BoardCell> destination = state.getBoardCellAt(move.piece().getColor(), move.toProgress());
        return destination.isPresent()
                && state.getPieces(state.getActivePlayer()).stream()
                    .filter(p -> p != move.piece() && !p.isInCastle() && !p.isFinished())
                    .anyMatch(p -> state.getBoardCell(p).equals(destination));
    }

    private String explain(LandingEvaluation facts, boolean block) {
        if (facts.finish()) return "Bringing a piece home!";
        if (facts.capture()) return "Going for a capture.";
        if (block) return "Building a double block.";
        if (facts.protectedSquare()) return "Taking a protected square.";
        if (facts.homePath()) return "Moving toward home.";
        if (facts.castleRelease()) return "Releasing another piece.";
        if (!facts.captureRisk()) return "Choosing a safer route.";
        return "Advancing along the track.";
    }

    /** Choose one of the four real answers using the configured knowledge rate. */
    public int chooseAnswer(Question question) {
        Objects.requireNonNull(question);
        int correct = question.getCorrectAnswerIndex();
        if (random.nextInt(100) < skill.correctAnswerChance(question.getDifficulty())) return correct;
        int wrong = random.nextInt(3);
        return wrong >= correct ? wrong + 1 : wrong;
    }

    /** Select only among targets allowed by the existing surprise handler. */
    public Optional<Piece> chooseBackwardTarget(List<Piece> eligible) {
        Objects.requireNonNull(eligible);
        if (eligible.isEmpty()) return Optional.empty();
        if (skill == SoloDifficulty.BEGINNER) {
            return Optional.of(eligible.get(random.nextInt(eligible.size())));
        }
        return eligible.stream().max(Comparator.comparingInt(Piece::getProgress)
                .thenComparingInt(piece -> -piece.getId()));
    }
}
