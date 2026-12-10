package com.navalbattle.model;

/**
 * An immutable position on the board.
 * <p>
 * LEARNING NOTE: a {@code record} (Java 16+) automatically generates the constructor,
 * getters ({@code row()}, {@code col()}), {@code equals}, {@code hashCode} and {@code toString}.
 * Because equals/hashCode are value-based, Coordinates work perfectly as keys in a
 * {@link java.util.HashSet} or {@link java.util.HashMap}.
 */
public record Coordinate(int row, int col) {

    /** Returns a new coordinate moved by the given offsets. */
    public Coordinate translate(int dRow, int dCol) {
        return new Coordinate(row + dRow, col + dCol);
    }

    /** Human-friendly label such as "B7" (rows are letters, columns are numbers). */
    public String label() {
        return (char) ('A' + row) + String.valueOf(col + 1);
    }
}
