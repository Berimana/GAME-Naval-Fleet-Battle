package com.navalbattle.view;

import com.navalbattle.model.Flag;

import javax.swing.Icon;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Draws a {@link Flag} with plain Java2D, no image files needed.
 * <p>
 * LEARNING NOTE: implementing the {@link Icon} interface means this object can be used
 * anywhere Swing accepts an icon: JLabel, JButton, JComboBox renderers, JOptionPane...
 */
public class FlagIcon implements Icon {

    private final Flag flag;
    private final int width;
    private final int height;

    public FlagIcon(Flag flag, int width) {
        this.flag = flag;
        this.width = width;
        this.height = Math.round(width * 2f / 3f);
    }

    @Override public int getIconWidth() { return width; }
    @Override public int getIconHeight() { return height; }

    @Override
    public void paintIcon(Component c, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(x, y);
        int[] rgb = flag.colors();
        Color[] col = new Color[rgb.length];
        for (int i = 0; i < rgb.length; i++) {
            col[i] = new Color(rgb[i]);
        }
        int w = width;
        int h = height;
        switch (flag.layout()) {
            case VERTICAL_STRIPES -> {
                for (int i = 0; i < col.length; i++) {
                    g.setColor(col[i]);
                    g.fillRect(i * w / col.length, 0, w / col.length + 1, h);
                }
            }
            case HORIZONTAL_STRIPES -> {
                for (int i = 0; i < col.length; i++) {
                    g.setColor(col[i]);
                    g.fillRect(0, i * h / col.length, w, h / col.length + 1);
                }
            }
            case DISC -> {
                g.setColor(col[0]);
                g.fillRect(0, 0, w, h);
                g.setColor(col[1]);
                int d = h * 3 / 5;
                // Bangladesh's disc is slightly towards the hoist, Japan's is centred
                int cx = flag == Flag.BANGLADESH ? w * 9 / 20 : w / 2;
                g.fillOval(cx - d / 2, h / 2 - d / 2, d, d);
            }
            case NORDIC_CROSS -> {
                g.setColor(col[0]);
                g.fillRect(0, 0, w, h);
                g.setColor(col[1]);
                int t = Math.max(2, h / 5);
                g.fillRect(w * 5 / 16 - t / 2, 0, t, h);
                g.fillRect(0, h / 2 - t / 2, w, t);
            }
            case CENTERED_CROSS -> {
                g.setColor(col[0]);
                g.fillRect(0, 0, w, h);
                g.setColor(col[1]);
                int arm = h * 3 / 5;
                int t = Math.max(2, arm / 3);
                g.fillRect(w / 2 - t / 2, h / 2 - arm / 2, t, arm);
                g.fillRect(w / 2 - arm / 2, h / 2 - t / 2, arm, t);
            }
        }
        g.setColor(new Color(0, 0, 0, 120));
        g.setStroke(new BasicStroke(1f));
        g.drawRect(0, 0, w - 1, h - 1);
        g.dispose();
    }
}
