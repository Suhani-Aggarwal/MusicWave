package service;

import model.PlayRecord;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The dated listening log: one record every time a song starts. It is longer than the
 * "recently played" list (which keeps 50) so the app can answer "how much did I listen
 * this week?". Oldest record first; the oldest are dropped after LIMIT entries.
 */
public class PlayLog {
    public static final int LIMIT = 2000;

    private final ArrayList<PlayRecord> records = new ArrayList<>();

    public void add(int songId, LocalDateTime when) {
        records.add(new PlayRecord(songId, when));
        while (records.size() > LIMIT) records.remove(0);
    }

    /** A copy, oldest first. */
    public List<PlayRecord> all() {
        return new ArrayList<>(records);
    }

    public int size() {
        return records.size();
    }

    /** Removes every record of a song and returns them (so undo can put them back). */
    public List<PlayRecord> removeSong(int songId) {
        List<PlayRecord> removed = new ArrayList<>();
        for (PlayRecord r : records) {
            if (r.songId() == songId) removed.add(r);
        }
        records.removeAll(removed);
        return removed;
    }

    /** Adds records back, keeping the log in time order. */
    public void restore(List<PlayRecord> back) {
        records.addAll(back);
        records.sort((a, b) -> a.playedAt().compareTo(b.playedAt()));
        while (records.size() > LIMIT) records.remove(0);
    }

    /** Replaces the whole log (used when loading saved data). */
    public void replaceAll(List<PlayRecord> loaded) {
        records.clear();
        restore(loaded);
    }

    public void clear() {
        records.clear();
    }

    public int countOn(LocalDate day) {
        int n = 0;
        for (PlayRecord r : records) {
            if (r.playedAt().toLocalDate().equals(day)) n++;
        }
        return n;
    }

    /** Plays per day for the `days` days ending on lastDay (oldest first, zeros included). */
    public Map<LocalDate, Integer> perDay(LocalDate lastDay, int days) {
        Map<LocalDate, Integer> map = new LinkedHashMap<>();
        for (int i = days - 1; i >= 0; i--) map.put(lastDay.minusDays(i), 0);
        for (PlayRecord r : records) {
            map.computeIfPresent(r.playedAt().toLocalDate(), (d, n) -> n + 1);
        }
        return map;
    }

    /** Records from the first moment of `firstDay` onwards. */
    public List<PlayRecord> since(LocalDate firstDay) {
        List<PlayRecord> out = new ArrayList<>();
        for (PlayRecord r : records) {
            if (!r.playedAt().toLocalDate().isBefore(firstDay)) out.add(r);
        }
        return out;
    }
}
