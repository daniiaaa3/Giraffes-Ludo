
package Model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Manages educational questions for authenticated administrators.
 * Supports optional persistent storage while enforcing question bank rules.
 */
public final class QuestionManagementService {

    public static final int MIN_QUESTIONS = 30;

    private final AdminAuthenticationService authentication;
    private final List<Question> questions;
    private final QuestionBankStorage storage;

    /**
     * Creates an in-memory question management service.
     * Preserves compatibility with existing tests.
     */
    public QuestionManagementService(
            AdminAuthenticationService authentication,
            QuestionRepository repository) {

        this(authentication, repository, null);
    }

    /**
     * Creates a question management service with optional persistence.
     * Loads saved questions if a storage file already exists.
     */
    public QuestionManagementService(
            AdminAuthenticationService authentication,
            QuestionRepository repository,
            QuestionBankStorage storage) {

        this.authentication =
                Objects.requireNonNull(authentication);
        Objects.requireNonNull(repository);

        this.storage = storage;

        if (storage != null && storage.exists()) {
            try {
                this.questions =
                        new ArrayList<>(storage.load());
            } catch (IOException e) {
                throw new UncheckedIOException(
                        "Failed to load saved questions.", e);
            }
        } else {
            this.questions = new ArrayList<>(
                    repository.getAllQuestions());
        }

        validateQuestionBank();
    }

    /**
     * Ensures the bank contains at least 30 questions,
     * has questions at every difficulty, and has unique IDs.
     */
    private void validateQuestionBank() {

        if (questions.size() < MIN_QUESTIONS) {
            throw new IllegalStateException(
                    "At least 30 questions are required.");
        }

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            if (countByDifficulty(difficulty) == 0) {
                throw new IllegalStateException(
                        "Missing questions for " + difficulty);
            }
        }

        long distinctIds = questions.stream()
                .map(Question::getId)
                .distinct()
                .count();

        if (distinctIds != questions.size()) {
            throw new IllegalStateException(
                    "Duplicate question IDs are not allowed.");
        }
    }

    /**
     * Requires administrator authentication.
     */
    private void requireAdmin() {
        if (!authentication.isAuthenticated()) {
            throw new SecurityException(
                    "Administrator login is required.");
        }
    }

    /**
     * Returns an unmodifiable snapshot of the question bank.
     */
    public List<Question> getAllQuestions() {
        requireAdmin();
        return List.copyOf(questions);
    }

    /**
     * Adds a question with a unique ID.
     */
    public void addQuestion(Question question) {
        requireAdmin();
        Objects.requireNonNull(question);

        if (findQuestion(question.getId()) != null) {
            throw new IllegalArgumentException(
                    "Question ID already exists.");
        }

        applyAndSave(updated -> updated.add(question));
    }

    /**
     * Updates an existing question using its ID.
     */
    public void updateQuestion(Question updatedQuestion) {
        requireAdmin();
        Objects.requireNonNull(updatedQuestion);

        for (int i = 0; i < questions.size(); i++) {
            Question existing = questions.get(i);

            if (existing.getId().equals(
                    updatedQuestion.getId())) {

                if (existing.getDifficulty()
                        != updatedQuestion.getDifficulty()
                        && countByDifficulty(
                                existing.getDifficulty()) <= 1) {

                    throw new IllegalStateException(
                            "Cannot remove the last question "
                            + "of a difficulty level.");
                }

                final int index = i;

                applyAndSave(updated ->
                        updated.set(index, updatedQuestion));

                return;
            }
        }

        throw new IllegalArgumentException(
                "Question ID does not exist.");
    }

    /**
     * Deletes a question while preserving at least 30 questions
     * and one question at each difficulty.
     */
    public void deleteQuestion(String id) {
        requireAdmin();

        Question existing = findQuestion(id);

        if (existing == null) {
            throw new IllegalArgumentException(
                    "Question ID does not exist.");
        }

        if (questions.size() <= MIN_QUESTIONS) {
            throw new IllegalStateException(
                    "Cannot delete: at least 30 questions are required.");
        }

        if (countByDifficulty(
                existing.getDifficulty()) <= 1) {
            throw new IllegalStateException(
                    "Cannot delete the last question "
                    + "of a difficulty level.");
        }

        applyAndSave(updated -> updated.remove(existing));
    }

    /**
     * Applies changes to a copy of the question list.
     * Saves them before updating the in-memory state.
     *
     * If saving fails, the original list remains unchanged.
     */
    private void applyAndSave(
            Consumer<List<Question>> change) {

        List<Question> updated =
                new ArrayList<>(questions);

        change.accept(updated);

        validateUpdatedBank(updated);

        if (storage != null) {
            try {
                storage.save(updated);
            } catch (IOException e) {
                throw new UncheckedIOException(
                        "Failed to save question changes.", e);
            }
        }

        questions.clear();
        questions.addAll(updated);
    }

    /**
     * Validates the updated question list before saving.
     */
    private void validateUpdatedBank(List<Question> updated) {

        if (updated.size() < MIN_QUESTIONS) {
            throw new IllegalStateException(
                    "At least 30 questions are required.");
        }

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            boolean exists = updated.stream()
                    .anyMatch(q ->
                            q.getDifficulty() == difficulty);

            if (!exists) {
                throw new IllegalStateException(
                        "Missing questions for " + difficulty);
            }
        }

        long distinctIds = updated.stream()
                .map(Question::getId)
                .distinct()
                .count();

        if (distinctIds != updated.size()) {
            throw new IllegalStateException(
                    "Duplicate question IDs are not allowed.");
        }
    }

    /**
     * Finds a question by ID.
     */
    private Question findQuestion(String id) {
        if (id == null) {
            return null;
        }

        for (Question question : questions) {
            if (question.getId().equals(id)) {
                return question;
            }
        }

        return null;
    }

    /**
     * Counts questions belonging to a difficulty level.
     */
    private long countByDifficulty(
            QuestionDifficulty difficulty) {

        return questions.stream()
                .filter(q ->
                        q.getDifficulty() == difficulty)
                .count();
    }

    /**
     * Returns the number of questions.
     */
    public int size() {
        requireAdmin();
        return questions.size();
    }
}
