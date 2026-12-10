package com.navalbattle.view;

import com.navalbattle.model.Board;
import com.navalbattle.model.Coordinate;
import com.navalbattle.model.Orientation;
import com.navalbattle.model.Player;
import com.navalbattle.model.Ship;
import com.navalbattle.model.ShipType;
import com.navalbattle.model.ShotOutcome;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * A custom-painted 10x10 ocean.
 * <p>
 * This is pure VIEW: it reads the {@link Board} to draw it, and reports mouse clicks
 * to whoever listens (the controller). It never changes the board itself.
 * <p>
 * LEARNING NOTES:
 * <ul>
 *   <li>Override {@code paintComponent}, never {@code paint}, for custom drawing.</li>
 *   <li>{@link javax.swing.Timer} fires on the Event Dispatch Thread: safe for Swing animation.</li>
 *   <li>{@code Graphics2D.create()} gives a copy you can change (transform, alpha) and dispose.</li>
 * </ul>
 */
public class BoardView extends JComponent {

    /** Callback interface for the controller. */
    public interface CellListener {
        void cellClicked(Coordinate cell, boolean secondaryButton);
        default void cellHovered(Coordinate cell) { }
    }

    private static final int MARGIN = 26;
    private static final long SINK_ANIMATION_MS = 2200;
    private static final long IMPACT_ANIMATION_MS = 650;

    private Board board;
    private Player.Camo camo = Player.Camo.WOODLAND_GREEN;
    private boolean showAllShips;
    private boolean interactive;
    private String overlayMessage;

    private Coordinate hover;
    private ShipType previewType;
    private Orientation previewOrientation;
    private boolean previewValid;

    private final Map<Ship, Long> sinkStart = new IdentityHashMap<>();
    private Coordinate lastImpact;
    private boolean lastImpactWasHit;
    private long lastImpactTime;

    private CellListener listener;
    private final long startTime = System.currentTimeMillis();
    private final Timer animationTimer = new Timer(40, e -> repaint());

    public BoardView() {
        setPreferredSize(new Dimension(420, 420));
        setMinimumSize(new Dimension(260, 260));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                Coordinate c = toCell(e.getX(), e.getY());
                if (!java.util.Objects.equals(c, hover)) {
                    hover = c;
                    if (listener != null && c != null) {
                        listener.cellHovered(c);
                    }
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = null;
            }

            @Override
            public void mousePressed(MouseEvent e) {
                Coordinate c = toCell(e.getX(), e.getY());
                if (interactive && listener != null && (c != null || SwingUtilities.isRightMouseButton(e))) {
                    listener.cellClicked(c != null ? c : hover, SwingUtilities.isRightMouseButton(e));
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    // ----------------------------------------------------------- lifecycle: only animate while visible

    @Override
    public void addNotify() {
        super.addNotify();
        animationTimer.start();
    }

    @Override
    public void removeNotify() {
        animationTimer.stop();
        super.removeNotify();
    }

    // ----------------------------------------------------------- configuration

    public void setBoard(Board board, Player.Camo camo, boolean showAllShips) {
        this.board = board;
        this.camo = camo;
        this.showAllShips = showAllShips;
        sinkStart.clear();
        // ships already sunk (e.g. when switching perspective) are drawn fully sunk
        if (board != null) {
            board.getFleet().stream().filter(Ship::isSunk).forEach(s -> sinkStart.put(s, 0L));
        }
        lastImpact = null;
        repaint();
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        setCursor(java.awt.Cursor.getPredefinedCursor(
                interactive ? java.awt.Cursor.CROSSHAIR_CURSOR : java.awt.Cursor.DEFAULT_CURSOR));
    }

    public void setCellListener(CellListener listener) { this.listener = listener; }
    public void setOverlayMessage(String message) { this.overlayMessage = message; repaint(); }
    public Coordinate getHover() { return hover; }

    public void setPlacementPreview(ShipType type, Orientation orientation, boolean valid) {
        this.previewType = type;
        this.previewOrientation = orientation;
        this.previewValid = valid;
    }

    /** Starts the impact / sinking animations for a shot that landed on this board. */
    public void animateShot(ShotOutcome outcome) {
        lastImpact = outcome.target();
        lastImpactWasHit = outcome.isHit();
        lastImpactTime = System.currentTimeMillis();
        if (outcome.ship() != null && outcome.ship().isSunk()) {
            sinkStart.putIfAbsent(outcome.ship(), System.currentTimeMillis());
        }
    }

    // ----------------------------------------------------------- geometry

    private double cellSize() {
        return Math.min(getWidth() - MARGIN - 4, getHeight() - MARGIN - 4) / (double) Board.SIZE;
    }

    private Coordinate toCell(int x, int y) {
        double cell = cellSize();
        int col = (int) Math.floor((x - MARGIN) / cell);
        int row = (int) Math.floor((y - MARGIN) / cell);
        Coordinate c = new Coordinate(row, col);
        return Board.inBounds(c) ? c : null;
    }

    private Rectangle2D cellRect(Coordinate c, double cell) {
        return new Rectangle2D.Double(MARGIN + c.col() * cell, MARGIN + c.row() * cell, cell, cell);
    }

    // ----------------------------------------------------------- painting

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        double cell = cellSize();
        double size = cell * Board.SIZE;
        double t = (System.currentTimeMillis() - startTime) / 1000.0;

        paintWater(g, cell, size, t);
        paintLabels(g, cell);
        if (board != null) {
            paintShips(g, cell, t);
            paintShots(g, cell, t);
        }
        paintImpact(g, cell);
        paintHoverAndPreview(g, cell);
        paintOverlay(g, size);
        g.dispose();
    }

    private void paintWater(Graphics2D g, double cell, double size, double t) {
        g.setPaint(new GradientPaint(MARGIN, MARGIN, Theme.SKY_WATER,
                MARGIN, (float) (MARGIN + size), Theme.WATER_DEEP));
        g.fill(new Rectangle2D.Double(MARGIN, MARGIN, size, size));

        // gentle animated waves: sine curves drifting sideways
        Graphics2D wg = (Graphics2D) g.create();
        wg.clip(new Rectangle2D.Double(MARGIN, MARGIN, size, size));
        wg.setColor(Theme.WAVE);
        wg.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (double y = MARGIN + cell * 0.35; y < MARGIN + size; y += cell * 0.7) {
            Path2D wave = new Path2D.Double();
            double phase = t * 1.5 + y * 0.05;
            for (double x = MARGIN; x <= MARGIN + size; x += 4) {
                double yy = y + Math.sin(x / (cell * 0.45) + phase) * cell * 0.06;
                if (x == MARGIN) wave.moveTo(x, yy); else wave.lineTo(x, yy);
            }
            wg.draw(wave);
        }
        wg.dispose();

        g.setColor(Theme.GRID);
        g.setStroke(new BasicStroke(1f));
        for (int i = 0; i <= Board.SIZE; i++) {
            double p = MARGIN + i * cell;
            g.draw(new Line2D.Double(MARGIN, p, MARGIN + size, p));
            g.draw(new Line2D.Double(p, MARGIN, p, MARGIN + size));
        }
    }

    private void paintLabels(Graphics2D g, double cell) {
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 12));
        g.setColor(Theme.TEXT_LIGHT);
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < Board.SIZE; i++) {
            String col = String.valueOf(i + 1);
            String row = String.valueOf((char) ('A' + i));
            g.drawString(col, (float) (MARGIN + i * cell + (cell - fm.stringWidth(col)) / 2), MARGIN - 8);
            g.drawString(row, (float) ((MARGIN - fm.stringWidth(row)) / 2.0),
                    (float) (MARGIN + i * cell + (cell + fm.getAscent()) / 2 - 2));
        }
    }

    private void paintShips(Graphics2D g, double cell, double t) {
        long now = System.currentTimeMillis();
        for (Ship ship : board.getFleet()) {
            if (!showAllShips && !ship.isSunk()) {
                continue; // fog of war: enemy ships stay hidden until sunk
            }
            double sinkProgress = 0;
            if (ship.isSunk()) {
                long start = sinkStart.getOrDefault(ship, 0L);
                sinkProgress = start == 0 ? 1 : Math.min(1, (now - start) / (double) SINK_ANIMATION_MS);
            }
            paintHull(g, ship, cell, sinkProgress);
        }
    }

    private void paintHull(Graphics2D g, Ship ship, double cell, double sinkProgress) {
        Coordinate bow = ship.getBow();
        Coordinate stern = ship.getCells().get(ship.getCells().size() - 1);
        Rectangle2D a = cellRect(bow, cell);
        Rectangle2D b = cellRect(stern, cell);
        double inset = cell * 0.12;
        double x = a.getX() + inset;
        double y = a.getY() + inset;
        double w = b.getMaxX() - a.getX() - 2 * inset;
        double h = b.getMaxY() - a.getY() - 2 * inset;
        boolean horizontal = ship.getOrientation() == Orientation.HORIZONTAL;

        Graphics2D g2 = (Graphics2D) g.create();
        // sinking: the hull fades, drifts down and tilts a little
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - 0.55 * sinkProgress)));
        g2.translate(0, sinkProgress * cell * 0.12);
        g2.rotate(Math.toRadians(4 * sinkProgress), x + w / 2, y + h / 2);

        Path2D hull = hullShape(x, y, w, h, horizontal);
        g2.setPaint(Theme.camo(camo));
        g2.fill(hull);

        // deck details: bridge + gun turrets
        Color[] palette = Theme.camoPalette(camo);
        g2.setColor(palette[palette.length - 1].darker());
        double bridgeLen = cell * 0.7;
        if (horizontal) {
            g2.fill(new RoundRectangle2D.Double(x + w * 0.55, y + h * 0.28, bridgeLen, h * 0.44, 4, 4));
        } else {
            g2.fill(new RoundRectangle2D.Double(x + w * 0.28, y + h * 0.55, w * 0.44, bridgeLen, 4, 4));
        }
        g2.setColor(new Color(30, 30, 30, 170));
        for (int i = 1; i < ship.getCells().size() - 1; i += 2) {
            Rectangle2D r = cellRect(ship.getCells().get(i), cell);
            double d = cell * 0.22;
            g2.fill(new Ellipse2D.Double(r.getCenterX() - d / 2, r.getCenterY() - d / 2, d, d));
        }

        g2.setColor(new Color(20, 20, 20, 200));
        g2.setStroke(new BasicStroke(1.6f));
        g2.draw(hull);

        if (sinkProgress > 0) { // charred
            g2.setColor(new Color(10, 10, 10, (int) (140 * sinkProgress)));
            g2.fill(hull);
        }
        g2.dispose();
    }

    /** Hull with a pointed bow and a rounded stern. */
    private static Path2D hullShape(double x, double y, double w, double h, boolean horizontal) {
        Path2D p = new Path2D.Double();
        if (horizontal) {
            double tip = h * 0.9;
            p.moveTo(x, y + h / 2);
            p.lineTo(x + tip, y);
            p.lineTo(x + w - h / 2, y);
            p.quadTo(x + w, y, x + w, y + h / 2);
            p.quadTo(x + w, y + h, x + w - h / 2, y + h);
            p.lineTo(x + tip, y + h);
        } else {
            double tip = w * 0.9;
            p.moveTo(x + w / 2, y);
            p.lineTo(x + w, y + tip);
            p.lineTo(x + w, y + h - w / 2);
            p.quadTo(x + w, y + h, x + w / 2, y + h);
            p.quadTo(x, y + h, x, y + h - w / 2);
            p.lineTo(x, y + tip);
        }
        p.closePath();
        return p;
    }

    private void paintShots(Graphics2D g, double cell, double t) {
        for (int r = 0; r < Board.SIZE; r++) {
            for (int c = 0; c < Board.SIZE; c++) {
                Coordinate co = new Coordinate(r, c);
                if (!board.isTargeted(co)) {
                    continue;
                }
                Rectangle2D rect = cellRect(co, cell);
                Ship ship = board.shipAt(co);
                int seed = r * 17 + c * 7;
                if (ship == null) {
                    paintMiss(g, rect);
                } else {
                    // a burning hit; sunk ships get smoke too
                    if (!showAllShips && !ship.isSunk()) {
                        g.setColor(new Color(60, 40, 30, 180)); // debris on the water
                        g.fill(new Ellipse2D.Double(rect.getCenterX() - cell * 0.3, rect.getCenterY() - cell * 0.12,
                                cell * 0.6, cell * 0.3));
                    }
                    if (ship.isSunk()) {
                        Theme.paintSmoke(g, rect.getCenterX(), rect.getCenterY(), cell, t, seed);
                    }
                    Theme.paintFlame(g, rect.getCenterX(), rect.getCenterY(), cell, t, seed, 1f);
                }
            }
        }
    }

    private void paintMiss(Graphics2D g, Rectangle2D rect) {
        double cx = rect.getCenterX();
        double cy = rect.getCenterY();
        double d = rect.getWidth() * 0.5;
        g.setColor(new Color(255, 255, 255, 200));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
        double s = rect.getWidth() * 0.16;
        g.setColor(new Color(30, 80, 140));
        g.fill(new Ellipse2D.Double(cx - s / 2, cy - s / 2, s, s));
    }

    /** Expanding ring right after a shot: orange blast for hits, white splash for misses. */
    private void paintImpact(Graphics2D g, double cell) {
        if (lastImpact == null) {
            return;
        }
        double p = (System.currentTimeMillis() - lastImpactTime) / (double) IMPACT_ANIMATION_MS;
        if (p >= 1) {
            return;
        }
        Rectangle2D r = cellRect(lastImpact, cell);
        double radius = cell * (0.3 + p * 1.1);
        Color base = lastImpactWasHit ? new Color(255, 140, 0) : Color.WHITE;
        g.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), (int) (220 * (1 - p))));
        g.setStroke(new BasicStroke((float) (cell * 0.12 * (1 - p) + 1)));
        g.draw(new Ellipse2D.Double(r.getCenterX() - radius, r.getCenterY() - radius, radius * 2, radius * 2));
    }

    private void paintHoverAndPreview(Graphics2D g, double cell) {
        if (hover == null || !interactive) {
            return;
        }
        if (previewType != null) {
            Ship ghost = new Ship(previewType, hover, previewOrientation);
            g.setColor(previewValid ? new Color(60, 220, 90, 120) : new Color(230, 50, 40, 120));
            for (Coordinate c : ghost.getCells()) {
                if (Board.inBounds(c)) {
                    g.fill(cellRect(c, cell));
                }
            }
            return;
        }
        if (board != null && board.isTargeted(hover)) {
            return;
        }
        // targeting reticle
        Rectangle2D r = cellRect(hover, cell);
        double cx = r.getCenterX();
        double cy = r.getCenterY();
        g.setColor(new Color(200, 0, 0, 200));
        g.setStroke(new BasicStroke(2f));
        double d = cell * 0.7;
        g.draw(new Ellipse2D.Double(cx - d / 2, cy - d / 2, d, d));
        g.draw(new Line2D.Double(cx - cell * 0.45, cy, cx + cell * 0.45, cy));
        g.draw(new Line2D.Double(cx, cy - cell * 0.45, cx, cy + cell * 0.45));
    }

    private void paintOverlay(Graphics2D g, double size) {
        if (overlayMessage == null) {
            return;
        }
        g.setColor(new Color(10, 20, 35, 150));
        g.fill(new Rectangle2D.Double(MARGIN, MARGIN, size, size));
        g.setFont(Theme.HEADER_FONT);
        g.setColor(Theme.TEXT_LIGHT);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(overlayMessage, (float) (MARGIN + (size - fm.stringWidth(overlayMessage)) / 2),
                (float) (MARGIN + size / 2));
    }
}
