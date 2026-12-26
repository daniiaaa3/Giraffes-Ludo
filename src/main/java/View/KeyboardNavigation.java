package View;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import Model.Piece;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;

public final class KeyboardNavigation {

    private static final Object ENABLED = new Object();
    private static final Object CHOICE = new Object();

    private KeyboardNavigation() {
    }

    private record Choice(Piece piece, Runnable action) {
    }

    private static BooleanProperty property(Scene scene) {

        return (BooleanProperty) scene.getProperties()
                .computeIfAbsent(ENABLED,
                        key -> new SimpleBooleanProperty(false));
    }

    public static void setEnabled(
            Scene scene, boolean enabled) {

        property(scene).set(enabled);
    }

    public static boolean isEnabled(Scene scene) {

        return scene != null && property(scene).get();
    }

    private static void observe(
            Node node, Consumer<Boolean> update) {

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
                    } else {
                        update.accept(false);
                    }
                });

        update.accept(isEnabled(node.getScene()));

        if (node.getScene() != null) {
            property(node.getScene()).addListener(listener);
        }
    }

    static void registerPiece(
            Node node, Piece piece, Runnable action) {

        node.getProperties().put(
                CHOICE, new Choice(piece, action));

        node.getStyleClass().add(
                "keyboard-selectable-piece");

        if (!node.getStyleClass()
                .contains("recommended-piece")) {

            node.setAccessibleText(
                    piece.getColor().name()
                    + " piece " + (piece.getId() + 1));
        }

        observe(node, enabled -> {

            node.setFocusTraversable(enabled);

            node.setAccessibleHelp(enabled
                    ? "Press Enter to move this piece"
                    : null);
        });
    }

    static void install(
            Parent root,
            Button roll,
            Button hint,
            Label help,
            BooleanSupplier busy) {

        observe(root, enabled -> {

            root.getStyleClass().remove(
                    "keyboard-navigation-active");

            if (enabled) {
                root.getStyleClass().add(
                        "keyboard-navigation-active");
            }

            help.setVisible(enabled);
            help.setManaged(enabled);
        });

        root.addEventFilter(
                KeyEvent.KEY_PRESSED, event -> {

            Scene scene = root.getScene();

            if (!isEnabled(scene)
                    || busy.getAsBoolean()
                    || event.isControlDown()
                    || event.isMetaDown()
                    || event.isAltDown()) {
                return;
            }

            switch (event.getCode()) {

                case R -> {

                    if (!roll.isDisabled()) {
                        roll.fire();
                        event.consume();
                    }
                }

                case H -> {

                    if (!hint.isDisabled()) {
                        hint.fire();
                        event.consume();
                    }
                }

                case LEFT, UP -> {

                    if (moveFocus(root, -1)) {
                        event.consume();
                    }
                }

                case RIGHT, DOWN -> {

                    if (moveFocus(root, 1)) {
                        event.consume();
                    }
                }

                case ENTER, SPACE -> {

                    Node focused = scene.getFocusOwner();

                    if (focused != null
                            && !focused.isDisabled()
                            && focused.getProperties().get(CHOICE)
                                    instanceof Choice choice) {

                        choice.action().run();
                        event.consume();
                    }
                }

                default -> {
                    // Keep normal JavaFX keyboard behavior.
                }
            }
        });
    }

    private static boolean moveFocus(
            Parent root, int direction) {

        List<Node> choices = new ArrayList<>();

        collectChoices(root, choices);

        if (choices.isEmpty()) {
            return false;
        }

        choices.sort(Comparator.comparingInt(node ->
                ((Choice) node.getProperties().get(CHOICE))
                        .piece().getId()));

        Node focused = root.getScene().getFocusOwner();

        int current = choices.indexOf(focused);

        int next;

        if (current < 0) {
            next = direction > 0 ? 0 : choices.size() - 1;
        } else {
            next = Math.floorMod(
                    current + direction, choices.size());
        }

        choices.get(next).requestFocus();

        return true;
    }

    private static void collectChoices(
            Node node, List<Node> choices) {

        if (!node.isVisible() || node.isDisabled()) {
            return;
        }

        if (node.isFocusTraversable()
                && node.getProperties().containsKey(CHOICE)) {

            choices.add(node);
        }

        if (node instanceof Parent parent) {

            for (Node child : parent.getChildrenUnmodifiable()) {
                collectChoices(child, choices);
            }
        }
    }
}