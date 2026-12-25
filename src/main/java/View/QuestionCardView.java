
package View;

import java.util.Objects;

import Model.Question;
import Model.QuestionDifficulty;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Visual card for educational questions.
 *
 * MVC Component: View
 * Iteration: 3
 */
public final class QuestionCardView extends VBox {

    private record CardDesign(
            String accent,
            String background,
            String symbol,
            int steps) {
    }

    public QuestionCardView(Question question) {
        this(question, PopupTheme.classic());
    }

    public QuestionCardView(
            Question question, PopupTheme colors) {

        Objects.requireNonNull(question);

        CardDesign original =
                designFor(question.getDifficulty());

        CardDesign design = new CardDesign(
                colors.semanticAccent(original.accent()),
                colors.semanticBackground(original.background()),
                original.symbol(),
                original.steps());

        setId("question-card");

        setAlignment(Pos.CENTER);

        setSpacing(7);

        setPadding(new Insets(14));

        setPrefWidth(510);
        setMaxWidth(510);

        setStyle(
                "-fx-background-color: "
                + design.background() + ";"
                + "-fx-background-radius: 20;"
                + "-fx-border-color: "
                + design.accent() + ";"
                + "-fx-border-width: 1.5;"
                + "-fx-border-radius: 20;");

        setEffect(new DropShadow(
                12,
                Color.web(design.accent(), 0.18)));

        Label brand = createLabel(
                "GIRAFFES LUDO | EDUCATIONAL CHALLENGE",
                10,
                design.accent());

        Label symbol = createLabel(
                design.symbol(),
                30,
                design.accent());

        symbol.setMinSize(44, 44);
        symbol.setMaxSize(44, 44);

        symbol.setStyle(
                symbol.getStyle()
                + "-fx-background-color: " + colors.surface("#FFFFFF") + ";"
                + "-fx-background-radius: 50;"
                + "-fx-border-color: "
                + design.accent() + ";"
                + "-fx-border-radius: 50;");

        Label title = createLabel(
                "Question Time!",
                23,
                colors.text("#592A42"));

        Label difficulty = createLabel(
                question.getDifficulty().name()
                + "  |  ±" + design.steps()
                + (design.steps() == 1
                    ? " STEP" : " STEPS"),
                12,
                design.accent());

        difficulty.setId("question-card-difficulty");

        Label questionText = createLabel(
                question.getText(),
                17,
                colors.text("#592A42"));

        questionText.setId("question-card-text");

        questionText.setWrapText(true);
        questionText.setMaxWidth(460);

        getChildren().addAll(
                brand,
                symbol,
                title,
                difficulty,
                questionText);
    }

    private static CardDesign designFor(
            QuestionDifficulty difficulty) {

        return switch (difficulty) {

            case EASY -> new CardDesign(
                    "#36876A",
                    "#E7F7EF",
                    "★",
                    1);

            case MEDIUM -> new CardDesign(
                    "#94702A",
                    "#FFF5DE",
                    "✦",
                    2);

            case HARD -> new CardDesign(
                    "#A14B63",
                    "#FCE9EF",
                    "◆",
                    3);
        };
    }

    private Label createLabel(
            String text,
            int size,
            String color) {

        Label label = new Label(text);

        label.setAlignment(Pos.CENTER);

        label.setStyle(
                "-fx-font-family: 'Nunito';"
                + "-fx-font-size: " + size + "px;"
                + "-fx-font-weight: bold;"
                + "-fx-text-alignment: center;"
                + "-fx-text-fill: " + color + ";");

        return label;
    }
}
