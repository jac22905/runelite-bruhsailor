package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.TileObject;
import net.runelite.api.GameState;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayUtil;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Shape;
import java.util.Map;

/** Draws highlights on the current cue's NPCs, objects, ground items and area tile. */
public class CueOverlay extends Overlay
{
    private final Client client;
    private final CueService service;
    private final CueConfig config;

    public CueOverlay(Plugin plugin, Client client, CueService service, CueConfig config)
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
        CueService.Active a = service.active();
        if (a == null || !config.enabled() || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }
        Color color = config.highlightColor();
        Cue cue = a.cue;
        Player me = client.getLocalPlayer();
        if (me == null)
        {
            return null;
        }
        // Highlights are only drawn for things on the floor the player is on; otherwise they show through floors.
        int plane = me.getWorldLocation().getPlane();
        boolean drewTarget = false;

        {
            for (Cue.Target t : cue.allTargets())
            {
                if (Cue.TARGET_NPC.equals(t.type))
                {
                    for (NPC npc : service.npcs())
                    {
                        if (npc.getWorldLocation().getPlane() == plane && service.matchesNpc(t, npc))
                        {
                            Shape hull = npc.getConvexHull();
                            if (hull != null)
                            {
                                OverlayUtil.renderPolygon(g, hull, color);
                                drewTarget = true;
                            }
                        }
                    }
                }
                else if (Cue.TARGET_GROUND_ITEM.equals(t.type))
                {
                    for (Map.Entry<TileItem, Tile> en : service.groundItems().entrySet())
                    {
                        if (en.getValue().getPlane() == plane && service.matchesItem(t, en.getKey().getId()))
                        {
                            drawTile(g, en.getValue().getLocalLocation(), color);
                            drewTarget = true;
                        }
                    }
                }
                else if (Cue.TARGET_OBJECT.equals(t.type))
                {
                    for (TileObject o : service.objects())
                    {
                        if (o.getPlane() == plane && service.matchesObject(t, o))
                        {
                            Shape hull = o instanceof GameObject ? ((GameObject) o).getConvexHull() : o.getClickbox();
                            if (hull != null)
                            {
                                OverlayUtil.renderPolygon(g, hull, color);
                                drewTarget = true;
                            }
                        }
                    }
                }
            }
        }

        // The area marker is only a fallback for when no real target is visible on this floor.
        if (cue.area != null && !drewTarget)
        {
            if (plane == cue.area.plane)
            {
                WorldPoint wp = service.toScene(cue.area);
                LocalPoint lp = LocalPoint.fromWorld(client.getTopLevelWorldView(), wp);
                if (lp != null)
                {
                    drawTile(g, lp, color);
                }
            }
        }
        return null;
    }

    private void drawTile(Graphics2D g, LocalPoint lp, Color color)
    {
        if (lp == null) return;
        Polygon poly = Perspective.getCanvasTilePoly(client, lp);
        if (poly != null)
        {
            OverlayUtil.renderPolygon(g, poly, color);
        }
    }
}
