package View;

import java.util.List;

import Model.Question;
import Model.QuestionDifficulty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Add/Edit question form for authenticated administrators.
 *
 * MVC Component: View
 * Iteration 3 - US-11
 */
public final class QuestionEditorView {

    private final StackPane root;

    private final TextField idField;
    private final TextArea questionField;
    private final ComboBox<QuestionDifficulty> difficultyBox;
    private final TextField[] answerFields;
    private final ComboBox<String> correctAnswerBox;
    private final TextField sourceField;

    private final Button saveButton;
    private final Button cancelButton;
    private final Label feedbackLabel;

    private final boolean editing;

    public QuestionEditorView(Question existingQuestion) {

        editing = existingQuestion != null;

        // =========================
        // Header Card
        // =========================
        Label eyebrow = new Label("GIRAFFES LUDO");
        eyebrow.getStyleClass().add("hero-eyebrow");

        Label title = new Label(
                editing ? "Edit Question" : "Add New Question");
        title.getStyleClass().add("admin-title");

        Label subtitle = new Label(
                editing
                ? "Update the question details in a clear and organized way."
                : "Create a new educational question for the game.");
        subtitle.getStyleClass().add("admin-subtitle");
        subtitle.setWrapText(true);

        VBox headerCard = new VBox(8, eyebrow, title, subtitle);
        headerCard.getStyleClass().add("admin-section-card");
        headerCard.setMaxWidth(Double.MAX_VALUE);

        // =========================
        // Question Details Card
        // =========================
        Label detailsTitle = new Label("Question Details");
        detailsTitle.getStyleClass().add("admin-section-title");

        Label detailsSubtitle = new Label(
                "Choose the ID, difficulty, and write the question text.");
        detailsSubtitle.getStyleClass().add("admin-subtitle");
        detailsSubtitle.setWrapText(true);

        Label idLabel = new Label("Question ID");
        idLabel.getStyleClass().add("admin-field-label");

        idField = new TextField();
        idField.setPromptText("Unique question ID");
        idField.getStyleClass().add("admin-input");
        idField.setPrefHeight(44);
        idField.setDisable(editing);

        Label difficultyLabel = new Label("Difficulty");
        difficultyLabel.getStyleClass().add("admin-field-label");

        difficultyBox = new ComboBox<>();
        difficultyBox.getItems().addAll(QuestionDifficulty.values());
        difficultyBox.setPromptText("Select difficulty");
        difficultyBox.getStyleClass().add("admin-input");
        difficultyBox.setPrefHeight(44);
        difficultyBox.setMaxWidth(Double.MAX_VALUE);

        GridPane topRow = new GridPane();
        topRow.setHgap(18);
        topRow.setVgap(8);

        topRow.add(idLabel, 0, 0);
        topRow.add(difficultyLabel, 1, 0);
        topRow.add(idField, 0, 1);
        topRow.add(difficultyBox, 1, 1);

        GridPane.setHgrow(idField, Priority.ALWAYS);
        GridPane.setHgrow(difficultyBox, Priority.ALWAYS);

        Label questionLabel = new Label("Question Text");
        questionLabel.getStyleClass().add("admin-field-label");

        questionField = new TextArea();
        questionField.setPromptText("Enter the educational question...");
        questionField.setWrapText(true);
        questionField.setPrefRowCount(3);
        questionField.setPrefHeight(110);
        questionField.getStyleClass().add("admin-input");

        VBox detailsCard = new VBox(
                12,
                detailsTitle,
                detailsSubtitle,
                topRow,
                questionLabel,
                questionField
        );
        detailsCard.getStyleClass().add("admin-section-card");
        detailsCard.setMaxWidth(Double.MAX_VALUE);

        // =========================
        // Answer Options Card
        // =========================
        Label answersTitle = new Label("Answer Options");
        answersTitle.getStyleClass().add("admin-section-title");

        Label answersSubtitle = new Label(
                "Write the four possible answers.");
        answersSubtitle.getStyleClass().add("admin-subtitle");
        answersSubtitle.setWrapText(true);

        answerFields = new TextField[4];

        GridPane answersGrid = new GridPane();
        answersGrid.setHgap(18);
        answersGrid.setVgap(12);

        String[] letters = { "A", "B", "C", "D" };

        for (int i = 0; i < 4; i++) {
            Label answerLabel = new Label("Answer " + letters[i]);
            answerLabel.getStyleClass().add("admin-field-label");

            TextField answerField = new TextField();
            answerField.setPromptText("Enter answer " + letters[i]);
            answerField.getStyleClass().add("admin-input");
            answerField.setPrefHeight(44);

            answerFields[i] = answerField;

            int column = i % 2;
            int row = (i / 2) * 2;

            answersGrid.add(answerLabel, column, row);
            answersGrid.add(answerField, column, row + 1);

            GridPane.setHgrow(answerField, Priority.ALWAYS);
        }

        VBox answersCard = new VBox(
                12,
                answersTitle,
                answersSubtitle,
                answersGrid
        );
        answersCard.getStyleClass().add("admin-section-card");
        answersCard.setMaxWidth(Double.MAX_VALUE);

        // =========================
        // Final Details Card
        // =========================
        Label finalTitle = new Label("Correct Answer & Source");
        finalTitle.getStyleClass().add("admin-section-title");

        Label finalSubtitle = new Label(
                "Choose the correct answer and specify the source.");
        finalSubtitle.getStyleClass().add("admin-subtitle");
        finalSubtitle.setWrapText(true);

        Label correctLabel = new Label("Correct Answer");
        correctLabel.getStyleClass().add("admin-field-label");

        correctAnswerBox = new ComboBox<>();
        correctAnswerBox.getItems().addAll("A", "B", "C", "D");
        correctAnswerBox.setPromptText("Select correct answer");
        correctAnswerBox.getStyleClass().add("admin-input");
        correctAnswerBox.setPrefHeight(44);
        correctAnswerBox.setMaxWidth(Double.MAX_VALUE);

        Label sourceLabel = new Label("Source");
        sourceLabel.getStyleClass().add("admin-field-label");

        sourceField = new TextField();
        sourceField.setPromptText("e.g. Software Engineering");
        sourceField.getStyleClass().add("admin-input");
        sourceField.setPrefHeight(44);

        GridPane bottomGrid = new GridPane();
        bottomGrid.setHgap(18);
        bottomGrid.setVgap(8);

        bottomGrid.add(correctLabel, 0, 0);
        bottomGrid.add(sourceLabel, 1, 0);
        bottomGrid.add(correctAnswerBox, 0, 1);
        bottomGrid.add(sourceField, 1, 1);

        GridPane.setHgrow(correctAnswerBox, Priority.ALWAYS);
        GridPane.setHgrow(sourceField, Priority.ALWAYS);

        VBox finalCard = new VBox(
                12,
                finalTitle,
                finalSubtitle,
                bottomGrid
        );
        finalCard.getStyleClass().add("admin-section-card");
        finalCard.setMaxWidth(Double.MAX_VALUE);

        // =========================
        // Feedback + Actions Card
        // =========================
        feedbackLabel = new Label();
        feedbackLabel.getStyleClass().add("admin-feedback");
        feedbackLabel.setWrapText(true);
        feedbackLabel.setMinHeight(24);

        saveButton = new Button(
                editing ? "Save Changes" : "Add Question");
        saveButton.getStyleClass().addAll(
                "menu-button", "primary-button");
        saveButton.setPrefWidth(190);
        saveButton.setPrefHeight(52);

        cancelButton = new Button("Cancel");
        cancelButton.getStyleClass().addAll(
                "menu-button", "secondary-button");
        cancelButton.setPrefWidth(140);
        cancelButton.setPrefHeight(52);

        HBox actions = new HBox(14, cancelButton, saveButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        VBox actionsCard = new VBox(12, feedbackLabel, actions);
        actionsCard.getStyleClass().add("admin-section-card");
        actionsCard.setMaxWidth(Double.MAX_VALUE);

        // =========================
        // Page Layout
        // =========================
        VBox pageContent = new VBox(
                18,
                headerCard,
                detailsCard,
                answersCard,
                finalCard,
                actionsCard
        );
        pageContent.setAlignment(Pos.TOP_CENTER);
        pageContent.setPadding(new Insets(26));
        pageContent.setMaxWidth(920);

        StackPane centeredWrapper = new StackPane(pageContent);
        centeredWrapper.setAlignment(Pos.TOP_CENTER);
        centeredWrapper.setPadding(new Insets(18));

        ScrollPane scroll = new ScrollPane(centeredWrapper);
        scroll.setFitToWidth(true);
        scroll.setPannable(true);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle(
                "-fx-background-color: transparent;"
                + "-fx-background: transparent;"
                + "-fx-border-color: transparent;");

        root = new StackPane(scroll);
        root.setAlignment(Pos.CENTER);
        root.setPadding(new Insets(18));
        root.getStyleClass().add("menu-root");

        if (editing) {
            populateFields(existingQuestion);
        }
    }

    /**
     * Populates the form when editing an existing question.
     */
    private void populateFields(Question question) {
        idField.setText(question.getId());
        questionField.setText(question.getText());
        difficultyBox.setValue(question.getDifficulty());

        for (int i = 0; i < 4; i++) {
            answerFields[i].setText(question.getAnswers().get(i));
        }

        correctAnswerBox.setValue(
                "ABCD".substring(
                        question.getCorrectAnswerIndex(),
                        question.getCorrectAnswerIndex() + 1));

        sourceField.setText(question.getSource());
    }

    /**
     * Builds a Question object from the entered form data.
     */
    public Question buildQuestion() {

        String selectedAnswer = correctAnswerBox.getValue();

        if (difficultyBox.getValue() == null || selectedAnswer == null) {
            throw new IllegalArgumentException(
                    "Select a difficulty and correct answer.");
        }

        int correctIndex = "ABCD".indexOf(selectedAnswer);

        return new Question(
                idField.getText().trim(),
                questionField.getText().trim(),
                difficultyBox.getValue(),
                List.of(
                        answerFields[0].getText().trim(),
                        answerFields[1].getText().trim(),
                        answerFields[2].getText().trim(),
                        answerFields[3].getText().trim()),
                correctIndex,
                sourceField.getText().trim());
    }

    public Parent getRoot() {
        return root;
    }

    public Button getSaveButton() {
        return saveButton;
    }

    public Button getCancelButton() {
        return cancelButton;
    }

    public boolean isEditing() {
        return editing;
    }

    public void showError(String message) {
        feedbackLabel.setStyle(
                "-fx-text-fill: #B63D52; -fx-font-weight: bold;");
        feedbackLabel.setText(message);
    }

    public void showSuccess(String message) {
        feedbackLabel.setStyle(
                "-fx-text-fill: #327B55; -fx-font-weight: bold;");
        feedbackLabel.setText(message);
    }
}