package com.navalbattle;

import com.navalbattle.controller.GameController;
import com.navalbattle.service.ScoreRepository;
import com.navalbattle.service.SettingsStore;
import com.navalbattle.service.SoundEngine;
import com.navalbattle.view.MainFrame;
import com.navalbattle.view.Theme;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.util.Random;

/**
 * Entry point. Builds the three MVC layers and connects them.
 * <p>
 * LEARNING NOTE: every Swing object must be created and touched on the
 * Event Dispatch Thread (EDT). {@link SwingUtilities#invokeLater} puts our code there.
 */
public final class Main {

    private Main() { }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            useNimbusLookAndFeel();
            Theme.installLookAndFeelDefaults();
            MainFrame frame = new MainFrame();
            GameController controller = new GameController(
                    frame, new SoundEngine(), new ScoreRepository(), new SettingsStore(), new Random());
            controller.start();
        });
    }

    /** Nimbus is a modern-looking Look & Feel bundled with every JDK. */
    private static void useNimbusLookAndFeel() {
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    // Nimbus colour keys: a darker navy theme
                    UIManager.put("control", Theme.PANEL_BG);
                    UIManager.put("nimbusBase", new java.awt.Color(40, 70, 100));
                    UIManager.put("nimbusBlueGrey", new java.awt.Color(70, 95, 120));
                    UIManager.put("text", Theme.TEXT_LIGHT);
                    UIManager.put("nimbusLightBackground", new java.awt.Color(40, 60, 82));
                    UIManager.put("nimbusFocus", Theme.ACCENT);
                    UIManager.put("nimbusSelectionBackground", new java.awt.Color(255, 150, 40));
                    UIManager.put("info", new java.awt.Color(40, 60, 82));
                    return;
                }
            }
        } catch (Exception e) {
            // fall back to the default look and feel - the game still works
        }
    }
}
