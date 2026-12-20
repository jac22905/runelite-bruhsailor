package com.bruhsailor.plugin;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/**
 * Block-arrow drawing shared by the world, minimap and world-map markers. Styled like Quest Helper's
 * arrows (coloured fill with a black outline) but implemented independently.
 */
final class CueArrows
{
    private CueArrows()
    {
    }

    /** Arrow whose tip is at (0,0) and which points straight down on screen. */
    private static Shape base()
    {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(0, 0);
        p.lineTo(-9, -11);
        p.lineTo(-4, -11);
        p.lineTo(-4, -24);
        p.lineTo(4, -24);
        p.lineTo(4, -11);
        p.lineTo(9, -11);
        p.closePath();
        return p;
    }

    /**
     * Draws the arrow with its tip at (x, y).
     *
     * @param angle rotation in radians; 0 points down, positive turns clockwise on screen
     */
    static void draw(Graphics2D g, int x, int y, double angle, double scale, Color color)
    {
        AffineTransform at = new AffineTransform();
        at.translate(x, y);
        at.rotate(angle);
        at.scale(scale, scale);
        Shape s = at.createTransformedShape(base());

        Object aa = g.getRenderingHint(RenderingHints.KEY_ANTIALIASING);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 255));
        g.fill(s);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(2f));
        g.draw(s);
        if (aa != null)
        {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, aa);
        }
    }

    /** Small icon of the arrow for the world map. */
    static BufferedImage icon(Color color)
    {
        BufferedImage img = new BufferedImage(24, 30, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        draw(g, 12, 28, 0, 1.0, color);
        g.dispose();
        return img;
    }
}
