package com.navalbattle.model.ai;

import com.navalbattle.model.Coordinate;
import com.navalbattle.model.ShotOutcome;

/**
 * STRATEGY PATTERN: different "brains" for the computer, interchangeable at runtime.
 * The AI never peeks at the enemy board; it only learns from the outcome of its own shots.
 */
public interface AiStrategy {

    /** Chooses the next cell to fire at. Never returns a cell already fired at. */
    Coordinate nextShot();

    /** Called by the model after each of this AI's shots. */
    void learn(ShotOutcome outcome);

    String describe();
}
