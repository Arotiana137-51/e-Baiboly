package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.TextView;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

/**
 * "Misy version vaovao" (appUpdate.ts and UpdatePromptModal.tsx, the side of a
 * copy installed from the site): docs/download/latest.json names the newest
 * Ancien build under "ancien": {"versionCode": n}; without it, nothing is
 * offered. "Havaozina" opens the download page. Once answered, the same
 * version waits three days. From Android 4.1, like every request.
 */
final class Updates {
    private static final String PAGE = "https://arotiana137-51.github.io/e-Baiboly/download/",
            ANSWERED = "appUpdate.answered";
    static final long ASK_AGAIN_MS = 3L * 24 * 60 * 60 * 1000;
    private static final Background WORKER = new Background();

    /** The reader, when it can show a sheet: in front, no tutorial running. */
    interface Ready {
        boolean ready();
    }

    static void check(final Activity a, final Ready ready) {
        if (!Net.available()) return;
        final SharedPreferences prefs = a.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
        WORKER.later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws IOException, JSONException, PackageManager.NameNotFoundException {
                Net.Answer r = Net.request(PAGE + "latest.json", null);
                JSONObject ancien = r.status == 200 ? new JSONObject(r.body).optJSONObject("ancien") : null;
                Object code = ancien == null ? null : ancien.opt("versionCode");
                int installed = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
                if (!(code instanceof Integer) || ((Integer) code).intValue() <= installed) return null;
                JSONObject last = new JSONObject(prefs.getString(ANSWERED, "{}"));
                return offer(((Integer) code).intValue(), last.optInt("versionCode"), last.optLong("at"),
                        System.currentTimeMillis()) ? code : null;
            }

            public void show(Object code) {
                if (code != null && ready.ready()) ask(a, prefs, ((Integer) code).intValue());
            }
        }, 0);
    }

    /** shouldOffer: not the same version again within three days of an answer. */
    static boolean offer(int available, int answered, long at, long now) {
        return !(answered == available && now - at < ASK_AGAIN_MS);
    }

    private static void ask(final Activity a, final SharedPreferences prefs, final int code) {
        Palette p = Palette.of(a);
        TextView body = Ui.text(a, "Misy fanavaozana ny e-Baiboly.", 17, p.textPrimary, false);
        Ui.lineHeight(body, 25);
        body.setPadding(Ui.dp(a, 20), Ui.dp(a, 16), Ui.dp(a, 20), Ui.dp(a, 16));
        SheetDialog.show(a, "Misy version vaovao", body, "Avy eo", "Havaozina", new Runnable() {
            public void run() {
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)));
                } catch (ActivityNotFoundException e) {
                    // no browser on this phone
                }
            }
        }, new Runnable() {
            public void run() {
                try {
                    prefs.edit().putString(ANSWERED, new JSONObject().put("versionCode", code)
                            .put("at", System.currentTimeMillis()).toString()).commit();
                } catch (JSONException e) {
                    // numbers only: can't happen
                }
            }
        });
    }

    private Updates() {}
}
