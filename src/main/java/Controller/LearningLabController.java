package Controller;

import Model.LearningRepository.LearningAttempt;

import Model.*;
import View.LearningLabView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Coordinates profile loading, question selection, quiz sessions and persistence. */
public final class LearningLabController {
    private final LearningLabView view;
    private final LearningRepository repository;
    private final List<Question> bank;
    private final Runnable back;
    private List<String> names = List.of();
    private List<LearningAttempt> history = List.of();
    private String player;
    private LearningProfile profile;
    private PracticeSession session;
    private int unsaved;

    public LearningLabController(LearningLabView view, LearningRepository repository,
                                 List<Question> bank, Runnable back) {
        this.view=Objects.requireNonNull(view); this.repository=Objects.requireNonNull(repository);
        this.bank=List.copyOf(bank); this.back=Objects.requireNonNull(back);
        view.setOnStudyPlanner(this::openStudyPlanner);
        try {
            names=repository.playerNames();
            dashboard("");
        } catch (IOException e) { dashboard("Learning storage is unavailable. Check the local data folder and try opening a profile."); }
    }

    private void openProfile(String name) {
        try {
            String candidate=LearningAttempt.playerName(name);
            List<LearningAttempt> loaded=repository.loadForPlayer(candidate);
            List<String> loadedNames=repository.playerNames();
            player=candidate; history=loaded; profile=new LearningProfile(bank,history);
            unsaved=0;
            names=include(loadedNames,player);
            dashboard("");
        } catch (IllegalArgumentException e) { dashboard("Enter your game nickname to open a learning profile."); }
        catch (IOException e) { dashboard("Could not load learning progress. Your existing data has not been reset."); }
    }

    private List<String> include(List<String> input,String player) {
        List<String> combined=new ArrayList<>(input);
        if (combined.stream().noneMatch(n -> LearningAttempt.playerKey(n).equals(LearningAttempt.playerKey(player)))) combined.add(player);
        return List.copyOf(combined);
    }

    private void refreshDashboard() {
        session=null;
        if(player==null){dashboard("");return;}
        try {
            history=repository.loadForPlayer(player); profile=new LearningProfile(bank,history);
            names=include(repository.playerNames(),player);
            dashboard(unsaved>0 ? "Some answers in the previous session could not be saved." : "");
        } catch(IOException e) {
            // Retain the last confirmed profile rather than pretending history is empty.
            dashboard("Learning progress could not be refreshed; showing the last successfully loaded data.");
        }
    }

    /** Require a deliberate nickname selection when entering or switching profiles. */
    private void switchProfile() {
        session=null; player=null; profile=null; history=List.of(); unsaved=0;
        try {
            names=repository.playerNames();
            dashboard("");
        } catch(IOException e) {
            dashboard("Could not refresh saved nicknames. Enter your nickname to try again.");
        }
    }

    private void dashboard(String status) {
        session=null;
        view.showDashboard(names,player,profile,status,this::openProfile,this::start,this::switchProfile,back);
    }

    private void openStudyPlanner() {
        if (player == null || profile == null || view.getRoot().getScene() == null) return;
        javafx.scene.Scene scene = view.getRoot().getScene();
        StudyPlannerController planner = new StudyPlannerController(player, bank, repository,
                repository.studySettings(), view.getEducationTheme(), java.time.Clock.systemDefaultZone(),
                new java.util.Random(), scene::setRoot, () -> {
                    scene.setRoot(view.getRoot());
                    refreshDashboard();
                });
        planner.open();
    }

    private void start(PracticeSession.Mode mode) {
        if(player==null||profile==null)return;
        try {
            history=repository.loadForPlayer(player);
            profile=new LearningProfile(bank,history);
            session=new PracticeSession(player,bank,history,mode,5);
            unsaved=0;
            if(session.finished()){dashboard("No questions are available for that mode.");return;}
            showQuestion();
        } catch(IOException e) { dashboard("Could not start practice because progress storage is unavailable."); }
    }

    private void showQuestion() {
        view.showQuestion(session,this::submit,this::refreshDashboard,back);
    }

    private void submit(int index) {
        if(session==null||session.finished()||session.last().isPresent())return;
        PracticeSession.Submission submission=session.submit(index);
        String status="";
        try { repository.append(submission.attempt()); }
        catch(IOException e){unsaved++;status="This answer could not be saved. Your session result still includes it.";}
        view.showFeedback(session,submission,status,this::next,this::refreshDashboard,back);
    }

    private void next() {
        if(session==null||session.finished()||session.last().isEmpty())return;
        session.advance();
        if(session.finished())view.showSummary(session,unsaved,this::refreshDashboard,
                () -> {PracticeSession.Mode mode=session.mode();start(mode);},back);
        else showQuestion();
    }
}
