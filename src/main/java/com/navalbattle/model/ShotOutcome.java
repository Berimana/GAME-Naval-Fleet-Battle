package com.navalbattle.model;

/**
 * Full description of a shot. {@code ship} is null on a miss.
 * LEARNING NOTE: records are ideal for small "message" objects passed from model to view.
 */
public record ShotOutcome(Coordinate target, ShotResult result, Ship ship) {

    /** True if the shell struck a ship (new damage or not). */
    public boolean isHit() {
        return result == ShotResult.HIT || result == ShotResult.HIT_AGAIN || result == ShotResult.SUNK;
    }
}
