package com.navalbattle.model;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedList;
import java.util.List;
import java.util.Random;

/**
 * Model of the "deploy your fleet" phase for one player.
 * <ul>
 *   <li>{@code remaining}: {@link LinkedList} used as a FIFO queue of ships still to place.</li>
 *   <li>{@code history}: {@link Deque} used as a LIFO stack so "Undo" puts the last ship back.</li>
 * </ul>
 */
public class FleetBuilder {

    private final Player player;
    private final LinkedList<ShipType> remaining = ShipType.placementQueue();
    private final Deque<ShipType> history = new ArrayDeque<>();
    private Orientation orientation = Orientation.HORIZONTAL;

    public FleetBuilder(Player player) {
        this.player = player;
        player.getBoard().clear();
    }

    public Player getPlayer() { return player; }
    public Board getBoard() { return player.getBoard(); }
    public Orientation getOrientation() { return orientation; }
    public void rotate() { orientation = orientation.toggle(); }

    /** The next ship to place, or null when the fleet is complete. */
    public ShipType nextShip() {
        return remaining.peek();
    }

    public List<ShipType> getRemaining() {
        return Collections.unmodifiableList(remaining);
    }

    public boolean canPlaceAt(Coordinate bow) {
        ShipType next = nextShip();
        return next != null && getBoard().canPlace(next, bow, orientation);
    }

    /** Places the next ship with its bow at the given cell. Returns false if illegal. */
    public boolean placeAt(Coordinate bow) {
        if (!canPlaceAt(bow)) {
            return false;
        }
        ShipType type = remaining.poll();
        getBoard().place(type, bow, orientation);
        history.push(type);
        return true;
    }

    public void undo() {
        if (!history.isEmpty()) {
            getBoard().removeLast();
            remaining.addFirst(history.pop()); // LinkedList: O(1) insertion at the head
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
        getBoard().getFleet().forEach(s -> history.push(s.getType()));
    }

    public boolean isComplete() {
        return remaining.isEmpty();
    }
}
