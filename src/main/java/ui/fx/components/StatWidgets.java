package ui.fx.components;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;
import javafx.util.Duration;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;

/** Small building blocks for the statistics screen. */
public final class StatWidgets {

    private StatWidgets() { }

    /** A glass card with an icon bubble, a big value and a label. */
    public static VBox statCard(String iconPath, String label, String value, String detail) {
        StackPane bubble = new StackPane(Icons.of(iconPath, 20, "icon-accent"));
        bubble.getStyleClass().add("stat-bubble");
        bubble.setMinSize(40, 40);
        bubble.setMaxSize(40, 40);
        Label v = new Label(value);
        v.getStyleClass().add(value.length() > 9 ? "stat-value-sm" : "stat-value");
        v.setWrapText(true);
        v.setMaxWidth(Double.MAX_VALUE);
        Label l = new Label(label);
        l.getStyleClass().add("stat-label");
        VBox box = new VBox(10, bubble, v, l);
        if (detail != null) {
            Label d = new Label(detail);
            d.getStyleClass().add("text-caption");
            d.setWrapText(true);
            box.getChildren().add(d);
        }
        box.getStyleClass().add("glass-card");
        box.setPadding(new Insets(20));
        box.setAlignment(Pos.TOP_LEFT);
        return box;
    }

    /** A label, an animated gradient bar and a number, in one row. */
    public static HBox barRow(String label, String valueText, double fraction, boolean animate) {
        Label l = new Label(label);
        l.getStyleClass().add("text-body");
        l.setMinWidth(110);
        l.setPrefWidth(130);
        l.setMaxWidth(130);

        DoubleProperty progress = new SimpleDoubleProperty(animate && !Motion.REDUCED ? 0 : fraction);
        Pane track = new Pane();
        track.setMinHeight(10);
        track.setPrefHeight(10);
        Rectangle back = new Rectangle();
        back.setHeight(10);
        back.setArcWidth(10);
        back.setArcHeight(10);
        back.setFill(Color.web("#ffffff", 0.10));
        Rectangle fill = new Rectangle();
        fill.setHeight(10);
        fill.setArcWidth(10);
        fill.setArcHeight(10);
        fill.setFill(new LinearGradient(0, 0, 1, 0, true, CycleMethod.NO_CYCLE,
                new Stop(0, Color.web("#8B5CF6")), new Stop(1, Color.web("#22D3EE"))));
        track.getChildren().addAll(back, fill);
        Runnable relayout = () -> {
            back.setWidth(track.getWidth());
            fill.setWidth(Math.max(10, track.getWidth() * progress.get()));
        };
        track.widthProperty().addListener((o, a, b) -> relayout.run());
        progress.addListener((o, a, b) -> relayout.run());
        if (animate && !Motion.REDUCED) {
            new Timeline(new KeyFrame(Duration.millis(700),
                    new KeyValue(progress, fraction, Interpolator.EASE_OUT))).play();
        }

        Label v = new Label(valueText);
        v.getStyleClass().add("text-muted");
        v.setMinWidth(56);
        v.setAlignment(Pos.CENTER_RIGHT);
        HBox row = new HBox(14, l, track, v);
        row.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(track, Priority.ALWAYS);
        return row;
    }
}
