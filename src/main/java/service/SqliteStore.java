package service;

import model.PlayRecord;
import model.Playlist;
import model.Song;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores the data in a SQLite database using plain JDBC (java.sql).
 *
 * Tables: songs, playlists, playlist_songs, history, play_log, settings.
 * Every save is ONE transaction: all the changes are written, or (on an error) none of them.
 * All SQL that takes values uses PreparedStatement, so text can never break the SQL
 * (no SQL injection).
 */
public class SqliteStore implements SongStore {
    private final Path file;
    private final String url;

    public SqliteStore(Path file) {
        this.file = file;
        this.url = "jdbc:sqlite:" + file.toAbsolutePath();
    }

    /** True when a SQLite JDBC driver is on the class path and a database can be opened. */
    public static boolean isAvailable() {
        try {
            Class.forName("org.sqlite.JDBC");
            // really open a throw-away in-memory database: this also proves the native part works
            try (Connection con = DriverManager.getConnection("jdbc:sqlite::memory:")) {
                return con.isValid(2);
            }
        } catch (ClassNotFoundException | LinkageError | SQLException e) {
            return false;
        }
    }

    private Connection open() throws SQLException {
        Connection con = DriverManager.getConnection(url);
        try (Statement st = con.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
        }
        return con;
    }

    // ---- schema -------------------------------------------------------------

    private static final String[] SCHEMA = {
        "CREATE TABLE IF NOT EXISTS songs ("
            + " id INTEGER PRIMARY KEY,"
            + " title TEXT NOT NULL, artist TEXT NOT NULL, album TEXT NOT NULL, genre TEXT NOT NULL,"
            + " duration INTEGER NOT NULL CHECK (duration BETWEEN 1 AND 86400),"
            + " play_count INTEGER NOT NULL DEFAULT 0 CHECK (play_count >= 0),"
            + " rating INTEGER NOT NULL DEFAULT 0 CHECK (rating BETWEEN 0 AND 5),"
            + " favourite INTEGER NOT NULL DEFAULT 0 CHECK (favourite IN (0, 1)),"
            + " position INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS playlists ("
            + " name TEXT PRIMARY KEY COLLATE NOCASE, position INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS playlist_songs ("
            + " playlist_name TEXT NOT NULL REFERENCES playlists(name) ON DELETE CASCADE ON UPDATE CASCADE,"
            + " song_id INTEGER NOT NULL REFERENCES songs(id) ON DELETE CASCADE,"
            + " position INTEGER NOT NULL,"
            + " PRIMARY KEY (playlist_name, song_id))",
        "CREATE TABLE IF NOT EXISTS history ("
            + " position INTEGER PRIMARY KEY,"
            + " song_id INTEGER NOT NULL REFERENCES songs(id) ON DELETE CASCADE)",
        "CREATE TABLE IF NOT EXISTS play_log ("
            + " id INTEGER PRIMARY KEY AUTOINCREMENT,"
            + " song_id INTEGER NOT NULL REFERENCES songs(id) ON DELETE CASCADE,"
            + " played_at TEXT NOT NULL)",
        "CREATE INDEX IF NOT EXISTS idx_play_log_time ON play_log(played_at)",
        "CREATE TABLE IF NOT EXISTS settings (key TEXT PRIMARY KEY, value TEXT NOT NULL)"
    };

    private static void createSchema(Connection con) throws SQLException {
        try (Statement st = con.createStatement()) {
            for (String sql : SCHEMA) st.execute(sql);
        }
    }

    // ---- save ---------------------------------------------------------------

    @Override
    public void save(MusicService svc) throws IOException {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
        } catch (IOException e) {
            throw e;
        }
        try (Connection con = open()) {
            createSchema(con);
            con.setAutoCommit(false); // start a transaction
            try {
                writeAll(con, svc);
                con.commit();         // everything or nothing
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new IOException("Database error: " + e.getMessage(), e);
        }
    }

    private void writeAll(Connection con, MusicService svc) throws SQLException {
        try (Statement st = con.createStatement()) {
            // children first, so the foreign keys are never broken while we rewrite
            st.executeUpdate("DELETE FROM play_log");
            st.executeUpdate("DELETE FROM history");
            st.executeUpdate("DELETE FROM playlist_songs");
            st.executeUpdate("DELETE FROM playlists");
            st.executeUpdate("DELETE FROM songs");
            st.executeUpdate("DELETE FROM settings");
        }
        String insertSong = "INSERT INTO songs(id, title, artist, album, genre, duration, play_count, rating, favourite, position)"
                + " VALUES (?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = con.prepareStatement(insertSong)) {
            int pos = 0;
            for (Song s : svc.library().getAllSongs()) {
                ps.setInt(1, s.getSongId());
                ps.setString(2, s.getTitle());
                ps.setString(3, s.getArtist());
                ps.setString(4, s.getAlbum());
                ps.setString(5, s.getGenre());
                ps.setInt(6, s.getDuration());
                ps.setInt(7, s.getPlayCount());
                ps.setInt(8, s.getRating());
                ps.setInt(9, s.isFavourite() ? 1 : 0);
                ps.setInt(10, pos++);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement pl = con.prepareStatement("INSERT INTO playlists(name, position) VALUES (?,?)");
             PreparedStatement ps = con.prepareStatement(
                     "INSERT INTO playlist_songs(playlist_name, song_id, position) VALUES (?,?,?)")) {
            int pPos = 0;
            for (Playlist p : svc.playlists().getAllPlaylists()) {
                pl.setString(1, p.getPlaylistName());
                pl.setInt(2, pPos++);
                pl.addBatch();
                int sPos = 0;
                for (Song s : p.getSongs()) {
                    ps.setString(1, p.getPlaylistName());
                    ps.setInt(2, s.getSongId());
                    ps.setInt(3, sPos++);
                    ps.addBatch();
                }
            }
            pl.executeBatch();
            ps.executeBatch();
        }
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO history(position, song_id) VALUES (?,?)")) {
            int pos = 0;
            for (Song s : svc.player().getRecentlyPlayed()) {
                ps.setInt(1, pos++);
                ps.setInt(2, s.getSongId());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO play_log(song_id, played_at) VALUES (?,?)")) {
            for (PlayRecord r : svc.player().getLog().all()) {
                ps.setInt(1, r.songId());
                ps.setString(2, r.playedAt().toString());
                ps.addBatch();
            }
            ps.executeBatch();
        }
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO settings(key, value) VALUES (?,?)")) {
            ps.setString(1, "initialized");
            ps.setString(2, "1");
            ps.addBatch();
            ps.setString(1, "repeat");
            ps.setString(2, svc.player().getRepeatMode().name());
            ps.addBatch();
            ps.executeBatch();
        }
    }

    // ---- load ---------------------------------------------------------------

    @Override
    public boolean load(MusicService svc) {
        if (!Files.exists(file)) return false;
        try (Connection con = open()) {
            createSchema(con);
            if (!isInitialized(con)) return false; // an empty database: start with demo data

            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT id, title, artist, album, genre, duration, play_count, rating, favourite"
                                 + " FROM songs ORDER BY position")) {
                while (rs.next()) {
                    svc.library().addSong(new Song(rs.getInt("id"), rs.getString("title"), rs.getString("artist"),
                            rs.getString("album"), rs.getString("genre"), rs.getInt("duration"),
                            rs.getInt("play_count"), rs.getInt("rating"), rs.getInt("favourite") == 1));
                }
            }
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery("SELECT name FROM playlists ORDER BY position")) {
                List<String> names = new ArrayList<>();
                while (rs.next()) names.add(rs.getString(1));
                for (String n : names) svc.playlists().create(n);
            }
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT playlist_name, song_id FROM playlist_songs ORDER BY playlist_name, position")) {
                while (rs.next()) svc.addSongToPlaylist(rs.getString(1), rs.getInt(2));
            }
            List<Song> history = new ArrayList<>();
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery("SELECT song_id FROM history ORDER BY position")) {
                while (rs.next()) {
                    Song s = svc.library().getSongById(rs.getInt(1));
                    if (s != null) history.add(s);
                }
            }
            svc.player().restoreHistory(history);

            List<PlayRecord> log = new ArrayList<>();
            try (Statement st = con.createStatement();
                 ResultSet rs = st.executeQuery("SELECT song_id, played_at FROM play_log ORDER BY played_at, id")) {
                while (rs.next()) log.add(new PlayRecord(rs.getInt(1), LocalDateTime.parse(rs.getString(2))));
            }
            svc.player().getLog().replaceAll(log);

            try (PreparedStatement ps = con.prepareStatement("SELECT value FROM settings WHERE key = ?")) {
                ps.setString(1, "repeat");
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) svc.player().setRepeatMode(RepeatMode.parse(rs.getString(1)));
                }
            }
            return true;
        } catch (Exception e) {
            // a damaged database is renamed so nothing is lost, then the caller starts fresh
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) { }
            return false;
        }
    }

    private static boolean isInitialized(Connection con) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT value FROM settings WHERE key = ?")) {
            ps.setString(1, "initialized");
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // ---- examples of what SQL can do that plain lists cannot ------------------

    /** The artists with the most plays, straight from the database (GROUP BY, SUM, ORDER BY). */
    public List<String> topArtistsBySql(int limit) throws SQLException {
        List<String> out = new ArrayList<>();
        String sql = "SELECT artist, SUM(play_count) AS plays FROM songs"
                + " GROUP BY artist HAVING plays > 0 ORDER BY plays DESC, artist LIMIT ?";
        try (Connection con = open(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(rs.getString("artist") + " (" + rs.getInt("plays") + ")");
            }
        }
        return out;
    }

    @Override
    public String description() {
        return "SQLite database";
    }

    public Path file() {
        return file;
    }
}
