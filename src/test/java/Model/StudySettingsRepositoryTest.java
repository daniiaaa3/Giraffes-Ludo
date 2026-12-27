package Model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StudySettingsRepositoryTest {
    @TempDir Path temp;

    @Test void defaultPreferencesAreIndependentAndPersistAcrossInstances() throws Exception {
        Path path = temp.resolve("data").resolve("study.db");
        StudySettingsRepository first = new StudySettingsRepository(path);
        assertFalse(Files.exists(path));
        assertEquals(StudyPlanSettings.DEFAULT, first.load("Dania"));
        first.save("Dania", new StudyPlanSettings(9, 3));
        first.save("Marwa", new StudyPlanSettings(12, 6));
        StudySettingsRepository reopened = new StudySettingsRepository(path);
        assertEquals(new StudyPlanSettings(9, 3), reopened.load(" DANIA "));
        assertEquals(new StudyPlanSettings(12, 6), reopened.load("marwa"));
        assertEquals(StudyPlanSettings.DEFAULT, reopened.load("new player"));
        reopened.save("dania", new StudyPlanSettings(4, 2));
        assertEquals(new StudyPlanSettings(4, 2), first.load("Dania"));
        assertEquals(new StudyPlanSettings(12, 6), first.load("Marwa"));
    }

    @Test void nicknameSqlCharactersAreStoredAsOrdinaryText() throws Exception {
        StudySettingsRepository repo = new StudySettingsRepository(temp.resolve("preferences.db"));
        String nickname = "Gigi'; DROP TABLE study_settings; --";
        repo.save(nickname, new StudyPlanSettings(20, 10));
        assertEquals(new StudyPlanSettings(20, 10), repo.load(nickname));
        assertEquals(StudyPlanSettings.DEFAULT, repo.load("Gigi"));
    }

    @Test void failedSettingsReadDoesNotReplaceCorruptedData() throws Exception {
        Path path = temp.resolve("damaged.db");
        byte[] content = "not a database".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(path, content);
        StudySettingsRepository repo = new StudySettingsRepository(path);
        assertThrows(IOException.class, () -> repo.load("Dania"));
        assertThrows(IOException.class, () -> repo.save("Dania", StudyPlanSettings.DEFAULT));
        assertArrayEquals(content, Files.readAllBytes(path));
    }

    @Test void settingsRejectOutOfRangeValues() {
        assertThrows(IllegalArgumentException.class, () -> new StudyPlanSettings(0, 5));
        assertThrows(IllegalArgumentException.class, () -> new StudyPlanSettings(41, 5));
        assertThrows(IllegalArgumentException.class, () -> new StudyPlanSettings(5, 0));
        assertThrows(IllegalArgumentException.class, () -> new StudyPlanSettings(5, 21));
        assertEquals(1, new StudyPlanSettings(1, 1).dailyGoal());
        assertEquals(20, new StudyPlanSettings(40, 20).sessionLimit());
    }

    @Test void answerHistoryAndStudySettingsUseIndependentFiles() throws Exception {
        Path path = temp.resolve("learning.db");
        LearningRepository history = new LearningRepository(path);
        StudySettingsRepository preferences = history.studySettings();
        preferences.save("Dania", new StudyPlanSettings(8, 4));
        assertFalse(Files.exists(path));
        assertTrue(Files.exists(temp.resolve("learning.db.study-settings.db")));

        Question question = new Question("q", "Practice", QuestionDifficulty.EASY,
                List.of("A", "B", "C", "D"), 0, "Source");
        Clock clock = Clock.fixed(Instant.parse("2026-12-27T10:00:00Z"), ZoneOffset.UTC);
        StudyPlanner.Plan plan = StudyPlanner.create("Dania", List.of(question),
                history.loadForPlayer("Dania"), preferences.load("Dania"), clock);
        StudyPracticeSession session = new StudyPracticeSession("Dania", StudyPlanner.Queue.DAILY,
                plan.queue(StudyPlanner.Queue.DAILY), clock, new java.util.Random(1));
        history.append(session.submit(0).attempt());

        StudyPlanner.Plan refreshed = StudyPlanner.create("dania", List.of(question),
                history.loadForPlayer("dania"), preferences.load("dania"), clock);
        assertEquals(1, refreshed.practicedToday());
        assertEquals(StudyPlanner.Status.SCHEDULED, refreshed.card("q").orElseThrow().status());
        assertEquals(7, refreshed.remainingGoal());
        assertTrue(history.loadForPlayer("Marwa").isEmpty());
        assertEquals(new StudyPlanSettings(8, 4), preferences.load("Dania"));
    }
}
