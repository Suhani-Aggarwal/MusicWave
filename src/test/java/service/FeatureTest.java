package service;

import model.OperationResult;
import model.Playlist;
import model.Song;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** Tests for the round-2 features: JDBC storage, dated history, ratings, repeat, smart playlists, undo. */
class FeatureTest {

    private MusicService svc;

    @BeforeEach
    void setUp() {
        svc = new MusicService();
        svc.addSong("A", "X", "Al", "Pop", 100);   // id 1, quick
        svc.addSong("B", "X", "Al", "Rock", 200);  // id 2
        svc.addSong("C", "Y", "Al2", "Rock", 300); // id 3
        svc.createPlaylist("P");
        for (int id = 1; id <= 3; id++) svc.addSongToPlaylist("P", id);
    }

    private static List<String> titles(List<Song> songs) {
        return songs.stream().map(Song::getTitle).collect(Collectors.toList());
    }

    // ---- ratings and favourites ------------------------------------------------

    @Test
    void ratingsAreValidatedAndFavouritesToggle() {
        assertTrue(svc.setRating(1, 5).success());
        assertEquals(5, svc.library().getSongById(1).getRating());
        assertFalse(svc.setRating(1, 6).success());
        assertFalse(svc.setRating(1, -1).success());
        assertEquals(5, svc.library().getSongById(1).getRating());   // a bad value changes nothing
        assertFalse(svc.setRating(99, 3).success());

        assertTrue(svc.toggleFavourite(2).success());
        assertTrue(svc.library().getSongById(2).isFavourite());
        svc.toggleFavourite(2);
        assertFalse(svc.library().getSongById(2).isFavourite());
    }

    // ---- repeat modes ---------------------------------------------------------

    @Test
    void repeatOffStopsAfterTheLastSong() {
        svc.playPlaylist("P");
        assertEquals("B", svc.songEnded().getTitle());
        assertEquals("C", svc.songEnded().getTitle());
        assertNull(svc.songEnded());                       // the last song ended: playback stops
        assertEquals(PlaybackState.STOPPED, svc.player().getState());
    }

    @Test
    void repeatAllWrapsAndRepeatOneReplays() {
        svc.player().setRepeatMode(RepeatMode.ALL);
        svc.playPlaylist("P");
        svc.songEnded(); svc.songEnded();
        assertEquals("A", svc.songEnded().getTitle());     // wrapped

        svc.player().setRepeatMode(RepeatMode.ONE);
        int before = svc.library().getSongById(1).getPlayCount();
        assertEquals("A", svc.songEnded().getTitle());     // same song again
        assertEquals(before + 1, svc.library().getSongById(1).getPlayCount());
        assertEquals("B", svc.next().getTitle());          // the Next button still moves on
    }

    @Test
    void repeatModeCyclesAndParses() {
        assertEquals(RepeatMode.OFF, svc.repeatMode());
        svc.cycleRepeat(); assertEquals(RepeatMode.ALL, svc.repeatMode());
        svc.cycleRepeat(); assertEquals(RepeatMode.ONE, svc.repeatMode());
        svc.cycleRepeat(); assertEquals(RepeatMode.OFF, svc.repeatMode());
        assertEquals(RepeatMode.ONE, RepeatMode.parse("one"));
        assertEquals(RepeatMode.OFF, RepeatMode.parse("nonsense"));
    }

    // ---- smart playlists ------------------------------------------------------

    @Test
    void smartPlaylistsFilterAndSort() {
        svc.setRating(3, 5); svc.setRating(2, 4); svc.setRating(1, 2);
        svc.toggleFavourite(2);
        svc.playPlaylist("P"); svc.next();                 // A=1 play, B=1 play
        svc.player().stop();
        svc.playSongInList("L", svc.library().getAllSongs(), 2);   // B=2 plays

        assertEquals(List.of("B", "A"), titles(svc.smartPlaylist(SmartKind.MOST_PLAYED)));
        assertEquals(List.of("C", "B"), titles(svc.smartPlaylist(SmartKind.TOP_RATED)));
        assertEquals(List.of("B"), titles(svc.smartPlaylist(SmartKind.FAVOURITES)));
        assertEquals(List.of("A"), titles(svc.smartPlaylist(SmartKind.QUICK)));        // 100 s only
        assertEquals(List.of("C"), titles(svc.smartPlaylist(SmartKind.NEVER_PLAYED)));
        assertEquals(List.of("C", "B", "A"), titles(svc.smartPlaylist(SmartKind.NEW_ADDITIONS)));
        assertEquals(List.of("B", "C"), titles(svc.smartPlaylistByGenre("rock")));
        assertEquals(List.of("Pop", "Rock"), svc.genres());
    }

    // ---- dated listening log --------------------------------------------------

    @Test
    void listeningReportCountsPlaysPerDay() {
        MutableClock clock = new MutableClock(LocalDate.of(2026, 12, 1));
        MusicService s = new MusicService(new MusicPlayer(clock));
        s.addSong("A", "X", "Al", "Pop", 100);
        s.addSong("B", "X", "Al", "Pop", 100);
        s.createPlaylist("P"); s.addSongToPlaylist("P", 1); s.addSongToPlaylist("P", 2);

        s.playPlaylist("P");                      // 1 play on 1 Dec (A)
        clock.setDay(LocalDate.of(2026, 12, 5));
        s.next(); s.next();                       // B, A on 5 Dec
        clock.setDay(LocalDate.of(2026, 12, 9));  // 1 Dec is now 8 days ago: outside the 7 day window
        s.next();                                 // B on 9 Dec

        ListeningReport r = s.listeningReport();
        assertEquals(1, r.playsToday());
        assertEquals(3, r.playsLast7Days());      // 5 Dec (2) + 9 Dec (1); the 1 Dec play is too old
        assertEquals(4, r.totalLogged());
        assertEquals(7, r.perDay().size());
        assertEquals(2, r.perDay().get(LocalDate.of(2026, 12, 5)));
        assertEquals(0, r.perDay().get(LocalDate.of(2026, 12, 8)));
        assertNotNull(r.topSongLast7Days());
    }

    // ---- undo -------------------------------------------------------------------

    @Test
    void undoDeleteSongRestoresEverything() {
        svc.setRating(2, 4);
        svc.playPlaylist("P");                    // A plays
        svc.next();                               // B plays (history + log)
        svc.next();                               // C plays
        int logBefore = svc.player().getLog().size();
        int historyBefore = svc.player().getRecentlyPlayed().size();

        assertTrue(svc.deleteSongEverywhere(2).success());
        assertNull(svc.library().getSongById(2));
        assertFalse(svc.playlists().find("P").contains(2));
        assertTrue(svc.canUndo());
        assertTrue(svc.undoLabel().contains("B"));

        assertTrue(svc.undo().success());
        assertEquals(List.of("A", "B", "C"), titles(svc.library().getAllSongs()));     // same position
        assertEquals(List.of("A", "B", "C"), titles(svc.playlists().find("P").getSongs()));
        assertEquals(4, svc.library().getSongById(2).getRating());                     // rating kept
        assertEquals(1, svc.library().getSongById(2).getPlayCount());                  // plays kept
        assertEquals(historyBefore, svc.player().getRecentlyPlayed().size());
        assertEquals(logBefore, svc.player().getLog().size());
        assertFalse(svc.canUndo());
    }

    @Test
    void undoDeletePlaylistsAndOrder() {
        svc.createPlaylist("Q");
        svc.createPlaylist("R");
        svc.addSongToPlaylist("Q", 1);

        assertTrue(svc.deletePlaylist("Q").success());
        assertTrue(svc.deleteAllPlaylists().success());          // P and R
        assertEquals(0, svc.playlists().getTotalPlaylists());

        assertTrue(svc.undo().success());                        // brings back P and R
        assertEquals(2, svc.playlists().getTotalPlaylists());
        assertTrue(svc.undo().success());                        // brings back Q
        assertEquals(List.of("Q", "P", "R").size(), svc.playlists().getTotalPlaylists());
        assertEquals(1, svc.playlists().find("Q").getSongCount());
        assertEquals(3, svc.playlists().find("P").getSongCount());
        assertFalse(svc.undo().success());                       // nothing left
    }

    @Test
    void undoPlaylistFailsGracefullyWhenNameIsTaken() {
        svc.deletePlaylist("P");
        svc.createPlaylist("p");                                 // same name, different case
        OperationResult r = svc.undo();
        assertFalse(r.success());
        assertTrue(r.message().contains("already exists"));
    }

    @Test
    void undoOnlyRemembersTwentySteps() {
        for (int i = 0; i < UndoManager.LIMIT + 5; i++) {
            svc.createPlaylist("X" + i);
            svc.deletePlaylist("X" + i);
        }
        int n = 0;
        while (svc.canUndo()) { svc.undo(); n++; }
        assertEquals(UndoManager.LIMIT, n);
    }

    // ---- delete all playlists -------------------------------------------------

    @Test
    void deleteAllPlaylistsStopsPlayerAndKeepsSongs() {
        svc.createPlaylist("Q");
        svc.playPlaylist("Q".equals("Q") ? "P" : "P");
        assertEquals(PlaybackState.PLAYING, svc.player().getState());
        OperationResult r = svc.deleteAllPlaylists();
        assertTrue(r.success());
        assertTrue(r.message().contains("2"));
        assertEquals(0, svc.playlists().getTotalPlaylists());
        assertEquals(3, svc.library().getTotalSongs());          // songs stay
        assertEquals(PlaybackState.STOPPED, svc.player().getState());
        assertFalse(svc.deleteAllPlaylists().success());         // nothing left to delete
    }

    // ---- logic bugs found while reviewing -------------------------------------

    @Test
    void deletedSongLeavesTheTemporaryQueue() {
        // playing from the library makes a temporary queue; deleting another song must remove it from there too
        svc.playSongInList("Library", svc.library().getAllSongs(), 1);   // A plays
        svc.deleteSongEverywhere(2);                                     // delete B
        assertEquals("C", svc.next().getTitle());                        // used to play the deleted B
        assertEquals("A", svc.next().getTitle());
    }

    @Test
    void longQueueNamesDoNotCrash() {
        String longName = "Search results for a really really long search phrase that goes on";
        assertTrue(svc.playSongInList(longName, svc.library().getAllSongs(), 1).success());
        assertTrue(svc.player().getCurrentPlaylist().getPlaylistName().length() <= 40);
        assertTrue(svc.playSongInList("   ", svc.library().getAllSongs(), 1).success());
    }

    // ---- storage ----------------------------------------------------------------

    @Test
    void sqliteRoundTripKeepsEverything(@TempDir Path dir) throws Exception {
        MusicService a = new MusicService();
        SeedData.apply(a);
        a.playPlaylist("Late Night Drive"); a.next();
        a.cycleRepeat();
        a.deleteAllPlaylists(); a.undo();
        SqliteStore store = new SqliteStore(dir.resolve("t.db"));
        store.save(a);
        store.save(a);                                           // saving twice must not duplicate rows

        MusicService b = new MusicService();
        assertTrue(new SqliteStore(dir.resolve("t.db")).load(b));
        assertEquals(a.library().getTotalSongs(), b.library().getTotalSongs());
        assertEquals(titles(a.library().getAllSongs()), titles(b.library().getAllSongs()));
        assertEquals(5, b.library().getSongById(1).getRating());
        assertTrue(b.library().getSongById(1).isFavourite());
        assertEquals(a.library().getSongById(1).getPlayCount(), b.library().getSongById(1).getPlayCount());
        assertEquals(3, b.playlists().getTotalPlaylists());
        assertEquals(titles(a.playlists().find("Late Night Drive").getSongs()),
                titles(b.playlists().find("Late Night Drive").getSongs()));            // order kept
        assertEquals(titles(a.player().getRecentlyPlayed()), titles(b.player().getRecentlyPlayed()));
        assertEquals(a.player().getLog().size(), b.player().getLog().size());
        assertEquals(RepeatMode.ALL, b.repeatMode());
        assertFalse(store.topArtistsBySql(3).isEmpty());                              // SQL GROUP BY works
    }

    @Test
    void sqliteTextAndUnicodeSurvive(@TempDir Path dir) throws Exception {
        MusicService a = new MusicService();
        a.addSong("It's \"quoted\"; DROP TABLE songs;--", "Beyonc\u00E9", "\u4F60\u597D", "R&B", 61);
        SqliteStore store = new SqliteStore(dir.resolve("u.db"));
        store.save(a);
        MusicService b = new MusicService();
        assertTrue(store.load(b));
        assertEquals("It's \"quoted\"; DROP TABLE songs;--", b.library().getSongById(1).getTitle());
        assertEquals("Beyonc\u00E9", b.library().getSongById(1).getArtist());
    }

    @Test
    void emptyOrCorruptDatabaseFallsBackToSeedData(@TempDir Path dir) throws Exception {
        Path corrupt = dir.resolve("bad.db");
        Files.writeString(corrupt, "this is not a database");
        Storage.Opened o = Storage.open(corrupt);
        assertEquals(12, o.service().library().getTotalSongs());
        assertTrue(Files.exists(dir.resolve("bad.db.bak")));     // the damaged file is kept

        Path fresh = dir.resolve("fresh.db");                    // does not exist yet
        Storage.Opened f = Storage.open(fresh);
        assertEquals(12, f.service().library().getTotalSongs());
    }

    @Test
    void emptyLibraryStaysEmptyAfterSaveAndLoad(@TempDir Path dir) throws Exception {
        SqliteStore store = new SqliteStore(dir.resolve("e.db"));
        store.save(new MusicService());                          // the user deleted everything
        MusicService b = new MusicService();
        assertTrue(store.load(b));
        assertEquals(0, b.library().getTotalSongs());
    }

    @Test
    void oldTextFileIsImportedIntoTheDatabaseOnFirstRun(@TempDir Path dir) throws Exception {
        MusicService old = new MusicService();
        old.addSong("Old Song", "Me", "", "Pop", 90);
        PersistenceService.save(old, dir.resolve("data.txt"));
        Storage.Opened o = Storage.open(dir.resolve("musicwave.db"));
        assertEquals(1, o.service().library().getTotalSongs());
        assertEquals("Old Song", o.service().library().getSongById(1).getTitle());
        o.store().save(o.service());
        assertTrue(Files.exists(dir.resolve("musicwave.db")));
    }

    @Test
    void textStoreKeepsNewFieldsAndReadsOldFiles(@TempDir Path dir) throws Exception {
        svc.setRating(1, 4); svc.toggleFavourite(1); svc.cycleRepeat();
        svc.playPlaylist("P");
        TextFileStore store = new TextFileStore(dir.resolve("d.txt"));
        store.save(svc);
        MusicService b = new MusicService();
        assertTrue(store.load(b));
        assertEquals(4, b.library().getSongById(1).getRating());
        assertTrue(b.library().getSongById(1).isFavourite());
        assertEquals(RepeatMode.ALL, b.repeatMode());
        assertEquals(1, b.player().getLog().size());

        // a version 1 file (no rating, favourite, log or settings) must still load
        Files.writeString(dir.resolve("v1.txt"),
                "MUSICWAVE\t1\nS\t1\tOld\tArtist\tAlbum\tPop\t120\t3\nP\tMix\t1\nR\t1\n");
        MusicService c = new MusicService();
        assertTrue(new TextFileStore(dir.resolve("v1.txt")).load(c));
        assertEquals(3, c.library().getSongById(1).getPlayCount());
        assertEquals(0, c.library().getSongById(1).getRating());
        assertEquals(RepeatMode.OFF, c.repeatMode());
    }

    // ---- a clock the tests can move ---------------------------------------------

    private static final class MutableClock extends Clock {
        private LocalDate day;
        MutableClock(LocalDate day) { this.day = day; }
        void setDay(LocalDate d) { this.day = d; }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return day.atTime(12, 0).toInstant(ZoneOffset.UTC); }
    }
}
