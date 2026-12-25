package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import com.bruhsailor.plugin.model.Step;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Item;
import net.runelite.api.ItemContainer;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.Tile;
import net.runelite.api.TileItem;
import net.runelite.api.TileObject;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.widgets.Widget;
import net.runelite.api.events.ClientTick;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.DecorativeObjectDespawned;
import net.runelite.api.events.DecorativeObjectSpawned;
import net.runelite.api.events.GroundObjectDespawned;
import net.runelite.api.events.GroundObjectSpawned;
import net.runelite.api.events.WallObjectDespawned;
import net.runelite.api.events.WallObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.MenuOptionClicked;
import net.runelite.api.events.ItemDespawned;
import net.runelite.api.events.ItemSpawned;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.eventbus.EventBus;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.PluginMessage;
import net.runelite.client.game.ItemManager;
import net.runelite.client.ui.overlay.worldmap.WorldMapPoint;
import net.runelite.client.ui.overlay.worldmap.WorldMapPointManager;
import net.runelite.client.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.swing.SwingUtilities;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Turns the guide's current sentence into in-game guidance.
 *
 * <p>Threading: {@link GuideStateChanged} is handled on whatever thread posted it (the Swing
 * thread for panel clicks) and only publishes an immutable snapshot ({@link Active}). Everything
 * that touches the game runs on the client thread (game ticks, spawn events). Auto-advance hands
 * state changes back to the Swing thread, matching how the panel mutates state.
 */
public class CueService
{
    private static final Logger log = LoggerFactory.getLogger(CueService.class);

    /** Raw container id of the player inventory. */
    private static final int INVENTORY_CONTAINER_ID = 93;
    private static final int EQUIPMENT_CONTAINER_ID = 94;
    private static final int BANK_CONTAINER_ID = 95;
    /** Large objects are listed by a corner tile but located by their centre. */
    private static final int OBJECT_TOLERANCE = 3;
    private static final int MAX_MESSAGES = 100;

    /** Plugin-message namespace used by the Shortest Path plugin. */
    private static final String SHORTEST_PATH_NAMESPACE = "shortestpath";

    /** The cue currently being shown, plus where it sits in the guide. */
    static final class Active
    {
        final StepId step;
        /** Bullet index, or -1 when the sentence has no checkbox (then the whole step completes). */
        final int bulletIdx;
        /** The stage being shown now. */
        final Cue stage;
        /** What to highlight: the stage itself, or the live quest step when the stage follows a quest. */
        final Cue cue;
        final String sentenceText;
        /** All stages of this sentence in order (one entry when the sentence has a single cue). */
        final List<Cue> stages;

        Active(StepId step, int bulletIdx, Cue stage, Cue cue, String sentenceText, List<Cue> stages)
        {
            this.stage = stage;
            this.step = step;
            this.bulletIdx = bulletIdx;
            this.cue = cue;
            this.sentenceText = sentenceText;
            this.stages = stages;
        }

        String key()
        {
            return step + "#" + bulletIdx;
        }

        String displayText()
        {
            return stage.text != null && !stage.text.isEmpty() ? stage.text : sentenceText;
        }
    }

    private final Client client;
    private final ClientThread clientThread;
    private final ItemManager itemManager;
    private final WorldMapPointManager worldMapPointManager;
    private final GuideRepository repo;
    private final GuideStateService state;
    private final CueRepository cues;
    private final QuestGuides guides;
    private final CueConfig config;
    private final EventBus bus;

    private volatile Active active;

    // Spawn tracking (client thread writes; overlays read on the client/render thread).
    private final Set<NPC> npcs = ConcurrentHashMap.newKeySet();
    private final Map<TileItem, Tile> groundItems = new ConcurrentHashMap<>();
    private final Set<TileObject> objects = ConcurrentHashMap.newKeySet();

    private final Map<Integer, String> itemNames = new ConcurrentHashMap<>();
    private final Map<Integer, Boolean> objectWanted = new ConcurrentHashMap<>();
    private final Map<Integer, String> objectNames = new ConcurrentHashMap<>();
    private final List<Cue.Target> allGroundTargets = new ArrayList<>();
    private final List<Cue.Target> allObjectTargets = new ArrayList<>();

    // Auto-advance bookkeeping.
    private final Set<String> autoDone = ConcurrentHashMap.newKeySet();
    private final Set<String> suppressed = ConcurrentHashMap.newKeySet();
    private volatile StepId lastStep;

    /** Menu actions seen since the step started (normalised), for USED_ON / TALKED_TO conditions. */
    private final Set<String> usedOn = ConcurrentHashMap.newKeySet();
    private final Set<String> talkedTo = ConcurrentHashMap.newKeySet();
    /** Stages the player marked done with the hotkey since the step started. */
    private final Set<Cue> stagesMarkedDone = ConcurrentHashMap.newKeySet();
    // What happened while the current sentence was showing (client thread only, except clear()).
    private volatile String watchedSentence;
    private volatile boolean bankOpened;
    private volatile int diaryTasks;
    private final Map<String, Integer> kills = new ConcurrentHashMap<>();
    private final List<SeenMessage> messages = new ArrayList<>();
    private final Map<Skill, Integer> xpAtStart = new ConcurrentHashMap<>();
    private final Map<String, Cue> plainCues = new ConcurrentHashMap<>();

    // Marker bookkeeping (client thread only).
    private String mapKey;
    private String pathKey;
    private WorldMapPoint mapPoint;

    /** Where the current cue points; read by the arrow overlays. Null when there is nothing to point at. */
    static final class Target
    {
        final NPC npc;
        final WorldPoint point;

        Target(NPC npc, WorldPoint point)
        {
            this.npc = npc;
            this.point = point;
        }

        WorldPoint location()
        {
            return npc != null ? npc.getWorldLocation() : point;
        }
    }

    private volatile Target target;
    private volatile String floorHint;

    public CueService(Client client, ClientThread clientThread, ItemManager itemManager,
                      WorldMapPointManager worldMapPointManager, GuideRepository repo,
                      GuideStateService state, CueRepository cues, QuestGuides guides,
                      CueConfig config, EventBus bus)
    {
        this.client = client;
        this.clientThread = clientThread;
        this.itemManager = itemManager;
        this.worldMapPointManager = worldMapPointManager;
        this.repo = repo;
        this.state = state;
        this.cues = cues;
        this.guides = guides;
        this.config = config;
        this.bus = bus;

        for (Cue c : cues.all())
        {
            for (Cue.Target t : c.allTargets())
            {
                if (Cue.TARGET_GROUND_ITEM.equals(t.type)) allGroundTargets.add(t);
                else if (Cue.TARGET_OBJECT.equals(t.type)) allObjectTargets.add(t);
            }
        }
    }

    public void start()
    {
        bus.register(this);
        recompute();
    }

    public void stop()
    {
        bus.unregister(this);
        active = null;
        clientThread.invokeLater(() ->
        {
            applyMarkers(null, null, null);
            npcs.clear();
            groundItems.clear();
            objects.clear();
        });
    }

    // ---------------------------------------------------------------- state -> active cue

    @Subscribe
    public void onGuideStateChanged(GuideStateChanged e)
    {
        recompute();
    }

    /** Picks the first un-ticked sentence in the current step that has a cue. */
    private void recompute()
    {
        StepId cur = state.getCurrent();
        if (cur != null && !cur.equals(lastStep))
        {
            suppressed.clear();
            autoDone.clear();
            usedOn.clear();
            talkedTo.clear();
            stagesMarkedDone.clear();
            lastStep = cur;
        }
        noteManualUndos();

        Active prev = active;
        Active next = null;
        if (cur != null && !state.isComplete(cur))
        {
            List<Cue> list = cues.cuesFor(cur);
            Step step = repo.findById(cur).orElse(null);
            if (step != null)
            {
                for (SentenceIndex.Sentence s : SentenceIndex.of(step))
                {
                    if (s.bulletIdx >= 0 && state.isBulletComplete(cur, s.bulletIdx)) continue;
                    List<Cue> stages = new ArrayList<>();
                    for (Cue c : list)
                    {
                        if (SentenceIndex.matches(s, c.match)) stages.add(c);
                    }
                    // Never pass over a line just because it has no cue: show its text until it is ticked.
                    if (stages.isEmpty() && s.bulletIdx >= 0 && !cues.isNote(cur, s))
                    {
                        stages.add(plainCue(cur + "#" + s.bulletIdx, s.text));
                    }
                    if (!stages.isEmpty())
                    {
                        next = new Active(cur, s.bulletIdx, stages.get(0), stages.get(0), s.text, stages);
                        break;
                    }
                }
            }
        }
        active = next;

        if (next == null && prev != null && prev.step.equals(cur) && config.autoAdvance() && justFinished(prev))
        {
            SwingUtilities.invokeLater(() ->
            {
                if (cur.equals(state.getCurrent()))
                {
                    state.setComplete(cur, true);
                    state.next();
                }
            });
        }
    }

    /** Text-only cue for a line without one; the same object each time, as stages are tracked by identity. */
    private Cue plainCue(String key, String text)
    {
        return plainCues.computeIfAbsent(key, k ->
        {
            Cue c = new Cue();
            c.text = text;
            return c;
        });
    }

    /** True when the last cued sentence of the step has just been ticked, so the step is finished. */
    private boolean justFinished(Active last)
    {
        return last.bulletIdx >= 0
            ? !state.isComplete(last.step) && state.isBulletComplete(last.step, last.bulletIdx)
            : state.isComplete(last.step) && autoDone.contains(last.key());
    }

    /** Hotkey: marks the stage being shown as done, and ticks the sentence once no stage is left. */
    void completeCurrent()
    {
        clientThread.invokeLater(() ->
        {
            Active a = active;
            if (a != null && config.enabled() && client.getGameState() == GameState.LOGGED_IN)
            {
                stagesMarkedDone.add(a.stage);
                if (allStagesDone(a))
                {
                    advance(a);
                }
            }
        });
    }

    /** If the user un-ticks a sentence we auto-ticked, stop auto-advancing it until the step changes. */
    private void noteManualUndos()
    {
        for (String key : new ArrayList<>(autoDone))
        {
            int hash = key.lastIndexOf('#');
            try
            {
                StepId id = StepId.parse(key.substring(0, hash));
                int idx = Integer.parseInt(key.substring(hash + 1));
                boolean stillDone = idx >= 0 ? state.isBulletComplete(id, idx) : state.isComplete(id);
                if (!stillDone)
                {
                    autoDone.remove(key);
                    suppressed.add(key);
                    stagesMarkedDone.clear();
                }
            }
            catch (RuntimeException ex)
            {
                autoDone.remove(key);
            }
        }
    }

    Active active()
    {
        return active;
    }

    Target target()
    {
        return target;
    }

    /** "Go up a floor" style hint when the target is on a different plane, else null. */
    String floorHint()
    {
        return floorHint;
    }

    // ---------------------------------------------------------------- spawn tracking

    @Subscribe
    public void onNpcSpawned(NpcSpawned e)
    {
        npcs.add(e.getNpc());
    }

    @Subscribe
    public void onNpcDespawned(NpcDespawned e)
    {
        npcs.remove(e.getNpc());
    }

    @Subscribe
    public void onItemSpawned(ItemSpawned e)
    {
        TileItem item = e.getItem();
        if (guides.groundItemIds().contains(item.getId()))
        {
            groundItems.put(item, e.getTile());
            return;
        }
        for (Cue.Target t : allGroundTargets)
        {
            if (matchesItem(t, item.getId()))
            {
                groundItems.put(item, e.getTile());
                return;
            }
        }
    }

    @Subscribe
    public void onItemDespawned(ItemDespawned e)
    {
        groundItems.remove(e.getItem());
    }

    @Subscribe
    public void onGameObjectSpawned(GameObjectSpawned e)
    {
        track(e.getGameObject());
    }

    @Subscribe
    public void onGameObjectDespawned(GameObjectDespawned e)
    {
        objects.remove(e.getGameObject());
    }

    // Doors and wall levers, wall decorations, and floor objects are separate kinds with their own events.

    @Subscribe
    public void onWallObjectSpawned(WallObjectSpawned e)
    {
        track(e.getWallObject());
    }

    @Subscribe
    public void onWallObjectDespawned(WallObjectDespawned e)
    {
        objects.remove(e.getWallObject());
    }

    @Subscribe
    public void onDecorativeObjectSpawned(DecorativeObjectSpawned e)
    {
        track(e.getDecorativeObject());
    }

    @Subscribe
    public void onDecorativeObjectDespawned(DecorativeObjectDespawned e)
    {
        objects.remove(e.getDecorativeObject());
    }

    @Subscribe
    public void onGroundObjectSpawned(GroundObjectSpawned e)
    {
        track(e.getGroundObject());
    }

    @Subscribe
    public void onGroundObjectDespawned(GroundObjectDespawned e)
    {
        objects.remove(e.getGroundObject());
    }

    /** Remembers an object if any cue or quest guide could point at it. */
    private void track(TileObject o)
    {
        // Thousands of objects spawn with each area, mostly the same few hundred ids.
        if (objectWanted.computeIfAbsent(o.getId(), this::isWantedObject)) objects.add(o);
    }

    private boolean isWantedObject(int id)
    {
        if (guides.objectIds().contains(id)) return true;
        for (Cue.Target t : allObjectTargets)
        {
            if (matchesObjectId(t, id)) return true;
        }
        return false;
    }

    @Subscribe
    public void onGameStateChanged(GameStateChanged e)
    {
        GameState gs = e.getGameState();
        if (gs == GameState.LOGIN_SCREEN || gs == GameState.HOPPING)
        {
            // Not on LOADING: NPCs still in view after an area loads do not spawn again.
            npcs.clear();
        }
        if (gs == GameState.LOADING || gs == GameState.LOGIN_SCREEN || gs == GameState.HOPPING)
        {
            groundItems.clear();
            objects.clear();
        }
    }

    // ---------------------------------------------------------------- matching helpers

    Collection<NPC> npcs()
    {
        return npcs;
    }

    Map<TileItem, Tile> groundItems()
    {
        return groundItems;
    }

    Collection<TileObject> objects()
    {
        return objects;
    }

    boolean matchesNpc(Cue.Target t, NPC npc)
    {
        if (!Cue.TARGET_NPC.equals(t.type)) return false;
        // Many quest NPCs swap ids as the quest progresses, so an id is a hint and the name still counts.
        if (t.id != null && npc.getId() == t.id) return true;
        String name = npc.getName();
        return name != null && t.name != null && Text.removeTags(name).equalsIgnoreCase(t.name);
    }

    boolean matchesItem(Cue.Target t, int itemId)
    {
        if (!Cue.TARGET_GROUND_ITEM.equals(t.type)) return false;
        if (t.id != null) return itemId == t.id;
        if (t.name == null) return false;
        String name = itemNames.computeIfAbsent(itemId, id -> itemManager.getItemComposition(id).getName());
        return t.name.equalsIgnoreCase(name);
    }

    boolean matchesObjectId(Cue.Target t, int objectId)
    {
        if (!Cue.TARGET_OBJECT.equals(t.type)) return false;
        if (t.id != null) return objectId == t.id;
        if (t.name == null) return false;
        String name = objectNames.computeIfAbsent(objectId, id ->
        {
            net.runelite.api.ObjectComposition def = client.getObjectDefinition(id);
            return def == null ? "" : def.getName();
        });
        return t.name.equalsIgnoreCase(name);
    }

    boolean matchesObject(Cue.Target t, TileObject o)
    {
        if (!matchesObjectId(t, o.getId())) return false;
        if (t.at == null) return true;
        WorldPoint w = WorldPoint.fromLocalInstance(client, o.getLocalLocation(), o.getPlane());
        return w != null && w.getPlane() == t.at.plane
            && Math.max(Math.abs(w.getX() - t.at.x), Math.abs(w.getY() - t.at.y)) <= OBJECT_TOLERANCE;
    }

    /** A guide location as it exists in the loaded scene (instanced areas are copies placed elsewhere). */
    WorldPoint toScene(Cue.Area a)
    {
        WorldPoint wp = new WorldPoint(a.x, a.y, a.plane);
        for (WorldPoint inScene : WorldPoint.toLocalInstance(client, wp))
        {
            return inScene;
        }
        return wp;
    }

    // ---------------------------------------------------------------- dialogue options

    /** Widget group of the "Select an Option" chat menu, and the child holding the option rows. */
    private static final int DIALOG_OPTIONS_GROUP = 219;
    private static final int DIALOG_OPTIONS_CHILD = 1;
    /** Widget groups of the NPC and player chat boxes; child 4 is the speaker's name in both. */
    private static final int DIALOG_NPC_GROUP = 231;
    private static final int DIALOG_PLAYER_GROUP = 217;
    private static final int DIALOG_NPC_NAME_CHILD = 4;
    private static final int MESSAGE_BOX_GROUP = 229;
    private static final int MESSAGE_BOX_TEXT_CHILD = 3;
    private static final int BANK_GROUP = 12;
    private static final int DEPOSIT_BOX_GROUP = 192;

    /** Turns the correct dialogue option's text a different color, as Quest Helper does. */
    @Subscribe
    public void onClientTick(ClientTick tick)
    {
        Active a = active;
        if (a == null || !config.enabled() || !config.highlightDialog()
            || a.cue.dialogOptions == null || a.cue.dialogOptions.isEmpty()
            || client.getGameState() != GameState.LOGGED_IN)
        {
            return;
        }
        Widget options = client.getWidget(DIALOG_OPTIONS_GROUP, DIALOG_OPTIONS_CHILD);
        if (options == null || options.isHidden())
        {
            return;
        }
        Widget[] rows = options.getChildren();
        if (rows == null)
        {
            return;
        }
        int rgb = config.dialogColor().getRGB() & 0xFFFFFF;
        for (Widget row : rows)
        {
            if (row == null || row.isHidden() || row.getText() == null)
            {
                continue;
            }
            String text = Text.removeTags(row.getText()).trim();
            for (String wanted : a.cue.dialogOptions)
            {
                if (text.equalsIgnoreCase(wanted.trim()))
                {
                    row.setTextColor(rgb);
                    break;
                }
            }
        }
    }

    // ---------------------------------------------------------------- per-tick work (client thread)

    @Subscribe
    public void onGameTick(GameTick tick)
    {
        Active a = active;
        if (!config.enabled() || a == null || client.getGameState() != GameState.LOGGED_IN)
        {
            applyMarkers(null, null, null);
            return;
        }

        watchSentence(a);
        noteNpcDialogue();
        noteMessageBoxes();
        a = pickStage(a);
        saveStages(a);
        locateTarget(a);

        if (config.autoAdvance() && !suppressed.contains(a.key()) && allStagesDone(a))
        {
            advance(a);
        }
    }

    /** Starts counting afresh whenever a different sentence comes up. */
    private void watchSentence(Active a)
    {
        if (!a.key().equals(watchedSentence))
        {
            watchedSentence = a.key();
            bankOpened = false;
            diaryTasks = 0;
            kills.clear();
            messages.clear();
            xpAtStart.clear();
            talkedTo.clear();
            usedOn.clear();
            for (int i : StageProgress.decode(state.savedStages(), a.key(), a.stages.size()))
            {
                stagesMarkedDone.add(a.stages.get(i));
            }
        }
        // Everyone has Hitpoints XP, so 0 there means the stats have not loaded yet.
        if (xpAtStart.getOrDefault(Skill.HITPOINTS, 0) == 0)
        {
            for (Skill skill : Skill.values())
            {
                xpAtStart.put(skill, client.getSkillExperience(skill));
            }
        }
        if (bankIsOpen()) bankOpened = true;
    }

    /** Keeps the finished parts of the current sentence across restarts. Writes only when they change. */
    private void saveStages(Active a)
    {
        TreeSet<Integer> done = new TreeSet<>();
        // Once the sentence is ticked there is nothing left to remember (and un-ticking it should start over).
        if (!autoDone.contains(a.key()))
        {
            for (int i = 0; i < a.stages.size(); i++)
            {
                if (stagesMarkedDone.contains(a.stages.get(i))) done.add(i);
            }
        }
        String text = StageProgress.encode(a.key(), a.stages.size(), done);
        String saved = state.savedStages();
        if (!text.equals(saved == null ? "" : saved)) state.saveStages(text);
    }

    /** Called before the guide state is re-read from another profile, so nothing carries over. */
    void forgetProgress()
    {
        active = null;
        lastStep = null;
        watchedSentence = null;
        autoDone.clear();
        suppressed.clear();
        stagesMarkedDone.clear();
    }

    private boolean bankIsOpen()
    {
        return isOpen(BANK_GROUP, 1) || isOpen(DEPOSIT_BOX_GROUP, 1);
    }

    @Subscribe
    public void onActorDeath(ActorDeath e)
    {
        Player me = client.getLocalPlayer();
        if (me == null || !(e.getActor() instanceof NPC)) return;
        NPC npc = (NPC) e.getActor();
        if (npc.getName() == null || (me.getInteracting() != npc && npc.getInteracting() != me)) return;
        kills.merge(SentenceIndex.normalize(Text.removeTags(npc.getName())), 1, Integer::sum);
    }

    private static final class SeenMessage
    {
        private final String text;
        private final WorldPoint at;

        private SeenMessage(String text, WorldPoint at)
        {
            this.text = text;
            this.at = at;
        }
    }

    /** Reads the plain message box and the title of the option menu, e.g. "You turn the valve to the right." */
    private void noteMessageBoxes()
    {
        Widget box = client.getWidget(MESSAGE_BOX_GROUP, MESSAGE_BOX_TEXT_CHILD);
        if (box != null && !box.isHidden()) noteMessage(box.getText());
        Widget options = client.getWidget(DIALOG_OPTIONS_GROUP, DIALOG_OPTIONS_CHILD);
        Widget title = options == null || options.isHidden() ? null : options.getChild(0);
        if (title != null) noteMessage(title.getText());
    }

    private void noteMessage(String raw)
    {
        Player me = client.getLocalPlayer();
        if (raw == null || raw.isEmpty() || me == null) return;
        String text = Text.removeTags(raw.replace("<br>", " ")).toLowerCase();
        WorldPoint at = whereIs(me);
        for (SeenMessage m : messages)
        {
            if (m.text.equals(text) && m.at.equals(at)) return;
        }
        if (messages.size() >= MAX_MESSAGES) messages.remove(0);
        messages.add(new SeenMessage(text, at));
    }

    private boolean sawMessage(Cue.Condition c, Cue.Area area)
    {
        if (c.text == null) return false;
        for (SeenMessage m : messages)
        {
            if (m.text.contains(c.text.toLowerCase()) && (area == null || inArea(m.at, area))) return true;
        }
        return false;
    }

    /** The player's spot on the real map, also when standing in an instanced copy of it. */
    private WorldPoint whereIs(Player me)
    {
        WorldPoint w = WorldPoint.fromLocalInstance(client, me.getLocalLocation());
        return w != null ? w : me.getWorldLocation();
    }

    private static boolean inArea(WorldPoint w, Cue.Area area)
    {
        // Towns span several floors; only small spots care which one.
        return (area.radius > 15 || w.getPlane() == area.plane)
            && Math.max(Math.abs(w.getX() - area.x), Math.abs(w.getY() - area.y)) <= area.radius;
    }

    @Subscribe
    public void onChatMessage(ChatMessage e)
    {
        if (e.getType() == ChatMessageType.MESBOX || e.getType() == ChatMessageType.GAMEMESSAGE
            || e.getType() == ChatMessageType.SPAM)
        {
            noteMessage(e.getMessage());
        }
        if (e.getType() != ChatMessageType.GAMEMESSAGE || e.getMessage() == null) return;
        String text = Text.removeTags(e.getMessage()).toLowerCase();
        if (text.contains("achievement diary") && (text.contains("completed") || text.contains("updated")))
        {
            diaryTasks++;
        }
    }

    /** Remembers which NPCs have actually spoken to the player since the step started. */
    private void noteNpcDialogue()
    {
        Widget name = client.getWidget(DIALOG_NPC_GROUP, DIALOG_NPC_NAME_CHILD);
        if (name != null && !name.isHidden() && name.getText() != null)
        {
            talkedTo.add(SentenceIndex.normalize(Text.removeTags(name.getText())));
        }
    }

    /** Chat boxes sometimes use a longer or shorter name than the NPC itself ("Veos" / "Captain Veos"). */
    private boolean hasTalkedTo(String npc)
    {
        for (String said : talkedTo)
        {
            if (!said.isEmpty() && (said.contains(npc) || npc.contains(said))) return true;
        }
        return false;
    }

    /** True while any chat dialogue is on screen, so a talk-to cue stays up until the conversation ends. */
    private boolean inDialogue()
    {
        return isOpen(DIALOG_NPC_GROUP, DIALOG_NPC_NAME_CHILD)
            || isOpen(DIALOG_PLAYER_GROUP, DIALOG_NPC_NAME_CHILD)
            || isOpen(DIALOG_OPTIONS_GROUP, DIALOG_OPTIONS_CHILD);
    }

    private boolean isOpen(int group, int child)
    {
        Widget w = client.getWidget(group, child);
        return w != null && !w.isHidden();
    }

    /** True when a stage has completion conditions and they all hold. */
    private boolean stageDone(Cue stage)
    {
        if (stagesMarkedDone.contains(stage)) return true;
        if (stage.guide != null && questFinished(stage.guide)) return true;
        return stage.conditions != null && !stage.conditions.isEmpty() && allConditionsMet(stage);
    }

    /** Also counts an on-the-way stage as done once something it leads to is done. */
    private boolean stageDone(List<Cue> stages, int i)
    {
        if (stageDone(stages.get(i))) return true;
        for (int k = i; k < stages.size() - 1 && stages.get(k).onTheWay; k++)
        {
            if (stageDone(stages.get(k + 1))) return true;
        }
        return false;
    }

    private boolean questFinished(String quest)
    {
        try
        {
            return Quest.valueOf(quest).getState(client) == QuestState.FINISHED;
        }
        catch (RuntimeException ex)
        {
            return false;
        }
    }

    private boolean allStagesDone(Active a)
    {
        for (int i = 0; i < a.stages.size(); i++)
        {
            if (!stageDone(a.stages, i)) return false;
        }
        return true;
    }

    /**
     * Shows the first stage that is not finished yet (the last stage when all are). Stage progress is
     * read from game state each tick, so it does not matter in which order the player did them.
     */
    private Active pickStage(Active a)
    {
        Cue chosen = a.stages.get(a.stages.size() - 1);
        for (int i = 0; i < a.stages.size(); i++)
        {
            Cue stage = a.stages.get(i);
            if (!stageDone(a.stages, i))
            {
                chosen = stage;
                break;
            }
            // Parts are done in order, so a finished one stays finished (items get used, places are left).
            if (a.stages.size() > 1 && config.autoAdvance()) stagesMarkedDone.add(stage);
        }
        Cue shown = chosen.guide == null ? null : guides.current(chosen.guide, new LiveEnv());
        if (shown == null) shown = chosen;
        if (chosen == a.stage && shown == a.cue) return a;
        Active next = new Active(a.step, a.bulletIdx, chosen, shown, a.sentenceText, a.stages);
        if (active == a)
        {
            active = next;
        }
        return next;
    }

    /** Game state for the quest guides; made fresh each tick. */
    private final class LiveEnv implements QuestGuides.Env
    {
        private Map<Integer, Integer> carried;

        @Override
        public int varbit(int id)
        {
            return client.getVarbitValue(id);
        }

        @Override
        public int varp(int id)
        {
            return client.getVarpValue(id);
        }

        @Override
        public int itemCount(int id)
        {
            if (carried == null)
            {
                carried = new HashMap<>();
                addCounts(INVENTORY_CONTAINER_ID);
                addCounts(EQUIPMENT_CONTAINER_ID);
            }
            return carried.getOrDefault(id, 0);
        }

        private void addCounts(int containerId)
        {
            Map<Integer, Integer> c = countItems(containerId);
            if (c != null) c.forEach((id, n) -> carried.merge(id, n, Integer::sum));
        }

        @Override
        public int[] position()
        {
            Player me = client.getLocalPlayer();
            WorldPoint w = me == null ? null : whereIs(me);
            return w == null ? null : new int[]{w.getX(), w.getY(), w.getPlane()};
        }

        @Override
        public boolean npcPresent(int id)
        {
            for (NPC n : npcs)
            {
                if (n.getId() == id) return true;
            }
            return false;
        }

        @Override
        public boolean objectPresent(int id)
        {
            for (TileObject o : objects)
            {
                if (o.getId() == id) return true;
            }
            return false;
        }
    }

    /** Finds the nearest visible target (or the area) and points the arrow / map marker at it. */
    private void locateTarget(Active a)
    {
        Cue cue = a.cue;
        Player me = client.getLocalPlayer();
        WorldPoint here = me == null ? null : me.getWorldLocation();
        NPC bestNpc = null;
        WorldPoint bestPoint = null;
        int bestDist = Integer.MAX_VALUE;

        for (Cue.Target t : cue.allTargets())
        {
            if (Cue.TARGET_NPC.equals(t.type))
            {
                for (NPC n : npcs)
                {
                    if (!matchesNpc(t, n)) continue;
                    int d = distance(here, n.getWorldLocation());
                    if (d < bestDist)
                    {
                        bestDist = d;
                        bestNpc = n;
                        bestPoint = null;
                    }
                }
            }
            else if (Cue.TARGET_GROUND_ITEM.equals(t.type))
            {
                for (Map.Entry<TileItem, Tile> en : groundItems.entrySet())
                {
                    if (!matchesItem(t, en.getKey().getId())) continue;
                    WorldPoint w = en.getValue().getWorldLocation();
                    int d = distance(here, w);
                    if (d < bestDist)
                    {
                        bestDist = d;
                        bestNpc = null;
                        bestPoint = w;
                    }
                }
            }
            else if (Cue.TARGET_OBJECT.equals(t.type))
            {
                for (TileObject o : objects)
                {
                    if (!matchesObject(t, o)) continue;
                    WorldPoint w = o.getWorldLocation();
                    int d = distance(here, w);
                    if (d < bestDist)
                    {
                        bestDist = d;
                        bestNpc = null;
                        bestPoint = w;
                    }
                }
            }
        }

        if (bestNpc == null && bestPoint == null && cue.area != null)
        {
            bestPoint = toScene(cue.area);
        }
        applyMarkers(bestNpc, bestPoint, a.displayText());
    }

    /** Chebyshev distance, with a large penalty for a different floor so same-floor targets win. */
    private static int distance(WorldPoint from, WorldPoint to)
    {
        if (from == null || to == null) return 1_000_000;
        int d = Math.max(Math.abs(from.getX() - to.getX()), Math.abs(from.getY() - to.getY()));
        return from.getPlane() == to.getPlane() ? d : d + 10_000;
    }

    private void applyMarkers(NPC npc, WorldPoint wp, String label)
    {
        WorldPoint mapWp = npc != null ? npc.getWorldLocation() : wp;

        // The arrow overlays read this snapshot. We draw our own arrows (like Quest Helper) rather than
        // using the game's hint arrow, so we can hide them when the target is on another floor.
        target = config.showHintArrow() && (npc != null || wp != null) ? new Target(npc, wp) : null;

        Player me = client.getLocalPlayer();
        String hint = null;
        if (mapWp != null && me != null)
        {
            int diff = mapWp.getPlane() - me.getWorldLocation().getPlane();
            if (diff != 0)
            {
                int n = Math.abs(diff);
                hint = (diff > 0 ? "Go up " : "Go down ") + (n == 1 ? "a floor" : n + " floors");
            }
        }
        floorHint = hint;

        String mapWant = config.showWorldMapPoint() && mapWp != null ? mapWp.toString() : null;
        if (!Objects.equals(mapWant, mapKey))
        {
            if (mapPoint != null)
            {
                worldMapPointManager.remove(mapPoint);
                mapPoint = null;
            }
            if (mapWant != null)
            {
                mapPoint = mapMarker(mapWp, mapIcon(), label);
                worldMapPointManager.add(mapPoint);
            }
            mapKey = mapWant;
        }

        // Ask the Shortest Path plugin (if installed) to draw a route; messages are ignored otherwise.
        String pathWant = config.showPath() && mapWp != null ? mapWp.toString() : null;
        if (!Objects.equals(pathWant, pathKey))
        {
            if (pathWant == null)
            {
                bus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, "clear"));
            }
            else
            {
                Map<String, Object> data = new HashMap<>();
                // Same message shape Quest Helper sends: start (player) and target.
                if (me != null)
                {
                    data.put("start", me.getWorldLocation());
                }
                data.put("target", mapWp);
                bus.post(new PluginMessage(SHORTEST_PATH_NAMESPACE, "path", data));
            }
            pathKey = pathWant;
        }
    }

    /**
     * The world map marker. A marker that can be clicked must have a name: RuneLite asserts it when the mouse
     * is over the marker, and a failed assertion there takes the whole client down.
     */
    static WorldMapPoint mapMarker(WorldPoint where, BufferedImage icon, String tooltip)
    {
        return WorldMapPoint.builder()
            .worldPoint(where)
            .image(icon)
            .name("guide destination")
            .tooltip(tooltip)
            .snapToEdge(true)
            .jumpOnClick(true)
            .build();
    }

    private BufferedImage mapIcon()
    {
        return CueArrows.icon(config.highlightColor());
    }

    // ---------------------------------------------------------------- completion conditions

    private boolean allConditionsMet(Cue cue)
    {
        for (Cue.Condition c : cue.conditions)
        {
            if (!conditionMet(cue, c)) return false;
        }
        return true;
    }

    private boolean conditionMet(Cue cue, Cue.Condition c)
    {
        if (c == null || c.type == null) return false;
        try
        {
            switch (c.type)
            {
                case Cue.COND_HAS_ITEMS:
                    return hasRequiredItems(cue, INVENTORY_CONTAINER_ID);
                case Cue.COND_VARP_BIT:
                    return (client.getVarpValue(c.varp) >> c.bit & 1) == 1;
                case Cue.COND_SKILL_XP:
                    return client.getSkillExperience(Skill.valueOf(c.skill)) >= Math.max(1, c.level);
                case Cue.COND_VARBIT:
                    return client.getVarbitValue(c.varbit) >= Math.max(1, c.level);
                case Cue.COND_OBJECT_PRESENT:
                    for (Cue.Target t : cue.allTargets())
                    {
                        if (t.id == null || t.id != c.object) continue;
                        for (TileObject o : objects)
                        {
                            if (matchesObject(t, o)) return true;
                        }
                    }
                    return false;
                case Cue.COND_MESSAGE:
                    return sawMessage(c, c.area != null ? c.area : cue.area);
                case Cue.COND_LACKS_ITEMS:
                {
                    Map<Integer, Integer> carried = countItems(INVENTORY_CONTAINER_ID);
                    return carried != null && cue.items != null
                        && cue.items.stream().noneMatch(i -> i.required && carried.getOrDefault(i.id, 0) > 0);
                }
                case Cue.COND_OWNS_ITEMS:
                    return ownsRequiredItems(cue);
                case Cue.COND_BANK_OPENED:
                    return bankOpened && !bankIsOpen();
                case Cue.COND_DIARY_TASK:
                    return diaryTasks >= Math.max(1, c.level);
                case Cue.COND_KILLED:
                    return c.npc != null
                        && kills.getOrDefault(SentenceIndex.normalize(c.npc), 0) >= Math.max(1, c.level);
                case Cue.COND_XP_GAINED:
                {
                    Skill skill = Skill.valueOf(c.skill);
                    Integer before = xpAtStart.get(skill);
                    return before != null && xpAtStart.getOrDefault(Skill.HITPOINTS, 0) > 0
                        && client.getSkillExperience(skill) > before;
                }
                case Cue.COND_BANK_HAS_ITEMS:
                    return hasRequiredItems(cue, BANK_CONTAINER_ID);
                case Cue.COND_USED_ON:
                {
                    String key = cue.use == null ? null : cue.use.menuTarget();
                    return key != null && usedOn.contains(SentenceIndex.normalize(key));
                }
                case Cue.COND_TALKED_TO:
                    return c.npc != null && !inDialogue() && hasTalkedTo(SentenceIndex.normalize(c.npc));
                case Cue.COND_AT_AREA:
                {
                    Player p = client.getLocalPlayer();
                    Cue.Area area = c.area != null ? c.area : cue.area;
                    return area != null && p != null && inArea(whereIs(p), area);
                }
                case Cue.COND_SKILL_LEVEL:
                    return client.getRealSkillLevel(Skill.valueOf(c.skill)) >= c.level;
                case Cue.COND_QUEST_STARTED:
                    return Quest.valueOf(c.quest).getState(client) != QuestState.NOT_STARTED;
                case Cue.COND_QUEST_PROGRESS:
                    return questFinished(c.quest) || guides.progress(c.quest, new LiveEnv()) >= c.level;
                case Cue.COND_QUEST_COMPLETE:
                    return Quest.valueOf(c.quest).getState(client) == QuestState.FINISHED;
                default:
                    return false;
            }
        }
        catch (RuntimeException ex)
        {
            log.debug("Condition {} failed to evaluate for {}", c.type, cue.step, ex);
            return false;
        }
    }

    private boolean hasRequiredItems(Cue cue, int containerId)
    {
        if (cue.items == null) return false;
        Map<Integer, Integer> counts = countItems(containerId);
        if (counts == null) return false;
        if (containerId == INVENTORY_CONTAINER_ID)
        {
            // Worn items (amulets, gloves, ...) count as "having" them.
            Map<Integer, Integer> worn = countItems(EQUIPMENT_CONTAINER_ID);
            if (worn != null) worn.forEach((id, n) -> counts.merge(id, n, Integer::sum));
        }
        boolean anyRequired = false;
        for (Cue.CueItem ci : cue.items)
        {
            if (!ci.required) continue;
            anyRequired = true;
            if (counts.getOrDefault(ci.id, 0) < ci.qty) return false;
        }
        return anyRequired;
    }

    private boolean ownsRequiredItems(Cue cue)
    {
        if (cue.items == null) return false;
        Map<Integer, Integer> owned = new HashMap<>();
        for (int container : new int[]{INVENTORY_CONTAINER_ID, EQUIPMENT_CONTAINER_ID, BANK_CONTAINER_ID})
        {
            Map<Integer, Integer> c = countItems(container);
            if (c != null) c.forEach((id, n) -> owned.merge(id, n, Integer::sum));
        }
        for (Cue.CueItem ci : cue.items)
        {
            if (ci.required && owned.getOrDefault(ci.id, 0) < ci.qty) return false;
        }
        return !cue.items.isEmpty();
    }

    /** Item id to total quantity for a container, or null if the client has not loaded it. */
    private Map<Integer, Integer> countItems(int containerId)
    {
        ItemContainer container = client.getItemContainer(containerId);
        if (container == null) return null;
        Map<Integer, Integer> counts = new HashMap<>();
        for (Item it : container.getItems())
        {
            if (it != null && it.getId() > 0)
            {
                // Noted stacks count as the item itself.
                counts.merge(itemManager.canonicalize(it.getId()), it.getQuantity(), Integer::sum);
            }
        }
        return counts;
    }

    /**
     * True when the inventory still lacks some of the cue item with this id, so the bank overlay
     * knows whether to keep pointing at it. Called from the render thread: client reads only.
     */
    boolean inventoryLacks(Cue cue, int itemId)
    {
        if (cue.items == null) return false;
        Map<Integer, Integer> counts = countItems(INVENTORY_CONTAINER_ID);
        if (counts == null) return true;
        for (Cue.CueItem ci : cue.items)
        {
            if (ci.matches(itemId))
            {
                int have = counts.getOrDefault(ci.id, 0);
                if (ci.alt != null)
                {
                    for (Integer other : ci.alt) have += counts.getOrDefault(other, 0);
                }
                return have < ci.qty;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- menu clicks (use-on, talk-to)

    @Subscribe
    public void onMenuOptionClicked(MenuOptionClicked e)
    {
        String option = Text.removeTags(e.getMenuOption());
        String target = Text.removeTags(e.getMenuTarget());
        if (option == null || target == null) return;
        if ("Use".equals(option) && target.contains(" -> "))
        {
            usedOn.add(SentenceIndex.normalize(target));
        }
    }

    private void advance(Active a)
    {
        String key = a.key();
        if (!autoDone.add(key)) return;

        client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", "BRUHsailer: step done. Untick it in the panel to undo.", null);
        SwingUtilities.invokeLater(() ->
        {
            if (a.bulletIdx >= 0)
            {
                state.setBulletComplete(a.step, a.bulletIdx, true);
            }
            else
            {
                state.setComplete(a.step, true);
            }
        });
    }
}
