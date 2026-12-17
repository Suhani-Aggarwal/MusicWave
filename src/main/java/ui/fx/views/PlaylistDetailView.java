package ui.fx.views;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Playlist;
import ui.fx.AppState;
import ui.fx.Dialogs;
import ui.fx.components.EmptyState;
import ui.fx.components.SongList;
import ui.fx.theme.CoverArt;
import ui.fx.theme.Icons;
import util.TimeFormat;

/** One playlist: a hero header with actions and its songs. */
public class PlaylistDetailView extends VBox {

    private final AppState state;
    private final StackPane coverHolder = new StackPane();
    private final Label name = new Label();
    private final Label meta = new Label();
    private final Button play = new Button("  Play");
    private final Button shuffle = new Button("  Shuffle");
    private final Button sort = new Button("  Sort A\u2013Z");
    private final SongList list;
    private final StackPane body = new StackPane();

    public PlaylistDetailView(AppState state) {
        this.state = state;
        setSpacing(20);
        list = new SongList(state, SongList.Kind.PLAYLIST);

        Button back = new Button("  Playlists");
        back.setGraphic(Icons.of(Icons.BACK, 18, "icon-dim"));
        back.getStyleClass().add("button-ghost");
        back.setOnAction(e -> state.go(AppState.View.PLAYLISTS));

        Label caption = new Label("PLAYLIST");
        caption.getStyleClass().add("caption-label");
        name.getStyleClass().add("text-display");
        meta.getStyleClass().add("text-muted");

        play.setGraphic(Icons.of(Icons.PLAY, 18, "icon-on-accent"));
        play.getStyleClass().add("button-primary");
        play.setOnAction(e -> state.playPlaylist(state.openPlaylist.get()));
        shuffle.setGraphic(Icons.of(Icons.SHUFFLE, 18));
        shuffle.setOnAction(e -> state.shufflePlaylist(state.openPlaylist.get()));
        sort.setGraphic(Icons.of(Icons.SORT, 18));
        sort.setOnAction(e -> state.sortPlaylist(state.openPlaylist.get()));
        Button add = new Button("  Add songs");
        add.setGraphic(Icons.of(Icons.ADD, 18));
        add.setOnAction(e -> Dialogs.addSongsPicker(state, state.openPlaylist.get()));
        Button rename = new Button("Rename");
        rename.setOnAction(e -> Dialogs.promptPlaylistName(state, "Rename playlist", state.openPlaylist.get(),
                "Rename", n -> state.renamePlaylist(state.openPlaylist.get(), n)));
        Button delete = new Button("Delete");
        delete.getStyleClass().add("button-danger");
        delete.setOnAction(e -> Dialogs.confirm(state, "Delete playlist?",
                "\"" + state.openPlaylist.get() + "\" will be deleted. Your songs stay in the library.",
                "Delete", true, () -> state.deletePlaylist(state.openPlaylist.get())));

        FlowPane actions = new FlowPane(10, 10, play, shuffle, sort, add, rename, delete);
        VBox info = new VBox(8, caption, name, meta, actions);
        info.setAlignment(Pos.BOTTOM_LEFT);
        HBox.setHgrow(info, Priority.ALWAYS);
        HBox hero = new HBox(24, coverHolder, info);
        hero.setAlignment(Pos.BOTTOM_LEFT);

        getChildren().addAll(back, hero, body);
        VBox.setVgrow(body, Priority.ALWAYS);

        state.openPlaylist.addListener((o, a, b) -> update());
        state.version.addListener((o, a, b) -> update());
        update();
    }

    private void update() {
        Playlist p = state.playlist(state.openPlaylist.get());
        if (p == null) return;
        name.setText(p.getPlaylistName());
        int n = p.getSongCount();
        meta.setText(n + (n == 1 ? " song" : " songs") + (n > 0 ? "  \u00B7  " + TimeFormat.human(p.getTotalDuration()) : ""));
        coverHolder.getChildren().setAll(CoverArt.mosaic(p.getSongs(), 172));
        play.setDisable(n == 0);
        shuffle.setDisable(n < 2);
        sort.setDisable(n < 2);
        list.setSongs(state.playlistSongs(p.getPlaylistName()));
        if (n == 0) {
            body.getChildren().setAll(new EmptyState(Icons.NOTE, "This playlist is empty",
                    "Add songs from your library, or drag a song onto this playlist in the sidebar.",
                    "Add songs", () -> Dialogs.addSongsPicker(state, p.getPlaylistName())));
        } else if (!body.getChildren().contains(list)) {
            body.getChildren().setAll(list);
        }
    }
}
