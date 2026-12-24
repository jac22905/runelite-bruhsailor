package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import com.bruhsailor.plugin.model.Step;
import com.google.gson.Gson;
import net.runelite.api.Quest;
import net.runelite.api.Skill;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** Guards the bundled cues.json: every cue must point at a real sentence and use valid values. */
public class CueRepositoryTest
{
    private static final Set<String> TARGET_TYPES = new HashSet<>(Arrays.asList(
        Cue.TARGET_NPC, Cue.TARGET_OBJECT, Cue.TARGET_GROUND_ITEM));
    private static final Set<String> CONDITION_TYPES = new HashSet<>(Arrays.asList(
        Cue.COND_HAS_ITEMS, Cue.COND_AT_AREA, Cue.COND_SKILL_LEVEL,
        Cue.COND_QUEST_STARTED, Cue.COND_QUEST_COMPLETE,
        Cue.COND_BANK_HAS_ITEMS, Cue.COND_USED_ON, Cue.COND_TALKED_TO, Cue.COND_QUEST_PROGRESS,
        Cue.COND_OWNS_ITEMS, Cue.COND_BANK_OPENED, Cue.COND_DIARY_TASK, Cue.COND_KILLED, Cue.COND_XP_GAINED,
        Cue.COND_LACKS_ITEMS, Cue.COND_MESSAGE, Cue.COND_OBJECT_PRESENT,
        Cue.COND_VARP_BIT, Cue.COND_VARBIT, Cue.COND_SKILL_XP));

    private GuideRepository guide;
    private CueRepository cues;

    @Before
    public void setUp()
    {
        Gson gson = new Gson();
        guide = GuideRepository.loadBundled(gson);
        cues = CueRepository.loadBundled(gson);
    }

    /** A "buy" line must lead to a shopkeeper, not to the middle of the town the shop is in. */
    @Test
    public void shoppingNeverPointsAtATownCentre()
    {
        for (Cue c : cues.all())
        {
            boolean townOnly = c.area != null && c.area.radius >= 15 && (c.targets == null || c.targets.isEmpty());
            assertFalse(c.step + ": " + c.text, c.text != null && c.text.startsWith("Buy") && townOnly);
        }
    }

    @Test
    public void bundledCuesLoad()
    {
        assertFalse("cues.json should not be empty", cues.all().isEmpty());
    }

    @Test
    public void everyCueMatchesExactlyOneSentenceInItsStep()
    {
        for (Cue c : cues.all())
        {
            Step step = guide.findById(c.stepId).orElse(null);
            assertNotNull("cue references unknown step " + c.step, step);
            int n = SentenceIndex.countMatches(SentenceIndex.of(step), c.match);
            assertEquals("cue '" + c.match + "' in " + c.step + " must match exactly one sentence", 1, n);
        }
    }

    @Test
    public void targetsAreWellFormed()
    {
        for (Cue c : cues.all())
        {
            if (c.targets == null) continue;
            for (Cue.Target t : c.targets)
            {
                assertTrue("bad target type " + t.type + " in " + c.step, TARGET_TYPES.contains(t.type));
                assertTrue("target needs a name or id in " + c.step, t.name != null || t.id != null);
            }
        }
    }

    @Test
    public void dialogOptionsAreNotBlank()
    {
        for (Cue c : cues.all())
        {
            if (c.dialogOptions == null) continue;
            assertFalse("empty dialogOptions in " + c.step, c.dialogOptions.isEmpty());
            for (String o : c.dialogOptions)
            {
                assertTrue("blank dialog option in " + c.step, o != null && !o.trim().isEmpty());
            }
        }
    }

    @Test
    public void itemsHaveIdsAndPositiveQuantities()
    {
        for (Cue c : cues.all())
        {
            if (c.items == null) continue;
            for (Cue.CueItem i : c.items)
            {
                assertTrue("item id missing in " + c.step, i.id > 0);
                assertTrue("item qty must be positive in " + c.step, i.qty > 0);
            }
        }
    }

    @Test
    public void conditionsAreValidAndHaveTheirInputs()
    {
        for (Cue c : cues.all())
        {
            if (c.conditions == null) continue;
            for (Cue.Condition cond : c.conditions)
            {
                assertTrue("bad condition type " + cond.type + " in " + c.step, CONDITION_TYPES.contains(cond.type));
                switch (cond.type)
                {
                    case Cue.COND_HAS_ITEMS:
                        assertNotNull("HAS_ITEMS needs items in " + c.step, c.items);
                        assertTrue("HAS_ITEMS needs a required item in " + c.step,
                            c.items.stream().anyMatch(i -> i.required));
                        break;
                    case Cue.COND_BANK_HAS_ITEMS:
                        assertNotNull("BANK_HAS_ITEMS needs items in " + c.step, c.items);
                        assertTrue("BANK_HAS_ITEMS needs a required item in " + c.step,
                            c.items.stream().anyMatch(i -> i.required));
                        break;
                    case Cue.COND_USED_ON:
                        assertNotNull("USED_ON needs a use block in " + c.step, c.use);
                        assertNotNull("USED_ON needs named items/target in " + c.step, c.use.menuTarget());
                        break;
                    case Cue.COND_LACKS_ITEMS:
                        assertNotNull("LACKS_ITEMS needs items in " + c.step, c.items);
                        assertTrue("LACKS_ITEMS needs a required item in " + c.step,
                            c.items.stream().anyMatch(i -> i.required));
                        break;
                    case Cue.COND_VARP_BIT:
                        assertTrue("VARP_BIT needs a varp and a bit in " + c.step,
                            cond.varp > 0 && cond.bit >= 0 && cond.bit < 32);
                        break;
                    case Cue.COND_VARBIT:
                        assertTrue("VARBIT needs a varbit in " + c.step, cond.varbit > 0);
                        break;
                    case Cue.COND_OBJECT_PRESENT:
                        assertTrue("OBJECT_PRESENT must be a target in " + c.step,
                            c.targets.stream().anyMatch(t -> t.id != null && t.id == cond.object));
                        break;
                    case Cue.COND_MESSAGE:
                        assertNotNull("MESSAGE needs text in " + c.step, cond.text);
                        break;
                    case Cue.COND_OWNS_ITEMS:
                        assertNotNull("OWNS_ITEMS needs items in " + c.step, c.items);
                        assertTrue("OWNS_ITEMS needs a required item in " + c.step,
                            c.items.stream().anyMatch(i -> i.required));
                        break;
                    case Cue.COND_DIARY_TASK:
                        assertTrue("DIARY_TASK needs a count in " + c.step, cond.level > 0);
                        break;
                    case Cue.COND_KILLED:
                        assertNotNull("KILLED needs npc in " + c.step, cond.npc);
                        assertTrue("KILLED needs a count in " + c.step, cond.level > 0);
                        break;
                    case Cue.COND_SKILL_XP:
                        assertTrue("SKILL_XP needs an amount in " + c.step, cond.level > 0);
                        Skill.valueOf(cond.skill);
                        break;
                    case Cue.COND_XP_GAINED:
                        Skill.valueOf(cond.skill);
                        break;
                    case Cue.COND_TALKED_TO:
                        assertNotNull("TALKED_TO needs npc in " + c.step, cond.npc);
                        break;
                    case Cue.COND_AT_AREA:
                        assertTrue("AT_AREA needs an area in " + c.step, c.area != null || cond.area != null);
                        break;
                    case Cue.COND_SKILL_LEVEL:
                        Skill.valueOf(cond.skill);
                        assertTrue(cond.level > 0);
                        break;
                    case Cue.COND_QUEST_STARTED:
                    case Cue.COND_QUEST_COMPLETE:
                        Quest.valueOf(cond.quest);
                        break;
                    default:
                        break;
                }
            }
        }
    }

    @Test
    public void bankAndUseBlocksAreWellFormed()
    {
        for (Cue c : cues.all())
        {
            if (c.bank != null)
            {
                assertTrue("bad bank mode in " + c.step,
                    Cue.BANK_WITHDRAW.equals(c.bank) || Cue.BANK_DEPOSIT.equals(c.bank));
                assertNotNull("bank cue needs items in " + c.step, c.items);
            }
            if (c.use != null)
            {
                assertNotNull("use needs an item in " + c.step, c.use.item);
                assertTrue("use needs an item id in " + c.step, c.use.item.id > 0);
                assertTrue("use needs exactly one of withItem/target in " + c.step,
                    (c.use.withItem != null) != (c.use.target != null));
                if (c.use.withItem != null)
                {
                    assertTrue("withItem needs an id in " + c.step, c.use.withItem.id > 0);
                }
            }
        }
    }

    @Test
    public void questGuidesExistForEveryCueThatNeedsOne()
    {
        QuestGuides guides = QuestGuides.loadBundled(new Gson());
        for (Cue c : cues.all())
        {
            if (c.guide != null)
            {
                assertTrue("no quest guide " + c.guide + " for " + c.step, guides.has(c.guide));
                Quest.valueOf(c.guide);
            }
            if (c.conditions == null) continue;
            for (Cue.Condition cond : c.conditions)
            {
                if (Cue.COND_QUEST_PROGRESS.equals(cond.type))
                {
                    assertTrue("no quest guide " + cond.quest + " for " + c.step, guides.has(cond.quest));
                    assertTrue("progress must be above 0 in " + c.step, cond.level > 0);
                }
            }
        }
    }

    /** An instruction listed as a note would be skipped without the player ever seeing it. */
    @Test
    public void noSentenceIsBothCueAndNote()
    {
        for (Cue c : cues.all())
        {
            Step step = guide.findById(c.stepId).orElse(null);
            for (SentenceIndex.Sentence s : SentenceIndex.of(step))
            {
                if (SentenceIndex.matches(s, c.match))
                {
                    assertFalse("cue is also a note in " + c.step + ": " + c.match, cues.isNote(c.stepId, s));
                }
            }
        }
    }

    @Test
    public void cuesForUnknownStepIsEmpty()
    {
        List<Cue> none = cues.cuesFor(StepId.of(99, 99, 99));
        assertTrue(none.isEmpty());
    }
}
