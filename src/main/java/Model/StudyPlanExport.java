package Model;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.List;
import java.util.Objects;

/** Local CSV export of current study cards; contains no answer keys or account data. */
public final class StudyPlanExport {
    private StudyPlanExport() {}

    public static void write(Path destination, StudyPlanner.Plan plan,
                             List<StudyPlanner.Card> selected) throws IOException {
        Path target = Objects.requireNonNull(destination).toAbsolutePath().normalize();
        if (!target.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) {
            throw new IllegalArgumentException("Choose a .csv destination.");
        }
        Objects.requireNonNull(plan);
        List<StudyPlanner.Card> cards = List.copyOf(selected);
        if (!plan.cards().containsAll(cards)) {
            throw new IllegalArgumentException("Export contains cards outside the plan.");
        }
        Path temporary = Files.createTempFile(target.getParent(), "study-plan-", ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                row(writer, List.of("Plan date", "Question ID", "Question", "Difficulty", "Study status",
                        "Attempts", "Correct answers", "Interval days", "Last answered", "Next review"));
                for (StudyPlanner.Card card : cards) {
                    row(writer, List.of(plan.today().toString(), card.question().getId(),
                            card.question().getText(), card.question().getDifficulty().name(),
                            card.status().title(), Integer.toString(card.attempts()),
                            Integer.toString(card.correctAnswers()), Integer.toString(card.intervalDays()),
                            card.lastAnswered() == null ? "" : card.lastAnswered().toString(),
                            card.nextReview() == null ? "" : card.nextReview().toString()));
                }
            }
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private static void row(BufferedWriter writer, List<String> fields) throws IOException {
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(field(fields.get(i)));
        }
        writer.write("\r\n");
    }

    /** Quote all cells; neutralize values that spreadsheet software treats as formulas. */
    static String field(String text) {
        String leading = text.stripLeading();
        if ((!leading.isEmpty() && "=+-@".indexOf(leading.charAt(0)) >= 0)
                || text.startsWith("\t") || text.startsWith("\r") || text.startsWith("\n")) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }
}
