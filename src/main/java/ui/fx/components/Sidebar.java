package ui.fx.components;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import model.Playlist;
import ui.fx.AppState;
import ui.fx.AppState.View;
import ui.fx.Dialogs;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;
import util.TimeFormat;

/** Left panel: logo, main navigation and a quick list of playlists (also drop targets). */
public class Sidebar extends VBox {

    private final AppState state;
    private final ToggleGroup nav = new ToggleGroup();
    private final VBox playlistRows = new VBox(2);
    private final ToggleButton library, playlists, smart, recent, stats;

    public Sidebar(AppState state) {
        this.state = state;
        getStyleClass().addAll("glass-card", "sidebar");
        setPadding(new Insets(24, 16, 16, 16));
        setSpacing(6);
        setMinWidth(248);
        setPrefWidth(248);
        setMaxWidth(248);

        library = navItem("Library", Icons.LIBRARY, View.LIBRARY);
        playlists = navItem("Playlists", Icons.QUEUE, View.PLAYLISTS);
        smart = navItem("Smart Playlists", Icons.SPARKLE, View.SMART);
        recent = navItem("Recently Played", Icons.HISTORY, View.RECENT);
        stats = navItem("Statistics", Icons.CHART, View.STATS);

        Label caption = new Label("YOUR PLAYLISTS");
        caption.getStyleClass().add("caption-label");
        caption.setPadding(new Insets(22, 0, 6, 16));

        ScrollPane scroll = new ScrollPane(playlistRows);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Button newPlaylist = new Button("  New playlist");
        newPlaylist.setGraphic(Icons.of(Icons.ADD, 18));
        newPlaylist.setMaxWidth(Double.MAX_VALUE);
        newPlaylist.getStyleClass().add("button-ghost");
        newPlaylist.setAlignment(Pos.CENTER_LEFT);
        newPlaylist.setOnAction(e -> promptNewPlaylist());

        Label storage = new Label("Saved to: " + state.storageName());
        storage.getStyleClass().add("storage-note");
        storage.setPadding(new Insets(4, 0, 0, 16));
        getChildren().addAll(logo(), spacer(18), library, playlists, smart, recent, stats, caption, scroll, newPlaylist, storage);

        state.view.addListener((o, a, b) -> syncSelection());
        state.openPlaylist.addListener((o, a, b) -> rebuildPlaylists());
        state.version.addListener((o, a, b) -> rebuildPlaylists());
        syncSelection();
        rebuildPlaylists();
    }

    private void promptNewPlaylist() {
        Dialogs.promptPlaylistName(state, "New playlist", "", "Create", state::createPlaylist);
    }

    private Region spacer(double h) {
        Region r = new Region();
        r.setMinHeight(h);
        r.setPrefHeight(h);
        return r;
    }

    private Node logo() {
        HBox bars = new HBox(3);
        bars.setAlignment(Pos.CENTER);
        double[] hs = {10, 20, 28, 16, 24, 12};
        for (double h : hs) {
            Rectangle r = new Rectangle(4, h);
            r.setArcWidth(4);
            r.setArcHeight(4);
            r.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#22D3EE")), new Stop(1, Color.web("#8B5CF6"))));
            bars.getChildren().add(r);
        }
        bars.setMinWidth(46);
        Label name = new Label("MusicWave");
        name.getStyleClass().add("wordmark");
        HBox box = new HBox(12, bars, name);
        box.setAlignment(Pos.CENTER_LEFT);
        box.setPadding(new Insets(4, 0, 0, 14));
        return box;
    }

    private ToggleButton navItem(String text, String icon, View target) {
        ToggleButton b = new ToggleButton(text);
        b.setGraphic(Icons.of(icon, 20));
        b.setToggleGroup(nav);
        b.setMaxWidth(Double.MAX_VALUE);
        b.getStyleClass().add("nav-item");
        b.setOnAction(e -> {
            if (!b.isSelected()) b.setSelected(true); // clicking the active item keeps it active
            state.go(target);
        });
        Motion.pressFeedback(b);
        return b;
    }

    private void syncSelection() {
        View v = state.view.get();
        ToggleButton sel = null;
        switch (v) {
            case LIBRARY: sel = library; break;
            case PLAYLISTS:
            case PLAYLIST_DETAIL: sel = playlists; break;
            case SMART: sel = smart; break;
            case RECENT: sel = recent; break;
            case STATS: sel = stats; break;
            default: break; // SEARCH keeps whatever was selected
        }
        if (sel != null) sel.setSelected(true);
        rebuildPlaylists();
    }

    private String lastSignature = "";

    private void rebuildPlaylists() {
        StringBuilder sig = new StringBuilder(state.view.get().name()).append(state.openPlaylist.get());
        for (Playlist p : state.playlists) sig.append('|').append(p.getPlaylistName()).append(p.getSongCount());
        if (sig.toString().equals(lastSignature)) return;
        lastSignature = sig.toString();

        playlistRows.getChildren().clear();
        if (state.playlists.isEmpty()) {
            Label none = new Label("No playlists yet");
            none.getStyleClass().add("text-caption");
            none.setPadding(new Insets(6, 0, 0, 16));
            playlistRows.getChildren().add(none);
            return;
        }
        for (Playlist p : state.playlists) {
            Label name = new Label(p.getPlaylistName());
            name.getStyleClass().add("text-body");
            name.setMaxWidth(Double.MAX_VALUE);
            name.setMinWidth(0);
            Label count = new Label(String.valueOf(p.getSongCount()));
            count.getStyleClass().add("text-caption");
            HBox row = new HBox(10, Icons.of(Icons.NOTE, 16, "icon-dim"), name, count);
            HBox.setHgrow(name, Priority.ALWAYS);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("playlist-row");
            boolean open = state.view.get() == View.PLAYLIST_DETAIL
                    && p.getPlaylistName().equalsIgnoreCase(state.openPlaylist.get());
            if (open) row.getStyleClass().add("open");
            row.setOnMouseClicked(e -> state.openPlaylistDetail(p.getPlaylistName()));

            // Drop a song row onto a playlist to add it.
            row.setOnDragOver(e -> {
                if (e.getDragboard().hasString() && e.getDragboard().getString().startsWith("song:")) {
                    e.acceptTransferModes(TransferMode.COPY);
                    if (!row.getStyleClass().contains("drop")) row.getStyleClass().add("drop");
                }
                e.consume();
            });
            row.setOnDragExited(e -> row.getStyleClass().remove("drop"));
            row.setOnDragDropped(e -> {
                Dragboard db = e.getDragboard();
                boolean ok = false;
                if (db.hasString() && db.getString().startsWith("song:")) {
                    int id = Integer.parseInt(db.getString().substring(5));
                    var song = state.service().library().getSongById(id);
                    if (song != null) { state.addToPlaylist(p.getPlaylistName(), song); ok = true; }
                }
                e.setDropCompleted(ok);
                e.consume();
            });
            playlistRows.getChildren().add(row);
        }
    }
}
