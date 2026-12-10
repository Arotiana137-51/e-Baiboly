package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Reports.outcome against postBatch in issueReportQueue.ts: what leaves the queue, what waits. */
public class ReportsTest {
    private static final String JSON = "application/json; charset=utf-8";

    @Test
    public void sentOnlyWhenTheServerSaysSo() {
        assertEquals(Reports.SENT, Reports.outcome(200, JSON, "{\"ok\":true}", true));
        assertEquals(Reports.LATER, Reports.outcome(200, JSON, "{}", false));
        assertEquals(Reports.LATER, Reports.outcome(200, "text/html", "ok", true));
        assertEquals(Reports.LATER, Reports.outcome(200, "", "<!DOCTYPE html><p>Sign in", true));
    }

    @Test
    public void refusedForGoodOrTriedAgain() {
        assertEquals(Reports.REFUSED, Reports.outcome(400, JSON, "{\"error\":\"invalid_report\"}", false));
        assertEquals(Reports.REFUSED, Reports.outcome(413, JSON, "", false));
        for (int later : new int[]{408, 429, 500, 503, 302}) {
            assertEquals(String.valueOf(later), Reports.LATER, Reports.outcome(later, JSON, "", false));
        }
        // A web page with an error is the host's, not the report server's verdict.
        assertEquals(Reports.LATER, Reports.outcome(403, "text/html; charset=UTF-8", "<html>", false));
    }
}
