
package Model;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class QuestionAnswerUniquenessTest {

    private Question createQuestion(List<String> answers) {
        return new Question(
                "TEST-001",
                "What does MVC stand for?",
                QuestionDifficulty.EASY,
                answers,
                0,
                "Software Engineering");
    }

    @Test
    void fourDifferentAnswersAreAccepted() {
        assertDoesNotThrow(() -> createQuestion(List.of(
                "Model View Controller",
                "Main View Class",
                "Multiple Version Control",
                "Model Value Component")));
    }

    @Test
    void identicalAnswersAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> createQuestion(List.of(
                        "Java", "Java", "Python", "C++")));
    }

    @Test
    void caseInsensitiveDuplicatesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> createQuestion(List.of(
                        "Java", "java", "Python", "C++")));
    }

    @Test
    void whitespaceDifferencesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> createQuestion(List.of(
                        "Model View Controller",
                        " Model   View Controller ",
                        "Python",
                        "Java")));
    }

    @Test
    void emptyAnswersAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> createQuestion(List.of(
                        "Java", "", "Python", "C++")));
    }

    @Test
    void existingQuestionBankRemainsValid() {
        assertEquals(
                30,
                new QuestionRepository()
                        .getAllQuestions().size());
    }
}
