package ui.fx.components;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;

/** Small glass notifications that slide in at the bottom-right and fade away. */
public class ToastHost extends VBox {

    public ToastHost() {
        setSpacing(10);
        setAlignment(Pos.BOTTOM_RIGHT);
        setPickOnBounds(false);
        setMouseTransparent(true);
        setPadding(new Insets(0, 28, 128, 0));
    }

    public void show(String message, boolean success) {
        Label text = new Label(message);
        text.getStyleClass().add("text-body");
        text.setWrapText(true);
        text.setMaxWidth(340);
        HBox toast = new HBox(12, Icons.of(success ? Icons.STAR : Icons.CLOSE, 16,
                success ? "icon-success" : "icon-danger"), text);
        toast.setAlignment(Pos.CENTER_LEFT);
        toast.getStyleClass().addAll("toast", success ? "success" : "error");
        toast.setMaxWidth(420);
        getChildren().add(toast);
        if (getChildren().size() > 4) getChildren().remove(0);
        Motion.fadeSlideIn(toast, 0, 14, 220);

        PauseTransition wait = new PauseTransition(Duration.seconds(3));
        FadeTransition fade = new FadeTransition(Duration.millis(260), toast);
        fade.setToValue(0);
        SequentialTransition seq = new SequentialTransition(wait, fade);
        seq.setOnFinished(e -> getChildren().remove(toast));
        seq.play();
    }
}
