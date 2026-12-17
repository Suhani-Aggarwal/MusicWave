package service;

import model.Playlist;
import model.Song;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Random-operation test: thousands of random actions (including deletes and undo), checking after
 * every step that the data is still consistent. This is how hidden logic bugs are found.
 */
class FuzzTest {

    private static void checkInvariants(MusicService svc, long seed, int step, String op) {
        String where = " (seed " + seed + ", step " + step + ", after " + op + ")";
        Set<Integer> ids = new HashSet<>();
        for (Song s : svc.library().getAllSongs()) {
            assertTrue(ids.add(s.getSongId()), "duplicate song id" + where);
            assertTrue(s.getRating() >= 0 && s.getRating() <= 5, "rating range" + where);
        }
        Set<String> names = new HashSet<>();
        for (Playlist p : svc.playlists().getAllPlaylists()) {
            assertTrue(names.add(p.getPlaylistName().toLowerCase()), "duplicate playlist name" + where);
            Set<Integer> inList = new HashSet<>();
            for (Song s : p.getSongs()) {
                assertTrue(ids.contains(s.getSongId()), "playlist holds a deleted song" + where);
                assertTrue(inList.add(s.getSongId()), "duplicate song in playlist" + where);
            }
        }
        for (Song s : svc.player().getRecentlyPlayed()) {
            assertTrue(ids.contains(s.getSongId()), "history holds a deleted song" + where);
        }
        assertTrue(svc.player().getRecentlyPlayed().size() <= MusicPlayer.HISTORY_LIMIT, "history cap" + where);
        Playlist q = svc.player().getCurrentPlaylist();
        if (q != null) {
            for (Song s : q.getSongs()) assertTrue(ids.contains(s.getSongId()), "queue holds a deleted song" + where);
        }
        Song cur = svc.player().getCurrentSong();
        if (cur != null) {
            assertTrue(ids.contains(cur.getSongId()), "current song was deleted" + where);
            assertNotNull(q, "playing without a queue" + where);
            // (the current song may have been removed from the queue while it plays: it simply finishes, then the queue carries on)
            assertNotEquals(PlaybackState.STOPPED, svc.player().getState(), "state" + where);
        } else {
            assertEquals(PlaybackState.STOPPED, svc.player().getState(), "state without a song" + where);
        }
        for (var r : svc.player().getLog().all()) {
            assertTrue(ids.contains(r.songId()), "log holds a deleted song" + where);
        }
    }

    @Test
    void randomActionsNeverBreakTheData() {
        for (long seed = 1; seed <= 25; seed++) {
            Random rnd = new Random(seed);
            MusicService svc = new MusicService();
            SeedData.apply(svc);
            for (int step = 0; step < 400; step++) {
                String op = randomOp(svc, rnd);
                checkInvariants(svc, seed, step, op);
            }
        }
    }

    private static String randomOp(MusicService svc, Random rnd) {
        List<Song> songs = svc.library().getAllSongs();
        List<Playlist> pls = svc.playlists().getAllPlaylists();
        int anySong = songs.isEmpty() ? 1 : songs.get(rnd.nextInt(songs.size())).getSongId();
        String anyPl = pls.isEmpty() ? "none" : pls.get(rnd.nextInt(pls.size())).getPlaylistName();
        int op = rnd.nextInt(19);
        switch (op) {
            case 0:  svc.addSong("S" + rnd.nextInt(1000), "A" + rnd.nextInt(5), "", "G" + rnd.nextInt(3), 30 + rnd.nextInt(400)); return "addSong";
            case 1:  svc.deleteSongEverywhere(anySong); return "deleteSong " + anySong;
            case 2:  svc.createPlaylist("P" + rnd.nextInt(8)); return "createPlaylist";
            case 3:  svc.addSongToPlaylist(anyPl, anySong); return "addToPlaylist";
            case 4:  svc.removeSongFromPlaylist(anyPl, anySong); return "removeFromPlaylist";
            case 5:  svc.deletePlaylist(anyPl); return "deletePlaylist " + anyPl;
            case 6:  if (rnd.nextInt(6) == 0) svc.deleteAllPlaylists(); return "deleteAll";
            case 7:
            case 8:  svc.undo(); return "undo";
            case 9:  svc.playPlaylist(anyPl); return "playPlaylist";
            case 10: svc.playSongInList("Library", songs, anySong); return "playSongInList";
            case 11: svc.next(); return "next";
            case 12: svc.previous(); return "previous";
            case 13: svc.songEnded(); return "songEnded";
            case 14: svc.shufflePlaylist(anyPl); svc.shuffleQueue(); return "shuffle";
            case 15: svc.sortPlaylist(anyPl); return "sortPlaylist";
            case 16: svc.setRating(anySong, rnd.nextInt(6)); svc.toggleFavourite(anySong); return "rate";
            case 17: svc.cycleRepeat(); return "repeat";
            default: svc.player().pause(); svc.player().resume(); svc.renamePlaylist(anyPl, "R" + rnd.nextInt(8)); return "pause/rename";
        }
    }
}
