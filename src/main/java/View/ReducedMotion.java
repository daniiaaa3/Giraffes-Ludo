package View;

import java.util.function.Consumer;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.stage.Window;

public final class ReducedMotion {

    private static final Object ENABLED = new Object();

    private ReducedMotion() {
    }

    private static BooleanProperty property(Scene scene) {

        return (BooleanProperty) scene.getProperties()
                .computeIfAbsent(ENABLED,
                        key -> new SimpleBooleanProperty(false));
    }

    public static void setEnabled(Scene scene, boolean enabled) {
        property(scene).set(enabled);
    }

    public static boolean isEnabled(Scene scene) {
        return scene != null && property(scene).get();
    }

    public static boolean isEnabled(Node node) {
        return node != null && isEnabled(node.getScene());
    }

    public static boolean isEnabledFor(Window owner) {
        return owner != null && isEnabled(owner.getScene());
    }

    static void observe(Node node, Consumer<Boolean> update) {

        ChangeListener<Boolean> listener =
                (observable, previous, current) ->
                        update.accept(current);

        node.sceneProperty().addListener(
                (observable, previous, current) -> {

                    if (previous != null) {
                        property(previous).removeListener(listener);
                    }

                    if (current != null) {
                        property(current).addListener(listener);
                    }

                    update.accept(isEnabled(current));
                });

        if (node.getScene() != null) {
            property(node.getScene()).addListener(listener);
        }

        update.accept(isEnabled(node));
    }
    public static void inherit(Window owner, Node node) {

        boolean enabled = isEnabledFor(owner);

        if (node.getScene() != null) {
            setEnabled(node.getScene(), enabled);
        }

        node.sceneProperty().addListener(
                (observable, previous, current) -> {

                    if (current != null) {
                        setEnabled(current, enabled);
                    }
                });
    }

    static void playDecorative(
            Node node, javafx.animation.Animation animation) {

        observe(node, reduced -> {

            animation.stop();

            if (node.getScene() == null || reduced) {

                node.setOpacity(1);
                node.setTranslateX(0);
                node.setTranslateY(0);
                node.setScaleX(1);
                node.setScaleY(1);

            } else {
                animation.playFromStart();
            }
        });
    }
}