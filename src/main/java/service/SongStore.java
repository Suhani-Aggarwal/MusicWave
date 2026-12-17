package service;

import java.io.IOException;

/**
 * The storage contract. The rest of the app only knows this interface, so the data can live in a
 * text file (TextFileStore) or in a SQLite database (SqliteStore) and nothing else has to change.
 */
public interface SongStore {
    /** Saves everything. Throws IOException if it could not be written. */
    void save(MusicService svc) throws IOException;

    /**
     * Loads saved data into an EMPTY service. Returns false when there is nothing usable
     * (no file, or a damaged one), so the caller can start with demo data instead.
     */
    boolean load(MusicService svc);

    /** Short name for the screen, for example "SQLite database". */
    String description();
}
