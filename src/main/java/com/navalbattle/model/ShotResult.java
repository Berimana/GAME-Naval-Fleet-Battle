package com.navalbattle.model;

/** What happened when a shell landed. */
public enum ShotResult {
    MISS,
    HIT,
    /** Moving fleets only: the shell struck a section of a ship that was already burning (no new damage). */
    HIT_AGAIN,
    SUNK,
    /** Refused shot: the turn is not consumed. */
    ALREADY_TARGETED
}
