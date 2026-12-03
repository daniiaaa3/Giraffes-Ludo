
package View;

import java.util.List;

import Model.Question;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Administrator Question Management screen.
 *
 * MVC Component: View
 * Iteration 3 - US-11
 *
 * Displays questions and management controls.
 * CRUD operations are performed by the Controller and Model.
 */
public final class QuestionManagementView {

    private final StackPane root;
    private final TableView<Question> questionTable;

    private final Button addButton;
    private final Button editButton;
    private final Button deleteButton;
    private final Button logoutButton;

    private final Label countLabel;
    private final Label feedbackLabel;

    public QuestionManagementView() {

        Label eyebrow = new Label("GIRAFFES LUDO");
        eyebrow.getStyleClass().add("hero-eyebrow");

        Label title = new Label("Question Management");
        title.getStyleClass().add("admin-title");

        Label subtitle = new Label(
                "Manage educational questions for all difficulty levels.");
        subtitle.getStyleClass().add("admin-subtitle");
        subtitle.setWrapText(true);

        logoutButton = new Button("Logout");
        logoutButton.getStyleClass().addAll(
                "menu-button", "secondary-button");
        logoutButton.setPrefWidth(140);

        VBox headings = new VBox(
                6, eyebrow, title, subtitle);

        HBox header = new HBox(
                24, headings, logoutButton);
        header.setAlignment(Pos.CENTER_LEFT);

        HBox.setHgrow(headings, Priority.ALWAYS);

        countLabel = new Label("Total questions: 0");
        countLabel.getStyleClass().add("admin-field-label");

        // Question table
        questionTable = new TableView<>();
        questionTable.setPlaceholder(
                new Label("No questions available."));

        questionTable.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);

        questionTable.setPrefHeight(390);

        TableColumn<Question, String> idColumn =
                new TableColumn<>("ID");

        idColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getId()));
        idColumn.setPrefWidth(90);

        TableColumn<Question, String> textColumn =
                new TableColumn<>("Question");

        textColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getText()));
        textColumn.setPrefWidth(420);

        TableColumn<Question, String> difficultyColumn =
                new TableColumn<>("Difficulty");

        difficultyColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue()
                                .getDifficulty().name()));
        difficultyColumn.setPrefWidth(120);

        TableColumn<Question, String> sourceColumn =
                new TableColumn<>("Source");

        sourceColumn.setCellValueFactory(data ->
                new ReadOnlyStringWrapper(
                        data.getValue().getSource()));
        sourceColumn.setPrefWidth(160);

        questionTable.getColumns().addAll(
                idColumn,
                textColumn,
                difficultyColumn,
                sourceColumn);

        // Action buttons
        addButton = new Button("Add Question");
        addButton.getStyleClass().addAll(
                "menu-button", "primary-button");

        editButton = new Button("Edit Selected");
        editButton.getStyleClass().addAll(
                "menu-button", "secondary-button");

        deleteButton = new Button("Delete Selected");
        deleteButton.getStyleClass().addAll(
                "menu-button", "secondary-button");

        for (Button button : List.of(
                addButton, editButton, deleteButton)) {

            button.setPrefHeight(48);
            button.setMinWidth(155);
        }

        editButton.disableProperty().bind(
                questionTable.getSelectionModel()
                        .selectedItemProperty().isNull());

        deleteButton.disableProperty().bind(
                questionTable.getSelectionModel()
                        .selectedItemProperty().isNull());

        HBox actions = new HBox(
                12, addButton, editButton, deleteButton);

        actions.setAlignment(Pos.CENTER_LEFT);

        feedbackLabel = new Label();
        feedbackLabel.setWrapText(true);
        feedbackLabel.getStyleClass().add("admin-feedback");

        VBox content = new VBox(
                16,
                header,
                countLabel,
                questionTable,
                actions,
                feedbackLabel);

        content.setPadding(new Insets(30));
        content.getStyleClass().add("admin-login-card");
        content.setMaxWidth(1000);

        BorderPane page = new BorderPane();
        page.setCenter(content);
        page.setPadding(new Insets(30));

        root = new StackPane(page);
        root.getStyleClass().add("menu-root");
    }

    /**
     * Updates the question table and counter.
     */
    public void setQuestions(List<Question> questions) {
        questionTable.setItems(
                FXCollections.observableArrayList(questions));

        countLabel.setText(
                "Total questions: " + questions.size());
    }

    public Question getSelectedQuestion() {
        return questionTable.getSelectionModel()
                .getSelectedItem();
    }

    public Button getAddButton() {
        return addButton;
    }

    public Button getEditButton() {
        return editButton;
    }

    public Button getDeleteButton() {
        return deleteButton;
    }

    public Button getLogoutButton() {
        return logoutButton;
    }

    public Parent getRoot() {
        return root;
    }

    public void showError(String message) {
        feedbackLabel.setStyle(
                "-fx-text-fill: #B63D52;"
                + "-fx-font-weight: bold;");
        feedbackLabel.setText(message);
    }

    public void showSuccess(String message) {
        feedbackLabel.setStyle(
                "-fx-text-fill: #327B55;"
                + "-fx-font-weight: bold;");
        feedbackLabel.setText(message);
    }

    public void clearFeedback() {
        feedbackLabel.setText("");
    }

    /**
     * Displays a confirmation overlay within the existing window.
     *
     * Only invokes the supplied action after confirmation.
     * The Controller and Model remain responsible for authorization
     * and enforcing the minimum of 30 questions.
     */
    public void showDeleteConfirmation(
            Question question,
            Runnable onConfirm) {

        if (question == null || onConfirm == null) {
            throw new IllegalArgumentException(
                    "A question and confirmation action are required.");
        }

        StackPane overlay = new StackPane();
        overlay.setStyle(
                "-fx-background-color: rgba(50,25,40,0.40);");

        Label eyebrow = new Label("QUESTION MANAGEMENT");
        eyebrow.getStyleClass().add("hero-eyebrow");

        Label title = new Label("Delete Question?");
        title.getStyleClass().add("admin-title");

        Label questionId = new Label(
                "Question ID: " + question.getId());

        questionId.getStyleClass().add("admin-field-label");

        Label warning = new Label(
                "Are you sure you want to delete this question? "
                + "This action cannot be undone. "
                + "At least 30 questions must remain in the bank.");

        warning.setWrapText(true);
        warning.getStyleClass().add("admin-subtitle");

        Button cancelButton = new Button("Cancel");
        cancelButton.getStyleClass().addAll(
                "menu-button", "secondary-button");

        Button confirmButton = new Button("Delete Question");
        confirmButton.getStyleClass().addAll(
                "menu-button", "primary-button");

        cancelButton.setPrefHeight(52);
        confirmButton.setPrefHeight(52);

        cancelButton.setMaxWidth(Double.MAX_VALUE);
        confirmButton.setMaxWidth(Double.MAX_VALUE);

        HBox.setHgrow(cancelButton, Priority.ALWAYS);
        HBox.setHgrow(confirmButton, Priority.ALWAYS);

        HBox buttons = new HBox(
                12, cancelButton, confirmButton);
        buttons.setAlignment(Pos.CENTER);

        VBox card = new VBox(
                18,
                eyebrow,
                title,
                questionId,
                warning,
                buttons);

        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(32));
        card.setMaxWidth(480);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        card.getStyleClass().add("admin-login-card");

        overlay.getChildren().add(card);
        root.getChildren().add(overlay);

        Runnable close = () ->
                root.getChildren().remove(overlay);

        cancelButton.setOnAction(event -> close.run());

        confirmButton.setOnAction(event -> {
            close.run();
            onConfirm.run();
        });

        overlay.setFocusTraversable(true);

        overlay.setOnKeyPressed(event -> {
            if (event.getCode()
                    == javafx.scene.input.KeyCode.ESCAPE) {

                close.run();
                event.consume();
            }
        });

        // Keep keyboard focus inside the confirmation.
        javafx.application.Platform.runLater(
                cancelButton::requestFocus);
    }
}
