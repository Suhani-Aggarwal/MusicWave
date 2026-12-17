package ui.fx.components;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;
import ui.fx.theme.Motion;

/**
 * Shows dialogs on top of the app. When a dialog opens we take ONE snapshot of
 * the app behind it and blur it, which gives real frosted glass (a live
 * backdrop blur is not possible in JavaFX CSS). It is done once, not per frame.
 */
public class ModalHost extends StackPane {

    private final Node behind;
    private Node dialog;
    private Runnable onClose;

    public ModalHost(Node behind) {
        this.behind = behind;
        setVisible(false);
        setPickOnBounds(true);
    }

    public boolean isOpen() { return dialog != null; }

    public void show(Node card, Runnable onClose) {
        if (dialog != null) close();
        this.onClose = onClose;
        this.dialog = card;

        // 1) frosted snapshot of everything behind the dialog
        ImageView frosted = new ImageView();
        try {
            SnapshotParameters sp = new SnapshotParameters();
            WritableImage img = behind.snapshot(sp, null);
            frosted.setImage(img);
            frosted.setEffect(new GaussianBlur(28));
            frosted.setScaleX(1.06);
            frosted.setScaleY(1.06);
        } catch (Exception ignored) {
            // if snapshotting fails we simply fall back to the dark scrim
        }
        Pane scrim = new Pane();
        scrim.getStyleClass().add("modal-scrim");
        scrim.setOnMouseClicked(e -> close());

        StackPane layer = new StackPane(frosted, scrim, card);
        StackPane.setAlignment(card, Pos.CENTER);
        layer.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ESCAPE) { close(); e.consume(); }
        });
        getChildren().setAll(layer);
        setVisible(true);

        if (!Motion.REDUCED) {
            FadeTransition f = new FadeTransition(Duration.millis(200), layer);
            f.setFromValue(0);
            f.setToValue(1);
            card.setScaleX(0.95);
            card.setScaleY(0.95);
            ScaleTransition s = new ScaleTransition(Duration.millis(220), card);
            s.setToX(1);
            s.setToY(1);
            s.setInterpolator(Interpolator.EASE_OUT);
            new ParallelTransition(f, s).play();
        }
        card.applyCss();
        card.requestFocus();
        // focus the first text field if there is one
        Node first = card.lookup(".text-field");
        if (first != null) first.requestFocus();
    }

    public void close() {
        if (dialog == null) return;
        Runnable cb = onClose;
        dialog = null;
        onClose = null;
        Node layer = getChildren().isEmpty() ? null : getChildren().get(0);
        if (layer != null && !Motion.REDUCED) {
            FadeTransition f = new FadeTransition(Duration.millis(140), layer);
            f.setToValue(0);
            f.setOnFinished(e -> { getChildren().clear(); setVisible(false); });
            f.play();
        } else {
            getChildren().clear();
            setVisible(false);
        }
        if (cb != null) cb.run();
    }
}
