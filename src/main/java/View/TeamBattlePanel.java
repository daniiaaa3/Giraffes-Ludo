package View;

import Model.GameState;
import Model.GameSetup.PlayerEntry;
import Model.TeamBattleRules;
import Model.TeamBattleRules.TeamId;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** Compact, theme-compatible live team progress. Counts come directly from the board. */
public final class TeamBattlePanel {
    private final VBox root = new VBox(8);
    private final Label assist = Theme.label("", "pg-caption");
    private final TeamBattleRules rules;
    private final TeamRow a;
    private final TeamRow b;

    public TeamBattlePanel(GameState state) {
        rules = state.getTeamBattleRules().orElseThrow();
        root.setId("team-battle-panel");
        root.getStyleClass().add("pg-card-soft");
        root.setAlignment(Pos.CENTER_LEFT);
        root.setMaxWidth(Double.MAX_VALUE);
        a = new TeamRow(rules.getTeam(TeamId.A));
        b = new TeamRow(rules.getTeam(TeamId.B));
        assist.setId("team-assist-status");
        assist.setWrapText(true);
        assist.setMaxWidth(Double.MAX_VALUE);
        root.getChildren().addAll(Theme.label("TEAM BATTLE · 2 VS 2", "pg-eyebrow"),
                a.box, b.box, assist);
        update(state);
    }

    public VBox getRoot() { return root; }

    public void update(GameState state) {
        a.update(rules.finishedPieces(TeamId.A, state::getFinishedPieceCount));
        b.update(rules.finishedPieces(TeamId.B, state::getFinishedPieceCount));
        PlayerEntry actor = state.getActivePlayer();
        if (state.isGameOver()) {
            assist.setText(state.getWinningTeam().orElseThrow().name() + " wins!");
        } else if (state.isAssisting(actor)) {
            assist.setText(actor.name() + " assists " +
                    state.getControlledPlayer(actor).orElseThrow().name());
        } else {
            assist.setText(rules.teamOf(actor).name() + " · " + actor.name() + "'s turn");
        }
    }

    private static final class TeamRow {
        final VBox box = new VBox(3);
        final Label count = Theme.label("", "pg-caption");
        final ProgressBar bar = new ProgressBar(0);
        int previous = -1;
        Timeline animation;

        TeamRow(TeamBattleRules.Team team) {
            String suffix = team.id().name().toLowerCase(java.util.Locale.ROOT);
            Label name = Theme.label(team.id() + " · " + team.name(), "roster-name");
            name.setMaxWidth(Double.MAX_VALUE);
            name.setMinWidth(0);
            name.setTooltip(new Tooltip(team.name()));
            count.setId("team-progress-" + suffix);
            count.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
            HBox header = new HBox(4, name, count);
            header.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(name, Priority.ALWAYS);
            bar.setId("team-progress-bar-" + suffix);
            bar.setAccessibleText(team.name() + " pieces home");
            bar.setMaxWidth(Double.MAX_VALUE);
            bar.setPrefHeight(9);
            box.getChildren().addAll(header, bar);
        }

        void update(int pieces) {
            if (previous == pieces) return;
            count.setText(pieces + " / 8");
            double target = pieces / 8.0;
            if (animation != null) animation.stop();
            if (previous < 0) {
                bar.setProgress(target);
            } else {
                animation = new Timeline(new KeyFrame(Motion.ms(330),
                        new KeyValue(bar.progressProperty(), target)));
                animation.play();
            }
            previous = pieces;
        }
    }
}
