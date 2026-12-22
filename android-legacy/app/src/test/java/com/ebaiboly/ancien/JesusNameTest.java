package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Same cases as __tests__/DataImporter.test.ts for jesusName.ts. */
public class JesusNameTest {
    @Test
    public void keepsTheCasing() {
        assertEquals("Jesoa", Ui.jesusName("Jesosy", true));
        assertEquals("JESOA", Ui.jesusName("JESOSY", true));
        assertEquals("jesoa", Ui.jesusName("jesosy", true));
        assertEquals("Jesoa", Ui.jesusName("JeSoSy", true));
        assertEquals("Jesosy", Ui.jesusName("Jesoa", false));
        assertEquals("JESOSY", Ui.jesusName("JESOA", false));
        assertEquals("Jesosy", Ui.jesusName("JeSoA", false));
        assertEquals("JESOSY AVY ANY NAZARETA", Ui.jesusName("JESOA AVY ANY NAZARETA", false));
    }

    @Test
    public void wholeWordsOnly() {
        assertEquals("AnaranaJesosyTest", Ui.jesusName("AnaranaJesosyTest", true));
        assertEquals("JesosyTest", Ui.jesusName("JesosyTest", true));
        assertEquals("TestJesoa", Ui.jesusName("TestJesoa", false));
    }
}
