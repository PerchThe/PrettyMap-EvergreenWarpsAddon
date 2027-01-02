package ever.green.warps.prettymap;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Generates ultra-crisp 256x256 anti-aliased map pin PNGs in Evergreen's palette
 * (Evergreen Green #48ab76 for standard warps, Warm Gold #FEC300 for sponsored warps).
 * Rendered well above PrettyMap's 32px PIXEL_ART threshold so WebGL draws smooth
 * high-DPI icons instead of nearest-neighbor upscaling.
 */
final class PinIconGenerator {

    private PinIconGenerator() {}

    static byte[] createWarpPin(Color fill, Color border, boolean drawStar) throws IOException {
        // 256x256 so PrettyMap's marker-sheet (PIXEL_ART <= 32) renders with smooth high-DPI filtering
        int size = 256;
        double s = size / 32.0; // 8.0x scale factor from 32x32 design grid

        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);

        // Soft contact shadow under the pin tip
        g.setColor(new Color(0, 0, 0, 52));
        g.fill(new Ellipse2D.Double(11.0 * s, 28.6 * s, 10.0 * s, 2.4 * s));

        // Teardrop map pin shape centered at (16, 12.2) pointing down to (16, 29.5)
        Path2D pin = new Path2D.Double();
        pin.moveTo(16.0 * s, 29.5 * s);
        pin.curveTo(16.0 * s, 29.5 * s, 5.2 * s, 19.2 * s, 5.2 * s, 12.3 * s);
        pin.curveTo(5.2 * s, 6.2 * s, 10.0 * s, 2.0 * s, 16.0 * s, 2.0 * s);
        pin.curveTo(22.0 * s, 2.0 * s, 26.8 * s, 6.2 * s, 26.8 * s, 12.3 * s);
        pin.curveTo(26.8 * s, 19.2 * s, 16.0 * s, 29.5 * s, 16.0 * s, 29.5 * s);
        pin.closePath();

        // Subtle vertical gradient for depth
        Color topFill = blend(fill, Color.WHITE, 0.16f);
        Color bottomFill = blend(fill, border, 0.22f);
        g.setPaint(new GradientPaint(0f, (float) (2.0 * s), topFill, 0f, (float) (29.5 * s), bottomFill));
        g.fill(pin);

        // Crisp border stroke
        g.setColor(border);
        g.setStroke(new BasicStroke((float) (1.75 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(pin);

        // Subtle inner highlight along upper edge
        g.setColor(new Color(255, 255, 255, 55));
        g.setStroke(new BasicStroke((float) (0.75 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(6.7 * s, 3.4 * s, 18.6 * s, 17.8 * s));

        // Inner emblem with subtle drop shadow: white star for sponsored, crisp white circle for standard warps
        if (drawStar) {
            g.setColor(new Color(0, 0, 0, 45));
            g.fill(buildStar(16.0 * s, 12.8 * s, 5.4 * s, 2.35 * s, 5));
            g.setColor(Color.WHITE);
            g.fill(buildStar(16.0 * s, 12.3 * s, 5.4 * s, 2.35 * s, 5));
        } else {
            g.setColor(new Color(0, 0, 0, 40));
            g.fill(new Ellipse2D.Double(12.0 * s, 8.7 * s, 8.0 * s, 8.0 * s));
            g.setColor(Color.WHITE);
            g.fill(new Ellipse2D.Double(12.0 * s, 8.2 * s, 8.0 * s, 8.0 * s));
        }

        g.dispose();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "PNG", bos);
        return bos.toByteArray();
    }

    private static Color blend(Color a, Color b, float ratio) {
        float inv = 1.0f - ratio;
        int r = Math.min(255, Math.max(0, Math.round(a.getRed() * inv + b.getRed() * ratio)));
        int g = Math.min(255, Math.max(0, Math.round(a.getGreen() * inv + b.getGreen() * ratio)));
        int bl = Math.min(255, Math.max(0, Math.round(a.getBlue() * inv + b.getBlue() * ratio)));
        return new Color(r, g, bl);
    }

    private static Path2D buildStar(double cx, double cy, double outerR, double innerR, int points) {
        Path2D path = new Path2D.Double();
        double step = Math.PI / points;
        for (int i = 0; i < points * 2; i++) {
            double r = (i % 2 == 0) ? outerR : innerR;
            double angle = i * step - Math.PI / 2.0;
            double x = cx + Math.cos(angle) * r;
            double y = cy + Math.sin(angle) * r;
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        path.closePath();
        return path;
    }
}
