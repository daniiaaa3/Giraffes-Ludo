package View;

import Model.GameTheme;
import Model.StudyPlanner;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Shared styles for the study planner and its independent practice screen. */
final class StudyLook {
    static final String INK = "-edu-512b45";
    static final String MUTED = "-edu-795c6d";
    static final String ACCENT = "-edu-a54876";
    static final String GREEN = "-edu-287d53";
    static final String RED = "-edu-a23f4b";
    static final String BLUE = "-edu-397aae";
    static final String GOLD = "-edu-9d691d";
    static final String SURFACE = "-edu-ffffff";
    static final String SOFT = "-edu-fff8fb";
    static final String BORDER = "-edu-edd9e4";

    private StudyLook() {}

    static BorderPane root(GameTheme theme) {
        BorderPane root = new BorderPane();
        root.setPadding(new Insets(16, 22, 16, 22));
        root.setStyle("-fx-background-color:-edu-fdf3f8;");
        root.getStyleClass().add("education-theme-root");
        if (theme == GameTheme.MIDNIGHT) {
            root.getStyleClass().add("education-midnight");
        }
        GameThemeStyler.apply(root, theme);
        return root;
    }

    static Label label(String text, int size, String color, boolean bold) {
        Label label = new Label(text);
        label.setStyle("-fx-font-size:" + size + "px;-fx-text-fill:" + color
                + ";-fx-font-weight:" + (bold ? "bold" : "normal") + ";");
        label.setWrapText(true);
        label.setMinWidth(0);
        return label;
    }

    static Label title(String text) {
        return label(text, 20, INK, true);
    }

    static Label note(String text) {
        return label(text, 13, MUTED, false);
    }

    static Button button(String id, String text, boolean primary, Runnable action) {
        Button button = new Button(text);
        button.setId(id);
        button.setWrapText(true);
        button.setMinHeight(42);
        button.setMaxWidth(Double.MAX_VALUE);
        button.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-text-fill:"
                + (primary ? "-edu-4e2340" : INK) + ";-fx-background-color:"
                + (primary ? "linear-gradient(to bottom,-edu-fbc1d7,-edu-e995b7)" : SURFACE)
                + ";-fx-background-radius:11;-fx-border-radius:11;-fx-border-color:"
                + (primary ? "-edu-b95e88" : BORDER) + ";-fx-padding:9 14;");
        button.setOnAction(event -> action.run());
        return button;
    }

    static VBox panel(Node... children) {
        VBox box = new VBox(10, children);
        box.setPadding(new Insets(16));
        box.setMinWidth(0);
        box.setStyle("-fx-background-color:" + SURFACE + ";-fx-background-radius:16;"
                + "-fx-border-color:" + BORDER + ";-fx-border-radius:16;"
                + "-fx-effect:dropshadow(gaussian,rgba(113,54,88,0.08),12,0.12,0,3);");
        return box;
    }

    static Region spring() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    static HBox header(String title, String subtitle, Button back) {
        VBox text = new VBox(3, label(title, 30, INK, true), note(subtitle));
        HBox.setHgrow(text, Priority.ALWAYS);
        HBox header = new HBox(14, text, spring(), back);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    static void header(BorderPane root, String heading, String subtitle, Button back) {
        VBox panel = panel(header(heading, subtitle, back));
        BorderPane.setMargin(panel, new Insets(0, 0, 12, 0));
        root.setTop(panel);
    }

    static void scroll(BorderPane root, Node content) {
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background-color:transparent;-fx-background:transparent;"
                + "-fx-border-color:transparent;");
        root.setCenter(scroll);
    }

    static ProgressBar bar(double progress, String color) {
        ProgressBar bar = new ProgressBar(Math.max(0, Math.min(1, progress)));
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.setPrefHeight(12);
        bar.setStyle("-fx-accent:" + color + ";");
        return bar;
    }

    static String statusColor(StudyPlanner.Status status) {
        return switch (status) {
            case MISSED -> RED;
            case OVERDUE, DUE -> GOLD;
            case NEW -> BLUE;
            case SCHEDULED -> GREEN;
        };
    }

    static Label badge(StudyPlanner.Status status) {
        Label label = label(status.title(), 12, statusColor(status), true);
        label.setStyle(label.getStyle() + "-fx-background-color:" + SOFT
                + ";-fx-background-radius:8;-fx-padding:5 8;");
        return label;
    }
}
