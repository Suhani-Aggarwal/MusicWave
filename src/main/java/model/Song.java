package model;

import util.TimeFormat;

import java.util.Objects;

/** One track in the music library. Fields are validated so bad data never gets in. */
public class Song implements Comparable<Song> {

    public static final int MAX_DURATION = 86_400; // 24 hours, in seconds

    private final int songId;
    private String title;
    private String artist;
    private String album;
    private String genre;
    private int duration;
    private int playCount;
    private int rating;          // 0 = not rated, 1..5 stars
    private boolean favourite;

    public Song(int songId, String title, String artist,
                String album, String genre, int duration) {
        this(songId, title, artist, album, genre, duration, 0);
    }

    /** Longer constructor, also used when loading saved data (play count is restored). */
    public Song(int songId, String title, String artist,
                String album, String genre, int duration, int playCount) {
        this(songId, title, artist, album, genre, duration, playCount, 0, false);
    }

    /** Full constructor, used when loading saved data (rating and favourite are restored too). */
    public Song(int songId, String title, String artist,
                String album, String genre, int duration, int playCount,
                int rating, boolean favourite) {
        if (songId <= 0) {
            throw new IllegalArgumentException("Song ID must be a positive number.");
        }
        if (playCount < 0) {
            throw new IllegalArgumentException("Play count cannot be negative.");
        }
        this.songId = songId;
        this.title = requireText(title, "Title");
        this.artist = requireText(artist, "Artist");
        this.album = optionalText(album, "Unknown Album");
        this.genre = optionalText(genre, "Unknown");
        this.duration = requireDuration(duration);
        this.playCount = playCount;
        this.rating = requireRating(rating);
        this.favourite = favourite;
    }

    // ---- validation helpers -------------------------------------------------

    private static String requireText(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " cannot be empty.");
        }
        return value.trim();
    }

    private static String optionalText(String value, String fallback) {
        return (value == null || value.trim().isEmpty()) ? fallback : value.trim();
    }

    private static int requireDuration(int seconds) {
        if (seconds < 1 || seconds > MAX_DURATION) {
            throw new IllegalArgumentException(
                    "Duration must be between 1 second and 24 hours.");
        }
        return seconds;
    }

    private static int requireRating(int stars) {
        if (stars < 0 || stars > 5) {
            throw new IllegalArgumentException("Rating must be between 0 and 5 stars.");
        }
        return stars;
    }

    // ---- getters ------------------------------------------------------------

    public int getSongId()    { return songId; }
    public String getTitle()  { return title; }
    public String getArtist() { return artist; }
    public String getAlbum()  { return album; }
    public String getGenre()  { return genre; }
    public int getDuration()  { return duration; }
    public int getPlayCount() { return playCount; }
    public int getRating()    { return rating; }
    public boolean isFavourite() { return favourite; }

    // ---- setters (validated) ------------------------------------------------

    public void setTitle(String title)   { this.title = requireText(title, "Title"); }
    public void setArtist(String artist) { this.artist = requireText(artist, "Artist"); }
    public void setAlbum(String album)   { this.album = optionalText(album, "Unknown Album"); }
    public void setGenre(String genre)   { this.genre = optionalText(genre, "Unknown"); }
    public void setDuration(int duration) { this.duration = requireDuration(duration); }

    public void setRating(int stars) { this.rating = requireRating(stars); }
    public void setFavourite(boolean favourite) { this.favourite = favourite; }
    public void incrementPlayCount() { playCount++; }

    // ---- Comparable / equality ---------------------------------------------

    /** Natural order: alphabetical by title, ignoring case. */
    @Override
    public int compareTo(Song other) {
        return this.title.compareToIgnoreCase(other.title);
    }

    /** Two songs are the same song when they have the same ID. */
    @Override
    public boolean equals(Object o) {
        return o instanceof Song other && other.songId == songId;
    }

    @Override
    public int hashCode() {
        return Objects.hash(songId);
    }

    @Override
    public String toString() {
        return "Song ID: " + songId +
               " | Title: " + title +
               " | Artist: " + artist +
               " | Album: " + album +
               " | Genre: " + genre +
               " | Duration: " + TimeFormat.mmss(duration) +
               " | Plays: " + playCount +
               " | Rating: " + (rating == 0 ? "-" : rating + "/5") +
               (favourite ? " | Favourite" : "");
    }
}
