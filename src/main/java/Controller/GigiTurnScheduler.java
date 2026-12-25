package Controller;

import java.util.Objects;
import javafx.animation.PauseTransition;
import javafx.util.Duration;

/** One cancellable, non-blocking action on the JavaFX thread. */
final class GigiTurnScheduler {
    private final PauseTransition pending = new PauseTransition();
    private boolean closed;

    void after(double millis, Runnable action) {
        if (closed) return;
        Objects.requireNonNull(action);
        cancel();
        pending.setDuration(Duration.millis(millis));
        pending.setOnFinished(event -> {
            pending.setOnFinished(null);
            if (!closed) action.run();
        });
        pending.playFromStart();
    }

    void cancel() {
        pending.stop();
        pending.setOnFinished(null);
    }

    void close() {
        closed = true;
        cancel();
    }
}
