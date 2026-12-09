package Controller;

import java.io.IOException;
import java.util.Objects;

import Model.GameHistoryRepository;
import View.GameHistoryView;

/**
 * Loads history and handles navigation and refresh.
 * MVC Component: Controller
 * SRS: FR-9.4, FR-9.5 | US-10 | Iteration 3
 * Developer: Yara Jaber
 */
public final class GameHistoryController {
    private final GameHistoryView view;
    private final GameHistoryRepository repository;

    public GameHistoryController(GameHistoryView view,
            GameHistoryRepository repository, Runnable onBack) {
        this.view = Objects.requireNonNull(view);
        this.repository = Objects.requireNonNull(repository);
        Objects.requireNonNull(onBack);
        view.getBackButton().setOnAction(event -> onBack.run());
        view.getRefreshButton().setOnAction(event -> refresh());
        refresh();
    }

    private void refresh() {
        try {
            view.setRecords(repository.loadAll());
        } catch (IOException | SecurityException ex) {
            view.showError("Game history could not be read. Check the CSV file and try again.");
            System.getLogger(GameHistoryController.class.getName()).log(
                    System.Logger.Level.WARNING, "Unable to read game history", ex);
        }
    }
}
