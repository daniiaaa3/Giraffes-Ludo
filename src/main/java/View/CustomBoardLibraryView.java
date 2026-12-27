package View;

import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;

import Controller.CustomBoardLibraryController;

import Model.CustomBoardDefinition;
import Model.GameDifficulty;
import Model.GameTheme;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.AccessibleRole;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;

/**
 * Displays saved custom boards with search,
 * difficulty filtering and read-only previews.
 *
 * MVC Component: View
 * Feature: Custom Board Studio
 */
public final class CustomBoardLibraryView {

    private static final String ALL_DIFFICULTIES =
            "All difficulties";

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern(
                    "dd MMM yyyy, HH:mm")
                    .withZone(ZoneId.systemDefault());

    private final CustomBoardLibraryController controller;

    private final GameTheme theme;

    private GameThemePalette palette;

    private final Runnable onCreate;

    private final Runnable onBack;

    private final Consumer<CustomBoardDefinition> onEdit;

    private final BorderPane root = new BorderPane();

    private final ListView<CustomBoardDefinition> boards =
            new ListView<>();

    private final TextField search =
            Theme.styled(new TextField(), "pg-field");

    private final ComboBox<String> difficulty =
            Theme.styled(new ComboBox<>(), "pg-combo");

    private final Label count =
            Theme.label("", "pg-body");

    private final Label notice =
            Theme.label("", "pg-body");

    private final Label selectedName =
            Theme.label("", "pg-heading");

    private final Label selectedDetails =
            Theme.label("", "pg-body");

    private final StackPane previewHolder =
            new StackPane();

    private final Button createButton =
            Theme.primary("Create Board");

    private final Button editButton =
            Theme.secondary("Edit Board");
    private final Button refreshButton =
            Theme.secondary("Refresh");

    private final Button backButton =
            Theme.secondary("Main Menu");
    private Consumer<CustomBoardDefinition> onPlay;

    private final Button playButton =
            Theme.primary("Play Board");
    private final Button duplicateButton =
            Theme.secondary("Duplicate");

    private final Button deleteButton =
            Theme.secondary("Delete");

    private Predicate<String> deleteConfirmation =
            this::confirmDelete;

    private boolean updatingList;

    public CustomBoardLibraryView(

            CustomBoardLibraryController controller,

            GameTheme theme,

            Runnable onCreate,

            Consumer<CustomBoardDefinition> onEdit,

            Runnable onBack) {

        this.controller =
                Objects.requireNonNull(controller);

        this.theme =
                Objects.requireNonNull(theme);

        this.onCreate =
                Objects.requireNonNull(onCreate);

        this.onEdit =
                Objects.requireNonNull(onEdit);

        this.onBack =
                Objects.requireNonNull(onBack);

        palette = GameThemePalette.of(theme);

        root.setId("custom-board-library");

        root.getStyleClass().add("pg-bg");

        root.setPadding(new Insets(16));

        var stylesheet = getClass()
                .getResource("/styles/theme.css");

        if (stylesheet != null) {

            root.getStylesheets().add(
                    stylesheet.toExternalForm());
        }

        root.setTop(createHeader());

        root.setCenter(createWorkspace());

        root.setBottom(createFooter());

        BorderPane.setMargin(

                root.getCenter(),

                new Insets(12, 0, 12, 0));

        configureActions();

        applyTheme(false);

        HighContrast.observe(
                root, this::applyTheme);

        reload();
    }

    public Parent getRoot() {

        return root;
    }

    private HBox createHeader() {

        Label title = Theme.label(

                "Custom Board Studio",

                "pg-title");

        title.setStyle("-fx-font-size: 26px;");

        Label subtitle = Theme.label(

                "Create, organize and edit your boards.",

                "pg-body");

        subtitle.setWrapText(true);

        VBox heading = new VBox(
                3, title, subtitle);

        Region spacer = new Region();

        HBox.setHgrow(
                spacer, Priority.ALWAYS);

        createButton.setId("library-create");

        backButton.setId("library-back");

        HBox header = new HBox(

                12,

                heading,

                spacer,

                createButton,

                backButton);

        header.setAlignment(Pos.CENTER_LEFT);

        header.setPadding(new Insets(12, 16, 12, 16));

        header.getStyleClass().add("pg-card");

        return header;
    }

    private HBox createWorkspace() {

        VBox listPanel = createListPanel();

        VBox previewPanel = createPreviewPanel();

        HBox.setHgrow(
                previewPanel, Priority.ALWAYS);

        return new HBox(
                14, listPanel, previewPanel);
    }

    private VBox createListPanel() {

        Label heading = Theme.label(

                "Saved boards",

                "pg-heading");

        search.setId("library-search");

        search.setPromptText("Search board names");

        search.setText(controller.getSearchText());

        difficulty.setId("library-difficulty");

        difficulty.getItems().setAll(

                ALL_DIFFICULTIES,

                "Easy",

                "Medium",

                "Hard");

        difficulty.setValue(

                controller.getDifficultyFilter() == null

                        ? ALL_DIFFICULTIES

                        : difficultyName(
                                controller.getDifficultyFilter()));

        difficulty.setMaxWidth(Double.MAX_VALUE);

        HBox.setHgrow(
                difficulty, Priority.ALWAYS);

        refreshButton.setId("library-refresh");

        HBox filters = new HBox(

                8,

                difficulty,

                refreshButton);

        filters.setAlignment(Pos.CENTER_LEFT);

        count.setId("library-count");

        boards.setId("library-board-list");

        boards.setAccessibleText("Saved custom boards");

        boards.setCellFactory(list -> new BoardListCell());
        duplicateButton.setId("library-duplicate");
        duplicateButton.setAccessibleText("Duplicate selected board");
        duplicateButton.setMaxWidth(Double.MAX_VALUE);
        duplicateButton.setDisable(true);

        deleteButton.setId("library-delete");
        deleteButton.setAccessibleText("Delete selected board");
        deleteButton.setMaxWidth(Double.MAX_VALUE);
        deleteButton.setDisable(true);

        HBox managementActions = new HBox(
                8, duplicateButton, deleteButton);

        HBox.setHgrow(duplicateButton, Priority.ALWAYS);
        HBox.setHgrow(deleteButton, Priority.ALWAYS);

        VBox.setVgrow(
                boards, Priority.ALWAYS);

        VBox panel = new VBox(
                10,
                heading,
                search,
                filters,
                count,
                boards,
                managementActions);

        panel.setPadding(new Insets(14));

        panel.setMinWidth(280);

        panel.setPrefWidth(390);

        panel.setMaxWidth(460);

        panel.getStyleClass().add("pg-card");

        return panel;
    }

    private VBox createPreviewPanel() {

        selectedName.setId("library-selected-name");

        selectedName.setWrapText(true);

        selectedDetails.setId(
                "library-selected-details");

        selectedDetails.setWrapText(true);

        previewHolder.setId("library-preview");

        previewHolder.setMinSize(0, 0);

        VBox.setVgrow(

                previewHolder,

                Priority.ALWAYS);

        editButton.setId("library-edit");

        editButton.setMaxWidth(Double.MAX_VALUE);

        editButton.setDisable(true);
        playButton.setId("library-play");
        playButton.setMaxWidth(Double.MAX_VALUE);
        playButton.setDisable(true);
        playButton.setVisible(false);
        playButton.setManaged(false);

        HBox actions = new HBox(10, editButton, playButton);

        HBox.setHgrow(editButton, Priority.ALWAYS);
        HBox.setHgrow(playButton, Priority.ALWAYS);

        VBox panel = new VBox(
                10,
                selectedName,
                selectedDetails,
                previewHolder,
                actions);

        panel.setPadding(new Insets(14));

        panel.setMinWidth(300);

        panel.getStyleClass().add("pg-card");

        return panel;
    }

    private HBox createFooter() {

        notice.setId("library-status");

        notice.setWrapText(true);

        notice.setMaxWidth(Double.MAX_VALUE);

        HBox.setHgrow(
                notice, Priority.ALWAYS);

        HBox footer = new HBox(notice);

        footer.setPadding(new Insets(10, 14, 10, 14));

        footer.getStyleClass().add("pg-card-soft");

        return footer;
    }

    private void configureActions() {
        duplicateButton.setOnAction(
                event -> duplicateSelectedBoard());

        deleteButton.setOnAction(
                event -> deleteSelectedBoard());

        search.textProperty().addListener(

                (observable, previous, current) -> {

                    controller.setSearchText(current);

                    renderCatalog();
                });

        difficulty.valueProperty().addListener(

                (observable, previous, current) -> {

                    if (current == null) {
                        return;
                    }

                    controller.setDifficultyFilter(

                            ALL_DIFFICULTIES.equals(current)

                                    ? null

                                    : GameDifficulty
                                            .fromSelection(current));

                    renderCatalog();
                });

        boards.getSelectionModel()

                .selectedItemProperty()

                .addListener(

                        (observable, previous, current) -> {

                            if (!updatingList) {

                                showSelection(current);
                            }
                        });

        createButton.setOnAction(
                event -> onCreate.run());

        backButton.setOnAction(
                event -> onBack.run());

        refreshButton.setOnAction(
                event -> reload());

        editButton.setOnAction(event -> {

            CustomBoardDefinition selected =
                    boards.getSelectionModel()
                            .getSelectedItem();

            if (selected != null) {

                onEdit.accept(selected);
            }
        });
    }

    public void reload() {

        try {

            controller.reload();

            int unreadable =
                    controller.getUnreadableFiles().size();

            if (unreadable == 0) {

                notice.setText(

                        "Your custom boards are saved "
                                + "on this computer.");

            } else {

                notice.setText(

                        unreadable

                                + " board file(s) could not be loaded. "
                                + "Other saved boards are available.");
            }

        } catch (IOException failure) {

            notice.setText(

                    "Could not load saved boards. "

                            + failure.getMessage());
        }

        renderCatalog();
    }

    private void renderCatalog() {

        CustomBoardDefinition previous =
                boards.getSelectionModel()
                        .getSelectedItem();

        UUID previousId = previous == null

                ? null

                : previous.id();

        updatingList = true;

        try {

            boards.getItems().setAll(
                    controller.getVisibleBoards());

            int selectedIndex = -1;

            for (int i = 0;
                    i < boards.getItems().size();
                    i++) {

                if (boards.getItems()
                        .get(i).id().equals(previousId)) {

                    selectedIndex = i;

                    break;
                }
            }

            if (selectedIndex >= 0) {

                boards.getSelectionModel()
                        .select(selectedIndex);

            } else if (!boards.getItems().isEmpty()) {

                boards.getSelectionModel()
                        .selectFirst();

            } else {

                boards.getSelectionModel()
                        .clearSelection();
            }

        } finally {

            updatingList = false;
        }

        count.setText(

                controller.getVisibleCount()

                        + " of "

                        + controller.getTotalCount()

                        + " boards");

        Label placeholder = Theme.label(

                controller.getTotalCount() == 0

                        ? "No saved boards yet."

                        : "No boards match your filters.",

                "pg-body");

        placeholder.setWrapText(true);

        boards.setPlaceholder(placeholder);

        showSelection(

                boards.getSelectionModel()
                        .getSelectedItem());
    }

    private void showSelection(
            CustomBoardDefinition board) {

        previewHolder.getChildren().clear();

        editButton.setDisable(board == null);
        duplicateButton.setDisable(board == null);
        deleteButton.setDisable(board == null);
        playButton.setDisable(
                board == null || onPlay == null);

        if (board == null) {

            selectedName.setText(
                    "Board preview");

            selectedDetails.setText("");

            Label empty = Theme.label(

                    "Create a new board or select "
                            + "a saved board.",

                    "pg-body");

            empty.setWrapText(true);

            previewHolder.getChildren().add(empty);

            return;
        }

        selectedName.setText(board.name());

        int size = board.difficulty().getBoardSize();

        selectedDetails.setText(

                difficultyName(board.difficulty())

                        + " \u00B7 "

                        + size + " \u00D7 " + size

                        + " \u00B7 Updated "

                        + DATE.format(board.updatedAt()));

        CustomBoardGridView preview =

                new CustomBoardGridView(

                        board.openEditor(),

                        theme);

        preview.setMinSize(260, 260);

        preview.setPrefSize(480, 480);

        // The library preview is not an editor.
        preview.setMouseTransparent(true);

        preview.setFocusTraversable(false);

        preview.setAccessibleText(

                "Read-only preview of "
                        + board.name());

        preview.getChildrenUnmodifiable()

                .forEach(node -> {

                    if (node instanceof Button button) {

                        button.setFocusTraversable(false);

                        button.setAccessibleRole(
                                AccessibleRole.TEXT);
                    }
                });

        previewHolder.getChildren().add(preview);
    }

    private void applyTheme(boolean highContrast) {

        palette = GameThemePalette.of(
                theme, highContrast);

        GameThemeStyler.apply(
                root, theme, highContrast);

        boards.setStyle(

                "-fx-background-color: "
                        + palette.surface() + ";"

                + "-fx-control-inner-background: "
                        + palette.surface() + ";"

                + "-fx-border-color: "
                        + palette.border() + ";"

                + "-fx-background-radius: 10;"

                + "-fx-border-radius: 10;"

                + "-fx-focus-color: "
                        + palette.frame() + ";");

        boards.refresh();
    }

    private static String difficultyName(
            GameDifficulty difficulty) {

        return switch (difficulty) {

            case EASY -> "Easy";

            case MEDIUM -> "Medium";

            case HARD -> "Hard";
        };
    }

    private final class BoardListCell
            extends ListCell<CustomBoardDefinition> {

        private final Label nameLabel =
                Theme.label("", "pg-heading");

        private final Label detailsLabel =
                Theme.label("", "pg-body");

        private final VBox content =
                new VBox(4, nameLabel, detailsLabel);

        private BoardListCell() {

            nameLabel.setWrapText(true);

            detailsLabel.setWrapText(true);

            selectedProperty().addListener(

                    (observable, previous, current) ->

                            updateColors());
        }

        @Override
        protected void updateItem(

                CustomBoardDefinition board,

                boolean empty) {

            super.updateItem(board, empty);

            if (empty || board == null) {

                setText(null);

                setGraphic(null);

                setAccessibleText("");

            } else {

                nameLabel.setText(board.name());

                int size =
                        board.difficulty().getBoardSize();

                detailsLabel.setText(

                        difficultyName(board.difficulty())

                                + " \u00B7 "

                                + size + " \u00D7 " + size

                                + "\nUpdated "

                                + DATE.format(board.updatedAt()));

                setText(null);

                setGraphic(content);

                setAccessibleText(

                        board.name()

                                + ", "

                                + difficultyName(
                                        board.difficulty()));
            }

            updateColors();
        }

        private void updateColors() {

            boolean selected =
                    isSelected() && !isEmpty();

            String background = selected

                    ? palette.accent()

                    : palette.surface();

            String foreground = selected

                    ? palette.accentText()

                    : palette.text();

            String secondary = selected

                    ? palette.accentText()

                    : palette.mutedText();

            setStyle(

                    "-fx-background-color: "

                            + background + ";"

                    + "-fx-border-color: transparent "
                        + "transparent "

                            + palette.border()

                            + " transparent;"

                    + "-fx-padding: 12;");

            nameLabel.setStyle(

                    "-fx-text-fill: "

                            + foreground + ";");

            detailsLabel.setStyle(

                    "-fx-text-fill: "

                            + secondary + ";");
        }
    }
    public void setOnPlay(
            Consumer<CustomBoardDefinition> onPlay) {

        this.onPlay = Objects.requireNonNull(onPlay);

        playButton.setVisible(true);
        playButton.setManaged(true);

        playButton.setDisable(
                boards.getSelectionModel()
                        .getSelectedItem() == null);

        playButton.setOnAction(event -> {

            CustomBoardDefinition selected =
                    boards.getSelectionModel()
                            .getSelectedItem();

            if (selected != null) {
                this.onPlay.accept(selected);
            }
        });
    }
    private void duplicateSelectedBoard() {

        CustomBoardDefinition selected =
                boards.getSelectionModel().getSelectedItem();

        if (selected == null) {
            return;
        }

        try {

            CustomBoardDefinition copy =
                    controller.duplicateBoard(selected.id());

            renderCatalog();

            if (boards.getItems().contains(copy)) {

                boards.getSelectionModel().select(copy);

                notice.setText(
                        "Board duplicated: " + copy.name());

            } else {

                notice.setText(
                        "Board duplicated. The copy is hidden "
                        + "by the current filters.");
            }

        } catch (IOException | IllegalArgumentException failure) {

            reload();

            notice.setText(
                    "Could not duplicate board. "
                    + failure.getMessage());
        }
    }

    private void deleteSelectedBoard() {

        CustomBoardDefinition selected =
                boards.getSelectionModel().getSelectedItem();

        if (selected == null) {
            return;
        }

        String message =
                "Delete \"" + selected.name() + "\"?\n\n"
                + "This action cannot be undone.";

        if (!deleteConfirmation.test(message)) {
            return;
        }

        try {

            boolean deleted =
                    controller.deleteBoard(selected.id());

            renderCatalog();

            notice.setText(deleted
                    ? "Board deleted: " + selected.name()
                    : "The selected board no longer exists.");

        } catch (IOException failure) {

            reload();

            notice.setText(
                    "Could not delete board. "
                    + failure.getMessage());
        }
    }

    /**
     * Allows deterministic confirmation in UI tests.
     */
    void setDeleteConfirmation(
            Predicate<String> confirmation) {

        deleteConfirmation =
                Objects.requireNonNull(confirmation);
    }

    private boolean confirmDelete(String message) {

        ButtonType delete = new ButtonType(
                "Delete Board",
                ButtonBar.ButtonData.OK_DONE);

        Alert dialog = new Alert(
                Alert.AlertType.CONFIRMATION,
                message,
                delete,
                ButtonType.CANCEL);

        dialog.setTitle("Custom Board Studio");
        dialog.setHeaderText("Delete saved board?");

        var owner = root.getScene() == null
                ? null
                : root.getScene().getWindow();

        if (owner != null) {
            dialog.initOwner(owner);
        }

        boolean highContrast = Boolean.TRUE.equals(
                root.getProperties().get("high-contrast-active"));

        GameThemeStyler.apply(
                dialog.getDialogPane(),
                theme,
                highContrast);

        LargeText.inherit(owner, dialog.getDialogPane());

        Button deleteAction = (Button)
                dialog.getDialogPane().lookupButton(delete);

        Button cancelAction = (Button)
                dialog.getDialogPane()
                        .lookupButton(ButtonType.CANCEL);

        deleteAction.setDefaultButton(false);
        cancelAction.setDefaultButton(true);

        return dialog.showAndWait()
                .filter(delete::equals)
                .isPresent();
    }
}