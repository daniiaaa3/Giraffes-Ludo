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
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/**
 * Administrator login screen for Question Management.
 *
 * MVC Component: View. The controller still owns authentication.
 * The visible-password field is only a presentation alternative; the
 * original PasswordField remains the single source for login input.
 */
public final class AdminLoginView {

    private final StackPane root;
    private final TextField usernameField;
    private final PasswordField passwordField;
    private final TextField visiblePasswordField;
    private final Button passwordVisibilityButton;
    private final Button loginButton;
    private final Button backButton;
    private final Label errorLabel;

    public AdminLoginView() {
        Label eyebrow = new Label("GIRAFFES LUDO");
        eyebrow.getStyleClass().add("hero-eyebrow");

        Label title = new Label("Administrator Access");
        title.getStyleClass().add("admin-title");
        title.setWrapText(true);

        Label subtitle = new Label("Sign in to manage educational questions.");
        subtitle.getStyleClass().add("admin-subtitle");
        subtitle.setWrapText(true);
        // The existing stylesheet gives this subtitle a large bottom inset.
        subtitle.setStyle("-fx-padding: 0;");

        VBox header = new VBox(8, eyebrow, title, subtitle);
        header.setAlignment(Pos.CENTER);
        for (Label heading : new Label[] { eyebrow, title, subtitle }) {
            heading.setMaxWidth(Double.MAX_VALUE);
            heading.setAlignment(Pos.CENTER);
            heading.setTextAlignment(TextAlignment.CENTER);
        }

        Label usernameLabel = new Label("Username");
        usernameLabel.getStyleClass().add("admin-field-label");

        usernameField = new TextField();
        usernameField.setPromptText("Enter your username");
        usernameField.getStyleClass().add("admin-input");
        usernameField.setMaxWidth(Double.MAX_VALUE);
        usernameField.setPrefHeight(48);

        VBox usernameGroup = new VBox(8, usernameLabel, usernameField);

        Label passwordLabel = new Label("Password");
        passwordLabel.getStyleClass().add("admin-field-label");

        passwordField = new PasswordField();
        passwordField.setPromptText("Enter your password");
        passwordField.getStyleClass().add("admin-input");
        passwordField.setMaxWidth(Double.MAX_VALUE);
        passwordField.setPrefHeight(48);
        // Reserve space for the Show/Hide button inside the field.
        passwordField.setStyle("-fx-padding: 12 80 12 14;");

        visiblePasswordField = new TextField();
        visiblePasswordField.setPromptText("Enter your password");
        visiblePasswordField.getStyleClass().add("admin-input");
        visiblePasswordField.setMaxWidth(Double.MAX_VALUE);
        visiblePasswordField.setPrefHeight(48);
        visiblePasswordField.setStyle("-fx-padding: 12 80 12 14;");
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        visiblePasswordField.setVisible(false);
        visiblePasswordField.setManaged(false);

        passwordVisibilityButton = new Button("Show");
        passwordVisibilityButton.setFocusTraversable(false);
        passwordVisibilityButton.setAccessibleText("Show password");
        passwordVisibilityButton.setStyle(
                "-fx-background-color: #F7E8EF;"
              + "-fx-background-radius: 9;"
              + "-fx-text-fill: #79516A;"
              + "-fx-font-size: 12px;"
              + "-fx-font-weight: bold;"
              + "-fx-cursor: hand;"
              + "-fx-padding: 6 12;");
        passwordVisibilityButton.setOnAction(event -> togglePasswordVisibility());

        StackPane passwordContainer = new StackPane(
                passwordField, visiblePasswordField, passwordVisibilityButton);
        passwordContainer.setMaxWidth(Double.MAX_VALUE);
        StackPane.setAlignment(passwordVisibilityButton, Pos.CENTER_RIGHT);
        StackPane.setMargin(passwordVisibilityButton, new Insets(0, 9, 0, 0));

        VBox passwordGroup = new VBox(8, passwordLabel, passwordContainer);
        passwordGroup.setAlignment(Pos.CENTER_LEFT);

        errorLabel = new Label();
        errorLabel.getStyleClass().add("admin-feedback");
        errorLabel.setWrapText(true);
        errorLabel.setMaxWidth(Double.MAX_VALUE);
        // No empty, reserved feedback row when no error has occurred.
        errorLabel.managedProperty().bind(errorLabel.textProperty().isNotEmpty());
        errorLabel.visibleProperty().bind(errorLabel.textProperty().isNotEmpty());

        loginButton = new Button("Sign In");
        loginButton.getStyleClass().addAll("menu-button", "primary-button");
        loginButton.setMaxWidth(Double.MAX_VALUE);
        loginButton.setPrefHeight(58);
        loginButton.setMinHeight(58);
        loginButton.setDefaultButton(true);

        backButton = new Button("Back to Main Menu");
        backButton.getStyleClass().addAll("menu-button", "secondary-button");
        backButton.setMaxWidth(Double.MAX_VALUE);
        backButton.setPrefHeight(58);
        backButton.setMinHeight(58);

        addHoverAnimation(loginButton);
        addHoverAnimation(backButton);

        VBox actions = new VBox(10, loginButton, backButton);
        actions.setAlignment(Pos.CENTER);

        VBox form = new VBox(20, header, usernameGroup, passwordGroup, errorLabel, actions);
        form.setAlignment(Pos.CENTER_LEFT);
        form.setPrefWidth(420);
        form.setMaxWidth(480);
        form.setMaxHeight(Region.USE_PREF_SIZE);
        form.setPadding(new Insets(32, 42, 32, 42));
        form.getStyleClass().add("admin-login-card");

        root = new StackPane(form);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(28));
        root.getStyleClass().add("menu-root");

        passwordField.setOnAction(event -> loginButton.fire());
        visiblePasswordField.setOnAction(event -> loginButton.fire());
    }

    private void togglePasswordVisibility() {
        boolean show = !visiblePasswordField.isVisible();
        visiblePasswordField.setVisible(show);
        visiblePasswordField.setManaged(show);
        passwordField.setVisible(!show);
        passwordField.setManaged(!show);
        passwordVisibilityButton.setText(show ? "Hide" : "Show");
        passwordVisibilityButton.setAccessibleText(show ? "Hide password" : "Show password");
        if (show) {
            visiblePasswordField.requestFocus();
            visiblePasswordField.positionCaret(visiblePasswordField.getText().length());
        } else {
            passwordField.requestFocus();
            passwordField.positionCaret(passwordField.getText().length());
        }
    }

    private void addHoverAnimation(Button button) {
        button.setOnMouseEntered(event -> animateButton(button, 1.035));
        button.setOnMouseExited(event -> animateButton(button, 1.0));
    }

    private void animateButton(Button button, double scale) {
        ScaleTransition transition = new ScaleTransition(Duration.millis(140), button);
        transition.setToX(scale);
        transition.setToY(scale);
        transition.play();
    }

    public Parent getRoot() { return root; }
    public TextField getUsernameField() { return usernameField; }
    public PasswordField getPasswordField() { return passwordField; }
    public Button getLoginButton() { return loginButton; }
    public Button getBackButton() { return backButton; }

    public void showError(String message) {
        errorLabel.getStyleClass().removeAll("admin-feedback-error", "admin-feedback-success");
        errorLabel.getStyleClass().add("admin-feedback-error");
        errorLabel.setText(message);
    }

    public void showSuccess(String message) {
        errorLabel.getStyleClass().removeAll("admin-feedback-error", "admin-feedback-success");
        errorLabel.getStyleClass().add("admin-feedback-success");
        errorLabel.setText(message);
    }

    public void clearError() {
        errorLabel.setText("");
        errorLabel.getStyleClass().removeAll("admin-feedback-error", "admin-feedback-success");
    }

    public void clearPassword() {
        passwordField.clear();
        // Return to masked mode when a login attempt completes.
        visiblePasswordField.setVisible(false);
        visiblePasswordField.setManaged(false);
        passwordField.setVisible(true);
        passwordField.setManaged(true);
        passwordVisibilityButton.setText("Show");
        passwordVisibilityButton.setAccessibleText("Show password");
    }
}
