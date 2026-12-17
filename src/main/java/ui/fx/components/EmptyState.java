package ui.fx.components;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;

/** Friendly placeholder for screens with nothing to show yet. */
public class EmptyState extends VBox {

    public EmptyState(String iconPath, String title, String hint, String buttonText, Runnable onClick) {
        super(14);
        setAlignment(Pos.CENTER);
        setPadding(new javafx.geometry.Insets(40));

        StackPane badge = new StackPane(Icons.of(iconPath, 38, "icon-dim"));
        badge.getStyleClass().add("empty-badge");
        badge.setMinSize(96, 96);
        badge.setMaxSize(96, 96);

        Label t = new Label(title);
        t.getStyleClass().add("text-title");
        Label h = new Label(hint);
        h.getStyleClass().add("text-muted");
        h.setWrapText(true);
        h.setMaxWidth(380);
        h.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        getChildren().addAll(badge, t, h);

        if (buttonText != null) {
            Button b = new Button(buttonText);
            b.getStyleClass().add("button-primary");
            b.setOnAction(e -> onClick.run());
            Motion.pressFeedback(b);
            getChildren().add(b);
        }
        Motion.fadeSlideIn(this, 0, 10, 300);
    }
}
