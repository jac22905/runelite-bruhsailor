package com.bruhsailor.plugin;

import net.runelite.api.coords.WorldPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import org.junit.Test;

import java.awt.Color;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class CueMapMarkerTest
{
    /** Without a name, pointing at the marker on the world map crashed the client. */
    @Test
    public void clickableMarkerHasAName()
    {
        WorldMapPoint p = CueService.mapMarker(new WorldPoint(3222, 3218, 0), CueArrows.icon(Color.CYAN), null);
        assertTrue(p.isJumpOnClick());
        assertNotNull(p.getName());
    }
}
