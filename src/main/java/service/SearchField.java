package service;

/** Which song fields a search looks at. */
public enum SearchField {
    ALL("All"), TITLE("Title"), ARTIST("Artist"), ALBUM("Album"), GENRE("Genre");

    private final String label;
    SearchField(String label) { this.label = label; }
    public String label() { return label; }
}
