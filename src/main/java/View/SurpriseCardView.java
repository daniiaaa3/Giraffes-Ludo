
package View;

import java.util.Objects;

import Model.SurpriseEvent;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.effect.DropShadow;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/**
 * Animated visual card for surprise events.
 *
 * MVC Component: View
 * Iteration: 3
 */
public final class SurpriseCardView extends StackPane {

    private static final double CARD_WIDTH = 300;
    private static final double CARD_HEIGHT = 290;

    private final VBox cardBack;
    private final VBox cardFront;

    private final SurpriseEvent event;
    private final PopupTheme colors;

    private boolean revealed;
    private boolean revealing;

    private Timeline revealAnimation;

    private record CardDesign(
            String title,
            String symbol,
            String accent,
            String background,
            String category) {
    }

    public SurpriseCardView(
            SurpriseEvent event, String message) {

        this(event, message, PopupTheme.classic());
    }

    public SurpriseCardView(
            SurpriseEvent event, String message,
            PopupTheme colors) {

        this.colors = colors;

        this.event = Objects.requireNonNull(event);

        Objects.requireNonNull(message);

        CardDesign original = designFor(event);

        CardDesign design = new CardDesign(
                original.title(),
                original.symbol(),
                colors.semanticAccent(original.accent()),
                colors.semanticBackground(original.background()),
                original.category());

        setId("surprise-card");

        setMinSize(CARD_WIDTH, CARD_HEIGHT);
        setPrefSize(CARD_WIDTH, CARD_HEIGHT);
        setMaxSize(CARD_WIDTH, CARD_HEIGHT);

        setAlignment(Pos.CENTER);

        cardBack = createCardBack();

        cardFront = createCardFront(
                design, message);

        cardFront.setVisible(false);

        getChildren().addAll(
                cardBack, cardFront);

        setAccessibleText("Mystery surprise card");
    }

    /**
     * Visual design for each existing surprise event.
     */
    private static CardDesign designFor(
            SurpriseEvent event) {

        return switch (event) {

            case DIRECT_TO_FINISH ->
                new CardDesign(
                    "Direct to Finish",
                    "🏆",
                    "#94702A",
                    "#FFF6DC",
                    "REWARD");

            case MOVE_OPPONENT_BACKWARD ->
                new CardDesign(
                    "Opponent Backward",
                    "⚔",
                    "#79539B",
                    "#F3E9FD",
                    "ADVANTAGE");

            case RETURN_TO_CASTLE ->
                new CardDesign(
                    "Return to Castle",
                    "♜",
                    "#A14B63",
                    "#FCE9EF",
                    "PENALTY");

            case MOVE_BACKWARD_THREE ->
                new CardDesign(
                    "Three Steps Back",
                    "↶",
                    "#B16D32",
                    "#FFF0E3",
                    "PENALTY");

            case SKIP_NEXT_TURN ->
                new CardDesign(
                    "Skip Next Turn",
                    "Ⅱ",
                    "#AC4358",
                    "#FCE9EC",
                    "PENALTY");

            case ULTRABOOST_BONUS_TURN ->
                new CardDesign(
                    "UltraBoost",
                    "⚡",
                    "#36876A",
                    "#E7F7EF",
                    "BONUS ROLL");
        };
    }

    /**
     * The hidden side of the card.
     */
    private VBox createCardBack() {

        Label brand = createLabel(
                "GIRAFFES LUDO", 12,
                colors.muted("#EBD4AA"));

        Label symbol = createSymbol(
                "?",
                colors.text("#F5DDA8"),
                colors.soft("#75445F"));

        Label title = createLabel(
                "SURPRISE!", 28,
                colors.text("#FFFFFF"));

        Label subtitle = createLabel(
                "A mystery awaits", 13,
                colors.muted("#EBD4AA"));

        VBox back = new VBox(
                18, brand, symbol, title, subtitle);

        back.setId("surprise-card-back");

        back.setAlignment(Pos.CENTER);
        back.setPadding(new Insets(20));

        String background =
                "linear-gradient(to bottom right, "
                + colors.soft("#985B83") + ", "
                + colors.surface("#49263E") + ")";

        back.setStyle(
                "-fx-background-color: " + background + ";"
                + "-fx-background-radius: 22;"
                + "-fx-border-color: "
                + colors.primary("#DFB979") + ";"
                + "-fx-border-width: 2;"
                + "-fx-border-radius: 22;");

        back.setEffect(new DropShadow(
                22, Color.rgb(73, 38, 62, 0.30)));

        return back;
    }

    /**
     * The revealed side with the actual event.
     */
    private VBox createCardFront(
            CardDesign design, String message) {

        Label category = createLabel(
                design.category(),
                12,
                design.accent());

        Label symbol = createSymbol(
                design.symbol(),
                design.accent(),
                colors.surface("#FFFFFF"));

        Label title = createLabel(
                design.title(),
                23,
                colors.text("#592A42"));

        title.setId("surprise-card-title");

        Label description = createLabel(
                message,
                14,
                colors.text("#592A42"));

        description.setId("surprise-card-message");

        description.setWrapText(true);
        description.setMaxWidth(255);

        Label brand = createLabel(
                "GIRAFFES LUDO",
                10,
                design.accent());

        VBox front = new VBox(
                12,
                category,
                symbol,
                title,
                description,
                brand);

        front.setId("surprise-card-front");

        front.setAlignment(Pos.CENTER);

        front.setPadding(new Insets(18));

        front.setStyle(
                "-fx-background-color: "
                + design.background() + ";"
                + "-fx-background-radius: 22;"
                + "-fx-border-color: "
                + design.accent() + ";"
                + "-fx-border-width: 2;"
                + "-fx-border-radius: 22;");

        front.setEffect(new DropShadow(
                22, Color.web(design.accent(), 0.28)));

        return front;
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

    private Label createSymbol(
            String text,
            String color,
            String background) {

        Label symbol = createLabel(
                text, 42, color);

        symbol.setMinSize(86, 86);
        symbol.setPrefSize(86, 86);
        symbol.setMaxSize(86, 86);

        symbol.setStyle(
                symbol.getStyle()
                + "-fx-background-color: "
                + background + ";"
                + "-fx-background-radius: 50;"
                + "-fx-border-color: "
                + color + ";"
                + "-fx-border-width: 1.5;"
                + "-fx-border-radius: 50;");

        return symbol;
    }

    /**
     * Reveals the selected event using a card flip.
     * Uses the shared animation timing mechanism.
     */
    public void playReveal(Runnable onFinished) {

        if (revealing || revealed) {
            return;
        }

        revealing = true;
        if (ReducedMotion.isEnabled(this)) {

            cardBack.setVisible(false);
            cardFront.setVisible(true);

            setScaleX(1.0);

            revealed = true;
            revealing = false;

            setAccessibleText(designFor(event).title());

            if (onFinished != null) {
                onFinished.run();
            }

            return;
        }
        revealAnimation = new Timeline(

                new KeyFrame(
                        Motion.ms(0),
                        new KeyValue(
                                scaleXProperty(), 1.0)),

                new KeyFrame(
                        Motion.ms(300),
                        new KeyValue(
                                scaleXProperty(), 1.0)),

                new KeyFrame(
                        Motion.ms(580),
                        action -> {

                            cardBack.setVisible(false);

                            cardFront.setVisible(true);
                        },
                        new KeyValue(
                                scaleXProperty(),
                                0.0,
                                Interpolator.EASE_IN)),

                new KeyFrame(
                        Motion.ms(900),
                        new KeyValue(
                                scaleXProperty(),
                                1.0,
                                Interpolator.EASE_OUT))
        );

        revealAnimation.setOnFinished(action -> {

            revealed = true;

            revealing = false;

            setAccessibleText(
                    designFor(event).title());

            if (onFinished != null) {
                onFinished.run();
            }
        });

        revealAnimation.play();
    }

    public boolean isRevealed() {
        return revealed;
    }

    public boolean isRevealing() {
        return revealing;
    }

    public SurpriseEvent getEvent() {
        return event;
    }
}
