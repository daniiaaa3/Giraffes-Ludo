package Model;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Random;

import Model.GameSetup.PlayerAvatar;
import Model.GameSetup.PlayerColor;
import Model.GameSetup.PlayerEntry;
import Model.TurnRollRules.Outcome;

/** Model-level checks shared by JUnit and a no-JUnit smoke runner. */
final class SoloModelChecks {
    private SoloModelChecks() {}

    static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    static SoloMatch match(GameDifficulty board, SoloDifficulty skill) {
        return SoloMatch.create("Dania", PlayerColor.RED, PlayerAvatar.PANDA, board, skill);
    }

    static void configuration() {
        for (PlayerColor color : PlayerColor.values()) {
            SoloMatch match = SoloMatch.create("  Dania  ", color, PlayerAvatar.PANDA,
                    GameDifficulty.HARD, SoloDifficulty.EXPERT);
            check(match.human().name().equals("Dania"), "Trim nickname");
            check(match.opponent().color() != color, "Distinct colours");
            check(match.opponent().avatar() == PlayerAvatar.GIRAFFE, "Gigi portrait");
            check(match.isOpponent(match.opponent()), "Explicit bot identity");
            check(!match.isOpponent(match.human()), "Human identity");
            GameState state = match.newGame(new Random(5), TurnTimerOption.SECONDS_60);
            check(state.getDifficulty() == GameDifficulty.HARD, "Board difficulty");
            check(state.getTurnTimerSeconds() == 60, "Timer configuration");
        }
        try {
            SoloMatch.create(" gIgI ", PlayerColor.RED, null, GameDifficulty.EASY, SoloDifficulty.EXPERT);
            throw new AssertionError("Reserved solo opponent nickname accepted");
        } catch (IllegalArgumentException expected) {}
        check(new GameSetup().validate(List.of(new PlayerEntry("Gigi", PlayerColor.RED),
                new PlayerEntry("Human", PlayerColor.BLUE))).size() == 2, "Multiplayer nicknames unchanged");
    }

    static void legalMoves() {
        int evaluated = 0;
        for (GameDifficulty board : GameDifficulty.values()) {
            for (SoloDifficulty skill : SoloDifficulty.values()) {
                Random dice = new Random(913 + board.ordinal() * 19 + skill.ordinal());
                SoloMatch match = match(board, skill);
                GameState game = match.newGame(new Random(31), TurnTimerOption.OFF);
                GigiOpponent gigi = new GigiOpponent(skill, new Random(4));
                check(gigi.chooseMove(game).isEmpty(), "No choice before rolling");
                for (int i = 0; i < 500 && !game.isGameOver(); i++) {
                    PlayerEntry player = game.getActivePlayer();
                    int steps = dice.nextInt(6) + 1;
                    Outcome outcome = board == GameDifficulty.EASY
                            ? game.recordRoll(player, steps)
                            : game.recordAdvancedRoll(player, steps,
                                dice.nextInt(board == GameDifficulty.MEDIUM ? 3 : 6) + 1);
                    if (outcome != Outcome.MOVE_REQUIRED) {
                        check(gigi.chooseMove(game).isEmpty(), "No action without legal move");
                        continue;
                    }
                    List<MoveCandidate> before = game.getMoveCandidates();
                    int roll = game.getPendingRoll();
                    GigiOpponent.Decision move = gigi.chooseMove(game).orElseThrow();
                    check(game.getSelectablePieces().contains(move.piece()), "Selected only a legal piece");
                    check(before.equals(game.getMoveCandidates()), "Decision leaves candidate state intact");
                    check(game.getPendingRoll() == roll && game.getActivePlayer().equals(player),
                            "Decision cannot change dice or active player");
                    game.movePiece(player, move.piece());
                    evaluated++;
                }
            }
        }
        check(evaluated > 100, "Exercised numerous real decisions");
        System.out.println("Legal model decisions verified: " + evaluated);
    }

    static void priorities() {
        GameState game = match(GameDifficulty.EASY, SoloDifficulty.EXPERT)
                .newGame(new Random(42), TurnTimerOption.OFF);
        PlayerEntry active = game.getActivePlayer();
        Piece regular = game.getPieces(active).get(0);
        Piece nearFinish = game.getPieces(active).get(1);
        game.placeAt(regular, 10);
        game.placeAt(nearFinish, game.getFinishSteps(active.color()) - 3);
        check(game.recordRoll(active, 3) == Outcome.MOVE_REQUIRED, "Finish available");
        for (SoloDifficulty skill : List.of(SoloDifficulty.INTERMEDIATE, SoloDifficulty.EXPERT)) {
            check(new GigiOpponent(skill, new Random(1)).chooseMove(game).orElseThrow().piece() == nearFinish,
                    "Prioritize reaching home");
        }
        check(new GigiOpponent(SoloDifficulty.BEGINNER, new Random() {
            @Override public int nextInt(int bound) { return bound - 1; }
        }).chooseMove(game).orElseThrow().piece() == game.getSelectablePieces().get(game.getSelectablePieces().size()-1),
            "Beginner uses random legal choice");
        check(new GigiOpponent(SoloDifficulty.EXPERT, new Random(1)).chooseBackwardTarget(List.of()).isEmpty(),
            "No backward target when none allowed");
    }

    static void capturesAndBlocks() {
        SoloMatch match = match(GameDifficulty.EASY, SoloDifficulty.EXPERT);
        for (boolean doubleBlock : List.of(false, true)) {
            GameState game = match.newGame(new Random(42), TurnTimerOption.OFF);
            PlayerEntry active = game.getActivePlayer();
            PlayerEntry opposing = game.getPlayers().stream().filter(p -> !p.equals(active)).findFirst().orElseThrow();
            var path = game.getBoardTopology().getPlayerPath(active.color());
            var oppositePath = game.getBoardTopology().getPlayerPath(opposing.color());
            int target = java.util.stream.IntStream.range(4, game.getEntrySteps(active.color()))
                    .filter(i -> !game.isProtectedSquare(path.get(i)))
                    .filter(i -> oppositePath.indexOf(path.get(i)) > 0
                        && oppositePath.indexOf(path.get(i)) < game.getEntrySteps(opposing.color()))
                    .findFirst().orElseThrow();
            Piece mover = game.getPieces(active).get(0);
            Piece victim = game.getPieces(opposing).get(0);
            game.placeAt(mover, target - 3);
            game.placeAt(victim, oppositePath.indexOf(path.get(target)));
            if (doubleBlock) game.placeAt(game.getPieces(opposing).get(1), victim.getProgress());
            Outcome outcome = game.recordRoll(active, 3);
            GigiOpponent gigi = new GigiOpponent(SoloDifficulty.EXPERT, new Random(5));
            if (outcome == Outcome.MOVE_REQUIRED) {
                var choice = gigi.chooseMove(game).orElseThrow();
                check(choice.piece() == mover, "Only legal moving piece");
                game.movePiece(active, choice.piece());
                if (doubleBlock) {
                    check(mover.getProgress() < target, "Cannot land on opponent double block");
                    check(!victim.isInCastle(), "Double block cannot be captured");
                } else {
                    check(victim.isInCastle(), "Real capture returns opponent to castle");
                }
            } else {
                check(doubleBlock && gigi.chooseMove(game).isEmpty(), "Blocked piece cannot move illegally");
            }
        }
    }

    static void questions() {
        for (QuestionDifficulty difficulty : QuestionDifficulty.values()) {
            check(SoloDifficulty.BEGINNER.correctAnswerChance(difficulty)
                    < SoloDifficulty.INTERMEDIATE.correctAnswerChance(difficulty), "Beginner knowledge");
            check(SoloDifficulty.INTERMEDIATE.correctAnswerChance(difficulty)
                    < SoloDifficulty.EXPERT.correctAnswerChance(difficulty), "Expert knowledge");
            for (int correct = 0; correct < 4; correct++) {
                Question question = new Question("q", "Question?", difficulty, List.of("A", "B", "C", "D"), correct, "Test");
                for (SoloDifficulty skill : SoloDifficulty.values()) {
                    GigiOpponent right = new GigiOpponent(skill, new Random() {
                        @Override public int nextInt(int bound) { return 0; }
                    });
                    GigiOpponent wrong = new GigiOpponent(skill, new Random() {
                        @Override public int nextInt(int bound) { return bound - 1; }
                    });
                    check(right.chooseAnswer(question) == correct, "Correct answer selection");
                    int answer = wrong.chooseAnswer(question);
                    check(answer >= 0 && answer < 4 && answer != correct, "Incorrect answer is a valid alternative");
                }
            }
        }
    }

    static void persistence(Path file) throws Exception {
        SoloMatchRepository repo = new SoloMatchRepository(file);
        check(repo.load().isEmpty() && repo.history().isEmpty(), "Empty store");
        SoloMatch match = match(GameDifficulty.MEDIUM, SoloDifficulty.INTERMEDIATE);
        GameState game = match.newGame(new Random(42), TurnTimerOption.SECONDS_60);
        game.pauseClock();
        GameSnapshot snapshot = game.createSnapshot();
        Instant now = Instant.parse("2026-12-25T12:00:00Z");
        repo.save(match, snapshot, now);
        SoloMatchRepository reopened = new SoloMatchRepository(file);
        SoloMatchRepository.SavedMatch saved = reopened.load().orElseThrow();
        check(saved.match().equals(match), "Match metadata restored");
        check(saved.match().human().avatar() == PlayerAvatar.PANDA, "Human avatar saved");
        check(saved.savedAt().equals(now), "Save timestamp restored");
        check(saved.snapshot().equals(snapshot), "Board, turns, clock, positions preserved");
        check(GameState.restore(saved.snapshot()).getDifficulty() == match.board(), "Playable restored state");
        SoloMatch other = SoloMatch.create("Other", PlayerColor.GREEN, null, GameDifficulty.MEDIUM, SoloDifficulty.EXPERT);
        try {
            repo.save(other, snapshot, now);
            throw new AssertionError("Mismatched checkpoint accepted");
        } catch (IllegalArgumentException expected) {}
        GameResult win = new GameResult(match.players(), match.board(), Duration.ofSeconds(77), now);
        repo.complete(match, win);
        repo.complete(match, win);
        check(repo.history().size() == 1, "Idempotent result");
        check(repo.history().get(0).won(), "Human win");
        check(repo.load().isEmpty(), "Completed save removed");
        GameState otherGame = other.newGame(new Random(3), TurnTimerOption.OFF);
        repo.save(other, otherGame.createSnapshot(), now);
        repo.complete(match, win);
        check(repo.load().orElseThrow().match().id().equals(other.id()), "Other save preserved");
        GameResult loss = new GameResult(List.of(other.opponent(), other.human()), other.board(),
                Duration.ofSeconds(61), now.plusSeconds(1));
        repo.complete(other, loss);
        check(repo.history().size() == 2 && !repo.history().get(0).won(), "Loss recorded separately");
        try {
            repo.save(match, snapshot, now);
            throw new AssertionError("Completed match saved again");
        } catch (java.io.IOException expected) {}
        SoloMatch third = match(GameDifficulty.HARD, SoloDifficulty.EXPERT);
        repo.save(third, third.newGame(new Random(8), TurnTimerOption.OFF).createSnapshot(), now);
        try (var conn = DriverManager.getConnection("jdbc:sqlite:" + file);
             var stmt = conn.createStatement()) {
            stmt.executeUpdate("UPDATE solo_save SET snapshot='broken'");
        }
        try {
            repo.load();
            throw new AssertionError("Damaged save accepted");
        } catch (java.io.IOException expected) {}
        check(repo.history().size() == 2, "Corruption does not erase history");
    }

    public static void main(String[] args) throws Exception {
        configuration();
        legalMoves();
        priorities();
        capturesAndBlocks();
        questions();
        Path temp = Files.createTempDirectory(Path.of("."), "solo-check-");
        Path db = temp.resolve("solo.db").toAbsolutePath();
        try {
            persistence(db);
        } finally {
            Files.deleteIfExists(db);
            Files.deleteIfExists(temp);
        }
        System.out.println("All solo model checks passed.");
    }
}
