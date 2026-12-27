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
import Model.TournamentSave;
import Model.TournamentSaveRepository.LoadResult;
import Model.TournamentSaveRepository.Status;
import Model.TournamentSession.Phase;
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
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Resume browser for unfinished tournaments. This view never performs
 * disk I/O; callbacks allow the application to revalidate and load a slot
 * or delete it after the player's explicit confirmation.
 */
public final class SavedTournamentsView {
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

    public SavedTournamentsView(List<LoadResult> entries, String error,
            Runnable back, Consumer<UUID> resume, Consumer<UUID> delete) {
        this.resume = Objects.requireNonNull(resume);
        this.delete = Objects.requireNonNull(delete);
        Objects.requireNonNull(back);
        root.setId("saved-tournaments-screen");
        root.getStyleClass().addAll("menu-root", "pg-bg");

        Label title = Theme.label("Saved Tournaments", "pg-title");
        title.setWrapText(true);
        Label subtitle = Theme.label("Continue your championship from the last saved checkpoint.", "pg-body");
        subtitle.setWrapText(true);
        search.setId("saved-tournaments-search");
        search.setAccessibleText("Search saved tournaments by player");
        search.setPromptText("Search player...");
        search.getStyleClass().add("setup-name");
        search.setMinWidth(0);
        HBox.setHgrow(search, Priority.ALWAYS);

        difficulty.getItems().addAll(ALL, "Easy", "Medium", "Hard");
        difficulty.setValue(ALL);
        difficulty.setId("saved-tournaments-difficulty");
        difficulty.setAccessibleText("Filter saved tournaments by difficulty");
        difficulty.getStyleClass().add("setup-count");
        difficulty.setPrefWidth(155);
        order.getItems().addAll("Newest first", "Oldest first");
        order.setValue("Newest first");
        order.setId("saved-tournaments-order");
        order.setAccessibleText("Sort saved tournaments by date");
        order.getStyleClass().add("setup-count");
        order.setPrefWidth(140);
        Button clear = Theme.ghost("Clear");
        clear.setId("saved-tournaments-clear");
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
        count.setId("saved-tournaments-count");
        warning.setId("saved-tournaments-warning");
        warning.setWrapText(true);
        warning.managedProperty().bind(warning.visibleProperty());

        results.setId("saved-tournaments-list");
        VBox column = new VBox(14, header, results);
        column.setMaxWidth(900);
        column.setMinWidth(0);
        StackPane holder = new StackPane(column);
        holder.setAlignment(Pos.TOP_CENTER);
        holder.setPadding(new Insets(16, 22, 16, 22));
        ScrollPane scroll = new ScrollPane(holder);
        scroll.setId("saved-tournaments-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("pg-scroll");
        root.setCenter(scroll);

        Button backButton = Theme.secondary("Back");
        backButton.setId("saved-tournaments-back");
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
            TournamentSave save = entry.save();
            return (allLevels || save.checkpoint().difficulty().name().equalsIgnoreCase(level))
                    && save.checkpoint().players().stream()
                            .anyMatch(player -> player.name().toLowerCase(Locale.ROOT).contains(query));
        }).sorted(Comparator.comparing((LoadResult entry) -> entry.status() != Status.VALID
                || entry.save() == null).thenComparing(chronological).thenComparing(LoadResult::id)).toList();

        count.setText(filtered.size() + " of " + entries.size() + " saved tournaments");
        results.getChildren().clear();
        if (filtered.isEmpty()) {
            Label empty = Theme.label(entries.isEmpty()
                    ? "No saved tournaments yet."
                    : "No saved tournaments match your search.", "pg-heading");
            empty.setId("saved-tournaments-empty");
            empty.setWrapText(true);
            VBox card = new VBox(6, empty);
            if (entries.isEmpty()) {
                Label details = Theme.label("Save an unfinished championship to continue it later.", "pg-body");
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
        TournamentSave save = entry.save();
        var checkpoint = save.checkpoint();
        boolean active = checkpoint.phase() == Phase.PLAYING;
        Label stage = Theme.chip(active ? "ROUND IN PROGRESS" : "BETWEEN ROUNDS",
                active ? "pg-chip-pink" : "pg-chip-lilac");
        Label title = Theme.label((active ? "Round " : "Next round ")
                + save.nextRoundNumber() + " of " + checkpoint.totalRounds(), "pg-heading");
        title.setId("saved-round-" + entry.id());
        title.setWrapText(true);
        String names = String.join("  •  ", checkpoint.players().stream().map(PlayerEntry::name).toList());
        Label playerNames = Theme.label(names, "pg-body");
        playerNames.setWrapText(true);

        FlowPane portraits = new FlowPane(8, 8);
        portraits.setAlignment(Pos.CENTER_LEFT);
        for (PlayerEntry player : checkpoint.players()) {
            HBox avatar = new HBox(3, AvatarImages.portrait(player.avatar(), 38,
                    PlayerPalette.hex(player.color())), PlayerSymbols.badge(player.color(), 18));
            avatar.setAlignment(Pos.CENTER_LEFT);
            avatar.setAccessibleText(player.name() + ", " + player.color().name());
            portraits.getChildren().add(avatar);
        }

        Label meta = Theme.label("Saved " + date.format(save.savedAt())
                + "  •  " + checkpoint.difficulty().name()
                + "  •  Turn timer: " + save.turnTimer().getLabel(), "pg-caption");
        meta.setWrapText(true);
        int completed = checkpoint.rounds().size();
        Label progressText = Theme.label(completed + " of " + checkpoint.totalRounds()
                + " rounds completed", "pg-caption");
        progressText.setWrapText(true);
        ProgressBar progress = new ProgressBar((double) completed / checkpoint.totalRounds());
        progress.setId("saved-progress-" + entry.id());
        progress.setAccessibleText(progressText.getText());
        progress.getStyleClass().add("pg-progress");
        progress.setMaxWidth(Double.MAX_VALUE);
        progress.setPrefHeight(10);

        VBox card = card(entry.id(), stage, title, portraits, playerNames, meta, progressText, progress);
        Button continueButton = Theme.primary("Continue Tournament");
        continueButton.setId("resume-tournament-" + entry.id());
        continueButton.setAccessibleText("Continue tournament, round " + save.nextRoundNumber() + ", " + names);
        continueButton.setOnAction(event -> resume.accept(entry.id()));
        addActions(card, entry.id(), continueButton);
        return card;
    }

    private VBox damagedCard(LoadResult entry) {
        boolean incompatible = entry.status() == Status.INCOMPATIBLE;
        Label status = Theme.chip(incompatible ? "UNSUPPORTED FORMAT" : "UNREADABLE SAVE", "pg-chip-cream");
        Label title = Theme.label("This tournament cannot be continued", "pg-heading");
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
        card.setId("saved-tournament-" + id);
        card.setMinWidth(0);
        card.setPadding(new Insets(16, 20, 16, 20));
        card.getStyleClass().add("pg-card-soft");
        return card;
    }

    private void addActions(VBox card, UUID id, Button continueButton) {
        Button remove = Theme.secondary("Delete Save");
        remove.setId("delete-tournament-" + id);
        FlowPane actions = new FlowPane(10, 8);
        actions.setAlignment(Pos.CENTER_RIGHT);
        if (continueButton != null) actions.getChildren().add(continueButton);
        actions.getChildren().add(remove);

        Label question = Theme.label("Delete this saved tournament? This cannot be undone.", "pg-body");
        question.setWrapText(true);
        Button confirm = Theme.primary("Confirm Delete");
        confirm.setId("confirm-delete-tournament-" + id);
        Button cancel = Theme.secondary("Cancel");
        cancel.setId("cancel-delete-tournament-" + id);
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
