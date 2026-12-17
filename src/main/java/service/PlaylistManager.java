package service;

import model.OperationResult;
import model.Playlist;

import java.util.ArrayList;

/** Keeps track of all the user's playlists. */
public class PlaylistManager {

    private final ArrayList<Playlist> playlists = new ArrayList<>();

    public OperationResult create(String name) {
        final String clean;
        try {
            clean = new Playlist(name).getPlaylistName(); // reuses Playlist's validation
        } catch (IllegalArgumentException e) {
            return OperationResult.fail(e.getMessage());
        }
        if (find(clean) != null) {
            return OperationResult.fail("A playlist called \"" + clean + "\" already exists.");
        }
        playlists.add(new Playlist(clean));
        return OperationResult.ok("Created playlist \"" + clean + "\".");
    }

    /** Removes and returns the playlist (or null) so the caller can tell the player. */
    public Playlist remove(String name) {
        Playlist p = find(name);
        if (p != null) playlists.remove(p);
        return p;
    }

    /** Removes every playlist and returns them in their old order (so undo can bring them back). */
    public ArrayList<Playlist> removeAll() {
        ArrayList<Playlist> old = new ArrayList<>(playlists);
        playlists.clear();
        return old;
    }

    public int indexOf(Playlist p) {
        return playlists.indexOf(p);
    }

    /** Puts a deleted playlist back at its old position (undo). Fails if the name is taken now. */
    public OperationResult restore(Playlist p, int index) {
        if (find(p.getPlaylistName()) != null) {
            return OperationResult.fail("A playlist called \"" + p.getPlaylistName() + "\" already exists.");
        }
        playlists.add(Math.max(0, Math.min(index, playlists.size())), p);
        return OperationResult.ok("Restored playlist \"" + p.getPlaylistName() + "\".");
    }

    public OperationResult rename(String oldName, String newName) {
        Playlist p = find(oldName);
        if (p == null) return OperationResult.fail("Playlist not found.");
        try {
            String clean = new Playlist(newName).getPlaylistName();
            Playlist clash = find(clean);
            if (clash != null && clash != p) {
                return OperationResult.fail("A playlist called \"" + clean + "\" already exists.");
            }
            p.rename(clean);
            return OperationResult.ok("Renamed to \"" + clean + "\".");
        } catch (IllegalArgumentException e) {
            return OperationResult.fail(e.getMessage());
        }
    }

    /** Case-insensitive lookup by name. */
    public Playlist find(String name) {
        if (name == null) return null;
        for (Playlist p : playlists) {
            if (p.getPlaylistName().equalsIgnoreCase(name.trim())) return p;
        }
        return null;
    }

    /** Used when a song is deleted from the library. */
    public void removeSongFromAll(int songId) {
        for (Playlist p : playlists) p.removeSong(songId);
    }

    public int getTotalPlaylists() {
        return playlists.size();
    }

    public ArrayList<Playlist> getAllPlaylists() {
        return new ArrayList<>(playlists);
    }
}
