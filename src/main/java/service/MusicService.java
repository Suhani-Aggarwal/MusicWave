package service;

import model.OperationResult;
import model.PlayRecord;
import model.Playlist;
import model.Song;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One front door for the whole backend. The terminal app and the graphical app
 * both talk to this class, so the rules (validation, cascading deletes, undo,
 * telling the player what changed) live in exactly one place.
 */
public class MusicService {
    private final MusicLibrary library = new MusicLibrary();
    private final PlaylistManager playlists = new PlaylistManager();
    private final MusicPlayer player;
    private final PlaylistStatistics statistics = new PlaylistStatistics(library, playlists);
    private final UndoManager undoManager = new UndoManager();

    public MusicService() {
        this(new MusicPlayer());
    }

    /** Lets tests pass a player with a fixed clock. */
    public MusicService(MusicPlayer player) {
        this.player = player;
    }

    // ---- access for the UI --------------------------------------------------

    public MusicLibrary library()          { return library; }
    public PlaylistManager playlists()     { return playlists; }
    public MusicPlayer player()            { return player; }
    public PlaylistStatistics.Stats stats() { return statistics.compute(); }

    // ---- songs --------------------------------------------------------------

    public OperationResult addSong(String title, String artist, String album, String genre, int duration) {
        try {
            Song s = library.createSong(title, artist, album, genre, duration);
            return OperationResult.ok("Added \"" + s.getTitle() + "\" to the library (ID " + s.getSongId() + ").");
        } catch (IllegalArgumentException e) {
            return OperationResult.fail(e.getMessage());
        }
    }

    public OperationResult updateSong(int songId, String title, String artist,
                                      String album, String genre, int duration) {
        Song s = library.getSongById(songId);
        if (s == null) return OperationResult.fail("Song not found.");
        try {
            // Build a throw-away Song first so nothing is half-changed if validation fails.
            new Song(songId, title, artist, album, genre, duration);
            s.setTitle(title);
            s.setArtist(artist);
            s.setAlbum(album);
            s.setGenre(genre);
            s.setDuration(duration);
            return OperationResult.ok("Updated \"" + s.getTitle() + "\".");
        } catch (IllegalArgumentException e) {
            return OperationResult.fail(e.getMessage());
        }
    }

    /** 0 clears the rating; 1 to 5 are stars. */
    public OperationResult setRating(int songId, int stars) {
        Song s = library.getSongById(songId);
        if (s == null) return OperationResult.fail("Song not found.");
        try {
            s.setRating(stars);
        } catch (IllegalArgumentException e) {
            return OperationResult.fail(e.getMessage());
        }
        return OperationResult.ok(stars == 0
                ? "Cleared the rating of \"" + s.getTitle() + "\"."
                : "Rated \"" + s.getTitle() + "\" " + stars + (stars == 1 ? " star." : " stars."));
    }

    public OperationResult toggleFavourite(int songId) {
        Song s = library.getSongById(songId);
        if (s == null) return OperationResult.fail("Song not found.");
        s.setFavourite(!s.isFavourite());
        return OperationResult.ok(s.isFavourite()
                ? "Added \"" + s.getTitle() + "\" to your favourites."
                : "Removed \"" + s.getTitle() + "\" from your favourites.");
    }

    /**
     * Removes the song from the library AND every playlist AND the player/history/listening log.
     * The delete can be undone: we remember where the song was in each list.
     */
    public OperationResult deleteSongEverywhere(int songId) {
        Song song = library.getSongById(songId);
        if (song == null) return OperationResult.fail("Song not found in the library.");

        int libraryIndex = library.indexOf(songId);
        Map<String, Integer> memberships = new LinkedHashMap<>(); // playlist name -> position in it
        for (Playlist p : playlists.getAllPlaylists()) {
            int at = p.indexOfId(songId);
            if (at >= 0) memberships.put(p.getPlaylistName(), at);
        }
        List<Integer> historyPositions = player.removeFromHistory(songId);
        List<PlayRecord> logRecords = player.getLog().removeSong(songId);

        OperationResult result = library.removeSong(songId);
        playlists.removeSongFromAll(songId);
        player.onSongRemoved(songId);

        undoManager.push("Deleted \"" + song.getTitle() + "\"", () -> {
            OperationResult back = library.restoreSong(song, libraryIndex);
            if (!back.success()) return back;
            for (Map.Entry<String, Integer> m : memberships.entrySet()) {
                Playlist p = playlists.find(m.getKey());
                if (p != null) p.restoreSongAt(song, m.getValue());
            }
            player.restoreIntoHistory(song, historyPositions);
            player.getLog().restore(logRecords);
            return back;
        });
        return result;
    }

    // ---- playlists ----------------------------------------------------------

    public OperationResult createPlaylist(String name) {
        return playlists.create(name);
    }

    public OperationResult deletePlaylist(String name) {
        Playlist removed = playlists.find(name);
        if (removed == null) return OperationResult.fail("Playlist not found.");
        int index = playlists.indexOf(removed);
        playlists.remove(name);
        player.onPlaylistDeleted(removed);
        undoManager.push("Deleted playlist \"" + removed.getPlaylistName() + "\"", () -> {
            dropMissingSongs(removed);
            return playlists.restore(removed, index);
        });
        return OperationResult.ok("Deleted playlist \"" + removed.getPlaylistName() + "\".");
    }

    /** Deletes every playlist at once. The songs stay in the library. One undo brings them all back. */
    public OperationResult deleteAllPlaylists() {
        if (playlists.getTotalPlaylists() == 0) {
            return OperationResult.fail("There are no playlists to delete.");
        }
        ArrayList<Playlist> removed = playlists.removeAll();
        player.onPlaylistsDeleted(removed);
        int n = removed.size();
        undoManager.push("Deleted " + n + (n == 1 ? " playlist" : " playlists"), () -> {
            int back = 0;
            for (int i = 0; i < removed.size(); i++) {
                Playlist p = removed.get(i);
                dropMissingSongs(p);
                if (playlists.restore(p, i).success()) back++;
            }
            return back == 0
                    ? OperationResult.fail("The playlists could not be restored.")
                    : OperationResult.ok("Restored " + back + (back == 1 ? " playlist." : " playlists."));
        });
        return OperationResult.ok("Deleted " + n + (n == 1 ? " playlist." : " playlists."));
    }

    /** A playlist coming back from undo must not contain songs that no longer exist. */
    private void dropMissingSongs(Playlist p) {
        for (Song s : new ArrayList<>(p.getSongs())) {
            if (library.getSongById(s.getSongId()) == null) p.removeSong(s.getSongId());
        }
    }

    public OperationResult renamePlaylist(String oldName, String newName) {
        return playlists.rename(oldName, newName);
    }

    public OperationResult addSongToPlaylist(String playlistName, int songId) {
        Playlist p = playlists.find(playlistName);
        if (p == null) return OperationResult.fail("Playlist not found.");
        Song s = library.getSongById(songId);
        if (s == null) return OperationResult.fail("Song not found in the library.");
        return p.addSong(s);
    }

    public OperationResult removeSongFromPlaylist(String playlistName, int songId) {
        Playlist p = playlists.find(playlistName);
        if (p == null) return OperationResult.fail("Playlist not found.");
        return p.removeSong(songId);
    }

    public OperationResult shufflePlaylist(String playlistName) {
        Playlist p = playlists.find(playlistName);
        if (p == null) return OperationResult.fail("Playlist not found.");
        if (p.getSongCount() == 0) return OperationResult.fail("Playlist is empty.");
        p.shuffle(); // the player finds its current song again by identity, so nothing breaks
        return OperationResult.ok("Shuffled \"" + p.getPlaylistName() + "\".");
    }

    public OperationResult sortPlaylist(String playlistName) {
        Playlist p = playlists.find(playlistName);
        if (p == null) return OperationResult.fail("Playlist not found.");
        if (p.getSongCount() == 0) return OperationResult.fail("Playlist is empty.");
        p.sortByTitle();
        return OperationResult.ok("Sorted \"" + p.getPlaylistName() + "\" A to Z.");
    }

    // ---- smart playlists ----------------------------------------------------

    public List<Song> smartPlaylist(SmartKind kind) {
        return SmartPlaylists.build(kind, library.getAllSongs());
    }

    public List<Song> smartPlaylistByGenre(String genre) {
        return SmartPlaylists.byGenre(genre, library.getAllSongs());
    }

    public List<String> genres() {
        return SmartPlaylists.genres(library.getAllSongs());
    }

    // ---- playback -----------------------------------------------------------

    public OperationResult playPlaylist(String name) {
        Playlist p = playlists.find(name);
        if (p == null) return OperationResult.fail("Playlist not found.");
        if (p.getSongCount() == 0) return OperationResult.fail("This playlist is empty.");
        player.play(p);
        return OperationResult.ok("Now playing from " + p.getPlaylistName() + ".");
    }

    /** Plays a song inside a real playlist (the queue is that playlist). */
    public OperationResult playSongInPlaylist(String playlistName, int songId) {
        Playlist p = playlists.find(playlistName);
        Song s = library.getSongById(songId);
        if (p == null || s == null) return OperationResult.fail("Song or playlist not found.");
        player.play(p, s);
        return OperationResult.ok("Now playing \"" + s.getTitle() + "\".");
    }

    /**
     * Plays a song from a plain list (the library, search results, history, a smart playlist).
     * We build a temporary playlist so next/previous move through that list.
     */
    public OperationResult playSongInList(String queueName, List<Song> songs, int songId) {
        Song start = library.getSongById(songId);
        if (start == null) return OperationResult.fail("Song not found.");
        Playlist queue = new Playlist(safeQueueName(queueName));
        for (Song s : songs) {
            if (library.getSongById(s.getSongId()) != null) queue.addSong(s); // duplicates are skipped
        }
        player.play(queue, start);
        return OperationResult.ok("Now playing \"" + start.getTitle() + "\".");
    }

    /** A queue name must satisfy the playlist rules (not empty, at most 40 characters). */
    private static String safeQueueName(String name) {
        String n = name == null ? "" : name.trim();
        if (n.isEmpty()) return "Queue";
        return n.length() > 40 ? n.substring(0, 40) : n;
    }

    /** Shuffles whatever queue is playing now; the current song stays current. */
    public OperationResult shuffleQueue() {
        Playlist q = player.getCurrentPlaylist();
        if (q == null || q.getSongCount() < 2) return OperationResult.fail("Nothing to shuffle.");
        q.shuffle();
        return OperationResult.ok("Shuffled the queue.");
    }

    public Song next()     { return player.next(); }
    public Song previous() { return player.previous(); }

    /** Call when the current song finished by itself; follows the repeat mode. */
    public Song songEnded() { return player.songEnded(); }

    public RepeatMode repeatMode() { return player.getRepeatMode(); }

    public OperationResult cycleRepeat() {
        RepeatMode m = player.cycleRepeatMode();
        return OperationResult.ok(m.label() + ".");
    }

    // ---- undo ---------------------------------------------------------------

    public boolean canUndo()      { return undoManager.canUndo(); }
    public String undoLabel()     { return undoManager.peekLabel(); }
    public OperationResult undo() { return undoManager.undo(); }

    // ---- listening report ---------------------------------------------------

    /** Plays today, plays in the last 7 days, plays per day and the top song of the week. */
    public ListeningReport listeningReport() {
        PlayLog log = player.getLog();
        LocalDate today = LocalDate.now(player.getClock());
        Map<LocalDate, Integer> perDay = log.perDay(today, 7);
        int week = perDay.values().stream().mapToInt(Integer::intValue).sum();

        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (PlayRecord r : log.since(today.minusDays(6))) counts.merge(r.songId(), 1, Integer::sum);
        Song top = null;
        int topPlays = 0;
        for (Map.Entry<Integer, Integer> e : counts.entrySet()) {
            Song s = library.getSongById(e.getKey());
            if (s != null && e.getValue() > topPlays) { top = s; topPlays = e.getValue(); }
        }
        return new ListeningReport(log.countOn(today), week, log.size(), perDay, top, topPlays);
    }
}
