package ui.fx;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import model.OperationResult;
import model.Song;
import ui.fx.theme.CoverArt;
import util.TimeFormat;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** All the pop-up dialogs. Each one is a frosted glass card shown by the ModalHost. */
public final class Dialogs {

    private Dialogs() { }

    // ---- building blocks ----------------------------------------------------

    private static VBox card(double width, String title, String subtitle) {
        VBox card = new VBox(18);
        card.getStyleClass().add("glass-modal");
        card.setPadding(new Insets(28));
        card.setMaxWidth(width);
        card.setPrefWidth(width);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        Label t = new Label(title);
        t.getStyleClass().add("text-title");
        VBox head = new VBox(4, t);
        if (subtitle != null) {
            Label s = new Label(subtitle);
            s.getStyleClass().add("text-muted");
            s.setWrapText(true);
            head.getChildren().add(s);
        }
        card.getChildren().add(head);
        return card;
    }

    private static VBox field(String label, TextField tf) {
        Label l = new Label(label);
        l.getStyleClass().add("text-caption");
        return new VBox(6, l, tf);
    }

    private static Label errorLabel() {
        Label e = new Label();
        e.getStyleClass().add("error-text");
        e.setWrapText(true);
        e.setManaged(false);
        e.setVisible(false);
        return e;
    }

    private static void showError(Label e, String msg) {
        e.setText(msg);
        e.setManaged(true);
        e.setVisible(true);
    }

    private static HBox buttons(Button cancel, Button confirm) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(10, spacer, cancel, confirm);
        row.setAlignment(Pos.CENTER_RIGHT);
        return row;
    }

    private static Button cancelButton(AppState state) {
        Button b = new Button("Cancel");
        b.getStyleClass().add("button-ghost");
        b.setOnAction(e -> state.modal().close());
        return b;
    }

    // ---- add / edit song ----------------------------------------------------

    /** Pass null to add a new song, or an existing song to edit it. */
    public static void songForm(AppState state, Song existing) {
        boolean editing = existing != null;
        VBox card = card(610, editing ? "Edit song" : "Add a song",
                editing ? "Change the details below." : "It will appear in your library right away.");

        TextField title = new TextField(editing ? existing.getTitle() : "");
        title.setPromptText("Song title");
        TextField artist = new TextField(editing ? existing.getArtist() : "");
        artist.setPromptText("Artist name");
        TextField album = new TextField(editing && !existing.getAlbum().equals("Unknown Album") ? existing.getAlbum() : "");
        album.setPromptText("Album (optional)");
        TextField genre = new TextField(editing && !existing.getGenre().equals("Unknown") ? existing.getGenre() : "");
        genre.setPromptText("Genre (optional)");
        TextField duration = new TextField(editing ? TimeFormat.mmss(existing.getDuration()) : "");
        duration.setPromptText("3:45");

        FlowPane chips = new FlowPane(8, 8);
        for (String g : new String[] {"Pop", "Rock", "Hip-Hop", "Jazz", "Classical", "R&B", "Electronic"}) {
            Button chip = new Button(g);
            chip.getStyleClass().add("chip");
            chip.setOnAction(e -> genre.setText(g));
            chips.getChildren().add(chip);
        }

        HBox row1 = new HBox(14, field("TITLE", title), field("ARTIST", artist));
        HBox.setHgrow(row1.getChildren().get(0), Priority.ALWAYS);
        HBox.setHgrow(row1.getChildren().get(1), Priority.ALWAYS);
        HBox row2 = new HBox(14, field("ALBUM", album), field("DURATION (m:ss)", duration));
        HBox.setHgrow(row2.getChildren().get(0), Priority.ALWAYS);
        row2.getChildren().get(1).setStyle("-fx-pref-width: 150;");
        Label err = errorLabel();
        duration.textProperty().addListener((o, a, b) -> duration.getStyleClass().remove("invalid"));

        Button save = new Button(editing ? "Save changes" : "Add song");
        save.getStyleClass().add("button-primary");
        Runnable submit = () -> {
            int secs;
            try {
                secs = TimeFormat.parse(duration.getText());
            } catch (IllegalArgumentException ex) {
                showError(err, ex.getMessage());
                if (!duration.getStyleClass().contains("invalid")) duration.getStyleClass().add("invalid");
                return;
            }
            OperationResult r = editing
                    ? state.updateSong(existing.getSongId(), title.getText(), artist.getText(), album.getText(), genre.getText(), secs)
                    : state.addSong(title.getText(), artist.getText(), album.getText(), genre.getText(), secs);
            if (r.success()) state.modal().close();
            else showError(err, r.message());
        };
        save.setOnAction(e -> submit.run());
        card.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) submit.run(); });

        card.getChildren().addAll(row1, row2, field("GENRE", genre), chips, err, buttons(cancelButton(state), save));
        state.modal().show(card, null);
    }

    // ---- ask for a playlist name -------------------------------------------

    public static void promptPlaylistName(AppState state, String heading, String initial,
                                          String confirmText, Function<String, OperationResult> action) {
        VBox card = card(440, heading, "Playlist names can be up to 40 characters.");
        TextField name = new TextField(initial);
        name.setPromptText("e.g. Gym Mix");
        Label err = errorLabel();
        Button ok = new Button(confirmText);
        ok.getStyleClass().add("button-primary");
        Runnable submit = () -> {
            OperationResult r = action.apply(name.getText());
            if (r.success()) state.modal().close();
            else showError(err, r.message());
        };
        ok.setOnAction(e -> submit.run());
        card.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) submit.run(); });
        card.getChildren().addAll(field("NAME", name), err, buttons(cancelButton(state), ok));
        state.modal().show(card, null);
    }

    // ---- confirm ------------------------------------------------------------

    public static void confirm(AppState state, String heading, String message,
                               String confirmText, boolean danger, Runnable onConfirm) {
        VBox card = card(430, heading, message);
        Button ok = new Button(confirmText);
        ok.getStyleClass().add(danger ? "button-danger" : "button-primary");
        ok.setOnAction(e -> { state.modal().close(); onConfirm.run(); });
        card.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ENTER) ok.fire(); });
        card.getChildren().add(buttons(cancelButton(state), ok));
        state.modal().show(card, null);
    }

    // ---- pick several songs to add to a playlist ----------------------------

    public static void addSongsPicker(AppState state, String playlistName) {
        VBox card = card(560, "Add songs to " + playlistName, "Select one or more songs (Ctrl/Shift for several).");
        List<Song> available = new ArrayList<>();
        for (Song s : state.songs) {
            var p = state.playlist(playlistName);
            if (p == null || !p.contains(s.getSongId())) available.add(s);
        }
        if (available.isEmpty()) {
            Label none = new Label("Every song in your library is already in this playlist.");
            none.getStyleClass().add("text-muted");
            Button close = new Button("Close");
            close.getStyleClass().add("button-primary");
            close.setOnAction(e -> state.modal().close());
            HBox row = new HBox(close);
            row.setAlignment(Pos.CENTER_RIGHT);
            card.getChildren().addAll(none, row);
            state.modal().show(card, null);
            return;
        }
        ListView<Song> lv = new ListView<>();
        lv.getItems().setAll(available);
        lv.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
        lv.setPrefHeight(340);
        lv.setCellFactory(v -> new ListCell<>() {
            @Override
            protected void updateItem(Song s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) { setGraphic(null); return; }
                Label t = new Label(s.getTitle());
                t.getStyleClass().add("row-title");
                Label a = new Label(s.getArtist());
                a.getStyleClass().add("text-caption");
                HBox box = new HBox(12, CoverArt.of(s, 38), new VBox(2, t, a));
                box.setAlignment(Pos.CENTER_LEFT);
                box.getStyleClass().add("song-row");
                box.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("selected"), isSelected());
                setGraphic(box);
            }
        });
        lv.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> lv.refresh());

        Button add = new Button("Add selected");
        add.getStyleClass().add("button-primary");
        add.disableProperty().bind(javafx.beans.binding.Bindings.isEmpty(lv.getSelectionModel().getSelectedItems()));
        add.setOnAction(e -> {
            state.addManyToPlaylist(playlistName, new ArrayList<>(lv.getSelectionModel().getSelectedItems()));
            state.modal().close();
        });
        card.getChildren().addAll(lv, buttons(cancelButton(state), add));
        state.modal().show(card, null);
    }
}
