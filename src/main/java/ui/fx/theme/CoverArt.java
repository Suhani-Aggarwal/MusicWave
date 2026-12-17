package ui.fx.theme;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import model.Song;

import java.util.List;

/**
 * There are no album-art images in the data, so each song gets a unique
 * gradient "cover" generated from its title and artist. The same song always
 * gets the same colours.
 */
public final class CoverArt {

    private CoverArt() { }

    /** Two harmonious colours derived from the song text. */
    public static Color[] colors(Song s) {
        int h = Math.abs((s.getTitle() + "|" + s.getArtist()).toLowerCase().hashCode());
        double hue = h % 360;
        double shift = 45 + (h / 360) % 45;
        return new Color[] {
            Color.hsb(hue, 0.70, 0.96),
            Color.hsb((hue + shift) % 360, 0.85, 0.72)
        };
    }

    public static Node of(Song song, double size) {
        Color[] c = colors(song);
        double radius = Math.max(8, size * 0.22);
        Region bg = new Region();
        bg.setMinSize(size, size);
        bg.setPrefSize(size, size);
        bg.setMaxSize(size, size);
        bg.setBackground(new Background(new BackgroundFill(
                new LinearGradient(0, 0, 1, 1, true, CycleMethod.NO_CYCLE,
                        new Stop(0, c[0]), new Stop(1, c[1])),
                new CornerRadii(radius), Insets.EMPTY)));
        bg.setBorder(new Border(new BorderStroke(Color.web("#ffffff", 0.30),
                BorderStrokeStyle.SOLID, new CornerRadii(radius), new BorderWidths(1))));
        StackPane stack = new StackPane(bg, Icons.of(Icons.NOTE, size * 0.42, "icon-cover"));
        stack.setMinSize(size, size);
        stack.setPrefSize(size, size);
        stack.setMaxSize(size, size);
        return stack;
    }

    /** 2x2 grid of covers for a playlist; an empty playlist shows a dashed placeholder. */
    public static Node mosaic(List<Song> songs, double size) {
        double radius = size * 0.1;
        if (songs.isEmpty()) {
            Region tile = new Region();
            tile.setMinSize(size, size);
            tile.setPrefSize(size, size);
            tile.setMaxSize(size, size);
            tile.setBackground(new Background(new BackgroundFill(Color.web("#ffffff", 0.06),
                    new CornerRadii(radius), Insets.EMPTY)));
            tile.setBorder(new Border(new BorderStroke(Color.web("#ffffff", 0.28),
                    BorderStrokeStyle.DASHED, new CornerRadii(radius), new BorderWidths(1.5))));
            StackPane sp = new StackPane(tile, Icons.of(Icons.NOTE, size * 0.30, "icon-dim"));
            sp.setMaxSize(size, size);
            return sp;
        }
        double half = (size - 4) / 2;
        GridPane grid = new GridPane();
        grid.setHgap(4);
        grid.setVgap(4);
        if (songs.size() == 1) {
            return of(songs.get(0), size);
        }
        // 2 or 3 songs: repeat them so the 2x2 grid is always full
        for (int i = 0; i < 4; i++) {
            grid.add(of(songs.get(i % songs.size()), half), i % 2, i / 2);
        }
        grid.setMinSize(size, size);
        grid.setPrefSize(size, size);
        grid.setMaxSize(size, size);
        return grid;
    }
}
