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

    /** WRECK = a sunk ship: it never moves again, so this knowledge is permanent. */
    protected enum Knowledge { UNKNOWN, MISS, HIT, NO_SHIP_POSSIBLE, WRECK }

    protected final Knowledge[][] chart = new Knowledge[Board.SIZE][Board.SIZE];
    protected final Random random;
    protected boolean targetsMove;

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

    protected boolean shipsMayTouch;

    @Override
    public void setTargetsMove(boolean moving) {
        this.targetsMove = moving;
    }

    @Override
    public void setShipsMayTouch(boolean mayTouch) {
        this.shipsMayTouch = mayTouch;
    }

    /**
     * Ships sail at most ONE cell per round. So a cell known to be empty stays empty unless a
     * neighbouring cell could have held a ship. Knowledge "diffuses" by one cell per round
     * instead of being thrown away entirely.
     */
    @Override
    public void enemyFleetMoved() {
        Knowledge[][] before = new Knowledge[Board.SIZE][];
        for (int r = 0; r < Board.SIZE; r++) {
            before[r] = chart[r].clone();
        }
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                Knowledge k = before[r][c];
                if (k == Knowledge.WRECK || k == Knowledge.UNKNOWN) {
                    continue;
                }
                if (k == Knowledge.HIT) {
                    chart[r][c] = Knowledge.UNKNOWN;  // that ship may have sailed on
                    continue;
                }
                // MISS or NO_SHIP_POSSIBLE: still empty unless a ship could have come from next door
                for (int[] d : dirs) {
                    int nr = r + d[0];
                    int nc = c + d[1];
                    if (nr < 0 || nr >= Board.SIZE || nc < 0 || nc >= Board.SIZE) continue;
                    if (before[nr][nc] == Knowledge.UNKNOWN || before[nr][nc] == Knowledge.HIT) {
                        chart[r][c] = Knowledge.UNKNOWN;
                        break;
                    }
                }
            }
        }
    }

    @Override
    public void seeFires(List<Coordinate> burningCells) {
        // a burning section is already damaged: no point firing at it, but the ship is right there
        burningCells.forEach(c -> set(c, Knowledge.HIT));
    }

    @Override
    public void learn(ShotOutcome outcome) {
        Coordinate c = outcome.target();
        set(c, outcome.result() == ShotResult.MISS ? Knowledge.MISS : Knowledge.HIT);
        if (outcome.result() == ShotResult.SUNK) {
            for (Coordinate cell : outcome.ship().getCells()) {
                set(cell, Knowledge.WRECK);
                if (targetsMove || shipsMayTouch) {
                    continue; // another ship may lie (or sail) right next to the wreck
                }
                // Static fleets never touch, so every neighbour of a sunk ship is water.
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
