package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.ui.overlay.OverlayPanel;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.components.LineComponent;
import net.runelite.client.ui.overlay.components.TitleComponent;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;

/** On-screen box showing the current instruction and the items it needs. */
public class CueBoxOverlay extends OverlayPanel
{
    private static final int MAX_TEXT = 320;

    private final CueService service;
    private final CueConfig config;

    public CueBoxOverlay(Plugin plugin, CueService service, CueConfig config)
    {
        super(plugin);
        this.service = service;
        this.config = config;
        setPosition(OverlayPosition.TOP_LEFT);
        getPanelComponent().setPreferredSize(new Dimension(230, 0));
    }

    @Override
    public Dimension render(Graphics2D g)
    {
        CueService.Active a = service.active();
        if (a == null || !config.enabled() || !config.showInfoBox())
        {
            return null;
        }

        panelComponent.getChildren().add(TitleComponent.builder()
            .text("BRUHsailer " + a.step)
            .color(Color.YELLOW)
            .build());
        panelComponent.getChildren().add(LineComponent.builder()
            .left(shorten(a.displayText()))
            .build());

        if (a.cue != a.stage)
        {
            // The live quest step (from Quest Helper's data) for where the player is in the quest.
            panelComponent.getChildren().add(LineComponent.builder()
                .left(shorten(a.cue.text == null ? "Go to the marked spot." : a.cue.text))
                .leftColor(config.highlightColor())
                .build());
        }

        String floor = service.floorHint();
        if (floor != null)
        {
            panelComponent.getChildren().add(LineComponent.builder()
                .left(floor)
                .leftColor(config.highlightColor())
                .build());
        }

        if (a.cue.items != null)
        {
            for (Cue.CueItem ci : a.cue.items)
            {
                String name = ci.name != null ? ci.name : String.valueOf(ci.id);
                panelComponent.getChildren().add(LineComponent.builder()
                    .left(name)
                    .right(ci.qty > 1 ? "x" + ci.qty : "")
                    .leftColor(ci.required ? Color.WHITE : Color.LIGHT_GRAY)
                    .build());
            }
        }
        if (a.stage.conditions == null || a.stage.conditions.isEmpty())
        {
            panelComponent.getChildren().add(LineComponent.builder()
                .left("When done: " + config.completeHotkey())
                .leftColor(Color.GRAY)
                .build());
        }
        return super.render(g);
    }

    /** Some guide sentences are paragraphs; the side panel always has the full text. */
    private static String shorten(String s)
    {
        return s.length() <= MAX_TEXT ? s : s.substring(0, s.lastIndexOf(' ', MAX_TEXT)) + " ...";
    }
}
