package View;

import Model.GameTheme;

import Model.*;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.ClosePath;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.PathElement;
import javafx.scene.shape.StrokeLineJoin;

import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.function.Consumer;

/** Learning dashboard and untimed practice, using the project's pink/plum visual language. */
public final class LearningLabView {
    private static final String INK="-edu-512b45", MUTED="-edu-795c6d", ACCENT="-edu-a54876", BG="-edu-fdf3f8",
            GREEN="-edu-287d53", RED="-edu-a23f4b";
    private final BorderPane root=new BorderPane();
    private static final String CARD="-fx-background-color:-edu-ffffff;-fx-background-radius:16;"
            +"-fx-border-color:-edu-edd9e4;-fx-border-radius:16;-fx-effect:dropshadow(gaussian,rgba(113,54,88,0.08),12,0.12,0,3);";

    private final GameTheme educationTheme;
    private Runnable studyPlanner;

    public void setOnStudyPlanner(Runnable action) {
        studyPlanner = action;
    }

    public GameTheme getEducationTheme() {
        return educationTheme;
    }

    public LearningLabView() {
        this(GameTheme.CLASSIC_PASTEL);
    }

    public LearningLabView(GameTheme theme) {
        educationTheme = java.util.Objects.requireNonNull(theme);
        root.setStyle("-fx-background-color:" + BG + ";");
        root.setPadding(new Insets(16,22,16,22));
        root.getStyleClass().add("education-theme-root");
        if (theme == GameTheme.MIDNIGHT) {
            root.getStyleClass().add("education-midnight");
        }
        GameThemeStyler.apply(root, theme);
    }
    public Parent getRoot(){return root;}

    public void showDashboard(List<String> names,String player,LearningProfile profile,String status,
                              Consumer<String> open,Consumer<PracticeSession.Mode> start,Runnable switchProfile,Runnable back){
        header("Learning Lab","Question practice and learning progress",back);
        root.setBottom(null);
        if (player == null || profile == null) {
            showProfileEntry(names,status,open);
            return;
        }
        Label name=label(player,20,INK,true);
        name.setWrapText(true);
        VBox active=new VBox(3,label("Active learning profile",12,MUTED,true),name);
        HBox select=new HBox(9,active,spring(),button("Switch profile",false,switchProfile));
        select.setAlignment(Pos.CENTER_LEFT); HBox.setHgrow(active,Priority.ALWAYS);
        VBox chooser=new VBox(select);
        chooser.setMaxWidth(Double.MAX_VALUE);
        VBox body=new VBox(13,panel(chooser));body.setPadding(new Insets(1,3,6,3));
        if(!status.isBlank())body.getChildren().add(warning(status));
        VBox accuracy=metric("Overall accuracy",percent(profile.accuracy()),
                answerCount(profile.totalAttempts())+" recorded",ACCENT);
        Label bySource=label("Gameplay: "+sourcePercent(profile.gameAccuracy())
                +"  •  Practice: "+sourcePercent(profile.practiceAccuracy()),12,MUTED,true);
        bySource.setWrapText(true);
        accuracy.getChildren().add(bySource);
        HBox metrics=new HBox(11,accuracy,
                metric("Questions covered",profile.covered()+" / "+profile.bank().size(),"Current question bank","-edu-397aae"),
                metric("Needs review",String.valueOf(profile.needsReview()),"Questions last answered incorrectly","-edu-ad7240"));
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
        if (studyPlanner != null) {
            Button plan = button("Gigi’s Study Planner", false, studyPlanner);
            plan.setId("learning-study-planner");
            plan.setMaxWidth(Double.MAX_VALUE);
            practice.getChildren().addAll(plan,
                    label("Schedule reviews, set goals and track your study streak.", 12, MUTED, false));
        }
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

    /**
     * Entry screen for both beginners and returning learners. No registration,
     * match or persistent account is required. Both choices use the same
     * existing nickname lookup and practice dashboard.
     */
    private void showProfileEntry(List<String> names,String status,Consumer<String> open){
        Label title=label("Practice at your own pace",26,INK,true);
        title.setWrapText(true);
        title.setMaxWidth(Double.MAX_VALUE);
        title.setAlignment(Pos.CENTER);
        title.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        // The welcoming giraffe stands beside the card, rather than occupying
        // space inside the profile controls. Use the familiar open-palm
        // giraffe from the main menu.
        ImageView guide=feedbackMascot(false);
        Image normal=mascotImage("/images/menu-mascots.png");
        if(normal!=null){
            guide.setImage(normal);
            guide.setViewport(scaledCrop(new Rectangle2D(193,1,467,878),normal,1774,887));
        }
        guide.setFitWidth(190);
        guide.setFitHeight(356);
        guide.setAccessibleText("Gigi welcoming you to the Learning Lab");
        StackPane mascot=new StackPane(guide);
        mascot.setAlignment(Pos.TOP_CENTER);
        mascot.setMinSize(196,386);
        mascot.setPrefSize(196,386);
        mascot.setMaxSize(196,386);
        mascot.setMouseTransparent(true);
        mascot.setViewOrder(-1);
        StackPane.setMargin(guide,new Insets(30,0,0,0));
        boolean hasMascot=guide.getImage()!=null;
        if(hasMascot)animateFeedback(guide,false);

        Label main=label("Hi, I'm Gigi! You can practice before playing a match.",15,INK,true);
        main.setWrapText(true);
        main.setMaxWidth(Double.MAX_VALUE);
        main.setAlignment(Pos.CENTER);
        main.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        Label detail=entryNote("Answer questions, review mistakes and track your progress.");
        detail.setAlignment(Pos.CENTER);
        detail.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        detail.setMaxWidth(535);
        VBox intro=new VBox(8,title,main,detail);
        intro.setAlignment(Pos.CENTER);
        intro.setMaxWidth(Double.MAX_VALUE);

        // Start by entering any nickname, including a previously used one.
        TextField nickname=new TextField();
        nickname.setPromptText("Enter your nickname");
        nickname.setAccessibleText("Your learning nickname");
        styleEntryField(nickname);
        Button begin=button("Choose practice",true,()->open.accept(nickname.getText().trim()));
        begin.setMaxWidth(Double.MAX_VALUE);
        begin.disableProperty().bind(Bindings.createBooleanBinding(
                ()->nickname.getText()==null||nickname.getText().isBlank(),nickname.textProperty()));
        nickname.setOnAction(e->{if(!begin.isDisabled())begin.fire();});
        VBox enter=entryOption("Start learning",
                "Enter any nickname to begin.",nickname,begin);

        Region choices=enter;
        if(!names.isEmpty()){
            // Returning learners have a distinct, non-editable saved picker.
            ComboBox<String> saved=new ComboBox<>();
            saved.getItems().setAll(names);
            saved.setPromptText("Select a saved nickname");
            saved.setAccessibleText("Saved learning nicknames");
            saved.setVisibleRowCount(7);
            styleEntryField(saved);
            // A white base keeps the drop-down arrow in the same visual family.
            saved.setStyle(saved.getStyle()+"-fx-base:-edu-ffffff;");
            Button resume=button("Open saved progress",false,()->open.accept(saved.getValue()));
            resume.setMaxWidth(Double.MAX_VALUE);
            resume.setMinHeight(44);
            resume.disableProperty().bind(saved.valueProperty().isNull());
            VBox returning=entryOption("Continue learning",
                    "Choose a nickname you have used before.",saved,resume);
            HBox twoChoices=new HBox(14,enter,returning);
            twoChoices.setAlignment(Pos.CENTER);
            enter.setPrefWidth(325);returning.setPrefWidth(325);
            HBox.setHgrow(enter,Priority.ALWAYS);
            HBox.setHgrow(returning,Priority.ALWAYS);
            choices=twoChoices;
        }else{
            enter.setMaxWidth(410);
        }

        Label privacy=entryNote("Use your match nickname to combine gameplay and practice answers. Your progress is saved on this computer.");
        privacy.setAlignment(Pos.CENTER);
        privacy.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        privacy.setMaxWidth(550);

        VBox welcome=panel(intro,choices,privacy);
        welcome.setSpacing(16);
        welcome.setAlignment(Pos.CENTER);
        welcome.setPadding(new Insets(22,26,22,26));
        double cardWidth=names.isEmpty()?535:710;
        welcome.setPrefWidth(cardWidth);
        welcome.setMaxWidth(cardWidth);
        welcome.setMinWidth(0);
        if(!status.isBlank())welcome.getChildren().add(1,warning(status));

        // Center the complete mascot-and-card composition. On smaller
        // windows the optional decoration yields space to the form.
        HBox composition=new HBox(-7,mascot,welcome);
        composition.setAlignment(Pos.TOP_CENTER);
        composition.setMaxWidth(cardWidth+189);
        HBox.setHgrow(welcome,Priority.ALWAYS);
        VBox centered=new VBox(composition);
        centered.setAlignment(Pos.CENTER);
        centered.setPadding(new Insets(15,10,22,10));
        mascot.visibleProperty().bind(Bindings.createBooleanBinding(
                ()->hasMascot&&centered.getWidth()>=(names.isEmpty()?620:820),
                centered.widthProperty()));
        mascot.managedProperty().bind(mascot.visibleProperty());
        ScrollPane page=new ScrollPane(centered);
        page.setFitToWidth(true);
        page.setFitToHeight(true);
        page.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        page.setStyle("-fx-background:"+BG+";-fx-background-color:transparent;-fx-border-color:transparent;");
        root.setCenter(page);
    }

    private static VBox entryOption(String heading,String description,Control field,Button action){
        Label title=label(heading,19,INK,true);
        title.setWrapText(true);
        Label detail=entryNote(description);
        // Equal-height option cards keep both fields and actions aligned.
        Region space=new Region();
        VBox.setVgrow(space,Priority.ALWAYS);
        VBox option=new VBox(10,title,detail,space,field,action);
        option.setMinWidth(0);
        option.setMaxWidth(Double.MAX_VALUE);
        option.setPadding(new Insets(19));
        option.setStyle("-fx-background-color:-edu-fff8fb;-fx-background-radius:14;"
                +"-fx-border-color:-edu-eed8e3;-fx-border-radius:14;");
        return option;
    }

    private static Label entryNote(String text){
        Label note=label(text,13,MUTED,false);
        note.setWrapText(true);
        note.setMaxWidth(Double.MAX_VALUE);
        return note;
    }

    private static void styleEntryField(Control field){
        field.setMaxWidth(Double.MAX_VALUE);
        field.setMinWidth(0);
        field.setPrefHeight(44);
        field.setMinHeight(44);
        field.setStyle("-fx-font-size:14px;-fx-text-fill:"+INK+";-fx-prompt-text-fill:"+MUTED+";"
                +"-fx-background-color:-edu-ffffff;-fx-background-radius:10;-fx-border-radius:10;"
                +"-fx-border-color:-edu-e7c5d5;-fx-border-width:1;-fx-padding:5 10;");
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
                    (correct?"-edu-eaf6ee":selected?"-edu-fdecf0":"-edu-fff9fc")+";-fx-border-color:"+
                    (correct?"-edu-a9d8bb":selected?"-edu-f0b6c1":"-edu-eedce5")+";");
            Label letter=label(tag,15,fg,true);letter.setMinWidth(23);
            Label answer=label(q.getAnswers().get(originalIndex),14,fg,correct||selected);answer.setWrapText(true);answer.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(answer,Priority.ALWAYS);
            row.getChildren().addAll(letter,answer);
            card.getChildren().add(row);
        }
        boolean correct=result.isCorrect();
        Label title=label(correct?"Great job! That's correct.":"Not quite — let's review it.",16,correct?GREEN:INK,true);
        title.setWrapText(true);
        Label info=label((correct?"":"Correct answer: "+q.getAnswers().get(q.getCorrectAnswerIndex())+"\n")
                +"Source: "+q.getSource(),13,MUTED,false);
        info.setWrapText(true);
        card.getChildren().add(giraffeFeedback(correct,title,info));
        if(!status.isBlank())card.getChildren().add(warning(status));
        practiceBody(card);
        footer(button("Back to dashboard",false,dashboard),button(session.answered()==session.goal()?"Finish session":"Next question",true,next));
    }

    /** Friendly answer feedback from the same official Training Academy mascot. */
    private HBox giraffeFeedback(boolean correct,Label title,Label explanation){
        ImageView giraffe=feedbackMascot(correct);
        boolean hasMascot=giraffe.getImage()!=null;
        title.setMaxWidth(Double.MAX_VALUE);
        explanation.setMaxWidth(Double.MAX_VALUE);

        VBox words=new VBox(5,title,explanation);
        words.setPadding(new Insets(19,23,19,23));
        words.setAlignment(Pos.CENTER_LEFT);
        words.setMinWidth(0);
        words.setMaxWidth(Double.MAX_VALUE);

        Path cloud=new Path();
        cloud.setManaged(false);
        cloud.setMouseTransparent(true);
        cloud.setStrokeLineJoin(StrokeLineJoin.ROUND);
        cloud.setStrokeWidth(1.4);
        cloud.setFill(Color.web(correct
                ? (educationTheme == GameTheme.MIDNIGHT ? "#223E35" : "#F1FAF4")
                : (educationTheme == GameTheme.CLASSIC_PASTEL
                    ? "#FFF5FA" : GameThemePalette.of(educationTheme).softSurface())));
        cloud.setStroke(Color.web(correct
                ? "#B0D7BF"
                : (educationTheme == GameTheme.CLASSIC_PASTEL
                    ? "#DDA9C5" : GameThemePalette.of(educationTheme).border())));
        StackPane dialogue=new StackPane(cloud,words);
        dialogue.setMinWidth(0);
        dialogue.setMinHeight(90);
        dialogue.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(dialogue,Priority.ALWAYS);
        Runnable redraw=()->drawFeedbackCloud(cloud,dialogue.getWidth(),dialogue.getHeight(),hasMascot);
        dialogue.widthProperty().addListener((obs,oldValue,newValue)->redraw.run());
        dialogue.heightProperty().addListener((obs,oldValue,newValue)->redraw.run());

        HBox row=new HBox(9);
        row.setAlignment(Pos.TOP_LEFT);
        row.setPadding(new Insets(3,1,3,1));
        if(hasMascot){
            StackPane mascot=new StackPane(giraffe);
            mascot.setMinSize(72,116);
            mascot.setPrefSize(72,116);
            mascot.setMaxSize(72,116);
            mascot.setMouseTransparent(true);
            row.getChildren().add(mascot);
            animateFeedback(giraffe,correct);
        }
        row.getChildren().add(dialogue);
        return row;
    }

    private static ImageView feedbackMascot(boolean correct){
        ImageView view=new ImageView();
        view.setPreserveRatio(true);
        view.setSmooth(true);
        view.setFitWidth(66);
        view.setFitHeight(116);
        view.setMouseTransparent(true);
        view.setAccessibleText("Gigi, your learning guide");
        Image sheet=mascotImage("/images/menu-mascot-poses.png");
        if(sheet!=null){
            // Raised game piece on success, friendly wave on a mistake.
            Rectangle2D crop=correct?new Rectangle2D(1128,2,272,498)
                    :new Rectangle2D(615,4,269,497);
            view.setImage(sheet);
            view.setViewport(scaledCrop(crop,sheet,1536,1024));
        }else{
            Image normal=mascotImage("/images/menu-mascots.png");
            if(normal!=null){
                view.setImage(normal);
                view.setViewport(scaledCrop(new Rectangle2D(193,1,467,878),normal,1774,887));
            }
        }
        return view;
    }

    private static Image mascotImage(String resource){
        try{
            URL url=LearningLabView.class.getResource(resource);
            if(url==null)return null;
            Image image=new Image(url.toExternalForm());
            return image.isError()||image.getWidth()<2||image.getHeight()<2?null:image;
        }catch(RuntimeException unavailable){return null;}
    }

    private static Rectangle2D scaledCrop(Rectangle2D rect,Image image,double w,double h){
        double sx=image.getWidth()/w,sy=image.getHeight()/h;
        return new Rectangle2D(rect.getMinX()*sx,rect.getMinY()*sy,rect.getWidth()*sx,rect.getHeight()*sy);
    }

    /** Short one-shot animation; no running animation is retained after navigation. */
    private static void animateFeedback(ImageView giraffe,boolean correct){
        FadeTransition appear=new FadeTransition(Motion.ms(240),giraffe);
        appear.setFromValue(.25);appear.setToValue(1);
        TranslateTransition reaction=new TranslateTransition(Motion.ms(240),giraffe);
        reaction.setFromY(0);reaction.setToY(correct?-5:-2);
        reaction.setInterpolator(Interpolator.EASE_BOTH);
        reaction.setAutoReverse(true);reaction.setCycleCount(2);
        ParallelTransition animation=new ParallelTransition(appear,reaction);
        ReducedMotion.playDecorative(giraffe, animation);
    }

    /** Scalloped compact speech cloud, matching the Training Academy guide. */
    private static void drawFeedbackCloud(Path path,double w,double h,boolean tail){
        if(w<85||h<80)return;
        double left=12,right=w-12,top=12,bottom=h-12,corner=26;
        int lobes=w>=350?5:3;
        double dx=(w-2*corner)/lobes;
        List<PathElement> shape=new ArrayList<>();
        shape.add(new MoveTo(corner,top));
        for(int i=0;i<lobes;i++){
            double x=corner+i*dx;
            shape.add(new CubicCurveTo(x+dx*.16,0,x+dx*.84,0,x+dx,top));
        }
        shape.add(new CubicCurveTo(w-7,2,w-1,21,right,28));
        shape.add(new CubicCurveTo(w+2,28+(h-56)*.22,w+2,h-28-(h-56)*.22,right,h-28));
        shape.add(new CubicCurveTo(w-1,h-21,w-7,h-2,w-corner,bottom));
        for(int i=0;i<lobes;i++){
            double x=w-corner-i*dx;
            shape.add(new CubicCurveTo(x-dx*.16,h,x-dx*.84,h,x-dx,bottom));
        }
        shape.add(new CubicCurveTo(7,h-2,1,h-21,left,h-28));
        if(tail){
            double y=35;
            shape.add(new CubicCurveTo(1,h-35,1,y+14,left,y+10));
            shape.add(new CubicCurveTo(8,y+5,-5,y+4,-17,y+1));
            shape.add(new CubicCurveTo(-5,y-1,6,y-6,left,y-9));
            shape.add(new CubicCurveTo(1,18,7,2,corner,top));
        }else{
            shape.add(new CubicCurveTo(0,h*.65,0,h*.35,left,28));
            shape.add(new CubicCurveTo(1,21,7,2,corner,top));
        }
        shape.add(new ClosePath());
        path.getElements().setAll(shape);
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
    private static Label warning(String message){Label l=label(message,13,"-edu-945b2d",true);l.setWrapText(true);l.setMaxWidth(Double.MAX_VALUE);l.setPadding(new Insets(10));l.setStyle(l.getStyle()+"-fx-background-color:-edu-fff1d9;-fx-background-radius:9;");return l;}
    private static String levelColor(QuestionDifficulty d){return switch(d){case EASY->"-edu-287d53";case MEDIUM->"-edu-9d691d";case HARD->"-edu-a23f4b";};}
    private static String levelBackground(QuestionDifficulty d){return switch(d){case EASY->"-edu-e6f4e9";case MEDIUM->"-edu-fff1d2";case HARD->"-edu-fbe3e8";};}
    private static Region spring(){Region r=new Region();HBox.setHgrow(r,Priority.ALWAYS);return r;}
    private static Label label(String text,int size,String color,boolean bold){Label l=new Label(text);l.setStyle("-fx-font-size:"+size+"px;-fx-text-fill:"+color+";-fx-font-weight:"+(bold?"bold":"normal")+";");return l;}
    private static Button button(String title,boolean primary,Runnable action){
        Button b=new Button(title);b.setOnAction(e->action.run());b.setMinHeight(primary?44:38);
        b.setStyle("-fx-font-size:14px;-fx-font-weight:bold;-fx-cursor:hand;-fx-background-radius:10;-fx-border-radius:10;-fx-padding:9 14;"
                +"-fx-background-color:"+(primary?"linear-gradient(to bottom,-edu-fbc1d7,-edu-e995b7)":"-edu-ffffff")+";"
                +"-fx-text-fill:"+(primary?"-edu-4e2340":INK)+";-fx-border-color:"+(primary?"-edu-c96491":"-edu-e7c5d5")+";");
        UiEffects.interactive(b);return b;
    }
}
