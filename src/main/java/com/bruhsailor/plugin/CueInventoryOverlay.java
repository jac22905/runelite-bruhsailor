package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import net.runelite.client.ui.overlay.WidgetItemOverlay;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.WidgetItem;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Outlines the current cue's items in the inventory and, when the bank is open, in the bank:
 * WITHDRAW cues mark what still needs taking out; DEPOSIT cues mark what to put in.
 * In a shop, marks the stock the player still needs to buy.
 */
public class CueInventoryOverlay extends WidgetItemOverlay
{
    /** Widget group of the main bank interface (the item grid); the side inventory is a different group. */
    private static final int BANK_GROUP = 12;
    /** Widget groups of a shop's stock, and of the inventory shown beside it. */
    private static final int SHOP_GROUP = 300;
    private static final int SHOP_SIDE_GROUP = 301;

    private final CueService service;
    private final CueConfig config;

    public CueInventoryOverlay(CueService service, CueConfig config)
    {
        this.service = service;
        this.config = config;
        showOnInventory();
        showOnBank();
        showOnInterfaces(SHOP_GROUP);
    }

    @Override
    public void renderItemOverlay(Graphics2D g, int itemId, WidgetItem widgetItem)
    {
        CueService.Active a = service.active();
        if (a == null || !config.enabled() || !config.highlightInventory())
        {
            return;
        }
        Cue cue = a.cue;
        if (!isCueItem(cue, itemId))
        {
            return;
        }

        Widget w = widgetItem.getWidget();
        int group = w == null ? -1 : w.getId() >>> 16;
        if (group == SHOP_SIDE_GROUP)
        {
            // Clicking here sells, so never point at it.
            return;
        }
        if (group == SHOP_GROUP && !service.inventoryLacks(cue, itemId))
        {
            return; // already bought enough
        }
        boolean inBankGrid = group == BANK_GROUP;
        boolean bankOpen = inBankGrid || group == 15; // 15: the inventory shown beside the bank
        if (bankOpen && cue.bank != null)
        {
            if (Cue.BANK_WITHDRAW.equals(cue.bank))
            {
                // Point at the bank copy only, and only while some of it is still missing.
                if (!inBankGrid || !service.inventoryLacks(cue, itemId)) return;
            }
            else if (inBankGrid)
            {
                // DEPOSIT: point at the inventory copy, never the bank copy.
                return;
            }
        }

        Color c = config.highlightColor();
        Rectangle b = widgetItem.getCanvasBounds();
        g.setColor(c);
        g.drawRect(b.x, b.y, b.width, b.height);
        g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 50));
        g.fillRect(b.x, b.y, b.width, b.height);
    }

    private static boolean isCueItem(Cue cue, int itemId)
    {
        if (cue.items != null)
        {
            for (Cue.CueItem ci : cue.items)
            {
                if (ci.matches(itemId)) return true;
            }
        }
        if (cue.use != null)
        {
            if (cue.use.item != null && cue.use.item.id == itemId) return true;
            if (cue.use.withItem != null && cue.use.withItem.id == itemId) return true;
        }
        return false;
    }
}
