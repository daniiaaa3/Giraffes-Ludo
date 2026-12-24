package Model;

import Controller.QuestionController;
import Model.LearningRepository.LearningAttempt;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.time.Instant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.jupiter.api.Assertions.*;

class LearningLabTest {
    static Question q(String id, QuestionDifficulty level, String text) {
        return new Question(id,text,level,List.of("A","B","C","D"),0,"Lecture source");
    }
    static LearningAttempt a(Question q,boolean correct,LearningAttempt.Origin origin) {
        return new LearningAttempt("Dania",q.getId(),LearningAttempt.revisionOf(q),q.getDifficulty(),correct,origin,Instant.EPOCH);
    }
    @Test void emptyProfileHasNoMisleadingAccuracy() {
        Question q=q("1",QuestionDifficulty.EASY,"Question one");
        LearningProfile p=new LearningProfile(List.of(q),List.of());
        assertTrue(p.accuracy().isEmpty());assertEquals(0,p.covered());
        assertEquals(0,p.needsReview());assertEquals(1,p.level(QuestionDifficulty.EASY).available());
    }
    @Test void accuracyAndLatestWrongAreSeparateMeasures() {
        Question q=q("1",QuestionDifficulty.EASY,"Question one"), other=q("2",QuestionDifficulty.HARD,"Other");
        LearningProfile p=new LearningProfile(List.of(q,other),List.of(
                a(q,false,LearningAttempt.Origin.GAME),a(q,true,LearningAttempt.Origin.PRACTICE),
                a(other,false,LearningAttempt.Origin.GAME)));
        assertEquals(3,p.totalAttempts());assertEquals(1,p.correctAttempts());assertEquals(2,p.covered());
        assertEquals(1,p.needsReview());assertEquals(List.of(other),p.missedQuestions());
        assertEquals(2,p.gameAttempts());assertEquals(1,p.practiceAttempts());
        assertEquals(50.0,p.level(QuestionDifficulty.EASY).accuracy().orElseThrow(),0.001);
    }
    @Test void gameplayAndPracticeAccuracyAreSeparateAndCombinedIsWeighted() {
        Question q=q("1",QuestionDifficulty.EASY,"Question");
        LearningProfile p=new LearningProfile(List.of(q),List.of(
                a(q,false,LearningAttempt.Origin.GAME),a(q,true,LearningAttempt.Origin.GAME),
                a(q,true,LearningAttempt.Origin.PRACTICE)));
        assertEquals(50.0,p.gameAccuracy().orElseThrow(),0.001);
        assertEquals(100.0,p.practiceAccuracy().orElseThrow(),0.001);
        assertEquals(200.0/3,p.accuracy().orElseThrow(),0.001);
        assertEquals(1,p.covered());
    }

    @Test void practiceOnlyAndEmptyProfilesHaveNoGameplayAccuracy() {
        Question q=q("1",QuestionDifficulty.HARD,"Question");
        LearningProfile p=new LearningProfile(List.of(q),List.of(
                a(q,true,LearningAttempt.Origin.PRACTICE)));
        assertTrue(p.gameAccuracy().isEmpty());
        assertEquals(100.0,p.practiceAccuracy().orElseThrow(),0.001);
        LearningProfile empty=new LearningProfile(List.of(q),List.of());
        assertTrue(empty.gameAccuracy().isEmpty());
        assertTrue(empty.practiceAccuracy().isEmpty());
        LearningProfile edited=new LearningProfile(List.of(q("1",QuestionDifficulty.HARD,"Updated")),
                List.of(a(q,true,LearningAttempt.Origin.PRACTICE)));
        assertTrue(edited.practiceAccuracy().isEmpty());
    }

    @Test void adminChangedOrDeletedQuestionsDoNotPolluteCurrentAnalytics() {
        Question original=q("1",QuestionDifficulty.EASY,"Original"), edited=q("1",QuestionDifficulty.EASY,"Edited");
        LearningProfile p=new LearningProfile(List.of(edited),List.of(a(original,false,LearningAttempt.Origin.GAME)));
        assertEquals(0,p.covered());assertEquals(0,p.needsReview());assertEquals(0,p.totalAttempts());
        assertNotEquals(LearningAttempt.revisionOf(original),LearningAttempt.revisionOf(edited));
    }
    @Test void citationOnlyChangeKeepsQuestionRevision() {
        Question q=q("1",QuestionDifficulty.EASY,"Same");
        Question changed=new Question("1","Same",QuestionDifficulty.EASY,q.getAnswers(),0,"Updated source");
        assertEquals(LearningAttempt.revisionOf(q),LearningAttempt.revisionOf(changed));
    }
    @Test void adaptivePrioritizesMissedThenWeakerDifficulty() {
        Question easy=q("1",QuestionDifficulty.EASY,"Easy"), med=q("2",QuestionDifficulty.MEDIUM,"Medium"), hard=q("3",QuestionDifficulty.HARD,"Hard");
        var bank=List.of(easy,med,hard);
        LearningProfile p=new LearningProfile(bank,List.of(a(easy,true,LearningAttempt.Origin.GAME),a(med,false,LearningAttempt.Origin.GAME)));
        assertEquals(med,PracticeSession.rankQuestions(bank,p,PracticeSession.Mode.ADAPTIVE).get(0));
        assertEquals(List.of(med),PracticeSession.rankQuestions(bank,p,PracticeSession.Mode.REVIEW));
        assertEquals(hard,PracticeSession.rankQuestions(List.of(easy,hard),p,PracticeSession.Mode.ADAPTIVE).get(0));
    }

    private final Question easy=q("1",QuestionDifficulty.EASY,"Easy question");
    private final Question medium=q("2",QuestionDifficulty.MEDIUM,"Medium question");
    private final Question hard=q("3",QuestionDifficulty.HARD,"Hard question");
    private final List<Question> bank=List.of(easy,medium,hard);

    @Test void adaptiveSessionDoesNotRepeatAndUsesRealAnswerEvaluation() {
        PracticeSession s=new PracticeSession("Dania",bank,List.of(),PracticeSession.Mode.ADAPTIVE,5);
        assertEquals(3,s.goal());Set<String> ids=new HashSet<>();
        while(!s.finished()){
            Question q=s.current().orElseThrow();assertTrue(ids.add(q.getId()));
            assertEquals(Set.of(0,1,2,3),new HashSet<>(s.answerOrder()));
            var submission=s.submit(q.getCorrectAnswerIndex());
            assertTrue(submission.result().isCorrect());assertEquals(LearningAttempt.Origin.PRACTICE,submission.attempt().origin());
            s.advance();
        }
        assertEquals(3,s.answered());assertEquals(3,s.correct());assertEquals(3,s.profile().covered());
    }
    @Test void reviewingCorrectAnswerResolvesLatestIncorrect() {
        PracticeSession s=new PracticeSession("Dania",bank,List.of(a(hard,false,LearningAttempt.Origin.GAME)),PracticeSession.Mode.REVIEW,5);
        assertEquals(1,s.goal());assertEquals(hard,s.current().orElseThrow());
        s.submit(0);s.advance();assertTrue(s.finished());assertEquals(0,s.profile().needsReview());
    }
    @Test void reviewEmptyIsGraceful() {
        PracticeSession s=new PracticeSession("Dania",bank,List.of(),PracticeSession.Mode.REVIEW,5);
        assertTrue(s.finished());assertEquals(0,s.goal());
    }
    @Test void fixedDifficultyNeverUsesOtherLevels() {
        PracticeSession s=new PracticeSession("Dania",bank,List.of(),PracticeSession.Mode.HARD,5);
        assertEquals(1,s.goal());assertEquals(hard,s.current().orElseThrow());
        s.submit(1);s.advance();assertEquals(1,s.profile().needsReview());assertEquals(0,s.correct());
    }
    @Test void noDoubleSubmissionOrSkipping() {
        PracticeSession s=new PracticeSession("Dania",bank,List.of(),PracticeSession.Mode.ADAPTIVE,5);
        assertThrows(IllegalStateException.class,s::advance);
        assertThrows(IllegalArgumentException.class,()->s.submit(-1));
        s.submit(0);assertThrows(IllegalStateException.class,()->s.submit(0));assertEquals(1,s.answered());
    }

    @TempDir Path temp;
    @Test void persistenceAndCaseInsensitiveNicknameIsolation() throws Exception {
        Path db=temp.resolve("learning.db");
        LearningRepository repo=new LearningRepository(db);
        Question q=q("1",QuestionDifficulty.EASY,"Question");
        repo.append(new LearningAttempt("Dania",q.getId(),LearningAttempt.revisionOf(q),q.getDifficulty(),false,LearningAttempt.Origin.GAME,Instant.EPOCH));
        repo.append(new LearningAttempt("dania",q.getId(),LearningAttempt.revisionOf(q),q.getDifficulty(),true,LearningAttempt.Origin.PRACTICE,Instant.EPOCH));
        repo.append(new LearningAttempt("Other",q.getId(),LearningAttempt.revisionOf(q),q.getDifficulty(),false,LearningAttempt.Origin.PRACTICE,Instant.EPOCH));
        LearningRepository reopened=new LearningRepository(db);
        var results=reopened.loadForPlayer(" DANIA ");
        assertEquals(2,results.size());assertFalse(results.get(0).correct());assertTrue(results.get(1).correct());
        assertEquals(1,reopened.loadForPlayer("Other").size());
        assertEquals(List.of("dania","Other"),reopened.playerNames());
        assertTrue(reopened.loadForPlayer("New").isEmpty());
    }
    @Test void specialCharactersUseParameterizedSql() throws Exception {
        LearningRepository repo=new LearningRepository(temp.resolve("safe.db"));
        Question q=q("1",QuestionDifficulty.EASY,"Question");
        String name="O'Neil; --";
        repo.append(new LearningAttempt(name,q.getId(),LearningAttempt.revisionOf(q),q.getDifficulty(),true,LearningAttempt.Origin.GAME,Instant.EPOCH));
        assertEquals(1,repo.loadForPlayer(name).size());
        assertTrue(repo.loadForPlayer("O'Neil").isEmpty());
    }

    @Test void realQuestionControllerNotifiesLearningObserverAndKeepsMovement() throws Exception {
        QuestionController controller=new QuestionController(new QuestionEngine(new QuestionRepository()));
        LearningRepository repo=new LearningRepository(temp.resolve("match.db"));
        AtomicReference<String> player=new AtomicReference<>("Dania");
        controller.addObserver(repo.gameObserver(player::get,e->fail(e)));
        Question first=controller.startQuestion(QuestionDifficulty.EASY);
        QuestionResultEvent good=controller.submitAnswer(first.getCorrectAnswerIndex());
        assertEquals(1,good.getMovementSteps());assertEquals("Dania",repo.loadForPlayer("Dania").get(0).player());
        player.set("Blue");
        Question second=controller.startQuestion(QuestionDifficulty.MEDIUM);
        QuestionResultEvent wrong=controller.submitAnswer((second.getCorrectAnswerIndex()+1)%4);
        assertEquals(-2,wrong.getMovementSteps());assertFalse(repo.loadForPlayer("Blue").get(0).correct());
        assertEquals("Blue",repo.loadForPlayer("Blue").get(0).player());
        controller.startQuestion(QuestionDifficulty.EASY);controller.cancelQuestion();
        assertEquals(1,repo.loadForPlayer("Dania").size());
        assertEquals(1,repo.loadForPlayer("Blue").size());
    }
    @Test void failedLearningStorageCannotCancelQuestionResult() throws Exception {
        QuestionController controller=new QuestionController(new QuestionEngine(new QuestionRepository()));
        AtomicInteger errors=new AtomicInteger();
        Path blocked=Files.createFile(temp.resolve("not-a-directory"));
        LearningRepository repo=new LearningRepository(blocked.resolve("learning.db"));
        controller.addObserver(repo.gameObserver(()->"Dania",e->errors.incrementAndGet()));
        Question q=controller.startQuestion(QuestionDifficulty.EASY);
        QuestionResultEvent result=controller.submitAnswer(q.getCorrectAnswerIndex());
        assertTrue(result.isCorrect());assertEquals(1,result.getMovementSteps());assertEquals(1,errors.get());
        assertFalse(controller.hasActiveQuestion());
    }
}
