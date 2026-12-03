
package View;

import javafx.animation.ScaleTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/**
 * Administrator login screen for Question Management.
 *
 * MVC Component: View
 * Iteration 3 - US-11
 *
 * Uses the same styling as the Giraffes Ludo main menu.
 * Authentication is handled outside the View.
 */
public final class AdminLoginView {

    private final StackPane root;
    private final TextField usernameField;
    private final PasswordField passwordField;
    private final Button loginButton;
    private final Button backButton;
    private final Label errorLabel;

    public AdminLoginView() {

        // Header
        Label eyebrow = new Label("GIRAFFES LUDO");
        eyebrow.getStyleClass().add("hero-eyebrow");

        Label title = new Label("Administrator Access");
        title.getStyleClass().add("admin-title");
        title.setWrapText(true);

        Label subtitle = new Label(
                "Sign in to manage educational questions.");
        subtitle.getStyleClass().add("admin-subtitle");
        subtitle.setWrapText(true);

        // Username
        Label usernameLabel = new Label("Username");
        usernameLabel.getStyleClass().add("admin-field-label");

        usernameField = new TextField();
        usernameField.setPromptText("Enter your username");
        usernameField.getStyleClass().add("admin-input");
        usernameField.setMaxWidth(Double.MAX_VALUE);
        usernameField.setPrefHeight(48);

        // Password
        Label passwordLabel = new Label("Password");
        passwordLabel.getStyleClass().add("admin-field-label");

        passwordField = new PasswordField();
        passwordField.setPromptText("Enter your password");
        passwordField.getStyleClass().add("admin-input");
        passwordField.setMaxWidth(Double.MAX_VALUE);
        passwordField.setPrefHeight(48);

        // Authentication feedback
        errorLabel = new Label();
        errorLabel.getStyleClass().add("admin-feedback");
        errorLabel.setWrapText(true);
        errorLabel.setMaxWidth(Double.MAX_VALUE);
        errorLabel.setMinHeight(24);

        // Same CSS classes as the New Game button
        loginButton = new Button("Sign In");
        loginButton.getStyleClass().addAll(
                "menu-button", "primary-button");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setPrefHeight(58);
        loginButton.setMinHeight(58);
        loginButton.setDefaultButton(true);

        // Secondary navigation
        backButton = new Button("Back to Main Menu");
        backButton.getStyleClass().addAll(
                "menu-button", "secondary-button");
        backButton.setMaxWidth(Double.MAX_VALUE);
        backButton.setPrefHeight(58);
        backButton.setMinHeight(58);

        // Match main menu hover behavior
        addHoverAnimation(loginButton);
        addHoverAnimation(backButton);

        // Form layout
        VBox form = new VBox(
                12,
                eyebrow,
                title,
                subtitle,
                usernameLabel,
                usernameField,
                passwordLabel,
                passwordField,
                errorLabel,
                loginButton,
                backButton
        );

        form.setAlignment(Pos.CENTER_LEFT);
        form.setPrefWidth(420);
        form.setMaxWidth(480);
        form.setMaxHeight(Region.USE_PREF_SIZE);
        form.setPadding(new Insets(38, 42, 38, 42));
        form.getStyleClass().add("admin-login-card");

        root = new StackPane(form);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(28));
        root.getStyleClass().add("menu-root");

        // Pressing Enter submits the login
        passwordField.setOnAction(
                event -> loginButton.fire());
    }

    /**
     * Adds a subtle hover animation, matching
     * the buttons on the main menu.
     */
    private void addHoverAnimation(Button button) {

        button.setOnMouseEntered(event ->
                animateButton(button, 1.035));

        button.setOnMouseExited(event ->
                animateButton(button, 1.0));
    }

    private void animateButton(
            Button button, double scale) {

        ScaleTransition transition =
                new ScaleTransition(
                        Duration.millis(140), button);

        transition.setToX(scale);
        transition.setToY(scale);
        transition.play();
    }

    public Parent getRoot() {
        return root;
    }

    public TextField getUsernameField() {
        return usernameField;
    }

    public PasswordField getPasswordField() {
        return passwordField;
    }

    public Button getLoginButton() {
        return loginButton;
    }

    public Button getBackButton() {
        return backButton;
    }

    /**
     * Displays an incorrect-login message.
     */
    public void showError(String message) {
        errorLabel.getStyleClass().removeAll(
                "admin-feedback-error",
                "admin-feedback-success");

        errorLabel.getStyleClass().add(
                "admin-feedback-error");

        errorLabel.setText(message);
    }

    /**
     * Displays successful-login feedback.
     */
    public void showSuccess(String message) {
        errorLabel.getStyleClass().removeAll(
                "admin-feedback-error",
                "admin-feedback-success");

        errorLabel.getStyleClass().add(
                "admin-feedback-success");

        errorLabel.setText(message);
    }

    public void clearError() {
        errorLabel.setText("");
        errorLabel.getStyleClass().removeAll(
                "admin-feedback-error",
                "admin-feedback-success");
    }

    public void clearPassword() {
        passwordField.clear();
    }
}
