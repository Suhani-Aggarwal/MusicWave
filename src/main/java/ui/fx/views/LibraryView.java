package ui.fx.views;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Song;
import service.SortKey;
import ui.fx.AppState;
import ui.fx.Dialogs;
import ui.fx.components.EmptyState;
import ui.fx.components.SongList;
import ui.fx.theme.Icons;
import util.TimeFormat;

import java.util.ArrayList;

/** The whole music library with sort chips. */
public class LibraryView extends VBox {

    private final AppState state;
    private final Label meta = new Label();
    private final SongList list;
    private final StackPane body = new StackPane();
    private final EmptyState empty;
    private final Button direction = new Button();

    public LibraryView(AppState state) {
        this.state = state;
        setSpacing(18);
        list = new SongList(state, SongList.Kind.LIBRARY);
        empty = new EmptyState(Icons.LIBRARY, "Your library is empty",
                "Add your first song and it will show up here.", "Add a song",
                () -> Dialogs.songForm(state, null));

        Button playAll = new Button("  Play all");
        playAll.setGraphic(Icons.of(Icons.PLAY, 18, "icon-on-accent"));
        playAll.getStyleClass().add("button-primary");
        playAll.setOnAction(e -> {
            if (!state.songs.isEmpty()) state.playSongInList("Library", new ArrayList<>(state.songs), state.songs.get(0));
        });

        ToggleGroup group = new ToggleGroup();
        HBox chips = new HBox(8);
        chips.setAlignment(Pos.CENTER_LEFT);
        Label sortLabel = new Label("Sort by");
        sortLabel.getStyleClass().add("text-caption");
        chips.getChildren().add(sortLabel);
        for (SortKey k : SortKey.values()) {
            ToggleButton chip = new ToggleButton(k.label());
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(group);
            chip.setSelected(k == state.sortKey.get());
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                state.sortKey.set(k);
                state.sortAscending.set(k != SortKey.PLAY_COUNT); // "most played" starts with the biggest
                state.refresh();
                updateDirectionIcon();
            });
            chips.getChildren().add(chip);
        }
        direction.getStyleClass().addAll("button-ghost", "button-icon");
        direction.setOnAction(e -> { state.sortAscending.set(!state.sortAscending.get()); state.refresh(); updateDirectionIcon(); });
        direction.setTooltip(new Tooltip("Reverse the order"));
        chips.getChildren().add(direction);
        updateDirectionIcon();

        HBox top = ViewParts.header(new Label("Your Library"), meta, playAll);
        getChildren().addAll(top, chips, body);
        VBox.setVgrow(body, Priority.ALWAYS);

        state.version.addListener((o, a, b) -> update());
        update();
    }

    private void updateDirectionIcon() {
        direction.setGraphic(Icons.of(state.sortAscending.get() ? Icons.ARROW_UP : Icons.ARROW_DOWN, 18, "icon-dim"));
    }

    private void update() {
        int total = 0;
        for (Song s : state.songs) total += s.getDuration();
        meta.setText(state.songs.size() + (state.songs.size() == 1 ? " song" : " songs") + "  \u00B7  " + TimeFormat.human(total));
        list.setSongs(state.songs);
        boolean isEmpty = state.songs.isEmpty();
        if (isEmpty && !body.getChildren().contains(empty)) body.getChildren().setAll(empty);
        if (!isEmpty && !body.getChildren().contains(list)) body.getChildren().setAll(list);
    }
}
