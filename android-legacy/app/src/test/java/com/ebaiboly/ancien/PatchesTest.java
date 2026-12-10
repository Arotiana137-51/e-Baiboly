package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.Collections;

/** The checks of patchSchema.ts and PatchManager.ts, on the files published in docs/patches and on broken ones. */
public class PatchesTest {
    private static JSONObject read(File f) throws Exception {
        byte[] b = new byte[(int) f.length()];
        FileInputStream in = new FileInputStream(f);
        int n = 0;
        while (n < b.length) n += in.read(b, n, b.length - n);
        in.close();
        return new JSONObject(new String(b, "UTF-8"));
    }

    @Test
    public void everyPublishedPatchIsAccepted() throws Exception {
        for (String target : new String[]{"bible", "hymns"}) {
            File dir = new File("../../docs/patches/" + target);
            JSONArray all = read(new File(dir, "index.json")).getJSONArray("patches");
            assertTrue(target, all.length() > 3);
            for (int i = 0; i < all.length(); i++) {
                JSONObject p = read(new File(dir, all.getInt(i) + ".json"));
                assertTrue(target + " " + all.getInt(i), Patches.valid(p, target, all.getInt(i)));
                assertFalse("another version", Patches.valid(p, target, all.getInt(i) + 1));
                assertFalse("another target", Patches.valid(p, target.equals("bible") ? "hymns" : "bible", all.getInt(i)));
            }
        }
    }

    @Test
    public void onlyTheMissingOnesInOrder() throws Exception {
        JSONObject index = new JSONObject("{\"latest\":20261204,\"patches\":[20261204,20261030,20261117],"
                + "\"minBaseline\":20261021}");
        assertEquals(Arrays.asList(20261117, 20261204), Patches.pending(index, 20261030));
        assertEquals(Collections.emptyList(), Patches.pending(index, 20261204));
        assertEquals("too far behind", Collections.emptyList(), Patches.pending(index, 20261020));
        assertEquals("malformed", Collections.emptyList(), Patches.pending(index.put("latest", "20261204"), 20261030));
    }

    @Test
    public void aBrokenRowRefusesTheWholeFile() throws Exception {
        String row = "{\"book_id\":1,\"chapter\":1,\"verse_number\":1,\"text\":\"a\",\"text_plain\":\"a\",\"title\":null}";
        String file = "{\"version\":20261210,\"appliesTo\":\"bible\",\"verses\":[" + row + ",%s],\"books\":[]}";
        assertTrue(Patches.valid(new JSONObject(String.format(file, row)), "bible", 20261210));
        for (String bad : new String[]{row.replace("\"book_id\":1", "\"book_id\":67"), row.replace("\"text\":\"a\"", "\"text\":5"),
                row.replace(",\"title\":null", ""), row.replace("\"chapter\":1", "\"chapter\":\"1; DROP\""), "7"}) {
            assertFalse(bad, Patches.valid(new JSONObject(String.format(file, bad)), "bible", 20261210));
        }
    }

    @Test
    public void anUpdateIsOfferedAgainAfterThreeDays() {
        assertTrue(Updates.offer(70, 0, 0, 1000));
        assertFalse(Updates.offer(70, 70, 1000, 1000 + Updates.ASK_AGAIN_MS - 1));
        assertTrue(Updates.offer(70, 70, 1000, 1000 + Updates.ASK_AGAIN_MS));
        assertTrue("a newer one at once", Updates.offer(71, 70, 1000, 1001));
    }
}
