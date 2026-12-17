package ui.fx.components;

import javafx.animation.FadeTransition;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import ui.fx.AppState;
import ui.fx.AppState.View;
import ui.fx.theme.Motion;
import ui.fx.views.LibraryView;
import ui.fx.views.PlaylistDetailView;
import ui.fx.views.PlaylistsView;
import ui.fx.views.RecentView;
import ui.fx.views.SearchView;
import ui.fx.views.SmartView;
import ui.fx.views.StatsView;

import java.util.EnumMap;
import java.util.Map;

/** The big glass panel in the middle. It creates each screen once and fades between them. */
public class ContentHost extends StackPane {

    private final AppState state;
    private final Map<View, Node> views = new EnumMap<>(View.class);
    private Node displayed;
    private FadeTransition running;

    public ContentHost(AppState state) {
        this.state = state;
        getStyleClass().addAll("glass-card", "content-card");
        setPadding(new Insets(28, 28, 20, 28));
        state.view.addListener((o, a, b) -> show(b));
        displayed = viewFor(state.view.get());
        getChildren().setAll(displayed);
    }

    private Node viewFor(View v) {
        return views.computeIfAbsent(v, k -> {
            switch (k) {
                case PLAYLISTS:        return new PlaylistsView(state);
                case PLAYLIST_DETAIL:  return new PlaylistDetailView(state);
                case SEARCH:           return new SearchView(state);
                case RECENT:           return new RecentView(state);
                case STATS:            return new StatsView(state);
                case SMART:            return new SmartView(state);
                default:               return new LibraryView(state);
            }
        });
    }

    private void show(View v) {
        Node target = viewFor(v);
        if (running != null) { running.stop(); running = null; displayed.setOpacity(1); }
        if (target == displayed) return;
        if (Motion.REDUCED) {
            displayed = target;
            getChildren().setAll(target);
            return;
        }
        Node old = displayed;
        FadeTransition out = new FadeTransition(Duration.millis(110), old);
        out.setToValue(0);
        out.setOnFinished(e -> {
            old.setOpacity(1);
            displayed = target;
            getChildren().setAll(target);
            Motion.fadeSlideIn(target, 0, 14, 240);
            running = null;
        });
        running = out;
        out.play();
    }
}
