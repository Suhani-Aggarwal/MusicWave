package service;

import model.Song;

import java.time.LocalDate;
import java.util.Map;

/** A small summary of the dated listening log (see PlayLog). */
public record ListeningReport(int playsToday, int playsLast7Days, int totalLogged,
                              Map<LocalDate, Integer> perDay,
                              Song topSongLast7Days, int topSongPlays) { }
