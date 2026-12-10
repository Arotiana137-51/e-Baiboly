package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The authors' line of a hymn, as HymnReaderView.tsx joins it. */
public class HymnalsTest {
    @Test
    public void authorsAreJoined() {
        assertEquals("Rainisoalambo", Hymnals.authors("[\"Rainisoalambo\"]"));
        assertEquals("A, B", Hymnals.authors("[\" A \", \"\", \"B\"]"));
        assertEquals("", Hymnals.authors(null));
        assertEquals("", Hymnals.authors("[]"));
    }
}
