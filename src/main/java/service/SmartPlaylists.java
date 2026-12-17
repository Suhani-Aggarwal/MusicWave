package service;

import model.Song;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** Builds the smart playlists with Java streams, lambdas and Comparators. Never changes the library. */
public final class SmartPlaylists {
    /** "Quick tracks" means this many seconds or less. */
    public static final int QUICK_SECONDS = 180;
    public static final int MIN_TOP_RATING = 4;

    private SmartPlaylists() { }

    private static final Comparator<Song> BY_TITLE =
            Comparator.comparing(Song::getTitle, String.CASE_INSENSITIVE_ORDER);

    public static List<Song> build(SmartKind kind, List<Song> library) {
        switch (kind) {
            case MOST_PLAYED:
                return library.stream()
                        .filter(s -> s.getPlayCount() > 0)
                        .sorted(Comparator.comparingInt(Song::getPlayCount).reversed().thenComparing(BY_TITLE))
                        .limit(20)
                        .collect(Collectors.toList());
            case FAVOURITES:
                return library.stream()
                        .filter(Song::isFavourite)
                        .sorted(BY_TITLE)
                        .collect(Collectors.toList());
            case TOP_RATED:
                return library.stream()
                        .filter(s -> s.getRating() >= MIN_TOP_RATING)
                        .sorted(Comparator.comparingInt(Song::getRating).reversed().thenComparing(BY_TITLE))
                        .collect(Collectors.toList());
            case QUICK:
                return library.stream()
                        .filter(s -> s.getDuration() <= QUICK_SECONDS)
                        .sorted(Comparator.comparingInt(Song::getDuration).thenComparing(BY_TITLE))
                        .collect(Collectors.toList());
            case NEVER_PLAYED:
                return library.stream()
                        .filter(s -> s.getPlayCount() == 0)
                        .sorted(BY_TITLE)
                        .collect(Collectors.toList());
            default: // NEW_ADDITIONS
                return library.stream()
                        .sorted(Comparator.comparingInt(Song::getSongId).reversed())
                        .limit(10)
                        .collect(Collectors.toList());
        }
    }

    /** Songs of one genre (case-insensitive), A-Z. */
    public static List<Song> byGenre(String genre, List<Song> library) {
        return library.stream()
                .filter(s -> s.getGenre().equalsIgnoreCase(genre == null ? "" : genre.trim()))
                .sorted(BY_TITLE)
                .collect(Collectors.toList());
    }

    /** Every genre in the library once, A-Z. */
    public static List<String> genres(List<Song> library) {
        return library.stream()
                .map(Song::getGenre)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .collect(Collectors.toList());
    }
}
