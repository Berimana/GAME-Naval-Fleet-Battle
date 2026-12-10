package com.navalbattle.view;

import com.navalbattle.model.FleetBuilder;
import com.navalbattle.model.Orientation;
import com.navalbattle.model.ShipType;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;

/**
 * "Deploy your fleet" screen.
 * <p>
 * LEARNING NOTE: Key Bindings ({@code InputMap} + {@code ActionMap}) are the Swing way to
 * handle keyboard shortcuts. Unlike a KeyListener they work even when the component
 * doesn't have the focus.
 */
public class PlacementPanel extends JPanel {

    private final JLabel header = new JLabel();
    private final JLabel nextShipLabel = new JLabel();
    private final BoardView boardView = new BoardView();
    private final DefaultListModel<String> remainingModel = new DefaultListModel<>();
    private final JList<String> remainingList = new JList<>(remainingModel);
    private final JButton rotateButton = new JButton("Rotate (R)");
    private final JButton randomButton = new JButton("Random fleet");
    private final JButton undoButton = new JButton("Undo (Ctrl+Z)");
    private final JButton clearButton = new JButton("Clear");
    private final JButton readyButton = new JButton("Ready for battle!");

    public PlacementPanel() {
        super(new BorderLayout(16, 16));
        setBorder(BorderFactory.createEmptyBorder(16, 20, 16, 20));

        header.setFont(Theme.HEADER_FONT);
        header.setIconTextGap(12);
        add(header, BorderLayout.NORTH);
        add(boardView, BorderLayout.CENTER);

        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setPreferredSize(new Dimension(260, 400));
        nextShipLabel.setFont(Theme.BODY_FONT);
        side.add(left(nextShipLabel));
        side.add(Box.createVerticalStrut(8));
        side.add(left(new JLabel("Ships waiting in harbour:")));
        remainingList.setBackground(Theme.NAVY);
        remainingList.setForeground(Theme.TEXT_LIGHT);
        remainingList.setFocusable(false);
        JScrollPane scroll = new JScrollPane(remainingList);
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        scroll.setMaximumSize(new Dimension(260, 130));
        side.add(scroll);
        side.add(Box.createVerticalStrut(12));
        for (JButton b : new JButton[]{rotateButton, randomButton, undoButton, clearButton}) {
            b.setMaximumSize(new Dimension(260, 34));
            side.add(left(b));
            side.add(Box.createVerticalStrut(6));
        }
        side.add(Box.createVerticalStrut(12));
        JLabel hint = new JLabel("<html><i>Left-click: place the bow<br>Right-click or R: rotate<br>"
                + "Ships may not touch, even diagonally.</i></html>");
        hint.setForeground(new Color(180, 200, 220));
        side.add(left(hint));
        side.add(Box.createVerticalGlue());
        readyButton.setFont(Theme.HEADER_FONT);
        readyButton.setMaximumSize(new Dimension(260, 50));
        side.add(left(readyButton));
        add(side, BorderLayout.EAST);

        bindKey("R", "rotate", rotateButton);
        bindKey("control Z", "undo", undoButton);
    }

    private void bindKey(String keyStroke, String name, JButton target) {
        getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(keyStroke), name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isShowing()) {
                    target.doClick();
                }
            }
        });
    }

    private static <T extends JComponent> T left(T c) {
        c.setAlignmentX(Component.LEFT_ALIGNMENT);
        return c;
    }

    /** Redraws everything from the model. */
    public void refresh(FleetBuilder builder) {
        header.setIcon(new FlagIcon(builder.getPlayer().getFlag(), 48));
        header.setText(builder.getPlayer().getName() + ", deploy your fleet");
        ShipType next = builder.nextShip();
        String orient = builder.getOrientation() == Orientation.HORIZONTAL ? "horizontal ↔" : "vertical ↕";
        nextShipLabel.setText(next == null
                ? "<html><b>Fleet complete!</b> Press Ready.</html>"
                : "<html>Next: <b>" + next.displayName() + "</b> (" + next.length() + ")<br>Orientation: " + orient + "</html>");
        remainingModel.clear();
        for (ShipType t : builder.getRemaining()) {
            remainingModel.addElement(t.displayName() + "  " + "■".repeat(t.length()));
        }
        readyButton.setEnabled(builder.isComplete());
        undoButton.setEnabled(builder.getBoard().getFleet().size() > 0);
        boardView.repaint();
    }

    public BoardView getBoardView() { return boardView; }
    public JButton getRotateButton() { return rotateButton; }
    public JButton getRandomButton() { return randomButton; }
    public JButton getUndoButton() { return undoButton; }
    public JButton getClearButton() { return clearButton; }
    public JButton getReadyButton() { return readyButton; }
}
