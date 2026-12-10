package com.navalbattle.view;

import com.navalbattle.model.FleetBuilder;
import com.navalbattle.model.Orientation;
import com.navalbattle.model.Player;
import com.navalbattle.model.ShipType;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.ImageIcon;
import javax.swing.SwingConstants;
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
    private final DefaultListModel<ShipType> remainingModel = new DefaultListModel<>();
    private final JList<ShipType> remainingList = new JList<>(remainingModel);
    private Player.Camo camo = Player.Camo.WOODLAND_GREEN;
    private final JButton rotateButton = new JButton("Turn ↻ (R)");
    private boolean refreshing; // true while refresh() rebuilds the list, so selection events are ignored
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
        remainingList.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        remainingList.setSelectionBackground(new Color(255, 150, 40, 120));
        // LEARNING NOTE: ImageIcon wraps a BufferedImage so a JLabel/renderer can show it.
        remainingList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focus) {
                JLabel l = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focus);
                ShipType type = (ShipType) value;
                l.setText(type.displayName() + " (" + type.length() + ")");
                l.setIcon(new ImageIcon(ShipSprites.preview(type, camo, 36 * type.length())));
                l.setHorizontalTextPosition(SwingConstants.CENTER);
                l.setVerticalTextPosition(SwingConstants.BOTTOM);
                l.setHorizontalAlignment(SwingConstants.CENTER);
                return l;
            }
        });
        JScrollPane scroll = new JScrollPane(remainingList);
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        scroll.setMaximumSize(new Dimension(260, 230));
        scroll.setPreferredSize(new Dimension(260, 230));
        side.add(scroll);
        side.add(Box.createVerticalStrut(12));
        for (JButton b : new JButton[]{rotateButton, randomButton, undoButton, clearButton}) {
            b.setMaximumSize(new Dimension(260, 34));
            side.add(left(b));
            side.add(Box.createVerticalStrut(6));
        }
        side.add(Box.createVerticalStrut(12));
        JLabel hint = new JLabel("<html><i>Click a ship in the harbour list to choose it.<br>"
                + "Click the sea to drop it (it snaps inside<br>the board near the edges).<br>"
                + "R, right-click or mouse wheel: turn it<br>(4 headings: the bow is where it sails).<br>"
                + "Drag a placed ship to move it.<br>"
                + "Right-click a placed ship to turn it.</i></html>");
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
        String orient = builder.getOrientation() == Orientation.HORIZONTAL ? "horizontal" : "vertical";
        nextShipLabel.setText(next == null
                ? "<html><b>Fleet complete!</b> Press Ready,<br>or drag ships to adjust them.</html>"
                : "<html>In hand: <b>" + next.displayName() + "</b> (" + next.length() + ")<br>Heading: "
                + builder.getHeading() + " (" + orient + ")</html>");
        camo = builder.getPlayer().getCamo();
        refreshing = true;
        remainingModel.clear();
        for (ShipType t : builder.getRemaining()) {
            remainingModel.addElement(t);
        }
        if (!remainingModel.isEmpty()) {
            remainingList.setSelectedIndex(0); // the first one is the ship in hand
        }
        refreshing = false;
        readyButton.setEnabled(builder.isComplete());
        undoButton.setEnabled(builder.getBoard().getFleet().size() > 0);
        boardView.repaint();
    }

    /** Calls {@code onChoose} when the player picks a ship in the harbour list. */
    public void onShipChosen(java.util.function.Consumer<ShipType> onChoose) {
        remainingList.addListSelectionListener(e -> {
            ShipType chosen = remainingList.getSelectedValue();
            if (!refreshing && !e.getValueIsAdjusting() && chosen != null) {
                onChoose.accept(chosen);
            }
        });
    }

    public BoardView getBoardView() { return boardView; }
    public JButton getRotateButton() { return rotateButton; }
    public JButton getRandomButton() { return randomButton; }
    public JButton getUndoButton() { return undoButton; }
    public JButton getClearButton() { return clearButton; }
    public JButton getReadyButton() { return readyButton; }
}
