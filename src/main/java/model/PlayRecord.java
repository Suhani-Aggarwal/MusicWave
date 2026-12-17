package model;

import java.time.LocalDateTime;

/** One entry of the dated listening log: which song started, and when. */
public record PlayRecord(int songId, LocalDateTime playedAt) { }
