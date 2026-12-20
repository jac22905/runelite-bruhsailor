package com.bruhsailor.plugin;

import com.bruhsailor.plugin.model.ContentFragment;
import com.bruhsailor.plugin.model.Step;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SentenceIndexTest
{
    private static ContentFragment frag(String text)
    {
        ContentFragment f = new ContentFragment();
        f.text = text;
        return f;
    }

    private static Step step(String... fragments)
    {
        Step s = new Step();
        s.content = new ArrayList<>();
        for (String t : fragments)
        {
            s.content.add(frag(t));
        }
        return s;
    }

    @Test
    public void multipleSentencesGetSequentialBulletIndexes()
    {
        List<SentenceIndex.Sentence> out = SentenceIndex.of(step("Do the first thing. Do the second thing. Do the third thing."));
        assertEquals(3, out.size());
        assertEquals(0, out.get(0).bulletIdx);
        assertEquals(1, out.get(1).bulletIdx);
        assertEquals(2, out.get(2).bulletIdx);
        assertEquals("Do the second thing.", out.get(1).text);
    }

    @Test
    public void singleSentenceHasNoBullet()
    {
        List<SentenceIndex.Sentence> out = SentenceIndex.of(step("Just one sentence here."));
        assertEquals(1, out.size());
        assertEquals(-1, out.get(0).bulletIdx);
    }

    @Test
    public void sentenceSpanningFragmentsIsJoined()
    {
        List<SentenceIndex.Sentence> out = SentenceIndex.of(step("Talk to ", "Duke Horacio", " now. Then leave."));
        assertEquals(2, out.size());
        assertEquals("Talk to Duke Horacio now.", out.get(0).text);
    }

    @Test
    public void nestedBlocksContinueTheBulletNumbering()
    {
        Step s = step("First sentence. Second sentence.");
        Step.NestedBlock block = new Step.NestedBlock();
        block.level = 1;
        block.content = Collections.singletonList(frag("Nested one. Nested two."));
        s.nestedContent = Collections.singletonList(block);

        List<SentenceIndex.Sentence> out = SentenceIndex.of(s);
        assertEquals(4, out.size());
        assertEquals(2, out.get(2).bulletIdx);
        assertEquals(3, out.get(3).bulletIdx);
    }

    @Test
    public void matchIsCaseAndWhitespaceInsensitive()
    {
        List<SentenceIndex.Sentence> out = SentenceIndex.of(step("Grab a   Knife, jug and a bucket. Bank it."));
        assertEquals(1, SentenceIndex.countMatches(out, "grab a knife, JUG"));
        assertEquals(0, SentenceIndex.countMatches(out, "grab a spade"));
        assertTrue(SentenceIndex.matches(out.get(1), "bank it"));
    }
}
