package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.Step;
import com.bruhsailor.plugin.model.ContentFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Lists the sentences of a step using the same splitter and bullet numbering as
 * {@link StepRenderer}, so a bullet index here is the same index the panel and
 * {@link GuideStateService} use for checkbox state.
 */
final class SentenceIndex
{
    /** One sentence. bulletIdx is -1 when the renderer shows no checkbox for it. */
    static final class Sentence
    {
        final int bulletIdx;
        final String text;

        Sentence(int bulletIdx, String text)
        {
            this.bulletIdx = bulletIdx;
            this.text = text;
        }
    }

    private SentenceIndex() {}

    static List<Sentence> of(Step step)
    {
        List<Sentence> out = new ArrayList<>();
        int[] next = {0};
        addArray(out, step.content, next);
        if (step.nestedContent != null)
        {
            for (Step.NestedBlock block : step.nestedContent)
            {
                if (block == null || block.content == null) continue;
                addArray(out, block.content, next);
            }
        }
        return out;
    }

    private static void addArray(List<Sentence> out, List<ContentFragment> content, int[] next)
    {
        List<List<StepRenderer.Piece>> groups = StepRenderer.splitContentBySentences(content);
        if (groups.size() <= 1)
        {
            // The renderer draws a single sentence as plain text with no checkbox.
            if (groups.size() == 1)
            {
                out.add(new Sentence(-1, join(groups.get(0))));
            }
            return;
        }
        for (List<StepRenderer.Piece> group : groups)
        {
            out.add(new Sentence(next[0]++, join(group)));
        }
    }

    private static String join(List<StepRenderer.Piece> group)
    {
        StringBuilder sb = new StringBuilder();
        for (StepRenderer.Piece p : group)
        {
            sb.append(p.text);
        }
        return sb.toString();
    }

    static String normalize(String s)
    {
        return s == null ? "" : s.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").trim();
    }

    static boolean matches(Sentence s, String match)
    {
        return normalize(s.text).contains(normalize(match));
    }

    static int countMatches(List<Sentence> sentences, String match)
    {
        int n = 0;
        for (Sentence s : sentences)
        {
            if (matches(s, match)) n++;
        }
        return n;
    }
}
