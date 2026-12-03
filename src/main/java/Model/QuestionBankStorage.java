
package Model;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;

/**
 * Saves and loads the administrator-managed question bank.
 * The packaged questions.csv remains unchanged.
 */
public final class QuestionBankStorage {

    private final Path file;

    public QuestionBankStorage(Path file) {
        this.file = Objects.requireNonNull(file);
    }

    public void save(List<Question> questions)
            throws IOException {

        validateBank(questions);

        Properties data = new Properties();
        data.setProperty("count",
                String.valueOf(questions.size()));

        for (int i = 0; i < questions.size(); i++) {
            Question q = questions.get(i);
            String prefix = "question." + i + ".";

            data.setProperty(prefix + "id", q.getId());
            data.setProperty(prefix + "text", q.getText());
            data.setProperty(prefix + "difficulty",
                    q.getDifficulty().name());
            data.setProperty(prefix + "correct",
                    String.valueOf(q.getCorrectAnswerIndex()));
            data.setProperty(prefix + "source",
                    q.getSource());

            for (int j = 0; j < 4; j++) {
                data.setProperty(prefix + "answer." + j,
                        q.getAnswers().get(j));
            }
        }

        Path absolute = file.toAbsolutePath();
        Path parent = absolute.getParent();
        Files.createDirectories(parent);

        Path temporary = Files.createTempFile(
                parent, "questions-", ".tmp");

        try {
            try (OutputStream output =
                    Files.newOutputStream(temporary)) {
                data.store(output, "Giraffes Ludo Question Bank");
            }

            try {
                Files.move(temporary, absolute,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(temporary, absolute,
                        StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    public List<Question> load() throws IOException {

        Properties data = new Properties();

        try (InputStream input = Files.newInputStream(file)) {
            data.load(input);
        }

        try {
            int count = Integer.parseInt(
                    required(data, "count"));

            if (count < QuestionManagementService.MIN_QUESTIONS) {
                throw new IllegalStateException(
                        "Stored question bank has fewer than 30 questions.");
            }

            List<Question> questions = new ArrayList<>();

            for (int i = 0; i < count; i++) {
                String prefix = "question." + i + ".";

                List<String> answers = new ArrayList<>();

                for (int j = 0; j < 4; j++) {
                    answers.add(required(data,
                            prefix + "answer." + j));
                }

                questions.add(new Question(
                        required(data, prefix + "id"),
                        required(data, prefix + "text"),
                        QuestionDifficulty.valueOf(
                                required(data,
                                        prefix + "difficulty")),
                        answers,
                        Integer.parseInt(
                                required(data, prefix + "correct")),
                        required(data, prefix + "source")
                ));
            }

            validateBank(questions);
            return List.copyOf(questions);

        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Stored question data is invalid.", e);
        }
    }

    public boolean exists() {
        return Files.isRegularFile(file);
    }

    private static String required(
            Properties data, String key) {

        String value = data.getProperty(key);

        if (value == null) {
            throw new IllegalStateException(
                    "Missing question property: " + key);
        }

        return value;
    }

    private static void validateBank(
            List<Question> questions) {

        Objects.requireNonNull(questions);

        if (questions.size()
                < QuestionManagementService.MIN_QUESTIONS) {
            throw new IllegalStateException(
                    "At least 30 questions are required.");
        }

        Set<String> ids = new HashSet<>();
        Set<QuestionDifficulty> difficulties =
                new HashSet<>();

        for (Question question : questions) {
            Objects.requireNonNull(question);

            if (!ids.add(question.getId())) {
                throw new IllegalStateException(
                        "Duplicate question ID: "
                        + question.getId());
            }

            difficulties.add(question.getDifficulty());
        }

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {
            if (!difficulties.contains(difficulty)) {
                throw new IllegalStateException(
                        "No questions for difficulty: "
                        + difficulty);
            }
        }
    }
}
