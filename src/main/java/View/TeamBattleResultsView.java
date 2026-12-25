package View;

import Model.GameState;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;

/** The winning team shares first place, with no misleading individual ranking. */
public final class TeamBattleResultsView {
    private final BorderPane root = new BorderPane();
    private final Button menu = Theme.secondary("Main Menu");
    private final Button rematch = Theme.primary("Play Again");

    public TeamBattleResultsView(GameState state) {
        TeamBattleRules rules = state.getTeamBattleRules().orElseThrow();
        TeamBattleRules.Team winner = state.getWinningTeam().orElseThrow();
        TeamBattleRules.Team other = rules.getTeams().stream()
                .filter(t -> t.id() != winner.id()).findFirst().orElseThrow();
        root.setId("team-battle-results");
        root.getStyleClass().addAll("menu-root", "pg-bg");

        Label title = Theme.label(winner.name() + " wins!", "pg-title");
        title.setId("team-battle-winner");
        title.setWrapText(true);
        Label context = Theme.label("8 / 8 pieces home  ·  " + state.getDifficulty().name(), "pg-body");
        VBox heading = new VBox(6, Theme.label("TEAM BATTLE · VICTORY", "pg-eyebrow"), title, context);
        HBox hero = new HBox(20, GameIcons.create(GameIcons.Kind.STAR, 64,
                Color.web("#B4701A")), heading);
        hero.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(heading, Priority.ALWAYS);
        VBox champions = teamCard(state, winner, true);
        VBox runnersUp = teamCard(state, other, false);

        VBox card = new VBox(16, hero, champions, runnersUp);
        card.getStyleClass().add("pg-card");
        card.setPadding(new Insets(24));
        card.setMaxWidth(760);
        StackPane content = new StackPane(card);
        content.setPadding(new Insets(20));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        menu.setId("team-results-menu");
        rematch.setId("team-results-rematch");
        HBox actions = new HBox(12, menu, rematch);
        actions.setAlignment(Pos.CENTER_RIGHT);
        actions.setMaxWidth(760);
        StackPane footer = new StackPane(actions);
        footer.setPadding(new Insets(8, 20, 20, 20));
        root.setBottom(footer);

        reveal(hero, 0);
        reveal(champions, 90);
        reveal(runnersUp, 180);
    }

    private VBox teamCard(GameState state, TeamBattleRules.Team team, boolean champion) {
        int total = team.members().stream().mapToInt(state::getFinishedPieceCount).sum();
        Label name = Theme.label(team.name(), "pg-heading");
        name.setWrapText(true);
        Label status = Theme.chip(champion ? "CHAMPIONS" : "RUNNERS-UP",
                champion ? "pg-chip-cream" : "pg-chip-lilac");
        Label score = Theme.label(total + " / 8 pieces home", "pg-body");
        ProgressBar bar = new ProgressBar(total / 8.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        HBox people = new HBox(12);
        for (PlayerEntry player : team.members()) {
            Label playerName = Theme.label(player.name(), "pg-heading");
            playerName.setWrapText(true);
            VBox identity = new VBox(4, playerName, Theme.label(
                    state.getFinishedPieceCount(player) + " / 4 home", "pg-caption"));
            HBox person = new HBox(8, AvatarImages.portrait(player.avatar(), 46,
                    PlayerPalette.hex(player.color())), identity);
            person.setAlignment(Pos.CENTER_LEFT);
            person.setMinWidth(0);
            person.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(person, Priority.ALWAYS);
            people.getChildren().add(person);
        }
        VBox card = new VBox(9, status, name, score, bar, people);
        card.setId(champion ? "team-champions-card" : "team-runners-up-card");
        card.setPadding(new Insets(16));
        card.getStyleClass().add("pg-card-soft");
        return card;
    }

    private void reveal(javafx.scene.Node node, double delay) {
        node.setOpacity(0);
        node.setTranslateY(12);
        FadeTransition fade = new FadeTransition(Motion.ms(300), node);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Motion.ms(320), node);
        slide.setToY(0);
        ParallelTransition sequence = new ParallelTransition(fade, slide);
        sequence.setDelay(Motion.ms(delay));
        sequence.play();
    }

    public Parent getRoot() { return root; }
    public Button getMenuButton() { return menu; }
    public Button getRematchButton() { return rematch; }
}
