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
    private final boolean movingFleets;
    // LEARNING NOTE: CopyOnWriteArrayList is safe if a listener unsubscribes while we iterate.
    private final List<GameListener> listeners = new CopyOnWriteArrayList<>();

    private int currentIndex;
    private Phase phase = Phase.PLACEMENT;
    private Instant battleStart;
    private Instant battleEnd;
    private Player winner;

    public GameModel(GameMode mode, Player first, Player second, boolean extraShotOnHit) {
        this(mode, first, second, extraShotOnHit, false);
    }

    /**
     * @param movingFleets if true, every afloat ship sails one cell at the end of each round
     */
    public GameModel(GameMode mode, Player first, Player second, boolean extraShotOnHit, boolean movingFleets) {
        this(mode, first, second, extraShotOnHit, movingFleets, false);
    }

    /**
     * @param movingFleets  if true, every afloat ship sails one cell at the end of each round
     * @param shipsMayTouch if true, ships may be deployed side by side (never overlapping)
     */
    public GameModel(GameMode mode, Player first, Player second, boolean extraShotOnHit,
                     boolean movingFleets, boolean shipsMayTouch) {
        if (first.getFlag() == second.getFlag()) {
            // Rule from the brief: two commanders can never share a flag.
            throw new IllegalArgumentException("Both commanders cannot sail under the same flag!");
        }
        this.mode = mode;
        this.players[0] = first;
        this.players[1] = second;
        this.extraShotOnHit = extraShotOnHit;
        this.movingFleets = movingFleets;
        for (Player p : players) {
            p.getBoard().setMovingFleet(movingFleets);
            p.getBoard().setTouchingAllowed(shipsMayTouch);
            if (p.isComputer()) {
                p.getAi().setTargetsMove(movingFleets);
                p.getAi().setShipsMayTouch(shipsMayTouch);
            }
        }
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
            if (movingFleets && currentIndex == 0) {
                sailFleets(); // both commanders have fired: end of the round
            }
        }
        listeners.forEach(l -> l.turnChanged(getCurrentPlayer()));
        return outcome;
    }

    private void sailFleets() {
        for (Player p : players) {
            p.getBoard().moveFleet();
        }
        for (Player p : players) {
            if (p.isComputer()) {
                p.getAi().enemyFleetMoved(); // its old knowledge is now out of date
            }
        }
        int round = players[0].getBoard().getRound();
        listeners.forEach(l -> l.fleetsMoved(round));
    }

    /**
     * Lets the computer pick its target. It is shown only what a human sees too:
     * its own past shots and the flames on enemy ships, never the hidden hulls.
     */
    public Coordinate chooseComputerTarget() {
        Player cpu = getCurrentPlayer();
        if (!cpu.isComputer()) {
            throw new IllegalStateException("It is a human's turn");
        }
        cpu.getAi().seeFires(getOpponent().getBoard().visibleFires());
        return cpu.getAi().nextShot();
    }

    public boolean isMovingFleets() { return movingFleets; }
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
