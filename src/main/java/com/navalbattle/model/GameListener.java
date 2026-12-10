package com.navalbattle.model;

/**
 * OBSERVER PATTERN: the model announces what happened, without knowing who listens.
 * The controller/view subscribe and react (repaint, play a sound, log a line...).
 * <p>
 * LEARNING NOTE: {@code default} methods let listeners implement only what they need.
 */
public interface GameListener {
    default void shotFired(Player shooter, Player target, ShotOutcome outcome) { }
    default void turnChanged(Player current) { }
    default void gameOver(Player winner, Player loser) { }
}
