package com.navalbattle.model;

/**
 * A shell that landed on a board, remembered so the view can draw splash rings and
 * hit markers. {@code round} lets the view fade old markers: when fleets move,
 * old information becomes less reliable.
 */
public record ShotRecord(Coordinate cell, ShotResult result, int round, Ship ship) { }
