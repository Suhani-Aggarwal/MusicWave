package ui.fx;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.util.Duration;
import model.OperationResult;
import model.Playlist;
import model.Song;
import service.ListeningReport;
import service.MusicService;
import service.PlaybackState;
import service.PlaylistStatistics;
import service.RepeatMode;
import service.SearchField;
import service.SmartKind;
import service.SongStore;
import service.SortKey;
import ui.fx.components.ModalHost;
import ui.fx.components.ToastHost;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The bridge between the plain-Java backend and the JavaFX screens.
 * Screens never call the services directly: they call methods here, which
 * run the action, show a toast with the result, refresh the observable data
 * and schedule a save. Screens just listen to the properties below.
 */
public class AppState {

    public enum View { LIBRARY, PLAYLISTS, PLAYLIST_DETAIL, SEARCH, RECENT, STATS, SMART }

    private final MusicService svc;
    private final SongStore store;
    private final PauseTransition saveDebounce = new PauseTransition(Duration.millis(400));
    private ToastHost toasts;
    private ModalHost modal;

    // ---- observable data ----------------------------------------------------
    public final ObservableList<Song> songs = FXCollections.observableArrayList();
    public final ObservableList<Playlist> playlists = FXCollections.observableArrayList();
    public final ObservableList<Song> recent = FXCollections.observableArrayList();
    public final ObjectProperty<PlaylistStatistics.Stats> stats = new SimpleObjectProperty<>();
    public final ObjectProperty<ListeningReport> report = new SimpleObjectProperty<>();
    /** Undo: true while there is something to undo, with a short description of it. */
    public final BooleanProperty canUndo = new SimpleBooleanProperty();
    public final StringProperty undoLabel = new SimpleStringProperty("");
    /** Smart playlist screen: which one is chosen (a built-in kind, or a genre when smartGenre is not empty). */
    public final ObjectProperty<SmartKind> smartKind = new SimpleObjectProperty<>(SmartKind.MOST_PLAYED);
    public final StringProperty smartGenre = new SimpleStringProperty("");

    // ---- playback -----------------------------------------------------------
    public final ObjectProperty<Song> currentSong = new SimpleObjectProperty<>();
    public final ObjectProperty<PlaybackState> playback = new SimpleObjectProperty<>(PlaybackState.STOPPED);
    public final StringProperty queueName = new SimpleStringProperty("");
    public final IntegerProperty queueSize = new SimpleIntegerProperty();
    public final DoubleProperty elapsed = new SimpleDoubleProperty();
    public final ObjectProperty<RepeatMode> repeat = new SimpleObjectProperty<>(RepeatMode.OFF);

    // ---- view state ---------------------------------------------------------
    public final ObjectProperty<View> view = new SimpleObjectProperty<>(View.LIBRARY);
    public final StringProperty openPlaylist = new SimpleStringProperty("");
    public final ObjectProperty<SortKey> sortKey = new SimpleObjectProperty<>(SortKey.TITLE);
    public final BooleanProperty sortAscending = new SimpleBooleanProperty(true);
    public final StringProperty searchQuery = new SimpleStringProperty("");
    public final ObjectProperty<SearchField> searchScope = new SimpleObjectProperty<>(SearchField.ALL);
    /** Counts up whenever any data changed, so list rows know to redraw. */
    public final IntegerProperty version = new SimpleIntegerProperty();
    /** The view that was showing before a search began (so clearing search can go back). */
    public View viewBeforeSearch = View.LIBRARY;

    private final Timeline clock;
    private long lastTickNanos;

    public AppState(MusicService svc, SongStore store) {
        this.svc = svc;
        this.store = store;
        saveDebounce.setOnFinished(e -> saveNow());
        refresh();

        // Simulated playback: no audio files exist, so a clock counts the seconds.
        clock = new Timeline(new KeyFrame(Duration.millis(100), e -> tick()));
        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
    }

    public void attachHosts(ToastHost toasts, ModalHost modal) {
        this.toasts = toasts;
        this.modal = modal;
    }

    public ModalHost modal() { return modal; }
    public MusicService service() { return svc; }

    /** For the sidebar: where the data is saved, e.g. "SQLite database". */
    public String storageName() { return store.description(); }

    // ---- refresh ------------------------------------------------------------

    /** Re-reads everything from the backend and tells the screens. */
    public void refresh() {
        sync(songs, svc.library().sorted(sortKey.get(), sortAscending.get()));
        sync(playlists, svc.playlists().getAllPlaylists());
        sync(recent, svc.player().getRecentlyPlayed());
        stats.set(svc.stats());
        report.set(svc.listeningReport());
        canUndo.set(svc.canUndo());
        undoLabel.set(svc.undoLabel());
        repeat.set(svc.repeatMode());

        currentSong.set(svc.player().getCurrentSong());
        playback.set(svc.player().getState());
        Playlist q = svc.player().getCurrentPlaylist();
        queueName.set(q == null ? "" : q.getPlaylistName());
        queueSize.set(q == null ? 0 : q.getSongCount());
        version.set(version.get() + 1);
        saveDebounce.playFromStart();
    }

    /** Only touch an observable list when its contents really changed (keeps scroll position). */
    private static <T> void sync(ObservableList<T> target, List<T> fresh) {
        if (target.size() == fresh.size()) {
            boolean same = true;
            for (int i = 0; i < fresh.size(); i++) {
                if (target.get(i) != fresh.get(i)) { same = false; break; }
            }
            if (same) return;
        }
        target.setAll(fresh);
    }

    private OperationResult done(OperationResult r) {
        toast(r.message(), r.success());
        refresh();
        return r;
    }

    /** Like done(), but tells the user that the action can be undone. */
    private OperationResult doneUndoable(OperationResult r) {
        toast(r.success() ? r.message() + "  Press Ctrl+Z to undo." : r.message(), r.success());
        refresh();
        return r;
    }

    public void toast(String message, boolean success) {
        if (toasts != null) toasts.show(message, success);
    }

    // ---- navigation ---------------------------------------------------------

    public void go(View v) {
        if (v != View.SEARCH) viewBeforeSearch = v;
        view.set(v);
    }

    public void openPlaylistDetail(String name) {
        openPlaylist.set(name);
        go(View.PLAYLIST_DETAIL);
    }

    public Playlist playlist(String name) {
        return svc.playlists().find(name);
    }

    public List<Song> playlistSongs(String name) {
        Playlist p = playlist(name);
        return p == null ? new ArrayList<>() : new ArrayList<>(p.getSongs());
    }

    public List<Song> searchResults() {
        return svc.library().search(searchQuery.get(), searchScope.get());
    }

    // ---- song actions -------------------------------------------------------

    public OperationResult addSong(String t, String a, String al, String g, int dur) {
        return done(svc.addSong(t, a, al, g, dur));
    }

    public OperationResult updateSong(int id, String t, String a, String al, String g, int dur) {
        return done(svc.updateSong(id, t, a, al, g, dur));
    }

    public OperationResult deleteSong(Song s) {
        return doneUndoable(svc.deleteSongEverywhere(s.getSongId()));
    }

    // ---- playlist actions ---------------------------------------------------

    public OperationResult createPlaylist(String name) { return done(svc.createPlaylist(name)); }

    public OperationResult renamePlaylist(String oldName, String newName) {
        OperationResult r = done(svc.renamePlaylist(oldName, newName));
        if (r.success() && oldName.equalsIgnoreCase(openPlaylist.get())) {
            openPlaylist.set(newName.trim());
        }
        return r;
    }

    public OperationResult deletePlaylist(String name) {
        boolean wasOpen = name.equalsIgnoreCase(openPlaylist.get());
        OperationResult r = doneUndoable(svc.deletePlaylist(name));
        if (r.success() && wasOpen && view.get() == View.PLAYLIST_DETAIL) go(View.PLAYLISTS);
        return r;
    }

    /** Deletes every playlist at once (songs stay in the library). Can be undone. */
    public OperationResult deleteAllPlaylists() {
        OperationResult r = doneUndoable(svc.deleteAllPlaylists());
        if (r.success()) {
            openPlaylist.set("");
            if (view.get() == View.PLAYLIST_DETAIL) go(View.PLAYLISTS);
        }
        return r;
    }

    /** Reverses the latest delete (song, playlist, or all playlists). */
    public OperationResult undo() {
        OperationResult r = svc.undo();
        toast(r.message(), r.success());
        refresh();
        return r;
    }

    // ---- ratings, favourites, repeat ----------------------------------------
    public OperationResult setRating(Song s, int stars) { return done(svc.setRating(s.getSongId(), stars)); }
    public OperationResult toggleFavourite(Song s)      { return done(svc.toggleFavourite(s.getSongId())); }

    public void cycleRepeat() {
        done(svc.cycleRepeat());
    }

    // ---- smart playlists ----------------------------------------------------
    public List<Song> smartSongs() {
        return smartGenre.get().isEmpty() ? svc.smartPlaylist(smartKind.get()) : svc.smartPlaylistByGenre(smartGenre.get());
    }

    public String smartTitle() {
        return smartGenre.get().isEmpty() ? smartKind.get().label() : "Genre: " + smartGenre.get();
    }

    public OperationResult addToPlaylist(String playlistName, Song s) {
        return done(svc.addSongToPlaylist(playlistName, s.getSongId()));
    }

    /** Adds several songs with ONE toast instead of one per song. */
    public void addManyToPlaylist(String playlistName, List<Song> toAdd) {
        int added = 0;
        for (Song s : toAdd) {
            if (svc.addSongToPlaylist(playlistName, s.getSongId()).success()) added++;
        }
        toast("Added " + added + (added == 1 ? " song" : " songs") + " to " + playlistName + ".", added > 0);
        refresh();
    }

    public OperationResult removeFromPlaylist(String playlistName, Song s) {
        return done(svc.removeSongFromPlaylist(playlistName, s.getSongId()));
    }

    public OperationResult shufflePlaylist(String name) { return done(svc.shufflePlaylist(name)); }
    public OperationResult sortPlaylist(String name)    { return done(svc.sortPlaylist(name)); }

    // ---- playback actions ---------------------------------------------------

    public void playPlaylist(String name) { afterPlay(svc.playPlaylist(name)); }

    public void playSongInPlaylist(String playlistName, Song s) {
        afterPlay(svc.playSongInPlaylist(playlistName, s.getSongId()));
    }

    public void playSongInList(String queue, List<Song> list, Song s) {
        afterPlay(svc.playSongInList(queue, list, s.getSongId()));
    }

    public void next()     { svc.next();     afterPlay(null); }
    public void previous() { svc.previous(); afterPlay(null); }

    public void shuffleQueue() { done(svc.shuffleQueue()); }

    public void clearHistory() {
        svc.player().clearHistory();
        toast("History cleared.", true);
        refresh();
    }

    private void afterPlay(OperationResult r) {
        if (r != null && !r.success()) toast(r.message(), false);
        elapsed.set(0);
        refresh();
    }

    /** Play/pause button. When nothing is loaded it plays the library from the top. */
    public void togglePlayPause() {
        switch (svc.player().getState()) {
            case PLAYING: svc.player().pause(); refresh(); break;
            case PAUSED:  svc.player().resume(); refresh(); break;
            default:
                if (songs.isEmpty()) toast("Add a song first.", false);
                else playSongInList("Library", new ArrayList<>(songs), songs.get(0));
        }
    }

    /** Jump to a point in the current song (fraction 0..1). */
    public void seek(double fraction) {
        Song s = currentSong.get();
        if (s != null) elapsed.set(Math.max(0, Math.min(1, fraction)) * s.getDuration());
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = lastTickNanos == 0 ? 0.1 : (now - lastTickNanos) / 1_000_000_000.0;
        lastTickNanos = now;
        Song s = currentSong.get();
        if (s == null || playback.get() != PlaybackState.PLAYING) return;
        double t = elapsed.get() + Math.min(dt, 0.5);
        if (t >= s.getDuration()) { // song finished: auto-advance (wraps around)
            svc.songEnded();   // follows the repeat mode: next song, same song again, or stop at the end
            afterPlay(null);
        } else {
            elapsed.set(t);
        }
    }

    // ---- saving -------------------------------------------------------------

    public void saveNow() {
        try {
            store.save(svc);
        } catch (IOException e) {
            toast("Could not save your data: " + e.getMessage(), false);
        }
    }
}
