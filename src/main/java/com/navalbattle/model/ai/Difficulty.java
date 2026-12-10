package com.navalbattle.model.ai;

import java.util.Random;
import java.util.function.Function;

/**
 * Difficulty levels. Each constant carries a factory (a lambda) that builds its strategy.
 * LEARNING NOTE: storing a {@link Function} in an enum is a neat alternative to a switch.
 */
public enum Difficulty {
    RECRUIT("Recruit (random shots)", RandomStrategy::new),
    CAPTAIN("Captain (hunts after a hit)", r -> new HuntTargetStrategy(r, false)),
    ADMIRAL("Admiral (hunt + grid pattern)", r -> new HuntTargetStrategy(r, true));

    private final String label;
    private final Function<Random, AiStrategy> factory;

    Difficulty(String label, Function<Random, AiStrategy> factory) {
        this.label = label;
        this.factory = factory;
    }

    public AiStrategy create(Random random) {
        return factory.apply(random);
    }

    @Override
    public String toString() { return label; }
}
