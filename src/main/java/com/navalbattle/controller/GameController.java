package com.navalbattle.controller;

import com.navalbattle.model.Coordinate;
import com.navalbattle.model.FleetBuilder;
import com.navalbattle.model.GameListener;
import com.navalbattle.model.GameMode;
import com.navalbattle.model.GameModel;
import com.navalbattle.model.Player;
import com.navalbattle.model.ShipType;
import com.navalbattle.model.ShotOutcome;
import com.navalbattle.model.ShotResult;
import com.navalbattle.model.ai.Difficulty;
import com.navalbattle.service.GameRecord;
import com.navalbattle.service.ScoreRepository;
import com.navalbattle.service.SettingsStore;
import com.navalbattle.service.SoundEngine;
import com.navalbattle.service.SoundEngine.Sfx;
import com.navalbattle.view.BattlePanel;
import com.navalbattle.view.BoardView;
import com.navalbattle.view.HallOfFameTableModel;
import com.navalbattle.view.MainFrame;
import com.navalbattle.view.PlacementPanel;
import com.navalbattle.view.SetupPanel;
import com.navalbattle.view.Theme;

import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.logging.Logger;

/**
 * The "C" of MVC. It:
 * <ol>
 *   <li>listens to the VIEW (button clicks, board clicks),</li>
 *   <li>turns them into calls on the MODEL ({@link GameModel}, {@link FleetBuilder}),</li>
 *   <li>listens to the MODEL ({@link GameListener}) and updates the VIEW.</li>
 * </ol>
 * The model never calls Swing, the views never change the model directly.
 */
public class GameController implements GameListener {

    private static final Logger LOG = Logger.getLogger(GameController.class.getName());
    private static final Color MISS_COLOR = new Color(150, 200, 255);
    private static final Color HIT_COLOR = Theme.ACCENT;
    private static final Color SUNK_COLOR = new Color(255, 90, 70);

    /** Everything chosen on the setup screen, kept so "Rematch" can reuse it. */
    private record SetupChoice(GameMode mode, Difficulty difficulty, String name1,
                               com.navalbattle.model.Flag flag1, String name2,
                               com.navalbattle.model.Flag flag2, boolean extraShot, boolean movingFleets,
                               boolean shipsMayTouch) { }

    private final MainFrame frame;
    private final SoundEngine sounds;
    private final ScoreRepository scores;
    private final SettingsStore settings;
    private final Random random;
    private final List<Timer> pendingTimers = new ArrayList<>();

    private SetupChoice lastSetup;
    private GameModel model;
    private FleetBuilder builder;
    private int placingIndex;
    private Player viewer;          // whose eyes are on the screen right now
    private boolean inputLocked = true;
    private Runnable afterHandover = () -> { };

    public GameController(MainFrame frame, SoundEngine sounds, ScoreRepository scores,
                          SettingsStore settings, Random random) {
        this.frame = frame;
        this.sounds = sounds;
        this.scores = scores;
        this.settings = settings;
        this.random = random;
        wireSetup();
        wirePlacement();
        wireBattle();
        wireMenusAndEndScreen();
    }

    public void start() {
        frame.getSetupPanel().setName1(settings.lastName());
        frame.getSetupPanel().setFlag1(settings.lastFlag());
        sounds.setEnabled(settings.soundOn());
        frame.getSoundItem().setSelected(settings.soundOn());
        frame.showCard(MainFrame.SETUP);
        frame.setVisible(true);
    }

    // =================================================================== wiring

    private void wireSetup() {
        frame.getSetupPanel().getStartButton().addActionListener(e -> onStartPressed());
    }

    private void wirePlacement() {
        PlacementPanel p = frame.getPlacementPanel();
        p.getBoardView().setCellListener(new BoardView.CellListener() {
            /** True between pressing on a placed ship and releasing the button (a drag). */
            private boolean dragging;

            @Override
            public void cellClicked(Coordinate cell, boolean secondaryButton) {
                boolean onShip = cell != null && builder.getBoard().shipAt(cell) != null;
                if (secondaryButton) {
                    if (onShip) {                       // turn a placed ship where it is
                        if (builder.rotatePlaced(cell)) sounds.play(Sfx.CLICK);
                        else Toolkit.getDefaultToolkit().beep();
                    } else {
                        builder.rotate();               // turn the ship in hand
                    }
                } else if (onShip) {
                    builder.pickUp(cell);               // start dragging a placed ship
                    dragging = true;
                } else if (builder.placeAt(builder.anchorFor(cell))) {
                    sounds.play(Sfx.CLICK);
                } else {
                    Toolkit.getDefaultToolkit().beep();
                }
                refreshPlacement();
            }

            @Override
            public void cellReleased(Coordinate cell) {
                if (!dragging) {
                    return;
                }
                dragging = false;
                // dropped on the sea: place it there; outside the grid or blocked: it stays in hand
                if (cell != null && builder.placeAt(builder.anchorFor(cell))) {
                    sounds.play(Sfx.CLICK);
                } else if (cell != null) {
                    Toolkit.getDefaultToolkit().beep();
                }
                refreshPlacement();
            }

            @Override
            public void cellHovered(Coordinate cell) {
                updatePreview(cell);
            }

            @Override
            public void wheelTurned(int notches) {
                builder.rotate();
                refreshPlacement();
            }
        });
        p.onShipChosen(type -> { builder.select(type); refreshPlacement(); });
        p.getRotateButton().addActionListener(e -> { builder.rotate(); refreshPlacement(); });
        p.getRandomButton().addActionListener(e -> { builder.randomize(random); refreshPlacement(); });
        p.getUndoButton().addActionListener(e -> { builder.undo(); refreshPlacement(); });
        p.getClearButton().addActionListener(e -> { builder.clear(); refreshPlacement(); });
        p.getReadyButton().addActionListener(e -> onFleetReady());
        frame.getHandoverPanel().getReadyButton().addActionListener(e -> afterHandover.run());
    }

    private void wireBattle() {
        // LEARNING NOTE: CellListener has one abstract method, so a lambda can implement it.
        frame.getBattlePanel().getEnemyBoard().setCellListener((cell, secondary) -> {
            if (!secondary && cell != null) {
                onHumanFire(cell);
            }
        });
    }

    private void wireMenusAndEndScreen() {
        frame.getNewGameItem().addActionListener(e -> {
            if (model == null || model.getPhase() == GameModel.Phase.OVER || confirm("Abandon the current battle?")) {
                showSetup();
            }
        });
        frame.getHallOfFameItem().addActionListener(e -> showHallOfFame());
        frame.getScreenshotItem().addActionListener(e -> saveScreenshot());
        frame.getSoundItem().addActionListener(e -> {
            boolean on = frame.getSoundItem().isSelected();
            sounds.setEnabled(on);
            settings.setSoundOn(on);
        });
        frame.getQuitItem().addActionListener(e -> System.exit(0));
        frame.getRulesItem().addActionListener(e -> showRules());
        frame.getAboutItem().addActionListener(e -> JOptionPane.showMessageDialog(frame,
                "Naval Fleet Battle\nA Java Swing MVC learning project.", "About",
                JOptionPane.INFORMATION_MESSAGE));
        frame.getGameOverPanel().getRematchButton().addActionListener(e -> startGame(lastSetup));
        frame.getGameOverPanel().getNewGameButton().addActionListener(e -> showSetup());
        frame.getGameOverPanel().getQuitButton().addActionListener(e -> System.exit(0));
    }

    // =================================================================== setup

    private void showSetup() {
        abandonGame();
        frame.showCard(MainFrame.SETUP);
    }

    private void onStartPressed() {
        SetupPanel s = frame.getSetupPanel();
        String n1 = s.getName1().strip();
        String n2 = s.getName2().strip();
        if (n1.isEmpty() || n2.isEmpty()) {
            error("Every commander needs a name.");
            return;
        }
        if (n1.length() > 20 || n2.length() > 20) {
            error("Names must be 20 characters or less.");
            return;
        }
        if (s.getFlag1() == s.getFlag2()) {
            error("Both commanders cannot sail under the same flag!\nPlease choose two different countries.");
            return;
        }
        settings.setLastName(n1);
        settings.setLastFlag(s.getFlag1());
        startGame(new SetupChoice(s.getMode(), s.getDifficulty(), n1, s.getFlag1(), n2, s.getFlag2(),
                s.isExtraShot(), s.isMovingFleets(), s.isShipsMayTouch()));
    }

    private void startGame(SetupChoice choice) {
        abandonGame();
        lastSetup = choice;
        Player p1 = new Player(choice.name1(), choice.flag1(), Player.Camo.WOODLAND_GREEN, null);
        Player p2 = new Player(choice.name2(), choice.flag2(), Player.Camo.DESERT_BROWN_GRAY,
                choice.mode() == GameMode.VS_COMPUTER ? choice.difficulty().create(random) : null);
        try {
            model = new GameModel(choice.mode(), p1, p2, choice.extraShot(), choice.movingFleets(),
                    choice.shipsMayTouch());
        } catch (IllegalArgumentException ex) {
            error(ex.getMessage()); // the model enforces the rules too, the view is just a first line of defence
            return;
        }
        model.addListener(this);
        LOG.info(() -> "New game: " + p1 + " vs " + p2 + " (" + choice.mode() + ")");
        beginPlacement(0);
    }

    private void abandonGame() {
        pendingTimers.forEach(Timer::stop);
        pendingTimers.clear();
        if (model != null) {
            model.removeListener(this);
        }
        model = null;
        inputLocked = true;
    }

    // =================================================================== placement

    private void beginPlacement(int index) {
        placingIndex = index;
        builder = new FleetBuilder(model.getPlayer(index));
        BoardView bv = frame.getPlacementPanel().getBoardView();
        bv.setBoard(builder.getBoard(), builder.getPlayer().getCamo(), true);
        bv.setInteractive(true);
        refreshPlacement();
        if (index == 1) {
            handover(builder.getPlayer(), "Deploy your fleet in secret.", () -> frame.showCard(MainFrame.PLACEMENT));
        } else {
            frame.showCard(MainFrame.PLACEMENT);
        }
    }

    private void refreshPlacement() {
        frame.getPlacementPanel().refresh(builder);
        updatePreview(frame.getPlacementPanel().getBoardView().getHover());
    }

    private void updatePreview(Coordinate hover) {
        ShipType next = builder.nextShip();
        Coordinate anchor = builder.anchorFor(hover); // where the ship would really go (snapped inside)
        boolean valid = builder.canPlaceAt(anchor);
        frame.getPlacementPanel().getBoardView().setPlacementPreview(next, anchor,
                builder.getOrientation(), builder.getHeading().direction(), valid);
    }

    private void onFleetReady() {
        if (!builder.isComplete()) {
            return;
        }
        if (placingIndex == 0 && model.getMode() == GameMode.VS_FRIEND) {
            beginPlacement(1);
            return;
        }
        if (placingIndex == 0) { // the computer deploys instantly
            model.getPlayer(1).getBoard().placeFleetRandomly(random);
        }
        startBattle();
    }

    // =================================================================== battle

    private void startBattle() {
        BattlePanel bp = frame.getBattlePanel();
        bp.clearLog();
        bp.log("Battle stations! " + model.getPlayer(0).getName() + " vs " + model.getPlayer(1).getName(), Theme.ACCENT);
        if (model.isExtraShotOnHit()) {
            bp.log("Rule: a hit earns a bonus shot.", Theme.TEXT_LIGHT);
        }
        if (model.isMovingFleets()) {
            bp.log("Rule: fleets sail one cell after every round. Old markers fade.", Theme.TEXT_LIGHT);
        }
        if (model.getMode() == GameMode.VS_COMPUTER) {
            viewer = model.getPlayer(0);
            bp.showPerspective(viewer, model.getPlayer(1));
            frame.showCard(MainFrame.BATTLE);
        } else {
            viewer = null; // first turn will trigger a handover screen
        }
        model.startBattle(); // fires turnChanged(...) -> see below
    }

    /** MODEL -> CONTROLLER: whose turn is it now? */
    @Override
    public void turnChanged(Player current) {
        if (model == null || model.getPhase() != GameModel.Phase.BATTLE) {
            return;
        }
        BattlePanel bp = frame.getBattlePanel();
        bp.updateScoreboard(model.getPlayer(0), model.getPlayer(1), current);

        if (model.getMode() == GameMode.VS_COMPUTER) {
            if (current.isComputer()) {
                lockInput(true);
                bp.setStatus(current.getName() + " is taking aim...", Theme.TEXT_LIGHT);
                schedule(650 + random.nextInt(600), this::computerFire);
            } else {
                lockInput(false);
                bp.setStatus("Your turn, " + current.getName() + ": pick a target in enemy waters!", Theme.OK_GREEN);
            }
            return;
        }
        // VS_FRIEND (hot seat)
        if (current == viewer) {
            lockInput(false);
            bp.setStatus("Bonus shot! Fire again, " + current.getName() + "!", Theme.OK_GREEN);
        } else if (viewer == null) {
            handoverToShooter(current);
        } else {
            lockInput(true);
            schedule(1400, () -> handoverToShooter(current));
        }
    }

    private void handoverToShooter(Player shooter) {
        handover(shooter, "It's your turn to fire.", () -> {
            viewer = shooter;
            BattlePanel bp = frame.getBattlePanel();
            bp.showPerspective(shooter, model.opponentOf(shooter));
            bp.updateScoreboard(model.getPlayer(0), model.getPlayer(1), shooter);
            bp.setStatus("Your turn, " + shooter.getName() + ": pick a target!", Theme.OK_GREEN);
            lockInput(false);
            frame.showCard(MainFrame.BATTLE);
        });
    }

    private void handover(Player next, String reason, Runnable then) {
        frame.getHandoverPanel().prepare(next, reason);
        afterHandover = then;
        frame.showCard(MainFrame.HANDOVER);
    }

    private void computerFire() {
        if (model == null || model.getPhase() != GameModel.Phase.BATTLE || !model.getCurrentPlayer().isComputer()) {
            return;
        }
        model.fire(model.chooseComputerTarget());
    }

    private void onHumanFire(Coordinate cell) {
        if (inputLocked || model == null || model.getPhase() != GameModel.Phase.BATTLE) {
            return;
        }
        Player current = model.getCurrentPlayer();
        if (current.isComputer() || current != viewer) {
            return;
        }
        ShotOutcome outcome = model.fire(cell);
        if (outcome.result() == ShotResult.ALREADY_TARGETED) {
            Toolkit.getDefaultToolkit().beep();
            String why = model.isMovingFleets()
                    ? "You already fired at " + cell.label() + " this round (or it's a wreck)."
                    : "You already fired at " + cell.label() + ".";
            frame.getBattlePanel().setStatus(why + " Choose another cell.", Theme.BAD_RED);
        }
    }

    /** MODEL -> CONTROLLER: the ships sailed. The boards animate by themselves; we just report it. */
    @Override
    public void fleetsMoved(int round) {
        frame.getBattlePanel().log("⚓ Round " + round + " over: both fleets sail on...", new Color(150, 170, 190));
    }

    /** MODEL -> CONTROLLER: a shell landed somewhere. */
    @Override
    public void shotFired(Player shooter, Player target, ShotOutcome outcome) {
        BattlePanel bp = frame.getBattlePanel();
        BoardView board = target == viewer ? bp.getOwnBoard() : bp.getEnemyBoard();
        board.animateShot(outcome);

        String where = outcome.target().label();
        switch (outcome.result()) {
            case MISS -> {
                sounds.play(Sfx.SPLASH);
                bp.log(shooter.getName() + " fires at " + where + ": splash, miss.", MISS_COLOR);
                bp.setStatus(shooter == viewer ? "Miss at " + where + "." : "The enemy missed at " + where + ".", MISS_COLOR);
            }
            case HIT -> {
                sounds.play(Sfx.EXPLOSION);
                bp.log(shooter.getName() + " fires at " + where + ": HIT! A " + outcome.ship().getType().displayName()
                        + " is burning.", HIT_COLOR);
                bp.setStatus(shooter == viewer ? "HIT at " + where + "! Something is burning..."
                        : "Your " + outcome.ship().getType().displayName() + " was hit at " + where + "!", HIT_COLOR);
            }
            case HIT_AGAIN -> {
                sounds.play(Sfx.EXPLOSION);
                bp.log(shooter.getName() + " fires at " + where + ": hits a " + outcome.ship().getType().displayName()
                        + " that was already burning.", HIT_COLOR);
                bp.setStatus(shooter == viewer ? "Hit at " + where + ", but that section was already burning."
                        : "A burning section of your " + outcome.ship().getType().displayName() + " was hit again.", HIT_COLOR);
            }
            case SUNK -> {
                sounds.play(Sfx.SINK);
                String ship = outcome.ship().getType().displayName();
                bp.log(shooter.getName() + " SINKS " + target.getName() + "'s " + ship + "! ("
                        + target.getBoard().shipsAfloat() + " ships left)", SUNK_COLOR);
                bp.setStatus(shooter == viewer ? "You sank the enemy " + ship + "!" : "Your " + ship + " burns and sinks!", SUNK_COLOR);
            }
            default -> { }
        }
        bp.updateScoreboard(model.getPlayer(0), model.getPlayer(1), model.getCurrentPlayer());
    }

    /** MODEL -> CONTROLLER: a whole fleet is at the bottom of the sea. */
    @Override
    public void gameOver(Player winner, Player loser) {
        lockInput(true);
        BattlePanel bp = frame.getBattlePanel();
        bp.setStatus(winner.getName() + " has sunk the entire enemy fleet!", Theme.ACCENT);
        bp.log("*** " + winner.getName() + " WINS in " + winner.getShotsFired() + " shots ***", Theme.ACCENT);
        boolean humanLost = model.getMode() == GameMode.VS_COMPUTER && winner.isComputer();
        sounds.play(humanLost ? Sfx.DEFEAT : Sfx.VICTORY);

        scores.save(new GameRecord(LocalDateTime.now(), winner.getName(), winner.getFlag().countryName(),
                loser.getName(), winner.getShotsFired(), winner.getAccuracy(),
                model.getBattleDuration().toSeconds(), model.getMode().name()));

        GameModel finished = model;
        schedule(2600, () -> {
            frame.getGameOverPanel().show(winner, loser, finished.getBattleDuration(), scores.top(10));
            frame.showCard(MainFrame.GAME_OVER);
        });
    }

    // =================================================================== helpers

    private void lockInput(boolean locked) {
        inputLocked = locked;
        frame.getBattlePanel().setTargetingEnabled(!locked);
    }

    /** Runs code once after a delay, on the Swing thread. Kept so we can cancel on "New game". */
    private void schedule(int delayMs, Runnable action) {
        Timer timer = new Timer(delayMs, null);
        timer.addActionListener(e -> {
            pendingTimers.remove(timer);
            action.run();
        });
        timer.setRepeats(false);
        pendingTimers.add(timer);
        timer.start();
    }

    private void showHallOfFame() {
        HallOfFameTableModel tm = new HallOfFameTableModel();
        tm.setRecords(scores.top(20));
        JTable table = new JTable(tm);
        table.setAutoCreateRowSorter(true);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setPreferredSize(new Dimension(640, 300));
        JOptionPane.showMessageDialog(frame, scroll, "Hall of Fame  —  " + scores.getFile(),
                JOptionPane.PLAIN_MESSAGE);
    }

    /**
     * LEARNING NOTE: any Swing component can paint itself into a BufferedImage,
     * and ImageIO.write saves that image as a PNG. JFileChooser asks where.
     */
    private void saveScreenshot() {
        java.awt.Container content = frame.getContentPane();
        java.awt.image.BufferedImage shot = new java.awt.image.BufferedImage(
                content.getWidth(), content.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = shot.createGraphics();
        content.paint(g);
        g.dispose();

        javax.swing.JFileChooser chooser = new javax.swing.JFileChooser();
        chooser.setSelectedFile(new java.io.File("naval-battle-"
                + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                + ".png"));
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PNG images", "png"));
        if (chooser.showSaveDialog(frame) != javax.swing.JFileChooser.APPROVE_OPTION) {
            return;
        }
        java.io.File file = chooser.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".png")) {
            file = new java.io.File(file.getParentFile(), file.getName() + ".png");
        }
        try {
            javax.imageio.ImageIO.write(shot, "png", file);
        } catch (java.io.IOException ex) {
            error("Could not save the screenshot:\n" + ex.getMessage());
        }
    }

    private void showRules() {
        JOptionPane.showMessageDialog(frame, """
                <html><body style='width:380px'>
                <h2>How to play</h2>
                <p>Each commander secretly deploys a fleet on a 10&times;10 grid:<br>
                1 Aircraft Carrier (5), 2 Battleships (4) and 2 Cruisers (3).
                Choose any ship in the harbour list, turn it to any of the 4 headings
                (R, right-click or mouse wheel) and click to drop it. Drag a placed ship to move it,
                right-click it to turn it. Unless "Ships may touch" is on, ships need one cell of water around them.</p>
                <p>Then take turns firing blind at the enemy waters.
                A white ring is a miss, a flame is a hit.
                When every unit of a ship is hit, it burns and sinks.</p>
                <p><b>Moving fleets:</b> after both commanders fire, every ship afloat
                sails one cell along its row or column and turns around at the edge.
                Bigger ships have right of way; two ships of the same size that meet both turn around.
                Damage sails with the ship, so old hit markers fade.</p>
                <p><b>Sink the whole enemy fleet first to win!</b></p>
                <p>Shortcuts: R rotate, Ctrl+Z undo, Ctrl+N new game, F12 screenshot, F1 help.</p>
                </body></html>""", "How to play", JOptionPane.INFORMATION_MESSAGE);
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(frame, message, "Cannot do that", JOptionPane.WARNING_MESSAGE);
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(frame, message, "Are you sure?",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION;
    }
}
