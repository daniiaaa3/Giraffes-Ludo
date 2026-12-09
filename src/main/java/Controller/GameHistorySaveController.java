package Controller;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.function.Consumer;

import Model.GameState;
import Model.GameHistoryRepository;

/**
 * Connects game completion to automatic history saving.
 *
 * MVC Component: Controller
 * SRS Requirements: FR-9.1, FR-9.7
 * User Story: US-10
 * Iteration: 3
 * Developer: Yara Jaber
 */
public final class GameHistorySaveController {

    private GameHistorySaveController() {
    }

    /**
     * Registers automatic saving for a new game.
     * Only officially completed games are saved.
     */
    public static void register(
            GameState state,
            GameHistoryRepository repository,
            Consumer<RuntimeException> onFailure) {

        Objects.requireNonNull(state);
        Objects.requireNonNull(repository);
        Objects.requireNonNull(onFailure);

        state.addGameOverListener(result -> {

            try {

                repository.save(result);

            } catch (IOException ex) {

                UncheckedIOException failure =
                        new UncheckedIOException(
                                "Unable to save game history.", ex);

                onFailure.accept(failure);
                throw failure;

            } catch (SecurityException ex) {

                onFailure.accept(ex);
                throw ex;
            }
        });
    }
}