package View;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import Model.GameDifficulty;
import Model.PlayerProfileService.PersonalMatch;
import Model.PlayerProfileService.PlayerProfile;
import Model.PlayerStatisticsService.PlayerStats;
import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.control.skin.ComboBoxListViewSkin;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.StringConverter;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.shape.StrokeLineCap;

/** Animated personal performance dashboard. Iteration 3 bonus. Developer: Yara Jaber. */
public final class PlayerStatisticsView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm", Locale.ROOT);
    private final StackPane root = new StackPane();
    private final Button back = new Button("Back to Leaderboard");
    private final ComboBox<PlayerProfile> selector = new ComboBox<>();
    private final Button achievements = new Button("Trophy Room");
    private final Label message = label("Complete a game to unlock your personal statistics.", "ps-empty-text");
    private final VBox empty = new VBox(10, label("★", "history-empty-icon"), message);
    private final VBox dashboard = new VBox(10);
    private final ScrollPane scroll = new ScrollPane(dashboard);
    private final Label avatar = label("?", "ps-avatar");
    private final Label name = label("", "ps-name");
    private final Label rank = label("", "ps-rank");
    private final Label games = value("ps-games");
    private final Label wins = value("ps-wins");
    private final Label rate = value("ps-rate");
    private final Label average = value("ps-average");
    private final Label podiums = value("ps-podiums");
    private final Label ringRate = label("0.0%", "ps-ring-value");
    private final Label winLegend = label("0 wins", "ps-detail");
    private final Label lossLegend = label("0 losses", "ps-detail");
    private final Arc ring = new Arc(0, 0, 48, 48, 90, 0);
    private final Map<GameDifficulty, ProgressBar> bars = new EnumMap<>(GameDifficulty.class);
    private final Map<GameDifficulty, Label> levelValues = new EnumMap<>(GameDifficulty.class);
    private final TableView<PersonalMatch> table = new TableView<>();
    private Timeline chartAnimation;
    private FadeTransition entryAnimation;
    private boolean updating;

    private List<PlayerProfile> allProfiles = List.of();

    private PlayerProfile displayedPlayer;
    private long searchRevision;

    private boolean filtering;

    private String filteredQuery;
    private final IntegerProperty keyboardIndex = new SimpleIntegerProperty(-1);
    private final Label searchFeedback = label("", "ps-detail");


    public PlayerStatisticsView() {
        root.setId("player-statistics-screen");
        root.getStyleClass().addAll("menu-root", "history-root", "ps-root");
        root.setPadding(new Insets(20));
        for (String css : List.of("game-history.css", "player-statistics.css")) {
            root.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/styles/" + css)).toExternalForm());
        }
        back.setId("ps-back");
        back.getStyleClass().addAll("menu-button", "secondary-button", "history-button");
        UiEffects.interactive(back);
        selector.setId("ps-player-selector");
        selector.getStyleClass().add("history-input");
        selector.setPromptText("Search or select a player");
        selector.setPrefWidth(185);
        selector.setMaxWidth(220);
        selector.setMinWidth(100);
        configurePlayerSearch();
        achievements.setId("ps-achievements");
        achievements.getStyleClass().addAll("menu-button", "secondary-button", "history-button");
        achievements.setDisable(true);
        UiEffects.interactive(achievements);
        VBox heading = new VBox(2, label("GIRAFFES LUDO / YOUR JOURNEY", "hero-eyebrow"),
                label("Player Statistics", "history-title"));
        heading.setMinWidth(0);
        HBox.setHgrow(heading, Priority.ALWAYS);
        searchFeedback.setId("ps-search-feedback");
        searchFeedback.setMaxWidth(220);
        searchFeedback.setMinWidth(0);
        VBox searchBox = new VBox(3, selector, searchFeedback);
        searchBox.setMinWidth(100);
        HBox header = new HBox(12, heading, searchBox, achievements, back);
        header.setAlignment(Pos.CENTER_LEFT);

        avatar.setId("ps-avatar");
        name.setId("ps-name");
        name.setMinWidth(0);
        rank.setId("ps-rank");
        VBox identity = new VBox(3, name, label("Every match is a chance to grow.", "ps-hero-caption"));
        identity.setMinWidth(0);
        HBox.setHgrow(identity, Priority.ALWAYS);
        HBox hero = new HBox(14, avatar, identity, rank);
        hero.getStyleClass().add("ps-hero");
        hero.setAlignment(Pos.CENTER_LEFT);

        HBox metrics = new HBox(8,
                metric("GAMES", games, "Matches played", "ps-pink"),
                metric("VICTORIES", wins, "First places", "ps-gold"),
                metric("WIN RATE", rate, "Wins / games", "ps-green"),
                metric("AVG. PLACE", average, "Lower is better", "ps-purple"),
                metric("PODIUMS", podiums, "Top 3 finishes", "ps-peach"));
        HBox charts = new HBox(10, winChart(), difficultyChart());
        configureTable();
        VBox recent = new VBox(5, label("Recent Matches · Latest 5", "history-section-title"), table);
        recent.getStyleClass().add("ps-recent");
        dashboard.getChildren().addAll(hero, metrics, charts, recent);
        dashboard.setMinWidth(650);
        dashboard.setPadding(new Insets(1, 3, 4, 1));
        scroll.setId("ps-scroll");
        scroll.getStyleClass().add("ps-scroll");
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setMinHeight(0);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        empty.setId("ps-empty");
        empty.setAlignment(Pos.CENTER);
        message.setWrapText(true);
        VBox.setVgrow(empty, Priority.ALWAYS);
        VBox content = new VBox(10, header, scroll, empty);
        content.getStyleClass().addAll("history-card", "ps-shell");
        content.setMaxSize(1170, 680);
        content.setMinSize(0, 0);
        root.getChildren().add(content);
        root.sceneProperty().addListener((obs, old, scene) -> {
            if (scene == null) {
                restorePlayerList();
                selector.hide();
                stopAnimations();
            } else if (displayedPlayer != null) {
                display(displayedPlayer);
            }
        });
        setProfiles(List.of());
    }

    private VBox winChart() {
        Circle track = new Circle(48, Color.TRANSPARENT);
        track.setStroke(Color.web("#EEDCE8"));
        track.setStrokeWidth(13);
        ring.setType(ArcType.OPEN);
        ring.setFill(Color.TRANSPARENT);
        ring.setStroke(Color.web("#65AD8D"));
        ring.setStrokeWidth(13);
        ring.setStrokeLineCap(StrokeLineCap.ROUND);
        // Fixed coordinate space keeps the ring centred as its angle changes.
        Pane ringCanvas = new Pane(track, ring);
        ringCanvas.setMinSize(116, 116);
        ringCanvas.setPrefSize(116, 116);
        ringCanvas.setMaxSize(116, 116);
        track.setCenterX(58); track.setCenterY(58);
        ring.setCenterX(58); ring.setCenterY(58);
        ringRate.setId("ps-ring-rate");
        VBox center = new VBox(0, ringRate, label("WIN RATE", "ps-small"));
        center.setAlignment(Pos.CENTER);
        StackPane dial = new StackPane(ringCanvas, center);
        dial.setMinSize(116, 116);
        dial.setPrefSize(116, 116);
        dial.setMaxSize(116, 116);
        ring.lengthProperty().addListener((obs, old, value) -> ring.setVisible(value.doubleValue() != 0));
        ring.setVisible(false);
        HBox legend = new HBox(12, legend("ps-dot-win", winLegend), legend("ps-dot-loss", lossLegend));
        legend.setAlignment(Pos.CENTER);
        VBox box = new VBox(3, label("Win / Loss Ratio", "history-section-title"), dial, legend);
        box.setAlignment(Pos.CENTER);
        styleChart(box);
        return box;
    }

    private VBox difficultyChart() {
        VBox box = new VBox(7, label("Performance by Difficulty", "history-section-title"),
                label("Wins out of completed matches", "ps-detail"));
        for (GameDifficulty level : GameDifficulty.values()) {
            String key = level.name().toLowerCase(Locale.ROOT);
            Label caption = label("0 / 0", "ps-detail");
            caption.setId("ps-" + key + "-value");
            Region space = new Region(); HBox.setHgrow(space, Priority.ALWAYS);
            HBox line = new HBox(5, label(title(level), "ps-level"), space, caption);
            ProgressBar progress = new ProgressBar(0);
            progress.setId("ps-" + key + "-bar");
            progress.getStyleClass().addAll("ps-progress", "ps-progress-" + key);
            progress.setMaxWidth(Double.MAX_VALUE);
            bars.put(level, progress);
            levelValues.put(level, caption);
            box.getChildren().add(new VBox(3, line, progress));
        }
        styleChart(box);
        return box;
    }

    private static void styleChart(VBox box) {
        box.getStyleClass().add("ps-chart");
        box.setMinWidth(0); box.setPrefWidth(450); box.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(box, Priority.ALWAYS);
    }

    private static HBox legend(String css, Label text) {
        Region dot = new Region(); dot.getStyleClass().addAll("ps-dot", css);
        HBox result = new HBox(5, dot, text); result.setAlignment(Pos.CENTER_LEFT); return result;
    }

    private void configureTable() {
        table.setId("ps-recent-table");
        table.getStyleClass().add("history-table");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setFixedCellSize(32);
        table.setMinHeight(104); table.setPrefHeight(140);
        table.setPlaceholder(label("No recent matches", "history-muted"));
        table.getColumns().add(column("Game #", 55, PersonalMatch::gameId));
        table.getColumns().add(column("Difficulty", 70, m -> title(m.difficulty())));
        table.getColumns().add(column("Completed at", 135, m -> DATE.format(m.completedAt())));
        TableColumn<PersonalMatch, String> place = column("Finish", 82, m -> ordinal(m.position()) + " / " + m.playerCount());
        place.setCellFactory(c -> new TableCell<>() {
            @Override protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty); setText(null); setGraphic(null);
                if (!empty && item != null) {
                    Label pill = label(item, "history-pill");
                    pill.getStyleClass().add("history-rank-" + item.charAt(0));
                    setGraphic(pill);
                }
            }
        });
        table.getColumns().add(place);
        table.getColumns().add(column("Duration", 85, m -> duration(m.duration())));
    }

    private static <T> TableColumn<PersonalMatch, T> column(String name, double width, Function<PersonalMatch,T> getter) {
        TableColumn<PersonalMatch,T> col = new TableColumn<>(name);
        col.setMinWidth(width); col.setPrefWidth(width + 30); col.setSortable(false); col.setReorderable(false);
        col.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(getter.apply(c.getValue())));
        return col;
    }

    private void configurePlayerSearch() {
        selector.setEditable(true);
        selector.setVisibleRowCount(8);
        selector.setMaxWidth(220);
        selector.setPlaceholder(new Label("No matching players"));
        TextField editor = selector.getEditor();
        editor.setId("ps-player-search");
        editor.setPromptText("Search player...");
        selector.setConverter(new StringConverter<PlayerProfile>() {
            @Override
            public String toString(PlayerProfile player) {
                return player == null ? "" : player.stats().name();
            }

            @Override
            public PlayerProfile fromString(String text) {
                // Focus loss is not a selection. Enter is handled explicitly below.
                return displayedPlayer;
            }
        });

        // Highlight a keyboard candidate without committing it to the dashboard.
        selector.setCellFactory(list -> new ListCell<PlayerProfile>() {
            {
                styleProperty().bind(Bindings.createStringBinding(
                        () -> !isEmpty() && getIndex() == keyboardIndex.get()
                                ? "-fx-background-color: #F5DCEB; -fx-text-fill: #592A42;"
                                : "",
                        emptyProperty(), indexProperty(), keyboardIndex));
            }

            @Override
            protected void updateItem(PlayerProfile item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : item.stats().name());
                setTooltip(empty || item == null ? null : new Tooltip(item.stats().name()));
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
            String committed = displayedPlayer == null ? "" : displayedPlayer.stats().name();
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
                List<PlayerProfile> matches = selector.getItems();
                if (key == KeyCode.ENTER) {
                    PlayerProfile match = null;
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


    private PlayerProfile findExactPlayer(String text) {
        String query = normalizeName(text);
        if (query.isEmpty()) {
            return null;
        }
        for (PlayerProfile profile : allProfiles) {
            if (normalizeName(profile.stats().name()).equals(query)) {
                return profile;
            }
        }
        return null;
    }


    private List<PlayerProfile> matchingPlayers(String text) {
        String query = normalizeName(text);
        return allProfiles.stream()
                .filter(profile -> normalizeName(profile.stats().name()).contains(query))
                .sorted(Comparator
                        .comparingInt((PlayerProfile p) ->
                                normalizeName(p.stats().name()).equals(query) ? 0
                                : normalizeName(p.stats().name()).startsWith(query) ? 1 : 2)
                        .thenComparing(p -> normalizeName(p.stats().name()))
                        .thenComparing(p -> p.stats().name()))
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
        List<PlayerProfile> matches = matchingPlayers(query);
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
            text += " · " + selector.getItems().get(index).stats().name();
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
            selector.getEditor().setText(displayedPlayer == null ? "" : displayedPlayer.stats().name());
            updateSearchFeedback(allProfiles.size());
        } finally {
            updating = false;
        }
    }


    private void choosePlayer(PlayerProfile profile) {
        boolean changed = !Objects.equals(displayedPlayer, profile);
        displayedPlayer = profile;
        restorePlayerList();
        if (changed) {
            display(profile);
        }
    }


    public void setProfiles(List<PlayerProfile> profiles) {
        Objects.requireNonNull(profiles);
        String previousName = displayedPlayer == null ? null : displayedPlayer.stats().name();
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
            selector.getEditor().setText(displayedPlayer == null ? "" : displayedPlayer.stats().name());
            selector.setDisable(allProfiles.isEmpty());
            updateSearchFeedback(allProfiles.size());
        } finally {
            updating = false;
        }
        message.setText("Complete a game to unlock your personal statistics.");
        display(displayedPlayer);
    }


    public void selectPlayer(String playerName) {
        PlayerProfile profile = findExactPlayer(playerName);
        if (profile != null) {
            choosePlayer(profile);
            selector.hide();
        }
    }


    public void showError(String error) {
        setProfiles(List.of());
        message.setText(error);
    }

    private void display(PlayerProfile profile) {
        stopAnimations();
        boolean present = profile != null;
        achievements.setDisable(!present);
        scroll.setVisible(present); scroll.setManaged(present);
        empty.setVisible(!present); empty.setManaged(!present);
        if (!present) {
            table.getItems().clear();
            ring.setLength(0);
            bars.values().forEach(b -> b.setProgress(0));
            return;
        }
        PlayerStats p = profile.stats();
        String playerName = p.name();
        avatar.setText(playerName.isEmpty() ? "?" : playerName.substring(0, playerName.offsetByCodePoints(0, 1)).toUpperCase(Locale.ROOT));
        name.setText(playerName); name.setTooltip(new Tooltip(playerName));
        rank.setText("RANK #" + profile.rank());
        games.setText(Integer.toString(p.gamesPlayed())); wins.setText(Integer.toString(p.wins()));
        rate.setText(percent(p.winRate())); ringRate.setText(percent(p.winRate()));
        average.setText(p.gamesPlayed() == 0 ? "—" : String.format(Locale.ROOT, "%.2f", p.averagePosition()));
        podiums.setText(Integer.toString(p.podiumFinishes()));
        winLegend.setText(p.wins() + (p.wins() == 1 ? " win" : " wins"));
        lossLegend.setText(p.losses() + (p.losses() == 1 ? " loss" : " losses"));
        table.getItems().setAll(profile.recentMatches());
        table.setPrefHeight(38 + 32 * Math.max(2, profile.recentMatches().size()));
        scroll.setVvalue(0);
        List<KeyValue> targets = new java.util.ArrayList<>();
        double winFraction = p.winRate() / 100.0;
        ring.setLength(0);
        targets.add(new KeyValue(ring.lengthProperty(), -360 * winFraction));
        for (GameDifficulty level : GameDifficulty.values()) {
            int played = p.gamesAt(level), won = p.winsAt(level);
            levelValues.get(level).setText(won + " / " + played + (played == 0 ? " · Not played" : ""));
            ProgressBar bar = bars.get(level); bar.setProgress(0);
            targets.add(new KeyValue(bar.progressProperty(), played == 0 ? 0.0 : (double) won / played));
        }
        if (root.getScene() != null) {
            chartAnimation = new Timeline(new KeyFrame(Motion.ms(550), targets.toArray(KeyValue[]::new)));
            chartAnimation.play(); animateDashboard();
        } else {
            ring.setLength(-360 * winFraction);
            for (GameDifficulty level : GameDifficulty.values()) {
                int played = p.gamesAt(level);
                bars.get(level).setProgress(played == 0 ? 0.0 : (double)p.winsAt(level) / played);
            }
        }
    }

    private void animateDashboard() {
        if (entryAnimation != null) entryAnimation.stop();
        dashboard.setOpacity(0.65);
        entryAnimation = new FadeTransition(Motion.ms(280), dashboard);
        entryAnimation.setToValue(1); entryAnimation.play();
    }
    private void stopAnimations() {
        if (chartAnimation != null) { chartAnimation.stop(); chartAnimation = null; }
        if (entryAnimation != null) { entryAnimation.stop(); entryAnimation = null; }
        dashboard.setOpacity(1);
    }
    private static VBox metric(String title, Label value, String caption, String css) {
        VBox card = new VBox(3, label(title, "ps-small"), value, label(caption, "ps-detail"));
        card.getStyleClass().addAll("ps-metric", css);
        card.setMinWidth(0); card.setPrefWidth(180); card.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(card, Priority.ALWAYS); return card;
    }
    private static Label value(String id) { Label l = label("—", "ps-metric-value"); l.setId(id); return l; }
    private static Label label(String text, String css) { Label l = new Label(text); l.getStyleClass().add(css); return l; }
    private static String percent(double p) { return String.format(Locale.ROOT, "%.1f%%", p); }
    private static String title(GameDifficulty d) { String s = d.name().toLowerCase(Locale.ROOT); return s.substring(0,1).toUpperCase(Locale.ROOT) + s.substring(1); }
    private static String ordinal(int position) { return switch (position) { case 1 -> "1st"; case 2 -> "2nd"; case 3 -> "3rd"; default -> position + "th"; }; }
    private static String duration(Duration d) { long s = d.getSeconds(); return String.format(Locale.ROOT, "%02d:%02d:%02d", s/3600, s/60%60, s%60); }
    public Parent getRoot() { return root; }
    public Button getBackButton() { return back; }
    public Button getAchievementsButton() { return achievements; }
    /** The committed player, not the temporary value of a filtered ComboBox. */
    public String getSelectedPlayerName() {
        return displayedPlayer == null ? null : displayedPlayer.stats().name();
    }
    public ComboBox<PlayerProfile> getPlayerSelector() { return selector; }
}
