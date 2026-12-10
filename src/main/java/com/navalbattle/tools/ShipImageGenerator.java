package com.navalbattle.tools;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * A stand-alone tool (it has its own {@code main}) that draws top-view warship pictures
 * and saves them as PNG files in {@code src/main/resources/images/ships}.
 * <p>
 * Run it once: {@code java -cp out com.navalbattle.tools.ShipImageGenerator}
 * <p>
 * The game does not care where its PNGs come from: you can replace these files with real
 * top-view photos (see README). The conventions every ship image must follow:
 * <ul>
 *   <li>horizontal, <b>bow pointing RIGHT</b>;</li>
 *   <li>transparent background (PNG with alpha channel);</li>
 *   <li>trimmed tight around the hull (the game scales the width to fit the cells).</li>
 * </ul>
 * LEARNING NOTES:
 * <ul>
 *   <li>{@link BufferedImage#TYPE_INT_ARGB} has an alpha channel: pixels we never paint stay transparent.</li>
 *   <li>{@link ImageIO#write} turns a BufferedImage into a PNG/JPG file in one line.</li>
 *   <li>{@link #addGrain} edits pixels directly with {@code getRGB}/{@code setRGB} and bit shifts.</li>
 * </ul>
 * The pictures are drawn in shades of gray on purpose: the game recolours them with each
 * team's camouflage at load time (see {@code ShipSprites}).
 */
public final class ShipImageGenerator {

    private ShipImageGenerator() { }

    public static void main(String[] args) throws IOException {
        Path dir = Path.of(args.length > 0 ? args[0] : "src/main/resources/images/ships");
        Files.createDirectories(dir);
        save(carrier(), dir.resolve("aircraft_carrier.png"));
        save(battleship(), dir.resolve("battleship.png"));
        save(cruiser(), dir.resolve("cruiser.png"));
        System.out.println("Ship images written to " + dir.toAbsolutePath());
    }

    private static void save(BufferedImage img, Path file) throws IOException {
        addGrain(img, new Random(file.getFileName().toString().hashCode()));
        ImageIO.write(img, "png", file.toFile());
    }

    // ================================================================ common helpers

    private static Graphics2D start(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    private static Color gray(int v) {
        return new Color(v, v, v);
    }

    /** Hull outline: flat stern on the left, pointed bow on the right. */
    private static Path2D hull(double w, double h, double margin, double bowStart) {
        double top = margin;
        double bottom = h - margin;
        double mid = h / 2;
        Path2D p = new Path2D.Double();
        p.moveTo(margin + 6, top + h * 0.06);
        p.lineTo(w * bowStart, top);
        p.curveTo(w * 0.93, top, w - margin - 4, mid - h * 0.12, w - margin, mid);
        p.curveTo(w - margin - 4, mid + h * 0.12, w * 0.93, bottom, w * bowStart, bottom);
        p.lineTo(margin + 6, bottom - h * 0.06);
        p.quadTo(margin, mid, margin + 6, top + h * 0.06);
        p.closePath();
        return p;
    }

    /** Fills a shape with a gradient across its width: darker sides, lighter middle = a rounded look. */
    private static void shaded(Graphics2D g, java.awt.Shape s, int edge, int centre) {
        Rectangle2D b = s.getBounds2D();
        g.setPaint(new LinearGradientPaint((float) b.getX(), (float) b.getY(), (float) b.getX(), (float) b.getMaxY(),
                new float[]{0f, 0.5f, 1f}, new Color[]{gray(edge), gray(centre), gray(edge)}));
        g.fill(s);
    }

    /** Adds photo-like film grain: a small random change to every visible pixel. */
    private static void addGrain(BufferedImage img, Random rnd) {
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int argb = img.getRGB(x, y);
                int a = argb >>> 24;          // the top 8 bits are alpha
                if (a == 0) continue;
                int v = (argb >> 16) & 0xFF;  // gray image: red = green = blue
                v = Math.max(0, Math.min(255, v + rnd.nextInt(17) - 8));
                img.setRGB(x, y, (a << 24) | (v << 16) | (v << 8) | v);
            }
        }
    }

    // ================================================================ aircraft carrier

    private static BufferedImage carrier() {
        int w = 640, h = 120;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img);

        // hull just visible under the overhanging flight deck
        shaded(g, hull(w, h, 14, 0.80), 70, 110);

        // flight deck: wider than the hull, with an angled landing area sticking out to port (top)
        Path2D deck = new Path2D.Double();
        deck.moveTo(10, 22);
        deck.lineTo(250, 4);          // angled deck edge
        deck.lineTo(400, 4);
        deck.lineTo(430, 18);
        deck.lineTo(600, 26);
        deck.quadTo(628, 60, 600, 94);
        deck.lineTo(380, 108);
        deck.lineTo(120, 112);
        deck.lineTo(14, 104);
        deck.closePath();
        shaded(g, deck, 80, 102);
        g.setColor(gray(45));
        g.setStroke(new BasicStroke(2f));
        g.draw(deck);

        // angled landing strip markings
        g.setColor(gray(225));
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[]{14, 10}, 0));
        g.draw(new Line2D.Double(20, 78, 400, 20));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Line2D.Double(22, 92, 410, 34));
        g.draw(new Line2D.Double(18, 64, 392, 8));
        // arresting wires
        g.setColor(gray(190));
        for (int i = 0; i < 4; i++) {
            double x = 90 + i * 18;
            g.draw(new Line2D.Double(x, 58 - i * 2.6, x + 10, 88 - i * 2.6));
        }

        // bow catapults
        g.setColor(gray(200));
        g.setStroke(new BasicStroke(1.4f));
        g.draw(new Line2D.Double(430, 44, 600, 46));
        g.draw(new Line2D.Double(430, 62, 600, 62));
        g.draw(new Line2D.Double(300, 30, 420, 34));

        // elevators (outlined squares at the deck edge)
        g.setColor(gray(60));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new Rectangle2D.Double(330, 92, 34, 16));
        g.draw(new Rectangle2D.Double(240, 94, 34, 16));
        g.draw(new Rectangle2D.Double(150, 6, 34, 14));

        // island superstructure on the starboard side (bottom)
        RoundRectangle2D island = new RoundRectangle2D.Double(390, 84, 70, 22, 6, 6);
        shaded(g, island, 50, 85);
        g.setColor(gray(150));
        g.fill(new Ellipse2D.Double(418, 89, 12, 12));      // radar dome
        g.setColor(gray(30));
        g.fill(new Rectangle2D.Double(440, 88, 12, 14));      // funnel-like block
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(405, 95, 470, 95));          // mast yard

        // deck number
        g.setColor(gray(230));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 26));
        g.drawString("70", 520, 64);

        // parked aircraft along the edges
        for (int i = 0; i < 7; i++) {
            jet(g, 440 + i * 22, 22, 0);
        }
        for (int i = 0; i < 5; i++) {
            jet(g, 160 + i * 24, 100, Math.PI);
        }
        jet(g, 560, 82, 0.2);
        g.dispose();
        return img;
    }

    /** A tiny jet seen from above, nose pointing along {@code angle}. */
    private static void jet(Graphics2D g, double x, double y, double angle) {
        Graphics2D j = (Graphics2D) g.create();
        j.translate(x, y);
        j.rotate(angle);
        Path2D p = new Path2D.Double();
        p.moveTo(9, 0);
        p.lineTo(2, -2);
        p.lineTo(-1, -8);
        p.lineTo(-4, -8);
        p.lineTo(-3, -2);
        p.lineTo(-8, -1.5);
        p.lineTo(-9, -4);
        p.lineTo(-10, -4);
        p.lineTo(-10, 4);
        p.lineTo(-9, 4);
        p.lineTo(-8, 1.5);
        p.lineTo(-3, 2);
        p.lineTo(-4, 8);
        p.lineTo(-1, 8);
        p.lineTo(2, 2);
        p.closePath();
        j.setColor(gray(175));
        j.fill(p);
        j.setColor(gray(60));
        j.setStroke(new BasicStroke(0.6f));
        j.draw(p);
        j.dispose();
    }

    // ================================================================ battleship

    private static BufferedImage battleship() {
        int w = 512, h = 96;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img);
        Path2D hull = hull(w, h, 10, 0.70);
        shaded(g, hull, 75, 120);

        // teak deck with planks
        Path2D deck = hull(w, h, 16, 0.70);
        shaded(g, deck, 140, 170);
        Graphics2D planks = (Graphics2D) g.create();
        planks.clip(deck);
        planks.setColor(gray(125));
        planks.setStroke(new BasicStroke(0.7f));
        for (int y = 16; y < h - 16; y += 4) {
            planks.draw(new Line2D.Double(0, y, w, y));
        }
        planks.dispose();
        g.setColor(gray(40));
        g.setStroke(new BasicStroke(2f));
        g.draw(hull);

        // main turrets: two forward (bow = right), one aft
        turret(g, 372, h / 2.0, 46, 40, 3, 1);
        turret(g, 318, h / 2.0, 46, 40, 3, 1);
        turret(g, 118, h / 2.0, 46, 40, 3, -1);

        // superstructure
        RoundRectangle2D block = new RoundRectangle2D.Double(168, 28, 120, 40, 10, 10);
        shaded(g, block, 70, 115);
        shaded(g, new RoundRectangle2D.Double(220, 34, 56, 28, 8, 8), 95, 140);  // bridge tower
        shaded(g, new Ellipse2D.Double(186, 36, 30, 24), 50, 80);                 // funnel
        g.setColor(gray(25));
        g.fill(new Ellipse2D.Double(192, 41, 18, 14));                              // funnel opening
        g.setColor(gray(60));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(new Line2D.Double(246, 20, 246, 76));                                // mast yards
        g.draw(new Line2D.Double(240, 48, 300, 48));

        // secondary guns along both sides
        for (int i = 0; i < 4; i++) {
            double x = 172 + i * 30;
            secondary(g, x, 22);
            secondary(g, x, h - 22);
        }
        // anchor chains at the bow
        g.setColor(gray(50));
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, new float[]{2, 2}, 0));
        g.draw(new Line2D.Double(420, 40, 470, 36));
        g.draw(new Line2D.Double(420, 56, 470, 60));
        g.dispose();
        return img;
    }

    /** A gun turret with barrels pointing towards the bow (dir 1) or the stern (dir -1). */
    private static void turret(Graphics2D g, double cx, double cy, double len, double wid, int barrels, int dir) {
        g.setColor(gray(55));
        for (int i = 0; i < barrels; i++) {
            double y = cy - wid * 0.25 + i * (wid * 0.5 / (barrels - 1)) - 1.5;
            double x = dir > 0 ? cx + len * 0.2 : cx - len * 0.2 - len * 0.9;
            g.fill(new RoundRectangle2D.Double(x, y, len * 0.9, 3, 2, 2));
        }
        Path2D body = new Path2D.Double();
        double back = cx - dir * len * 0.45;
        double front = cx + dir * len * 0.3;
        body.moveTo(back, cy - wid / 2);
        body.lineTo(front, cy - wid * 0.38);
        body.quadTo(front + dir * len * 0.12, cy, front, cy + wid * 0.38);
        body.lineTo(back, cy + wid / 2);
        body.closePath();
        shaded(g, body, 70, 125);
        g.setColor(gray(35));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(body);
        g.setColor(gray(150));
        g.fill(new Ellipse2D.Double(cx - dir * len * 0.2 - 4, cy - 4, 8, 8)); // rangefinder hood
    }

    private static void secondary(Graphics2D g, double x, double y) {
        shaded(g, new Ellipse2D.Double(x - 6, y - 6, 12, 12), 70, 130);
        g.setColor(gray(50));
        g.fill(new Rectangle2D.Double(x + 4, y - 1, 10, 2));
    }

    // ================================================================ cruiser

    private static BufferedImage cruiser() {
        int w = 384, h = 76;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = start(img);
        Path2D hull = hull(w, h, 8, 0.72);
        shaded(g, hull, 80, 135);
        g.setColor(gray(40));
        g.setStroke(new BasicStroke(1.8f));
        g.draw(hull);

        // helicopter deck at the stern
        RoundRectangle2D pad = new RoundRectangle2D.Double(16, 16, 62, h - 32, 8, 8);
        shaded(g, pad, 85, 100);
        g.setColor(gray(220));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new Ellipse2D.Double(28, 22, 38, 32));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        g.drawString("H", 41, 45);

        // vertical launch system cells, fore and aft
        vls(g, 84, 26, 4, 3);
        vls(g, 262, 26, 5, 3);

        // superstructure with radar panels
        shaded(g, new RoundRectangle2D.Double(130, 18, 118, 40, 10, 10), 75, 130);
        shaded(g, new RoundRectangle2D.Double(196, 24, 44, 28, 6, 6), 100, 155);
        g.setColor(gray(60));
        g.fill(octagon(222, 24, 9));
        g.fill(octagon(222, 52, 9));
        shaded(g, new Ellipse2D.Double(150, 28, 26, 20), 45, 75);   // funnel
        g.setColor(gray(20));
        g.fill(new Ellipse2D.Double(156, 32, 14, 12));
        g.setColor(gray(55));
        g.setStroke(new BasicStroke(1.1f));
        g.draw(new Line2D.Double(186, 12, 186, 64));

        // forward gun
        turret(g, 318, h / 2.0, 30, 22, 2, 1);
        g.setColor(gray(30));
        g.fill(new RoundRectangle2D.Double(318, h / 2.0 - 1.5, 36, 3, 2, 2));
        g.dispose();
        return img;
    }

    private static void vls(Graphics2D g, double x, double y, int cols, int rows) {
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                shaded(g, new Rectangle2D.Double(x + c * 8, y + r * 8, 7, 7), 80, 105);
            }
        }
    }

    private static Path2D octagon(double cx, double cy, double r) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < 8; i++) {
            double a = Math.PI / 8 + i * Math.PI / 4;
            double x = cx + Math.cos(a) * r;
            double y = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(x, y); else p.lineTo(x, y);
        }
        p.closePath();
        return p;
    }
}
