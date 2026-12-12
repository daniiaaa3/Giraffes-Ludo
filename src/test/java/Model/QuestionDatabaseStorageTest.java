
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestionDatabaseStorageTest {

    @TempDir
    Path tempDir;

    private QuestionDatabaseStorage database;
    private List<Question> originalQuestions;

    @BeforeEach
    void setUp() {
        database = new QuestionDatabaseStorage(
                tempDir.resolve("questions.db"));

        originalQuestions =
                new QuestionRepository().getAllQuestions();
    }

    private Question createQuestion(
            String id,
            QuestionDifficulty difficulty) {

        return new Question(
                id,
                "What does MVC stand for?",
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
    void newDatabaseDoesNotExist() throws IOException {
        assertFalse(database.exists());
    }

    @Test
    void savingCreatesRealDatabase() throws IOException {
        database.save(originalQuestions);

        assertTrue(database.exists());
        assertEquals(
                originalQuestions.size(),
                database.load().size());
    }

    @Test
    void savedQuestionsSurviveReopening() throws IOException {
        database.save(originalQuestions);

        QuestionDatabaseStorage reopened =
                new QuestionDatabaseStorage(
                        tempDir.resolve("questions.db"));

        List<Question> loaded = reopened.load();

        assertEquals(
                originalQuestions.size(),
                loaded.size());

        assertEquals(
                originalQuestions.get(0).getId(),
                loaded.get(0).getId());
    }

    @Test
    void addedQuestionIsPersisted() throws IOException {
        List<Question> updated =
                new ArrayList<>(originalQuestions);

        updated.add(createQuestion(
                "DB-TEST-001",
                QuestionDifficulty.HARD));

        database.save(updated);

        assertEquals(
                originalQuestions.size() + 1,
                database.load().size());

        assertTrue(database.load().stream()
                .anyMatch(q ->
                        q.getId().equals("DB-TEST-001")));
    }

    @Test
    void updatedQuestionTextIsPersisted() throws IOException {
        List<Question> updated =
                new ArrayList<>(originalQuestions);

        Question replacement = new Question(
                "DB-EDIT-001",
                "Updated database question",
                QuestionDifficulty.EASY,
                List.of(
                        "First answer",
                        "Second answer",
                        "Third answer",
                        "Fourth answer"),
                2,
                "Software Testing");

        updated.add(replacement);
        database.save(updated);

        Question loaded = database.load().stream()
                .filter(q ->
                        q.getId().equals("DB-EDIT-001"))
                .findFirst()
                .orElseThrow();

        assertEquals(
                "Updated database question",
                loaded.getText());

        assertEquals(2,
                loaded.getCorrectAnswerIndex());

        assertEquals(
                "Software Testing",
                loaded.getSource());
    }

    @Test
    void deletedQuestionDoesNotReappear() throws IOException {
        List<Question> updated =
                new ArrayList<>(originalQuestions);

        updated.add(createQuestion(
                "DB-DELETE-001",
                QuestionDifficulty.MEDIUM));

        database.save(updated);

        database.save(originalQuestions);

        assertFalse(database.load().stream()
                .anyMatch(q ->
                        q.getId().equals("DB-DELETE-001")));
    }

    @Test
    void duplicateIdsAreRejected() {
        List<Question> invalid =
                new ArrayList<>(originalQuestions);

        invalid.add(originalQuestions.get(0));

        assertThrows(
                IllegalStateException.class,
                () -> database.save(invalid));
    }

    @Test
    void fewerThanThirtyQuestionsAreRejected() {
        List<Question> invalid =
                originalQuestions.subList(0, 10);

        assertThrows(
                IllegalStateException.class,
                () -> database.save(invalid));
    }

    @Test
    void invalidSaveDoesNotDestroyExistingData()
            throws IOException {

        database.save(originalQuestions);

        List<Question> invalid =
                new ArrayList<>(originalQuestions);

        invalid.add(originalQuestions.get(0));

        assertThrows(
                IllegalStateException.class,
                () -> database.save(invalid));

        assertEquals(
                originalQuestions.size(),
                database.load().size());
    }
}
