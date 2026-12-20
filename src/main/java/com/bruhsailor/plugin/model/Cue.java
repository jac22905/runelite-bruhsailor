package com.bruhsailor.plugin.model;

import com.bruhsailor.plugin.StepId;
import java.util.List;

/**
 * One guidance cue, attached to a single sentence (bullet) of a guide step.
 * Loaded from cues.json. The sentence is located by {@link #match}, a case-insensitive
 * substring of the sentence text, so cues survive bullet re-indexing.
 */
public class Cue
{
    public static final String TARGET_NPC = "NPC";
    public static final String TARGET_OBJECT = "OBJECT";
    public static final String TARGET_GROUND_ITEM = "GROUND_ITEM";

    public static final String COND_HAS_ITEMS = "HAS_ITEMS";
    public static final String COND_AT_AREA = "AT_AREA";
    public static final String COND_SKILL_LEVEL = "SKILL_LEVEL";
    public static final String COND_QUEST_STARTED = "QUEST_STARTED";
    public static final String COND_QUEST_COMPLETE = "QUEST_COMPLETE";

    /** Step id such as "1.1.1". */
    public String step;
    /** Case-insensitive substring identifying the sentence this cue belongs to. */
    public String match;
    /** Short instruction shown in the on-screen box. Falls back to the sentence text. */
    public String text;
    public List<Target> targets;
    /** Items to highlight in the inventory; the ones marked required drive HAS_ITEMS. */
    public List<CueItem> items;
    /** Optional location marker (hint arrow, world map point, tile highlight). */
    public Area area;
    /** Exact chat-menu option texts to highlight when a dialogue choice menu is open. */
    public List<String> dialogOptions;
    /** All conditions must hold for auto-advance. Empty or missing means manual only. */
    public List<Condition> conditions;
    /** False until the data has been confirmed in game. Informational. */
    public boolean verified;

    // Populated by CueRepository after parse.
    public transient StepId stepId;

    public static class Target
    {
        /** NPC, OBJECT or GROUND_ITEM. */
        public String type;
        public String name;
        /** When present, matching uses the id instead of the name. */
        public Integer id;
    }

    public static class CueItem
    {
        public int id;
        public String name;
        public int qty = 1;
        public boolean required = true;
    }

    public static class Area
    {
        public int x;
        public int y;
        public int plane;
        public int radius = 5;
    }

    public static class Condition
    {
        public String type;
        /** SKILL_LEVEL: net.runelite.api.Skill name, e.g. FIREMAKING. */
        public String skill;
        /** SKILL_LEVEL: minimum real level. */
        public int level;
        /** QUEST_STARTED / QUEST_COMPLETE: net.runelite.api.Quest name, e.g. RUNE_MYSTERIES. */
        public String quest;
    }
}
