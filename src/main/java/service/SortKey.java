package service;

/** The ways the music library can be sorted. */
public enum SortKey {
    TITLE("Title"), ARTIST("Artist"), DURATION("Duration"), PLAY_COUNT("Most played");

    private final String label;
    SortKey(String label) { this.label = label; }
    public String label() { return label; }
}
