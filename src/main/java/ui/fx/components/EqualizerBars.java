package ui.fx.components;

import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import ui.fx.theme.Motion;

/** Three bouncing bars shown on the row of the song that is playing. */
public class EqualizerBars extends HBox {

    private final Rectangle[] bars = new Rectangle[3];
    private Timeline timeline;

    public EqualizerBars() {
        super(3);
        setAlignment(Pos.BOTTOM_CENTER);
        setMinSize(18, 16);
        setPrefSize(18, 16);
        setMaxSize(18, 16);
        setMouseTransparent(true);
        for (int i = 0; i < bars.length; i++) {
            Rectangle r = new Rectangle(4, 6 + i * 3);
            r.setArcWidth(3);
            r.setArcHeight(3);
            r.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                    new Stop(0, Color.web("#22D3EE")), new Stop(1, Color.web("#8B5CF6"))));
            bars[i] = r;
        }
        getChildren().addAll(bars);
    }

    /** Animate only while music is actually playing; otherwise hold still. */
    public void setActive(boolean active) {
        if (Motion.REDUCED) active = false;
        if (active) {
            if (timeline == null) {
                timeline = new Timeline();
                double[][] heights = {{5, 15, 8, 13, 5}, {13, 6, 15, 7, 13}, {8, 14, 5, 15, 8}};
                for (int i = 0; i < bars.length; i++) {
                    for (int k = 0; k < heights[i].length; k++) {
                        timeline.getKeyFrames().add(new KeyFrame(Duration.millis(k * 260),
                                new KeyValue(bars[i].heightProperty(), heights[i][k], Interpolator.EASE_BOTH)));
                    }
                }
                timeline.setCycleCount(Animation.INDEFINITE);
            }
            timeline.play();
        } else if (timeline != null) {
            timeline.pause();
        }
    }
}
