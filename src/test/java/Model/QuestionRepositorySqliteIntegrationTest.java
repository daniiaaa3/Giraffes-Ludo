
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests that the gameplay repository reads
 * the administrator question bank from SQLite.
 *
 * Iteration 3 - Database Integration
 */
class QuestionRepositorySqliteIntegrationTest {

    @TempDir
    Path tempDir;

    private QuestionDatabaseStorage database()
            throws IOException {

        return QuestionDatabaseInitializer.initialize(
                tempDir.resolve("questions.db"),
                tempDir.resolve("questions.properties"));
    }

    private Question newQuestion(
            String id,
            String text,
            QuestionDifficulty difficulty) {

        return new Question(
                id,
                text,
                difficulty,
                List.of(
                        "Model View Controller",
                        "Main Variable Class",
                        "Multiple Version Control",
                        "Model Value Component"),
                0,
                "Software Engineering");
    }

    @Test
    void gameplayRepositoryLoadsDatabaseQuestions()
            throws IOException {

        QuestionDatabaseStorage storage = database();

        List<Question> questions =
                new ArrayList<>(storage.load());

        questions.add(newQuestion(
                "SQL-GAME-001",
                "Which pattern separates Model, View and Controller?",
                QuestionDifficulty.EASY));

        storage.save(questions);

        QuestionRepository repository =
                new QuestionRepository(storage);

        assertEquals(31, repository.size());

        assertTrue(repository.getAllQuestions()
                .stream()
                .anyMatch(question ->
                        question.getId()
                                .equals("SQL-GAME-001")));
    }

    @Test
    void updatedDatabaseQuestionAppearsInNewRepository()
            throws IOException {

        QuestionDatabaseStorage storage = database();

        List<Question> questions =
                new ArrayList<>(storage.load());

        questions.add(newQuestion(
                "SQL-GAME-002",
                "Original text",
                QuestionDifficulty.MEDIUM));

        storage.save(questions);

        List<Question> updated =
                new ArrayList<>(storage.load());

        updated.replaceAll(question ->
                question.getId().equals("SQL-GAME-002")
                        ? newQuestion(
                                "SQL-GAME-002",
                                "Updated database text",
                                QuestionDifficulty.MEDIUM)
                        : question);

        storage.save(updated);

        QuestionRepository repository =
                new QuestionRepository(storage);

        Question loaded =
                repository.getAllQuestions()
                        .stream()
                        .filter(question ->
                                question.getId()
                                        .equals("SQL-GAME-002"))
                        .findFirst()
                        .orElseThrow();

        assertEquals(
                "Updated database text",
                loaded.getText());
    }

    @Test
    void deletedDatabaseQuestionIsNotLoaded()
            throws IOException {

        QuestionDatabaseStorage storage = database();

        List<Question> questions =
                new ArrayList<>(storage.load());

        questions.add(newQuestion(
                "SQL-GAME-003",
                "Temporary question",
                QuestionDifficulty.HARD));

        storage.save(questions);

        List<Question> updated =
                new ArrayList<>(storage.load());

        updated.removeIf(question ->
                question.getId().equals("SQL-GAME-003"));

        storage.save(updated);

        QuestionRepository repository =
                new QuestionRepository(storage);

        assertEquals(30, repository.size());

        assertFalse(repository.getAllQuestions()
                .stream()
                .anyMatch(question ->
                        question.getId()
                                .equals("SQL-GAME-003")));
    }

    @Test
    void difficultyFilteringUsesDatabase()
            throws IOException {

        QuestionDatabaseStorage storage = database();

        List<Question> questions =
                new ArrayList<>(storage.load());

        questions.add(newQuestion(
                "SQL-HARD-001",
                "Which testing technique examines control-flow paths?",
                QuestionDifficulty.HARD));

        storage.save(questions);

        QuestionRepository repository =
                new QuestionRepository(storage);

        assertTrue(
                repository.getQuestionsByDifficulty(
                        QuestionDifficulty.HARD)
                        .stream()
                        .anyMatch(question ->
                                question.getId()
                                        .equals("SQL-HARD-001")));

        assertFalse(
                repository.getQuestionsByDifficulty(
                        QuestionDifficulty.EASY)
                        .stream()
                        .anyMatch(question ->
                                question.getId()
                                        .equals("SQL-HARD-001")));
    }

    @Test
    void originalCsvRemainsIndependentOfDatabase()
            throws IOException {

        QuestionDatabaseStorage storage = database();

        List<Question> questions =
                new ArrayList<>(storage.load());

        questions.add(newQuestion(
                "SQL-ONLY-001",
                "Database-only question",
                QuestionDifficulty.EASY));

        storage.save(questions);

        QuestionRepository databaseRepository =
                new QuestionRepository(storage);

        QuestionRepository originalRepository =
                new QuestionRepository();

        assertEquals(31, databaseRepository.size());
        assertEquals(30, originalRepository.size());

        assertFalse(originalRepository.getAllQuestions()
                .stream()
                .anyMatch(question ->
                        question.getId()
                                .equals("SQL-ONLY-001")));
    }
}
