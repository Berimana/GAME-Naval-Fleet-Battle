package com.navalbattle.view;

import com.navalbattle.model.Player;
import com.navalbattle.service.GameRecord;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.time.Duration;
import java.util.List;

/** End screen: winner, both fleets revealed, statistics and the Hall of Fame. */
public class GameOverPanel extends JPanel {

    private final JLabel banner = new JLabel("", SwingConstants.CENTER);
    private final BoardView winnerBoard = new BoardView();
    private final BoardView loserBoard = new BoardView();
    private final JLabel winnerTitle = new JLabel("", SwingConstants.CENTER);
    private final JLabel loserTitle = new JLabel("", SwingConstants.CENTER);
    private final DefaultTableModel statsModel =
            new DefaultTableModel(new Object[]{"Commander", "Shots", "Hits", "Accuracy", "Best streak", "Ships left"}, 0) {
                @Override
                public boolean isCellEditable(int row, int column) { return false; }
            };
    private final HallOfFameTableModel hallModel = new HallOfFameTableModel();
    private final JButton rematchButton = new JButton("Rematch");
    private final JButton newGameButton = new JButton("New game");
    private final JButton quitButton = new JButton("Quit");

    public GameOverPanel() {
        super(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        banner.setFont(Theme.TITLE_FONT);
        banner.setIconTextGap(16);
        add(banner, BorderLayout.NORTH);

        JPanel boards = new JPanel(new GridLayout(1, 2, 16, 0));
        boards.add(column(winnerTitle, winnerBoard));
        boards.add(column(loserTitle, loserBoard));

        JTable statsTable = new JTable(statsModel);
        statsTable.setRowHeight(22);
        JScrollPane statsScroll = new JScrollPane(statsTable);
        statsScroll.setPreferredSize(new Dimension(400, 108));
        statsScroll.setBorder(BorderFactory.createTitledBorder("This battle"));

        JTable hallTable = new JTable(hallModel);
        hallTable.setAutoCreateRowSorter(true); // click a header to sort - free with JTable
        hallTable.setRowHeight(20);
        JScrollPane hallScroll = new JScrollPane(hallTable);
        hallScroll.setPreferredSize(new Dimension(400, 140));
        hallScroll.setBorder(BorderFactory.createTitledBorder("Hall of Fame (fewest shots to win)"));

        JPanel tables = new JPanel(new BorderLayout(6, 6));
        tables.add(statsScroll, BorderLayout.NORTH);
        tables.add(hallScroll, BorderLayout.CENTER);

        JPanel center = new JPanel(new BorderLayout(8, 8));
        center.add(boards, BorderLayout.CENTER);
        center.add(tables, BorderLayout.SOUTH);
        add(center, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 4));
        for (JButton b : new JButton[]{rematchButton, newGameButton, quitButton}) {
            b.setFont(Theme.HEADER_FONT);
            buttons.add(b);
        }
        add(buttons, BorderLayout.SOUTH);
    }

    private static JPanel column(JLabel title, BoardView board) {
        title.setFont(Theme.HEADER_FONT);
        title.setIconTextGap(8);
        board.setPreferredSize(new Dimension(300, 300));
        JPanel p = new JPanel(new BorderLayout(4, 4));
        p.add(title, BorderLayout.NORTH);
        p.add(board, BorderLayout.CENTER);
        return p;
    }

    public void show(Player winner, Player loser, Duration duration, List<GameRecord> hallOfFame) {
        banner.setIcon(new FlagIcon(winner.getFlag(), 72));
        banner.setText("<html>" + winner.getName() + " wins!<br><font size=4>Battle time "
                + String.format("%d:%02d", duration.toMinutes(), duration.toSecondsPart()) + "</font></html>");
        winnerBoard.setBoard(winner.getBoard(), winner.getCamo(), true);
        loserBoard.setBoard(loser.getBoard(), loser.getCamo(), true);
        winnerTitle.setIcon(new FlagIcon(winner.getFlag(), 26));
        winnerTitle.setText(winner.getName() + "'s fleet");
        loserTitle.setIcon(new FlagIcon(loser.getFlag(), 26));
        loserTitle.setText(loser.getName() + "'s fleet (sunk)");

        statsModel.setRowCount(0);
        for (Player p : new Player[]{winner, loser}) {
            statsModel.addRow(new Object[]{p.getName(), p.getShotsFired(), p.getHits(),
                    String.format("%.1f%%", p.getAccuracy()), p.getLongestHitStreak(), p.getBoard().shipsAfloat()});
        }
        hallModel.setRecords(hallOfFame);
    }

    public JButton getRematchButton() { return rematchButton; }
    public JButton getNewGameButton() { return newGameButton; }
    public JButton getQuitButton() { return quitButton; }
}
