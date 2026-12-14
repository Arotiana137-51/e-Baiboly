package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.security.MessageDigest;

/**
 * The update for old phones: only the release's own APK goes through the
 * report server (cloudflare/issue-report-worker, GET /apk/...), and its SHA-256
 * is written the way latest.json writes it (scripts/buildDownloadPage.js).
 */
public class UpdateDownloadTest {
    private static final String RELEASES = "https://github.com/arotiana137-51/e-Baiboly/releases/download/";

    @Test
    public void theReleaseApkGoesThroughTheServer() {
        assertEquals(Net.SERVER + "/apk/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk",
                Net.apk(RELEASES + "v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk"));
    }

    @Test
    public void nothingElseDoes() {
        assertNull(Net.apk(null));
        assertNull(Net.apk(""));
        assertNull(Net.apk(RELEASES + "v1.4.6/e-Baiboly-1.4.6-universel.apk"));
        assertNull(Net.apk(RELEASES + "v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk?x=1"));
        assertNull(Net.apk("https://evil.example/releases/download/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk"));
        assertNull(Net.apk("http://github.com/arotiana137-51/e-Baiboly/releases/download/v1.4.6/e-Baiboly-1.4.6-finday-taloha.apk"));
    }

    @Test
    public void hexIsLowercaseLikeSha256sum() throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest("e-Baiboly".getBytes("UTF-8"));
        StringBuilder expected = new StringBuilder();
        for (byte b : digest) expected.append(String.format("%02x", b));
        assertEquals(expected.toString(), Net.hex(digest));
        assertEquals("000fff", Net.hex(new byte[]{0, 15, -1}));
    }
}
