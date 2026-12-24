package View;

import Model.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/** Learning dashboard and untimed practice, using the project's pink/plum visual language. */
public final class LearningLabView {
    private static final String INK="#512B45", MUTED="#795C6D", ACCENT="#A54876", BG="#FDF3F8",
            GREEN="#287D53", RED="#A23F4B";
    private final BorderPane root=new BorderPane();
    private static final String CARD="-fx-background-color:white;-fx-background-radius:16;"
            +"-fx-border-color:#EDD9E4;-fx-border-radius:16;-fx-effect:dropshadow(gaussian,rgba(113,54,88,0.08),12,0.12,0,3);";

    public LearningLabView(){root.setStyle("-fx-background-color:"+BG+";");root.setPadding(new Insets(16,22,16,22));}
    public Parent getRoot(){return root;}

    public void showDashboard(List<String> names,String player,LearningProfile profile,String status,
                              Consumer<String> open,Consumer<PracticeSession.Mode> start,Runnable switchProfile,Runnable back){
        header("Learning Lab","Question practice and learning progress",back);
        root.setBottom(null);
        VBox chooser;
        if (player == null) {
            Label nameLabel=label("Choose a learning profile",14,INK,true);
            ComboBox<String> nickname=new ComboBox<>();
            nickname.setEditable(true); nickname.getItems().setAll(names);
            nickname.setPromptText("Enter or choose your nickname");
            nickname.getEditor().setPromptText("Enter or choose your nickname");
            nickname.setMaxWidth(Double.MAX_VALUE); nickname.setPrefWidth(315);
            nickname.setMinHeight(44);
            nickname.setStyle("-fx-font-size:14px;-fx-background-color:white;"
                    +"-fx-background-radius:10;-fx-border-radius:10;-fx-border-color:#E7C5D5;"
                    +"-fx-border-width:1;-fx-padding:2;");
            nickname.getEditor().setStyle("-fx-font-size:14px;-fx-background-color:transparent;"
                    +"-fx-text-fill:"+INK+";-fx-prompt-text-fill:"+MUTED+";");
            Button load=button("Open profile",true,()->open.accept(nickname.getEditor().getText()));
            nickname.getEditor().setOnAction(e->open.accept(nickname.getEditor().getText()));
            HBox select=new HBox(9,nickname,load);select.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(nickname,Priority.ALWAYS);
            Label hint=label("New to the game? Enter any nickname to start practicing. Use your game nickname to combine match and practice progress.",12,MUTED,false);
            hint.setWrapText(true);
            chooser=new VBox(8,nameLabel,select,hint);
        } else {
            Label name=label(player,20,INK,true);
            name.setWrapText(true);
            VBox active=new VBox(3,label("Active learning profile",12,MUTED,true),name);
            HBox select=new HBox(9,active,spring(),button("Switch profile",false,switchProfile));
            select.setAlignment(Pos.CENTER_LEFT); HBox.setHgrow(active,Priority.ALWAYS);
            chooser=new VBox(select);
        }
        chooser.setMaxWidth(Double.MAX_VALUE);
        VBox body=new VBox(13,panel(chooser));body.setPadding(new Insets(1,3,6,3));
        if(!status.isBlank())body.getChildren().add(warning(status));
        if(profile==null){
            Label title=label("Start learning",22,INK,true);
            Label desc=label("Choose a saved nickname or create your own to practice. You do not need to play a match first.",15,MUTED,false);desc.setWrapText(true);
            VBox empty=panel(title,desc);empty.setPadding(new Insets(28));body.getChildren().add(empty);
            scroll(body);return;
        }
        VBox accuracy=metric("Overall accuracy",percent(profile.accuracy()),
                answerCount(profile.totalAttempts())+" recorded",ACCENT);
        Label bySource=label("Gameplay: "+sourcePercent(profile.gameAccuracy())
                +"  •  Practice: "+sourcePercent(profile.practiceAccuracy()),12,MUTED,true);
        bySource.setWrapText(true);
        accuracy.getChildren().add(bySource);
        HBox metrics=new HBox(11,accuracy,
                metric("Questions covered",profile.covered()+" / "+profile.bank().size(),"Current question bank","#397AAE"),
                metric("Needs review",String.valueOf(profile.needsReview()),"Questions last answered incorrectly","#AD7240"));
        metrics.setAlignment(Pos.CENTER);for(var n:metrics.getChildren())HBox.setHgrow(n,Priority.ALWAYS);
        body.getChildren().add(metrics);

        VBox breakdown=panel(label("Accuracy by difficulty",18,INK,true));
        for(QuestionDifficulty level:QuestionDifficulty.values())breakdown.getChildren().add(levelRow(level,profile.level(level)));
        Label source=label(profile.gameAttempts()+" gameplay · "+profile.practiceAttempts()+" practice attempts",12,MUTED,false);
        source.setWrapText(true);breakdown.getChildren().add(source);
        Label scope=label("Only answers to current question versions are counted.",12,MUTED,false);scope.setWrapText(true);breakdown.getChildren().add(scope);

        Label practiceTitle=label("Choose your practice",18,INK,true);
        String recommendation=profile.needsReview()>0
                ? "Adaptive practice is recommended: review incorrect answers first, then focus on weaker difficulty levels."
                : profile.totalAttempts()==0 ? "Start with five mixed questions. Your learning progress builds as you answer."
                : "Adaptive practice prioritizes the difficulty with lower recorded accuracy and less-practiced questions.";
        Label detail=label(recommendation,13,MUTED,false);detail.setWrapText(true);
        Button adaptive=button("Start adaptive practice",true,()->start.accept(PracticeSession.Mode.ADAPTIVE));
        adaptive.setMaxWidth(Double.MAX_VALUE);adaptive.setDisable(profile.bank().isEmpty());
        Button review=button(profile.needsReview()==0?"No mistakes to review":"Review "+profile.needsReview()+" missed",false,()->start.accept(PracticeSession.Mode.REVIEW));
        review.setMaxWidth(Double.MAX_VALUE);review.setDisable(profile.needsReview()==0);
        HBox levels=new HBox(7);
        for(PracticeSession.Mode mode:List.of(PracticeSession.Mode.EASY,PracticeSession.Mode.MEDIUM,PracticeSession.Mode.HARD)){
            QuestionDifficulty level=QuestionDifficulty.valueOf(mode.name());
            Button b=button(level.name().substring(0,1)+level.name().substring(1).toLowerCase(),false,()->start.accept(mode));
            b.setMaxWidth(Double.MAX_VALUE);HBox.setHgrow(b,Priority.ALWAYS);b.setDisable(profile.level(level).available()==0);levels.getChildren().add(b);
        }
        VBox practice=panel(practiceTitle,detail,adaptive,review,label("Practice by difficulty",12,MUTED,true),levels);
        practice.setMinWidth(0);breakdown.setMinWidth(0);
        HBox analysis=new HBox(12,breakdown,practice);HBox.setHgrow(breakdown,Priority.ALWAYS);HBox.setHgrow(practice,Priority.ALWAYS);
        breakdown.setPrefWidth(470);practice.setPrefWidth(470);
        body.getChildren().add(analysis);
        if(profile.needsReview()>0){
            VBox missed=panel(label("Questions to review",18,INK,true));
            for(Question q:profile.missedQuestions().stream().limit(3).toList()){
                Label entry=label(q.getDifficulty()+"  ·  "+q.getText(),13,MUTED,false);entry.setWrapText(true);missed.getChildren().add(entry);
            }
            if(profile.needsReview()>3)missed.getChildren().add(label("And "+(profile.needsReview()-3)+" more in Review mistakes.",12,MUTED,false));
            body.getChildren().add(missed);
        }
        scroll(body);
    }

    public void showQuestion(PracticeSession session,Consumer<Integer> submit,Runnable dashboard,Runnable back){
        practiceHeader(session,back);
        Question q=session.current().orElseThrow();
        VBox card=questionCard(session,q);
        for(int i=0;i<session.answerOrder().size();i++){
            final int chosen=session.answerOrder().get(i);
            Button answer=answerButton(i,q.getAnswers().get(chosen));answer.setOnAction(e->submit.accept(chosen));
            card.getChildren().add(answer);
        }
        Label hint=label("Select an answer to reveal the correct response and lecture source.",13,MUTED,false);hint.setWrapText(true);
        card.getChildren().add(hint);
        practiceBody(card);
        footer(button("Back to dashboard",false,dashboard),null);
    }

    public void showFeedback(PracticeSession session,PracticeSession.Submission submission,String status,
                             Runnable next,Runnable dashboard,Runnable back){
        practiceHeader(session,back);
        QuestionResultEvent result=submission.result();Question q=result.getQuestion();
        VBox card=questionCard(session,q);
        for(int i=0;i<session.answerOrder().size();i++){
            int originalIndex=session.answerOrder().get(i);
            HBox row=new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);row.setPadding(new Insets(10,13,10,13));row.setMinHeight(42);
            boolean correct=originalIndex==q.getCorrectAnswerIndex(),selected=originalIndex==result.getSelectedAnswerIndex();
            String tag=correct?"✓":selected?"×":String.valueOf((char)('A'+i));
            String fg=correct?GREEN:selected?RED:INK;
            row.setStyle("-fx-background-radius:10;-fx-border-radius:10;-fx-border-width:1;-fx-background-color:"+
                    (correct?"#EAF6EE":selected?"#FDECF0":"#FFF9FC")+";-fx-border-color:"+
                    (correct?"#A9D8BB":selected?"#F0B6C1":"#EEDCE5")+";");
            Label letter=label(tag,15,fg,true);letter.setMinWidth(23);
            Label answer=label(q.getAnswers().get(originalIndex),14,fg,correct||selected);answer.setWrapText(true);answer.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(answer,Priority.ALWAYS);
            row.getChildren().addAll(letter,answer);
            card.getChildren().add(row);
        }
        Label title=label(result.isCorrect()?"Correct answer":"Review this answer",16,result.isCorrect()?GREEN:RED,true);
        Label info=label((result.isCorrect()?"You selected the correct answer.":"Correct answer: "+q.getAnswers().get(q.getCorrectAnswerIndex()))+
                "\nSource: "+q.getSource(),13,MUTED,false);info.setWrapText(true);
        VBox feedback=new VBox(5,title,info);feedback.setPadding(new Insets(13));feedback.setStyle("-fx-background-color:#F9EFF5;-fx-background-radius:10;");
        card.getChildren().add(feedback);
        if(!status.isBlank())card.getChildren().add(warning(status));
        practiceBody(card);
        footer(button("Back to dashboard",false,dashboard),button(session.answered()==session.goal()?"Finish session":"Next question",true,next));
    }

    public void showSummary(PracticeSession session,int unsaved,Runnable dashboard,Runnable another,Runnable back){
        header("Practice complete",session.player()+"  •  "+session.mode().title(),back);
        Label score=label(session.correct()+" / "+session.answered(),48,INK,true);
        Label caption=label("Correct answers",15,MUTED,true);
        ProgressBar bar=progress(session.answered()==0?0:(double)session.correct()/session.answered(),ACCENT);bar.setPrefWidth(280);
        VBox result=panel(label("Session results",23,INK,true),score,caption,bar,
                label(session.answered()-session.correct()+" incorrect answer(s)",14,MUTED,false));
        result.setAlignment(Pos.CENTER);result.setPadding(new Insets(25));
        LearningProfile p=session.profile();
        Label next=label(p.needsReview()>0
                ? p.needsReview()+" question(s) need review. Adaptive practice will prioritize them."
                : "No unresolved incorrect answers in the current bank. Keep practicing for broader coverage.",15,MUTED,false);
        next.setWrapText(true);next.setMaxWidth(450);
        result.getChildren().add(next);
        if(unsaved>0)result.getChildren().add(warning(unsaved+" answer(s) were not saved; the session score includes them."));
        if(unsaved==0)result.getChildren().add(label("Your answers are saved to your local learning profile.",13,GREEN,true));
        practiceBody(result);
        footer(button("Back to dashboard",false,dashboard),button("Practice again",true,another));
    }

    private void practiceHeader(PracticeSession session,Runnable back){
        header(session.mode().title(),session.player()+"  •  Untimed practice · no match score changes",back);
    }
    private VBox questionCard(PracticeSession session,Question q){
        Label number=label("Question "+(session.last().isPresent()?session.answered():session.answered()+1)+" of "+session.goal(),13,MUTED,true);
        Label tier=label(q.getDifficulty().name(),12,levelColor(q.getDifficulty()),true);
        tier.setPadding(new Insets(5,10,5,10));tier.setStyle(tier.getStyle()+"-fx-background-color:"+levelBackground(q.getDifficulty())+";-fx-background-radius:8;");
        HBox top=new HBox(10,number,spring(),tier);top.setAlignment(Pos.CENTER_LEFT);
        ProgressBar progress=progress(session.goal()==0?0:(double)session.answered()/session.goal(),ACCENT);progress.setMaxWidth(Double.MAX_VALUE);
        Label question=label(q.getText(),23,INK,true);question.setWrapText(true);question.setMaxWidth(Double.MAX_VALUE);
        Label reason=label(session.selectionReason(),12,MUTED,false);reason.setWrapText(true);
        VBox card=panel(top,progress,reason,question);card.setSpacing(10);card.setPadding(new Insets(20,25,20,25));card.setMaxWidth(800);
        return card;
    }
    private Button answerButton(int i,String answer){
        Button b=button((char)('A'+i)+".  "+answer,false,()->{});
        b.setWrapText(true);b.setMaxWidth(Double.MAX_VALUE);b.setAlignment(Pos.CENTER_LEFT);b.setMinHeight(47);
        return b;
    }
    private void practiceBody(VBox card){
        VBox wrapper=new VBox(card);wrapper.setAlignment(Pos.TOP_CENTER);wrapper.setPadding(new Insets(3,6,6,6));
        card.setMaxWidth(800);scroll(wrapper);
    }
    private void header(String title,String subtitle,Runnable back){
        Label h=label(title,26,INK,true),sub=label(subtitle,13,MUTED,false);sub.setWrapText(true);
        VBox identity=new VBox(2,h,sub);
        HBox header=new HBox(15,identity,spring(),button("Main menu",false,back));header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(11,16,11,16));header.setStyle(CARD);
        root.setTop(header);BorderPane.setMargin(header,new Insets(0,0,13,0));
    }
    private void footer(Button left,Button right){
        HBox row=new HBox(10,left,spring());if(right!=null)row.getChildren().add(right);
        row.setAlignment(Pos.CENTER_LEFT);row.setStyle(CARD);row.setPadding(new Insets(8,13,8,13));
        root.setBottom(row);BorderPane.setMargin(row,new Insets(12,0,0,0));
    }
    private void scroll(Region content){
        ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background:"+BG+";-fx-background-color:transparent;-fx-border-color:transparent;");
        root.setCenter(scroll);
    }
    private static VBox metric(String name,String value,String detail,String color){
        Label small=label(name,13,MUTED,true),big=label(value,30,color,true),caption=label(detail,12,MUTED,false);
        caption.setWrapText(true);VBox box=panel(small,big,caption);box.setSpacing(4);box.setMinWidth(0);box.setPrefWidth(285);return box;
    }
    private static VBox levelRow(QuestionDifficulty level,LearningProfile.LevelStats stats){
        Label name=label(level.name().substring(0,1)+level.name().substring(1).toLowerCase(),14,levelColor(level),true);
        Label value=label(percent(stats.accuracy()),14,INK,true);
        HBox row=new HBox(9,name,spring(),value);row.setAlignment(Pos.CENTER_LEFT);
        ProgressBar bar=progress(stats.accuracy().orElse(0)/100,levelColor(level));bar.setMaxWidth(Double.MAX_VALUE);
        Label detail=label(answerCount(stats.attempts())+"  •  "+stats.covered()+" / "+stats.available()+" covered",12,MUTED,false);
        VBox box=new VBox(4,row,bar,detail);box.setPadding(new Insets(2,0,2,0));return box;
    }
    private static VBox panel(javafx.scene.Node... nodes){VBox v=new VBox(10,nodes);v.setPadding(new Insets(15));v.setStyle(CARD);return v;}
    private static String percent(OptionalDouble value){return value.isPresent()?Math.round(value.getAsDouble())+"%":"—";}
    private static String sourcePercent(OptionalDouble value){return value.isPresent()?percent(value):"No answers";}
    private static String answerCount(int count){return count+" "+(count==1?"answer":"answers");}
    private static ProgressBar progress(double value,String color){
        ProgressBar p=new ProgressBar(value);
        p.setStyle("-fx-accent:"+color+";");
        p.setMinHeight(14);p.setPrefHeight(14);p.setMaxHeight(14);
        return p;
    }
    private static Label warning(String message){Label l=label(message,13,"#945B2D",true);l.setWrapText(true);l.setMaxWidth(Double.MAX_VALUE);l.setPadding(new Insets(10));l.setStyle(l.getStyle()+"-fx-background-color:#FFF1D9;-fx-background-radius:9;");return l;}
    private static String levelColor(QuestionDifficulty d){return switch(d){case EASY->"#287D53";case MEDIUM->"#9D691D";case HARD->"#A23F4B";};}
    private static String levelBackground(QuestionDifficulty d){return switch(d){case EASY->"#E6F4E9";case MEDIUM->"#FFF1D2";case HARD->"#FBE3E8";};}
    private static Region spring(){Region r=new Region();HBox.setHgrow(r,Priority.ALWAYS);return r;}
    private static Label label(String text,int size,String color,boolean bold){Label l=new Label(text);l.setStyle("-fx-font-size:"+size+"px;-fx-text-fill:"+color+";-fx-font-weight:"+(bold?"bold":"normal")+";");return l;}
    private static Button button(String title,boolean primary,Runnable action){
        Button b=new Button(title);b.setOnAction(e->action.run());b.setMinHeight(primary?44:38);
        b.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-cursor:hand;-fx-background-radius:10;-fx-border-radius:10;-fx-padding:9 14;"
                +"-fx-background-color:"+(primary?"linear-gradient(to bottom,#FBC1D7,#E995B7)":"#FFFFFF")+";"
                +"-fx-text-fill:"+(primary?"#4E2340":INK)+";-fx-border-color:"+(primary?"#C96491":"#E7C5D5")+";");
        UiEffects.interactive(b);return b;
    }
}
