package com.bruhsailor.plugin;

import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.widgets.Widget;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.util.Text;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/** Outlines the correct option in an open dialogue choice menu. */
public class CueDialogOverlay extends Overlay
{
    /** Widget group of the "Select an Option" chat menu, and the child holding the option rows. */
    private static final int DIALOG_OPTIONS_GROUP = 219;
    private static final int DIALOG_OPTIONS_CHILD = 1;

    private final Client client;
    private final CueService service;
    private final CueConfig config;

    public CueDialogOverlay(Plugin plugin, Client client, CueService service, CueConfig config)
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
        CueService.Active a = service.active();
        if (a == null || !config.enabled() || !config.highlightDialog()
            || client.getGameState() != GameState.LOGGED_IN)
        {
            return null;
        }
        List<String> wanted = a.cue.dialogOptions;
        if (wanted == null || wanted.isEmpty())
        {
            return null;
        }

        Widget options = client.getWidget(DIALOG_OPTIONS_GROUP, DIALOG_OPTIONS_CHILD);
        if (options == null || options.isHidden())
        {
            return null;
        }
        Widget[] rows = options.getChildren();
        if (rows == null)
        {
            return null;
        }

        Color c = config.highlightColor();
        for (Widget row : rows)
        {
            if (row == null || row.isHidden() || row.getText() == null)
            {
                continue;
            }
            String text = Text.removeTags(row.getText()).trim();
            for (String w : wanted)
            {
                if (text.equalsIgnoreCase(w.trim()))
                {
                    Rectangle b = row.getBounds();
                    g.setColor(c);
                    g.drawRect(b.x, b.y, b.width, b.height);
                    g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 50));
                    g.fillRect(b.x, b.y, b.width, b.height);
                    break;
                }
            }
        }
        return null;
    }
}
