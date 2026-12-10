package com.navalbattle.model;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * Model of the "deploy your fleet" phase for one player.
 * <p>
 * The player always has one ship "in hand" (the head of {@code remaining}). They can:
 * <ul>
 *   <li>choose WHICH ship to place next ({@link #select}),</li>
 *   <li>turn it to any of the 4 headings ({@link #rotate}),</li>
 *   <li>drop it anywhere it fits ({@link #placeAt}); near an edge it slides back onto the board
 *       ({@link #anchorFor}),</li>
 *   <li>pick up a ship already placed to move it ({@link #pickUp}) or turn it where it is
 *       ({@link #rotatePlaced}).</li>
 * </ul>
 * Data structures:
 * <ul>
 *   <li>{@code remaining}: {@link LinkedList} used as a queue we can also reorder:
 *       {@code remove(type)} + {@code addFirst(type)} brings any ship to the front in O(n) / O(1).</li>
 *   <li>{@code history}: {@link Deque} used as a stack of placed ships, so "Undo" removes the most recent.</li>
 * </ul>
 */
public class FleetBuilder {

    private final Player player;
    private final LinkedList<ShipType> remaining = ShipType.placementQueue();
    private final Deque<Ship> history = new ArrayDeque<>();
    private Heading heading = Heading.EAST;
    /** Which unit of the ship in hand sits under the mouse pointer (0 = top/left unit). */
    private int grabOffset;

    public FleetBuilder(Player player) {
        this.player = player;
        player.getBoard().clear();
        resetGrab();
    }

    public Player getPlayer() { return player; }
    public Board getBoard() { return player.getBoard(); }
    public Heading getHeading() { return heading; }
    public Orientation getOrientation() { return heading.orientation(); }

    /** Turns the ship in hand a quarter turn clockwise. */
    public void rotate() {
        heading = heading.next();
    }

    /** The ship in hand, or null when the whole fleet is deployed. */
    public ShipType nextShip() {
        return remaining.peek();
    }

    public List<ShipType> getRemaining() {
        return Collections.unmodifiableList(remaining);
    }

    /** Puts the chosen ship type in hand (it moves to the front of the queue). */
    public void select(ShipType type) {
        if (remaining.remove(type)) {
            remaining.addFirst(type);
            resetGrab();
        }
    }

    // ---------------------------------------------------------------- where the ship in hand would go

    /**
     * Converts the mouse cell into the ship's first (top/left) cell, keeping the grabbed unit
     * under the pointer, then slides the ship back inside the board if it sticks out.
     */
    public Coordinate anchorFor(Coordinate pointer) {
        ShipType type = nextShip();
        if (type == null || pointer == null) {
            return null;
        }
        Orientation o = heading.orientation();
        int len = type.length();
        int row = pointer.row() - o.dRow() * grabOffset;
        int col = pointer.col() - o.dCol() * grabOffset;
        // clamp: the whole ship must fit between 0 and SIZE-1
        row = Math.max(0, Math.min(row, Board.SIZE - 1 - o.dRow() * (len - 1)));
        col = Math.max(0, Math.min(col, Board.SIZE - 1 - o.dCol() * (len - 1)));
        return new Coordinate(row, col);
    }

    public boolean canPlaceAt(Coordinate bow) {
        ShipType next = nextShip();
        return next != null && bow != null && getBoard().canPlace(next, bow, heading.orientation());
    }

    /** Places the ship in hand with its first cell at {@code bow}. Returns false if illegal. */
    public boolean placeAt(Coordinate bow) {
        if (!canPlaceAt(bow)) {
            return false;
        }
        ShipType type = remaining.poll();
        Ship ship = getBoard().place(type, bow, heading.orientation());
        ship.setDirection(heading.direction()); // the bow points where the player chose
        history.push(ship);
        resetGrab();
        return true;
    }

    // ---------------------------------------------------------------- editing ships already placed

    /**
     * Lifts a placed ship off the board and puts it in hand, keeping its heading and
     * remembering which unit was grabbed (so it doesn't jump under the pointer).
     * @return true if there was a ship on that cell
     */
    public boolean pickUp(Coordinate cell) {
        Ship ship = cell == null ? null : getBoard().shipAt(cell);
        if (ship == null) {
            return false;
        }
        getBoard().remove(ship);
        history.remove(ship);
        remaining.addFirst(ship.getType());
        heading = Heading.of(ship.getOrientation(), ship.getDirection());
        grabOffset = ship.unitAt(cell);
        return true;
    }

    /**
     * Turns a placed ship a quarter turn around the clicked unit, if it fits there.
     * @return false if there's no ship or the turned ship would not fit
     */
    public boolean rotatePlaced(Coordinate cell) {
        Ship ship = cell == null ? null : getBoard().shipAt(cell);
        if (ship == null) {
            return false;
        }
        Heading handHeading = heading;    // remember the ship in hand's settings
        int handGrab = grabOffset;
        Coordinate oldBow = ship.getBow();

        pickUp(cell);                     // heading = that ship's heading, grab = clicked unit
        Heading shipHeading = heading;
        heading = shipHeading.next();
        boolean turned = placeAt(anchorFor(cell));
        if (!turned) {                    // doesn't fit: put it back exactly as it was
            heading = shipHeading;
            placeAt(oldBow);
        }
        heading = handHeading;
        grabOffset = handGrab;
        return turned;
    }

    private void resetGrab() {
        ShipType next = nextShip();
        grabOffset = next == null ? 0 : next.length() / 2; // hold new ships by the middle
    }

    // ---------------------------------------------------------------- whole fleet

    public void undo() {
        if (!history.isEmpty()) {
            Ship last = history.pop();
            getBoard().remove(last);
            remaining.addFirst(last.getType()); // LinkedList: O(1) insertion at the head
            heading = Heading.of(last.getOrientation(), last.getDirection());
            resetGrab();
        }
    }

    public void clear() {
        while (!history.isEmpty()) {
            undo();
        }
    }

    public void randomize(Random random) {
        getBoard().placeFleetRandomly(random);
        remaining.clear();
        history.clear();
        getBoard().getFleet().forEach(history::push);
    }

    public boolean isComplete() {
        return remaining.isEmpty();
    }
}
