package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * CultMode against CultModeContext.tsx's rules: what ▶ / ■ do, how the
 * session follows the playlist's edits, and what each edit saves.
 */
public class CultModeTest {
    private int playlistSaves, activeSaves;
    private boolean savedActive;
    private int savedIndex;
    private CultMode m;

    @Before
    public void setUp() {
        m = new CultMode(new CultMode.Saver() {
            public void playlist(List<CultMode.Entry> entries) {
                playlistSaves++;
            }

            public void active(boolean active, int index) {
                activeSaves++;
                savedActive = active;
                savedIndex = index;
            }
        });
    }

    private String add(int n) {
        String id = null;
        for (int i = 0; i < n; i++) id = m.add(CultMode.Entry.bible(1, "Genesisy", i + 1, 1, 1, false));
        return id;
    }

    private String idAt(int i) {
        return m.entries.get(i).id;
    }

    @Test
    public void playNeedsEntries() {
        m.toggle(Boolean.TRUE);
        assertFalse(m.active());
        assertNull(m.current());
        add(1);
        m.toggle(null);
        assertTrue(m.active());
        assertSame(m.entries.get(0), m.current());
        assertTrue(savedActive);
    }

    @Test
    public void stopThenPlayResumesUnlessOnTheLast() {
        add(3);
        m.toggle(Boolean.TRUE);
        m.next();
        m.toggle(Boolean.FALSE);
        assertEquals(1, m.index());
        assertNull(m.current());
        m.toggle(Boolean.TRUE);
        assertEquals(1, m.index()); // resumed
        m.next();
        assertTrue(m.isLast());
        m.toggle(Boolean.FALSE);
        m.toggle(Boolean.TRUE);
        assertEquals(0, m.index()); // the service was over: from the top
    }

    @Test
    public void nextAndPrevStayInTheList() {
        add(2);
        m.toggle(Boolean.TRUE);
        assertTrue(m.isFirst());
        m.prev();
        assertEquals(0, m.index());
        m.next();
        m.next();
        assertEquals(1, m.index());
        assertTrue(m.isLast());
        assertFalse(m.isFirst());
    }

    @Test
    public void anEditWhileStoppedStartsOver() {
        add(3);
        m.toggle(Boolean.TRUE);
        m.next();
        m.toggle(Boolean.FALSE);
        assertEquals(1, m.index());
        add(1);
        assertEquals(0, m.index());
    }

    @Test
    public void removingAboveTheCurrentKeepsTheSessionOnIt() {
        add(4);
        m.toggle(Boolean.TRUE);
        m.next();
        m.next();
        String current = m.current().id;
        m.remove(idAt(0));
        assertEquals(1, m.index());
        assertEquals(current, m.current().id);
        m.remove(idAt(1)); // the current one: the next takes its place
        assertEquals(1, m.index());
        m.remove(idAt(1)); // the last: the index follows the shorter list
        assertEquals(0, m.index());
        assertEquals(1, m.entries.size());
    }

    @Test
    public void removingWhileStoppedStartsOver() {
        add(3);
        m.toggle(Boolean.TRUE);
        m.next();
        m.next();
        m.toggle(Boolean.FALSE);
        m.remove(idAt(0));
        assertEquals(0, m.index());
        assertFalse(m.active());
    }

    @Test
    public void reorderMovesOneEntry() {
        add(3);
        List<String> ids = new ArrayList<String>(Arrays.asList(idAt(0), idAt(1), idAt(2)));
        int saves = playlistSaves;
        m.reorder(0, 2);
        assertEquals(Arrays.asList(ids.get(1), ids.get(2), ids.get(0)),
                Arrays.asList(idAt(0), idAt(1), idAt(2)));
        assertEquals(saves + 1, playlistSaves);
        m.reorder(0, 5); // out of range: nothing moves, nothing saved
        assertEquals(saves + 1, playlistSaves);
    }

    @Test
    public void goToClampsAndBumpsTheTick() {
        add(3);
        m.toggle(Boolean.TRUE);
        int tick = m.revealTick();
        m.goTo(9);
        assertEquals(2, m.index());
        m.goTo(-4);
        assertEquals(0, m.index());
        assertEquals(tick + 2, m.revealTick());
        assertEquals(0, savedIndex);
    }

    @Test
    public void restoreClampsTheSavedIndex() {
        List<CultMode.Entry> saved = new ArrayList<CultMode.Entry>();
        saved.add(CultMode.Entry.hymn("ffpm_1", "ffpm", 1, "Andriananahary masina indrindra!"));
        m.restore(saved, true, 7);
        assertEquals(0, m.index());
        assertTrue(m.active());
        assertEquals(0, activeSaves); // hydrating doesn't write
    }

    @Test
    public void wholeChapterAndLabels() {
        CultMode.Entry old = CultMode.Entry.bible(1, "Genesisy", 1, 1, CultMode.WHOLE_CHAPTER_VERSE_END, false);
        old.wholeChapter = null; // saved before isWholeChapter existed
        assertTrue(old.isWholeChapter());
        assertFalse(CultMode.Entry.bible(1, "Genesisy", 1, 1, 31, false).isWholeChapter());
        assertEquals("Genesisy 1:3", CultMode.bibleLabel("Genesisy", 1, 3, 3));
        assertEquals("Genesisy 1:3-5", CultMode.bibleLabel("Genesisy", 1, 3, 5));
        assertEquals("ffpm 12 — Fiderana", CultMode.hymnLabel("ffpm", 12, "Fiderana"));
        assertTrue(CultMode.newId().matches("[0-9a-z]+_[0-9a-z]{8}"));
    }
}
