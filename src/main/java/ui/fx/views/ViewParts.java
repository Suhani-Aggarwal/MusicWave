package ui.fx.views;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/** Shared layout pieces used by several screens. */
final class ViewParts {

    private ViewParts() { }

    /** Big title with a muted line under it on the left, actions on the right. */
    static HBox header(Label title, Label meta, Node... actions) {
        title.getStyleClass().add("text-display");
        meta.getStyleClass().add("text-muted");
        VBox left = new VBox(4, title, meta);
        left.setAlignment(Pos.CENTER_LEFT);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox right = new HBox(10, actions);
        right.setAlignment(Pos.CENTER_RIGHT);
        HBox row = new HBox(16, left, spacer, right);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(0, 0, 6, 0));
        return row;
    }
}
