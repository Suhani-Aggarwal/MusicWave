package service;

import model.Playlist;
import model.Song;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedList;
import java.util.List;

/**
 * The play queue logic. It remembers the CURRENT SONG (not just a position), so
 * removing, shuffling or sorting a playlist while it plays can never make it
 * skip or repeat a track: the position is always looked up again from the song.
 *
 * Two kinds of "next":
 *  - next() / previous() are the buttons: they always move on and wrap around.
 *  - songEnded() is the song finishing by itself: it follows the RepeatMode.
 */
public class MusicPlayer {
    public static final int HISTORY_LIMIT = 50;

    private final Clock clock;
    private Playlist currentPlaylist;
    private Song currentSong;
    private PlaybackState state = PlaybackState.STOPPED;
    private RepeatMode repeatMode = RepeatMode.OFF;
    private final LinkedList<Song> recentlyPlayed = new LinkedList<>();
    private final PlayLog log = new PlayLog();

    public MusicPlayer() {
        this(Clock.systemDefaultZone());
    }

    /** A clock can be passed in so tests can control "today". */
    public MusicPlayer(Clock clock) {
        this.clock = clock;
    }

    /** Starts the playlist from its first song. Returns that song (null if empty). */
    public Song play(Playlist playlist) {
        return play(playlist, null);
    }

    /** Starts the playlist at a given song (or the first one when start is null). */
    public Song play(Playlist playlist, Song start) {
        if (playlist == null || playlist.getSongCount() == 0) return null;
        currentPlaylist = playlist;
        Song first = (start != null && playlist.contains(start.getSongId()))
                ? start : playlist.getSongAt(0);
        return startSong(first);
    }

    /** Next song (button). Wraps from the last back to the first. */
    public Song next() {
        return step(+1);
    }

    /** Previous song (button). Wraps from the first to the last. */
    public Song previous() {
        return step(-1);
    }

    private Song step(int direction) {
        if (currentPlaylist == null || currentPlaylist.getSongCount() == 0) return null;
        int size = currentPlaylist.getSongCount();
        int index = currentSong == null ? -1 : currentPlaylist.indexOf(currentSong);
        int target;
        if (index == -1) {
            target = direction > 0 ? 0 : size - 1;
        } else {
            target = (index + direction + size) % size;
        }
        return startSong(currentPlaylist.getSongAt(target));
    }

    /**
     * The current song finished on its own. OFF: go on, and stop after the last song.
     * ALL: go on and wrap around. ONE: play the same song again.
     * Returns the song that started, or null when playback stopped.
     */
    public Song songEnded() {
        if (currentPlaylist == null || currentSong == null || currentPlaylist.getSongCount() == 0) {
            return null;
        }
        switch (repeatMode) {
            case ONE:
                return startSong(currentSong);
            case ALL:
                return step(+1);
            default: {
                int index = currentPlaylist.indexOf(currentSong);
                if (index == -1) { // the song left the queue: carry on from the start
                    return startSong(currentPlaylist.getSongAt(0));
                }
                if (index >= currentPlaylist.getSongCount() - 1) { // that was the last song
                    stop();
                    return null;
                }
                return startSong(currentPlaylist.getSongAt(index + 1));
            }
        }
    }

    /** The one place where a song "starts": count the play, record history and the dated log. */
    private Song startSong(Song song) {
        song.incrementPlayCount();
        recentlyPlayed.addFirst(song);
        while (recentlyPlayed.size() > HISTORY_LIMIT) recentlyPlayed.removeLast();
        log.add(song.getSongId(), LocalDateTime.now(clock));
        currentSong = song;
        state = PlaybackState.PLAYING;
        return song;
    }

    public void pause() {
        if (state == PlaybackState.PLAYING) state = PlaybackState.PAUSED;
    }

    public void resume() {
        if (state == PlaybackState.PAUSED) state = PlaybackState.PLAYING;
    }

    public void stop() {
        currentSong = null;
        currentPlaylist = null;
        state = PlaybackState.STOPPED;
    }

    // ---- repeat -------------------------------------------------------------

    public RepeatMode getRepeatMode() {
        return repeatMode;
    }

    public void setRepeatMode(RepeatMode mode) {
        this.repeatMode = mode == null ? RepeatMode.OFF : mode;
    }

    public RepeatMode cycleRepeatMode() {
        repeatMode = repeatMode.next();
        return repeatMode;
    }

    // ---- keeping the player in step with the data ---------------------------

    /** Called when a playlist is deleted: stop if it was the one playing. */
    public void onPlaylistDeleted(Playlist deleted) {
        if (currentPlaylist == deleted) stop();
    }

    /** Called when several playlists are deleted at once. */
    public void onPlaylistsDeleted(Collection<Playlist> deleted) {
        if (currentPlaylist != null && deleted.contains(currentPlaylist)) stop();
    }

    /**
     * Called when a song is deleted from the library. The song also leaves the history and the
     * queue (a temporary queue made from the library or search results still holds it).
     */
    public void onSongRemoved(int songId) {
        recentlyPlayed.removeIf(s -> s.getSongId() == songId);
        boolean wasCurrent = currentSong != null && currentSong.getSongId() == songId;
        if (currentPlaylist != null) currentPlaylist.removeSong(songId);
        if (wasCurrent || (currentPlaylist != null && currentPlaylist.getSongCount() == 0)) stop();
    }

    // ---- history ------------------------------------------------------------

    public void clearHistory() {
        recentlyPlayed.clear();
    }

    /** Used when loading saved data. */
    public void restoreHistory(List<Song> songs) {
        recentlyPlayed.clear();
        for (Song s : songs) {
            if (recentlyPlayed.size() < HISTORY_LIMIT) recentlyPlayed.addLast(s);
        }
    }

    /** Removes a song from the history and returns the positions it had (for undo). */
    public List<Integer> removeFromHistory(int songId) {
        List<Integer> positions = new ArrayList<>();
        for (int i = 0; i < recentlyPlayed.size(); i++) {
            if (recentlyPlayed.get(i).getSongId() == songId) positions.add(i);
        }
        recentlyPlayed.removeIf(s -> s.getSongId() == songId);
        return positions;
    }

    /** Puts history entries back at their old positions (positions are in ascending order). */
    public void restoreIntoHistory(Song song, List<Integer> positions) {
        for (int pos : positions) {
            if (recentlyPlayed.size() >= HISTORY_LIMIT) break;
            recentlyPlayed.add(Math.max(0, Math.min(pos, recentlyPlayed.size())), song);
        }
    }

    public Song getCurrentSong()          { return currentSong; }
    public Playlist getCurrentPlaylist()  { return currentPlaylist; }
    public PlaybackState getState()       { return state; }
    public PlayLog getLog()               { return log; }
    public Clock getClock()               { return clock; }

    /** Newest first. A copy, so the caller cannot change our history. */
    public List<Song> getRecentlyPlayed() {
        return new ArrayList<>(recentlyPlayed);
    }
}
