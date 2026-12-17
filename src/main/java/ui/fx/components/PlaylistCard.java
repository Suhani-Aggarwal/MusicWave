package ui.fx.components;

import javafx.animation.FadeTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import model.Playlist;
import ui.fx.AppState;
import ui.fx.Dialogs;
import ui.fx.theme.CoverArt;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;
import util.TimeFormat;

/** A clickable glass card for one playlist (mosaic cover, name, size, hover play button). */
public class PlaylistCard extends VBox {

    public static final double WIDTH = 212;

    public PlaylistCard(AppState state, Playlist p) {
        super(12);
        getStyleClass().addAll("glass-card", "glass-card-interactive");
        setPadding(new Insets(16));
        setMinWidth(WIDTH);
        setPrefWidth(WIDTH);
        setMaxWidth(WIDTH);

        Button fab = new Button();
        fab.setGraphic(Icons.of(Icons.PLAY, 24, "icon-on-accent"));
        fab.getStyleClass().add("button-fab");
        fab.setOpacity(0);
        fab.setTranslateY(10);
        fab.setDisable(p.getSongCount() == 0);
        fab.setOnAction(e -> state.playPlaylist(p.getPlaylistName()));
        fab.setTooltip(new javafx.scene.control.Tooltip("Play"));
        StackPane cover = new StackPane(CoverArt.mosaic(p.getSongs(), WIDTH - 32), fab);
        StackPane.setAlignment(fab, Pos.BOTTOM_RIGHT);
        StackPane.setMargin(fab, new Insets(0, 10, 10, 0));

        Label name = new Label(p.getPlaylistName());
        name.getStyleClass().add("text-subtitle");
        name.setMaxWidth(WIDTH - 32);
        String meta = p.getSongCount() + (p.getSongCount() == 1 ? " song" : " songs")
                + (p.getSongCount() > 0 ? "  \u00B7  " + TimeFormat.human(p.getTotalDuration()) : "");
        Label info = new Label(meta);
        info.getStyleClass().add("text-muted");
        getChildren().addAll(cover, new VBox(3, name, info));

        hoverProperty().addListener((o, a, hovered) -> {
            FadeTransition f = new FadeTransition(Duration.millis(160), fab);
            f.setToValue(hovered && !fab.isDisabled() ? 1 : 0);
            TranslateTransition t = new TranslateTransition(Duration.millis(180), fab);
            t.setToY(hovered ? 0 : 10);
            f.play();
            t.play();
        });
        Motion.hoverScale(this, 1.025);
        setOnMouseClicked(e -> {
            if (e.getButton() == javafx.scene.input.MouseButton.PRIMARY) state.openPlaylistDetail(p.getPlaylistName());
        });

        ContextMenu menu = new ContextMenu();
        MenuItem open = new MenuItem("Open");
        open.setOnAction(e -> state.openPlaylistDetail(p.getPlaylistName()));
        MenuItem play = new MenuItem("Play");
        play.setDisable(p.getSongCount() == 0);
        play.setOnAction(e -> state.playPlaylist(p.getPlaylistName()));
        MenuItem rename = new MenuItem("Rename");
        rename.setOnAction(e -> Dialogs.promptPlaylistName(state, "Rename playlist", p.getPlaylistName(),
                "Rename", n -> state.renamePlaylist(p.getPlaylistName(), n)));
        MenuItem del = new MenuItem("Delete");
        del.setOnAction(e -> Dialogs.confirm(state, "Delete playlist?",
                "\"" + p.getPlaylistName() + "\" will be deleted. Your songs stay in the library.",
                "Delete", true, () -> state.deletePlaylist(p.getPlaylistName())));
        menu.getItems().addAll(open, play, rename, new SeparatorMenuItem(), del);
        setOnContextMenuRequested(e -> { menu.show(this, e.getScreenX(), e.getScreenY()); e.consume(); });
    }
}
