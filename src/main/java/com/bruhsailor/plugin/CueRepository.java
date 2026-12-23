package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Cue;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bundled guidance cues (cues.json), indexed by step. */
public final class CueRepository
{
    private static final Logger log = LoggerFactory.getLogger(CueRepository.class);
    private static final String RESOURCE = "/cues.json";

    private final List<Cue> all;
    private final Map<StepId, List<Cue>> byStep;
    /** Sentences known to be tips rather than instructions; only "step" and "match" are set. */
    private final Map<StepId, List<Cue>> notes = new HashMap<>();

    private CueRepository(List<Cue> all, Map<StepId, List<Cue>> byStep)
    {
        this.all = Collections.unmodifiableList(all);
        this.byStep = byStep;
    }

    public static CueRepository empty()
    {
        return new CueRepository(new ArrayList<>(), new HashMap<>());
    }

    public static CueRepository loadBundled(Gson gson)
    {
        InputStream in = CueRepository.class.getResourceAsStream(RESOURCE);
        if (in == null)
        {
            throw new IllegalStateException("Missing classpath resource " + RESOURCE);
        }
        try (InputStreamReader r = new InputStreamReader(in, StandardCharsets.UTF_8))
        {
            JsonObject root = gson.fromJson(r, JsonObject.class);
            JsonArray arr = root.getAsJsonArray("cues");
            List<Cue> cues = new ArrayList<>();
            if (arr != null)
            {
                for (JsonElement e : arr)
                {
                    Cue c = gson.fromJson(e, Cue.class);
                    if (c != null)
                    {
                        cues.add(c);
                    }
                }
            }
            CueRepository repo = fromCues(cues);
            JsonArray notes = root.getAsJsonArray("notes");
            if (notes != null)
            {
                for (JsonElement e : notes)
                {
                    Cue n = gson.fromJson(e, Cue.class);
                    repo.notes.computeIfAbsent(StepId.parse(n.step), k -> new ArrayList<>()).add(n);
                }
            }
            return repo;
        }
        catch (Exception e)
        {
            throw new IllegalStateException("Failed to parse " + RESOURCE, e);
        }
    }

    static CueRepository fromCues(List<Cue> cues)
    {
        List<Cue> kept = new ArrayList<>();
        Map<StepId, List<Cue>> byStep = new HashMap<>();
        for (Cue c : cues)
        {
            if (c.step == null || c.match == null || c.match.trim().isEmpty())
            {
                log.warn("Skipping cue with missing step/match");
                continue;
            }
            try
            {
                c.stepId = StepId.parse(c.step);
            }
            catch (IllegalArgumentException ex)
            {
                log.warn("Skipping cue with malformed step id: {}", c.step);
                continue;
            }
            kept.add(c);
            byStep.computeIfAbsent(c.stepId, k -> new ArrayList<>()).add(c);
        }
        return new CueRepository(kept, byStep);
    }

    public List<Cue> all()
    {
        return all;
    }

    /** True when the sentence is a known tip that asks nothing of the player. */
    boolean isNote(StepId id, SentenceIndex.Sentence sentence)
    {
        for (Cue n : notes.getOrDefault(id, Collections.emptyList()))
        {
            if (SentenceIndex.matches(sentence, n.match)) return true;
        }
        return false;
    }

    public List<Cue> cuesFor(StepId id)
    {
        List<Cue> list = byStep.get(id);
        return list == null ? Collections.emptyList() : list;
    }
}
