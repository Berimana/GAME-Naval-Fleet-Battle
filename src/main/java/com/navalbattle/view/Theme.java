package com.navalbattle.view;

import com.navalbattle.model.Player;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * Central place for colours, fonts and procedurally generated textures.
 * <p>
 * LEARNING NOTES:
 * <ul>
 *   <li>{@link BufferedImage} = an image in memory you can draw into.</li>
 *   <li>{@link TexturePaint} = repeats that image as a "paint", like a fabric pattern.</li>
 *   <li>{@link RadialGradientPaint} = colour fading out from a centre (perfect for fire).</li>
 *   <li>{@link EnumMap} = the fastest Map when the keys are enum constants.</li>
 * </ul>
 */
public final class Theme {

    public static final Color SKY_WATER = new Color(135, 206, 235);
    public static final Color WATER_DEEP = new Color(100, 180, 225);
    public static final Color WAVE = new Color(255, 255, 255, 90);
    public static final Color GRID = new Color(255, 255, 255, 120);
    public static final Color NAVY = new Color(20, 40, 70);
    public static final Color PANEL_BG = new Color(28, 46, 66);
    public static final Color TEXT_LIGHT = new Color(235, 242, 250);
    public static final Color ACCENT = new Color(255, 170, 40);
    public static final Color OK_GREEN = new Color(60, 200, 90);
    public static final Color BAD_RED = new Color(230, 60, 50);

    public static final Font TITLE_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 36);
    public static final Font HEADER_FONT = new Font(Font.SANS_SERIF, Font.BOLD, 18);
    public static final Font BODY_FONT = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    public static final Font MONO_FONT = new Font(Font.MONOSPACED, Font.PLAIN, 13);

    private static final Map<Player.Camo, TexturePaint> CAMO_CACHE = new EnumMap<>(Player.Camo.class);

    private Theme() { }

    /** Military camouflage palettes. Index 0 is the base colour. */
    public static Color[] camoPalette(Player.Camo camo) {
        return switch (camo) {
            case WOODLAND_GREEN -> new Color[]{
                    new Color(85, 107, 47), new Color(107, 142, 35), new Color(60, 72, 30),
                    new Color(40, 45, 25), new Color(128, 128, 64)};
            case DESERT_BROWN_GRAY -> new Color[]{
                    new Color(139, 115, 85), new Color(110, 110, 110), new Color(96, 76, 56),
                    new Color(160, 150, 135), new Color(70, 62, 55)};
        };
    }

    /** Builds (once) and returns a tiling camouflage texture. */
    public static TexturePaint camo(Player.Camo camo) {
        return CAMO_CACHE.computeIfAbsent(camo, Theme::buildCamo);
    }

    private static TexturePaint buildCamo(Player.Camo camo) {
        int size = 64;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color[] palette = camoPalette(camo);
        g.setColor(palette[0]);
        g.fillRect(0, 0, size, size);
        Random rnd = new Random(camo.ordinal() * 31L + 7);
        for (int i = 0; i < 26; i++) {
            g.setColor(palette[1 + rnd.nextInt(palette.length - 1)]);
            double w = 8 + rnd.nextInt(18);
            double h = 5 + rnd.nextInt(12);
            double x = rnd.nextInt(size);
            double y = rnd.nextInt(size);
            // draw each blob 9 times, shifted by one tile, so the texture repeats seamlessly
            Path2D shape = blob(x, y, w, h);
            for (int dx = -size; dx <= size; dx += size) {
                for (int dy = -size; dy <= size; dy += size) {
                    g.fill(java.awt.geom.AffineTransform.getTranslateInstance(dx, dy).createTransformedShape(shape));
                }
            }
        }
        g.dispose();
        return new TexturePaint(img, new Rectangle2D.Double(0, 0, size, size));
    }

    /** An irregular organic shape made of a few overlapping ellipses. */
    private static Path2D blob(double x, double y, double w, double h) {
        Path2D p = new Path2D.Double();
        p.append(new Ellipse2D.Double(x, y, w, h), false);
        p.append(new Ellipse2D.Double(x + w * 0.4, y - h * 0.3, w * 0.7, h * 0.8), false);
        p.append(new Ellipse2D.Double(x - w * 0.2, y + h * 0.4, w * 0.6, h * 0.7), false);
        return p;
    }

    /**
     * Paints an animated flame centred in a cell.
     * @param t    time in seconds (drives the flicker)
     * @param seed different per cell so flames don't flicker in sync
     */
    public static void paintFlame(Graphics2D g, double cx, double cy, double cell, double t, int seed, float alpha) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        double flicker = 1 + 0.12 * Math.sin(t * 11 + seed) + 0.06 * Math.sin(t * 23 + seed * 3);
        double sway = Math.sin(t * 7 + seed) * cell * 0.05;
        double h = cell * 0.72 * flicker;
        double w = cell * 0.42;
        double baseY = cy + cell * 0.30;

        // outer flame: red -> orange
        g2.setPaint(new RadialGradientPaint(new Point2D.Double(cx, baseY - h * 0.25), (float) (h * 0.7),
                new float[]{0f, 0.45f, 1f},
                new Color[]{new Color(255, 230, 80), new Color(255, 120, 20), new Color(200, 20, 0, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g2.fill(flameShape(cx, baseY, w, h, sway));

        // inner core: white -> yellow
        g2.setPaint(new RadialGradientPaint(new Point2D.Double(cx, baseY - h * 0.15), (float) (h * 0.35),
                new float[]{0f, 1f},
                new Color[]{new Color(255, 255, 220), new Color(255, 200, 40, 0)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g2.fill(flameShape(cx, baseY, w * 0.5, h * 0.55, sway * 0.5));
        g2.dispose();
    }

    /** A teardrop drawn with cubic Bezier curves (Path2D). */
    private static Path2D flameShape(double cx, double baseY, double w, double h, double sway) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, baseY);
        p.curveTo(cx - w, baseY, cx - w * 0.6, baseY - h * 0.55, cx + sway, baseY - h);
        p.curveTo(cx + w * 0.6, baseY - h * 0.55, cx + w, baseY, cx, baseY);
        p.closePath();
        return p;
    }

    /** Soft grey smoke puff rising above burning wrecks. */
    public static void paintSmoke(Graphics2D g, double cx, double cy, double cell, double t, int seed) {
        Graphics2D g2 = (Graphics2D) g.create();
        for (int i = 0; i < 3; i++) {
            double phase = ((t * 0.6 + i / 3.0 + seed * 0.13) % 1.0);
            double r = cell * (0.15 + phase * 0.35);
            double y = cy - cell * 0.2 - phase * cell * 0.9;
            double x = cx + Math.sin(t * 2 + i + seed) * cell * 0.15;
            int a = (int) (110 * (1 - phase));
            g2.setColor(new Color(70, 70, 70, Math.max(a, 0)));
            g2.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        g2.dispose();
    }

    /** Applies the dark naval look to standard Swing components (via UIManager). */
    public static void installLookAndFeelDefaults() {
        javax.swing.UIManager.put("Panel.background", PANEL_BG);
        javax.swing.UIManager.put("Label.foreground", TEXT_LIGHT);
        javax.swing.UIManager.put("CheckBox.background", PANEL_BG);
        javax.swing.UIManager.put("CheckBox.foreground", TEXT_LIGHT);
        javax.swing.UIManager.put("RadioButton.background", PANEL_BG);
        javax.swing.UIManager.put("RadioButton.foreground", TEXT_LIGHT);
        javax.swing.UIManager.put("TitledBorder.titleColor", ACCENT);
    }
}
