package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import com.google.gson.Gson;
import org.junit.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class QuestGuidesTest
{
    private static final int RESTLESS_GHOST_VARP = 107;
    private static final int HAS_SKULL_VARBIT = 2130;
    private static final int OPEN_COFFIN = 15061;

    private final QuestGuides guides = QuestGuides.loadBundled(new Gson());

    private static final class FakeEnv implements QuestGuides.Env
    {
        final Map<Integer, Integer> varps = new HashMap<>();
        final Map<Integer, Integer> varbits = new HashMap<>();
        final Set<Integer> objects = new HashSet<>();
        final Set<Integer> items = new HashSet<>();
        int[] at = {3222, 3218, 0};

        @Override public int varbit(int id) { return varbits.getOrDefault(id, 0); }
        @Override public int varp(int id) { return varps.getOrDefault(id, 0); }
        @Override public int itemCount(int id) { return items.contains(id) ? 1 : 0; }
        @Override public int[] position() { return at; }
        @Override public boolean npcPresent(int id) { return false; }
        @Override public boolean objectPresent(int id) { return objects.contains(id); }
    }

    private String step(FakeEnv env)
    {
        return guides.current("THE_RESTLESS_GHOST", env).text;
    }

    @Test
    public void followsQuestProgress()
    {
        FakeEnv env = new FakeEnv();
        assertTrue(step(env).contains("Father Aereck"));
        env.varps.put(RESTLESS_GHOST_VARP, 1);
        assertTrue(step(env).contains("Father Urhney"));
        assertEquals(1, guides.progress("THE_RESTLESS_GHOST", env));
    }

    @Test
    public void picksBranchFromPositionItemsAndObjects()
    {
        FakeEnv env = new FakeEnv();
        env.varps.put(RESTLESS_GHOST_VARP, 3);
        assertTrue(step(env).contains("Enter the Wizards' Tower basement"));
        env.at = new int[]{3110, 9560, 0};
        assertTrue(step(env).contains("Search the Altar"));

        env.varps.put(RESTLESS_GHOST_VARP, 4);
        env.varbits.put(HAS_SKULL_VARBIT, 1);
        assertTrue(step(env).contains("Leave the basement"));
        env.at = new int[]{3240, 3200, 0};
        env.objects.add(OPEN_COFFIN);
        assertTrue(step(env).contains("put the skull back"));
    }

    /** Guards against extracting the noted or bank-placeholder id instead of the real item. */
    @Test
    public void itemsUseTheirRealIds()
    {
        FakeEnv env = new FakeEnv();
        env.varps.put(RESTLESS_GHOST_VARP, 2);
        assertEquals(552, guides.current("THE_RESTLESS_GHOST", env).items.get(0).id);
    }

    /** Siding with Hazeel used to have no steps after Alomone, and the kitchen ladder had no object id. */
    @Test
    public void hazeelSideRunsToTheEnd()
    {
        FakeEnv env = new FakeEnv();
        env.varps.put(223, 6);
        Cue ladder = guides.current("HAZEEL_CULT", env);
        assertTrue(ladder.text.contains("basement kitchen for a key"));
        assertEquals(Integer.valueOf(46717), ladder.targets.get(0).id);

        env.items.add(2404); // chest key
        assertTrue(guides.current("HAZEEL_CULT", env).text.contains("Go upstairs"));
        env.at = new int[]{2571, 3269, 2};
        assertTrue(guides.current("HAZEEL_CULT", env).text.contains("Open the chest"));

        env.items.add(2403); // scroll
        env.at = new int[]{2607, 9675, 0};
        assertTrue(guides.current("HAZEEL_CULT", env).text.contains("Return to Alomone"));
    }

    @Test
    public void unknownQuestHasNoStep()
    {
        assertNull(guides.current("NOT_A_QUEST", new FakeEnv()));
        assertEquals(-1, guides.progress("NOT_A_QUEST", new FakeEnv()));
    }
}
