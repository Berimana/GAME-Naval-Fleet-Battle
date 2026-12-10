package com.navalbattle.model;

/**
 * The way a ship's bow points: it decides the ship's axis (horizontal / vertical) AND,
 * with moving fleets, the direction it will sail first.
 * <p>
 * LEARNING NOTE: {@code values()[(ordinal() + 1) % values().length]} is the classic way to
 * cycle through an enum. Here it turns the ship 90 degrees clockwise.
 */
public enum Heading {
    EAST("→ east", Orientation.HORIZONTAL, 1),
    SOUTH("↓ south", Orientation.VERTICAL, 1),
    WEST("← west", Orientation.HORIZONTAL, -1),
    NORTH("↑ north", Orientation.VERTICAL, -1);

    private final String label;
    private final Orientation orientation;
    private final int direction;

    Heading(String label, Orientation orientation, int direction) {
        this.label = label;
        this.orientation = orientation;
        this.direction = direction;
    }

    public Orientation orientation() { return orientation; }
    public int direction() { return direction; }

    /** Quarter turn clockwise. */
    public Heading next() {
        return values()[(ordinal() + 1) % values().length];
    }

    public static Heading of(Orientation orientation, int direction) {
        for (Heading h : values()) {
            if (h.orientation == orientation && h.direction == (direction >= 0 ? 1 : -1)) {
                return h;
            }
        }
        throw new IllegalArgumentException();
    }

    @Override
    public String toString() { return label; }
}
