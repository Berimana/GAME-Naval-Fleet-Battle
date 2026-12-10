package com.navalbattle.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One ship of a fleet. Ships can now SAIL: they move one cell at a time along their own
 * row (horizontal ships) or column (vertical ships) and turn around at the edges.
 * <p>
 * Data structures:
 * <ul>
 *   <li>{@code cells}: an unmodifiable {@link List}, bow to stern, rebuilt every time the ship moves.</li>
 *   <li>{@code damage}: a {@code boolean[]} indexed by <b>unit</b> (0 = bow), not by board cell.
 *       Damage must travel with the ship: if unit 2 is burning, it keeps burning wherever the ship sails.
 *       (In version 1 hits were stored per board cell, which only works for ships that never move.)</li>
 * </ul>
 */
public class Ship {

    private final ShipType type;
    private final Orientation orientation;
    private final boolean[] damage;
    private Coordinate bow;          // the unit with the smallest row/col
    private int direction = 1;       // +1 = towards higher col/row, -1 = towards lower
    private int stepsWaited;         // anti-deadlock counter used by Board.moveFleet()
    private List<Coordinate> cells;

    public Ship(ShipType type, Coordinate bow, Orientation orientation) {
        this.type = type;
        this.orientation = orientation;
        this.damage = new boolean[type.length()];
        moveTo(bow);
    }

    private void moveTo(Coordinate newBow) {
        this.bow = newBow;
        this.cells = Collections.unmodifiableList(cellsFrom(newBow));
    }

    private List<Coordinate> cellsFrom(Coordinate start) {
        List<Coordinate> list = new ArrayList<>(type.length());
        for (int i = 0; i < type.length(); i++) {
            list.add(start.translate(orientation.dRow() * i, orientation.dCol() * i));
        }
        return list;
    }

    // ------------------------------------------------------------------ getters

    public ShipType getType() { return type; }
    public Orientation getOrientation() { return orientation; }
    public List<Coordinate> getCells() { return cells; }
    public Coordinate getBow() { return bow; }

    /** Travel direction along the ship's axis: +1 (right / down) or -1 (left / up). */
    public int getDirection() { return direction; }

    public boolean occupies(Coordinate c) {
        return cells.contains(c);
    }

    /** Index of the unit sitting on this cell (0 = first cell), or -1. */
    public int unitAt(Coordinate c) {
        return cells.indexOf(c);
    }

    // ------------------------------------------------------------------ damage

    /**
     * Registers a hit. Returns true only if it caused NEW damage
     * (false if that unit was already burning).
     */
    boolean registerHit(Coordinate c) {
        int unit = unitAt(c);
        if (unit < 0 || damage[unit]) {
            return false;
        }
        damage[unit] = true;
        return true;
    }

    public boolean isUnitHit(int unit) { return damage[unit]; }

    public boolean isHitAt(Coordinate c) {
        int unit = unitAt(c);
        return unit >= 0 && damage[unit];
    }

    public int getHitCount() {
        int n = 0;
        for (boolean d : damage) if (d) n++;
        return n;
    }

    /** A ship is sunk when every one of its units has been hit. Sunk ships stop sailing. */
    public boolean isSunk() {
        return getHitCount() == damage.length;
    }

    // ------------------------------------------------------------------ movement (package-private: only Board moves ships)

    /** Where the ship would be after one step in its current direction. */
    List<Coordinate> cellsAfterStep() {
        return cellsFrom(bow.translate(orientation.dRow() * direction, orientation.dCol() * direction));
    }

    void step() {
        moveTo(bow.translate(orientation.dRow() * direction, orientation.dCol() * direction));
        stepsWaited = 0;
    }

    void reverse() {
        direction = -direction;
        stepsWaited = 0;
    }

    void setDirection(int direction) {
        this.direction = direction >= 0 ? 1 : -1;
    }

    /** Counts a turn spent waiting; returns how many turns in a row the ship has waited. */
    int waitOneStep() {
        return ++stepsWaited;
    }

    /** Both ships sail along the same line (same row for horizontal, same column for vertical). */
    boolean sharesLaneWith(Ship other) {
        if (orientation != other.orientation) {
            return false;
        }
        return orientation == Orientation.HORIZONTAL ? bow.row() == other.bow.row() : bow.col() == other.bow.col();
    }

    @Override
    public String toString() {
        return type.displayName() + " at " + bow.label() + " (" + orientation + ", dir " + direction + ")";
    }
}
