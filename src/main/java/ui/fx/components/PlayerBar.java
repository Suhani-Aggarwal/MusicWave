package ui.fx.components;

import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import model.Song;
import service.PlaybackState;
import service.RepeatMode;
import ui.fx.AppState;
import ui.fx.theme.CoverArt;
import ui.fx.theme.Icons;
import ui.fx.theme.Motion;
import util.TimeFormat;

/** The floating glass player at the bottom: song info, transport controls, seek bar. */
public class PlayerBar extends GridPane {

    private final AppState state;
    private final StackPane coverHolder = new StackPane();
    private final Label title = new Label();
    private final Label artist = new Label();
    private final Label from = new Label();
    private final Button play = new Button();
    private final Label elapsed = new Label("0:00");
    private final Label total = new Label("0:00");
    private final SeekBar seek = new SeekBar();
    private final Label queue = new Label();
    private final Button repeat = new Button();

    public PlayerBar(AppState state) {
        this.state = state;
        getStyleClass().add("player-bar");
        setPadding(new Insets(14, 24, 14, 20));
        setMinHeight(92);
        setPrefHeight(92);
        setMaxHeight(92);
        setAlignment(Pos.CENTER);

        ColumnConstraints left = new ColumnConstraints();
        left.setPercentWidth(29);
        ColumnConstraints mid = new ColumnConstraints();
        mid.setPercentWidth(42);
        ColumnConstraints right = new ColumnConstraints();
        right.setPercentWidth(29);
        getColumnConstraints().addAll(left, mid, right);

        add(buildInfo(), 0, 0);
        add(buildCenter(), 1, 0);
        add(buildRight(), 2, 0);

        state.currentSong.addListener((o, a, b) -> update());
        state.playback.addListener((o, a, b) -> update());
        state.queueName.addListener((o, a, b) -> update());
        state.elapsed.addListener((o, a, b) -> updateTime());
        update();
    }

    private Node buildInfo() {
        title.getStyleClass().add("row-title");
        artist.getStyleClass().add("text-muted");
        from.getStyleClass().add("text-caption");
        title.setMaxWidth(Double.MAX_VALUE);
        VBox texts = new VBox(2, title, artist, from);
        texts.setAlignment(Pos.CENTER_LEFT);
        texts.setMinWidth(0);
        HBox box = new HBox(14, coverHolder, texts);
        box.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(texts, Priority.ALWAYS);
        return box;
    }

    private Node buildCenter() {
        Button shuffle = iconButton(Icons.SHUFFLE, 18, "Shuffle the queue");
        shuffle.setOnAction(e -> state.shuffleQueue());
        Button prev = iconButton(Icons.PREV, 22, "Previous  (\u2190)");
        prev.setOnAction(e -> state.previous());
        Button next = iconButton(Icons.NEXT, 22, "Next  (\u2192)");
        next.setOnAction(e -> state.next());
        play.getStyleClass().add("button-play");
        play.setOnAction(e -> state.togglePlayPause());
        Motion.pressFeedback(play);
        Motion.hoverScale(play, 1.07);

        repeat.getStyleClass().addAll("button-ghost", "button-icon");
        repeat.setOnAction(e -> state.cycleRepeat());
        Motion.pressFeedback(repeat);
        state.repeat.addListener((o, a, b) -> updateRepeat());
        updateRepeat();
        HBox controls = new HBox(14, shuffle, prev, play, next, repeat);
        controls.setAlignment(Pos.CENTER);

        elapsed.getStyleClass().add("text-caption");
        total.getStyleClass().add("text-caption");
        elapsed.setMinWidth(40);
        elapsed.setAlignment(Pos.CENTER_RIGHT);
        total.setMinWidth(40);
        seek.setOnSeek(state::seek);
        HBox.setHgrow(seek, Priority.ALWAYS);
        HBox timeline = new HBox(10, elapsed, seek, total);
        timeline.setAlignment(Pos.CENTER);

        VBox col = new VBox(6, controls, timeline);
        col.setAlignment(Pos.CENTER);
        col.setMaxWidth(560);
        StackPane wrap = new StackPane(col);
        return wrap;
    }

    private Node buildRight() {
        queue.getStyleClass().add("badge");
        HBox box = new HBox(10, Icons.of(Icons.QUEUE, 18, "icon-dim"), queue);
        box.setAlignment(Pos.CENTER_RIGHT);
        queue.visibleProperty().bind(Bindings.createBooleanBinding(
                () -> state.queueSize.get() > 0, state.queueSize));
        box.visibleProperty().bind(queue.visibleProperty());
        return box;
    }

    private Button iconButton(String path, double size, String tip) {
        Button b = new Button();
        b.setGraphic(Icons.of(path, size));
        b.getStyleClass().addAll("button-ghost", "button-icon");
        b.setTooltip(new Tooltip(tip));
        Motion.pressFeedback(b);
        return b;
    }

    private void updateRepeat() {
        RepeatMode m = state.repeat.get();
        repeat.setGraphic(Icons.of(m == RepeatMode.ONE ? Icons.REPEAT_ONE : Icons.REPEAT, 18));
        repeat.getStyleClass().remove("button-active");
        if (m != RepeatMode.OFF) repeat.getStyleClass().add("button-active");
        repeat.setTooltip(new Tooltip(m.label() + "  (click to change)"));
    }

    private void update() {
        Song s = state.currentSong.get();
        boolean playing = state.playback.get() == PlaybackState.PLAYING;
        play.setGraphic(Icons.of(playing ? Icons.PAUSE : Icons.PLAY, 24));
        play.setTooltip(new Tooltip(playing ? "Pause  (Space)" : "Play  (Space)"));
        if (s == null) {
            coverHolder.getChildren().setAll(CoverArt.mosaic(java.util.List.of(), 56));
            title.setText("Nothing playing");
            artist.setText("Pick a song or playlist to start");
            from.setText("");
            queue.setText("");
            total.setText("0:00");
            seek.setDisable(true);
        } else {
            coverHolder.getChildren().setAll(CoverArt.of(s, 56));
            title.setText(s.getTitle());
            artist.setText(s.getArtist() + "  \u00B7  " + s.getAlbum());
            from.setText("Playing from " + state.queueName.get());
            queue.setText(state.queueSize.get() + (state.queueSize.get() == 1 ? " song in queue" : " songs in queue"));
            total.setText(TimeFormat.mmss(s.getDuration()));
            seek.setDisable(false);
        }
        updateTime();
    }

    private void updateTime() {
        Song s = state.currentSong.get();
        if (s == null) {
            elapsed.setText("0:00");
            seek.progressProperty().set(0);
            return;
        }
        elapsed.setText(TimeFormat.mmss((int) state.elapsed.get()));
        seek.progressProperty().set(state.elapsed.get() / s.getDuration());
    }
}
