package com.navalbattle.model.ai;

import com.navalbattle.model.Coordinate;

import java.util.Random;

/** The easiest opponent: fires at random unknown cells. */
public class RandomStrategy extends AbstractAiStrategy {

    public RandomStrategy(Random random) {
        super(random);
    }

    @Override
    public Coordinate nextShot() {
        return randomUnknown(c -> true);
    }

    @Override
    public String describe() {
        return "Fires at random.";
    }
}
