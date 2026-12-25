package Controller;

import Model.ChallengeType;
import Model.GameDifficulty;
import Model.GameSetup;
import View.ChallengeSelectionView;

/**
 * Connects the Challenge Mode screen to the application: validates the
 * challenger's name with the same rules as normal game setup, then asks the
 * application to start the chosen challenge.
 *
 * MVC Component: Controller. Assignment 7 - Bonus 2 (Challenge Mode).
 */
public class ChallengeSelectionController {

    /** Starts a challenge match. */
    @FunctionalInterface
    public interface StartHandler {
        void start(ChallengeType type, GameDifficulty difficulty,
                String challengerName);
    }

    private final ChallengeSelectionView view;
    private final StartHandler onStart;
    private final GameSetup setup = new GameSetup();

    public ChallengeSelectionController(ChallengeSelectionView view,
            Runnable onBack, StartHandler onStart) {
        if (view == null || onBack == null || onStart == null) {
            throw new IllegalArgumentException(
                    "Challenge screen dependencies cannot be null.");
        }
        this.view = view;
        this.onStart = onStart;
        view.getBackButton().setOnAction(event -> onBack.run());
        for (ChallengeType type : ChallengeType.values()) {
            view.getStartButton(type).setOnAction(
                    event -> handleStart(type));
        }
        view.getNameField().textProperty().addListener(
                (observable, previous, current) -> view.clearError());
    }

    private void handleStart(ChallengeType type) {
        String name = view.getNameField().getText();
        try {
            // Same checks as the normal setup: name present, names differ.
            String cleaned = setup.validate(ChallengeType.players(name))
                    .get(0).name();
            onStart.start(type, view.getSelectedDifficulty(type), cleaned);
        } catch (IllegalArgumentException error) {
            view.showError(error.getMessage() + ".");
        }
    }
}
