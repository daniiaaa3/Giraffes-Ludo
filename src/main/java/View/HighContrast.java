package View;

import java.util.function.Consumer;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.Scene;

public final class HighContrast {

    private static final Object KEY = new Object();

    private HighContrast() {
    }

    private static BooleanProperty property(Scene scene) {
        return (BooleanProperty) scene.getProperties()
                .computeIfAbsent(KEY,
                        key -> new SimpleBooleanProperty(false));
    }

    public static void setEnabled(Scene scene, boolean enabled) {
        property(scene).set(enabled);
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
                        update.accept(property(current).get());
                    }
                });

        if (node.getScene() != null) {
            property(node.getScene()).addListener(listener);
            update.accept(property(node.getScene()).get());
        }
    }
}