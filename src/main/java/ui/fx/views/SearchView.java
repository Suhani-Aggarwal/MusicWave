package ui.fx.views;

import javafx.scene.control.Label;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Song;
import ui.fx.AppState;
import ui.fx.components.EmptyState;
import ui.fx.components.SongList;
import ui.fx.theme.Icons;

import java.util.List;

/** Live search results (the scope chips in the top bar choose which fields are searched). */
public class SearchView extends VBox {

    private final AppState state;
    private final Label title = new Label("Search");
    private final Label meta = new Label();
    private final SongList list;
    private final StackPane body = new StackPane();

    public SearchView(AppState state) {
        this.state = state;
        setSpacing(18);
        list = new SongList(state, SongList.Kind.SEARCH);
        getChildren().addAll(ViewParts.header(title, meta), body);
        VBox.setVgrow(body, Priority.ALWAYS);

        state.searchQuery.addListener((o, a, b) -> update());
        state.searchScope.addListener((o, a, b) -> update());
        state.version.addListener((o, a, b) -> update());
        update();
    }

    private void update() {
        List<Song> results = state.searchResults();
        String q = state.searchQuery.get();
        title.setText(q.isEmpty() ? "Search" : "Results");
        meta.setText(results.size() + (results.size() == 1 ? " match" : " matches")
                + (q.isEmpty() ? "" : " for \u201C" + q + "\u201D in " + state.searchScope.get().label()));
        list.setSongs(results);
        if (results.isEmpty()) {
            body.getChildren().setAll(new EmptyState(Icons.SEARCH, "No matches",
                    "Try another word, or change the scope chips (All, Title, Artist, Album, Genre).", null, null));
        } else if (!body.getChildren().contains(list)) {
            body.getChildren().setAll(list);
        }
    }
}
