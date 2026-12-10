package com.navalbattle.model.ai;

import com.navalbattle.model.Coordinate;
import com.navalbattle.model.ShotOutcome;
import com.navalbattle.model.ShotResult;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * The classic "hunt and target" algorithm.
 * <ul>
 *   <li><b>Hunt</b>: fire somewhere new (optionally on a diagonal pattern: since the
 *       smallest ship is 3 long, checking every 3rd diagonal is enough to find every ship).</li>
 *   <li><b>Target</b>: after a hit, try the neighbours. After two hits in a line,
 *       keep going along that line.</li>
 * </ul>
 * LEARNING NOTE: {@link ArrayDeque} is the recommended Stack/Queue implementation in Java
 * (faster than {@code Stack} and {@code LinkedList}).
 */
public class HuntTargetStrategy extends AbstractAiStrategy {

    private final boolean useParity;
    private final int parityOffset;
    private final Deque<Coordinate> candidates = new ArrayDeque<>();
    private final List<Coordinate> openHits = new ArrayList<>();
    /** Moving fleets: how many rounds to keep chasing a wounded ship without causing new damage. */
    private static final int PATIENCE = 3;
    private int roundsWithoutDamage;

    public HuntTargetStrategy(Random random, boolean useParity) {
        super(random);
        this.useParity = useParity;
        this.parityOffset = random.nextInt(3);
    }

    @Override
    public Coordinate nextShot() {
        // 1) Two or more hits in a line -> extend the line.
        Coordinate lineShot = extendLine();
        if (lineShot != null) {
            return lineShot;
        }
        // 2) Neighbours of a single hit.
        while (!candidates.isEmpty()) {
            Coordinate c = candidates.pop();
            if (isUnknown(c)) {
                return c;
            }
        }
        // 3) Hunt. At any given moment every INTACT ship (length >= 3) covers at least one cell of
        //    the diagonal pattern, even if it sails. Wounded ships are found through their fires.
        if (useParity) {
            return randomUnknown(c -> Math.floorMod(c.row() + c.col(), 3) == parityOffset);
        }
        return randomUnknown(c -> true);
    }

    private Coordinate extendLine() {
        if (openHits.size() < 2) {
            return null;
        }
        boolean horizontal = openHits.stream().allMatch(c -> c.row() == openHits.get(0).row());
        boolean vertical = openHits.stream().allMatch(c -> c.col() == openHits.get(0).col());
        if (!horizontal && !vertical) {
            return null;
        }
        Coordinate min = openHits.get(0);
        Coordinate max = openHits.get(0);
        for (Coordinate c : openHits) {
            if (c.row() + c.col() < min.row() + min.col()) min = c;
            if (c.row() + c.col() > max.row() + max.col()) max = c;
        }
        Coordinate before = horizontal ? min.translate(0, -1) : min.translate(-1, 0);
        Coordinate after = horizontal ? max.translate(0, 1) : max.translate(1, 0);
        List<Coordinate> options = new ArrayList<>(2);
        if (isUnknown(before)) options.add(before);
        if (isUnknown(after)) options.add(after);
        return options.isEmpty() ? null : options.get(random.nextInt(options.size()));
    }

    @Override
    public void learn(ShotOutcome outcome) {
        super.learn(outcome);
        if (outcome.result() == ShotResult.HIT) {
            roundsWithoutDamage = 0;
            Coordinate c = outcome.target();
            openHits.add(c);
            pushNeighbours(c, false);
        } else if (outcome.result() == ShotResult.HIT_AGAIN) {
            // a burning section: the ship is here, but its intact sections are along its lane
            pushNeighbours(outcome.target(), false);
        } else if (outcome.result() == ShotResult.SUNK) {
            roundsWithoutDamage = 0;
            openHits.removeAll(outcome.ship().getCells());
            if (openHits.isEmpty()) {
                candidates.clear();
            }
        }
    }

    /**
     * After the enemy sails, the wounded ship moved one cell along its lane (or turned around).
     * Its old position and the cells around it are the best places to look.
     */
    @Override
    public void enemyFleetMoved() {
        super.enemyFleetMoved();
        List<Coordinate> lastSeen = new ArrayList<>(openHits);
        openHits.clear();
        candidates.clear();
        // Patience: chasing a ship that keeps slipping away is a waste. After a few rounds
        // without new damage, forget it and go back to hunting.
        if (++roundsWithoutDamage > (useParity ? PATIENCE + 2 : PATIENCE)) { // the Admiral is more stubborn
            return;
        }
        lastSeen.forEach(c -> pushNeighbours(c, true));
        openHits.addAll(lastSeen); // remembered for the next round too
    }

    /** Fires show exactly where wounded ships are now: target the cells around them. */
    @Override
    public void seeFires(List<Coordinate> burningCells) {
        super.seeFires(burningCells);
        if (burningCells.isEmpty() || !targetsMove) {
            return; // static fleets: the classic memory of hits already does the job
        }
        roundsWithoutDamage = 0;
        openHits.clear();
        candidates.clear();
        // Fires that touch in a line belong to one ship and show its axis: aim at the ends of the line.
        java.util.Set<Coordinate> fires = new java.util.HashSet<>(burningCells);
        java.util.Set<Coordinate> targets = new java.util.LinkedHashSet<>();
        for (Coordinate f : burningCells) {
            // only the Admiral reads the ship's axis from the fires; the Captain looks all around
            boolean horizontal = useParity && (fires.contains(f.translate(0, 1)) || fires.contains(f.translate(0, -1)));
            boolean vertical = useParity && (fires.contains(f.translate(1, 0)) || fires.contains(f.translate(-1, 0)));
            if (!vertical) {
                targets.add(f.translate(0, 1));
                targets.add(f.translate(0, -1));
            }
            if (!horizontal) {
                targets.add(f.translate(1, 0));
                targets.add(f.translate(-1, 0));
            }
        }
        List<Coordinate> list = new ArrayList<>(targets);
        list.removeIf(c -> fires.contains(c) || !isUnknown(c));
        java.util.Collections.shuffle(list, random);
        list.forEach(candidates::push);
    }

    private void pushNeighbours(Coordinate c, boolean includeSelf) {
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        List<Coordinate> cells = new ArrayList<>();
        for (int[] d : dirs) {
            cells.add(c.translate(d[0], d[1]));
        }
        java.util.Collections.shuffle(cells, random);
        if (includeSelf) {
            cells.add(c); // pushed last = tried first
        }
        cells.forEach(candidates::push); // push() = on top of the stack, tried before older candidates
    }

    @Override
    public String describe() {
        return useParity ? "Hunts on a diagonal grid, then targets." : "Hunts randomly, then targets.";
    }
}
