package com.ebaiboly.ancien;

import android.app.Activity;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;

/**
 * "Misy version vaovao" (appUpdate.ts and UpdatePromptModal.tsx, the side of a
 * copy installed from the site): docs/download/latest.json names the newest
 * build for old phones under "ancien": {"versionCode", "url", "sha256"};
 * without it, nothing is offered. Once answered, the same version waits three
 * days. From Android 4.1, like every request.
 *
 * "Havaozina": the RN app opens the download page, but these phones' browsers
 * refuse its certificates (seen on Android 4.4, 11 Dec. 2026). So the app
 * downloads the APK itself, through the report server it already trusts,
 * checks its SHA-256 and hands it to Android's installer, which also checks
 * the signature against the installed app. From Android 7.0 the page again.
 */
final class Updates {
    private static final String PAGE = Net.SITE + "/download/", ANSWERED = "appUpdate.answered";
    static final long ASK_AGAIN_MS = 3L * 24 * 60 * 60 * 1000;
    private static final String APK = "update.apk";
    private static final Background WORKER = new Background();

    /** The reader, when it can show a sheet: in front, no tutorial running. */
    interface Ready {
        boolean ready();
    }

    /** What latest.json offers: the version, and where and what to download. */
    static final class Offer {
        final int code;
        final String url, sha256;

        Offer(int code, String url, String sha256) {
            this.code = code;
            this.url = url;
            this.sha256 = sha256;
        }
    }

    static void check(final Activity a, final Ready ready) {
        if (!Net.available()) return;
        a.deleteFile(APK); // one left from an earlier update
        final SharedPreferences prefs = a.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE);
        WORKER.later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws IOException, JSONException, PackageManager.NameNotFoundException {
                Net.Answer r = Net.request(Net.site("download/latest.json"), null);
                JSONObject ancien = r.status == 200 ? new JSONObject(r.body).optJSONObject("ancien") : null;
                Object code = ancien == null ? null : ancien.opt("versionCode");
                int installed = a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionCode;
                if (!(code instanceof Integer) || ((Integer) code).intValue() <= installed) return null;
                JSONObject last = new JSONObject(prefs.getString(ANSWERED, "{}"));
                if (!offer(((Integer) code).intValue(), last.optInt("versionCode"), last.optLong("at"),
                        System.currentTimeMillis())) return null;
                return new Offer(((Integer) code).intValue(), ancien.optString("url"), ancien.optString("sha256"));
            }

            public void show(Object offer) {
                if (offer != null && ready.ready()) ask(a, prefs, (Offer) offer);
            }
        }, 0);
    }

    /** shouldOffer: not the same version again within three days of an answer. */
    static boolean offer(int available, int answered, long at, long now) {
        return !(answered == available && now - at < ASK_AGAIN_MS);
    }

    private static void ask(final Activity a, final SharedPreferences prefs, final Offer offer) {
        Palette p = Palette.of(a);
        TextView body = Ui.text(a, "Misy fanavaozana ny e-Baiboly.", 17, p.textPrimary, false);
        Ui.lineHeight(body, 25);
        body.setPadding(Ui.dp(a, 20), Ui.dp(a, 16), Ui.dp(a, 20), Ui.dp(a, 16));
        SheetDialog.show(a, "Misy version vaovao", body, "Avy eo", "Havaozina", new Runnable() {
            public void run() {
                String apk = Net.apk(offer.url);
                // World-readable files for the installer exist up to Android 6.0.
                if (Build.VERSION.SDK_INT < 24 && apk != null && offer.sha256.matches("[0-9a-f]{64}")) {
                    download(a, apk, offer.sha256);
                    return;
                }
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PAGE)));
                } catch (ActivityNotFoundException e) {
                    // no browser on this phone
                }
            }
        }, new Runnable() {
            public void run() {
                try {
                    prefs.edit().putString(ANSWERED, new JSONObject().put("versionCode", offer.code)
                            .put("at", System.currentTimeMillis()).toString()).commit();
                } catch (JSONException e) {
                    // numbers only: can't happen
                }
            }
        });
    }

    /** The APK with a progress bar; Ajanony stops it. Then the installer, or a word that it failed. */
    @SuppressWarnings("deprecation") // ProgressDialog and MODE_WORLD_READABLE: what Android 4.1 to 6.0 have
    private static void download(final Activity a, final String url, final String sha256) {
        // Malagasy wording to be checked by the owner.
        final ProgressDialog bar = new ProgressDialog(a);
        bar.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        bar.setMax(100);
        bar.setMessage("Maka ny version vaovao…");
        bar.setCancelable(true);
        final boolean[] stop = new boolean[1];
        bar.setButton(DialogInterface.BUTTON_NEGATIVE, "Ajanony", new DialogInterface.OnClickListener() {
            public void onClick(DialogInterface d, int which) {
                stop[0] = true;
            }
        });
        bar.setOnCancelListener(new DialogInterface.OnCancelListener() {
            public void onCancel(DialogInterface d) {
                stop[0] = true;
            }
        });
        bar.show();
        new Thread(new Runnable() {
            public void run() {
                boolean done = false;
                try {
                    OutputStream out = a.openFileOutput(APK, Context.MODE_WORLD_READABLE);
                    try {
                        done = sha256.equals(Net.download(url, out, new Net.Progress() {
                            public void at(final int percent) {
                                a.runOnUiThread(new Runnable() {
                                    public void run() {
                                        bar.setProgress(percent);
                                    }
                                });
                            }

                            public boolean stopped() {
                                return stop[0];
                            }
                        }));
                    } finally {
                        out.close();
                    }
                } catch (IOException e) {
                    android.util.Log.w("ancien", "update download: " + e);
                }
                final boolean ok = done;
                a.runOnUiThread(new Runnable() {
                    public void run() {
                        if (bar.isShowing()) bar.dismiss();
                        if (stop[0]) {
                            a.deleteFile(APK);
                        } else if (!ok) {
                            a.deleteFile(APK);
                            Toast.makeText(a, "Tsy azo ny version vaovao. Andramo indray rehefa avy eo.",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            install(a);
                        }
                    }
                });
            }
        }).start();
    }

    private static void install(Activity a) {
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(Uri.fromFile(new File(a.getFilesDir(), APK)), "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            a.startActivity(i);
        } catch (ActivityNotFoundException e) {
            // no installer: can't happen on a phone
        }
    }

    private Updates() {}
}
