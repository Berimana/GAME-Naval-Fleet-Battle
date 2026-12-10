package com.navalbattle.view;

import com.navalbattle.model.Player;
import com.navalbattle.model.ShipType;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * The main battle screen: your fleet on the left, enemy waters on the right,
 * a scoreboard on top and a coloured battle log at the bottom.
 * <p>
 * LEARNING NOTE: {@link JTextPane} + {@link StyledDocument} let you write rich text
 * (colours, bold) without HTML - see {@link #log(String, Color)}.
 */
public class BattlePanel extends JPanel {

    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final int FLEET_SIZE = ShipType.placementQueue().size();

    private final BoardView ownBoard = new BoardView();
    private final BoardView enemyBoard = new BoardView();
    private final JLabel ownTitle = boardTitle();
    private final JLabel enemyTitle = boardTitle();
    private final CommanderCard card1 = new CommanderCard();
    private final CommanderCard card2 = new CommanderCard();
    private final JLabel turnLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel statusLabel = new JLabel(" ", SwingConstants.CENTER);
    private final JTextPane logPane = new JTextPane();

    public BattlePanel() {
        super(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JPanel scoreboard = new JPanel(new BorderLayout());
        scoreboard.add(card1, BorderLayout.WEST);
        scoreboard.add(card2, BorderLayout.EAST);
        turnLabel.setFont(Theme.HEADER_FONT);
        turnLabel.setForeground(Theme.ACCENT);
        scoreboard.add(turnLabel, BorderLayout.CENTER);
        add(scoreboard, BorderLayout.NORTH);

        JPanel boards = new JPanel(new GridLayout(1, 2, 18, 0));
        boards.add(wrap(ownTitle, ownBoard));
        boards.add(wrap(enemyTitle, enemyBoard));
        add(boards, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(4, 4));
        statusLabel.setFont(Theme.HEADER_FONT);
        bottom.add(statusLabel, BorderLayout.NORTH);
        logPane.setEditable(false);
        logPane.setBackground(new Color(14, 26, 40));
        logPane.setFont(Theme.MONO_FONT);
        JScrollPane scroll = new JScrollPane(logPane);
        scroll.setPreferredSize(new Dimension(800, 120));
        scroll.setBorder(BorderFactory.createTitledBorder("Battle log"));
        bottom.add(scroll, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
    }

    private static JLabel boardTitle() {
        JLabel l = new JLabel("", SwingConstants.CENTER);
        l.setFont(Theme.HEADER_FONT);
        l.setIconTextGap(10);
        return l;
    }

    private static JPanel wrap(JLabel title, BoardView board) {
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(title, BorderLayout.NORTH);
        p.add(board, BorderLayout.CENTER);
        return p;
    }

    /** Shows the battle from {@code me}'s side: my ships visible, enemy ships hidden. */
    public void showPerspective(Player me, Player enemy) {
        ownBoard.setBoard(me.getBoard(), me.getCamo(), true);
        enemyBoard.setBoard(enemy.getBoard(), enemy.getCamo(), false);
        ownTitle.setIcon(new FlagIcon(me.getFlag(), 30));
        ownTitle.setText("Your fleet — " + me.getName());
        enemyTitle.setIcon(new FlagIcon(enemy.getFlag(), 30));
        enemyTitle.setText("Enemy waters — " + enemy.getName());
    }

    public void setTargetingEnabled(boolean enabled) {
        enemyBoard.setInteractive(enabled);
        enemyBoard.setOverlayMessage(null);
    }

    public void updateScoreboard(Player p1, Player p2, Player current) {
        card1.update(p1);
        card2.update(p2);
        turnLabel.setText(current == null ? "" : "⚔ " + current.getName() + "'s turn");
    }

    public void setStatus(String text, Color color) {
        statusLabel.setText(text);
        statusLabel.setForeground(color);
    }

    public void log(String line, Color color) {
        StyledDocument doc = logPane.getStyledDocument();
        SimpleAttributeSet time = new SimpleAttributeSet();
        StyleConstants.setForeground(time, Color.GRAY);
        SimpleAttributeSet text = new SimpleAttributeSet();
        StyleConstants.setForeground(text, color);
        StyleConstants.setBold(text, color != Theme.TEXT_LIGHT);
        try {
            doc.insertString(doc.getLength(), "[" + LocalTime.now().format(CLOCK) + "] ", time);
            doc.insertString(doc.getLength(), line + "\n", text);
        } catch (BadLocationException e) {
            throw new IllegalStateException(e); // cannot happen when appending at the end
        }
        logPane.setCaretPosition(doc.getLength());
    }

    public void clearLog() {
        logPane.setText("");
    }

    public BoardView getOwnBoard() { return ownBoard; }
    public BoardView getEnemyBoard() { return enemyBoard; }

    /** Small scoreboard card: flag, name, ships afloat and accuracy. */
    private static class CommanderCard extends JPanel {
        private final JLabel name = new JLabel();
        private final JLabel stats = new JLabel();

        CommanderCard() {
            super(new BorderLayout(10, 2));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(90, 120, 150)),
                    BorderFactory.createEmptyBorder(6, 10, 6, 10)));
            name.setFont(Theme.HEADER_FONT);
            name.setIconTextGap(10);
            stats.setFont(Theme.BODY_FONT);
            add(name, BorderLayout.NORTH);
            add(stats, BorderLayout.SOUTH);
        }

        void update(Player p) {
            name.setIcon(new FlagIcon(p.getFlag(), 36));
            name.setText(p.getName());
            stats.setText(String.format("Ships afloat: %d/%d   Shots: %d   Accuracy: %.0f%%",
                    p.getBoard().shipsAfloat(), FLEET_SIZE, p.getShotsFired(), p.getAccuracy()));
        }
    }
}
