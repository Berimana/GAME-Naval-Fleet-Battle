package com.navalbattle.view;

import javax.swing.JCheckBoxMenuItem;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.KeyEvent;

/**
 * The window. It stacks every screen in a {@link CardLayout} - like a deck of cards,
 * only the top card is visible - and owns the menu bar.
 */
public class MainFrame extends JFrame {

    public static final String SETUP = "setup";
    public static final String PLACEMENT = "placement";
    public static final String HANDOVER = "handover";
    public static final String BATTLE = "battle";
    public static final String GAME_OVER = "gameOver";

    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);

    private final SetupPanel setupPanel = new SetupPanel();
    private final PlacementPanel placementPanel = new PlacementPanel();
    private final HandoverPanel handoverPanel = new HandoverPanel();
    private final BattlePanel battlePanel = new BattlePanel();
    private final GameOverPanel gameOverPanel = new GameOverPanel();

    private final JMenuItem newGameItem = new JMenuItem("New game");
    private final JMenuItem hallOfFameItem = new JMenuItem("Hall of Fame");
    private final JCheckBoxMenuItem soundItem = new JCheckBoxMenuItem("Sound effects", true);
    private final JMenuItem screenshotItem = new JMenuItem("Save screenshot...");
    private final JMenuItem quitItem = new JMenuItem("Quit");
    private final JMenuItem rulesItem = new JMenuItem("How to play");
    private final JMenuItem aboutItem = new JMenuItem("About");

    public MainFrame() {
        super("Naval Fleet Battle");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        deck.add(setupPanel, SETUP);
        deck.add(placementPanel, PLACEMENT);
        deck.add(handoverPanel, HANDOVER);
        deck.add(battlePanel, BATTLE);
        deck.add(gameOverPanel, GAME_OVER);
        setContentPane(deck);
        setJMenuBar(buildMenu());
        setMinimumSize(new Dimension(980, 720));
        setSize(1120, 800);
        setLocationRelativeTo(null); // centre on screen
    }

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();
        JMenu game = new JMenu("Game");
        game.setMnemonic(KeyEvent.VK_G);
        newGameItem.setAccelerator(KeyStroke.getKeyStroke("control N"));
        quitItem.setAccelerator(KeyStroke.getKeyStroke("control Q"));
        game.add(newGameItem);
        game.add(hallOfFameItem);
        screenshotItem.setAccelerator(KeyStroke.getKeyStroke("F12"));
        game.add(screenshotItem);
        game.addSeparator();
        game.add(soundItem);
        game.addSeparator();
        game.add(quitItem);
        JMenu help = new JMenu("Help");
        help.setMnemonic(KeyEvent.VK_H);
        rulesItem.setAccelerator(KeyStroke.getKeyStroke("F1"));
        help.add(rulesItem);
        help.add(aboutItem);
        bar.add(game);
        bar.add(help);
        return bar;
    }

    public void showCard(String name) {
        cards.show(deck, name);
    }

    public SetupPanel getSetupPanel() { return setupPanel; }
    public PlacementPanel getPlacementPanel() { return placementPanel; }
    public HandoverPanel getHandoverPanel() { return handoverPanel; }
    public BattlePanel getBattlePanel() { return battlePanel; }
    public GameOverPanel getGameOverPanel() { return gameOverPanel; }
    public JMenuItem getNewGameItem() { return newGameItem; }
    public JMenuItem getHallOfFameItem() { return hallOfFameItem; }
    public JCheckBoxMenuItem getSoundItem() { return soundItem; }
    public JMenuItem getScreenshotItem() { return screenshotItem; }
    public JMenuItem getQuitItem() { return quitItem; }
    public JMenuItem getRulesItem() { return rulesItem; }
    public JMenuItem getAboutItem() { return aboutItem; }
}
