package service;

import model.Playlist;
import model.PlayRecord;
import model.Song;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Saves and loads the app's data as a small tab-separated text file
 * (default: ~/.musicwave/data.txt). Plain Java, no libraries needed.
 * This is the "text" storage; SqliteStore is the database version of the same job.
 *
 * Line types:   S = song (rating and favourite are optional extra fields, so version 1 files still load),
 *               P = playlist (with song IDs),  R = recently played IDs,
 *               L = one entry of the dated listening log,  X = a setting (for example repeat mode)
 */
public final class PersistenceService {

    private static final String HEADER = "MUSICWAVE\t2";

    private PersistenceService() { }

    public static Path defaultPath() {
        return Paths.get(System.getProperty("user.home"), ".musicwave", "data.txt");
    }

    // ---- save ---------------------------------------------------------------

    public static void save(MusicService svc, Path file) throws IOException {
        StringBuilder sb = new StringBuilder(HEADER).append('\n');
        for (Song s : svc.library().getAllSongs()) {
            sb.append("S\t").append(s.getSongId())
              .append('\t').append(esc(s.getTitle()))
              .append('\t').append(esc(s.getArtist()))
              .append('\t').append(esc(s.getAlbum()))
              .append('\t').append(esc(s.getGenre()))
              .append('\t').append(s.getDuration())
              .append('\t').append(s.getPlayCount())
              .append('\t').append(s.getRating())
              .append('\t').append(s.isFavourite() ? 1 : 0).append('\n');
        }
        for (Playlist p : svc.playlists().getAllPlaylists()) {
            sb.append("P\t").append(esc(p.getPlaylistName())).append('\t').append(ids(p.getSongs())).append('\n');
        }
        sb.append("R\t").append(ids(svc.player().getRecentlyPlayed())).append('\n');
        for (PlayRecord r : svc.player().getLog().all()) {
            sb.append("L\t").append(r.songId()).append('\t').append(r.playedAt()).append('\n');
        }
        sb.append("X\trepeat\t").append(svc.player().getRepeatMode().name()).append('\n');

        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, sb.toString().getBytes(StandardCharsets.UTF_8));
        // Write to a temp file first, then swap, so a crash mid-save can't corrupt the data.
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
    }

    // ---- load ---------------------------------------------------------------

    /**
     * Loads data into an EMPTY service. Returns false when there is no usable file
     * (a corrupt file is renamed to .bak so nothing is lost).
     */
    public static boolean load(MusicService svc, Path file) {
        if (!Files.exists(file)) return false;
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !lines.get(0).startsWith("MUSICWAVE")) {
                throw new IOException("Not a MusicWave data file");
            }
            List<String[]> playlistLines = new ArrayList<>();
            String[] recentLine = null;
            List<PlayRecord> logRecords = new ArrayList<>();
            for (String line : lines.subList(1, lines.size())) {
                if (line.isEmpty()) continue;
                String[] f = line.split("\t", -1);
                switch (f[0]) {
                    case "S":
                        int rating = f.length > 8 ? Integer.parseInt(f[8]) : 0;
                        boolean fav = f.length > 9 && "1".equals(f[9]);
                        svc.library().addSong(new Song(Integer.parseInt(f[1]), unesc(f[2]), unesc(f[3]),
                                unesc(f[4]), unesc(f[5]), Integer.parseInt(f[6]), Integer.parseInt(f[7]),
                                rating, fav));
                        break;
                    case "L":
                        logRecords.add(new PlayRecord(Integer.parseInt(f[1]), LocalDateTime.parse(f[2])));
                        break;
                    case "X":
                        if (f.length > 2 && "repeat".equals(f[1])) svc.player().setRepeatMode(RepeatMode.parse(f[2]));
                        break;
                    case "P": playlistLines.add(f); break;
                    case "R": recentLine = f; break;
                    default: break;
                }
            }
            for (String[] f : playlistLines) {
                String name = unesc(f[1]);
                svc.playlists().create(name);
                for (int id : parseIds(f.length > 2 ? f[2] : "")) svc.addSongToPlaylist(name, id);
            }
            if (recentLine != null && recentLine.length > 1) {
                List<Song> history = new ArrayList<>();
                for (int id : parseIds(recentLine[1])) {
                    Song s = svc.library().getSongById(id);
                    if (s != null) history.add(s);
                }
                svc.player().restoreHistory(history);
            }
            // keep only log entries of songs that still exist
            logRecords.removeIf(r -> svc.library().getSongById(r.songId()) == null);
            svc.player().getLog().replaceAll(logRecords);
            return true;
        } catch (Exception e) {
            try {
                Files.move(file, file.resolveSibling(file.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) { }
            return false;
        }
    }

    /**
     * Returns a ready-to-use service: the saved data if the file is readable,
     * otherwise a fresh one filled with demo data. A failed load never leaves
     * half-loaded data behind because we simply start over with a new service.
     */
    public static MusicService loadOrSeed(Path file) {
        MusicService svc = new MusicService();
        if (load(svc, file)) return svc;
        svc = new MusicService();
        SeedData.apply(svc);
        return svc;
    }

    // ---- small helpers ------------------------------------------------------

    private static String ids(List<Song> songs) {
        StringBuilder sb = new StringBuilder();
        for (Song s : songs) {
            if (sb.length() > 0) sb.append(',');
            sb.append(s.getSongId());
        }
        return sb.toString();
    }

    private static List<Integer> parseIds(String text) {
        List<Integer> out = new ArrayList<>();
        if (text == null || text.trim().isEmpty()) return out;
        for (String part : text.split(",")) out.add(Integer.parseInt(part.trim()));
        return out;
    }

    /** Escape backslash, tab and newlines so text can never break the file format. */
    static String esc(String s) {
        return s.replace("\\", "\\\\").replace("\t", "\\t").replace("\n", "\\n").replace("\r", "\\r");
    }

    static String unesc(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                sb.append(n == 't' ? '\t' : n == 'n' ? '\n' : n == 'r' ? '\r' : n);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
