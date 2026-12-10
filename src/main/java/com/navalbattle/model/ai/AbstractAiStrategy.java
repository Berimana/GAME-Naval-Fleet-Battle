package com.navalbattle.model.ai;

import com.navalbattle.model.Board;
import com.navalbattle.model.Coordinate;
import com.navalbattle.model.ShotOutcome;
import com.navalbattle.model.ShotResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

/**
 * TEMPLATE / shared base: keeps the AI's private "chart" of what it knows about the enemy sea.
 */
abstract class AbstractAiStrategy implements AiStrategy {

    protected enum Knowledge { UNKNOWN, MISS, HIT, NO_SHIP_POSSIBLE }

    protected final Knowledge[][] chart = new Knowledge[Board.SIZE][Board.SIZE];
    protected final Random random;

    protected AbstractAiStrategy(Random random) {
        this.random = random;
        for (Knowledge[] row : chart) {
            java.util.Arrays.fill(row, Knowledge.UNKNOWN);
        }
    }

    protected Knowledge at(Coordinate c) {
        return chart[c.row()][c.col()];
    }

    protected void set(Coordinate c, Knowledge k) {
        chart[c.row()][c.col()] = k;
    }

    protected boolean isUnknown(Coordinate c) {
        return Board.inBounds(c) && at(c) == Knowledge.UNKNOWN;
    }

    /** All unknown cells matching a filter. */
    protected List<Coordinate> unknownCells(Predicate<Coordinate> filter) {
        List<Coordinate> cells = new ArrayList<>();
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                Coordinate co = new Coordinate(r, c);
                if (at(co) == Knowledge.UNKNOWN && filter.test(co)) {
                    cells.add(co);
                }
            }
        }
        return cells;
    }

    protected Coordinate randomUnknown(Predicate<Coordinate> filter) {
        List<Coordinate> cells = unknownCells(filter);
        if (cells.isEmpty()) {
            cells = unknownCells(c -> true);
        }
        return cells.get(random.nextInt(cells.size()));
    }

    @Override
    public void learn(ShotOutcome outcome) {
        Coordinate c = outcome.target();
        set(c, outcome.result() == ShotResult.MISS ? Knowledge.MISS : Knowledge.HIT);
        if (outcome.result() == ShotResult.SUNK) {
            // Ships never touch, so every neighbour of a sunk ship is water.
            for (Coordinate cell : outcome.ship().getCells()) {
                set(cell, Knowledge.HIT);
                for (int dr = -1; dr <= 1; dr++) {
                    for (int dc = -1; dc <= 1; dc++) {
                        Coordinate n = cell.translate(dr, dc);
                        if (isUnknown(n)) {
                            set(n, Knowledge.NO_SHIP_POSSIBLE);
                        }
                    }
                }
            }
        }
    }
}
