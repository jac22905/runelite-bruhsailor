package com.bruhsailor.plugin;

import java.util.Collection;
import java.util.TreeSet;

/**
 * Text form of which parts of one sentence are done, e.g. {@code 1.1.6#8/13=0,1,2}: sentence, number
 * of parts, finished parts. The count is there so progress saved before the parts of a sentence were
 * changed is ignored rather than applied to the wrong ones.
 */
final class StageProgress
{
    private StageProgress()
    {
    }

    static String encode(String sentence, int parts, Collection<Integer> done)
    {
        if (parts < 2 || done.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(sentence).append('/').append(parts).append('=');
        String sep = "";
        for (Integer i : new TreeSet<>(done))
        {
            sb.append(sep).append(i);
            sep = ",";
        }
        return sb.toString();
    }

    /** The finished parts saved for this sentence; empty when the text is for another one or malformed. */
    static Collection<Integer> decode(String saved, String sentence, int parts)
    {
        TreeSet<Integer> done = new TreeSet<>();
        String prefix = sentence + "/" + parts + "=";
        if (saved == null || !saved.startsWith(prefix)) return done;
        try
        {
            for (String s : saved.substring(prefix.length()).split(","))
            {
                int i = Integer.parseInt(s.trim());
                if (i >= 0 && i < parts) done.add(i);
            }
        }
        catch (NumberFormatException e)
        {
            done.clear();
        }
        return done;
    }
}
