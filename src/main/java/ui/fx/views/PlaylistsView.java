package ui.fx.views;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import model.Playlist;
import ui.fx.AppState;
import ui.fx.Dialogs;
import ui.fx.components.PlaylistCard;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;

/** A grid of playlist cards plus a "new playlist" tile. */
public class PlaylistsView extends VBox {

    private final AppState state;
    private final Label meta = new Label();
    private final Button deleteAll = new Button("  Delete all");
    private final FlowPane grid = new FlowPane(20, 20);
    private String lastSignature = "";

    public PlaylistsView(AppState state) {
        this.state = state;
        setSpacing(18);
        Button create = new Button("  New playlist");
        create.setGraphic(Icons.of(Icons.ADD, 18, "icon-on-accent"));
        create.getStyleClass().add("button-primary");
        create.setOnAction(e -> promptCreate());

        grid.setPadding(new Insets(6, 6, 24, 6));
        ScrollPane scroll = new ScrollPane(grid);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        VBox.setVgrow(scroll, Priority.ALWAYS);

        deleteAll.setGraphic(Icons.of(Icons.DELETE, 18));
        deleteAll.getStyleClass().add("button-danger");
        deleteAll.setOnAction(e -> Dialogs.confirm(state, "Delete all playlists?",
                "All " + state.playlists.size() + " playlists will be deleted. Your songs stay in the library. "
                        + "You can undo this with Ctrl+Z.",
                "Delete all", true, state::deleteAllPlaylists));
        getChildren().addAll(ViewParts.header(new Label("Playlists"), meta, deleteAll, create), scroll);
        state.version.addListener((o, a, b) -> update(false));
        state.view.addListener((o, a, b) -> { if (b == AppState.View.PLAYLISTS) update(true); });
        update(true);
    }

    private void promptCreate() {
        Dialogs.promptPlaylistName(state, "New playlist", "", "Create", state::createPlaylist);
    }

    private void update(boolean animate) {
        StringBuilder sig = new StringBuilder();
        for (Playlist p : state.playlists) {
            sig.append(p.getPlaylistName()).append(':');
            p.getSongs().forEach(s -> sig.append(s.getSongId()).append(','));
            sig.append(';');
        }
        if (!animate && sig.toString().equals(lastSignature)) return;
        lastSignature = sig.toString();

        int n = state.playlists.size();
        meta.setText(n + (n == 1 ? " playlist" : " playlists"));
        deleteAll.setDisable(n == 0);
        grid.getChildren().clear();
        int i = 0;
        for (Playlist p : state.playlists) {
            PlaylistCard card = new PlaylistCard(state, p);
            grid.getChildren().add(card);
            if (animate) Motion.fadeSlideIn(card, Math.min(i, 10) * 28, 10, 260);
            i++;
        }
        VBox tile = new VBox(10, Icons.of(Icons.ADD, 34, "icon-dim"), new Label("New playlist"));
        tile.getStyleClass().add("new-tile");
        tile.setAlignment(Pos.CENTER);
        tile.setMinSize(PlaylistCard.WIDTH, 268);
        tile.setPrefSize(PlaylistCard.WIDTH, 268);
        tile.setOnMouseClicked(e -> promptCreate());
        grid.getChildren().add(tile);
        if (animate) Motion.fadeSlideIn(tile, Math.min(i, 10) * 28, 10, 260);
    }
}
