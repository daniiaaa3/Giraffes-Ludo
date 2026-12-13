package View;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import Model.Question;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Administrator question management screen. Presentation and filtering only;
 * authorization and mutations are still enforced by the controller/model.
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
    private final TextField searchField;
    private final ComboBox<String> difficultyFilter;
    private final ObservableList<Question> questions = FXCollections.observableArrayList();
    private final FilteredList<Question> visibleQuestions = new FilteredList<>(questions);

    public QuestionManagementView() {
        Label eyebrow = new Label("GIRAFFES LUDO  /  ADMIN SPACE");
        eyebrow.getStyleClass().add("hero-eyebrow");

        Label title = new Label("Question library");
        title.getStyleClass().add("qm-title");

        countLabel = new Label("0 questions");
        countLabel.getStyleClass().add("qm-count-pill");
        HBox titleRow = new HBox(14, title, countLabel);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Label subtitle = new Label("Manage educational questions for every difficulty.");
        subtitle.getStyleClass().add("qm-subtitle");

        VBox heading = new VBox(3, eyebrow, titleRow, subtitle);
        HBox.setHgrow(heading, Priority.ALWAYS);

        logoutButton = new Button("Log out");
        logoutButton.getStyleClass().add("qm-outline-button");
        logoutButton.setMinWidth(105);

        HBox top = new HBox(16, heading, logoutButton);
        top.setAlignment(Pos.CENTER_LEFT);

        Label libraryTitle = new Label("All questions");
        libraryTitle.getStyleClass().add("qm-section-title");

        searchField = new TextField();
        searchField.setPromptText("Search by question, ID or source...");
        searchField.getStyleClass().add("qm-search");
        searchField.setPrefHeight(38);
        searchField.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(searchField, Priority.ALWAYS);

        difficultyFilter = new ComboBox<>();
        difficultyFilter.getItems().addAll("All difficulties", "EASY", "MEDIUM", "HARD");
        difficultyFilter.setValue("All difficulties");
        difficultyFilter.getStyleClass().add("qm-filter");
        difficultyFilter.setPrefWidth(165);
        difficultyFilter.setPrefHeight(38);

        HBox tools = new HBox(10, searchField, difficultyFilter);
        tools.setAlignment(Pos.CENTER_LEFT);

        questionTable = new TableView<>();
        questionTable.getStyleClass().add("qm-table");
        questionTable.setItems(visibleQuestions);
        questionTable.setPlaceholder(new Label("No matching questions. Try another search or difficulty."));
        questionTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        questionTable.setPrefHeight(560);
        questionTable.setMinHeight(200);
        VBox.setVgrow(questionTable, Priority.ALWAYS);

        TableColumn<Question, String> idColumn = new TableColumn<>("ID");
        idColumn.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getId()));
        idColumn.setMinWidth(95);
        idColumn.setMaxWidth(160);
        idColumn.setPrefWidth(120);
        idColumn.setStyle("-fx-alignment: CENTER-LEFT;");

        TableColumn<Question, String> questionColumn = new TableColumn<>("QUESTION");
        questionColumn.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getText()));
        questionColumn.setMinWidth(275);
        questionColumn.setPrefWidth(540);
        questionColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setTooltip(empty || value == null ? null : new Tooltip(value));
            }
        });

        TableColumn<Question, String> difficultyColumn = new TableColumn<>("DIFFICULTY");
        difficultyColumn.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getDifficulty().name()));
        difficultyColumn.setMinWidth(116);
        difficultyColumn.setPrefWidth(135);
        difficultyColumn.setMaxWidth(170);
        difficultyColumn.setCellFactory(column -> new TableCell<>() {
            private final Label pill = new Label();
            { setAlignment(Pos.CENTER_LEFT); }
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                if (empty || value == null) { setGraphic(null); return; }
                pill.setText(value);
                pill.getStyleClass().setAll("qm-difficulty", "qm-" + value.toLowerCase(Locale.ROOT));
                setGraphic(pill);
            }
        });

        TableColumn<Question, String> sourceColumn = new TableColumn<>("SOURCE");
        sourceColumn.setCellValueFactory(data -> new ReadOnlyStringWrapper(data.getValue().getSource()));
        sourceColumn.setMinWidth(140);
        sourceColumn.setPrefWidth(215);
        sourceColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value, empty);
                setText(empty ? null : value);
                setTooltip(empty || value == null ? null : new Tooltip(value));
            }
        });

        questionTable.getColumns().addAll(idColumn, questionColumn, difficultyColumn, sourceColumn);
        questionTable.setRowFactory(table -> {
            TableRow<Question> row = new TableRow<>();
            row.setPrefHeight(40);
            return row;
        });

        addButton = new Button("+ Add question");
        addButton.getStyleClass().add("qm-primary-button");
        editButton = new Button("Edit selected");
        editButton.getStyleClass().add("qm-outline-button");
        deleteButton = new Button("Delete selected");
        deleteButton.getStyleClass().addAll("qm-outline-button", "qm-danger-button");
        for (Button button : List.of(addButton, editButton, deleteButton)) {
            button.setPrefHeight(38);
            button.setMinWidth(112);
        }
        editButton.disableProperty().bind(questionTable.getSelectionModel().selectedItemProperty().isNull());
        deleteButton.disableProperty().bind(questionTable.getSelectionModel().selectedItemProperty().isNull());
        HBox actions = new HBox(9, addButton, editButton, deleteButton);
        actions.setAlignment(Pos.CENTER_RIGHT);

        Region headerSpacer = new Region();
        HBox.setHgrow(headerSpacer, Priority.ALWAYS);
        HBox sectionHeader = new HBox(12, libraryTitle, headerSpacer, actions);
        sectionHeader.setAlignment(Pos.CENTER_LEFT);

        feedbackLabel = new Label();
        feedbackLabel.setWrapText(true);
        feedbackLabel.getStyleClass().add("qm-feedback");
        // Reserve no empty feedback area; show one line only when a message exists.
        feedbackLabel.managedProperty().bind(feedbackLabel.visibleProperty());
        feedbackLabel.visibleProperty().bind(feedbackLabel.textProperty().isNotEmpty());

        VBox library = new VBox(10, sectionHeader, tools, questionTable, feedbackLabel);
        library.getStyleClass().add("qm-library-card");
        VBox.setVgrow(library, Priority.ALWAYS);

        VBox page = new VBox(12, top, library);
        page.getStyleClass().add("qm-page");
        page.setMaxWidth(1500);
        VBox.setVgrow(library, Priority.ALWAYS);
        root = new StackPane(page);
        root.getStyleClass().addAll("menu-root", "qm-root");
        String stylesheet = Objects.requireNonNull(
                getClass().getResource("/styles/question-management.css"),
                "Missing /styles/question-management.css").toExternalForm();
        root.getStylesheets().add(stylesheet);

        searchField.textProperty().addListener((obs, oldValue, newValue) -> applyFilters());
        difficultyFilter.valueProperty().addListener((obs, oldValue, newValue) -> applyFilters());
    }

    private void applyFilters() {
        String query = searchField.getText() == null ? "" : searchField.getText().strip().toLowerCase(Locale.ROOT);
        String selected = difficultyFilter.getValue();
        visibleQuestions.setPredicate(question -> {
            if (selected != null && !"All difficulties".equals(selected)
                    && !question.getDifficulty().name().equals(selected)) return false;
            if (query.isEmpty()) return true;
            return contains(question.getId(), query)
                    || contains(question.getText(), query)
                    || contains(question.getSource(), query);
        });
    }

    private boolean contains(String text, String query) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(query);
    }

    /** Reloads the question bank without losing the current search/filter. */
    public void setQuestions(List<Question> newQuestions) {
        questions.setAll(newQuestions);
        countLabel.setText(questions.size() + " questions");
    }

    public Question getSelectedQuestion() {
        return questionTable.getSelectionModel().getSelectedItem();
    }

    public Button getAddButton() { return addButton; }
    public Button getEditButton() { return editButton; }
    public Button getDeleteButton() { return deleteButton; }
    public Button getLogoutButton() { return logoutButton; }
    public Parent getRoot() { return root; }

    public void showError(String message) {
        feedbackLabel.getStyleClass().removeAll("qm-feedback-success");
        if (!feedbackLabel.getStyleClass().contains("qm-feedback-error"))
            feedbackLabel.getStyleClass().add("qm-feedback-error");
        feedbackLabel.setText(message);
    }

    public void showSuccess(String message) {
        feedbackLabel.getStyleClass().removeAll("qm-feedback-error");
        if (!feedbackLabel.getStyleClass().contains("qm-feedback-success"))
            feedbackLabel.getStyleClass().add("qm-feedback-success");
        feedbackLabel.setText(message);
    }

    public void clearFeedback() { feedbackLabel.setText(""); }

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
