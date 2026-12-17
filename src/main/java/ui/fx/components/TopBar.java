package ui.fx.components;

import javafx.animation.PauseTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import service.SearchField;
import ui.fx.AppState;
import ui.fx.AppState.View;
import ui.fx.Dialogs;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;

/** Search box with scope chips, and the main "Add Song" button. */
public class TopBar extends HBox {

    private final AppState state;
    private final TextField search = new TextField();
    private final PauseTransition debounce = new PauseTransition(Duration.millis(150));

    public TopBar(AppState state) {
        this.state = state;
        setSpacing(14);
        setAlignment(Pos.CENTER_LEFT);
        setMinHeight(52);

        search.setPromptText("Search songs, artists, albums...   (Ctrl+F)");
        search.getStyleClass().add("search-field");
        search.setPrefWidth(400);
        search.setMaxWidth(400);

        StackPane searchBox = new StackPane(search);
        javafx.scene.Node mag = Icons.of(Icons.SEARCH, 20, "icon-dim");
        StackPane.setAlignment(mag, Pos.CENTER_LEFT);
        StackPane.setMargin(mag, new Insets(0, 0, 0, 16));
        Button clear = new Button();
        clear.setGraphic(Icons.of(Icons.CLOSE, 14, "icon-dim"));
        clear.getStyleClass().addAll("button-ghost", "button-icon");
        clear.setOnAction(e -> search.clear());
        clear.visibleProperty().bind(search.textProperty().isNotEmpty());
        StackPane.setAlignment(clear, Pos.CENTER_RIGHT);
        StackPane.setMargin(clear, new Insets(0, 6, 0, 0));
        searchBox.getChildren().addAll(mag, clear);
        searchBox.setMaxWidth(400);

        ToggleGroup scope = new ToggleGroup();
        HBox chips = new HBox(8);
        chips.setAlignment(Pos.CENTER_LEFT);
        for (SearchField f : SearchField.values()) {
            ToggleButton chip = new ToggleButton(f.label());
            chip.getStyleClass().add("chip");
            chip.setToggleGroup(scope);
            chip.setSelected(f == SearchField.ALL);
            chip.setOnAction(e -> {
                if (!chip.isSelected()) chip.setSelected(true);
                state.searchScope.set(f);
            });
            chips.getChildren().add(chip);
        }

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button add = new Button("  Add Song");
        add.setGraphic(Icons.of(Icons.ADD, 18, "icon-on-accent"));
        add.getStyleClass().add("button-primary");
        add.setOnAction(e -> Dialogs.songForm(state, null));
        Motion.pressFeedback(add);
        add.setTooltip(new javafx.scene.control.Tooltip("Add a song  (Ctrl+N)"));

        Button undo = new Button();
        undo.setGraphic(Icons.of(Icons.UNDO, 18));
        undo.getStyleClass().addAll("button-ghost", "button-icon");
        undo.visibleProperty().bind(state.canUndo);
        undo.managedProperty().bind(state.canUndo);
        javafx.scene.control.Tooltip undoTip = new javafx.scene.control.Tooltip();
        undo.setTooltip(undoTip);
        state.undoLabel.addListener((o, a, b) -> undoTip.setText("Undo: " + b + "  (Ctrl+Z)"));
        undoTip.setText("Undo  (Ctrl+Z)");
        undo.setOnAction(e -> state.undo());
        Motion.pressFeedback(undo);
        getChildren().addAll(searchBox, chips, spacer, undo, add);

        // Live search: wait 150 ms after the last keystroke.
        search.textProperty().addListener((o, a, text) -> {
            debounce.setOnFinished(e -> applySearch(text));
            debounce.playFromStart();
        });
        state.searchScope.addListener((o, a, b) -> { if (state.view.get() == View.SEARCH) state.version.set(state.version.get() + 1); });
    }

    private void applySearch(String text) {
        state.searchQuery.set(text.trim());
        if (!text.trim().isEmpty()) {
            if (state.view.get() != View.SEARCH) {
                state.viewBeforeSearch = state.view.get();
                state.view.set(View.SEARCH);
            }
        } else if (state.view.get() == View.SEARCH) {
            state.go(state.viewBeforeSearch);
        }
    }

    public void focusSearch() {
        search.requestFocus();
        search.selectAll();
    }

    public void clearSearch() {
        search.clear();
    }

    public boolean hasText() {
        return !search.getText().isEmpty();
    }
}
