package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudyPlanExportTest {
    @TempDir Path temp;

    private StudyPlanner.Plan plan(Question... questions) {
        return StudyPlanner.create("private nickname", List.of(questions), List.of(),
                StudyPlanSettings.DEFAULT, Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC));
    }

    private Question question(String id, String prompt) {
        return new Question(id, prompt, QuestionDifficulty.MEDIUM,
                List.of("private correct answer", "B", "C", "D"), 0, "private citation");
    }

    @Test void exportsOnlySelectedCardsAndDoesNotExposeNicknameOrAnswerKeys() throws Exception {
        StudyPlanner.Plan plan = plan(question("one", "First, \"quoted\" question"),
                question("two", "Second question"));
        Path destination = temp.resolve("study.csv");
        StudyPlanExport.write(destination, plan, List.of(plan.card("one").orElseThrow()));
        String text = Files.readString(destination, StandardCharsets.UTF_8);
        assertTrue(text.contains("\"2026-12-27\",\"one\""));
        assertTrue(text.contains("\"First, \"\"quoted\"\" question\""));
        assertTrue(text.contains("\"New question\""));
        assertFalse(text.contains("Second question"));
        assertFalse(text.contains("private correct answer"));
        assertFalse(text.contains("private nickname"));
        assertFalse(text.contains("private citation"));
        assertEquals(2, text.lines().count());
    }

    @Test void protectsSpreadsheetFormulaCellsAndPreservesUnicode() throws Exception {
        assertEquals("\"'=SUM(A1:A4)\"", StudyPlanExport.field("=SUM(A1:A4)"));
        assertEquals("\"'   +1\"", StudyPlanExport.field("   +1"));
        assertEquals("\"'@lookup\"", StudyPlanExport.field("@lookup"));
        assertEquals("\"'-10\"", StudyPlanExport.field("-10"));
        assertEquals("\"'\ttext\"", StudyPlanExport.field("\ttext"));
        StudyPlanner.Plan plan = plan(question("unicode", "מהי ארכיטקטורה?"));
        Path file = temp.resolve("unicode.csv");
        StudyPlanExport.write(file, plan, plan.cards());
        assertTrue(Files.readString(file).contains("מהי ארכיטקטורה?"));
    }

    @Test void rejectsNonCsvFilenameWithoutReplacingOtherData() throws Exception {
        StudyPlanner.Plan plan = plan(question("q", "Question"));
        Path protectedFile = temp.resolve("learning.db");
        Files.writeString(protectedFile, "existing");
        assertThrows(IllegalArgumentException.class,
                () -> StudyPlanExport.write(protectedFile, plan, plan.cards()));
        assertEquals("existing", Files.readString(protectedFile));
    }

    @Test void foreignCardsCannotBeExported() throws Exception {
        StudyPlanner.Plan plan = plan(question("q", "Question"));
        StudyPlanner.Plan other = plan(question("other", "Other question"));
        Path file = temp.resolve("study.csv");
        assertThrows(IllegalArgumentException.class,
                () -> StudyPlanExport.write(file, plan, other.cards()));
        assertFalse(Files.exists(file));
    }

    @Test void invalidDestinationDoesNotCreatePartialOutput() throws Exception {
        StudyPlanner.Plan plan = plan(question("q", "Question"));
        Path missing = temp.resolve("missing").resolve("study.csv");
        assertThrows(IOException.class, () -> StudyPlanExport.write(missing, plan, plan.cards()));
        assertFalse(Files.exists(missing));
    }
}
