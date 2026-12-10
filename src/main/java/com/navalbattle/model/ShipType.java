package com.navalbattle.model;

import java.util.LinkedList;
import java.util.List;

/**
 * The three ship categories of the game: 5, 4 and 3 units long.
 */
public enum ShipType {
    AIRCRAFT_CARRIER("Aircraft Carrier", 5, 1),
    BATTLESHIP("Battleship", 4, 2),
    CRUISER("Cruiser", 3, 2);

    private final String displayName;
    private final int length;
    private final int countPerFleet;

    ShipType(String displayName, int length, int countPerFleet) {
        this.displayName = displayName;
        this.length = length;
        this.countPerFleet = countPerFleet;
    }

    public String displayName() { return displayName; }
    public int length() { return length; }
    public int countPerFleet() { return countPerFleet; }

    /** File name of the top-view picture, e.g. "aircraft_carrier.png" (a plain String: the model stays UI-free). */
    public String imageFile() { return name().toLowerCase() + ".png"; }

    /**
     * Builds the queue of ships a player still has to place.
     * <p>
     * LEARNING NOTE: this is where a {@link LinkedList} genuinely shines. We use it as a
     * <b>queue</b>: {@code peek()} shows the next ship, {@code poll()} removes it in O(1).
     * For a list you index into a lot (the fleet itself), {@code ArrayList} is the better pick.
     */
    public static LinkedList<ShipType> placementQueue() {
        LinkedList<ShipType> queue = new LinkedList<>();
        for (ShipType type : values()) {
            for (int i = 0; i < type.countPerFleet; i++) {
                queue.add(type);
            }
        }
        return queue;
    }

    /** Total number of ship cells in a complete fleet. */
    public static int totalFleetCells() {
        return List.of(values()).stream()
                .mapToInt(t -> t.length * t.countPerFleet)
                .sum();
    }
}
