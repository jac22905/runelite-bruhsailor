package com.bruhsailor.plugin;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import java.awt.Dimension;
import java.awt.Graphics2D;


/** Arrow on the minimap: on the target when near, else on the minimap edge pointing towards it. */
public class CueMinimapOverlay extends Overlay
{
    private static final int NEAR_TILES = 12;
    private static final int EDGE_RADIUS = 58;

    private final Client client;
    private final CueService service;
    private final CueConfig config;

    public CueMinimapOverlay(Plugin plugin, Client client, CueService service, CueConfig config)
    {
        super(plugin);
        this.client = client;
        this.service = service;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
    }

    @Override
    public Dimension render(Graphics2D g)
    {
        CueService.Target t = service.target();
        Player me = client.getLocalPlayer();
        if (t == null || me == null || !config.enabled() || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }
        WorldPoint target = t.location();
        WorldPoint here = me.getWorldLocation();
        if (target == null || target.getPlane() != here.getPlane())
        {
            return null;
        }

        int dx = target.getX() - here.getX();
        int dy = target.getY() - here.getY();
        double dist = Math.hypot(dx, dy);

        if (dist <= NEAR_TILES)
        {
            LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), target);
            if (lp != null)
            {
                Point p = Perspective.localToMinimap(client, lp);
                if (p != null)
                {
                    CueArrows.draw(g, p.getX(), p.getY() - 2, 0, 0.6, config.highlightColor());
                    return null;
                }
            }
        }

        Point centre = me.getMinimapLocation();
        if (centre == null || dist == 0)
        {
            return null;
        }
        // Minimap is north-up unless the camera is rotated; account for yaw so the arrow points the right way.
        double yaw = client.getCameraYawTarget() * Math.PI / 1024.0;
        double ux = dx / dist;
        double uy = dy / dist;
        // World (x east, y north) -> screen offset, rotated by camera yaw.
        double sx = ux * Math.cos(yaw) + uy * Math.sin(yaw);
        double sy = -(uy * Math.cos(yaw) - ux * Math.sin(yaw));
        int ax = centre.getX() + (int) Math.round(sx * EDGE_RADIUS);
        int ay = centre.getY() + (int) Math.round(sy * EDGE_RADIUS);
        // Base arrow points down (+y on screen); rotate so it points along (sx, sy).
        double angle = Math.atan2(-sx, sy);
        CueArrows.draw(g, ax, ay, angle, 0.6, config.highlightColor());
        return null;
    }
}
