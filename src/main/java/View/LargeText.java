package View;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextInputControl;
import javafx.scene.text.Font;

public final class LargeText {

    private static final Object KEY = new Object();

    private static final double SCALE = 1.20;

    private LargeText() {
    }

    public static void setEnabled(Scene scene, boolean enabled) {

        State state = (State) scene.getProperties()
                .computeIfAbsent(KEY, key -> new State(scene));

        state.setEnabled(enabled);
    }

    public static boolean isEnabled(Scene scene) {

        if (scene == null) {
            return false;
        }

        Object value = scene.getProperties().get(KEY);

        return value instanceof State state && state.enabled;
    }
    public static boolean isEnabledFor(
            javafx.stage.Window owner) {

        return owner != null
                && isEnabled(owner.getScene());
    }

    public static void inherit(
            javafx.stage.Window owner, Parent root) {

        if (!isEnabledFor(owner)) {
            return;
        }

        if (root.getScene() != null) {
            setEnabled(root.getScene(), true);
        } else {

            root.sceneProperty().addListener(
                    (observable, previous, current) -> {

                        if (current != null) {
                            setEnabled(current, true);
                        }
                    });
        }
    }

    private record OriginalStyle(
            String original,
            String applied,
            String addition) {
    }

    private static final class State {

        private final Scene scene;

        private final Map<Node, OriginalStyle> styles =
                new IdentityHashMap<>();

        private final Runnable pulse = this::refresh;

        private boolean enabled;

        private State(Scene scene) {

            this.scene = scene;

            scene.rootProperty().addListener(
                    (observable, previous, current) -> {

                        restoreAll();
                        if (previous != null) {
                            previous.getStyleClass().remove("large-text-active");
                        }

                        if (enabled) {
                            current.getStyleClass()
                                    .add("large-text-active");

                            Platform.requestNextPulse();
                        }
                    });
        }

        private void setEnabled(boolean value) {

            if (enabled == value) {
                return;
            }

            enabled = value;

            Parent root = scene.getRoot();

            if (enabled) {

                if (!root.getStyleClass()
                        .contains("large-text-active")) {
                    root.getStyleClass()
                            .add("large-text-active");
                }

                scene.addPostLayoutPulseListener(pulse);

                root.applyCss();
                refresh();

            } else {

                scene.removePostLayoutPulseListener(pulse);

                root.getStyleClass()
                        .remove("large-text-active");

                restoreAll();
                root.applyCss();
            }

            root.requestLayout();
            Platform.requestNextPulse();
        }

        private void refresh() {

            if (!enabled) {
                return;
            }

            for (Node node : List.copyOf(styles.keySet())) {

                if (node.getScene() != scene) {
                    restore(node, styles.remove(node));
                }
            }

            visit(scene.getRoot());
        }

        private void visit(Node node) {

            // Keep the board geometry and symbols unchanged.
            if (node instanceof EasyBoardView
                    || node instanceof AdvancedBoardView) {
                return;
            }

            if (node instanceof Labeled labeled) {

                enlarge(node, labeled.getFont());

                if (labeled.getGraphic() != null) {
                    visit(labeled.getGraphic());
                }

                return;
            }

            if (node instanceof TextInputControl input) {
                enlarge(node, input.getFont());
                return;
            }

            if (node instanceof Parent parent) {

                for (Node child : List.copyOf(
                        parent.getChildrenUnmodifiable())) {
                    visit(child);
                }
            }
        }

        private void enlarge(Node node, Font font) {

            OriginalStyle previous = styles.get(node);

            String current = node.getStyle();

            if (previous != null
                    && current.equals(previous.applied())) {
                return;
            }

            if (previous != null
                    && current.contains(previous.addition())) {

                current = current.replace(previous.addition(), "");

                node.setStyle(current);
                node.applyCss();

                if (node instanceof Labeled labeled) {
                    font = labeled.getFont();

                } else if (node instanceof TextInputControl input) {
                    font = input.getFont();
                }
            }

            double size = Math.round(
                    font.getSize() * SCALE * 10.0) / 10.0;

            String addition =
                    ";-fx-font-size: " + size + "px;";

            String applied = current + addition;

            styles.put(node,
                    new OriginalStyle(current, applied, addition));

            node.setStyle(applied);
        }

        private void restoreAll() {

            for (var entry : styles.entrySet()) {
                restore(entry.getKey(), entry.getValue());
            }

            styles.clear();
        }

        private void restore(Node node, OriginalStyle style) {

            if (style == null) {
                return;
            }

            String current = node.getStyle();

            if (current.equals(style.applied())) {

                node.setStyle(style.original());

            } else if (current.contains(style.addition())) {

                node.setStyle(
                        current.replace(style.addition(), ""));
            }
        }
    }
}