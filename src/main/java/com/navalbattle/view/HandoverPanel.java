package com.navalbattle.view;

import com.navalbattle.model.Player;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * "Pass the computer to your friend" screen, so nobody sees the other fleet
 * in a same-screen (hot-seat) game.
 */
public class HandoverPanel extends JPanel {

    private final JLabel flagLabel = new JLabel("", SwingConstants.CENTER);
    private final JLabel title = new JLabel("", SwingConstants.CENTER);
    private final JLabel subtitle = new JLabel("", SwingConstants.CENTER);
    private final JButton readyButton = new JButton("I'm ready");

    public HandoverPanel() {
        super(new GridBagLayout());
        setBackground(Theme.NAVY);
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.insets = new Insets(10, 10, 10, 10);
        title.setFont(Theme.TITLE_FONT);
        title.setForeground(Color.WHITE);
        subtitle.setFont(Theme.BODY_FONT);
        subtitle.setForeground(Theme.TEXT_LIGHT);
        readyButton.setFont(Theme.HEADER_FONT);
        readyButton.setBorder(BorderFactory.createEmptyBorder(10, 30, 10, 30));
        gc.gridy = 0; add(flagLabel, gc);
        gc.gridy = 1; add(title, gc);
        gc.gridy = 2; add(subtitle, gc);
        gc.gridy = 3; add(readyButton, gc);
    }

    public void prepare(Player next, String reason) {
        flagLabel.setIcon(new FlagIcon(next.getFlag(), 150));
        title.setText("Pass the controls to " + next.getName());
        subtitle.setText("<html><center>" + reason + "<br>"
                + "The other commander should look away now!</center></html>");
    }

    public JButton getReadyButton() { return readyButton; }
}
