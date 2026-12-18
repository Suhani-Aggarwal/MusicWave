package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** A named, ordered list of songs. This class never prints; it returns results. */
public class Playlist {

    private String playlistName;
    private final ArrayList<Song> songs;

    public Playlist(String playlistName) {
        this.playlistName = requireName(playlistName);
        this.songs = new ArrayList<>();
    }

    private static String requireName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Playlist name cannot be empty.");
        }
        if (name.trim().length() > 40) {
            throw new IllegalArgumentException("Playlist name is too long (max 40 characters).");
        }
        return name.trim();
    }

    public String getPlaylistName() {
        return playlistName;
    }

    public void rename(String newName) {
        this.playlistName = requireName(newName);
    }

    /** Read-only view, so outside code cannot change the list behind our back. */
    public List<Song> getSongs() {
        return Collections.unmodifiableList(songs);
    }

    public OperationResult addSong(Song song) {
        if (contains(song.getSongId())) {
            return OperationResult.fail("\"" + song.getTitle() + "\" is already in this playlist.");
        }
        songs.add(song);
        return OperationResult.ok("Added \"" + song.getTitle() + "\" to " + playlistName + ".");
    }

    public OperationResult removeSong(int songId) {
        for (int i = 0; i < songs.size(); i++) {
            if (songs.get(i).getSongId() == songId) {
                Song removed = songs.remove(i);
                return OperationResult.ok("Removed \"" + removed.getTitle() + "\" from " + playlistName + ".");
            }
        }
        return OperationResult.fail("Song not found in this playlist.");
    }

    /** Position of the song with this ID, or -1. */
    public int indexOfId(int songId) {
        for (int i = 0; i < songs.size(); i++) {
            if (songs.get(i).getSongId() == songId) return i;
        }
        return -1;
    }

    /** Puts a song back at its old position (used by undo). Ignored if it is already here. */
    public boolean restoreSongAt(Song song, int index) {
        if (contains(song.getSongId())) return false;
        songs.add(Math.max(0, Math.min(index, songs.size())), song);
        return true;
    }

    public boolean contains(int songId) {
        for (Song s : songs) {
            if (s.getSongId() == songId) return true;
        }
        return false;
    }

    public int indexOf(Song song) {
        return songs.indexOf(song); // uses Song.equals (by ID)
    }

    public void shuffle() {
        Collections.shuffle(songs);
    }

    /** Overload with a seeded Random so tests are repeatable. */
    public void shuffle(Random random) {
        Collections.shuffle(songs, random);
    }

    public void sortByTitle() {
        Collections.sort(songs);
    }

    /** Case-insensitive "contains" search over title and artist inside this playlist. */
    public List<Song> search(String query) {
        List<Song> found = new ArrayList<>();
        String q = query == null ? "" : query.trim().toLowerCase();
        for (Song s : songs) {
            if (q.isEmpty() || s.getTitle().toLowerCase().contains(q)
                    || s.getArtist().toLowerCase().contains(q)) {
                found.add(s);
            }
        }
        return found;
    }

    public int getSongCount() {
        return songs.size();
    }

    public int getTotalDuration() {
        int total = 0;
        for (Song s : songs) total += s.getDuration();
        return total;
    }

    public Song getSongAt(int index) {
        return (index >= 0 && index < songs.size()) ? songs.get(index) : null;
    }
}


// comment1