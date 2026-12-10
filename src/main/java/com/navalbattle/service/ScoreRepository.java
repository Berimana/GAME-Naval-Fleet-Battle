package com.navalbattle.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Saves finished games to a small CSV file in the user's home folder.
 * <p>
 * LEARNING NOTES:
 * <ul>
 *   <li>{@code java.nio.file} ({@link Path}, {@link Files}) is the modern file API.</li>
 *   <li>The Stream API sorts and limits the leaderboard in one readable expression.</li>
 *   <li>{@link Logger} (java.util.logging) reports problems without crashing the game.</li>
 * </ul>
 */
public class ScoreRepository {

    private static final Logger LOG = Logger.getLogger(ScoreRepository.class.getName());
    private final Path file;

    public ScoreRepository() {
        this(Path.of(System.getProperty("user.home"), ".naval-fleet-battle", "hall-of-fame.csv"));
    }

    public ScoreRepository(Path file) {
        this.file = file;
    }

    public void save(GameRecord record) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, record.toCsv() + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not save score to " + file, e);
        }
    }

    public List<GameRecord> loadAll() {
        if (!Files.exists(file)) {
            return List.of();
        }
        List<GameRecord> records = new ArrayList<>();
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                if (line.isBlank()) continue;
                try {
                    records.add(GameRecord.fromCsv(line));
                } catch (RuntimeException bad) {
                    LOG.fine(() -> "Skipping corrupt line: " + line);
                }
            }
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not read " + file, e);
        }
        return records;
    }

    /** Best victories: fewest shots first, then best accuracy. */
    public List<GameRecord> top(int limit) {
        return loadAll().stream()
                .sorted(Comparator.comparingInt(GameRecord::shots)
                        .thenComparing(GameRecord::accuracy, Comparator.reverseOrder()))
                .limit(limit)
                .toList();
    }

    public Path getFile() { return file; }
}
