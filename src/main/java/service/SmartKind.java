package service;

/** The built-in smart playlists. They are not stored: they are recalculated from the library. */
public enum SmartKind {
    MOST_PLAYED("Most played", "The songs you play most, up to 20"),
    FAVOURITES("Favourites", "Songs you marked with a heart"),
    TOP_RATED("Top rated", "Songs rated 4 stars or more"),
    QUICK("Quick tracks", "Songs of 3 minutes or less"),
    NEVER_PLAYED("Not played yet", "Songs you have not played at all"),
    NEW_ADDITIONS("Newly added", "The 10 songs added last");

    private final String label;
    private final String description;

    SmartKind(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label()       { return label; }
    public String description() { return description; }
}
