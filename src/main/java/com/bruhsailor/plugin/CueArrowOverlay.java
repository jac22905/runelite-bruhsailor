package com.bruhsailor.plugin;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.Shape;

/** Draws an arrow over the cue's target in the 3D world. Hidden when the target is on another floor. */
public class CueArrowOverlay extends Overlay
{
    private final Client client;
    private final CueService service;
    private final CueConfig config;

    public CueArrowOverlay(Plugin plugin, Client client, CueService service, CueConfig config)
    {
        super(plugin);
        this.client = client;
        this.service = service;
        this.config = config;
        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ABOVE_SCENE);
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
        WorldPoint wp = t.location();
        if (wp == null || wp.getPlane() != me.getWorldLocation().getPlane())
        {
            return null;
        }

        int x;
        int y;
        NPC npc = t.npc;
        Shape hull = npc != null ? npc.getConvexHull() : null;
        if (hull != null)
        {
            Rectangle r = hull.getBounds();
            x = (int) r.getCenterX();
            y = r.y - 4;
        }
        else
        {
            LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), wp);
            if (lp == null)
            {
                return null;
            }
            Polygon poly = Perspective.getCanvasTilePoly(client, lp, 30);
            if (poly == null)
            {
                return null;
            }
            Rectangle r = poly.getBounds();
            x = (int) r.getCenterX();
            y = r.y - 4;
        }
        CueArrows.draw(g, x, y, 0, 1.0, config.highlightColor());
        return null;
    }
}
