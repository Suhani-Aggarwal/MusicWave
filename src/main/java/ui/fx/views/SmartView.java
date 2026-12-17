package ui.fx.views;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Song;
import service.SmartKind;
import ui.fx.AppState;
import ui.fx.components.EmptyState;
import ui.fx.components.SongList;
import ui.fx.theme.Icons;
import util.TimeFormat;

import java.util.List;

/**
 * Smart playlists: lists that fill themselves from the library (most played, favourites, top rated,
 * quick tracks, not played yet, newly added, and one per genre). Nothing is stored; they are
 * recalculated whenever the data changes.
 */
public class SmartView extends VBox {
    private final AppState state;
    private final Label meta = new Label();
    private final Label description = new Label();
    private final FlowPane chips = new FlowPane(8, 8);
    private final FlowPane genreChips = new FlowPane(8, 8);
    private final SongList list;
    private final StackPane body = new StackPane();
    private final Button playAll = new Button("  Play all");
    private final ToggleGroup group = new ToggleGroup();
    private String lastGenres = "\u0000";
    private boolean updating;

    public SmartView(AppState state) {
        this.state = state;
        setSpacing(14);
        list = new SongList(state, SongList.Kind.SMART);

        playAll.setGraphic(Icons.of(Icons.PLAY, 18, "icon-on-accent"));
        playAll.getStyleClass().add("button-primary");
        playAll.setOnAction(e -> {
            List<Song> songs = state.smartSongs();
            if (!songs.isEmpty()) state.playSongInList("Smart: " + state.smartTitle(), songs, songs.get(0));
        });

        Label kinds = new Label("MIXES");
        kinds.getStyleClass().add("caption-label");
        for (SmartKind k : SmartKind.values()) {
            ToggleButton chip = new ToggleButton(k.label());
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(group);
            chip.setUserData(k);
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                state.smartGenre.set("");
                state.smartKind.set(k);
                update();
            });
            chips.getChildren().add(chip);
        }
        Label genres = new Label("GENRES");
        genres.getStyleClass().add("caption-label");
        description.getStyleClass().add("text-muted");
        description.setPadding(new Insets(2, 0, 0, 2));

        getChildren().addAll(ViewParts.header(new Label("Smart Playlists"), meta, playAll),
                kinds, chips, genres, genreChips, description, body);
        VBox.setVgrow(body, Priority.ALWAYS);
        state.version.addListener((o, a, b) -> update());
        state.view.addListener((o, a, b) -> { if (b == AppState.View.SMART) update(); });
        update();
    }

    private void rebuildGenreChips() {
        List<String> genres = state.service().genres();
        String sig = String.join("|", genres);
        if (sig.equals(lastGenres)) return;
        lastGenres = sig;
        genreChips.getChildren().clear();
        for (String g : genres) {
            ToggleButton chip = new ToggleButton(g);
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(group);
            chip.setUserData(g);
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                state.smartGenre.set(g);
                update();
            });
            genreChips.getChildren().add(chip);
        }
        if (genres.isEmpty()) {
            Label none = new Label("Add songs to see genre mixes");
            none.getStyleClass().add("text-caption");
            genreChips.getChildren().add(none);
        }
    }

    private void syncSelection() {
        updating = true;
        String genre = state.smartGenre.get();
        for (var node : List.copyOf(chips.getChildren())) selectIfMatch(node, genre.isEmpty() ? state.smartKind.get() : null);
        for (var node : List.copyOf(genreChips.getChildren())) selectIfMatch(node, genre.isEmpty() ? null : genre);
        updating = false;
    }

    private void selectIfMatch(javafx.scene.Node node, Object wanted) {
        if (node instanceof ToggleButton) {
            ToggleButton t = (ToggleButton) node;
            t.setSelected(wanted != null && wanted.equals(t.getUserData()));
        }
    }

    private void update() {
        if (updating) return;
        rebuildGenreChips();
        // a genre that no longer exists (its songs were deleted) falls back to a normal mix
        if (!state.smartGenre.get().isEmpty() && !state.service().genres().contains(state.smartGenre.get())) {
            state.smartGenre.set("");
        }
        syncSelection();

        List<Song> songs = state.smartSongs();
        int total = 0;
        for (Song s : songs) total += s.getDuration();
        meta.setText(state.smartTitle() + "  \u00B7  " + songs.size() + (songs.size() == 1 ? " song" : " songs")
                + (songs.isEmpty() ? "" : "  \u00B7  " + TimeFormat.human(total)));
        description.setText(state.smartGenre.get().isEmpty()
                ? state.smartKind.get().description()
                : "Every song of the genre " + state.smartGenre.get() + ", A to Z");
        playAll.setDisable(songs.isEmpty());
        list.setSongs(songs);
        if (songs.isEmpty()) {
            body.getChildren().setAll(new EmptyState(Icons.SPARKLE, "Nothing here yet", emptyHint(), null, null));
        } else if (!body.getChildren().contains(list)) {
            body.getChildren().setAll(list);
        }
    }

    private String emptyHint() {
        if (!state.smartGenre.get().isEmpty()) return "There are no songs of this genre.";
        switch (state.smartKind.get()) {
            case FAVOURITES:   return "Tap the heart next to a song to add it here.";
            case TOP_RATED:    return "Rate songs 4 or 5 stars and they will appear here.";
            case MOST_PLAYED:  return "Play some songs and your most played ones will show up.";
            case NEVER_PLAYED: return "You have played every song at least once.";
            case QUICK:        return "No song is 3 minutes or shorter.";
            default:           return "Add songs to your library first.";
        }
    }
}
