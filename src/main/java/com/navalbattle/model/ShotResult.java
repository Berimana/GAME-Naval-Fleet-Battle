package com.navalbattle.model;

/** What happened when a shell landed. */
public enum ShotResult {
    MISS,
    HIT,
    SUNK,
    /** The cell was already targeted: the shot is refused and the turn is not consumed. */
    ALREADY_TARGETED
}
