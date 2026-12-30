package ever.green.warps.prettymap;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/**
 * Generates crisp anti-aliased 32x32 map pin PNGs in Evergreen's palette
 * (Evergreen Green #48ab76 for standard warps, Warm Gold #FEC300 for sponsored warps).
 */
final class PinIconGenerator {

    private PinIconGenerator() {}

    static byte[] createWarpPin(Color fill, Color border, boolean drawStar) throws IOException {
        int size = 32;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        // Teardrop map pin shape centered at (16, 12) pointing down to (16, 30)
        Path2D pin = new Path2D.Double();
        pin.moveTo(16, 30);
        pin.curveTo(16, 30, 5, 19.5, 5, 12.5);
        pin.curveTo(5, 6.4, 9.9, 2, 16, 2);
        pin.curveTo(22.1, 2, 27, 6.4, 27, 12.5);
        pin.curveTo(27, 19.5, 16, 30, 16, 30);
        pin.closePath();

        g.setColor(fill);
        g.fill(pin);

        g.setColor(border);
        g.setStroke(new BasicStroke(2.0f));
        g.draw(pin);

        // Inner emblem: white star for sponsored, crisp white dot for standard warps
        g.setColor(Color.WHITE);
        if (drawStar) {
            Path2D star = buildStar(16, 12.5, 5.5, 2.4, 5);
            g.fill(star);
        } else {
            g.fillOval(12, 8, 8, 8);
        }

        g.dispose();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "PNG", bos);
        return bos.toByteArray();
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
