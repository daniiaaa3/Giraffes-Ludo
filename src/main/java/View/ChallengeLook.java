package View;

import Model.ChallengeType;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/**
 * The illustration and colours of each challenge, shared by the selection
 * cards, the in-game progress panel and the result card so a challenge
 * always looks the same.
 *
 * MVC Component: View.
 */
record ChallengeLook(GameIcons.Kind icon, String ink, String badge) {

    static ChallengeLook of(ChallengeType type) {
        return switch (type) {
            case CAPTURE -> new ChallengeLook(GameIcons.Kind.TARGET, "#C0334F", "#FDE3E8");
            case QUIZ_MASTER -> new ChallengeLook(GameIcons.Kind.QUESTION, "#8A3F8F", "#F6E4F7");
            case DOUBLE_BLOCK -> new ChallengeLook(GameIcons.Kind.BLOCKS, "#2F6DB5", "#E1EEFB");
            case HOME_SPRINT -> new ChallengeLook(GameIcons.Kind.HOUSE, "#2E8B63", "#DDF4E8");
            case SAFE_ZONE -> new ChallengeLook(GameIcons.Kind.SHIELD, "#1E8A8F", "#DAF3F4");
            case QUIZ_STREAK -> new ChallengeLook(GameIcons.Kind.BOLT, "#B4701A", "#FFF1D6");
            case COMBO_HERO -> new ChallengeLook(GameIcons.Kind.STAR, "#6A45B8", "#EBE3FA");
        };
    }

    /** A round badge with the challenge illustration, {@code diameter} wide. */
    Node badgeNode(double diameter) {
        Circle disc = new Circle(diameter / 2, Color.web(badge));
        Node art = GameIcons.create(icon, diameter * 0.58, Color.web(ink));
        StackPane stack = new StackPane(disc, art);
        stack.setMinSize(diameter, diameter);
        stack.setMaxSize(diameter, diameter);
        return stack;
    }
}
