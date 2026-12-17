package service;

/** Demo songs and playlists shown on first run, so the app never starts empty. */
public final class SeedData {

    private SeedData() { }

    public static void apply(MusicService svc) {
        String[][] songs = {
            {"Blinding Lights", "The Weeknd", "After Hours", "Pop", "200"},
            {"Shape of You", "Ed Sheeran", "Divide", "Pop", "234"},
            {"Bohemian Rhapsody", "Queen", "A Night at the Opera", "Rock", "355"},
            {"Hotel California", "Eagles", "Hotel California", "Rock", "391"},
            {"Smells Like Teen Spirit", "Nirvana", "Nevermind", "Grunge", "301"},
            {"Lose Yourself", "Eminem", "8 Mile", "Hip-Hop", "326"},
            {"Rolling in the Deep", "Adele", "21", "Pop", "228"},
            {"Billie Jean", "Michael Jackson", "Thriller", "Pop", "294"},
            {"Take Five", "Dave Brubeck", "Time Out", "Jazz", "324"},
            {"Levitating", "Dua Lipa", "Future Nostalgia", "Pop", "203"},
            {"Clair de Lune", "Claude Debussy", "Suite bergamasque", "Classical", "300"},
            {"Redbone", "Childish Gambino", "Awaken, My Love!", "R&B", "327"},
        };
        for (String[] s : songs) {
            svc.addSong(s[0], s[1], s[2], s[3], Integer.parseInt(s[4]));
        }
        // a few ratings and favourites so the new screens are not empty on first run
        int[][] rated = {{1, 5}, {3, 5}, {10, 5}, {4, 4}, {8, 4}, {12, 4}, {11, 3}};
        for (int[] r : rated) svc.setRating(r[0], r[1]);
        for (int id : new int[]{1, 3, 11}) svc.toggleFavourite(id);
        add(svc, "Late Night Drive", 1, 10, 7, 12, 8);
        add(svc, "Throwback Rock", 3, 4, 5);
        add(svc, "Focus", 11, 9, 12);
    }

    private static void add(MusicService svc, String name, int... ids) {
        svc.createPlaylist(name);
        for (int id : ids) svc.addSongToPlaylist(name, id);
    }
}
