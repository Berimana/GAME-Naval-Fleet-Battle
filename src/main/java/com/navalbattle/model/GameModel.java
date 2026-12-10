package com.navalbattle.model;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The rules of the game. This class is the "M" of MVC: it has no idea Swing exists.
 * You could plug a console UI or a network UI onto it without changing a line.
 */
public class GameModel {

    public enum Phase { PLACEMENT, BATTLE, OVER }

    private final Player[] players = new Player[2];
    private final GameMode mode;
    private final boolean extraShotOnHit;
    // LEARNING NOTE: CopyOnWriteArrayList is safe if a listener unsubscribes while we iterate.
    private final List<GameListener> listeners = new CopyOnWriteArrayList<>();

    private int currentIndex;
    private Phase phase = Phase.PLACEMENT;
    private Instant battleStart;
    private Instant battleEnd;
    private Player winner;

    public GameModel(GameMode mode, Player first, Player second, boolean extraShotOnHit) {
        if (first.getFlag() == second.getFlag()) {
            // Rule from the brief: two commanders can never share a flag.
            throw new IllegalArgumentException("Both commanders cannot sail under the same flag!");
        }
        this.mode = mode;
        this.players[0] = first;
        this.players[1] = second;
        this.extraShotOnHit = extraShotOnHit;
    }

    public void addListener(GameListener l) { listeners.add(l); }
    public void removeListener(GameListener l) { listeners.remove(l); }

    /** Called once both fleets are placed. */
    public void startBattle() {
        for (Player p : players) {
            if (!p.getBoard().isFleetComplete()) {
                throw new IllegalStateException(p.getName() + " has not finished placing the fleet");
            }
        }
        phase = Phase.BATTLE;
        currentIndex = 0;
        battleStart = Instant.now();
        listeners.forEach(l -> l.turnChanged(getCurrentPlayer()));
    }

    /**
     * The current player fires at the opponent.
     * @return the outcome; ALREADY_TARGETED means nothing changed.
     */
    public ShotOutcome fire(Coordinate target) {
        if (phase != Phase.BATTLE) {
            throw new IllegalStateException("Not in battle");
        }
        Player shooter = getCurrentPlayer();
        Player victim = getOpponent();
        ShotOutcome outcome = victim.getBoard().receiveShot(target);
        if (outcome.result() == ShotResult.ALREADY_TARGETED) {
            return outcome;
        }
        shooter.recordShot(outcome);
        if (shooter.isComputer()) {
            shooter.getAi().learn(outcome);
        }
        listeners.forEach(l -> l.shotFired(shooter, victim, outcome));

        if (victim.getBoard().isFleetDestroyed()) {
            phase = Phase.OVER;
            winner = shooter;
            battleEnd = Instant.now();
            listeners.forEach(l -> l.gameOver(shooter, victim));
            return outcome;
        }
        boolean keepTurn = extraShotOnHit && outcome.isHit();
        if (!keepTurn) {
            currentIndex = 1 - currentIndex;
        }
        listeners.forEach(l -> l.turnChanged(getCurrentPlayer()));
        return outcome;
    }

    public Player getCurrentPlayer() { return players[currentIndex]; }
    public Player getOpponent() { return players[1 - currentIndex]; }
    public Player getPlayer(int index) { return players[index]; }
    public Player opponentOf(Player p) { return p == players[0] ? players[1] : players[0]; }
    public GameMode getMode() { return mode; }
    public Phase getPhase() { return phase; }
    public Player getWinner() { return winner; }
    public boolean isExtraShotOnHit() { return extraShotOnHit; }

    /** LEARNING NOTE: java.time.Duration measures elapsed time cleanly. */
    public Duration getBattleDuration() {
        if (battleStart == null) {
            return Duration.ZERO;
        }
        return Duration.between(battleStart, battleEnd != null ? battleEnd : Instant.now());
    }
}
