package ui.fx.views;

import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import ui.fx.AppState;
import ui.fx.Dialogs;
import ui.fx.components.EmptyState;
import ui.fx.components.SongList;
import ui.fx.theme.Icons;
import service.MusicPlayer;

/** The last songs that were played, newest first. */
public class RecentView extends VBox {

    private final AppState state;
    private final Label meta = new Label();
    private final SongList list;
    private final StackPane body = new StackPane();
    private final EmptyState empty = new EmptyState(Icons.HISTORY, "Nothing played yet",
            "Songs you play will appear here so you can jump back to them.", null, null);

    public RecentView(AppState state) {
        this.state = state;
        setSpacing(18);
        list = new SongList(state, SongList.Kind.RECENT);

        Button clear = new Button("  Clear history");
        clear.setGraphic(Icons.of(Icons.DELETE, 18));
        clear.setOnAction(e -> Dialogs.confirm(state, "Clear history?",
                "This only clears the list of recently played songs.", "Clear", true, state::clearHistory));
        getChildren().addAll(ViewParts.header(new Label("Recently Played"), meta, clear), body);
        VBox.setVgrow(body, Priority.ALWAYS);

        state.version.addListener((o, a, b) -> update());
        update();
    }

    private void update() {
        int n = state.recent.size();
        var rep = state.report.get();
        String when = rep == null ? "" : "  \u00B7  " + rep.playsToday() + " today  \u00B7  " + rep.playsLast7Days() + " in the last 7 days";
        meta.setText(n == 0 ? "Your listening history" : "Last " + n + " plays (up to " + MusicPlayer.HISTORY_LIMIT + " are kept)" + when);
        list.setSongs(state.recent);
        if (n == 0) { if (!body.getChildren().contains(empty)) body.getChildren().setAll(empty); }
        else if (!body.getChildren().contains(list)) body.getChildren().setAll(list);
    }
}
