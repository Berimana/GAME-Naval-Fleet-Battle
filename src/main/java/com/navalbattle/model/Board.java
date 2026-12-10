package com.navalbattle.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

/**
 * A 10x10 ocean holding one player's fleet and the shots received.
 * <p>
 * Data structure choice:
 * <ul>
 *   <li>The fleet is an {@link ArrayList}: small, iterated often, indexed sometimes.</li>
 *   <li>{@code shipGrid} (2D array) gives O(1) "which ship is on this cell?" lookups.
 *       It is an <i>index</i> rebuilt from the fleet list every time ships move.</li>
 *   <li>{@code shotLog} is an append-only {@link ArrayList} of {@link ShotRecord}s (history).</li>
 * </ul>
 */
public class Board {

    public static final int SIZE = 10;
    /** A ship that has been stuck this many steps turns around (prevents deadlocks). */
    private static final int MAX_WAIT = 3;

    private final List<Ship> fleet = new ArrayList<>();
    private final Ship[][] shipGrid = new Ship[SIZE][SIZE];
    private final boolean[][] targeted = new boolean[SIZE][SIZE];
    private final int[][] lastShotRound = new int[SIZE][SIZE];
    private final List<ShotRecord> shotLog = new ArrayList<>();
    private boolean movingFleet;
    private boolean touchingAllowed;
    private int round;
    private int nextDirection = 1;

    public Board() {
        for (int[] row : lastShotRound) {
            java.util.Arrays.fill(row, -1);
        }
    }

    // ---------------------------------------------------------------- placement

    public static boolean inBounds(Coordinate c) {
        return c.row() >= 0 && c.row() < SIZE && c.col() >= 0 && c.col() < SIZE;
    }

    /**
     * A ship can be placed if every cell is on the board and free.
     * At deployment, ships may not touch each other, not even diagonally.
     * (Once they sail they may pass close to each other, but never overlap.)
     */
    public boolean canPlace(ShipType type, Coordinate bow, Orientation orientation) {
        Ship candidate = new Ship(type, bow, orientation);
        for (Coordinate c : candidate.getCells()) {
            if (!inBounds(c)) {
                return false;
            }
            if (touchingAllowed) { // relaxed rule: only overlapping is forbidden
                if (shipGrid[c.row()][c.col()] != null) {
                    return false;
                }
                continue;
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
        ship.setDirection(nextDirection);
        nextDirection = -nextDirection; // alternate so the fleet doesn't all sail the same way
        fleet.add(ship);
        rebuildIndex();
        return ship;
    }

    /** Removes the most recently placed ship (used by the "Undo" button). */
    public Optional<Ship> removeLast() {
        if (fleet.isEmpty()) {
            return Optional.empty();
        }
        Ship ship = fleet.remove(fleet.size() - 1);
        rebuildIndex();
        return Optional.of(ship);
    }

    /** Takes one specific ship off the board (the player picked it up to move it). */
    public boolean remove(Ship ship) {
        boolean removed = fleet.remove(ship);
        rebuildIndex();
        return removed;
    }

    public void clear() {
        fleet.clear();
        rebuildIndex();
    }

    /** Randomly places the whole fleet (with random sailing directions). */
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
                place(type, bow, o).setDirection(random.nextBoolean() ? 1 : -1);
                return true;
            }
        }
        return false;
    }

    public boolean isFleetComplete() {
        return fleet.size() == ShipType.placementQueue().size();
    }

    private void rebuildIndex() {
        for (Ship[] row : shipGrid) {
            java.util.Arrays.fill(row, null);
        }
        for (Ship ship : fleet) {
            for (Coordinate c : ship.getCells()) {
                shipGrid[c.row()][c.col()] = ship;
            }
        }
    }

    // ---------------------------------------------------------------- combat

    public ShotOutcome receiveShot(Coordinate c) {
        if (!inBounds(c)) {
            throw new IllegalArgumentException("Off the board: " + c);
        }
        Ship ship = shipGrid[c.row()][c.col()];
        boolean refused = movingFleet
                // ships move: you may fire at a cell again, but not twice in the same round, and not at a visible wreck
                ? lastShotRound[c.row()][c.col()] == round || (ship != null && ship.isSunk())
                : targeted[c.row()][c.col()];
        if (refused) {
            return new ShotOutcome(c, ShotResult.ALREADY_TARGETED, ship);
        }
        targeted[c.row()][c.col()] = true;
        lastShotRound[c.row()][c.col()] = round;

        ShotOutcome outcome;
        if (ship == null) {
            outcome = new ShotOutcome(c, ShotResult.MISS, null);
        } else if (!ship.registerHit(c)) {
            outcome = new ShotOutcome(c, ShotResult.HIT_AGAIN, ship);
        } else {
            outcome = new ShotOutcome(c, ship.isSunk() ? ShotResult.SUNK : ShotResult.HIT, ship);
        }
        shotLog.add(new ShotRecord(c, outcome.result(), round, ship));
        return outcome;
    }

    // ---------------------------------------------------------------- sailing

    /**
     * Every ship still afloat sails one cell along its lane. Rules:
     * <ol>
     *   <li>A ship reaching the edge of the sea turns around (and waits this step).</li>
     *   <li>Ships never overlap. Wrecks (sunk ships) are obstacles.</li>
     *   <li>When two ships want the same water, the BIGGER ship has priority:
     *       it passes first, the smaller one waits (or backs off if they are head-on).</li>
     *   <li>Two ships of the SAME size that meet both turn around.</li>
     * </ol>
     * Ships are processed biggest first, so priority falls out naturally from the order.
     */
    public void moveFleet() {
        round++;
        // Stable sort: same-size ships keep their fleet order.
        List<Ship> sailing = fleet.stream()
                .filter(s -> !s.isSunk())
                .sorted(Comparator.comparingInt((Ship s) -> s.getType().length()).reversed())
                .toList();
        // LEARNING NOTE: Ship doesn't override equals(), so an IdentityHashMap-backed set is the honest choice.
        Set<Ship> done = Collections.newSetFromMap(new IdentityHashMap<>());

        // 1) Same-size ships that would bump into each other: both turn around, nobody moves.
        for (int i = 0; i < sailing.size(); i++) {
            for (int j = i + 1; j < sailing.size(); j++) {
                Ship a = sailing.get(i);
                Ship b = sailing.get(j);
                if (a.getType().length() == b.getType().length() && !done.contains(a) && !done.contains(b)
                        && overlaps(a.cellsAfterStep(), b.cellsAfterStep())) {
                    a.reverse();
                    b.reverse();
                    done.add(a);
                    done.add(b);
                }
            }
        }

        // 2) Everyone else, biggest first.
        Map<Coordinate, Ship> occupied = new HashMap<>();
        fleet.forEach(s -> s.getCells().forEach(c -> occupied.put(c, s)));
        Map<Coordinate, Ship> vacated = new HashMap<>();

        for (Ship s : sailing) {
            if (!done.add(s)) {
                continue; // already handled
            }
            List<Coordinate> next = s.cellsAfterStep();
            if (!next.stream().allMatch(Board::inBounds)) {
                s.reverse(); // rule 1: the edge of the sea
                continue;
            }
            Ship blocker = null;
            boolean blockedByWake = false;
            for (Coordinate c : next) {
                Ship o = occupied.get(c);
                if (o != null && o != s) {
                    blocker = o;
                    break;
                }
                Ship v = vacated.get(c);
                if (v != null && v != s && !s.sharesLaneWith(v)) {
                    // a crossing ship JUST left this cell: entering now would overlap during the animation
                    blockedByWake = true;
                }
            }
            if (blocker == null && !blockedByWake) {
                s.getCells().forEach(c -> { occupied.remove(c); vacated.put(c, s); });
                s.step();
                s.getCells().forEach(c -> occupied.put(c, s));
                continue;
            }
            if (blocker == null) {
                waitOrTurn(s);
            } else {
                resolve(s, blocker, done, occupied);
            }
        }
        rebuildIndex();
    }

    /** Applies the priority rules when {@code s} is blocked by {@code b}'s hull. */
    private void resolve(Ship s, Ship b, Set<Ship> done, Map<Coordinate, Ship> occupied) {
        if (b.isSunk()) {
            s.reverse();                      // a wreck never moves: go the other way
            return;
        }
        int sizeS = s.getType().length();
        int sizeB = b.getType().length();
        boolean sameLane = s.sharesLaneWith(b);
        if (sameLane && s.getDirection() == b.getDirection()) {
            waitOrTurn(s);                    // following a ship in the same lane: just wait
        } else if (sizeS == sizeB) {
            s.reverse();                      // rule 4: same size, both turn around
            b.reverse();
            done.add(b);
        } else if (sizeS < sizeB) {
            if (sameLane) {
                s.reverse();                  // head-on with a bigger ship: back off
            } else {
                waitOrTurn(s);                // crossing a bigger ship: let it pass first
            }
        } else if (sameLane) {
            // head-on with a smaller ship: it must make way, if it can
            if (canRetreat(b, occupied)) {
                b.reverse();
                waitOrTurn(s);
            } else {
                s.reverse();
            }
        } else {
            waitOrTurn(s);                    // the smaller crossing ship is in the way: it will clear
        }
    }

    private boolean canRetreat(Ship b, Map<Coordinate, Ship> occupied) {
        b.reverse();
        List<Coordinate> back = b.cellsAfterStep();
        b.reverse();
        for (Coordinate c : back) {
            Ship o = occupied.get(c);
            if (!inBounds(c) || (o != null && o != b)) {
                return false;
            }
        }
        return true;
    }

    private static void waitOrTurn(Ship s) {
        if (s.waitOneStep() >= MAX_WAIT) {
            s.reverse(); // stuck for too long: try the other way
        }
    }

    private static boolean overlaps(List<Coordinate> a, List<Coordinate> b) {
        for (Coordinate c : a) {
            if (b.contains(c)) {
                return true;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- queries

    /** True if this cell has ever been fired at. */
    public boolean isTargeted(Coordinate c) {
        return targeted[c.row()][c.col()];
    }

    /** True if a shot at this cell would be refused right now. */
    public boolean isShotRefused(Coordinate c) {
        Ship ship = shipAt(c);
        return movingFleet
                ? lastShotRound[c.row()][c.col()] == round || (ship != null && ship.isSunk())
                : targeted[c.row()][c.col()];
    }

    /**
     * Cells where a ship still afloat is burning right now. Flames can be seen at sea, so this
     * is information the ENEMY is allowed to have (the hulls themselves stay hidden).
     */
    public List<Coordinate> visibleFires() {
        List<Coordinate> fires = new ArrayList<>();
        for (Ship s : fleet) {
            if (s.isSunk()) continue;
            for (int i = 0; i < s.getCells().size(); i++) {
                if (s.isUnitHit(i)) fires.add(s.getCells().get(i));
            }
        }
        return fires;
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

    public List<ShotRecord> getShotLog() {
        return Collections.unmodifiableList(shotLog);
    }

    public int getRound() { return round; }
    public boolean isMovingFleet() { return movingFleet; }
    public void setMovingFleet(boolean movingFleet) { this.movingFleet = movingFleet; }
    public boolean isTouchingAllowed() { return touchingAllowed; }
    /** Optional rule: ships may be deployed side by side (they still can't overlap). */
    public void setTouchingAllowed(boolean touchingAllowed) { this.touchingAllowed = touchingAllowed; }
}
