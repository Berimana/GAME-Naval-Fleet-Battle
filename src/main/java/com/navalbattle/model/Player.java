package com.navalbattle.model;

import com.navalbattle.model.ai.AiStrategy;

/**
 * A commander: a name, a flag, a board and some statistics.
 * A computer player simply has a non-null {@link AiStrategy}.
 */
public class Player {

    /** Which camouflage the view should paint the fleet with. */
    public enum Camo { WOODLAND_GREEN, DESERT_BROWN_GRAY }

    private final String name;
    private final Flag flag;
    private final Camo camo;
    private final Board board = new Board();
    private final AiStrategy ai;

    private int shotsFired;
    private int hits;
    private int longestHitStreak;
    private int currentStreak;

    public Player(String name, Flag flag, Camo camo, AiStrategy ai) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A commander needs a name");
        }
        this.name = name.strip();
        this.flag = flag;
        this.camo = camo;
        this.ai = ai;
    }

    void recordShot(ShotOutcome outcome) {
        shotsFired++;
        if (outcome.isHit()) {
            hits++;
            currentStreak++;
            longestHitStreak = Math.max(longestHitStreak, currentStreak);
        } else {
            currentStreak = 0;
        }
    }

    public String getName() { return name; }
    public Flag getFlag() { return flag; }
    public Camo getCamo() { return camo; }
    public Board getBoard() { return board; }
    public AiStrategy getAi() { return ai; }
    public boolean isComputer() { return ai != null; }
    public int getShotsFired() { return shotsFired; }
    public int getHits() { return hits; }
    public int getLongestHitStreak() { return longestHitStreak; }

    public double getAccuracy() {
        return shotsFired == 0 ? 0 : (100.0 * hits) / shotsFired;
    }

    @Override
    public String toString() { return name + " (" + flag + ")"; }
}
