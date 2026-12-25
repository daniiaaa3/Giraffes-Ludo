package View;

import java.net.URL;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import Model.GameSetup.PlayerAvatar;

/** Shared original Gigi artwork and compact cards for solo screens. */
final class SoloLook {
    private SoloLook() {}

    static Node mascot(double width, double height, boolean victory) {
        URL url = SoloLook.class.getResource(victory
                ? "/images/victory-giraffe.png" : "/images/menu-mascots.png");
        if (url == null) return AvatarImages.portrait(PlayerAvatar.GIRAFFE, 90, "#DDA3BD");
        try {
            Image image = new Image(url.toExternalForm());
            if (image.isError()) throw new IllegalArgumentException("Missing mascot artwork");
            ImageView picture = new ImageView(image);
            if (!victory) {
                double sx = image.getWidth() / 1774.0;
                double sy = image.getHeight() / 887.0;
                picture.setViewport(new Rectangle2D(193 * sx, sy, 467 * sx, 878 * sy));
            }
            picture.setPreserveRatio(true);
            picture.setSmooth(true);
            picture.setFitWidth(width);
            picture.setFitHeight(height);
            picture.setAccessibleText(victory ? "Gigi with a trophy" : "Gigi, the giraffe guide");
            return picture;
        } catch (RuntimeException unavailable) {
            return AvatarImages.portrait(PlayerAvatar.GIRAFFE, 90, "#DDA3BD");
        }
    }

    static Label wrap(String text, String style) {
        Label l = Theme.label(text, style);
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    static VBox card(double gap, Node... children) {
        VBox box = new VBox(gap, children);
        box.getStyleClass().add("pg-card");
        box.setPadding(new Insets(22));
        box.setFillWidth(true);
        return box;
    }

    static StackPane screen(VBox content) {
        content.setMaxWidth(1000);
        content.setPadding(new Insets(24));
        StackPane centered = new StackPane(content);
        centered.setAlignment(Pos.CENTER);
        ScrollPane scroll = new ScrollPane(centered);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        StackPane root = new StackPane(scroll);
        root.getStyleClass().addAll("menu-root", "pg-bg");
        return root;
    }
}
