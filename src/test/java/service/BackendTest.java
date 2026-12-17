package service;

import model.OperationResult;
import model.Playlist;
import model.Song;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import util.TimeFormat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/** One test per defect from the audit (B1..B13), plus the core behaviours. */
class BackendTest {

    private MusicService svc;

    @BeforeEach
    void setUp() {
        svc = new MusicService();
        svc.addSong("A", "X", "Al", "Pop", 10);
        svc.addSong("B", "X", "Al", "Rock", 20);
        svc.addSong("C", "Y", "Al2", "Rock", 30);
        svc.createPlaylist("P");
        for (int id = 1; id <= 3; id++) svc.addSongToPlaylist("P", id);
    }

    // B2: removing a song BEFORE the current one must not skip or repeat
    @Test
    void removingEarlierSongDoesNotSkip() {
        svc.playPlaylist("P");                 // A
        assertEquals("B", svc.next().getTitle());
        svc.removeSongFromPlaylist("P", 1);    // remove A (before B)
        assertEquals("C", svc.next().getTitle()); // used to replay B and skip C
    }

    // B3: shuffle / sort while playing keeps the current song
    @Test
    void shuffleAndSortKeepCurrentSong() {
        svc.playPlaylist("P");
        Song playing = svc.player().getCurrentSong();
        svc.playlists().find("P").shuffle(new Random(7));
        assertSame(playing, svc.player().getCurrentSong());
        Playlist p = svc.playlists().find("P");
        int before = p.indexOf(playing);
        Song next = svc.next();
        assertEquals((before + 1) % 3, p.indexOf(next));
        svc.sortPlaylist("P");
        assertEquals(next, svc.player().getCurrentSong());
    }

    // B4: deleting the playing playlist stops the player
    @Test
    void deletingPlayingPlaylistStopsPlayer() {
        svc.playPlaylist("P");
        assertTrue(svc.deletePlaylist("P").success());
        assertEquals(PlaybackState.STOPPED, svc.player().getState());
        assertNull(svc.next());
    }

    // B5: deleting a song cascades everywhere
    @Test
    void deletingSongRemovesItEverywhere() {
        svc.playPlaylist("P");
        assertTrue(svc.deleteSongEverywhere(1).success());
        assertNull(svc.library().getSongById(1));
        assertFalse(svc.playlists().find("P").contains(1));
        assertTrue(svc.player().getRecentlyPlayed().isEmpty());
        assertEquals(PlaybackState.STOPPED, svc.player().getState());
        assertFalse(svc.deleteSongEverywhere(1).success());
    }

    // B6: validation
    @Test
    void validationRejectsBadInput() {
        assertFalse(svc.addSong("", "X", "", "", 100).success());
        assertFalse(svc.addSong("T", "  ", "", "", 100).success());
        assertFalse(svc.addSong("T", "X", "", "", -50).success());
        assertFalse(svc.addSong("T", "X", "", "", 0).success());
        assertFalse(svc.addSong("T", "X", "", "", 90_000).success());
        assertFalse(svc.createPlaylist("   ").success());
        assertFalse(svc.createPlaylist("p").success());          // duplicate, case-insensitive
        assertFalse(svc.updateSong(1, "", "X", "", "", 10).success());
        assertEquals("A", svc.library().getSongById(1).getTitle()); // untouched after failed update
        Song s = svc.library().getSongById(3);
        // blank album/genre fall back to friendly defaults
        svc.updateSong(3, "C", "Y", " ", "", 30);
        assertEquals("Unknown Album", s.getAlbum());
        assertEquals("Unknown", s.getGenre());
    }

    // B7: partial, case-insensitive, multi-field search
    @Test
    void searchIsPartialAndCaseInsensitive() {
        svc.addSong("Blinding Lights", "The Weeknd", "After Hours", "Pop", 200);
        assertEquals(1, svc.library().search("blinding", SearchField.TITLE).size());
        assertEquals(1, svc.library().search("WEEK", SearchField.ARTIST).size());
        assertEquals(1, svc.library().search("after", SearchField.ALBUM).size());
        assertEquals(2, svc.library().search("rock", SearchField.GENRE).size());
        assertEquals(1, svc.library().search("weeknd", SearchField.ALL).size());
        assertEquals(4, svc.library().search("", SearchField.ALL).size());
    }

    // B8: "most played" is empty until something has been played
    @Test
    void mostPlayedIsNullWhenNothingPlayed() {
        assertNull(svc.stats().mostPlayed());
        svc.playPlaylist("P");
        assertEquals("A", svc.stats().mostPlayed().getTitle());
    }

    // B9: history is capped
    @Test
    void historyIsCappedAndClearable() {
        svc.playPlaylist("P");
        for (int i = 0; i < 120; i++) svc.next();
        assertEquals(MusicPlayer.HISTORY_LIMIT, svc.player().getRecentlyPlayed().size());
        svc.player().clearHistory();
        assertTrue(svc.player().getRecentlyPlayed().isEmpty());
    }

    // B10: time formatting and parsing
    @Test
    void timeFormatting() {
        assertEquals("3:20", TimeFormat.mmss(200));
        assertEquals("0:05", TimeFormat.mmss(5));
        assertEquals("1 h 12 min", TimeFormat.human(4320));
        assertEquals("3 min 20 s", TimeFormat.human(200));
        assertEquals(225, TimeFormat.parse("3:45"));
        assertEquals(90, TimeFormat.parse("90"));
        assertThrows(IllegalArgumentException.class, () -> TimeFormat.parse("3:75"));
        assertThrows(IllegalArgumentException.class, () -> TimeFormat.parse("abc"));
    }

    // B11: auto IDs
    @Test
    void idsAreAutoAssignedAndNeverReused() {
        assertEquals(4, svc.library().nextId());
        svc.deleteSongEverywhere(3);
        assertEquals(3, svc.library().nextId()); // highest + 1
    }

    @Test
    void playbackWrapsAndPauseDoesNotCountAPlay() {
        svc.playPlaylist("P");
        assertEquals("C", svc.previous().getTitle());   // wraps backwards
        assertEquals("A", svc.next().getTitle());       // wraps forwards
        int plays = svc.player().getCurrentSong().getPlayCount();
        svc.player().pause();
        svc.player().resume();
        assertEquals(plays, svc.player().getCurrentSong().getPlayCount());
        assertEquals(PlaybackState.PLAYING, svc.player().getState());
    }

    @Test
    void emptyPlaylistCannotBePlayed() {
        svc.createPlaylist("Empty");
        assertFalse(svc.playPlaylist("Empty").success());
        assertFalse(svc.playPlaylist("Nope").success());
    }

    @Test
    void duplicatesInPlaylistAreRejected() {
        OperationResult r = svc.addSongToPlaylist("P", 1);
        assertFalse(r.success());
        assertEquals(3, svc.playlists().find("P").getSongCount());
    }

    @Test
    void playingFromListBuildsAQueue() {
        List<Song> all = svc.library().sorted(SortKey.TITLE, true);
        svc.playSongInList("Library", all, 2);
        assertEquals("B", svc.player().getCurrentSong().getTitle());
        assertEquals("C", svc.next().getTitle());
    }

    @Test
    void sortingModes() {
        assertEquals("C", svc.library().sorted(SortKey.DURATION, false).get(0).getTitle());
        assertEquals("A", svc.library().sorted(SortKey.TITLE, true).get(0).getTitle());
        assertEquals("C", svc.library().sorted(SortKey.ARTIST, false).get(0).getTitle());
    }

    @Test
    void statisticsAreCorrect() {
        PlaylistStatistics.Stats st = svc.stats();
        assertEquals(3, st.totalSongs());
        assertEquals(60, st.totalDurationSec());
        assertEquals(20.0, st.avgDurationSec());
        assertEquals("C", st.longest().getTitle());
        assertEquals("A", st.shortest().getTitle());
        assertEquals(2, st.songsPerGenre().get("Rock"));
    }

    // B12: persistence round trip (including tricky characters)
    @Test
    void persistenceRoundTrip() throws IOException {
        svc.addSong("Tab\there \\ \"quotes\"", "Ärtist", "Al\nbum", "Pop", 61);
        svc.playPlaylist("P");
        svc.next();
        Path file = Files.createTempFile("musicwave", ".txt");
        PersistenceService.save(svc, file);

        MusicService loaded = new MusicService();
        assertTrue(PersistenceService.load(loaded, file));
        assertEquals(4, loaded.library().getTotalSongs());
        Song tricky = loaded.library().getSongById(4);
        assertEquals("Tab\there \\ \"quotes\"", tricky.getTitle());
        assertEquals("Al\nbum", tricky.getAlbum());
        assertEquals(3, loaded.playlists().find("P").getSongCount());
        assertEquals(svc.library().getSongById(2).getPlayCount(), loaded.library().getSongById(2).getPlayCount());
        assertEquals(2, loaded.player().getRecentlyPlayed().size());
        Files.deleteIfExists(file);
    }

    @Test
    void corruptFileFallsBackToSeedData() throws IOException {
        Path dir = Files.createTempDirectory("mw");
        Path file = dir.resolve("data.txt");
        Files.writeString(file, "garbage\nnot a real file");
        MusicService s = PersistenceService.loadOrSeed(file);
        assertTrue(s.library().getTotalSongs() >= 10);          // demo data
        assertTrue(Files.exists(dir.resolve("data.txt.bak")));  // corrupt file kept, not destroyed
    }

    @Test
    void seedDataIsValid() {
        MusicService s = new MusicService();
        SeedData.apply(s);
        assertEquals(12, s.library().getTotalSongs());
        assertEquals(3, s.playlists().getTotalPlaylists());
        assertEquals(5, s.playlists().find("Late Night Drive").getSongCount());
    }
}
