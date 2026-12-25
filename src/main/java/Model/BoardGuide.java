package Model;

import java.util.List;
import java.util.Optional;

import Model.EasyBoard.BoardCell;
import Model.GameSetup.PlayerColor;

/**
 * Provides contextual explanations of board cells.
 * Does not modify the game state.
 *
 * MVC Component: Model
 * Feature: Interactive Smart Board
 */
public final class BoardGuide {

    private BoardGuide() {
    }

    public enum Kind {

        SAFE,
        QUESTION,
        SURPRISE,
        DOUBLE_BLOCK,
        CASTLE,
        START,
        HOME_PATH,
        FINISH
    }

    public record GuideInfo(
            Kind kind,
            String title,
            String description) {
    }

    public static Optional<GuideInfo> describe(
            GameState game, BoardCell cell) {

        if (game == null || cell == null) {

            return Optional.empty();
        }

        GameBoardTopology topology =
                game.getBoardTopology();

        int size = topology.getBoardSize();

        if (cell.row() < 0 || cell.row() >= size
                || cell.col() < 0 || cell.col() >= size) {

            return Optional.empty();
        }

        var positions =
                DoubleBlockGameAdapter.getBoardPositions(game);

        // Detect a live Double Block using existing rules.
        for (PlayerColor color : PlayerColor.values()) {

            if (DoubleBlockRules.hasDoubleBlock(
                    positions, color, cell)) {

                return info(
                        Kind.DOUBLE_BLOCK,
                        "Double Block",
                        "Two or more pieces of the same player "
                        + "form a block. Opponents cannot "
                        + "cross or land on this square.");
            }
        }

        GameDifficulty questionLevel =
                topology.getQuestionSquares().get(cell);

        if (questionLevel != null) {

            int steps = QuestionEffect.calculateSteps(
                    QuestionDifficulty.valueOf(
                            questionLevel.name()),
                    true);

            return info(
                    Kind.QUESTION,
                    questionLevel.name() + " Question",
                    "Landing here triggers a question. "
                    + "Correct answer: +" + steps
                    + " steps. Incorrect answer: -" + steps
                    + " steps, subject to movement rules.");
        }

        if (topology.getSurpriseSquares().contains(cell)) {

            return info(
                    Kind.SURPRISE,
                    "Surprise Square",
                    "Landing here triggers a random surprise "
                    + "event. It may help or challenge you. "
                    + "This square is protected from capture.");
        }

        if (topology.getSafeSquares().contains(cell)) {

            return info(
                    Kind.SAFE,
                    "Safe Square",
                    "Pieces on this square are protected "
                    + "from enemy capture.");
        }

        for (PlayerColor color : PlayerColor.values()) {

            List<BoardCell> path =
                    topology.getPlayerPath(color);

            if (path.get(0).equals(cell)) {

                return info(
                        Kind.START,
                        "Starting Square",
                        "Your piece enters the board here "
                        + "after a successful castle release.");
            }

            if (path.get(path.size() - 1).equals(cell)) {

                return info(
                        Kind.FINISH,
                        "Finish",
                        "Reach this square with an exact move "
                        + "to complete the piece's journey.");
            }

            int entry = topology.getEntrySteps(color);

            if (path.subList(entry + 1, path.size())
                    .contains(cell)) {

                return info(
                        Kind.HOME_PATH,
                        "Home Path",
                        "The final path belongs to its player. "
                        + "Opponent pieces cannot enter it.");
            }
        }

        if (isCastle(cell, size)) {

            return info(
                    Kind.CASTLE,
                    "Castle",
                    "Pieces begin here. Roll a 6 on the Steps "
                    + "die to release a piece when its "
                    + "starting square allows it.");
        }

        return Optional.empty();
    }

    private static boolean isCastle(
            BoardCell cell, int size) {

        int inset = (size - 15) / 2;

        int row = cell.row() - inset;
        int col = cell.col() - inset;

        boolean castleRow =
                (row >= 0 && row <= 5)
                || (row >= 9 && row <= 14);

        boolean castleCol =
                (col >= 0 && col <= 5)
                || (col >= 9 && col <= 14);

        return castleRow && castleCol;
    }

    private static Optional<GuideInfo> info(
            Kind kind,
            String title,
            String description) {

        return Optional.of(
                new GuideInfo(kind, title, description));
    }
}