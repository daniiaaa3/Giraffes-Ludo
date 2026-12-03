
package Controller;

import java.io.UncheckedIOException;
import java.util.Objects;

import Model.AdminAuthenticationService;
import Model.Question;
import Model.QuestionManagementService;
import View.QuestionEditorView;
import View.QuestionManagementView;
import javafx.scene.Scene;

/**
 * Controller for administrator Question Management.
 *
 * Iteration 3 - US-11
 *
 * Handles authorized CRUD operations,
 * editor navigation and logout.
 */
public final class QuestionManagementController {

    private final QuestionManagementView view;
    private final QuestionManagementService service;
    private final AdminAuthenticationService authentication;
    private final Runnable onLogout;

    public QuestionManagementController(
            QuestionManagementView view,
            QuestionManagementService service,
            AdminAuthenticationService authentication,
            Runnable onLogout) {

        this.view = Objects.requireNonNull(view);
        this.service = Objects.requireNonNull(service);
        this.authentication = Objects.requireNonNull(authentication);
        this.onLogout = Objects.requireNonNull(onLogout);

        requireAdmin();
        refreshQuestions();

        view.getAddButton().setOnAction(event ->
                openEditor(null));

        view.getEditButton().setOnAction(event -> {
            Question selected = view.getSelectedQuestion();

            if (selected != null) {
                openEditor(selected);
            }
        });

        view.getDeleteButton().setOnAction(event ->
                deleteSelectedQuestion());

        view.getLogoutButton().setOnAction(event -> {
            authentication.logout();
            onLogout.run();
        });
    }

    private void requireAdmin() {
        if (!authentication.isAuthenticated()) {
            throw new SecurityException(
                    "Administrator login is required.");
        }
    }

    /**
     * Reloads the question list from the Model.
     */
    public void refreshQuestions() {
        requireAdmin();
        view.setQuestions(service.getAllQuestions());
    }

    /**
     * Opens the Add/Edit screen in the existing window.
     */
    private void openEditor(Question existingQuestion) {
        requireAdmin();

        Scene scene = view.getRoot().getScene();

        QuestionEditorView editor =
                new QuestionEditorView(existingQuestion);

        editor.getCancelButton().setOnAction(event -> {
            if (!authentication.isAuthenticated()) {
                onLogout.run();
                return;
            }

            scene.setRoot(view.getRoot());
        });

        editor.getSaveButton().setOnAction(event -> {
            try {
                requireAdmin();

                Question question = editor.buildQuestion();

                if (existingQuestion == null) {
                    service.addQuestion(question);
                } else {
                    service.updateQuestion(question);
                }

                refreshQuestions();
                scene.setRoot(view.getRoot());

                view.showSuccess(
                        existingQuestion == null
                        ? "Question added successfully."
                        : "Question updated successfully.");

            } catch (SecurityException ex) {
                editor.showError(
                        "Administrator authorization is required.");

            } catch (IllegalArgumentException
                    | IllegalStateException ex) {
                editor.showError(ex.getMessage());

            } catch (UncheckedIOException ex) {
                editor.showError(
                        "Unable to save question changes. "
                        + "Please check the storage file.");
            }
        });

        scene.setRoot(editor.getRoot());
    }

    /**
     * Requests confirmation before deleting a question.
     * The Model enforces the 30-question minimum.
     */
    private void deleteSelectedQuestion() {
        requireAdmin();

        Question selected = view.getSelectedQuestion();

        if (selected == null) {
            view.showError("Select a question first.");
            return;
        }

        if (service.size()
                <= QuestionManagementService.MIN_QUESTIONS) {

            view.showError(
                    "Cannot delete this question. "
                    + "At least 30 questions are required.");
            return;
        }

        view.showDeleteConfirmation(selected, () -> {
            try {
                requireAdmin();

                service.deleteQuestion(selected.getId());
                refreshQuestions();

                view.showSuccess(
                        "Question deleted successfully.");

            } catch (SecurityException ex) {
                view.showError(
                        "Administrator authorization is required.");

            } catch (IllegalArgumentException
                    | IllegalStateException ex) {
                view.showError(ex.getMessage());

            } catch (UncheckedIOException ex) {
                view.showError(
                        "Unable to save question changes.");
            }
        });
    }
}
