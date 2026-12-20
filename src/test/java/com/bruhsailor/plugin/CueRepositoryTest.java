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
        Cue.COND_QUEST_STARTED, Cue.COND_QUEST_COMPLETE));

    private GuideRepository guide;
    private CueRepository cues;

    @Before
    public void setUp()
    {
        Gson gson = new Gson();
        guide = GuideRepository.loadBundled(gson);
        cues = CueRepository.loadBundled(gson);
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
                    case Cue.COND_AT_AREA:
                        assertNotNull("AT_AREA needs an area in " + c.step, c.area);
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
    public void cuesForUnknownStepIsEmpty()
    {
        List<Cue> none = cues.cuesFor(StepId.of(99, 99, 99));
        assertTrue(none.isEmpty());
    }
}
