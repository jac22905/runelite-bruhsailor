package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Quest Helper's "at progress N, do this" tables (quest_guides.json, extracted by tools/cue-gen), so the
 * guide can lead a player through any part of a quest. Has no RuneLite dependency; the live game state
 * comes in through {@link Env}.
 */
public final class QuestGuides
{
    /** The parts of the game state that quest steps depend on. */
    public interface Env
    {
        int varbit(int id);

        int varp(int id);

        /** Carried or worn quantity of the item. */
        int itemCount(int id);

        /** Player position as {x, y, plane}, with instances mapped to their template; null if unknown. */
        int[] position();

        boolean npcPresent(int id);

        boolean objectPresent(int id);
    }

    static final class Quest
    {
        String var;
        int id;
        List<Stage> stages;
    }

    static final class Stage
    {
        int at;
        List<GuideStep> steps;
    }

    static final class GuideStep
    {
        /** Condition for this step, evaluated top to bottom; absent means "otherwise". */
        @com.google.gson.annotations.SerializedName("if")
        JsonArray when;
        String text;
        int[] pt;
        List<Integer> npc;
        List<Integer> obj;
        List<Integer> item;
        List<Cue.CueItem> items;
        List<String> dlg;
        private transient Cue cue;

        Cue cue()
        {
            if (cue == null)
            {
                Cue c = new Cue();
                c.text = text;
                c.items = items;
                c.dialogOptions = dlg;
                if (pt != null)
                {
                    c.area = new Cue.Area();
                    c.area.x = pt[0];
                    c.area.y = pt[1];
                    c.area.plane = pt[2];
                }
                c.targets = new ArrayList<>();
                addTargets(c, Cue.TARGET_NPC, npc);
                addTargets(c, Cue.TARGET_OBJECT, obj);
                addTargets(c, Cue.TARGET_GROUND_ITEM, item);
                cue = c;
            }
            return cue;
        }

        private static void addTargets(Cue c, String type, List<Integer> ids)
        {
            if (ids == null) return;
            for (Integer id : ids)
            {
                Cue.Target t = new Cue.Target();
                t.type = type;
                t.id = id;
                // Doors and ladders share ids, so an object only counts at the step's own spot.
                if (Cue.TARGET_OBJECT.equals(type)) t.at = c.area;
                c.targets.add(t);
            }
        }
    }

    private final Map<String, Quest> quests;
    private final Set<Integer> objectIds = new HashSet<>();
    private final Set<Integer> groundItemIds = new HashSet<>();

    private QuestGuides(Map<String, Quest> quests)
    {
        this.quests = quests;
        for (Quest q : quests.values())
        {
            for (Stage s : q.stages)
            {
                for (GuideStep g : s.steps)
                {
                    if (g.obj != null) objectIds.addAll(g.obj);
                    if (g.item != null) groundItemIds.addAll(g.item);
                    if (g.when != null) collectObjects(g.when);
                }
            }
        }
    }

    public static QuestGuides loadBundled(Gson gson)
    {
        try (InputStream in = QuestGuides.class.getResourceAsStream("/quest_guides.json"))
        {
            if (in == null) throw new IllegalStateException("quest_guides.json missing");
            try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8))
            {
                Map<String, Quest> m = gson.fromJson(r, new TypeToken<Map<String, Quest>>() { }.getType());
                return new QuestGuides(m);
            }
        }
        catch (IOException e)
        {
            throw new IllegalStateException("Could not read quest_guides.json", e);
        }
    }

    public static QuestGuides empty()
    {
        return new QuestGuides(Collections.emptyMap());
    }

    public boolean has(String quest)
    {
        return quests.containsKey(quest);
    }

    Set<Integer> objectIds()
    {
        return objectIds;
    }

    Set<Integer> groundItemIds()
    {
        return groundItemIds;
    }

    /** The quest's progress value, or -1 when there is no table for it. */
    public int progress(String quest, Env env)
    {
        Quest q = quests.get(quest);
        if (q == null) return -1;
        return "varbit".equals(q.var) ? env.varbit(q.id) : env.varp(q.id);
    }

    /** What to do now in the quest, or null when there is no usable step. */
    public Cue current(String quest, Env env)
    {
        Quest q = quests.get(quest);
        if (q == null) return null;
        int value = progress(quest, env);
        Stage stage = null;
        for (Stage s : q.stages)
        {
            if (s.at <= value) stage = s; // stages are sorted
        }
        if (stage == null) return null;
        for (GuideStep g : stage.steps)
        {
            if (g.when == null || holds(g.when, env)) return g.cue();
        }
        return null;
    }

    // ---------------------------------------------------------------- conditions: ["op", args...]

    static boolean holds(JsonArray c, Env env)
    {
        switch (c.get(0).getAsString())
        {
            case "and":
                return count(c, env) == c.size() - 1;
            case "or":
                return count(c, env) > 0;
            case "not":
            case "nor":
                return count(c, env) == 0;
            case "nand":
                return count(c, env) < c.size() - 1;
            case "vb":
                return compare(env.varbit(c.get(1).getAsInt()), c.get(2).getAsString(), c.get(3).getAsInt());
            case "vp":
                return compare(env.varp(c.get(1).getAsInt()), c.get(2).getAsString(), c.get(3).getAsInt());
            case "bit":
            {
                int id = c.get(2).getAsInt();
                int v = "vb".equals(c.get(1).getAsString()) ? env.varbit(id) : env.varp(id);
                return ((v >> c.get(3).getAsInt()) & 1) == 1 == c.get(4).getAsBoolean();
            }
            case "item":
            {
                int n = 0;
                for (JsonElement id : c.get(1).getAsJsonArray()) n += env.itemCount(id.getAsInt());
                return n >= c.get(2).getAsInt();
            }
            case "zone":
                return inZone(c.get(1).getAsJsonArray(), env.position());
            case "npc":
                for (JsonElement id : c.get(1).getAsJsonArray())
                {
                    if (env.npcPresent(id.getAsInt())) return true;
                }
                return false;
            case "obj":
                for (JsonElement id : c.get(1).getAsJsonArray())
                {
                    if (env.objectPresent(id.getAsInt())) return true;
                }
                return false;
            default:
                return false;
        }
    }

    private static int count(JsonArray c, Env env)
    {
        int n = 0;
        for (int i = 1; i < c.size(); i++)
        {
            if (holds(c.get(i).getAsJsonArray(), env)) n++;
        }
        return n;
    }

    private static boolean compare(int v, String op, int want)
    {
        switch (op)
        {
            case ">=": return v >= want;
            case ">": return v > want;
            case "<=": return v <= want;
            case "<": return v < want;
            case "!=": return v != want;
            default: return v == want;
        }
    }

    private static boolean inZone(JsonArray boxes, int[] p)
    {
        if (p == null) return false;
        for (JsonElement e : boxes)
        {
            JsonArray z = e.getAsJsonArray();
            if (p[0] >= z.get(0).getAsInt() && p[1] >= z.get(1).getAsInt()
                && p[0] <= z.get(2).getAsInt() && p[1] <= z.get(3).getAsInt()
                && p[2] >= z.get(4).getAsInt() && p[2] <= z.get(5).getAsInt())
            {
                return true;
            }
        }
        return false;
    }

    private void collectObjects(JsonArray c)
    {
        if ("obj".equals(c.get(0).getAsString()))
        {
            for (JsonElement id : c.get(1).getAsJsonArray()) objectIds.add(id.getAsInt());
            return;
        }
        for (int i = 1; i < c.size(); i++)
        {
            JsonElement e = c.get(i);
            if (e.isJsonArray() && e.getAsJsonArray().size() > 0 && e.getAsJsonArray().get(0).isJsonPrimitive()
                && e.getAsJsonArray().get(0).getAsJsonPrimitive().isString())
            {
                collectObjects(e.getAsJsonArray());
            }
        }
    }
}
