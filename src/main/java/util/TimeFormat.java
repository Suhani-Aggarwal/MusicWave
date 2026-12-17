package util;

/** Small helpers that turn a number of seconds into text people can read. */
public final class TimeFormat {

    private TimeFormat() { }

    /** 200 -> "3:20", 3725 -> "62:05". Used for song lengths. */
    public static String mmss(int totalSeconds) {
        int s = Math.max(0, totalSeconds);
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    /** 4320 -> "1 h 12 min", 200 -> "3 min 20 s", 45 -> "45 s". Used for totals. */
    public static String human(int totalSeconds) {
        int s = Math.max(0, totalSeconds);
        int h = s / 3600, m = (s % 3600) / 60, sec = s % 60;
        if (h > 0) return h + " h " + m + " min";
        if (m > 0) return sec == 0 ? m + " min" : m + " min " + sec + " s";
        return sec + " s";
    }

    /**
     * Reads "3:20" or "200" (plain seconds) and returns the number of seconds.
     * Throws IllegalArgumentException when the text is not a valid duration.
     */
    public static int parse(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("Duration is required.");
        }
        String t = text.trim();
        try {
            if (t.contains(":")) {
                String[] parts = t.split(":");
                if (parts.length != 2) throw new NumberFormatException();
                int m = Integer.parseInt(parts[0].trim());
                int s = Integer.parseInt(parts[1].trim());
                if (m < 0 || s < 0 || s > 59) throw new NumberFormatException();
                return m * 60 + s;
            }
            return Integer.parseInt(t);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Use m:ss (for example 3:45) or whole seconds.");
        }
    }
}
