package service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Chooses where the data lives and loads it. The result is a ready service plus the store to save with.
 *
 *  - a path ending in .txt  -> text file
 *  - any other path (default ~/.musicwave/musicwave.db) -> SQLite, if the driver is available
 *  - if SQLite is not available we fall back to the text file and say so in the description
 *  - first run with the database: an old data.txt is imported, so no data is lost
 */
public final class Storage {
    private Storage() { }

    /** The service and the store that belongs to it. */
    public record Opened(MusicService service, SongStore store, String note) { }

    public static Path defaultDatabase() {
        return Paths.get(System.getProperty("user.home"), ".musicwave", "musicwave.db");
    }

    public static Opened open(Path file) {
        boolean wantText = file.getFileName().toString().toLowerCase().endsWith(".txt");
        if (wantText) {
            return loadWith(new TextFileStore(file), null, "");
        }
        if (!SqliteStore.isAvailable()) {
            Path txt = file.resolveSibling("data.txt");
            return loadWith(new TextFileStore(txt), null,
                    "SQLite driver not found, so the text file is used. Add the sqlite-jdbc jar to use the database.");
        }
        SqliteStore db = new SqliteStore(file);
        Path legacy = file.resolveSibling("data.txt");
        boolean firstRun = !Files.exists(file);
        return loadWith(db, firstRun && Files.exists(legacy) ? new TextFileStore(legacy) : null, "");
    }

    private static Opened loadWith(SongStore store, SongStore importFrom, String note) {
        MusicService svc = new MusicService();
        if (store.load(svc)) return new Opened(svc, store, note);

        svc = new MusicService();
        if (importFrom != null && importFrom.load(svc)) {
            return new Opened(svc, store, "Imported your old data.txt into the database.");
        }
        svc = new MusicService();
        SeedData.apply(svc);
        return new Opened(svc, store, note);
    }
}
