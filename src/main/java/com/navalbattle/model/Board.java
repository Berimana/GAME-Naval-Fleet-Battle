package com.navalbattle.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * A 10x10 ocean holding one player's fleet and the shots received.
 * <p>
 * Data structure choice:
 * <ul>
 *   <li>The fleet is an {@link ArrayList}: small, iterated often, indexed sometimes.
 *       A {@code LinkedList} would cost more memory and give nothing back here.</li>
 *   <li>A 2D array {@code shipGrid} gives O(1) "which ship is on this cell?" lookups.
 *       It is an <i>index</i> built from the fleet list, a classic speed/memory trade-off.</li>
 * </ul>
 */
public class Board {

    public static final int SIZE = 10;

    private final List<Ship> fleet = new ArrayList<>();
    private final Ship[][] shipGrid = new Ship[SIZE][SIZE];
    private final boolean[][] targeted = new boolean[SIZE][SIZE];

    // ---------------------------------------------------------------- placement

    public static boolean inBounds(Coordinate c) {
        return c.row() >= 0 && c.row() < SIZE && c.col() >= 0 && c.col() < SIZE;
    }

    /**
     * A ship can be placed if every cell is on the board and free.
     * Ships may not touch each other, not even diagonally (classic rule, also makes the AI fair).
     */
    public boolean canPlace(ShipType type, Coordinate bow, Orientation orientation) {
        Ship candidate = new Ship(type, bow, orientation);
        for (Coordinate c : candidate.getCells()) {
            if (!inBounds(c)) {
                return false;
            }
            for (int dr = -1; dr <= 1; dr++) {
                for (int dc = -1; dc <= 1; dc++) {
                    Coordinate n = c.translate(dr, dc);
                    if (inBounds(n) && shipGrid[n.row()][n.col()] != null) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    public Ship place(ShipType type, Coordinate bow, Orientation orientation) {
        if (!canPlace(type, bow, orientation)) {
            throw new IllegalArgumentException("Cannot place " + type + " at " + bow.label());
        }
        Ship ship = new Ship(type, bow, orientation);
        fleet.add(ship);
        for (Coordinate c : ship.getCells()) {
            shipGrid[c.row()][c.col()] = ship;
        }
        return ship;
    }

    /** Removes the most recently placed ship (used by the "Undo" button). */
    public Optional<Ship> removeLast() {
        if (fleet.isEmpty()) {
            return Optional.empty();
        }
        Ship ship = fleet.remove(fleet.size() - 1);
        for (Coordinate c : ship.getCells()) {
            shipGrid[c.row()][c.col()] = null;
        }
        return Optional.of(ship);
    }

    public void clear() {
        while (removeLast().isPresent()) {
            // keep removing
        }
    }

    /**
     * Randomly places the whole fleet. Retries from scratch if it gets stuck
     * (rare on a 10x10 board).
     */
    public void placeFleetRandomly(Random random) {
        boolean done = false;
        while (!done) {
            clear();
            done = true;
            for (ShipType type : ShipType.placementQueue()) {
                if (!tryPlaceRandom(type, random)) {
                    done = false;
                    break;
                }
            }
        }
    }

    private boolean tryPlaceRandom(ShipType type, Random random) {
        for (int attempt = 0; attempt < 500; attempt++) {
            Orientation o = random.nextBoolean() ? Orientation.HORIZONTAL : Orientation.VERTICAL;
            Coordinate bow = new Coordinate(random.nextInt(SIZE), random.nextInt(SIZE));
            if (canPlace(type, bow, o)) {
                place(type, bow, o);
                return true;
            }
        }
        return false;
    }

    public boolean isFleetComplete() {
        return fleet.size() == ShipType.placementQueue().size();
    }

    // ---------------------------------------------------------------- combat

    public ShotOutcome receiveShot(Coordinate c) {
        if (!inBounds(c)) {
            throw new IllegalArgumentException("Off the board: " + c);
        }
        if (targeted[c.row()][c.col()]) {
            return new ShotOutcome(c, ShotResult.ALREADY_TARGETED, shipGrid[c.row()][c.col()]);
        }
        targeted[c.row()][c.col()] = true;
        Ship ship = shipGrid[c.row()][c.col()];
        if (ship == null) {
            return new ShotOutcome(c, ShotResult.MISS, null);
        }
        ship.registerHit(c);
        return new ShotOutcome(c, ship.isSunk() ? ShotResult.SUNK : ShotResult.HIT, ship);
    }

    public boolean isTargeted(Coordinate c) {
        return targeted[c.row()][c.col()];
    }

    public Ship shipAt(Coordinate c) {
        return shipGrid[c.row()][c.col()];
    }

    public boolean isFleetDestroyed() {
        return !fleet.isEmpty() && fleet.stream().allMatch(Ship::isSunk);
    }

    public long shipsAfloat() {
        return fleet.stream().filter(s -> !s.isSunk()).count();
    }

    public List<Ship> getFleet() {
        return Collections.unmodifiableList(fleet);
    }
}
