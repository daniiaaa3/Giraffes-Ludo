package View;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import Model.GameSetup.PlayerEntry;
import Model.TeamBattleSave;
import Model.TeamBattleSaveRepository.LoadResult;
import Model.TeamBattleSaveRepository.Status;
import Model.TeamBattleRules.Team;
import Model.TeamBattleRules.TeamId;
import Model.Piece;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Resume browser for unfinished team matches. This view never performs
 * disk I/O; callbacks allow the application to revalidate and load a slot
 * or delete it after the player's explicit confirmation.
 */
public final class SavedTeamBattlesView {
    private static final String ALL = "All difficulties";
    private final BorderPane root = new BorderPane();
    private final VBox results = new VBox(12);
    private final TextField search = new TextField();
    private final ComboBox<String> difficulty = new ComboBox<>();
    private final ComboBox<String> order = new ComboBox<>();
    private final Label count = Theme.label("", "pg-caption");
    private final Label warning = Theme.label("", "pg-body");
    private final DateTimeFormatter date = DateTimeFormatter
            .ofPattern("dd MMM yyyy  •  HH:mm", Locale.ENGLISH).withZone(ZoneId.systemDefault());
    private final Consumer<UUID> resume;
    private final Consumer<UUID> delete;
    private List<LoadResult> entries = List.of();

    public SavedTeamBattlesView(List<LoadResult> entries, String error,
            Runnable back, Consumer<UUID> resume, Consumer<UUID> delete) {
        this.resume = Objects.requireNonNull(resume);
        this.delete = Objects.requireNonNull(delete);
        Objects.requireNonNull(back);
        root.setId("saved-team-battles-screen");
        root.getStyleClass().addAll("menu-root", "pg-bg");

        Label title = Theme.label("Saved Team Battles", "pg-title");
        title.setWrapText(true);
        Label subtitle = Theme.label("Pick up an unfinished match with your teammate.", "pg-body");
        subtitle.setWrapText(true);
        search.setId("saved-team-battles-search");
        search.setAccessibleText("Search saved team battles by team or player");
        search.setPromptText("Search team or player...");
        search.getStyleClass().add("setup-name");
        search.setMinWidth(0);
        HBox.setHgrow(search, Priority.ALWAYS);

        difficulty.getItems().addAll(ALL, "Easy", "Medium", "Hard");
        difficulty.setValue(ALL);
        difficulty.setId("saved-team-battles-difficulty");
        difficulty.setAccessibleText("Filter saved team battles by difficulty");
        difficulty.getStyleClass().add("setup-count");
        difficulty.setPrefWidth(155);
        order.getItems().addAll("Newest first", "Oldest first");
        order.setValue("Newest first");
        order.setId("saved-team-battles-order");
        order.setAccessibleText("Sort saved team battles by date");
        order.getStyleClass().add("setup-count");
        order.setPrefWidth(140);
        Button clear = Theme.ghost("Clear");
        clear.setId("saved-team-battles-clear");
        clear.setOnAction(event -> {
            search.clear();
            difficulty.setValue(ALL);
            order.setValue("Newest first");
        });
        FlowPane filters = new FlowPane(9, 8, difficulty, order, clear);
        filters.setAlignment(Pos.CENTER_LEFT);
        VBox header = new VBox(8, title, subtitle, search, filters, count, warning);
        header.getStyleClass().add("pg-card");
        header.setPadding(new Insets(20, 24, 18, 24));
        count.setId("saved-team-battles-count");
        warning.setId("saved-team-battles-warning");
        warning.setWrapText(true);
        warning.managedProperty().bind(warning.visibleProperty());

        results.setId("saved-team-battles-list");
        VBox column = new VBox(14, header, results);
        column.setMaxWidth(900);
        column.setMinWidth(0);
        StackPane holder = new StackPane(column);
        holder.setAlignment(Pos.TOP_CENTER);
        holder.setPadding(new Insets(16, 22, 16, 22));
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setId("saved-team-battles-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        Button backButton = Theme.secondary("Back");
        backButton.setId("saved-team-battles-back");
        backButton.setOnAction(event -> back.run());
        HBox footer = new HBox(backButton);
        footer.setAlignment(Pos.CENTER_RIGHT);
        footer.setMaxWidth(900);
        StackPane footerHolder = new StackPane(footer);
        footerHolder.setPadding(new Insets(8, 22, 14, 22));
        root.setBottom(footerHolder);

        search.textProperty().addListener((obs, old, value) -> refresh(false));
        difficulty.valueProperty().addListener((obs, old, value) -> refresh(false));
        order.valueProperty().addListener((obs, old, value) -> refresh(false));
        setEntries(entries, error);
    }

    /** Refresh after a successful deletion; the active filters are retained. */
    public void setEntries(List<LoadResult> entries, String error) {
        this.entries = List.copyOf(entries);
        showError(error);
        refresh(true);
    }

    /** An operation can fail without discarding the screen or its filters. */
    public void showError(String error) {
        warning.setText(error == null ? "" : error);
        warning.setVisible(error != null && !error.isBlank());
    }

    private void refresh(boolean animate) {
        String query = search.getText() == null ? "" : search.getText().strip().toLowerCase(Locale.ROOT);
        String level = difficulty.getValue();
        boolean allLevels = level == null || ALL.equals(level);
        Comparator<LoadResult> chronological = Comparator.comparing(
                entry -> entry.save() == null ? java.time.Instant.MIN : entry.save().savedAt());
        if (!"Oldest first".equals(order.getValue())) chronological = chronological.reversed();
        List<LoadResult> filtered = entries.stream().filter(entry -> {
            if (entry.status() != Status.VALID || entry.save() == null) {
                // Unknown metadata cannot match a difficulty or player filter.
                return query.isEmpty() && allLevels;
            }
            TeamBattleSave save = entry.save();
            return (allLevels || save.difficulty().name().equalsIgnoreCase(level))
                    && (save.checkpoint().teamAName().toLowerCase(Locale.ROOT).contains(query)
                    || save.checkpoint().teamBName().toLowerCase(Locale.ROOT).contains(query)
                    || save.checkpoint().board().players().stream()
                            .anyMatch(player -> player.name().toLowerCase(Locale.ROOT).contains(query)));
        }).sorted(Comparator.comparing((LoadResult entry) -> entry.status() != Status.VALID
                || entry.save() == null).thenComparing(chronological).thenComparing(LoadResult::id)).toList();

        count.setText(filtered.size() + " of " + entries.size() + " saved team battles");
        results.getChildren().clear();
        if (filtered.isEmpty()) {
            Label empty = Theme.label(entries.isEmpty()
                    ? "No saved team battles yet."
                    : "No saved team battles match your search.", "pg-heading");
            empty.setId("saved-team-battles-empty");
            empty.setWrapText(true);
            VBox card = new VBox(6, empty);
            if (entries.isEmpty()) {
                Label details = Theme.label("Save an unfinished team match to continue it later.", "pg-body");
                details.setWrapText(true);
                card.getChildren().add(details);
            }
            card.getStyleClass().add("pg-card-soft");
            card.setPadding(new Insets(24));
            results.getChildren().add(card);
            return;
        }
        for (int i = 0; i < filtered.size(); i++) {
            LoadResult entry = filtered.get(i);
            VBox card = entry.status() == Status.VALID && entry.save() != null
                    ? validCard(entry) : damagedCard(entry);
            results.getChildren().add(card);
            if (animate && i < 6) animate(card, i);
        }
    }

    private VBox validCard(LoadResult entry) {
        TeamBattleSave save = entry.save();
        var checkpoint = save.checkpoint();
        var board = checkpoint.board();
        var rules = checkpoint.rules();
        PlayerEntry actor = board.players().get(board.activeIndex());
        PlayerEntry controlled = rules.controlledPlayer(actor, p -> finished(save, p)).orElse(actor);

        Label stage = Theme.chip("MATCH IN PROGRESS", "pg-chip-pink");
        Label title = Theme.label(checkpoint.teamAName() + "  vs  " + checkpoint.teamBName(), "pg-heading");
        title.setId("saved-match-" + entry.id());
        title.setWrapText(true);

        VBox first = teamCard(save, rules.getTeam(TeamId.A), actor);
        VBox second = teamCard(save, rules.getTeam(TeamId.B), actor);
        HBox teams = new HBox(12, first, second);
        teams.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(first, Priority.ALWAYS);
        HBox.setHgrow(second, Priority.ALWAYS);

        String next = actor.equals(controlled) ? actor.name() + "'s turn"
                : actor.name() + " is assisting " + controlled.name();
        Label turn = Theme.label(next, "pg-body");
        turn.setId("saved-team-turn-" + entry.id());
        turn.setWrapText(true);
        if (board.bonusRollPending()) turn.setText(next + "  •  Bonus roll pending");

        long seconds = board.elapsedMillis() / 1000;
        String duration = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
        Label meta = Theme.label("Saved " + date.format(save.savedAt())
                + "  •  " + save.difficulty().name()
                + "  •  " + duration
                + "  •  Turn timer: " + save.turnTimer().getLabel(), "pg-caption");
        meta.setWrapText(true);

        VBox card = card(entry.id(), stage, title, teams, turn, meta);
        // The two team panels stack on narrow windows rather than clipping names.
        card.widthProperty().addListener((obs, old, width) -> {
            boolean narrow = width.doubleValue() < 540;
            if (narrow && card.getChildren().contains(teams)) {
                teams.getChildren().clear();
                VBox stacked = new VBox(10, first, second);
                stacked.setId("saved-team-stacked-" + entry.id());
                card.getChildren().set(2, stacked);
            } else if (!narrow && !card.getChildren().contains(teams)) {
                VBox stacked = (VBox) card.getChildren().get(2);
                stacked.getChildren().clear();
                teams.getChildren().setAll(first, second);
                card.getChildren().set(2, teams);
            }
        });

        Button continueButton = Theme.primary("Continue Team Battle");
        continueButton.setId("resume-team-battle-" + entry.id());
        continueButton.setAccessibleText("Continue Team Battle, " + title.getText() + ", " + next);
        continueButton.setOnAction(event -> resume.accept(entry.id()));
        addActions(card, entry.id(), continueButton);
        return card;
    }

    private VBox teamCard(TeamBattleSave save, Team team, PlayerEntry actor) {
        Label name = Theme.label(team.name(), "pg-heading");
        name.setWrapText(true);
        FlowPane portraits = new FlowPane(6, 6);
        portraits.setAlignment(Pos.CENTER_LEFT);
        for (PlayerEntry player : team.members()) {
            HBox avatar = new HBox(3, AvatarImages.portrait(player.avatar(), 38,
                    PlayerPalette.hex(player.color())), PlayerSymbols.badge(player.color(), 18));
            avatar.setAlignment(Pos.CENTER_LEFT);
            avatar.setAccessibleText(player.name() + ", " + player.color().name());
            portraits.getChildren().add(avatar);
        }
        Label members = Theme.label(String.join(" & ", team.members().stream()
                .map(PlayerEntry::name).toList()), "pg-body");
        members.setWrapText(true);
        int home = team.members().stream().mapToInt(p -> finished(save, p)).sum();
        Label score = Theme.label(home + " / 8 home", "pg-caption");
        ProgressBar progress = new ProgressBar(home / 8.0);
        progress.setId("saved-team-progress-" + team.id() + "-" + save.id());
        progress.getStyleClass().add("pg-progress");
        progress.setAccessibleText(team.name() + ", " + score.getText());
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setPrefHeight(10);
        VBox panel = new VBox(7);
        if (team.members().contains(actor)) {
            panel.getChildren().add(Theme.chip("CURRENT TURN", "pg-chip-lilac"));
        } else {
            panel.getChildren().add(Theme.chip("OPPONENT", "pg-chip-cream"));
        }
        panel.getChildren().addAll(name, portraits, members, score, progress);
        panel.setId("saved-team-panel-" + team.id() + "-" + save.id());
        panel.getStyleClass().add("pg-card");
        panel.setPadding(new Insets(12));
        panel.setMinWidth(0);
        panel.setPrefWidth(360);
        panel.setMaxWidth(Double.MAX_VALUE);
        return panel;
    }

    private static int finished(TeamBattleSave save, PlayerEntry player) {
        return (int) save.checkpoint().board().pieces().get(player.color()).stream()
                .filter(piece -> piece.state() == Piece.State.FINISHED).count();
    }

    private VBox damagedCard(LoadResult entry) {
        boolean incompatible = entry.status() == Status.INCOMPATIBLE;
        Label status = Theme.chip(incompatible ? "UNSUPPORTED FORMAT" : "UNREADABLE SAVE", "pg-chip-cream");
        Label title = Theme.label("This team match cannot be continued", "pg-heading");
        title.setWrapText(true);
        String reason = entry.message();
        Label message = Theme.label(reason == null || reason.isBlank()
                ? "The saved data could not be opened." : reason, "pg-body");
        message.setWrapText(true);
        VBox card = card(entry.id(), status, title, message);
        addActions(card, entry.id(), null);
        return card;
    }

    private VBox card(UUID id, javafx.scene.Node... children) {
        VBox card = new VBox(8, children);
        card.setId("saved-team-battle-" + id);
        card.setMinWidth(0);
        card.setPadding(new Insets(16, 20, 16, 20));
        card.getStyleClass().add("pg-card-soft");
        return card;
    }

    private void addActions(VBox card, UUID id, Button continueButton) {
        Button remove = Theme.secondary("Delete Save");
        remove.setId("delete-team-battle-" + id);
        FlowPane actions = new FlowPane(10, 8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (continueButton != null) actions.getChildren().add(continueButton);
        actions.getChildren().add(remove);

        Label question = Theme.label("Delete this saved team battle? This cannot be undone.", "pg-body");
        question.setWrapText(true);
        Button confirm = Theme.primary("Confirm Delete");
        confirm.setId("confirm-delete-team-battle-" + id);
        Button cancel = Theme.secondary("Cancel");
        cancel.setId("cancel-delete-team-battle-" + id);
        FlowPane confirmationButtons = new FlowPane(10, 8, cancel, confirm);
        confirmationButtons.setAlignment(Pos.CENTER_RIGHT);
        VBox confirmation = new VBox(8, question, confirmationButtons);
        confirmation.setVisible(false);
        confirmation.managedProperty().bind(confirmation.visibleProperty());
        actions.managedProperty().bind(actions.visibleProperty());
        remove.setOnAction(event -> {
            actions.setVisible(false);
            confirmation.setVisible(true);
            cancel.requestFocus();
        });
        cancel.setOnAction(event -> {
            confirmation.setVisible(false);
            actions.setVisible(true);
            remove.requestFocus();
        });
        confirm.setOnAction(event -> {
            confirmation.setVisible(false);
            actions.setVisible(true);
            delete.accept(id);
        });
        card.getChildren().addAll(actions, confirmation);
    }

    private void animate(VBox card, int index) {
        FadeTransition fade = new FadeTransition(Motion.ms(220), card);
        fade.setFromValue(0);
        fade.setToValue(1);
        TranslateTransition slide = new TranslateTransition(Motion.ms(220), card);
        slide.setFromY(8);
        slide.setToY(0);
        ParallelTransition animation = new ParallelTransition(fade, slide);
        animation.setDelay(Motion.ms(index * 45));
        ReducedMotion.playDecorative(card, animation);
    }

    public Parent getRoot() {
        return root;
    }
}
