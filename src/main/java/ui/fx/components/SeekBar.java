package ui.fx.components;

import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Cursor;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Rectangle;

import java.util.function.DoubleConsumer;

/** A custom progress/seek slider: glass track, gradient fill and a glowing thumb on hover. */
public class SeekBar extends Pane {

    private static final double TRACK_H = 5;

    private final Rectangle track = new Rectangle();
    private final Rectangle fill = new Rectangle();
    private final Circle thumb = new Circle(6.5, Color.WHITE);
    private final DoubleProperty progress = new SimpleDoubleProperty(0);
    private DoubleConsumer onSeek = f -> { };
    private boolean dragging;

    public SeekBar() {
        setMinHeight(18);
        setPrefHeight(18);
        setMaxHeight(18);
        setCursor(Cursor.HAND);
        track.setFill(Color.web("#ffffff", 0.16));
        track.setArcWidth(TRACK_H);
        track.setArcHeight(TRACK_H);
        track.setHeight(TRACK_H);
        fill.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#8B5CF6")), new Stop(1, Color.web("#22D3EE"))));
        fill.setArcWidth(TRACK_H);
        fill.setArcHeight(TRACK_H);
        fill.setHeight(TRACK_H);
        thumb.setEffect(new javafx.scene.effect.DropShadow(10, Color.web("#22D3EE", 0.7)));
        thumb.setOpacity(0);
        getChildren().addAll(track, fill, thumb);

        progress.addListener((o, a, b) -> requestLayout());
        hoverProperty().addListener((o, a, hovered) -> thumb.setOpacity(hovered || dragging ? 1 : 0));
        setOnMousePressed(e -> { dragging = true; seekTo(e.getX()); });
        setOnMouseDragged(e -> seekTo(e.getX()));
        setOnMouseReleased(e -> { dragging = false; thumb.setOpacity(isHover() ? 1 : 0); });
    }

    public DoubleProperty progressProperty() { return progress; }

    public void setOnSeek(DoubleConsumer c) { this.onSeek = c; }

    private void seekTo(double x) {
        double f = Math.max(0, Math.min(1, x / Math.max(1, getWidth())));
        progress.set(f);
        onSeek.accept(f);
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double y = (getHeight() - TRACK_H) / 2;
        track.setY(y);
        track.setWidth(w);
        fill.setY(y);
        fill.setWidth(Math.max(0, w * progress.get()));
        thumb.setCenterX(w * progress.get());
        thumb.setCenterY(getHeight() / 2);
    }
}
