package ui.fx.components;

import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Playlist;
import model.Song;
import service.PlaybackState;
import ui.fx.AppState;
import ui.fx.Dialogs;
import ui.fx.theme.CoverArt;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;
import util.TimeFormat;

import java.util.ArrayList;
import java.util.List;

/**
 * A column header plus a scrolling list of song rows. One component is reused
 * by the Library, Playlist, Search and Recently Played screens.
 */
public class SongList extends VBox {

    public enum Kind { LIBRARY, PLAYLIST, SEARCH, RECENT, SMART }

    private final AppState state;
    private final Kind kind;
    private final ListView<Song> list = new ListView<>();
    private ContextMenu openMenu;

    public SongList(AppState state, Kind kind) {
        this.state = state;
        this.kind = kind;
        setSpacing(6);

        GridPane header = new GridPane();
        header.getStyleClass().add("list-header");
        header.getColumnConstraints().addAll(columns());
        addHeader(header, "#", 0, HPos.CENTER);
        addHeader(header, "TITLE", 1, HPos.LEFT);
        addHeader(header, "ALBUM", 2, HPos.LEFT);
        addHeader(header, "GENRE", 3, HPos.LEFT);
        addHeader(header, "RATING", 4, HPos.LEFT);
        addHeader(header, "TIME", 5, HPos.RIGHT);
        addHeader(header, "PLAYS", 6, HPos.RIGHT);

        list.setFixedCellSize(62);
        list.setPlaceholder(new Label(""));
        list.setCellFactory(lv -> new SongRowCell());
        VBox.setVgrow(list, Priority.ALWAYS);
        getChildren().addAll(header, list);

        // Rows show "playing" state, so redraw when playback or data changes.
        state.currentSong.addListener((o, a, b) -> list.refresh());
        state.playback.addListener((o, a, b) -> list.refresh());
        state.version.addListener((o, a, b) -> list.refresh());
    }

    private static List<ColumnConstraints> columns() {
        ColumnConstraints idx = fixed(52);
        ColumnConstraints title = new ColumnConstraints(150, 200, Double.MAX_VALUE);
        title.setHgrow(Priority.ALWAYS);
        ColumnConstraints album = new ColumnConstraints(70, 110, 260);
        album.setHgrow(Priority.SOMETIMES);
        ColumnConstraints genre = fixed(96);
        ColumnConstraints rating = fixed(100);
        ColumnConstraints time = fixed(56);
        ColumnConstraints plays = fixed(50);
        ColumnConstraints heart = fixed(38);
        ColumnConstraints menu = fixed(42);
        List<ColumnConstraints> l = new ArrayList<>();
        l.add(idx); l.add(title); l.add(album); l.add(genre); l.add(rating); l.add(time); l.add(plays); l.add(heart); l.add(menu);
        return l;
    }

    private static ColumnConstraints fixed(double w) {
        return new ColumnConstraints(w, w, w);
    }

    private static void addHeader(GridPane g, String text, int col, HPos align) {
        Label l = new Label(text);
        GridPane.setHalignment(l, align);
        g.add(l, col, 0);
    }

    public void setSongs(List<Song> songs) {
        if (list.getItems().size() == songs.size()) {
            boolean same = true;
            for (int i = 0; i < songs.size(); i++) {
                if (list.getItems().get(i) != songs.get(i)) { same = false; break; }
            }
            if (same) return;
        }
        list.getItems().setAll(songs);
    }

    public List<Song> songs() {
        return new ArrayList<>(list.getItems());
    }

    // ---- actions ------------------------------------------------------------

    private void play(Song s) {
        switch (kind) {
            case PLAYLIST: state.playSongInPlaylist(state.openPlaylist.get(), s); break;
            case SEARCH:   state.playSongInList("Search results", songs(), s); break;
            case RECENT:   state.playSongInList("Recently played", songs(), s); break;
            case SMART:    state.playSongInList("Smart: " + state.smartTitle(), songs(), s); break;
            default:       state.playSongInList("Library", songs(), s);
        }
    }

    private ContextMenu buildMenu(Song song) {
        ContextMenu menu = new ContextMenu();
        MenuItem play = new MenuItem("Play");
        play.setOnAction(e -> play(song));

        Menu addTo = new Menu("Add to playlist");
        if (state.playlists.isEmpty()) {
            MenuItem none = new MenuItem("No playlists yet");
            none.setDisable(true);
            addTo.getItems().add(none);
        }
        for (Playlist p : state.playlists) {
            MenuItem mi = new MenuItem(p.getPlaylistName() + (p.contains(song.getSongId()) ? "  (added)" : ""));
            mi.setDisable(p.contains(song.getSongId()));
            mi.setOnAction(e -> state.addToPlaylist(p.getPlaylistName(), song));
            addTo.getItems().add(mi);
        }
        addTo.getItems().add(new SeparatorMenuItem());
        MenuItem newPl = new MenuItem("New playlist...");
        newPl.setOnAction(e -> Dialogs.promptPlaylistName(state, "New playlist", "", "Create",
                name -> {
                    var r = state.createPlaylist(name);
                    if (r.success()) state.addToPlaylist(name, song);
                    return r;
                }));
        addTo.getItems().add(newPl);

        MenuItem edit = new MenuItem("Edit details");
        edit.setOnAction(e -> Dialogs.songForm(state, song));

        MenuItem fav = new MenuItem(song.isFavourite() ? "Remove from favourites" : "Add to favourites");
        fav.setOnAction(e -> state.toggleFavourite(song));
        Menu rate = new Menu("Rate");
        for (int stars = 5; stars >= 1; stars--) {
            final int n = stars;
            MenuItem mi = new MenuItem(n + (n == 1 ? " star" : " stars") + (song.getRating() == n ? "  (current)" : ""));
            mi.setOnAction(e -> state.setRating(song, n));
            rate.getItems().add(mi);
        }
        MenuItem clearRate = new MenuItem("Clear rating");
        clearRate.setDisable(song.getRating() == 0);
        clearRate.setOnAction(e -> state.setRating(song, 0));
        rate.getItems().addAll(new SeparatorMenuItem(), clearRate);
        menu.getItems().addAll(play, addTo, fav, rate, edit);
        if (kind == Kind.PLAYLIST) {
            MenuItem rm = new MenuItem("Remove from this playlist");
            rm.setOnAction(e -> state.removeFromPlaylist(state.openPlaylist.get(), song));
            menu.getItems().addAll(new SeparatorMenuItem(), rm);
        }
        MenuItem del = new MenuItem("Delete from library");
        del.setOnAction(e -> Dialogs.confirm(state, "Delete song?",
                "\"" + song.getTitle() + "\" will be removed from your library and every playlist.",
                "Delete", true, () -> state.deleteSong(song)));
        menu.getItems().addAll(new SeparatorMenuItem(), del);
        return menu;
    }

    private void showMenu(Song song, javafx.scene.Node anchor, double x, double y, boolean below) {
        if (openMenu != null) openMenu.hide();
        openMenu = buildMenu(song);
        if (below) openMenu.show(anchor, Side.BOTTOM, 0, 0);
        else openMenu.show(anchor, x, y);
    }

    // ---- one row ------------------------------------------------------------

    private class SongRowCell extends ListCell<Song> {
        private final GridPane row = new GridPane();
        private final Label index = new Label();
        private final EqualizerBars bars = new EqualizerBars();
        private final StackPane playIcon = new StackPane(Icons.of(Icons.PLAY, 20));
        private final StackPane first = new StackPane(index, bars, playIcon);
        private final StackPane cover = new StackPane();
        private final Label title = new Label();
        private final Label artist = new Label();
        private final Label album = new Label();
        private final Label genre = new Label();
        private final Label time = new Label();
        private final Label plays = new Label();
        private final Button more = new Button();
        private final HBox stars = new HBox(0);
        private final Button[] starButtons = new Button[5];
        private final Button heart = new Button();

        SongRowCell() {
            setPadding(Insets.EMPTY);
            row.getStyleClass().add("song-row");
            row.getColumnConstraints().addAll(columns());
            row.setAlignment(Pos.CENTER_LEFT);

            index.getStyleClass().add("text-muted");
            title.getStyleClass().add("row-title");
            artist.getStyleClass().add("text-caption");
            album.getStyleClass().add("text-muted");
            genre.getStyleClass().add("badge");
            time.getStyleClass().add("text-muted");
            plays.getStyleClass().add("text-muted");
            title.setMaxWidth(Double.MAX_VALUE);
            artist.setMaxWidth(Double.MAX_VALUE);
            album.setMaxWidth(Double.MAX_VALUE);

            playIcon.setVisible(false);
            playIcon.setCursor(javafx.scene.Cursor.HAND);
            playIcon.setOnMouseClicked(e -> { if (getItem() != null) play(getItem()); e.consume(); });
            first.setMinWidth(52);

            VBox texts = new VBox(2, title, artist);
            texts.setAlignment(Pos.CENTER_LEFT);
            texts.setMinWidth(0);
            HBox titleBox = new HBox(12, cover, texts);
            titleBox.setAlignment(Pos.CENTER_LEFT);
            titleBox.setMinWidth(0);
            HBox.setHgrow(texts, Priority.ALWAYS);

            more.setGraphic(Icons.of(Icons.MORE, 18, "icon-dim"));
            more.getStyleClass().addAll("button-ghost", "button-icon");
            more.setOnAction(e -> { if (getItem() != null) showMenu(getItem(), more, 0, 0, true); });

            row.add(first, 0, 0);
            row.add(titleBox, 1, 0);
            row.add(album, 2, 0);
            stars.setAlignment(Pos.CENTER_LEFT);
            for (int i = 0; i < 5; i++) {
                final int value = i + 1;
                Button b = new Button();
                b.getStyleClass().add("star-button");
                b.setFocusTraversable(false);
                b.setOnAction(e -> {
                    Song cur = getItem();
                    if (cur != null) state.setRating(cur, cur.getRating() == value ? 0 : value); // same star again clears
                });
                starButtons[i] = b;
                stars.getChildren().add(b);
            }
            heart.getStyleClass().add("heart-button");
            heart.setFocusTraversable(false);
            heart.setOnAction(e -> { if (getItem() != null) state.toggleFavourite(getItem()); });
            row.add(genre, 3, 0);
            row.add(stars, 4, 0);
            row.add(time, 5, 0);
            row.add(plays, 6, 0);
            row.add(heart, 7, 0);
            row.add(more, 8, 0);
            GridPane.setHalignment(heart, HPos.CENTER);
            GridPane.setHalignment(first, HPos.CENTER);
            GridPane.setHalignment(time, HPos.RIGHT);
            GridPane.setHalignment(plays, HPos.RIGHT);
            GridPane.setHalignment(more, HPos.CENTER);

            // hover shows the play arrow in place of the number
            hoverProperty().addListener((o, a, b) -> updateFirstColumn());
            selectedProperty().addListener((o, a, b) -> row.pseudoClassStateChanged(SELECTED, b));

            setOnMouseClicked(e -> {
                if (getItem() != null && e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                    play(getItem());
                }
            });
            setOnContextMenuRequested(e -> {
                if (getItem() != null) showMenu(getItem(), this, e.getScreenX(), e.getScreenY(), false);
                e.consume();
            });
            setOnDragDetected(e -> {
                if (getItem() == null) return;
                Dragboard db = startDragAndDrop(TransferMode.COPY);
                ClipboardContent cc = new ClipboardContent();
                cc.putString("song:" + getItem().getSongId());
                db.setContent(cc);
                e.consume();
            });
        }

        private boolean isPlayingRow() {
            Song cur = state.currentSong.get();
            return cur != null && getItem() != null && cur.equals(getItem());
        }

        private void updateFirstColumn() {
            boolean playingRow = isPlayingRow();
            boolean active = playingRow && state.playback.get() == PlaybackState.PLAYING;
            bars.setVisible(playingRow);
            bars.setActive(active);
            playIcon.setVisible(isHover() && !playingRow);
            index.setVisible(!playingRow && !isHover());
        }

        @Override
        protected void updateItem(Song song, boolean empty) {
            super.updateItem(song, empty);
            if (empty || song == null) {
                setGraphic(null);
                bars.setActive(false);
                return;
            }
            index.setText(String.valueOf(getIndex() + 1));
            cover.getChildren().setAll(CoverArt.of(song, 42));
            title.setText(song.getTitle());
            artist.setText(song.getArtist());
            album.setText(song.getAlbum());
            genre.setText(song.getGenre());
            time.setText(TimeFormat.mmss(song.getDuration()));
            plays.setText(String.valueOf(song.getPlayCount()));
            for (int i = 0; i < 5; i++) {
                boolean on = i < song.getRating();
                starButtons[i].setGraphic(Icons.of(Icons.STAR, 15, on ? "icon-star-on" : "icon-star-off"));
            }
            heart.setGraphic(Icons.of(song.isFavourite() ? Icons.HEART : Icons.HEART_OUTLINE, 17,
                    song.isFavourite() ? "icon-heart-on" : "icon-heart-off"));

            boolean playingRow = isPlayingRow();
            if (playingRow && !row.getStyleClass().contains("playing")) row.getStyleClass().add("playing");
            if (!playingRow) row.getStyleClass().remove("playing");
            updateFirstColumn();
            setGraphic(row);
            setText(null);
        }
    }

    private static final javafx.css.PseudoClass SELECTED = javafx.css.PseudoClass.getPseudoClass("selected");
}
