package ui;

import model.OperationResult;
import model.Playlist;
import model.Song;
import service.MusicPlayer;
import service.MusicService;
import service.ListeningReport;
import service.SmartKind;
import service.SongStore;
import service.SqliteStore;
import service.Storage;
import service.PlaylistStatistics;
import service.SearchField;
import service.SortKey;
import util.TimeFormat;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Scanner;

/**
 * The terminal version of MusicWave. All the real work happens in MusicService;
 * this class only asks questions and prints answers. Data is shared with the
 * graphical app (same file), and bad input never crashes it.
 */
public class MusicWaveApp {

    private static final Scanner sc = new Scanner(System.in);
    private static final Path DATA_FILE =
            Paths.get(System.getProperty("musicwave.data", Storage.defaultDatabase().toString()));
    private static MusicService svc;
    private static SongStore store;

    public static void main(String[] args) {
        Storage.Opened opened = Storage.open(DATA_FILE);
        svc = opened.service();
        store = opened.store();
        System.out.println("Data is saved in: " + store.description());
        if (!opened.note().isEmpty()) System.out.println("(" + opened.note() + ")");
        int choice = -1;
        try {
            do {
                printMenu();
                choice = readInt("\nEnter your choice: ");
                handle(choice);
                save();
            } while (choice != 0);
        } catch (NoSuchElementException endOfInput) {
            System.out.println("\nInput closed. Goodbye!");
            save();
        }
    }

    private static void printMenu() {
        System.out.println("\n========== MUSICWAVE ==========");
        System.out.println("1. Add Song to Library");
        System.out.println("2. Display Music Library");
        System.out.println("3. Create Playlist");
        System.out.println("4. Delete Playlist");
        System.out.println("5. Display All Playlists");
        System.out.println("6. Add Song to Playlist");
        System.out.println("7. Remove Song from Playlist");
        System.out.println("8. Play a Playlist");
        System.out.println("9. Next Song");
        System.out.println("10. Previous Song");
        System.out.println("11. Search Songs");
        System.out.println("12. Sort Music Library");
        System.out.println("13. Recently Played");
        System.out.println("14. Playlist Statistics");
        System.out.println("15. Shuffle Playlist");
        System.out.println("16. View Playlist Details");
        System.out.println("17. Remove Song from Library");
        System.out.println("18. Sort a Playlist (A-Z)");
        System.out.println("19. Delete ALL Playlists");
        System.out.println("20. Undo Last Delete" + (svc.canUndo() ? "  (" + svc.undoLabel() + ")" : ""));
        System.out.println("21. Rate a Song (0-5 stars)");
        System.out.println("22. Add / Remove a Favourite");
        System.out.println("23. Smart Playlists");
        System.out.println("24. Repeat Mode (now: " + svc.repeatMode().label() + ")");
        System.out.println("25. Listening Report (last 7 days)");
        System.out.println("26. Top Artists (SQL query)");
        System.out.println("0. Exit");
    }

    private static void handle(int choice) {
        switch (choice) {
            case 1:  addSong(); break;
            case 2:  showSongs(svc.library().getAllSongs(), "MUSIC LIBRARY"); break;
            case 3:  say(svc.createPlaylist(readLine("Enter Playlist Name: "))); break;
            case 4:  say(svc.deletePlaylist(readLine("Enter Playlist Name to Delete: "))); break;
            case 5:  showPlaylists(); break;
            case 6:  addToPlaylist(); break;
            case 7:  removeFromPlaylist(); break;
            case 8:  playPlaylist(); break;
            case 9:  showNowPlaying(svc.next()); break;
            case 10: showNowPlaying(svc.previous()); break;
            case 11: search(); break;
            case 12: sort(); break;
            case 13: showRecent(); break;
            case 14: showStatistics(); break;
            case 15: shuffle(); break;
            case 16: showPlaylistDetails(); break;
            case 17: say(svc.deleteSongEverywhere(readInt("Enter Song ID to remove: "))); break;
            case 18: say(svc.sortPlaylist(readLine("Enter Playlist Name to Sort: "))); break;
            case 19: deleteAllPlaylists(); break;
            case 20: say(svc.undo()); break;
            case 21: say(svc.setRating(readInt("Enter Song ID: "), readInt("Stars (0 clears the rating, 1-5): "))); break;
            case 22: say(svc.toggleFavourite(readInt("Enter Song ID: "))); break;
            case 23: smartPlaylists(); break;
            case 24: say(svc.cycleRepeat()); break;
            case 25: listeningReport(); break;
            case 26: topArtists(); break;
            case 0:  System.out.println("Thank you for using MusicWave!"); break;
            default: System.out.println("Invalid choice! Try again.");
        }
    }

    // ---- actions ------------------------------------------------------------

    private static void deleteAllPlaylists() {
        int n = svc.playlists().getTotalPlaylists();
        if (n == 0) { say(svc.deleteAllPlaylists()); return; }
        String answer = readLine("Delete all " + n + " playlists? Your songs stay. Type yes to confirm: ");
        if (answer.equalsIgnoreCase("yes") || answer.equalsIgnoreCase("y")) {
            say(svc.deleteAllPlaylists());
            System.out.println("(You can bring them back with option 20.)");
        } else {
            System.out.println("Cancelled.");
        }
    }

    private static void smartPlaylists() {
        SmartKind[] kinds = SmartKind.values();
        System.out.println("\n--- SMART PLAYLISTS ---");
        for (int i = 0; i < kinds.length; i++) {
            System.out.println((i + 1) + ". " + kinds[i].label() + "  (" + kinds[i].description() + ")");
        }
        System.out.println((kinds.length + 1) + ". By genre");
        int c = readInt("Choose: ");
        if (c >= 1 && c <= kinds.length) {
            showSmart(svc.smartPlaylist(kinds[c - 1]), kinds[c - 1].label().toUpperCase());
        } else if (c == kinds.length + 1) {
            System.out.println("Genres: " + String.join(", ", svc.genres()));
            String g = readLine("Enter genre: ");
            showSmart(svc.smartPlaylistByGenre(g), "GENRE: " + g.toUpperCase());
        } else {
            System.out.println("Invalid smart playlist choice!");
        }
    }

    private static void showSmart(java.util.List<model.Song> songs, String title) {
        if (songs.isEmpty()) System.out.println("No songs match \"" + title + "\" yet.");
        else showSongs(songs, title);
    }

    private static void listeningReport() {
        ListeningReport r = svc.listeningReport();
        System.out.println("\n--- LISTENING REPORT ---");
        System.out.println("Plays today: " + r.playsToday() + "   Last 7 days: " + r.playsLast7Days()
                + "   Logged in total: " + r.totalLogged());
        r.perDay().forEach((day, n) -> System.out.println(day + "  " + "#".repeat(n) + " " + n));
        if (r.topSongLast7Days() != null) {
            System.out.println("Top song this week: " + r.topSongLast7Days().getTitle() + " (" + r.topSongPlays() + " plays)");
        }
    }

    private static void topArtists() {
        if (!(store instanceof SqliteStore)) {
            System.out.println("This query needs the SQLite database (add the sqlite-jdbc jar; see the README).");
            return;
        }
        try {
            java.util.List<String> top = ((SqliteStore) store).topArtistsBySql(5);
            if (top.isEmpty()) System.out.println("No plays saved yet. Play a song first (the data is saved after every action).");
            else top.forEach(a -> System.out.println("  " + a));
        } catch (java.sql.SQLException e) {
            System.out.println("Database error: " + e.getMessage());
        }
    }

    private static void addSong() {
        String title = readLine("Enter Song Title: ");
        String artist = readLine("Enter Artist Name: ");
        String album = readLine("Enter Album Name (optional): ");
        String genre = readLine("Enter Genre (optional): ");
        int duration = readDuration("Enter Duration (m:ss or seconds): ");
        say(svc.addSong(title, artist, album, genre, duration));
    }

    private static void addToPlaylist() {
        String name = readLine("Enter Playlist Name: ");
        if (svc.playlists().find(name) == null) { System.out.println("Playlist not found!"); return; }
        say(svc.addSongToPlaylist(name, readInt("Enter Song ID to Add: ")));
    }

    private static void removeFromPlaylist() {
        String name = readLine("Enter Playlist Name: ");
        if (svc.playlists().find(name) == null) { System.out.println("Playlist not found!"); return; }
        say(svc.removeSongFromPlaylist(name, readInt("Enter Song ID to Remove: ")));
    }

    private static void playPlaylist() {
        OperationResult r = svc.playPlaylist(readLine("Enter Playlist Name: "));
        if (!r.success()) { say(r); return; }
        System.out.println(r.message());
        showNowPlaying(svc.player().getCurrentSong());
    }

    private static void search() {
        System.out.println("\n1. Search by Title\n2. Search by Artist\n3. Search by Album\n4. Search by Genre\n5. Search everything");
        int c = readInt("Enter choice: ");
        SearchField[] fields = {SearchField.TITLE, SearchField.ARTIST, SearchField.ALBUM, SearchField.GENRE, SearchField.ALL};
        if (c < 1 || c > 5) { System.out.println("Invalid search choice!"); return; }
        String q = readLine("Search for: ");
        List<Song> found = svc.library().search(q, fields[c - 1]);
        if (found.isEmpty()) System.out.println("No songs found.");
        else showSongs(found, "SEARCH RESULTS");
    }

    private static void sort() {
        System.out.println("\n1. Sort by Title\n2. Sort by Duration\n3. Sort by Artist\n4. Sort by Most Played");
        int c = readInt("Enter choice: ");
        SortKey[] keys = {SortKey.TITLE, SortKey.DURATION, SortKey.ARTIST, SortKey.PLAY_COUNT};
        if (c < 1 || c > 4) { System.out.println("Invalid sorting choice!"); return; }
        showSongs(svc.library().sorted(keys[c - 1], c != 4), "MUSIC LIBRARY (sorted)");
    }

    private static void shuffle() {
        String name = readLine("Enter Playlist Name to Shuffle: ");
        OperationResult r = svc.shufflePlaylist(name);
        say(r);
        if (r.success()) showPlaylistDetails(svc.playlists().find(name));
    }

    // ---- display ------------------------------------------------------------

    private static void showSongs(List<Song> songs, String heading) {
        if (songs.isEmpty()) { System.out.println("Music library is empty!"); return; }
        System.out.println("\n========== " + heading + " ==========");
        for (Song s : songs) System.out.println(s);
    }

    private static void showPlaylists() {
        List<Playlist> all = svc.playlists().getAllPlaylists();
        if (all.isEmpty()) { System.out.println("No playlists available!"); return; }
        System.out.println("\n========== YOUR PLAYLISTS ==========");
        for (Playlist p : all) {
            System.out.println("Playlist: " + p.getPlaylistName() + " | Songs: " + p.getSongCount());
        }
    }

    private static void showPlaylistDetails() {
        Playlist p = svc.playlists().find(readLine("Enter Playlist Name: "));
        if (p == null) System.out.println("Playlist not found!");
        else showPlaylistDetails(p);
    }

    private static void showPlaylistDetails(Playlist p) {
        System.out.println("\n========== PLAYLIST DETAILS ==========");
        System.out.println("Playlist Name: " + p.getPlaylistName());
        System.out.println("Total Songs: " + p.getSongCount());
        if (p.getSongCount() == 0) {
            System.out.println("This playlist is empty!");
        } else {
            System.out.println("\nSongs in Playlist:");
            for (Song s : p.getSongs()) System.out.println(s);
        }
        System.out.println("\nTotal Duration: " + TimeFormat.human(p.getTotalDuration()));
        System.out.println("=======================================");
    }

    private static void showNowPlaying(Song song) {
        if (song == null) { System.out.println("No songs available to play!"); return; }
        System.out.println("\nNow Playing:");
        System.out.println(song);
    }

    private static void showRecent() {
        List<Song> recent = svc.player().getRecentlyPlayed();
        if (recent.isEmpty()) { System.out.println("No recently played songs!"); return; }
        System.out.println("\n========== RECENTLY PLAYED (last " + MusicPlayer.HISTORY_LIMIT + " max) ==========");
        for (Song s : recent) System.out.println(s.getTitle() + " - " + s.getArtist());
    }

    private static void showStatistics() {
        PlaylistStatistics.Stats st = svc.stats();
        System.out.println("\n========== MUSIC STATISTICS ==========");
        System.out.println("Total Songs: " + st.totalSongs());
        System.out.println("Total Library Duration: " + TimeFormat.human(st.totalDurationSec()));
        System.out.println("Total Playlists: " + st.totalPlaylists());
        if (st.totalSongs() == 0) {
            System.out.println("No songs available!");
        } else {
            System.out.println(st.mostPlayed() == null
                    ? "Most Played Song: nothing has been played yet"
                    : "Most Played Song: " + st.mostPlayed().getTitle() + " (" + st.mostPlayed().getPlayCount() + " plays)");
            System.out.println("Longest Song: " + st.longest().getTitle() + " (" + TimeFormat.mmss(st.longest().getDuration()) + ")");
            System.out.println("Shortest Song: " + st.shortest().getTitle() + " (" + TimeFormat.mmss(st.shortest().getDuration()) + ")");
            System.out.println("Average Duration: " + TimeFormat.mmss((int) Math.round(st.avgDurationSec())));
        }
        System.out.println("=======================================");
    }

    private static void say(OperationResult r) {
        System.out.println(r.message());
    }

    // ---- safe input (never throws on bad text) -----------------------------

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            String line = sc.nextLine().trim(); // NoSuchElementException on end-of-input is handled in main
            try {
                return Integer.parseInt(line);
            } catch (NumberFormatException e) {
                System.out.println("Please enter a whole number.");
            }
        }
    }

    private static int readDuration(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return TimeFormat.parse(sc.nextLine());
            } catch (IllegalArgumentException e) {
                System.out.println(e.getMessage());
            }
        }
    }

    private static String readLine(String prompt) {
        System.out.print(prompt);
        return sc.nextLine().trim();
    }

    private static void save() {
        try {
            store.save(svc);
        } catch (IOException e) {
            System.out.println("(Could not save data: " + e.getMessage() + ")");
        }
    }
}
