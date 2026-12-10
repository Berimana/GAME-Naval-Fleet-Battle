package com.navalbattle.service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * One finished battle, as stored in the Hall of Fame file (one CSV line per record).
 */
public record GameRecord(LocalDateTime date, String winner, String winnerFlag, String loser,
                         int shots, double accuracy, long seconds, String mode) {

    static final DateTimeFormatter FORMAT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    public String toCsv() {
        return String.join(",", date.format(FORMAT), clean(winner), winnerFlag, clean(loser),
                String.valueOf(shots), String.format(Locale.ROOT, "%.1f", accuracy),
                String.valueOf(seconds), mode);
    }

    public static GameRecord fromCsv(String line) {
        String[] p = line.split(",");
        if (p.length != 8) {
            throw new IllegalArgumentException("Bad record: " + line);
        }
        return new GameRecord(LocalDateTime.parse(p[0], FORMAT), p[1], p[2], p[3],
                Integer.parseInt(p[4]), Double.parseDouble(p[5]), Long.parseLong(p[6]), p[7]);
    }

    /** Commas would break our simple CSV format, so we remove them from names. */
    private static String clean(String s) {
        return s.replace(",", " ").replace("\n", " ");
    }

    public String durationText() {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }
}
