package Model;

import java.util.Objects;
import java.util.Random;

/**
 * Selects a surprise event according to its
 * assigned probability in Table 2.
 *
 * MVC Component: Model
 * SRS Requirements: FR-3.6
 * Iteration: 3
 */
public class SurpriseEventSelector {

    private final Random random;

    public SurpriseEventSelector() {
        this(new Random());
    }

    public SurpriseEventSelector(Random random) {
        this.random = Objects.requireNonNull(random);
    }

    public SurpriseEvent selectEvent() {

        int value = random.nextInt(100);
        int cumulative = 0;

        for (SurpriseEvent event : SurpriseEvent.values()) {

            cumulative += event.getProbability();

            if (value < cumulative) {
                return event;
            }
        }

        throw new IllegalStateException(
                "Invalid surprise event probabilities.");
    }
}