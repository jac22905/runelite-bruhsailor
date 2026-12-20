package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.api.widgets.WidgetItem;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** Outlines the current cue's items in the inventory. */
public class CueInventoryOverlay extends WidgetItemOverlay
{
    private final CueService service;
    private final CueConfig config;

    public CueInventoryOverlay(CueService service, CueConfig config)
    {
        this.service = service;
        this.config = config;
        showOnInventory();
    }

    @Override
    public void renderItemOverlay(Graphics2D g, int itemId, WidgetItem widgetItem)
    {
        CueService.Active a = service.active();
        if (a == null || !config.enabled() || !config.highlightInventory() || a.cue.items == null)
        {
            return;
        }
        for (Cue.CueItem ci : a.cue.items)
        {
            if (ci.id == itemId)
            {
                Color c = config.highlightColor();
                Rectangle b = widgetItem.getCanvasBounds();
                g.setColor(c);
                g.drawRect(b.x, b.y, b.width, b.height);
                g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 50));
                g.fillRect(b.x, b.y, b.width, b.height);
                return;
            }
        }
    }
}
