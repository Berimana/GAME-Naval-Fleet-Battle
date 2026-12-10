package com.navalbattle.model.ai;

import com.navalbattle.model.Coordinate;
import com.navalbattle.model.ShotOutcome;

/**
 * STRATEGY PATTERN: different "brains" for the computer, interchangeable at runtime.
 * The AI never peeks at the enemy board; it only learns from the outcome of its own shots.
 */
public interface AiStrategy {

    /** Chooses the next cell to fire at. Never returns a cell the board would refuse. */
    Coordinate nextShot();

    /** Called by the model after each of this AI's shots. */
    void learn(ShotOutcome outcome);

    /** Tells the AI whether enemy ships sail (so "empty water" does not stay empty). */
    void setTargetsMove(boolean moving);

    /** Tells the AI whether enemy ships may touch (then the water around a wreck is not known to be empty). */
    void setShipsMayTouch(boolean mayTouch);

    /** Called when the enemy fleet has sailed: knowledge about open water is now stale. */
    void enemyFleetMoved();

    /**
     * Before each shot the AI is shown what every commander can see: where enemy ships are
     * BURNING right now (flames are visible at sea, the hulls are not).
     */
    void seeFires(java.util.List<Coordinate> burningCells);

    String describe();
}
