package com.navalbattle.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One ship of a fleet.
 * <p>
 * Data structures:
 * <ul>
 *   <li>{@code cells}: an unmodifiable {@link List} - order matters (bow to stern) and it never changes.</li>
 *   <li>{@code hits}: a {@link Set} - we only ask "was this cell hit?" and a cell can't be hit twice.</li>
 * </ul>
 */
public class Ship {

    private final ShipType type;
    private final Orientation orientation;
    private final List<Coordinate> cells;
    private final Set<Coordinate> hits = new HashSet<>();

    public Ship(ShipType type, Coordinate bow, Orientation orientation) {
        this.type = type;
        this.orientation = orientation;
        List<Coordinate> list = new ArrayList<>(type.length());
        for (int i = 0; i < type.length(); i++) {
            list.add(bow.translate(orientation.dRow() * i, orientation.dCol() * i));
        }
        this.cells = Collections.unmodifiableList(list);
    }

    public ShipType getType() { return type; }
    public Orientation getOrientation() { return orientation; }
    public List<Coordinate> getCells() { return cells; }
    public Coordinate getBow() { return cells.get(0); }

    public boolean occupies(Coordinate c) {
        return cells.contains(c);
    }

    /** Registers a hit. Returns true if the coordinate belongs to this ship. */
    boolean registerHit(Coordinate c) {
        if (!occupies(c)) {
            return false;
        }
        hits.add(c);
        return true;
    }

    public boolean isHitAt(Coordinate c) {
        return hits.contains(c);
    }

    public int getHitCount() {
        return hits.size();
    }

    /** A ship is sunk when every one of its units has been hit. */
    public boolean isSunk() {
        return hits.size() == cells.size();
    }

    @Override
    public String toString() {
        return type.displayName() + " at " + getBow().label() + " (" + orientation + ")";
    }
}
