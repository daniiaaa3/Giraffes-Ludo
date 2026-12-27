package View;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.function.Predicate;

import Controller.CustomBoardStudioController;

import Model.CustomBoardEditor;
import Model.CustomBoardEditor.SquareType;
import Model.CustomBoardDefinition;
import Model.EasyBoard.BoardCell;
import Model.GameDifficulty;
import Model.GameTheme;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Interactive editor screen for named custom boards.
 *
 * MVC Component: View
 * Feature: Custom Board Studio
 */
public final class CustomBoardStudioView {

    private final CustomBoardStudioController controller;

    private final GameTheme theme;

    private final Runnable onBack;

    private final Predicate<String> confirmation;

    private final BorderPane root = new BorderPane();

    private final StackPane boardHolder = new StackPane();

    private CustomBoardGridView grid;

    private final Label boardTitle =
            Theme.label("", "pg-heading");

    private final TextField nameField =
            Theme.styled(new TextField(), "pg-field");

    private final ComboBox<GameDifficulty> difficulty =
            Theme.styled(new ComboBox<>(), "pg-combo");

    private final ToggleGroup tools = new ToggleGroup();

    private final Map<SquareType, ToggleButton> toolButtons =
            new EnumMap<>(SquareType.class);

    private final Button undoButton =
            new Button("Undo");

    private final Button redoButton =
            new Button("Redo");

    private final Button clearButton =
            new Button("Clear");

    private final Button randomButton =
            new Button("Randomize");

    private final Button saveButton =
            new Button("Save Board");

    private final Button backButton =
            new Button("Back");

    private final Label status =
            Theme.label("", "pg-body");

    private final Label progressText =
            Theme.label("", "pg-body");

    private final ProgressBar progress =
            new ProgressBar(0);

    private boolean synchronizingDifficulty;

    public CustomBoardStudioView(
            CustomBoardStudioController controller,
            GameTheme theme,
            Runnable onBack) {

        this(controller, theme, onBack, null);
    }

    /**
     * Allows deterministic confirmation behavior
     * in JavaFX tests.
     */
    CustomBoardStudioView(
            CustomBoardStudioController controller,
            GameTheme theme,
            Runnable onBack,
            Predicate<String> confirmation) {

        this.controller =
                Objects.requireNonNull(controller);

        this.theme =
                Objects.requireNonNull(theme);

        this.onBack =
                Objects.requireNonNull(onBack);

        this.confirmation = confirmation == null

                ? this::confirmDiscard

                : confirmation;

        root.setId("custom-board-studio");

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

        rebuildBoard();

        HighContrast.observe(root, enabled ->

                GameThemeStyler.apply(
                        root, this.theme, enabled));

        GameThemeStyler.apply(root, theme);

        refreshState(null);
    }

    public Parent getRoot() {
        return root;
    }

    private HBox createHeader() {

        Label title = Theme.label(
                "Custom Board Studio", "pg-title");

        title.setStyle("-fx-font-size: 26px;");

        Label subtitle = Theme.label(
                "Create your own Ludo board.",
                "pg-body");

        VBox heading = new VBox(
                2, title, subtitle);

        Region spacer = new Region();

        HBox.setHgrow(spacer, Priority.ALWAYS);

        configureButton(
                backButton,
                "studio-back",
                false);

        HBox header = new HBox(
                12,
                heading,
                spacer,
                backButton);

        header.setAlignment(Pos.CENTER_LEFT);

        header.setPadding(new Insets(12, 16, 12, 16));

        header.getStyleClass().add("pg-card");

        return header;
    }

    private HBox createWorkspace() {

        boardHolder.setMinSize(380, 380);

        VBox.setVgrow(
                boardHolder,
                Priority.ALWAYS);

        VBox boardPanel = new VBox(
                8,
                boardTitle,
                boardHolder);

        boardPanel.setPadding(new Insets(14));

        boardPanel.getStyleClass().add("pg-card");

        HBox.setHgrow(
                boardPanel,
                Priority.ALWAYS);

        VBox controls = createControls();

        ScrollPane scroll = new ScrollPane(controls);

        scroll.setFitToWidth(true);

        scroll.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.NEVER);

        scroll.getStyleClass().add("pg-scroll");

        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox toolsPanel = new VBox(
                8,
                Theme.label(
                        "Board settings", "pg-heading"),
                scroll);

        toolsPanel.setPadding(new Insets(14));

        toolsPanel.setMinWidth(300);

        toolsPanel.setPrefWidth(340);

        toolsPanel.setMaxWidth(380);

        toolsPanel.getStyleClass().add("pg-card");

        return new HBox(
                14,
                boardPanel,
                toolsPanel);
    }

    private VBox createControls() {

        Label nameLabel = Theme.label(
                "Board name", "pg-body");

        nameLabel.setLabelFor(nameField);

        nameField.setId("studio-name");

        nameField.setPromptText("Enter board name");

        nameField.setText(controller.getName());

        Label difficultyLabel = Theme.label(
                "Difficulty", "pg-body");

        difficultyLabel.setLabelFor(difficulty);

        difficulty.setId("studio-difficulty");

        difficulty.getItems().setAll(
                GameDifficulty.values());

        difficulty.setValue(
                controller.getEditor().getDifficulty());

        difficulty.setMaxWidth(Double.MAX_VALUE);

        Label toolHeading = Theme.label(
                "Square tools", "pg-heading");

        Label instructions = Theme.label(
                "Choose a tool, then select a square.",
                "pg-body");

        instructions.setWrapText(true);

        VBox controls = new VBox(
                7,
                nameLabel,
                nameField,
                difficultyLabel,
                difficulty,
                toolHeading,
                instructions);

        for (SquareType type : new SquareType[] {

                SquareType.SAFE,
                SquareType.QUESTION_EASY,
                SquareType.QUESTION_MEDIUM,
                SquareType.QUESTION_HARD,
                SquareType.SURPRISE,
                SquareType.EMPTY
        }) {

            ToggleButton button =
                    createTool(type);

            controls.getChildren().add(button);
        }

        toolButtons.get(SquareType.SAFE)
                .setSelected(true);

        configureButton(
                undoButton, "studio-undo", false);

        configureButton(
                redoButton, "studio-redo", false);

        configureButton(
                clearButton, "studio-clear", false);

        configureButton(
                randomButton, "studio-randomize", false);

        progress.setId("studio-progress");

        progress.setMaxWidth(Double.MAX_VALUE);

        progress.getStyleClass().add("pg-progress");

        progressText.setId("studio-progress-text");

        controls.getChildren().addAll(

                Theme.label(
                        "Editing actions", "pg-heading"),

                actionRow(undoButton, redoButton),

                actionRow(randomButton, clearButton),

                progressText,

                progress);

        return controls;
    }

    private ToggleButton createTool(SquareType type) {

        ToggleButton button = new ToggleButton();

        button.setId("studio-tool-" + type.name());

        button.setToggleGroup(tools);

        button.setUserData(type);

        button.getStyleClass().add("pg-seg");

        button.setAlignment(Pos.CENTER_LEFT);

        button.setPadding(
                new Insets(7, 10, 7, 10));

        button.setMaxWidth(Double.MAX_VALUE);

        button.setOnAction(event -> {

            // Always retain one selected tool.
            button.setSelected(true);

            refreshState(null);
        });

        toolButtons.put(type, button);

        return button;
    }

    private HBox createFooter() {

        status.setId("studio-status");

        status.setWrapText(true);

        status.setMaxWidth(Double.MAX_VALUE);

        HBox.setHgrow(status, Priority.ALWAYS);

        configureButton(
                saveButton,
                "studio-save",
                true);

        saveButton.setMinWidth(130);

        HBox footer = new HBox(
                12,
                status,
                saveButton);

        footer.setPadding(new Insets(12, 16, 12, 16));

        footer.setAlignment(Pos.CENTER_LEFT);

        footer.getStyleClass().add("pg-card");

        return footer;
    }

    private static void configureButton(
            Button button,
            String id,
            boolean primary) {

        button.setId(id);

        button.getStyleClass().add(

                primary

                        ? "pg-btn-primary"

                        : "pg-btn-secondary");

        button.setPadding(
                new Insets(8, 14, 8, 14));
    }

    private static HBox actionRow(
            Button first, Button second) {

        first.setMaxWidth(Double.MAX_VALUE);

        second.setMaxWidth(Double.MAX_VALUE);

        HBox.setHgrow(first, Priority.ALWAYS);

        HBox.setHgrow(second, Priority.ALWAYS);

        return new HBox(
                7, first, second);
    }

    private void configureActions() {

        nameField.textProperty().addListener(
                (observable, previous, current) -> {

                    controller.setName(current);

                    refreshState(null);
                });

        difficulty.valueProperty().addListener(
                (observable, previous, current) -> {

                    if (!synchronizingDifficulty
                            && current != null) {

                        changeDifficulty(current);
                    }
                });

        undoButton.setOnAction(event -> {

            controller.undo();

            refreshState(null);
        });

        redoButton.setOnAction(event -> {

            controller.redo();

            refreshState(null);
        });

        clearButton.setOnAction(event -> {

            controller.clear();

            refreshState(null);
        });

        randomButton.setOnAction(event -> {

            controller.randomize(new Random());

            refreshState(null);
        });

        saveButton.setOnAction(event -> saveBoard());

        backButton.setOnAction(event -> {

            if (!controller.isDirty()

                    || confirmation.test(
                            "Discard unsaved board changes?")) {

                onBack.run();
            }
        });
    }

    private void changeDifficulty(
            GameDifficulty selected) {

        CustomBoardEditor editor =
                controller.getEditor();

        if (editor.getDifficulty() == selected) {
            return;
        }

        boolean hasLayout =
                !editor.getPlacedSquares().isEmpty()

                || editor.canUndo()

                || editor.canRedo();

        if (hasLayout

                && !confirmation.test(
                        "Changing difficulty clears the "
                        + "current layout and editing history. "
                        + "Continue?")) {

            synchronizingDifficulty = true;

            try {

                difficulty.setValue(
                        editor.getDifficulty());

            } finally {

                synchronizingDifficulty = false;
            }

            return;
        }

        controller.changeDifficulty(selected);

        toolButtons.get(SquareType.SAFE)
                .setSelected(true);

        rebuildBoard();

        refreshState(null);
    }

    private void rebuildBoard() {

        CustomBoardEditor editor =
                controller.getEditor();

        grid = new CustomBoardGridView(
                editor,
                theme);

        grid.setOnCellSelected(
                this::onCellSelected);

        boardHolder.getChildren().setAll(grid);

        int size = grid.getBoardSize();

        boardTitle.setText(

                editor.getDifficulty()

                        + " board \u00B7 "

                        + size + " \u00D7 " + size);
    }

    private void onCellSelected(BoardCell cell) {

        if (tools.getSelectedToggle() == null) {
            return;
        }

        SquareType type = (SquareType)

                tools.getSelectedToggle().getUserData();

        try {

            controller.place(cell, type);

            refreshState(null);

        } catch (IllegalArgumentException failure) {

            refreshState(failure.getMessage());
        }
    }

    private void saveBoard() {

        try {

            CustomBoardDefinition board =
                    controller.save();

            nameField.setText(board.name());

            refreshState(
                    "Board saved successfully: "
                            + board.name());

        } catch (IOException failure) {

            refreshState(

                    "Could not save board. "

                            + failure.getMessage());

        } catch (IllegalArgumentException failure) {

            refreshState(failure.getMessage());
        }
    }

    private void refreshState(String message) {

        CustomBoardEditor editor =
                controller.getEditor();

        int placed = 0;

        int required = 0;

        for (var entry : toolButtons.entrySet()) {

            SquareType type = entry.getKey();

            ToggleButton button = entry.getValue();

            if (type == SquareType.EMPTY) {

                button.setText("Eraser");

                button.setDisable(false);

                continue;
            }

            int count = editor.getCount(type);

            int limit = editor.getLimit(type);

            placed += count;

            required += limit;

            button.setText(

                    toolName(type)

                            + "  " + count

                            + " / " + limit);

            button.setDisable(limit == 0);

            button.setAccessibleText(

                    toolName(type)

                            + ", " + count

                            + " of " + limit

                            + " placed");
        }

        undoButton.setDisable(!editor.canUndo());

        redoButton.setDisable(!editor.canRedo());

        clearButton.setDisable(
                editor.getPlacedSquares().isEmpty());

        saveButton.setDisable(
                !controller.canSave());

        progressText.setText(

                placed + " / " + required

                        + " special squares placed");

        progress.setProgress(

                required == 0

                        ? 0

                        : (double) placed / required);

        if (grid != null) {

            grid.refresh();
        }

        if (message != null) {

            status.setText(message);

        } else if (!editor.isComplete()) {

            status.setText(

                    "Place " + (required - placed)

                            + " more special squares.");

        } else if (!controller.getNameError().isEmpty()) {

            status.setText(controller.getNameError());

        } else if (!controller.isDirty()) {

            status.setText(
                    "All changes are saved.");

        } else {

            status.setText(
                    "Board is valid and ready to save.");
        }

        status.setAccessibleText(status.getText());
    }

    private static String toolName(SquareType type) {

        return switch (type) {

            case SAFE -> "\u2605 Safe";

            case QUESTION_EASY -> "?E Easy question";

            case QUESTION_MEDIUM -> "?M Medium question";

            case QUESTION_HARD -> "?H Hard question";

            case SURPRISE -> "\uD83C\uDF81 Surprise";

            case EMPTY -> "Eraser";
        };
    }

    private boolean confirmDiscard(String message) {

        ButtonType discard = new ButtonType(

                "Discard",

                ButtonBar.ButtonData.OK_DONE);

        Alert dialog = new Alert(

                Alert.AlertType.CONFIRMATION,

                message,

                discard,

                ButtonType.CANCEL);

        dialog.setTitle("Custom Board Studio");

        dialog.setHeaderText(null);

        if (root.getScene() != null

                && root.getScene().getWindow() != null) {

            dialog.initOwner(
                    root.getScene().getWindow());
        }

        boolean highContrast = Boolean.TRUE.equals(

                root.getProperties()
                        .get("high-contrast-active"));

        GameThemeStyler.apply(

                dialog.getDialogPane(),

                theme,

                highContrast);

        if (root.getScene() != null) {

            LargeText.inherit(

                    root.getScene().getWindow(),

                    dialog.getDialogPane());
        }

        return dialog.showAndWait()
                .filter(discard::equals)
                .isPresent();
    }
}