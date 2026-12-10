package com.navalbattle.view;

import com.navalbattle.model.Flag;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JLabel;
import javax.swing.JList;
import java.awt.Color;
import java.awt.Component;
import java.util.function.Supplier;

/**
 * Shows flags with their icon in a JComboBox, and greys out the flag the other
 * commander already took.
 * <p>
 * LEARNING NOTE: Swing lists/combos don't create one component per row. A single renderer
 * component is configured and "stamped" for each row - that is why we reconfigure everything
 * (text, icon, colour) on every call.
 */
public class FlagListRenderer extends DefaultListCellRenderer {

    private final Supplier<Flag> takenFlag;

    /** @param takenFlag tells us, at paint time, which flag the other player selected. */
    public FlagListRenderer(Supplier<Flag> takenFlag) {
        this.takenFlag = takenFlag;
    }

    @Override
    public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                  boolean isSelected, boolean cellHasFocus) {
        JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
        if (value instanceof Flag flag) { // LEARNING NOTE: pattern matching for instanceof (Java 16+)
            label.setIcon(new FlagIcon(flag, 30));
            label.setIconTextGap(10);
            boolean taken = flag == takenFlag.get();
            label.setText(taken ? flag.countryName() + "  (taken)" : flag.countryName());
            if (taken) {
                label.setForeground(Color.GRAY);
            }
        }
        return label;
    }
}
