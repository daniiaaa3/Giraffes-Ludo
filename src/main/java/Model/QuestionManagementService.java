
package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Manages educational questions for authenticated administrators.
 *
 * Persistence will be added in the next development stage.
 */
public final class QuestionManagementService {

    public static final int MIN_QUESTIONS = 30;

    private final AdminAuthenticationService authentication;
    private final List<Question> questions;

    public QuestionManagementService(
            AdminAuthenticationService authentication,
            QuestionRepository repository) {

        this.authentication = Objects.requireNonNull(authentication);
        Objects.requireNonNull(repository);

        this.questions = new ArrayList<>(
                repository.getAllQuestions());

        if (questions.size() < MIN_QUESTIONS) {
            throw new IllegalStateException(
                    "The question bank must contain at least 30 questions.");
        }

        for (QuestionDifficulty difficulty
                : QuestionDifficulty.values()) {

            if (countByDifficulty(difficulty) == 0) {
                throw new IllegalStateException(
                        "Missing questions for " + difficulty);
            }
        }
    }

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
     * Adds a new question with a unique ID.
     */
    public void addQuestion(Question question) {
        requireAdmin();
        Objects.requireNonNull(question);

        if (findQuestion(question.getId()) != null) {
            throw new IllegalArgumentException(
                    "Question ID already exists.");
        }

        questions.add(question);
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

                questions.set(i, updatedQuestion);
                return;
            }
        }

        throw new IllegalArgumentException(
                "Question ID does not exist.");
    }

    /**
     * Deletes a question while preserving the minimum bank size.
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

        questions.remove(existing);
    }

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

    private long countByDifficulty(
            QuestionDifficulty difficulty) {

        return questions.stream()
                .filter(q -> q.getDifficulty() == difficulty)
                .count();
    }

    /**
     * Returns the number of questions in the bank.
     */
    public int size() {
        requireAdmin();
        return questions.size();
    }
}
