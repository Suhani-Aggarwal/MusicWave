package ui.fx.views;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import model.Song;
import service.PlaylistStatistics.Stats;
import ui.fx.AppState;
import ui.fx.components.EmptyState;
import ui.fx.components.StatWidgets;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;
import util.TimeFormat;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;

/** Dashboard of numbers about the library. */
public class StatsView extends VBox {

    private final AppState state;
    private final VBox content = new VBox(20);

    public StatsView(AppState state) {
        this.state = state;
        setSpacing(18);
        content.setPadding(new Insets(4, 6, 24, 6));
        ScrollPane scroll = new ScrollPane(content);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        getChildren().addAll(ViewParts.header(new Label("Statistics"), new Label("A look at your music collection")), scroll);

        state.version.addListener((o, a, b) -> rebuild(false));
        state.view.addListener((o, a, b) -> { if (b == AppState.View.STATS) rebuild(true); });
        rebuild(true);
    }

    private static String songText(Song s) {
        return s == null ? "\u2014" : s.getTitle();
    }

    private void rebuild(boolean animate) {
        Stats st = state.stats.get();
        content.getChildren().clear();
        if (st == null || st.totalSongs() == 0) {
            content.getChildren().add(new EmptyState(Icons.CHART, "No statistics yet",
                    "Add some songs to your library and the numbers will appear here.", null, null));
            return;
        }

        GridPane grid = new GridPane();
        grid.setHgap(16);
        grid.setVgap(16);
        for (int i = 0; i < 4; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(25);
            grid.getColumnConstraints().add(c);
        }
        VBox[] cards = {
            StatWidgets.statCard(Icons.LIBRARY, "Songs in library", String.valueOf(st.totalSongs()), null),
            StatWidgets.statCard(Icons.QUEUE, "Playlists", String.valueOf(st.totalPlaylists()), null),
            StatWidgets.statCard(Icons.CLOCK, "Total listening time", TimeFormat.human(st.totalDurationSec()), null),
            StatWidgets.statCard(Icons.CLOCK, "Average song length", TimeFormat.mmss((int) Math.round(st.avgDurationSec())), null),
            StatWidgets.statCard(Icons.STAR, "Most played",
                    st.mostPlayed() == null ? "No plays yet" : songText(st.mostPlayed()),
                    st.mostPlayed() == null ? "Play a song to start counting" : st.mostPlayed().getArtist() + "  \u00B7  " + st.mostPlayed().getPlayCount() + " plays"),
            StatWidgets.statCard(Icons.ARROW_UP, "Longest song", songText(st.longest()),
                    st.longest() == null ? null : TimeFormat.mmss(st.longest().getDuration())),
            StatWidgets.statCard(Icons.ARROW_DOWN, "Shortest song", songText(st.shortest()),
                    st.shortest() == null ? null : TimeFormat.mmss(st.shortest().getDuration())),
        };
        for (int i = 0; i < 4; i++) grid.add(cards[i], i, 0);
        grid.add(cards[4], 0, 1, 2, 1);
        grid.add(cards[5], 2, 1);
        grid.add(cards[6], 3, 1);
        for (VBox c : cards) { c.setMaxWidth(Double.MAX_VALUE); GridPane.setHgrow(c, Priority.ALWAYS); }
        if (animate) {
            for (int i = 0; i < cards.length; i++) Motion.fadeSlideIn(cards[i], i * 40, 12, 280);
        }

        // Songs per genre
        VBox genres = new VBox(14);
        genres.getStyleClass().add("glass-card");
        genres.setPadding(new Insets(22));
        Label gt = new Label("Songs per genre");
        gt.getStyleClass().add("text-subtitle");
        genres.getChildren().add(gt);
        int max = st.songsPerGenre().values().stream().mapToInt(Integer::intValue).max().orElse(1);
        int shown = 0;
        for (Map.Entry<String, Integer> e : st.songsPerGenre().entrySet()) {
            if (shown++ >= 7) break;
            genres.getChildren().add(StatWidgets.barRow(e.getKey(), String.valueOf(e.getValue()), (double) e.getValue() / max, animate));
        }

        // Top played
        VBox top = new VBox(14);
        top.getStyleClass().add("glass-card");
        top.setPadding(new Insets(22));
        Label tt = new Label("Most played songs");
        tt.getStyleClass().add("text-subtitle");
        top.getChildren().add(tt);
        if (st.topPlayed().isEmpty()) {
            Label none = new Label("Nothing has been played yet. Press play on any song!");
            none.getStyleClass().add("text-muted");
            none.setWrapText(true);
            top.getChildren().add(none);
        } else {
            int best = st.topPlayed().get(0).getPlayCount();
            for (Song s : st.topPlayed()) {
                top.getChildren().add(StatWidgets.barRow(s.getTitle(), s.getPlayCount() + "\u00D7", (double) s.getPlayCount() / best, animate));
            }
        }

        GridPane lower = new GridPane();
        lower.setHgap(16);
        for (int i = 0; i < 2; i++) {
            ColumnConstraints c = new ColumnConstraints();
            c.setPercentWidth(50);
            lower.getColumnConstraints().add(c);
        }
        genres.setMaxWidth(Double.MAX_VALUE);
        top.setMaxWidth(Double.MAX_VALUE);
        lower.add(genres, 0, 0);
        lower.add(top, 1, 0);
        GridPane.setVgrow(genres, Priority.ALWAYS);
        content.getChildren().addAll(grid, lower, listeningCard(animate));
    }

    /** Plays per day for the last 7 days, from the dated listening log. */
    private VBox listeningCard(boolean animate) {
        VBox card = new VBox(14);
        card.getStyleClass().add("glass-card");
        card.setPadding(new Insets(22));
        card.setMaxWidth(Double.MAX_VALUE);
        Label title = new Label("Listening in the last 7 days");
        title.getStyleClass().add("text-subtitle");
        card.getChildren().add(title);
        service.ListeningReport r = state.report.get();
        if (r == null || r.playsLast7Days() == 0) {
            Label none = new Label("No plays in the last 7 days. Play a song and it will show up here.");
            none.getStyleClass().add("text-muted");
            none.setWrapText(true);
            card.getChildren().add(none);
            return card;
        }
        Label summary = new Label(r.playsToday() + " today  \u00B7  " + r.playsLast7Days() + " this week"
                + (r.topSongLast7Days() == null ? "" : "  \u00B7  top song: " + r.topSongLast7Days().getTitle()
                        + " (" + r.topSongPlays() + "\u00D7)"));
        summary.getStyleClass().add("text-muted");
        summary.setWrapText(true);
        card.getChildren().add(summary);
        int max = r.perDay().values().stream().mapToInt(Integer::intValue).max().orElse(1);
        for (Map.Entry<LocalDate, Integer> e : r.perDay().entrySet()) {
            String day = e.getKey().getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
                    + " " + e.getKey().getDayOfMonth();
            card.getChildren().add(StatWidgets.barRow(day, String.valueOf(e.getValue()),
                    max == 0 ? 0 : (double) e.getValue() / max, animate));
        }
        return card;
    }
}
