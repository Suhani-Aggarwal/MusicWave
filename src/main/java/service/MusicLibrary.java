package service;

import model.OperationResult;
import model.Song;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The master list of every song the user owns. */
public class MusicLibrary {

    private final ArrayList<Song> allSongs = new ArrayList<>();

    public OperationResult addSong(Song song) {
        if (getSongById(song.getSongId()) != null) {
            return OperationResult.fail("A song with ID " + song.getSongId() + " already exists.");
        }
        allSongs.add(song);
        return OperationResult.ok("Added \"" + song.getTitle() + "\" to the library.");
    }

    /** Creates a song with the next free ID. Throws IllegalArgumentException on bad input. */
    public Song createSong(String title, String artist, String album, String genre, int duration) {
        Song song = new Song(nextId(), title, artist, album, genre, duration);
        allSongs.add(song);
        return song;
    }

    public OperationResult removeSong(int songId) {
        for (int i = 0; i < allSongs.size(); i++) {
            if (allSongs.get(i).getSongId() == songId) {
                Song removed = allSongs.remove(i);
                return OperationResult.ok("Removed \"" + removed.getTitle() + "\" from the library.");
            }
        }
        return OperationResult.fail("Song not found in the library.");
    }

    /** Position of a song in the library, or -1. */
    public int indexOf(int songId) {
        for (int i = 0; i < allSongs.size(); i++) {
            if (allSongs.get(i).getSongId() == songId) return i;
        }
        return -1;
    }

    /** Puts a deleted song back at its old position (undo). Keeps its ID, plays and rating. */
    public OperationResult restoreSong(Song song, int index) {
        if (getSongById(song.getSongId()) != null) {
            return OperationResult.fail("A song with ID " + song.getSongId() + " already exists.");
        }
        allSongs.add(Math.max(0, Math.min(index, allSongs.size())), song);
        return OperationResult.ok("Restored \"" + song.getTitle() + "\".");
    }

    /** Next unused ID = highest existing ID + 1. */
    public int nextId() {
        int max = 0;
        for (Song s : allSongs) max = Math.max(max, s.getSongId());
        return max + 1;
    }

    public Song getSongById(int songId) {
        for (Song s : allSongs) {
            if (s.getSongId() == songId) return s;
        }
        return null;
    }

    public int getTotalSongs() {
        return allSongs.size();
    }

    /** A copy, so callers cannot modify the real list by accident. */
    public ArrayList<Song> getAllSongs() {
        return new ArrayList<>(allSongs);
    }

    /** Case-insensitive "contains" search. An empty query returns every song. */
    public List<Song> search(String query, SearchField field) {
        String q = query == null ? "" : query.trim().toLowerCase();
        List<Song> found = new ArrayList<>();
        for (Song s : allSongs) {
            if (q.isEmpty() || matches(s, q, field)) found.add(s);
        }
        return found;
    }

    private boolean matches(Song s, String q, SearchField field) {
        switch (field) {
            case TITLE:  return s.getTitle().toLowerCase().contains(q);
            case ARTIST: return s.getArtist().toLowerCase().contains(q);
            case ALBUM:  return s.getAlbum().toLowerCase().contains(q);
            case GENRE:  return s.getGenre().toLowerCase().contains(q);
            default:     return s.getTitle().toLowerCase().contains(q)
                              || s.getArtist().toLowerCase().contains(q)
                              || s.getAlbum().toLowerCase().contains(q)
                              || s.getGenre().toLowerCase().contains(q);
        }
    }

    /** Returns a sorted copy; the library's own order is not changed. */
    public List<Song> sorted(SortKey key, boolean ascending) {
        Comparator<Song> byTitle = Comparator.comparing(Song::getTitle, String.CASE_INSENSITIVE_ORDER);
        Comparator<Song> byKey;
        switch (key) {
            case ARTIST:     byKey = Comparator.comparing(Song::getArtist, String.CASE_INSENSITIVE_ORDER); break;
            case DURATION:   byKey = Comparator.comparingInt(Song::getDuration); break;
            case PLAY_COUNT: byKey = Comparator.comparingInt(Song::getPlayCount); break;
            default:         byKey = byTitle;
        }
        // Only the main key flips with the direction; ties are always A-Z by title.
        Comparator<Song> cmp = (ascending ? byKey : byKey.reversed()).thenComparing(byTitle);
        List<Song> copy = new ArrayList<>(allSongs);
        copy.sort(cmp);
        return copy;
    }
}
