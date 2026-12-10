package com.navalbattle.view;

import com.navalbattle.model.Orientation;
import com.navalbattle.model.Player;
import com.navalbattle.model.ShipType;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads, recolours, caches and draws the top-view ship pictures.
 * <p>
 * Where the pictures come from, in order:
 * <ol>
 *   <li>{@code ~/.naval-fleet-battle/ships/<name>.png}: drop your own photos here, no rebuild needed;</li>
 *   <li>{@code /images/ships/<name>.png} on the classpath ({@code src/main/resources}), shipped with the game.</li>
 * </ol>
 * If neither exists, {@link #draw} returns false and the board falls back to the vector-drawn hull.
 * <p>
 * LEARNING NOTES (the image pipeline):
 * <ol>
 *   <li><b>Load</b>: {@link ImageIO#read} from a file or a classpath resource
 *       ({@code getResourceAsStream} works the same inside an IDE and inside a .jar).</li>
 *   <li><b>Normalise</b>: copy into a {@code TYPE_INT_ARGB} image so every picture has the same pixel format.</li>
 *   <li><b>Recolour</b>: {@link #camouflage} multiplies each pixel's brightness by the camo texture,
 *       keeping the photo's details (shadows, deck lines) but in team colours.</li>
 *   <li><b>Derive</b>: {@link RescaleOp} darkens a copy for burnt wrecks; another copy becomes the drop shadow.</li>
 *   <li><b>Cache</b>: all that work is done once, kept in {@link EnumMap}s.</li>
 *   <li><b>Draw</b>: an {@link AffineTransform} scales and rotates the picture so the bow faces
 *       the direction the ship is sailing.</li>
 * </ol>
 */
public final class ShipSprites {

    private static final Logger LOG = Logger.getLogger(ShipSprites.class.getName());
    private static final Path USER_DIR = Path.of(System.getProperty("user.home"), ".naval-fleet-battle", "ships");

    /** Raw pictures; a missing picture is stored as null so we don't retry every frame. */
    private static final Map<ShipType, BufferedImage> RAW = new EnumMap<>(ShipType.class);
    private static final Map<Player.Camo, Map<ShipType, BufferedImage>> TINTED = new EnumMap<>(Player.Camo.class);
    private static final Map<Player.Camo, Map<ShipType, BufferedImage>> WRECKS = new EnumMap<>(Player.Camo.class);
    private static final Map<ShipType, BufferedImage> SHADOWS = new EnumMap<>(ShipType.class);

    private ShipSprites() { }

    // ------------------------------------------------------------------ loading

    private static BufferedImage raw(ShipType type) {
        if (!RAW.containsKey(type)) {
            RAW.put(type, load(type.imageFile()));
        }
        return RAW.get(type);
    }

    private static BufferedImage load(String fileName) {
        try {
            Path userFile = USER_DIR.resolve(fileName);
            if (Files.isRegularFile(userFile)) {
                LOG.info("Using custom ship image " + userFile);
                return toArgb(ImageIO.read(userFile.toFile()));
            }
            try (InputStream in = ShipSprites.class.getResourceAsStream("/images/ships/" + fileName)) {
                if (in != null) {
                    return toArgb(ImageIO.read(in));
                }
            }
            LOG.warning("No image found for " + fileName + ", using drawn hulls");
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not read " + fileName, e);
        }
        return null;
    }

    /** JPEGs, indexed PNGs... come in many pixel formats. Converting once keeps the rest simple. */
    private static BufferedImage toArgb(BufferedImage src) {
        if (src == null) {
            return null;
        }
        BufferedImage out = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(src, 0, 0, null);
        g.dispose();
        return out;
    }

    // ------------------------------------------------------------------ image processing

    /**
     * Recolours a picture with a camouflage texture.
     * For each pixel: brightness (0..1) of the original × camo colour × 1.9, alpha unchanged.
     * Bright deck markings stay bright, dark shadows stay dark, the rest takes the team colours.
     */
    private static BufferedImage camouflage(BufferedImage src, Player.Camo camo) {
        int w = src.getWidth();
        int h = src.getHeight();
        // 1) paint the camo texture over a canvas the size of the picture
        BufferedImage pattern = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = pattern.createGraphics();
        TexturePaint camoPaint = Theme.camo(camo);
        // the texture is 64px; stretch it so the blotches look right on a big picture
        double scale = h / 40.0;
        g.scale(scale, scale);
        g.setPaint(camoPaint);
        g.fillRect(0, 0, (int) (w / scale) + 1, (int) (h / scale) + 1);
        g.dispose();

        // 2) combine the two images pixel by pixel (bulk int[] access is much faster than getRGB(x, y))
        int[] srcPx = src.getRGB(0, 0, w, h, null, 0, w);
        int[] camoPx = pattern.getRGB(0, 0, w, h, null, 0, w);
        int[] out = new int[srcPx.length];
        // Average brightness of the visible pixels: dark photos and bright photos end up equally readable.
        double sum = 0;
        int count = 0;
        for (int px : srcPx) {
            if ((px >>> 24) > 0) {
                sum += luminance(px);
                count++;
            }
        }
        double average = count == 0 ? 0.5 : Math.max(0.05, sum / count);
        for (int i = 0; i < srcPx.length; i++) {
            int a = srcPx[i] >>> 24;
            if (a == 0) continue;
            // brighter than average -> lighter camo, darker -> darker camo; contrast slightly boosted
            double k = 1.08 * Math.pow(luminance(srcPx[i]) / average, 1.35);
            int cr = clamp(((camoPx[i] >> 16) & 0xFF) * k);
            int cg = clamp(((camoPx[i] >> 8) & 0xFF) * k);
            int cb = clamp((camoPx[i] & 0xFF) * k);
            out[i] = (a << 24) | (cr << 16) | (cg << 8) | cb;
        }
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        result.setRGB(0, 0, w, h, out, 0, w);
        return result;
    }

    /** Perceived brightness 0..1 of an ARGB pixel (green counts most for the human eye). */
    private static double luminance(int argb) {
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return (0.299 * r + 0.587 * g + 0.114 * b) / 255.0;
    }

    private static int clamp(double v) {
        return (int) Math.max(0, Math.min(255, v));
    }

    /** RescaleOp multiplies each channel: R,G,B × 0.35 (charred), alpha × 1 (unchanged). */
    private static BufferedImage burnt(BufferedImage src) {
        RescaleOp op = new RescaleOp(new float[]{0.35f, 0.33f, 0.32f, 1f}, new float[]{8, 6, 5, 0}, null);
        return op.filter(src, null);
    }

    /** Same outline, all black: drawn slightly offset and transparent, it looks like a shadow on the water. */
    private static BufferedImage shadowOf(BufferedImage src) {
        RescaleOp op = new RescaleOp(new float[]{0f, 0f, 0f, 1f}, new float[]{10, 30, 50, 0}, null);
        return op.filter(src, null);
    }

    private static BufferedImage sprite(ShipType type, Player.Camo camo, boolean wreck) {
        BufferedImage base = raw(type);
        if (base == null) {
            return null;
        }
        BufferedImage tinted = TINTED.computeIfAbsent(camo, c -> new EnumMap<>(ShipType.class))
                .computeIfAbsent(type, t -> camouflage(base, camo));
        if (!wreck) {
            return tinted;
        }
        return WRECKS.computeIfAbsent(camo, c -> new EnumMap<>(ShipType.class))
                .computeIfAbsent(type, t -> burnt(tinted));
    }

    // ------------------------------------------------------------------ drawing

    /**
     * Draws a ship picture centred on (cx, cy).
     *
     * @param length    on-screen length in pixels (bow to stern)
     * @param maxWidth  on-screen width limit in pixels
     * @param direction +1 = sailing right/down, -1 = left/up: the bow faces where the ship goes
     * @return false if no picture is available (caller then draws a vector hull)
     */
    public static boolean draw(Graphics2D g, ShipType type, Player.Camo camo, boolean wreck,
                               double cx, double cy, double length, double maxWidth,
                               Orientation orientation, int direction, float alpha) {
        BufferedImage img = sprite(type, camo, wreck);
        if (img == null) {
            return false;
        }
        // keep the picture's proportions, but never wider than the lane
        double scale = Math.min(length / img.getWidth(), maxWidth / img.getHeight());
        double angle;
        if (orientation == Orientation.HORIZONTAL) {
            angle = direction > 0 ? 0 : Math.PI;            // turned around = rotated 180 degrees
        } else {
            angle = direction > 0 ? Math.PI / 2 : -Math.PI / 2;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // LEARNING NOTE: transforms apply in reverse order of the calls:
        // the image is first centred on (0,0), then scaled, then rotated, then moved to (cx, cy).
        AffineTransform at = new AffineTransform();
        at.translate(cx, cy);
        at.rotate(angle);
        at.scale(scale, scale);
        at.translate(-img.getWidth() / 2.0, -img.getHeight() / 2.0);

        if (!wreck) { // soft shadow, offset towards the bottom-right of the screen
            BufferedImage shadow = SHADOWS.computeIfAbsent(type, t -> shadowOf(img));
            AffineTransform sat = AffineTransform.getTranslateInstance(3, 4);
            sat.concatenate(at);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.30f * alpha));
            g2.drawImage(shadow, sat, null);
        }
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        g2.drawImage(img, at, null);
        g2.dispose();
        return true;
    }

    /** Small preview icon of a ship type (used in the placement list). */
    public static BufferedImage preview(ShipType type, Player.Camo camo, int width) {
        BufferedImage img = sprite(type, camo, false);
        int height = img == null ? 12 : Math.max(8, width * img.getHeight() / img.getWidth());
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        if (img != null) {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(img, 0, 0, width, height, null);
        } else {
            g.setColor(Color.GRAY);
            g.fillRoundRect(0, 0, width, height, 6, 6);
        }
        g.dispose();
        return out;
    }
}
