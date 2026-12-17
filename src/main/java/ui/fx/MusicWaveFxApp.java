package ui.fx;

import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.TextInputControl;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.util.Duration;
import model.Song;
import service.MusicService;
import service.Storage;
import ui.fx.components.ContentHost;
import ui.fx.components.ModalHost;
import ui.fx.components.PlayerBar;
import ui.fx.components.Sidebar;
import ui.fx.components.ToastHost;
import ui.fx.components.TopBar;
import ui.fx.theme.BackgroundLayer;
import ui.fx.theme.CoverArt;
import ui.fx.theme.Fonts;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

/**
 * The graphical MusicWave. Layout (back to front):
 *   animated glass background  ->  sidebar | top bar + content  ->  player bar
 * plus toast notifications and the modal-dialog layer on top.
 *
 * Run with "--snapshot [folder]" to save a PNG of every screen and exit (used for the README).
 */
public class MusicWaveFxApp extends Application {

    private AppState state;
    private TopBar topBar;
    private ModalHost modal;

    @Override
    public void start(Stage stage) {
        boolean snapshotMode = getParameters().getRaw().contains("--snapshot");
        Fonts.load();

        // Data goes to a SQLite database by default (a .txt path in -Dmusicwave.data selects the text file).
        Path file = snapshotMode
                ? Paths.get(System.getProperty("java.io.tmpdir"), "musicwave-snapshot-" + System.nanoTime() + ".db")
                : Paths.get(System.getProperty("musicwave.data", Storage.defaultDatabase().toString()));
        Storage.Opened opened = Storage.open(file);
        state = new AppState(opened.service(), opened.store());

        BackgroundLayer background = new BackgroundLayer();
        Sidebar sidebar = new Sidebar(state);
        topBar = new TopBar(state);
        ContentHost content = new ContentHost(state);
        PlayerBar player = new PlayerBar(state);

        VBox right = new VBox(16, topBar, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        HBox main = new HBox(16, sidebar, right);
        HBox.setHgrow(right, Priority.ALWAYS);
        VBox shell = new VBox(16, main, player);
        VBox.setVgrow(main, Priority.ALWAYS);
        shell.setPadding(new Insets(20));

        StackPane appLayer = new StackPane(background, shell);
        ToastHost toasts = new ToastHost();
        modal = new ModalHost(appLayer);
        state.attachHosts(toasts, modal);
        if (!opened.note().isEmpty()) state.toast(opened.note(), true);
        StackPane root = new StackPane(appLayer, toasts, modal);

        // The background glow follows the colours of the song that is playing.
        state.currentSong.addListener((o, a, s) -> {
            if (s == null) background.clearAccent();
            else { Color[] c = CoverArt.colors(s); background.setAccent(c[0], c[1]); }
        });

        Scene scene = new Scene(root, 1280, 800, Color.web("#0A0A18"));
        scene.getStylesheets().add(getClass().getResource("/css/glass.css").toExternalForm());
        installShortcuts(scene);

        stage.setTitle("MusicWave");
        stage.setMinWidth(1100);
        stage.setMinHeight(720);
        stage.setScene(scene);
        stage.setOnCloseRequest(e -> state.saveNow());
        stage.show();

        if (snapshotMode) runSnapshots(scene, getSnapshotDir());
    }

    // ---- keyboard shortcuts -------------------------------------------------

    private void installShortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            boolean typing = scene.getFocusOwner() instanceof TextInputControl;
            KeyCode k = e.getCode();

            if (k == KeyCode.ESCAPE) {
                if (modal.isOpen()) { modal.close(); e.consume(); }
                else if (topBar.hasText()) { topBar.clearSearch(); e.consume(); }
                return;
            }
            if (modal.isOpen()) return;

            if (e.isShortcutDown()) {
                switch (k) {
                    case N: dialogAddSong(); e.consume(); break;
                    case F: topBar.focusSearch(); e.consume(); break;
                    case DIGIT1: state.go(AppState.View.LIBRARY); e.consume(); break;
                    case DIGIT2: state.go(AppState.View.PLAYLISTS); e.consume(); break;
                    case DIGIT3: state.go(AppState.View.RECENT); e.consume(); break;
                    case DIGIT4: state.go(AppState.View.STATS); e.consume(); break;
                    case DIGIT5: state.go(AppState.View.SMART); e.consume(); break;
                    case Z:
                        if (!typing) { // inside a text box Ctrl+Z keeps undoing the text
                            if (state.canUndo.get()) state.undo(); else state.toast("Nothing to undo.", false);
                            e.consume();
                        }
                        break;
                    default: break;
                }
                return;
            }
            if (typing) return;
            if (k == KeyCode.SPACE) { state.togglePlayPause(); e.consume(); }
            else if (k == KeyCode.RIGHT) { state.next(); e.consume(); }
            else if (k == KeyCode.LEFT) { state.previous(); e.consume(); }
        });
    }

    private void dialogAddSong() {
        Dialogs.songForm(state, null);
    }

    // ---- screenshot mode (development tool) --------------------------------

    private String getSnapshotDir() {
        List<String> raw = getParameters().getRaw();
        int i = raw.indexOf("--snapshot");
        return (i + 1 < raw.size()) ? raw.get(i + 1) : "docs/screenshots";
    }

    private void runSnapshots(Scene scene, String dir) {
        new File(dir).mkdirs();
        List<Runnable> steps = new ArrayList<>();
        List<String> names = new ArrayList<>();

        // get something playing so the player bar and now-playing row look alive
        state.playPlaylist("Late Night Drive");
        state.next();
        state.elapsed.set(87);
        state.next();
        state.elapsed.set(64);
        state.previous();
        state.elapsed.set(92);

        steps.add(() -> state.go(AppState.View.LIBRARY));            names.add("1-library");
        steps.add(() -> state.go(AppState.View.PLAYLISTS));          names.add("2-playlists");
        steps.add(() -> state.openPlaylistDetail("Late Night Drive")); names.add("3-playlist-detail");
        steps.add(() -> {
            state.searchScope.set(service.SearchField.ALL);
            state.searchQuery.set("pop");
            state.go(AppState.View.SEARCH);
        });                                                           names.add("4-search");
        steps.add(() -> state.go(AppState.View.RECENT));             names.add("5-recent");
        steps.add(() -> state.go(AppState.View.STATS));              names.add("6-stats");
        steps.add(() -> { state.go(AppState.View.LIBRARY); Dialogs.songForm(state, null); }); names.add("7-add-song-dialog");
        steps.add(() -> { modal.close(); state.toast("Added \"Midnight City\" to the library.", true); state.go(AppState.View.LIBRARY); }); names.add("8-toast");
        steps.add(() -> { modal.close(); Dialogs.addSongsPicker(state, "Focus"); });  names.add("9-add-songs-picker");
        steps.add(() -> { modal.close(); state.createPlaylist("Road Trip"); state.openPlaylistDetail("Road Trip"); }); names.add("10-empty-playlist");
        steps.add(() -> {
            state.go(AppState.View.LIBRARY);
            Dialogs.songForm(state, null);
            javafx.scene.Node save = modal.lookup(".button-primary");
            if (save instanceof javafx.scene.control.Button) ((javafx.scene.control.Button) save).fire(); // submit empty form
        });                                                           names.add("11-validation-error");
        steps.add(() -> {
            modal.close();
            state.deletePlaylist("Late Night Drive");                 // this playlist is playing right now
            state.go(AppState.View.PLAYLISTS);
            System.out.println("CHECK player stopped after deleting playing playlist: " + (state.currentSong.get() == null));
        });                                                           names.add("12-after-delete-playing");

        steps.add(() -> {
            state.undo();                                              // bring the deleted playlist back
            state.go(AppState.View.PLAYLISTS);
        });                                                           names.add("13-undo-restored-playlist");
        steps.add(() -> {
            state.cycleRepeat();                                       // repeat all
            state.smartGenre.set("");
            state.smartKind.set(service.SmartKind.TOP_RATED);
            state.go(AppState.View.SMART);
        });                                                           names.add("14-smart-playlists");
        steps.add(() -> {
            state.deleteAllPlaylists();
            state.go(AppState.View.PLAYLISTS);
        });                                                           names.add("15-delete-all-playlists");
        runStep(scene, dir, steps, names, 0);
    }

    private void runStep(Scene scene, String dir, List<Runnable> steps, List<String> names, int i) {
        if (i >= steps.size()) { Platform.exit(); return; }
        steps.get(i).run();
        PauseTransition wait = new PauseTransition(Duration.millis(1400));
        wait.setOnFinished(e -> {
            WritableImage img = scene.snapshot(null);
            savePng(img, new File(dir, names.get(i) + ".png"));
            System.out.println("saved " + names.get(i));
            runStep(scene, dir, steps, names, i + 1);
        });
        wait.play();
    }

    private static void savePng(WritableImage img, File out) {
        int w = (int) img.getWidth(), h = (int) img.getHeight();
        BufferedImage bi = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        PixelReader pr = img.getPixelReader();
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) bi.setRGB(x, y, pr.getArgb(x, y));
        try {
            javax.imageio.ImageIO.write(bi, "png", out);
        } catch (Exception ex) {
            System.out.println("could not save " + out + ": " + ex.getMessage());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
