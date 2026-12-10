package com.navalbattle.view;

import com.navalbattle.model.Board;
import com.navalbattle.model.Coordinate;
import com.navalbattle.model.Orientation;
import com.navalbattle.model.Player;
import com.navalbattle.model.Ship;
import com.navalbattle.model.ShipType;
import com.navalbattle.model.ShotOutcome;
import com.navalbattle.model.ShotRecord;
import com.navalbattle.model.ShotResult;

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
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A custom-painted 10x10 ocean.
 * <p>
 * This is pure VIEW: it reads the {@link Board} to draw it, and reports mouse clicks
 * to whoever listens (the controller). It never changes the board itself.
 * <p>
 * Animation idea: the MODEL moves ships in whole cells ("teleport" from B3 to B4).
 * The VIEW remembers where it last drew each ship and glides it towards the new cell a
 * little every frame. This separation (logical position vs displayed position) is how
 * almost every game animates.
 * <p>
 * LEARNING NOTES:
 * <ul>
 *   <li>Override {@code paintComponent}, never {@code paint}, for custom drawing.</li>
 *   <li>{@link javax.swing.Timer} fires on the Event Dispatch Thread: safe for Swing animation.</li>
 *   <li>Frame-rate independent motion: distance = speed × elapsed time ({@link System#nanoTime()}).</li>
 * </ul>
 */
public class BoardView extends JComponent {

    /** Callback interface for the controller. */
    public interface CellListener {
        /** A mouse button went down on a cell. */
        void cellClicked(Coordinate cell, boolean secondaryButton);
        /** The pointer moved over a cell (also while dragging). */
        default void cellHovered(Coordinate cell) { }
        /** The left button was released (end of a drag). {@code cell} is null outside the grid. */
        default void cellReleased(Coordinate cell) { }
        /** The mouse wheel turned. */
        default void wheelTurned(int notches) { }
    }

    private static final int MARGIN = 26;
    private static final long SINK_ANIMATION_MS = 2200;
    private static final long IMPACT_ANIMATION_MS = 650;
    /** Gliding speed of the ships, in cells per second. */
    private static final double SAIL_SPEED = 1.4;

    private Board board;
    private Player.Camo camo = Player.Camo.WOODLAND_GREEN;
    private boolean showAllShips;
    private boolean interactive;
    private String overlayMessage;

    private Coordinate hover;
    private ShipType previewType;
    private Coordinate previewAnchor;
    private Orientation previewOrientation;
    private int previewDirection = 1;
    private boolean previewValid;

    private final Map<Ship, Long> sinkStart = new IdentityHashMap<>();
    /** Where each ship's bow is DRAWN (row, col as decimals), gliding towards its real cell. */
    private final Map<Ship, Point2D.Double> shownBow = new IdentityHashMap<>();
    private Coordinate lastImpact;
    private boolean lastImpactWasHit;
    private long lastImpactTime;
    private long lastFrameNanos = System.nanoTime();

    private CellListener listener;
    private final long startTime = System.currentTimeMillis();
    private final Timer animationTimer = new Timer(33, e -> repaint());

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
            public void mouseDragged(MouseEvent e) {
                mouseMoved(e); // a drag is a move with a button held down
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

            @Override
            public void mouseReleased(MouseEvent e) {
                if (interactive && listener != null && SwingUtilities.isLeftMouseButton(e)) {
                    listener.cellReleased(toCell(e.getX(), e.getY()));
                }
            }

            // LEARNING NOTE: MouseAdapter also implements MouseWheelListener.
            @Override
            public void mouseWheelMoved(java.awt.event.MouseWheelEvent e) {
                if (interactive && listener != null) {
                    listener.wheelTurned(e.getWheelRotation());
                }
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(mouse);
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
        shownBow.clear(); // new perspective: ships appear directly at their real position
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

    /**
     * Shows the ship in hand as a see-through "ghost" at {@code anchor} (its top/left cell),
     * on green cells if it fits there, red if not. Pass a null type to hide it.
     */
    public void setPlacementPreview(ShipType type, Coordinate anchor, Orientation orientation,
                                    int direction, boolean valid) {
        this.previewType = type;
        this.previewAnchor = anchor;
        this.previewOrientation = orientation;
        this.previewDirection = direction;
        this.previewValid = valid;
        repaint();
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

    /** Pixel centre of a (possibly fractional) grid position. */
    private static Point2D.Double centreOf(double row, double col, double cell) {
        return new Point2D.Double(MARGIN + (col + 0.5) * cell, MARGIN + (row + 0.5) * cell);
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
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - lastFrameNanos) / 1e9);
        lastFrameNanos = now;

        paintWater(g, cell, size, t);
        paintLabels(g, cell);
        if (board != null) {
            paintShotMarkers(g, cell, t);
            paintShips(g, cell, t, dt);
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

    // ----------------------------------------------------------- ships

    private void paintShips(Graphics2D g, double cell, double t, double dt) {
        long nowMs = System.currentTimeMillis();
        for (Ship ship : board.getFleet()) {
            Point2D.Double pos = glide(ship, dt);
            if (!showAllShips && !ship.isSunk()) {
                // fog of war: the hull stays hidden, but flames can be seen at sea
                paintDamage(g, ship, pos, cell, t);
                continue;
            }
            double sinkProgress = 0;
            if (ship.isSunk()) {
                long start = sinkStart.getOrDefault(ship, 0L);
                sinkProgress = start == 0 ? 1 : Math.min(1, (nowMs - start) / (double) SINK_ANIMATION_MS);
            }
            boolean sailing = !ship.isSunk() && pos.distance(ship.getBow().row(), ship.getBow().col()) > 0.01;
            if (!ship.isSunk()) {
                paintWake(g, ship, pos, cell, t, sailing);
            }
            paintHull(g, ship, pos, cell, t, sinkProgress);
            paintDamage(g, ship, pos, cell, t);
        }
    }

    /** Moves the displayed position towards the real one at SAIL_SPEED cells per second. */
    private Point2D.Double glide(Ship ship, double dt) {
        Coordinate target = ship.getBow();
        Point2D.Double pos = shownBow.computeIfAbsent(ship, s -> new Point2D.Double(target.row(), target.col()));
        double dx = target.row() - pos.x;
        double dy = target.col() - pos.y;
        double dist = Math.hypot(dx, dy);
        double stepLen = SAIL_SPEED * dt;
        if (dist <= stepLen || dist > 3) { // arrived (or a big jump, e.g. after Undo): snap
            pos.x = target.row();
            pos.y = target.col();
        } else {
            pos.x += dx / dist * stepLen;
            pos.y += dy / dist * stepLen;
        }
        return pos;
    }

    private void paintHull(Graphics2D g, Ship ship, Point2D.Double pos, double cell, double t, double sinkProgress) {
        int len = ship.getType().length();
        boolean horizontal = ship.getOrientation() == Orientation.HORIZONTAL;
        double midRow = pos.x + (horizontal ? 0 : (len - 1) / 2.0);
        double midCol = pos.y + (horizontal ? (len - 1) / 2.0 : 0);
        Point2D.Double c = centreOf(midRow, midCol, cell);

        // a gentle roll on the waves, perpendicular to the ship's axis
        double sway = ship.isSunk() ? 0 : Math.sin(t * 1.7 + len) * cell * 0.03;
        double cx = c.x + (horizontal ? 0 : sway);
        double cy = c.y + (horizontal ? sway : 0) + sinkProgress * cell * 0.10;

        double length = (len - 0.12) * cell * (1 - 0.06 * sinkProgress);
        double width = cell * 0.86;
        float alpha = (float) (1 - 0.45 * sinkProgress);
        boolean drawn = ShipSprites.draw(g, ship.getType(), camo, ship.isSunk(), cx, cy, length, width,
                ship.getOrientation(), ship.getDirection(), alpha);
        if (!drawn) {
            paintVectorHull(g, ship, cx, cy, length, width * 0.8, alpha, sinkProgress);
        }
    }

    /** White foam behind the stern; stronger while the ship is sailing. */
    private void paintWake(Graphics2D g, Ship ship, Point2D.Double pos, double cell, double t, boolean sailing) {
        int len = ship.getType().length();
        boolean horizontal = ship.getOrientation() == Orientation.HORIZONTAL;
        int dir = ship.getDirection();
        // the stern is the end opposite to the travel direction
        double sternRow = horizontal ? pos.x : (dir > 0 ? pos.x : pos.x + len - 1);
        double sternCol = horizontal ? (dir > 0 ? pos.y : pos.y + len - 1) : pos.y;
        Point2D.Double s = centreOf(sternRow, sternCol, cell);
        double back = -dir * cell * 0.5;          // from the stern, pointing backwards
        double ax = horizontal ? s.x + back : s.x;
        double ay = horizontal ? s.y : s.y + back;
        Graphics2D g2 = (Graphics2D) g.create();
        int baseAlpha = sailing ? 170 : 70;
        for (int i = 0; i < 3; i++) {
            double k = (i + ((t * 2) % 1.0)) / 3.0; // foam puffs drifting away
            double d = k * cell * (sailing ? 0.9 : 0.45);
            double spread = cell * (0.12 + k * 0.3);
            double r = cell * (0.08 + 0.06 * (1 - k));
            g2.setColor(new Color(255, 255, 255, (int) (baseAlpha * (1 - k))));
            double bx = horizontal ? ax - dir * d : ax;
            double by = horizontal ? ay : ay - dir * d;
            if (horizontal) {
                g2.fill(new Ellipse2D.Double(bx - r, by - spread - r, 2 * r, 2 * r));
                g2.fill(new Ellipse2D.Double(bx - r, by + spread - r, 2 * r, 2 * r));
            } else {
                g2.fill(new Ellipse2D.Double(bx - spread - r, by - r, 2 * r, 2 * r));
                g2.fill(new Ellipse2D.Double(bx + spread - r, by - r, 2 * r, 2 * r));
            }
        }
        g2.dispose();
    }

    /** Flames on every damaged unit; they sail with the ship. Wrecks also smoke. */
    private void paintDamage(Graphics2D g, Ship ship, Point2D.Double pos, double cell, double t) {
        boolean horizontal = ship.getOrientation() == Orientation.HORIZONTAL;
        for (int i = 0; i < ship.getType().length(); i++) {
            if (!ship.isUnitHit(i)) continue;
            Point2D.Double c = centreOf(pos.x + (horizontal ? 0 : i), pos.y + (horizontal ? i : 0), cell);
            int seed = System.identityHashCode(ship) % 97 + i * 7;
            if (ship.isSunk()) {
                Theme.paintSmoke(g, c.x, c.y, cell, t, seed);
            }
            Theme.paintFlame(g, c.x, c.y, cell, t, seed, 1f);
        }
    }

    /** Fallback when no picture is available: the hull drawn with shapes and the camo texture. */
    private void paintVectorHull(Graphics2D g, Ship ship, double cx, double cy, double length, double width,
                                 float alpha, double sinkProgress) {
        boolean horizontal = ship.getOrientation() == Orientation.HORIZONTAL;
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2.translate(cx, cy);
        // draw it horizontal with the bow on the right, then rotate like the pictures
        g2.rotate(horizontal ? (ship.getDirection() > 0 ? 0 : Math.PI)
                : (ship.getDirection() > 0 ? Math.PI / 2 : -Math.PI / 2));
        double x = -length / 2;
        double y = -width / 2;
        Path2D hull = new Path2D.Double();
        hull.moveTo(x + length, 0);
        hull.lineTo(x + length - width * 0.9, y);
        hull.lineTo(x + width / 2, y);
        hull.quadTo(x, y, x, 0);
        hull.quadTo(x, -y, x + width / 2, -y);
        hull.lineTo(x + length - width * 0.9, -y);
        hull.closePath();
        g2.setPaint(Theme.camo(camo));
        g2.fill(hull);
        Color[] palette = Theme.camoPalette(camo);
        g2.setColor(palette[palette.length - 1].darker());
        g2.fill(new RoundRectangle2D.Double(-width * 0.6, y * 0.45, width * 1.2, width * 0.45, 4, 4));
        g2.setColor(new Color(20, 20, 20, 200));
        g2.setStroke(new BasicStroke(1.6f));
        g2.draw(hull);
        if (sinkProgress > 0) {
            g2.setColor(new Color(10, 10, 10, (int) (140 * sinkProgress)));
            g2.fill(hull);
        }
        g2.dispose();
    }

    // ----------------------------------------------------------- shots

    /**
     * Splash rings for misses and burning debris for hits, drawn where the shells landed.
     * With moving fleets, old markers fade: they no longer say where the ships are.
     */
    private void paintShotMarkers(Graphics2D g, double cell, double t) {
        // keep only the most recent shot per cell (LinkedHashMap keeps insertion order)
        Map<Coordinate, ShotRecord> latest = new LinkedHashMap<>();
        for (ShotRecord r : board.getShotLog()) {
            latest.put(r.cell(), r);
        }
        for (ShotRecord r : latest.values()) {
            int age = board.getRound() - r.round();
            float alpha = board.isMovingFleet() ? (float) Math.max(0.22, 1 - age * 0.3) : 1f;
            Rectangle2D rect = cellRect(r.cell(), cell);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            if (r.result() == ShotResult.MISS) {
                paintMiss(g2, rect);
            } else if (!showAllShips && r.ship() != null && !r.ship().isSunk()) {
                // hidden enemy ship: debris where our shell struck (the flames sail on with the ship)
                g2.setColor(new Color(60, 40, 30, 170));
                g2.fill(new Ellipse2D.Double(rect.getCenterX() - cell * 0.3, rect.getCenterY() - cell * 0.12,
                        cell * 0.6, cell * 0.3));
                g2.setColor(new Color(40, 30, 25, 170));
                g2.fill(new Ellipse2D.Double(rect.getCenterX() - cell * 0.1, rect.getCenterY() + cell * 0.12,
                        cell * 0.16, cell * 0.1));
            }
            g2.dispose();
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
            if (previewAnchor == null) {
                return;
            }
            Ship ghost = new Ship(previewType, previewAnchor, previewOrientation);
            g.setColor(previewValid ? new Color(60, 220, 90, 110) : new Color(230, 50, 40, 120));
            for (Coordinate c : ghost.getCells()) {
                if (Board.inBounds(c)) {
                    g.fill(cellRect(c, cell));
                }
            }
            // the ship picture itself, half transparent, bow pointing the chosen way
            int len = previewType.length();
            boolean horizontal = previewOrientation == Orientation.HORIZONTAL;
            Point2D.Double centre = centreOf(previewAnchor.row() + (horizontal ? 0 : (len - 1) / 2.0),
                    previewAnchor.col() + (horizontal ? (len - 1) / 2.0 : 0), cell);
            if (!ShipSprites.draw(g, previewType, camo, false, centre.x, centre.y, (len - 0.12) * cell,
                    cell * 0.86, previewOrientation, previewDirection, 0.6f)) {
                paintVectorHull(g, ghost, centre.x, centre.y, (len - 0.12) * cell, cell * 0.7, 0.6f, 0);
            }
            return;
        }
        if (board != null && board.isShotRefused(hover)) {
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
