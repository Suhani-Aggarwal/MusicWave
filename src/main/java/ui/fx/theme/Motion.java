package ui.fx.theme;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.scene.Node;
import javafx.util.Duration;

/** All animation helpers in one place so the whole app moves consistently. */
public final class Motion {

    private Motion() { }

    /** Set with -Dmusicwave.reducemotion=true to turn decorative animation off. */
    public static final boolean REDUCED = Boolean.getBoolean("musicwave.reducemotion");

    /** Fade in while sliding up a few pixels. */
    public static void fadeSlideIn(Node n, double delayMs, double dy, double ms) {
        if (REDUCED) { n.setOpacity(1); n.setTranslateY(0); return; }
        n.setOpacity(0);
        n.setTranslateY(dy);
        FadeTransition f = new FadeTransition(Duration.millis(ms), n);
        f.setToValue(1);
        TranslateTransition t = new TranslateTransition(Duration.millis(ms), n);
        t.setToY(0);
        t.setInterpolator(Interpolator.EASE_OUT);
        ParallelTransition p = new ParallelTransition(f, t);
        p.setDelay(Duration.millis(delayMs));
        p.play();
    }

    /** Gentle grow on hover. */
    public static void hoverScale(Node n, double to) {
        if (REDUCED) return;
        n.hoverProperty().addListener((o, was, is) -> {
            ScaleTransition s = new ScaleTransition(Duration.millis(160), n);
            s.setToX(is ? to : 1);
            s.setToY(is ? to : 1);
            s.setInterpolator(Interpolator.EASE_OUT);
            s.play();
        });
    }

    /** Small "squish" while pressed. */
    public static void pressFeedback(Node n) {
        if (REDUCED) return;
        n.pressedProperty().addListener((o, was, is) -> {
            ScaleTransition s = new ScaleTransition(Duration.millis(is ? 90 : 140), n);
            s.setToX(is ? 0.95 : 1);
            s.setToY(is ? 0.95 : 1);
            s.play();
        });
    }
}
