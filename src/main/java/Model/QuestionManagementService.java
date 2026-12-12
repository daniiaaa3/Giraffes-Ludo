
package Model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Manages educational questions for authenticated administrators.
 *
 * Supports:
 * - In-memory question management
 * - Legacy properties-file persistence
 * - SQLite database persistence
 *
 * All updates are validated and saved before
 * the in-memory question list is modified.
 */
public final class QuestionManagementService {

    public static final int MIN_QUESTIONS = 30;

    private final AdminAuthenticationService authentication;
    private final List<Question> questions;

    private final QuestionBankStorage storage;
    private final QuestionDatabaseStorage database;

    /**
     * Creates an in-memory management service.
     * Preserves compatibility with existing tests.
     */
    public QuestionManagementService(
            AdminAuthenticationService authentication,
            QuestionRepository repository) {

        this(authentication, repository,
                (QuestionBankStorage) null);
    }

    /**
     * Legacy constructor for properties-file storage.
     */
    public QuestionManagementService(
            AdminAuthenticationService authentication,
            QuestionRepository repository,
            QuestionBankStorage storage) {

        this.authentication =
                Objects.requireNonNull(authentication);

        Objects.requireNonNull(repository);

        this.storage = storage;
        this.database = null;

        if (storage != null && storage.exists()) {

            try {
                this.questions =
                        new ArrayList<>(storage.load());

            } catch (IOException e) {
                throw new UncheckedIOException(
                        "Failed to load saved questions.", e);
            }

        } else {
            this.questions =
                    new ArrayList<>(
                            repository.getAllQuestions());
        }

        validateQuestionBank();
    }

    /**
     * New constructor for SQLite persistence.
     *
     * The SQLite database must already be initialized.
     * Administrator changes are saved to SQLite.
     */
    public QuestionManagementService(
            AdminAuthenticationService authentication,
            QuestionRepository repository,
            QuestionDatabaseStorage database) {

        this.authentication =
                Objects.requireNonNull(authentication);

        Objects.requireNonNull(repository);

        this.storage = null;
        this.database =
                Objects.requireNonNull(database);

        try {
            this.questions =
                    new ArrayList<>(database.load());

        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Failed to load SQLite questions.", e);
        }

        validateQuestionBank();
    }

    /**
     * Checks the minimum question count,
     * difficulty availability and unique IDs.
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
     * Restricts question management to administrators.
     */
    private void requireAdmin() {

        if (!authentication.isAuthenticated()) {
            throw new SecurityException(
                    "Administrator login is required.");
        }
    }

    /**
     * Returns an unmodifiable question snapshot.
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

        applyAndSave(updated ->
                updated.add(question));
    }

    /**
     * Updates an existing question using its ID.
     */
    public void updateQuestion(
            Question updatedQuestion) {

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
                        updated.set(
                                index, updatedQuestion));

                return;
            }
        }

        throw new IllegalArgumentException(
                "Question ID does not exist.");
    }

    /**
     * Deletes a question while preserving
     * the minimum count and difficulty levels.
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
                    "Cannot delete: at least 30 questions "
                    + "are required.");
        }

        if (countByDifficulty(
                existing.getDifficulty()) <= 1) {

            throw new IllegalStateException(
                    "Cannot delete the last question "
                    + "of a difficulty level.");
        }

        applyAndSave(updated ->
                updated.remove(existing));
    }

    /**
     * Applies an update to a copy of the question bank.
     *
     * The database or legacy file is saved first.
     * If persistence fails, the current in-memory
     * state remains unchanged.
     */
    private void applyAndSave(
            Consumer<List<Question>> change) {

        List<Question> updated =
                new ArrayList<>(questions);

        change.accept(updated);

        validateUpdatedBank(updated);

        try {

            if (database != null) {
                database.save(updated);

            } else if (storage != null) {
                storage.save(updated);
            }

        } catch (IOException e) {
            throw new UncheckedIOException(
                    "Failed to save question changes.", e);
        }

        questions.clear();
        questions.addAll(updated);
    }

    /**
     * Validates the new bank before saving.
     */
    private void validateUpdatedBank(
            List<Question> updated) {

        if (updated.size() < MIN_QUESTIONS) {
            throw new IllegalStateException(
                    "At least 30 questions are required.");
        }

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            boolean exists = updated.stream()
                    .anyMatch(question ->
                            question.getDifficulty()
                                    == difficulty);

            if (!exists) {
                throw new IllegalStateException(
                        "Missing questions for "
                                + difficulty);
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
     * Finds a question by its ID.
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
     * Counts questions at the given difficulty.
     */
    private long countByDifficulty(
            QuestionDifficulty difficulty) {

        return questions.stream()
                .filter(question ->
                        question.getDifficulty()
                                == difficulty)
                .count();
    }

    /**
     * Returns the number of managed questions.
     * Requires administrator authentication.
     */
    public int size() {

        requireAdmin();

        return questions.size();
    }
}
