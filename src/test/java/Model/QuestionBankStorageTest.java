
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class QuestionBankStorageTest {

    @TempDir
    Path tempDir;

    private List<Question> defaultQuestions() {
        return new ArrayList<>(
                new QuestionRepository().getAllQuestions());
    }

    private Question newQuestion(String id) {
        return new Question(
                id,
                "What does MVC stand for?",
                QuestionDifficulty.EASY,
                List.of(
                        "Model View Controller",
                        "Main View Class",
                        "Multiple Version Control",
                        "Model Value Component"),
                0,
                "Software Engineering"
        );
    }

    @Test
    void storageDoesNotExistBeforeSaving() {
        QuestionBankStorage storage =
                new QuestionBankStorage(
                        tempDir.resolve("questions.properties"));

        assertFalse(storage.exists());
    }

    @Test
    void savesAndLoadsOriginalThirtyQuestions()
            throws IOException {

        QuestionBankStorage storage =
                new QuestionBankStorage(
                        tempDir.resolve("questions.properties"));

        storage.save(defaultQuestions());

        assertTrue(storage.exists());

        List<Question> loaded = storage.load();

        assertEquals(30, loaded.size());
        assertEquals(defaultQuestions().get(0).getId(),
                loaded.get(0).getId());
    }

    @Test
    void addedQuestionPersistsAfterReload()
            throws IOException {

        Path file = tempDir.resolve("questions.properties");

        QuestionBankStorage storage =
                new QuestionBankStorage(file);

        List<Question> questions = defaultQuestions();
        questions.add(newQuestion("NEW-001"));

        storage.save(questions);

        QuestionBankStorage reopened =
                new QuestionBankStorage(file);

        List<Question> loaded = reopened.load();

        assertEquals(31, loaded.size());
        assertTrue(loaded.stream()
                .anyMatch(q -> q.getId().equals("NEW-001")));
    }

    @Test
    void refusesToSaveFewerThanThirtyQuestions() {
        QuestionBankStorage storage =
                new QuestionBankStorage(
                        tempDir.resolve("questions.properties"));

        List<Question> questions = defaultQuestions();
        questions.remove(0);

        assertThrows(IllegalStateException.class,
                () -> storage.save(questions));

        assertFalse(storage.exists());
    }

    @Test
    void refusesDuplicateQuestionIds() {
        QuestionBankStorage storage =
                new QuestionBankStorage(
                        tempDir.resolve("questions.properties"));

        List<Question> questions = defaultQuestions();
        questions.add(questions.get(0));

        assertThrows(IllegalStateException.class,
                () -> storage.save(questions));
    }

    @Test
    void rejectsMissingQuestionProperties()
            throws IOException {

        Path file = tempDir.resolve("questions.properties");

        Properties invalid = new Properties();
        invalid.setProperty("count", "30");

        try (var output = Files.newOutputStream(file)) {
            invalid.store(output, "Invalid test bank");
        }

        QuestionBankStorage storage =
                new QuestionBankStorage(file);

        assertThrows(IllegalStateException.class,
                storage::load);
    }

    @Test
    void loadedQuestionListCannotBeModified()
            throws IOException {

        QuestionBankStorage storage =
                new QuestionBankStorage(
                        tempDir.resolve("questions.properties"));

        storage.save(defaultQuestions());

        List<Question> loaded = storage.load();

        assertThrows(UnsupportedOperationException.class,
                () -> loaded.clear());
    }
}
