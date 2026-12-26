package View;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import Model.AchievementService.Achievement;
import Model.AchievementService.AchievementProgress;
import Model.AchievementService.PlayerAchievements;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.collections.FXCollections;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.StringConverter;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.layout.*;
import javafx.scene.shape.SVGPath;
/**
 * Animated trophy room and player progression.
 *
 * MVC Component: View
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public final class TrophyRoomView {
    private final StackPane root = new StackPane();
    private final Button back =
            new Button("Back to History");
    private final ComboBox<PlayerAchievements> selector =
            new ComboBox<>();
    private final VBox dashboard = new VBox(12);
    private final ScrollPane scroll =
            new ScrollPane(dashboard);
    private final Label name =
            label("", "tr-name");
    private final Label level =
            label("", "tr-level");
    private final Label xp =
            label("0 XP", "tr-xp");
    private final Label nextLevel =
            label("", "tr-hero-caption");
    private final ProgressBar xpBar =
            new ProgressBar(0);
    private final Label unlocked =
            label("0 / 9", "tr-metric-value");
    private final Label currentStreak =
            label("0", "tr-metric-value");
    private final Label bestStreak =
            label("0", "tr-metric-value");
    private final TilePane trophies =
            new TilePane(12, 12);
    private final Label message =
            label("", "tr-empty-text");
    private final VBox empty =
            new VBox(12, label("★", "tr-empty-icon"),
                    message);
    private Timeline progressAnimation;
    private FadeTransition fadeAnimation;

    private boolean updating;

    private List<PlayerAchievements> allProfiles = List.of();

    private PlayerAchievements displayedPlayer;
    private long searchRevision;

    private boolean filtering;

    private String filteredQuery;
    private final IntegerProperty keyboardIndex = new SimpleIntegerProperty(-1);
    private final Label searchFeedback = label("", "tr-detail");
    public TrophyRoomView() {
        root.setId("trophy-room-screen");
        root.getStyleClass().addAll(
                "menu-root", "history-root", "tr-root");
        root.setPadding(new Insets(20));
        for (String css : List.of(
                "game-history.css", "trophy-room.css")) {
            root.getStylesheets().add(
                    Objects.requireNonNull(
                            getClass().getResource(
                                    "/styles/" + css))
                            .toExternalForm());
        }
        back.setId("tr-back");
        back.getStyleClass().addAll(
                "menu-button",
                "secondary-button",
                "history-button");
        UiEffects.interactive(back);
        selector.setId("tr-player-selector");
        selector.getStyleClass().add("history-input");
        selector.setPromptText("Search or select a player");
        selector.setPrefWidth(190);
        selector.setMinWidth(100);
        configurePlayerSearch();
        VBox heading = new VBox(3,
                label(
                        "GIRAFFES LUDO / HALL OF ACHIEVEMENTS",
                        "hero-eyebrow"),
                label("Trophy Room",
                        "history-title"),
                label("Play. Progress. Celebrate.",
                        "history-muted"));
        heading.setMinWidth(0);
        HBox.setHgrow(heading, Priority.ALWAYS);
        searchFeedback.setId("tr-search-feedback");
        searchFeedback.setMaxWidth(220);
        searchFeedback.setMinWidth(0);
        VBox searchBox = new VBox(3, selector, searchFeedback);
        searchBox.setMinWidth(100);
        HBox header = new HBox(
                12, heading, searchBox, back);
        header.setAlignment(Pos.CENTER_LEFT);
        name.setId("tr-name");
        level.setId("tr-level");
        xp.setId("tr-xp");
        nextLevel.setId("tr-next-level");
        unlocked.setId("tr-unlocked");
        currentStreak.setId("tr-current-streak");
        bestStreak.setId("tr-best-streak");
        HBox metrics = new HBox(10,
                metric("ACHIEVEMENTS",
                        unlocked,
                        "Trophies unlocked",
                        "tr-pink"),
                metric("CURRENT STREAK",
                        currentStreak,
                        "Consecutive victories",
                        "tr-gold"),
                metric("BEST STREAK",
                        bestStreak,
                        "Personal record",
                        "tr-purple"));
        trophies.setId("tr-trophies");
        trophies.setPrefColumns(3);
        trophies.setPrefTileWidth(285);
        trophies.setAlignment(Pos.TOP_CENTER);
        trophies.setTileAlignment(Pos.CENTER);
        trophies.setMaxWidth(Double.MAX_VALUE);
        VBox collection = new VBox(8,
                label("Achievement Collection",
                        "history-section-title"),
                label(
                        "Complete challenges to unlock your trophies.",
                        "history-muted"),
                trophies);
        dashboard.getChildren().addAll(
                buildHero(), metrics, collection);
        dashboard.setPadding(
                new Insets(2, 5, 8, 2));
        scroll.setId("tr-scroll");
        scroll.getStyleClass().add("tr-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(
                ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(
                ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setMinHeight(0);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        empty.setId("tr-empty");
        empty.setAlignment(Pos.CENTER);
        message.setWrapText(true);
        VBox.setVgrow(empty, Priority.ALWAYS);
        VBox content = new VBox(
                12, header, scroll, empty);
        content.getStyleClass().addAll(
                "history-card", "tr-shell");
        content.setMaxSize(1170, 680);
        content.setMinSize(0, 0);
        root.getChildren().add(content);
        root.sceneProperty().addListener(
                (obs, old, scene) -> {
                    if (scene == null) {
                        // Invalidate pending callbacks when leaving this screen.
                        restorePlayerList();
                        selector.hide();
                        stopAnimations();
                    } else if (displayedPlayer != null) {
                        display(displayedPlayer);
                    }
                });
        setProfiles(List.of());
    }

    private VBox buildHero() {
        StackPane medal = new StackPane(
                symbol(Achievement.CHAMPION));
        medal.getStyleClass().add("tr-hero-medal");
        name.setMinWidth(0);
        VBox identity = new VBox(
                4, name, level);
        identity.setMinWidth(0);
        HBox.setHgrow(identity, Priority.ALWAYS);
        HBox top = new HBox(
                15, medal, identity, xp);
        top.setAlignment(Pos.CENTER_LEFT);
        xpBar.setId("tr-xp-bar");
        xpBar.getStyleClass().addAll(
                "tr-progress", "tr-xp-progress");
        xpBar.setMaxWidth(Double.MAX_VALUE);
        VBox hero = new VBox(
                10, top, xpBar, nextLevel);
        hero.getStyleClass().add("tr-hero");
        return hero;
    }

    private static VBox metric(
            String heading,
            Label value,
            String caption,
            String style) {
        VBox card = new VBox(
                4,
                label(heading, "tr-small"),
                value,
                label(caption, "tr-detail"));
        card.getStyleClass().addAll(
                "tr-metric", style);
        card.setMinWidth(0);
        card.setPrefWidth(200);
        card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS);
        return card;
    }
    /**
     * Search without changing the current dashboard until an explicit selection.
     * Developer: Yara Jaber - searchable player selector.
     */

    private void configurePlayerSearch() {
        selector.setEditable(true);
        selector.setVisibleRowCount(8);
        selector.setMaxWidth(220);
        selector.setPlaceholder(new Label("No matching players"));
        TextField editor = selector.getEditor();
        editor.setId("tr-player-search");
        editor.setPromptText("Search player...");
        selector.setConverter(new StringConverter<PlayerAchievements>() {
            @Override
            public String toString(PlayerAchievements player) {
                return player == null ? "" : player.name();
            }

            @Override
            public PlayerAchievements fromString(String text) {
                // Focus loss is not a selection. Enter is handled explicitly below.
                return displayedPlayer;
            }
        });

        // Highlight a keyboard candidate without committing it to the dashboard.
        selector.setCellFactory(list -> new ListCell<PlayerAchievements>() {
            {
                styleProperty().bind(Bindings.createStringBinding(
                        () -> !isEmpty() && getIndex() == keyboardIndex.get()
                                ? "-fx-background-color: #F5DCEB; -fx-text-fill: #592A42;"
                                : "",
                        emptyProperty(), indexProperty(), keyboardIndex));
            }

            @Override
            protected void updateItem(PlayerAchievements item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.name());
                setTooltip(empty || item == null ? null : new Tooltip(item.name()));
            }
        });

        selector.valueProperty().addListener((obs, old, current) -> {
            if (updating || current == null || !allProfiles.contains(current)) {
                return;
            }
            boolean changed = !Objects.equals(displayedPlayer, current);
            displayedPlayer = current;
            filtering = false;
            keyboardIndex.set(-1);
            long revision = ++searchRevision;
            if (changed) {
                display(current);
            }
            // Let JavaFX finish processing the popup selection first.
            Platform.runLater(() -> {
                if (revision == searchRevision && !updating) {
                    restorePlayerList();
                }
            });
        });

        editor.textProperty().addListener((obs, old, text) -> {
            if (updating) {
                return;
            }
            String committed = displayedPlayer == null ? "" : displayedPlayer.name();
            // Ignore editor changes caused by committing a selection, but never
            // ignore a return to that name while a search is already active.
            if (!filtering && Objects.equals(committed, text)) {
                return;
            }
            filtering = true; // Also covers a search queued but not yet applied.
            keyboardIndex.set(-1);
            long revision = ++searchRevision;
            Platform.runLater(() -> {
                if (revision == searchRevision && !updating
                        && filtering && Objects.equals(editor.getText(), text)) {
                    filterPlayers(text);
                }
            });
        });

        selector.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            KeyCode key = event.getCode();
            if (key == KeyCode.ESCAPE && (filtering || selector.isShowing())) {
                restorePlayerList();
                selector.hide();
                event.consume();
                return;
            }
            if (!filtering) {
                return; // Keep the normal ComboBox keyboard behavior outside search.
            }
            if (key == KeyCode.DOWN || key == KeyCode.UP || key == KeyCode.ENTER) {
                String query = editor.getText();
                if (!Objects.equals(filteredQuery, query)) {
                    ++searchRevision; // Cancel any queued filtering for this text.
                    filterPlayers(query);
                }
                List<PlayerAchievements> matches = selector.getItems();
                if (key == KeyCode.ENTER) {
                    PlayerAchievements match = null;
                    int index = keyboardIndex.get();
                    if (index >= 0 && index < matches.size()) {
                        match = matches.get(index);
                    } else {
                        match = findExactPlayer(query);
                        if (match == null && matches.size() == 1) {
                            match = matches.get(0);
                        }
                    }
                    if (match != null) {
                        choosePlayer(match);
                        selector.hide();
                    } else if (canShowPopup()) {
                        selector.show();
                    }
                } else if (!matches.isEmpty()) {
                    int index = keyboardIndex.get();
                    if (index < 0) {
                        index = key == KeyCode.DOWN ? 0 : matches.size() - 1;
                    } else {
                        index = Math.max(0, Math.min(matches.size() - 1,
                                index + (key == KeyCode.DOWN ? 1 : -1)));
                    }
                    keyboardIndex.set(index);
                    updateSearchFeedback(matches.size());
                    if (canShowPopup()) {
                        selector.show();
                        // Standard JavaFX skin API: keep the highlighted item visible.
                        if (selector.getSkin() instanceof ComboBoxListViewSkin<?> skin
                                && skin.getPopupContent() instanceof ListView<?> list) {
                            list.scrollTo(index);
                        }
                    }
                }
                event.consume();
            }
        });

        selector.setOnHidden(event -> {
            if (!updating && filtering) {
                scheduleSearchCancellation();
            }
        });
        selector.focusedProperty().addListener((obs, old, focused) -> {
            if (!focused) {
                scheduleFocusCheck();
            }
        });
        editor.focusedProperty().addListener((obs, old, focused) -> {
            if (!focused) {
                scheduleFocusCheck();
            }
        });
    }


    private void scheduleSearchCancellation() {
        long revision = searchRevision;
        Platform.runLater(() -> {
            if (revision == searchRevision && !updating && filtering
                    && !selector.isShowing()) {
                restorePlayerList();
            }
        });
    }


    private void scheduleFocusCheck() {
        long revision = searchRevision;
        Platform.runLater(() -> {
            if (revision == searchRevision && !updating && filtering
                    && !selector.isShowing() && !selector.isFocused()
                    && !selector.getEditor().isFocused()) {
                restorePlayerList();
            }
        });
    }


    private boolean canShowPopup() {
        return selector.getScene() != null
                && selector.getScene().getWindow() != null
                && selector.getScene().getWindow().isShowing();
    }


    private static String normalizeName(String text) {
        return text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
    }


    private PlayerAchievements findExactPlayer(String text) {
        String query = normalizeName(text);
        if (query.isEmpty()) {
            return null;
        }
        for (PlayerAchievements profile : allProfiles) {
            if (normalizeName(profile.name()).equals(query)) {
                return profile;
            }
        }
        return null;
    }


    private List<PlayerAchievements> matchingPlayers(String text) {
        String query = normalizeName(text);
        return allProfiles.stream()
                .filter(profile -> normalizeName(profile.name()).contains(query))
                .sorted(Comparator
                        .comparingInt((PlayerAchievements p) ->
                                normalizeName(p.name()).equals(query) ? 0
                                : normalizeName(p.name()).startsWith(query) ? 1 : 2)
                        .thenComparing(p -> normalizeName(p.name()))
                        .thenComparing(PlayerAchievements::name))
                .toList();
    }


    private void filterPlayers(String text) {
        if (allProfiles.isEmpty()) {
            return;
        }
        TextField editor = selector.getEditor();
        int anchor = editor.getAnchor();
        int caret = editor.getCaretPosition();
        String query = text == null ? "" : text;
        List<PlayerAchievements> matches = matchingPlayers(query);
        updating = true;
        filtering = true;
        filteredQuery = query;
        try {
            keyboardIndex.set(-1);
            // Do not leave a selected value outside the filtered items. The
            // previously displayed player is kept separately in displayedPlayer.
            selector.getSelectionModel().clearSelection();
            selector.setValue(null);
            selector.getItems().setAll(matches);
            selector.getSelectionModel().clearSelection();
            selector.setValue(null);
            editor.setText(query);
            editor.selectRange(Math.max(0, Math.min(anchor, query.length())),
                    Math.max(0, Math.min(caret, query.length())));
            updateSearchFeedback(matches.size());
            if ((selector.isFocused() || editor.isFocused()) && canShowPopup()) {
                selector.show();
            }
        } finally {
            updating = false;
        }
    }


    private void updateSearchFeedback(int count) {
        String text = count + " of " + allProfiles.size() + " players";
        int index = keyboardIndex.get();
        if (filtering && count == 0) {
            text = "No matching players";
        } else if (filtering && index >= 0 && index < selector.getItems().size()) {
            text += " · " + selector.getItems().get(index).name();
        }
        searchFeedback.setText(text);
        searchFeedback.setTooltip(new Tooltip(text));
    }


    private void restorePlayerList() {
        if (updating) {
            return;
        }
        ++searchRevision;
        updating = true;
        try {
            filtering = false;
            filteredQuery = null;
            keyboardIndex.set(-1);
            if (!selector.getItems().equals(allProfiles)) {
                selector.getItems().setAll(allProfiles);
            }
            selector.setValue(displayedPlayer);
            selector.getEditor().setText(displayedPlayer == null ? "" : displayedPlayer.name());
            updateSearchFeedback(allProfiles.size());
        } finally {
            updating = false;
        }
    }


    private void choosePlayer(PlayerAchievements profile) {
        boolean changed = !Objects.equals(displayedPlayer, profile);
        displayedPlayer = profile;
        restorePlayerList();
        if (changed) {
            display(profile);
        }
    }


    public void setProfiles(List<PlayerAchievements> profiles) {
        Objects.requireNonNull(profiles);
        String previousName = displayedPlayer == null ? null : displayedPlayer.name();
        ++searchRevision;
        allProfiles = List.copyOf(profiles);
        updating = true;
        try {
            filtering = false;
            filteredQuery = null;
            keyboardIndex.set(-1);
            selector.hide();
            selector.setItems(FXCollections.observableArrayList(allProfiles));
            selector.getSelectionModel().clearSelection();
            displayedPlayer = findExactPlayer(previousName);
            if (displayedPlayer == null && !allProfiles.isEmpty()) {
                displayedPlayer = allProfiles.get(0);
            }
            selector.setValue(displayedPlayer);
            selector.getEditor().setText(displayedPlayer == null ? "" : displayedPlayer.name());
            selector.setDisable(allProfiles.isEmpty());
            updateSearchFeedback(allProfiles.size());
        } finally {
            updating = false;
        }
        message.setText("Complete a game to start collecting trophies.");
        display(displayedPlayer);
    }


    public void selectPlayer(String playerName) {
        PlayerAchievements profile = findExactPlayer(playerName);
        if (profile != null) {
            choosePlayer(profile);
            selector.hide();
        }
    }


    public void showError(String error) {
        setProfiles(List.of());
        message.setText(error);
    }

    private void display(PlayerAchievements player) {
        stopAnimations();
        trophies.getChildren().clear();
        boolean present = player != null;
        scroll.setVisible(present);
        scroll.setManaged(present);
        empty.setVisible(!present);
        empty.setManaged(!present);
        if (!present) {
            xpBar.setProgress(0);
            return;
        }
        name.setText(player.name());
        name.setTooltip(
                new Tooltip(player.name()));
        level.setText(
                "Level " + player.level()
                + " · " + player.levelTitle());
        xp.setText(player.totalXp() + " XP");
        nextLevel.setText(
                player.xpToNextLevel()
                + " XP until Level "
                + (player.level() + 1));
        unlocked.setText(
                player.unlockedCount()
                + " / "
                + player.achievements().size());
        currentStreak.setText(
                Integer.toString(
                        player.currentWinStreak()));
        bestStreak.setText(
                Integer.toString(
                        player.longestWinStreak()));
        boolean animate = root.getScene() != null
                && !ReducedMotion.isEnabled(root);
        List<KeyValue> targets =
                new ArrayList<>();
        xpBar.setProgress(
                animate ? 0 : player.levelProgress());
        targets.add(new KeyValue(
                xpBar.progressProperty(),
                player.levelProgress()));
        for (AchievementProgress achievement
                : player.achievements()) {
            trophies.getChildren().add(
                    trophyCard(
                            achievement, targets, animate));
        }
        scroll.setVvalue(0);
        if (animate) {
            progressAnimation = new Timeline(
                    new KeyFrame(
                            Motion.ms(650),
                            targets.toArray(KeyValue[]::new)));
            progressAnimation.play();
            dashboard.setOpacity(0.55);
            fadeAnimation = new FadeTransition(
                    Motion.ms(350), dashboard);
            fadeAnimation.setToValue(1);
            fadeAnimation.play();
        }
    }

    private VBox trophyCard(
            AchievementProgress progress,
            List<KeyValue> targets,
            boolean animate) {
        Achievement achievement =
                progress.achievement();
        String key = achievement.name()
                .toLowerCase(Locale.ROOT)
                .replace('_', '-');
        StackPane medal = new StackPane(
                symbol(achievement));
        medal.getStyleClass().add("tr-medal");
        Label title = label(
                achievement.getTitle(),
                "tr-trophy-title");
        Label description = label(
                achievement.getDescription(),
                "tr-detail");
        description.setWrapText(true);
        Label status = label(
                progress.unlocked()
                        ? "UNLOCKED"
                        : "LOCKED",
                "tr-status");
        status.setId("tr-status-" + key);
        Label count = label(
                progress.current()
                + " / "
                + achievement.getTarget(),
                "tr-detail");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox footer = new HBox(
                6, status, spacer, count);
        footer.setAlignment(Pos.CENTER_LEFT);
        ProgressBar bar = new ProgressBar(
                animate ? 0 : progress.progress());
        bar.setId("tr-progress-" + key);
        bar.getStyleClass().add("tr-progress");
        bar.setMaxWidth(Double.MAX_VALUE);
        targets.add(new KeyValue(
                bar.progressProperty(),
                progress.progress()));
        VBox card = new VBox(
                7, medal, title,
                description, bar, footer);
        card.setId("tr-card-" + key);
        card.getStyleClass().addAll(
                "tr-trophy",
                progress.unlocked()
                        ? "tr-unlocked"
                        : "tr-locked");
        card.setAlignment(Pos.CENTER);
        card.setPrefWidth(285);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setAccessibleText(
                achievement.getTitle()
                + ", "
                + status.getText()
                + ", "
                + count.getText());
        return card;
    }
    /**
     * Vector icons avoid relying on platform emoji fonts.
     */

    private static SVGPath symbol(Achievement achievement) {
        String path = switch (achievement) {
            case FIRST_VICTORY ->
                "M7 3 H17 V10 A5 5 0 0 1 7 10 Z "
                + "M7 5 H3 V8 Q3 12 8 12 "
                + "M17 5 H21 V8 Q21 12 16 12 "
                + "M12 15 V20 M7 21 H17";
            case RISING_STAR ->
                "M12 2 L15 9 L23 9 L17 14 "
                + "L19 22 L12 17 L5 22 L7 14 "
                + "L1 9 L9 9 Z";
            case HARD_MODE_HERO ->
                "M12 2 L21 6 V12 Q21 19 12 23 "
                + "Q3 19 3 12 V6 Z "
                + "M7 12 L10 15 L17 8";
            case CHAMPION ->
                "M3 6 L8 11 L12 3 L16 11 "
                + "L21 6 L19 19 H5 Z M5 22 H19";
            case LUDO_LEGEND ->
                "M2 8 L7 2 H17 L22 8 L12 22 Z "
                + "M2 8 H22 M7 2 L12 22 "
                + "M17 2 L12 22";
            case HAT_TRICK ->
                "M12 2 Q20 9 20 15 "
                + "A8 8 0 0 1 4 15 "
                + "Q4 10 9 6 L9 12 Z "
                + "M12 14 Q17 18 12 22 "
                + "Q7 18 12 14";
            case PERFECT_PLAYER ->
                "M12 2 A10 10 0 1 1 11.99 2 "
                + "M12 7 A5 5 0 1 1 11.99 7 "
                + "M12 10 A2 2 0 1 1 11.99 10";
            case ALL_ROUNDER ->
                "M5 2 L10 10 M19 2 L14 10 "
                + "M8 2 H16 "
                + "M12 10 A6 6 0 1 1 11.99 10 "
                + "M10 16 L12 14 L14 16";
            case GRAND_MASTER ->
                "M12 2 A8 8 0 1 1 11.99 2 "
                + "M7 16 L5 23 L12 20 L19 23 L17 16 "
                + "M8 10 L11 13 L16 7";
        };
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("tr-symbol");
        return icon;
    }

    private void stopAnimations() {
        if (progressAnimation != null) {
            progressAnimation.stop();
            progressAnimation = null;
        }
        if (fadeAnimation != null) {
            fadeAnimation.stop();
            fadeAnimation = null;
        }
        dashboard.setOpacity(1);
    }
    private static Label label(
            String text, String css) {
        Label label = new Label(text);
        label.getStyleClass().add(css);
        return label;
    }

    public Parent getRoot() {
        return root;
    }

    public Button getBackButton() {
        return back;
    }

    public ComboBox<PlayerAchievements>
            getPlayerSelector() {
        return selector;
    }
}
