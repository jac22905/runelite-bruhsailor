package com.bruhsailor.plugin;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.TreeSet;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class StageProgressTest
{
    @Test
    public void roundTrips()
    {
        String s = StageProgress.encode("1.1.6#8", 13, Arrays.asList(2, 0, 1));
        assertEquals("1.1.6#8/13=0,1,2", s);
        assertEquals(new TreeSet<>(Arrays.asList(0, 1, 2)), StageProgress.decode(s, "1.1.6#8", 13));
    }

    @Test
    public void ignoresOtherSentencesAndChangedParts()
    {
        String s = StageProgress.encode("1.1.6#8", 13, Arrays.asList(0, 1));
        assertTrue(StageProgress.decode(s, "1.1.6#9", 13).isEmpty());
        assertTrue(StageProgress.decode(s, "1.1.6#8", 12).isEmpty());
        assertTrue(StageProgress.decode("1.1.6#8/13=x", "1.1.6#8", 13).isEmpty());
        assertTrue(StageProgress.decode(null, "1.1.6#8", 13).isEmpty());
    }

    @Test
    public void nothingToSaveForSinglePartOrNoProgress()
    {
        assertEquals("", StageProgress.encode("1.1.1#0", 1, Arrays.asList(0)));
        assertEquals("", StageProgress.encode("1.1.1#0", 3, Collections.emptyList()));
    }
}
