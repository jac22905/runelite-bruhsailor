package com.bruhsailor.plugin.model;

import com.bruhsailor.plugin.StepId;
import java.util.ArrayList;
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
    /** The items marked required are in the bank (last bank contents the client has seen). */
    public static final String COND_BANK_HAS_ITEMS = "BANK_HAS_ITEMS";
    /** The player has used {@link #use} (item on item / item on target) since the step started. */
    public static final String COND_USED_ON = "USED_ON";
    /** The player has clicked "Talk-to" on the NPC named in {@link Condition#npc} since the step started. */
    public static final String COND_TALKED_TO = "TALKED_TO";

    /** The quest's progress value has reached {@link Condition#level}, or the quest is finished. */
    public static final String COND_QUEST_PROGRESS = "QUEST_PROGRESS";

    /** Like HAS_ITEMS, but the bank (as last seen) counts too; for amounts that cannot be carried at once. */
    public static final String COND_OWNS_ITEMS = "OWNS_ITEMS";
    /** The player has used a bank or deposit box, and closed it again, while the sentence was showing. */
    public static final String COND_BANK_OPENED = "BANK_OPENED";
    /** {@link Condition#level} achievement diary tasks were completed while the sentence was showing. */
    public static final String COND_DIARY_TASK = "DIARY_TASK";
    /** {@link Condition#level} NPCs named {@link Condition#npc} were killed while the sentence was showing. */
    public static final String COND_KILLED = "KILLED";
    /** XP was gained in {@link Condition#skill} while the sentence was showing (e.g. an XP lamp). */
    public static final String COND_XP_GAINED = "XP_GAINED";

    /** None of the cue's required items are carried any more (handed over, placed, used up). */
    public static final String COND_LACKS_ITEMS = "LACKS_ITEMS";
    /** A message box or menu title containing {@link Condition#text} was shown while standing in the area. */
    public static final String COND_MESSAGE = "MESSAGE";
    /** Bit {@link Condition#bit} of player variable {@link Condition#varp} is set, e.g. an achievement diary task. */
    public static final String COND_VARP_BIT = "VARP_BIT";
    /** {@link Condition#skill} has at least {@link Condition#level} experience. */
    public static final String COND_SKILL_XP = "SKILL_XP";
    /** Game variable {@link Condition#varbit} is at least {@link Condition#level}. */
    public static final String COND_VARBIT = "VARBIT";
    /** The object {@link Condition#object} is in view; it must also be one of the cue's targets. */
    public static final String COND_OBJECT_PRESENT = "OBJECT_PRESENT";

    public static final String BANK_WITHDRAW = "WITHDRAW";
    public static final String BANK_DEPOSIT = "DEPOSIT";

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
    /**
     * Optional bank step: WITHDRAW highlights the items to take out (when the bank is open) and
     * DEPOSIT highlights the inventory items to put in. While the bank is closed, banks, bank booths
     * and bank chests nearby are highlighted as targets.
     */
    public String bank;
    /**
     * Optional quest (net.runelite.api.Quest name). While this cue is showing, its targets, items and
     * dialogue come live from Quest Helper's step for the player's current progress in that quest.
     */
    public String guide;
    /** Optional "use item on item / on target" step. */
    public Use use;
    /** Exact chat-menu option texts to highlight when a dialogue choice menu is open. */
    public List<String> dialogOptions;
    /** All conditions must hold for auto-advance. Empty or missing means manual only. */
    public List<Condition> conditions;
    /**
     * True for a stage that only gets the player somewhere (a ladder, a cave). It also counts as done
     * when a stage it leads to is done, so taking another route does not hold the sentence up.
     */
    public boolean onTheWay;
    /** False until the data has been confirmed in game. Informational. */
    public boolean verified;

    // Populated by CueRepository after parse.
    public transient StepId stepId;
    private transient List<Target> allTargets;

    /** Explicit targets plus the use-on target and the bank targets implied by {@link #bank}. */
    public List<Target> allTargets()
    {
        if (allTargets == null)
        {
            List<Target> out = new ArrayList<>();
            if (targets != null) out.addAll(targets);
            if (use != null && use.target != null) out.add(use.target);
            if (bank != null)
            {
                out.add(target(TARGET_NPC, "Banker"));
                out.add(target(TARGET_OBJECT, "Bank booth"));
                out.add(target(TARGET_OBJECT, "Bank chest"));
            }
            allTargets = out;
        }
        return allTargets;
    }

    private static Target target(String type, String name)
    {
        Target t = new Target();
        t.type = type;
        t.name = name;
        return t;
    }

    /** "Use {@link #item} on {@link #withItem} or on {@link #target}". Exactly one of the two is set. */
    public static class Use
    {
        public CueItem item;
        public CueItem withItem;
        public Target target;

        /** Name pair as RuneLite shows it in the menu target, e.g. "Knife -> Logs". */
        public String menuTarget()
        {
            if (item == null || item.name == null) return null;
            String other = withItem != null ? withItem.name : target != null ? target.name : null;
            return other == null ? null : item.name + " -> " + other;
        }
    }

    public static class Target
    {
        /** NPC, OBJECT or GROUND_ITEM. */
        public String type;
        public String name;
        /** When present, matching uses the id instead of the name. */
        public Integer id;
        /** OBJECT only: when set, the object must be within a few tiles of this spot. */
        public Area at;
    }

    public static class CueItem
    {
        public int id;
        public String name;
        public int qty = 1;
        public boolean required = true;
        /** Other item ids that do the same job (other doses, charges, ...). */
        public List<Integer> alt;

        public boolean matches(int itemId)
        {
            return id == itemId || alt != null && alt.contains(itemId);
        }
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
        /** SKILL_LEVEL: minimum real level. QUEST_PROGRESS: minimum quest progress value. */
        public int level;
        /** QUEST_STARTED / QUEST_COMPLETE: net.runelite.api.Quest name, e.g. RUNE_MYSTERIES. */
        public String quest;
        /** TALKED_TO / KILLED: exact NPC name. */
        public String npc;
        /** VARP_BIT: player variable id and bit number. */
        public int varp;
        public int bit;
        /** VARBIT: varbit id. */
        public int varbit;
        /** OBJECT_PRESENT: object id, e.g. a lever in its "up" position. */
        public int object;
        /** MESSAGE: text to look for, ignoring case. */
        public String text;
        /** AT_AREA / MESSAGE: the area to be in, when it differs from the one the cue points at. */
        public Area area;
    }
}
