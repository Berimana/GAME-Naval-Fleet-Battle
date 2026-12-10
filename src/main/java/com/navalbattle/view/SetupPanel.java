package com.navalbattle.view;

import com.navalbattle.model.Flag;
import com.navalbattle.model.GameMode;
import com.navalbattle.model.ai.Difficulty;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.border.TitledBorder;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;

/**
 * First screen: game mode, commander names and flags.
 * <p>
 * This view is "passive": it only exposes its widgets/values. The controller decides what
 * the Start button does. LEARNING NOTE: {@link GridBagLayout} is Swing's most flexible layout.
 */
public class SetupPanel extends JPanel {

    public static final String COMPUTER_NAME = "Admiral Steel (CPU)";

    private final JRadioButton vsComputer = new JRadioButton(GameMode.VS_COMPUTER.toString(), true);
    private final JRadioButton vsFriend = new JRadioButton(GameMode.VS_FRIEND.toString());
    private final JComboBox<Difficulty> difficulty = new JComboBox<>(Difficulty.values());
    private final JTextField name1 = new JTextField("Commander", 16);
    private final JTextField name2 = new JTextField(COMPUTER_NAME, 16);
    private final JComboBox<Flag> flag1 = new JComboBox<>(Flag.values());
    private final JComboBox<Flag> flag2 = new JComboBox<>(Flag.values());
    private final JCheckBox extraShot = new JCheckBox("Bonus shot after every hit");
    private final JCheckBox movingFleets = new JCheckBox("Moving fleets (ships sail every round)", true);
    private final JCheckBox shipsMayTouch = new JCheckBox("Ships may touch", false);
    private final JButton startButton = new JButton("Deploy fleets →");
    private String rememberedFriendName = "Friend";

    public SetupPanel() {
        super(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 40, 20, 40));
        add(new TitleBanner(), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(6, 8, 6, 8);
        gc.fill = GridBagConstraints.HORIZONTAL;

        ButtonGroup group = new ButtonGroup(); // makes the radio buttons mutually exclusive
        group.add(vsComputer);
        group.add(vsFriend);
        JPanel modePanel = titled("Game mode", new JPanel(new FlowLayout(FlowLayout.LEFT)));
        modePanel.add(vsComputer);
        modePanel.add(vsFriend);
        modePanel.add(new JLabel("   Enemy skill:"));
        modePanel.add(difficulty);
        gc.gridx = 0; gc.gridy = 0; gc.gridwidth = 2;
        form.add(modePanel, gc);

        gc.gridwidth = 1; gc.gridy = 1;
        gc.gridx = 0;
        form.add(commanderPanel("Commander 1 — green woodland camo", name1, flag1), gc);
        gc.gridx = 1;
        form.add(commanderPanel("Commander 2 — brown & gray camo", name2, flag2), gc);

        gc.gridx = 0; gc.gridy = 2; gc.gridwidth = 2;
        JPanel rules = titled("Rules", new JPanel(new FlowLayout(FlowLayout.LEFT)));
        rules.add(movingFleets);
        rules.add(extraShot);
        rules.add(shipsMayTouch);
        shipsMayTouch.setToolTipText("Off (classic): ships need one cell of water around them. On: side by side is allowed.");
        movingFleets.setToolTipText("<html>After both commanders fire, every ship afloat sails one cell along its lane.<br>"
                + "Bigger ships have right of way; equal ships that meet both turn around.</html>");
        form.add(rules, gc);
        gc.gridy = 3;
        form.add(new JLabel("Fleet: 1× Carrier (5) • 2× Battleship (4) • 2× Cruiser (3)",
                javax.swing.SwingConstants.CENTER), gc);

        gc.gridy = 4; gc.fill = GridBagConstraints.NONE; gc.anchor = GridBagConstraints.CENTER;
        startButton.setFont(Theme.HEADER_FONT);
        startButton.setPreferredSize(new Dimension(260, 48));
        form.add(startButton, gc);
        JPanel holder = new JPanel(new BorderLayout()); // keeps the form near the top
        holder.setBorder(BorderFactory.createEmptyBorder(24, 0, 0, 0));
        holder.add(form, BorderLayout.NORTH);
        add(holder, BorderLayout.CENTER);
        difficulty.setSelectedItem(Difficulty.CAPTAIN);

        // Flag renderers: each combo greys out what the other one selected
        flag1.setRenderer(new FlagListRenderer(() -> (Flag) flag2.getSelectedItem()));
        flag2.setRenderer(new FlagListRenderer(() -> (Flag) flag1.getSelectedItem()));
        flag2.setSelectedItem(Flag.GERMANY);
        flag1.addActionListener(e -> flag2.repaint());
        flag2.addActionListener(e -> flag1.repaint());

        vsComputer.addActionListener(e -> updateModeWidgets());
        vsFriend.addActionListener(e -> updateModeWidgets());
        updateModeWidgets();
    }

    private void updateModeWidgets() {
        boolean cpu = vsComputer.isSelected();
        difficulty.setEnabled(cpu);
        name2.setEnabled(!cpu);
        if (cpu) {
            if (!COMPUTER_NAME.equals(name2.getText())) {
                rememberedFriendName = name2.getText();
            }
            name2.setText(COMPUTER_NAME);
        } else if (COMPUTER_NAME.equals(name2.getText())) {
            name2.setText(rememberedFriendName);
        }
    }

    private JPanel commanderPanel(String title, JTextField name, JComboBox<Flag> flag) {
        JPanel p = titled(title, new JPanel(new GridBagLayout()));
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4, 4, 4, 4);
        gc.anchor = GridBagConstraints.WEST;
        gc.gridx = 0; gc.gridy = 0;
        p.add(new JLabel("Name:"), gc);
        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL; gc.weightx = 1;
        p.add(name, gc);
        gc.gridx = 0; gc.gridy = 1; gc.fill = GridBagConstraints.NONE; gc.weightx = 0;
        p.add(new JLabel("Flag:"), gc);
        gc.gridx = 1; gc.fill = GridBagConstraints.HORIZONTAL;
        flag.setMaximumRowCount(10);
        p.add(flag, gc);
        return p;
    }

    private static <T extends JComponent> T titled(String title, T c) {
        TitledBorder border = BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(new Color(90, 120, 150)), title);
        border.setTitleColor(Theme.ACCENT);
        c.setBorder(border);
        return c;
    }

    // ------------------------------------------------------------ accessors for the controller

    public JButton getStartButton() { return startButton; }
    public GameMode getMode() { return vsComputer.isSelected() ? GameMode.VS_COMPUTER : GameMode.VS_FRIEND; }
    public Difficulty getDifficulty() { return (Difficulty) difficulty.getSelectedItem(); }
    public String getName1() { return name1.getText(); }
    public String getName2() { return name2.getText(); }
    public Flag getFlag1() { return (Flag) flag1.getSelectedItem(); }
    public Flag getFlag2() { return (Flag) flag2.getSelectedItem(); }
    public boolean isExtraShot() { return extraShot.isSelected(); }
    public boolean isMovingFleets() { return movingFleets.isSelected(); }
    public boolean isShipsMayTouch() { return shipsMayTouch.isSelected(); }

    public void setName1(String n) { name1.setText(n); }
    public void setFlag1(Flag f) { flag1.setSelectedItem(f); }

    /** A painted title banner, just to practise gradients and text effects. */
    private static class TitleBanner extends JComponent {
        TitleBanner() {
            setPreferredSize(new Dimension(800, 110));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setPaint(new GradientPaint(0, 0, Theme.SKY_WATER, 0, getHeight(), Theme.NAVY));
            g.fillRoundRect(0, 0, getWidth(), getHeight() - 10, 24, 24);
            g.setFont(Theme.TITLE_FONT);
            String title = "NAVAL FLEET BATTLE";
            int w = g.getFontMetrics().stringWidth(title);
            g.setColor(new Color(0, 0, 0, 120));
            g.drawString(title, (getWidth() - w) / 2 + 3, 58);
            g.setColor(Color.WHITE);
            g.drawString(title, (getWidth() - w) / 2, 55);
            g.setFont(Theme.BODY_FONT);
            String sub = "Fire blind. Find the fleet. Sink it before they sink yours.";
            g.setColor(Theme.TEXT_LIGHT);
            g.drawString(sub, (getWidth() - g.getFontMetrics().stringWidth(sub)) / 2, 84);
            g.dispose();
        }
    }
}
