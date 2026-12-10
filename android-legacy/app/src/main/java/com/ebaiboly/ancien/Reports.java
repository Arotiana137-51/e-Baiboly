package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

/**
 * The reports waiting to be sent (issueReportQueue.ts, same key, JSON and
 * server): kept until the server says it has them, tried again each time the
 * reader comes to the front. A report the server refuses for good is dropped
 * alone, so that it never blocks the others. From Android 4.1; before, the
 * person sends it by SMS or e-mail (ReportActivity).
 */
final class Reports {
    private static final String KEY = "issueReportsQueueV1",
            ENDPOINT = "https://smartbaiboly-issue-report.arotianarandria.workers.dev/report";
    static final int SENT = 0, REFUSED = 1, LATER = 2;
    // The server's ceiling for a crash is 8000 characters.
    private static final int MAX_CRASH = 7500;
    private static final Pattern HTML = Pattern.compile("<\\s*!doctype\\s+html|<\\s*html\\b", Pattern.CASE_INSENSITIVE);
    private static final ExecutorService SENDER = Executors.newSingleThreadExecutor();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
    }

    private static JSONArray queue(Context c) {
        try {
            return new JSONArray(prefs(c).getString(KEY, "[]"));
        } catch (JSONException e) {
            return new JSONArray();
        }
    }

    private static String id() {
        return System.currentTimeMillis() + "-" + Long.toHexString(new Random().nextLong() >>> 12);
    }

    private static synchronized void add(Context c, String id, String type, String reference, String text,
                                         String comment) {
        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        iso.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            JSONArray q = queue(c).put(new JSONObject().put("id", id).put("createdAt", iso.format(new Date()))
                    .put("type", type).put("reference", reference).put("text", text).put("comment", comment));
            prefs(c).edit().putString(KEY, q.toString()).commit();
        } catch (JSONException e) {
            // strings only: can't happen
        }
    }

    /** Takes out the reports done with, leaving any added meanwhile. */
    private static synchronized void remove(Context c, Set<String> done) {
        JSONArray left = new JSONArray(), q = queue(c);
        for (int i = 0; i < q.length(); i++) {
            JSONObject r = q.optJSONObject(i);
            if (r != null && !done.contains(r.optString("id"))) left.put(r);
        }
        prefs(c).edit().putString(KEY, left.toString()).commit();
    }

    /** type "bible" or "hymn". */
    static void submit(Context c, String type, String reference, String text, String comment) {
        add(c, id(), type, reference, text, comment);
        flush(c);
    }

    /** flushIssueReports, away from the main thread, one at a time. */
    static void flush(Context context) {
        final Context c = context.getApplicationContext();
        if (!Net.available() || queue(c).length() == 0) return;
        SENDER.execute(new Runnable() {
            public void run() {
                JSONArray q = queue(c);
                if (q.length() == 0) return;
                int all = post(q);
                if (all == LATER) return;
                Set<String> done = new HashSet<String>();
                for (int i = 0; i < q.length(); i++) {
                    JSONObject r = q.optJSONObject(i);
                    // The whole batch was refused: one of them is why, so each goes on its own.
                    if (r != null && (all == SENT || q.length() == 1 || post(new JSONArray().put(r)) != LATER)) {
                        done.add(r.optString("id"));
                    }
                }
                remove(c, done);
            }
        });
    }

    private static int post(JSONArray reports) {
        try {
            Net.Answer a = Net.request(ENDPOINT, new JSONObject().put("reports", reports).toString());
            return outcome(a.status, a.type, a.body, acknowledged(a.body));
        } catch (IOException e) {
            return LATER;
        } catch (JSONException e) {
            return LATER;
        }
    }

    private static boolean acknowledged(String body) {
        try {
            JSONObject o = new JSONObject(body);
            return Boolean.TRUE.equals(o.opt("ok")) || Boolean.TRUE.equals(o.opt("success"))
                    || "ok".equals(o.opt("status")) || "ok".equals(o.opt("result"));
        } catch (JSONException e) {
            return false;
        }
    }

    /**
     * postBatch's verdict. A web page, or a success that doesn't say it has the
     * reports: later. 4xx: refused for good, except 408 and 429. Else later.
     */
    static int outcome(int status, String type, String body, boolean acknowledged) {
        if (type.toLowerCase(Locale.US).contains("text/html") || HTML.matcher(body).find()) return LATER;
        if (status >= 200 && status < 300) return acknowledged ? SENT : LATER;
        return status >= 400 && status < 500 && status != 408 && status != 429 ? REFUSED : LATER;
    }

    // ---- Crashes (crashReporter.ts) ----

    /** Keeps what went wrong for the next launch to send, then lets Android close the app as usual. */
    static void watchCrashes(final Context c) {
        // Only the published app reports, as in the RN app.
        if ((c.getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) return;
        final Thread.UncaughtExceptionHandler own = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
            public void uncaughtException(Thread t, Throwable e) {
                try {
                    String stack = "source: ancien " + Tutorials.version(c) + ", Android "
                            + android.os.Build.VERSION.RELEASE + "\n\nstack:\n" + android.util.Log.getStackTraceString(e);
                    add(c, "crash-" + id(), "crash", e.getClass().getSimpleName() + " (ancien)",
                            cut(String.valueOf(e.getMessage()), 4000), stack.length() > MAX_CRASH
                                    ? stack.substring(0, MAX_CRASH) + "\n…[truncated]" : stack);
                } catch (Throwable again) {
                    // never a second crash from here
                }
                if (own != null) own.uncaughtException(t, e);
            }
        });
    }

    private static String cut(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    private Reports() {}
}
