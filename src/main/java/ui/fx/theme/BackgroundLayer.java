package ui.fx.theme;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.ImagePattern;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;

import java.util.Random;

/**
 * The glowing backdrop that makes the glass panels look like glass.
 * JavaFX cannot blur "what is behind" a panel, so instead we paint soft
 * radial-gradient orbs (cheap to animate) and add film grain on top.
 */
public class BackgroundLayer extends Pane {

    private static class Orb {
        final Circle circle;
        final double fx, fy;
        final Color base;
        final double alpha;
        final ObjectProperty<Color> color;

        Orb(double fx, double fy, double radius, Color base, double alpha) {
            this.fx = fx;
            this.fy = fy;
            this.base = base;
            this.alpha = alpha;
            this.circle = new Circle(radius);
            this.color = new SimpleObjectProperty<>(base);
            this.circle.setMouseTransparent(true);
            this.color.addListener((o, a, c) -> circle.setFill(gradient(c, alpha)));
            circle.setFill(gradient(base, alpha));
        }
    }

    private final Rectangle base = new Rectangle();
    private final Rectangle vignette = new Rectangle();
    private final Rectangle grain = new Rectangle();
    private final Orb[] orbs;
    private Timeline shift;

    public BackgroundLayer() {
        setMouseTransparent(true);
        // Orbs drift past the window edge; clip so the layer is exactly window-sized.
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
        base.setFill(new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#0B0B1E")), new Stop(0.5, Color.web("#120A2A")),
                new Stop(1, Color.web("#07101F"))));

        orbs = new Orb[] {
            new Orb(0.14, 0.18, 460, Color.web("#7C3AED"), 0.80),
            new Orb(0.88, 0.12, 400, Color.web("#06B6D4"), 0.62),
            new Orb(0.80, 0.90, 480, Color.web("#EC4899"), 0.62),
            new Orb(0.20, 0.92, 400, Color.web("#4F46E5"), 0.58),
        };

        vignette.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.75, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.TRANSPARENT), new Stop(1, Color.web("#000000", 0.38))));
        grain.setFill(new ImagePattern(makeNoise(), 0, 0, 128, 128, false));

        getChildren().add(base);
        for (Orb o : orbs) getChildren().add(o.circle);
        getChildren().addAll(vignette, grain);
        vignette.setMouseTransparent(true);
        grain.setMouseTransparent(true);

        startDrift();
    }

    /** Slow, endless wandering of each orb. */
    private void startDrift() {
        if (Motion.REDUCED) return;
        double[][] drift = {{120, 80, 34}, {-140, 110, 41}, {-100, -120, 46}, {130, -90, 28}};
        for (int i = 0; i < orbs.length; i++) {
            TranslateTransition t = new TranslateTransition(Duration.seconds(drift[i][2]), orbs[i].circle);
            t.setByX(drift[i][0]);
            t.setByY(drift[i][1]);
            t.setAutoReverse(true);
            t.setCycleCount(Timeline.INDEFINITE);
            t.setInterpolator(Interpolator.EASE_BOTH);
            t.play();
        }
    }

    /** Tints the orbs toward the colours of the song that is playing. */
    public void setAccent(Color a, Color b) {
        retint(a, b);
    }

    public void clearAccent() {
        retint(null, null);
    }

    private void retint(Color a, Color b) {
        if (shift != null) shift.stop();
        Color[] targets = new Color[orbs.length];
        for (int i = 0; i < orbs.length; i++) {
            Color from = orbs[i].base;
            if (a == null) targets[i] = from;
            else if (i == 0) targets[i] = from.interpolate(a, 0.65);
            else if (i == 2) targets[i] = from.interpolate(b, 0.65);
            else if (i == 1) targets[i] = from.interpolate(a.interpolate(b, 0.5), 0.35);
            else targets[i] = from.interpolate(b, 0.30);
        }
        shift = new Timeline();
        for (int i = 0; i < orbs.length; i++) {
            shift.getKeyFrames().add(new KeyFrame(Duration.millis(Motion.REDUCED ? 1 : 900),
                    new KeyValue(orbs[i].color, targets[i], Interpolator.EASE_BOTH)));
        }
        shift.play();
    }

    private static RadialGradient gradient(Color c, double alpha) {
        return new RadialGradient(0, 0, 0.5, 0.5, 0.5, true, CycleMethod.NO_CYCLE,
                new Stop(0, withAlpha(c, alpha)),
                new Stop(0.45, withAlpha(c, alpha * 0.45)),
                new Stop(1, withAlpha(c, 0)));
    }

    private static Color withAlpha(Color c, double a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), a);
    }

    /** Tiny random-grey texture, tiled over the whole window for a frosted-glass grain. */
    private static WritableImage makeNoise() {
        WritableImage img = new WritableImage(128, 128);
        Random r = new Random(42);
        for (int y = 0; y < 128; y++) {
            for (int x = 0; x < 128; x++) {
                int g = 90 + r.nextInt(166);
                int a = 6 + r.nextInt(8);
                img.getPixelWriter().setArgb(x, y, (a << 24) | (g << 16) | (g << 8) | g);
            }
        }
        return img;
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth(), h = getHeight();
        base.setWidth(w);
        base.setHeight(h);
        vignette.setWidth(w);
        vignette.setHeight(h);
        grain.setWidth(w);
        grain.setHeight(h);
        for (Orb o : orbs) {
            o.circle.setCenterX(w * o.fx);
            o.circle.setCenterY(h * o.fy);
        }
    }
}
