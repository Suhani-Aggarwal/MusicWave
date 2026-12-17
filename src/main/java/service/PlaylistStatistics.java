package service;

import model.Song;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Works out numbers about the library. Returns data; it does not print. */
public class PlaylistStatistics {

    /** Everything the statistics screen needs, in one immutable bundle. */
    public record Stats(int totalSongs, int totalPlaylists, int totalDurationSec,
                        double avgDurationSec, Song mostPlayed, Song longest, Song shortest,
                        Map<String, Integer> songsPerGenre, List<Song> topPlayed) { }

    private final MusicLibrary library;
    private final PlaylistManager playlistManager;

    public PlaylistStatistics(MusicLibrary library, PlaylistManager playlistManager) {
        this.library = library;
        this.playlistManager = playlistManager;
    }

    public Stats compute() {
        List<Song> songs = library.getAllSongs();
        int total = 0;
        Song longest = null, shortest = null, mostPlayed = null;

        for (Song s : songs) {
            total += s.getDuration();
            if (longest == null || s.getDuration() > longest.getDuration()) longest = s;
            if (shortest == null || s.getDuration() < shortest.getDuration()) shortest = s;
            // "Most played" only counts songs that were actually played (fixes the 0-plays bug).
            if (s.getPlayCount() > 0
                    && (mostPlayed == null || s.getPlayCount() > mostPlayed.getPlayCount())) {
                mostPlayed = s;
            }
        }

        Map<String, Integer> genres = new LinkedHashMap<>();
        for (Song s : songs) genres.merge(s.getGenre(), 1, Integer::sum);
        Map<String, Integer> sortedGenres = new LinkedHashMap<>();
        genres.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue())
                .forEach(e -> sortedGenres.put(e.getKey(), e.getValue()));

        List<Song> top = new ArrayList<>();
        for (Song s : songs) if (s.getPlayCount() > 0) top.add(s);
        top.sort((a, b) -> b.getPlayCount() - a.getPlayCount());
        if (top.size() > 5) top = new ArrayList<>(top.subList(0, 5));

        double avg = songs.isEmpty() ? 0 : (double) total / songs.size();
        return new Stats(songs.size(), playlistManager.getTotalPlaylists(), total, avg,
                mostPlayed, longest, shortest, sortedGenres, top);
    }
}
