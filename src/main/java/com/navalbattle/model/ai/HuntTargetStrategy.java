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
        // 3) Hunt.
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
            Coordinate c = outcome.target();
            openHits.add(c);
            // push() puts them on top so they are tried before older candidates
            int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
            List<Coordinate> neighbours = new ArrayList<>();
            for (int[] d : dirs) {
                neighbours.add(c.translate(d[0], d[1]));
            }
            java.util.Collections.shuffle(neighbours, random);
            neighbours.forEach(candidates::push);
        } else if (outcome.result() == ShotResult.SUNK) {
            openHits.clear();
            candidates.clear();
        }
    }

    @Override
    public String describe() {
        return useParity ? "Hunts on a diagonal grid, then targets." : "Hunts randomly, then targets.";
    }
}
