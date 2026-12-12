package View;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Function;

import Model.PlayerStatisticsService.PlayerStats;

import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Animated leaderboard of completed games.
 *
 * MVC Component: View
 * Iteration: 3 - Bonus Enhancement
 * Developer: Yara Jaber
 */
public final class LeaderboardView {

    private record RankedPlayer(
            int rank, PlayerStats stats) {
    }
    private final StackPane root = new StackPane();
    private final Button statisticsButton = new Button("Player Statistics");
    private final Button backButton =
            new Button("Back to History");
    private final TableView<RankedPlayer> table =
            new TableView<>();
    private final HBox podium = new HBox(14);
    private final Label count =
            label("0 players", "history-count");
    private final Label feedback =
            label("", "history-error");
    public LeaderboardView() {
        root.setId("leaderboard-screen");
        root.getStyleClass().addAll(
                "menu-root",
                "history-root",
                "leaderboard-root");
        root.setPadding(new Insets(24));
        root.getStylesheets().add(
                Objects.requireNonNull(
                        getClass().getResource(
                                "/styles/game-history.css"))
                        .toExternalForm());
        root.getStylesheets().add(
                Objects.requireNonNull(
                        getClass().getResource(
                                "/styles/leaderboard.css"))
                        .toExternalForm());
        backButton.getStyleClass().addAll(
                "menu-button",
                "secondary-button",
                "history-button");
        UiEffects.interactive(backButton);
        statisticsButton.setId("leaderboard-statistics");
        statisticsButton.getStyleClass().addAll("menu-button", "secondary-button", "history-button");
        UiEffects.interactive(statisticsButton);
        Label eyebrow = label(
                "GIRAFFES LUDO / HALL OF FAME",
                "hero-eyebrow");
        Label title = label(
                "Leaderboard",
                "history-title");
        Label subtitle = label(
                "Play. Learn. Win. Become a Ludo champion!",
                "history-muted");
        VBox heading = new VBox(
                4, eyebrow, title, subtitle);
        HBox.setHgrow(heading, Priority.ALWAYS);
        HBox header = new HBox(
                16, heading, statisticsButton, backButton);
        header.setAlignment(Pos.CENTER_LEFT);
        podium.setAlignment(Pos.BOTTOM_CENTER);
        podium.setId("leaderboard-podium");
        podium.setMinHeight(190);
        podium.setPrefHeight(190);
        configureTable();
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox tableHeader = new HBox(
                10,
                label("Overall Rankings",
                        "history-section-title"),
                spacer,
                count);
        tableHeader.setAlignment(Pos.CENTER_LEFT);
        feedback.setWrapText(true);
        feedback.setVisible(false);
        feedback.managedProperty().bind(
                feedback.visibleProperty());
        VBox content = new VBox(
                12,
                header,
                podium,
                tableHeader,
                table,
                feedback);
        content.getStyleClass().add(
                "history-card");
        content.setMaxWidth(1170);
        content.setMaxHeight(660);
        content.setMinHeight(0);
        content.setMinWidth(0);
        VBox.setVgrow(table, Priority.ALWAYS);
        root.getChildren().add(content);
        root.sceneProperty().addListener(
                (obs, old, scene) -> {
                    if (scene != null) {
                        animate(content, 0);
                    }
                });
        setStatistics(List.of());
    }

    private void configureTable() {
        table.setId("leaderboard-table");
        table.getStyleClass().add(
                "history-table");
        table.setColumnResizePolicy(
                TableView.CONSTRAINED_RESIZE_POLICY);
        table.setEditable(false);
        table.setFixedCellSize(42);
        table.setMinHeight(110);
        table.setPrefHeight(270);
        table.getColumns().add(
                column("Rank", 50,
                        RankedPlayer::rank));
        table.getColumns().add(
                column("Player", 110,
                        p -> p.stats().name()));
        table.getColumns().add(
                column("Games", 60,
                        p -> p.stats().gamesPlayed()));
        table.getColumns().add(
                column("Wins", 55,
                        p -> p.stats().wins()));
        table.getColumns().add(
                column("Losses", 55,
                        p -> p.stats().losses()));
        TableColumn<RankedPlayer, Double> rate =
                column("Win Rate", 130,
                        p -> p.stats().winRate());
        rate.setCellFactory(col ->
                new TableCell<>() {
                    private final ProgressBar bar =
                            new ProgressBar();
                    private final Label value =
                            label("", "history-muted");
                    private final HBox container =
                            new HBox(8, bar, value);
                    {
                        container.setAlignment(
                                Pos.CENTER);
                        bar.setPrefWidth(90);
                        bar.getStyleClass().add(
                                "leaderboard-progress");
                    }
                    @Override
                    protected void updateItem(
                            Double percentage,
                            boolean empty) {
                        super.updateItem(
                                percentage, empty);
                        setText(null);
                        setGraphic(null);
                        if (!empty
                                && percentage != null) {
                            bar.setProgress(
                                    percentage / 100.0);
                            value.setText(String.format(
                                    Locale.ROOT,
                                    "%.1f%%",
                                    percentage));
                            setGraphic(container);
                        }
                    }
                });
        table.getColumns().add(rate);
        table.getColumns().add(
                column("Avg. Place", 80,
                        p -> String.format(
                                Locale.ROOT,
                                "%.2f",
                                p.stats()
                                        .averagePosition())));
        table.getColumns().add(
                column("Podiums", 70,
                        p -> p.stats()
                                .podiumFinishes()));
        table.setPlaceholder(
                label("No player rankings yet",
                        "history-empty-title"));
    }
    private static <T>
            TableColumn<RankedPlayer, T> column(
                    String title,
                    double width,
                    Function<RankedPlayer, T> getter) {
        TableColumn<RankedPlayer, T> column =
                new TableColumn<>(title);
        column.setMinWidth(width);
        column.setPrefWidth(width + 20);
        column.setSortable(false);
        column.setReorderable(false);
        column.setCellValueFactory(
                cell -> new ReadOnlyObjectWrapper<>(
                        getter.apply(cell.getValue())));
        return column;
    }

    public void setStatistics(
            List<PlayerStats> statistics) {
        feedback.setVisible(false);
        table.getItems().clear();
        podium.getChildren().clear();
        for (int i = 0;
                i < statistics.size(); i++) {
            table.getItems().add(
                    new RankedPlayer(
                            i + 1,
                            statistics.get(i)));
        }
        count.setText(
                statistics.size() + " players");
        if (statistics.isEmpty()) {
            VBox empty = new VBox(
                    8,
                    label("★", "history-empty-icon"),
                    label("The Hall of Fame awaits!",
                            "history-empty-title"),
                    label("Complete a game to earn "
                            + "your place on the leaderboard.",
                            "history-muted"));
            empty.setAlignment(Pos.CENTER);
            podium.getChildren().add(empty);
            return;
        }
        // Display the podium in order: 2, 1, 3.
        int[] order = {2, 1, 3};
        for (int position : order) {
            if (position <= statistics.size()) {
                VBox card = podiumCard(
                        position,
                        statistics.get(position - 1));
                HBox.setHgrow(card, Priority.ALWAYS);
                podium.getChildren().add(card);
                animate(card, position * 100);
            }
        }
    }

    private VBox podiumCard(
            int position,
            PlayerStats player) {
        String theme = switch (position) {
            case 1 -> "gold";
            case 2 -> "silver";
            default -> "bronze";
        };
        String initial = player.name()
                .substring(0, player.name()
                        .offsetByCodePoints(0, 1))
                .toUpperCase(Locale.ROOT);
        Label avatar = label(
                initial, "leaderboard-avatar");
        avatar.getStyleClass().add(
                "podium-" + theme);
        Label name = label(
                player.name(),
                "leaderboard-name");
        name.setMaxWidth(Double.MAX_VALUE);
        name.setAlignment(Pos.CENTER);
        name.setTooltip(
                new Tooltip(player.name()));
        Label victories = label(
                player.wins() + (player.wins() == 1
                        ? " victory" : " victories"),
                "history-muted");
        Label rank = label(
                "#" + position,
                "leaderboard-rank");
        StackPane pedestal = new StackPane(rank);
        pedestal.getStyleClass().addAll(
                "leaderboard-pedestal",
                "podium-" + theme);
        double height = switch (position) {
            case 1 -> 78;
            case 2 -> 56;
            default -> 40;
        };
        pedestal.setMinHeight(height);
        pedestal.setPrefHeight(height);
        pedestal.setMaxHeight(height);
        VBox card = new VBox(
                5, avatar, name, victories, pedestal);
        card.setAlignment(Pos.BOTTOM_CENTER);
        card.setMinWidth(0);
        card.setPrefWidth(240);
        card.setMaxWidth(330);
        return card;
    }

    public void showError(String message) {
        setStatistics(List.of());
        feedback.setText(message);
        feedback.setVisible(true);
        count.setText("Rankings unavailable");
    }

    private static void animate(
            Node node, double delay) {
        node.setOpacity(0);
        node.setTranslateY(12);
        FadeTransition fade =
                new FadeTransition(
                        Motion.ms(400), node);
        fade.setToValue(1);
        TranslateTransition slide =
                new TranslateTransition(
                        Motion.ms(400), node);
        slide.setToY(0);
        ParallelTransition animation =
                new ParallelTransition(fade, slide);
        animation.setDelay(Motion.ms(delay));
        animation.play();
    }

    private static Label label(
            String text, String style) {
        Label label = new Label(text);
        label.getStyleClass().add(style);
        return label;
    }

    public Parent getRoot() {
        return root;
    }

    public Button getStatisticsButton() {
        return statisticsButton;
    }

    public Button getBackButton() {
        return backButton;
    }
}