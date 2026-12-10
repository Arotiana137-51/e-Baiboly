package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * First launch, between the colours and the reader (OnboardingGateScreen.tsx):
 * a verse every morning at 7? (asked once, with the phone's permission from
 * Android 13), then whether the person already knows the app, or wants to be
 * shown around. Also the invitation to the worship tutorial, after the first
 * one (CultIntroScreen.tsx, "cult").
 */
public class OnboardingActivity extends Activity {
    private static final String PROMPTED = "settings.dailyVerse.prompted";
    private static final int ASK = 1;
    private Palette p;
    private SharedPreferences prefs;
    /** After the first tutorial: the invitation to the worship one. */
    private boolean cult;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        prefs = getSharedPreferences(Palette.PREFS, MODE_PRIVATE);
        cult = getIntent().getBooleanExtra("cult", false);
        render();
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        return !cult && code == KeyEvent.KEYCODE_BACK || super.onKeyDown(code, e);
    }

    private void render() {
        if (cult) {
            page("Fotoam-pivavahana", "Azonao omanina mialoha ny lisitry ny hira sy ny andinin-tsoratra masina harahina"
                            + " mandritra ny fotoam-pivavahana, ka tsy mila mitady intsony rehefa mivavaka ianareo.\n\nTe hianatra"
                            + " ny fomba fampiasa azy ve ianao izao?", "Eny, ampianaro ahy", new Runnable() {
                        public void run() {
                            setResult(RESULT_OK, new Intent().putExtra("tour", Tutorials.CULT));
                            finish();
                        }
                    }, "Aleo amin'ny manaraka", new Runnable() {
                        public void run() {
                            finish();
                        }
                    });
            return;
        }
        if (prefs.getString(PROMPTED, null) == null) {
            page("Sakafom-panahy isan'andro",
                    "« Tsy mofo ihany no hiveloman'ny olona, fa ny teny rehetra izay aloaky ny vavan'Andriamanitra."
                            + " » (Matio 4:4)\n\nMisakafo in-2 na in-3 isan'andro ny vatanao, ary ny Fanahy?"
                            + " Andinin'tsoratra masina iray isa-maraina amin'ny 7 ora, mba hampahery anao. Azonao ovaina ao"
                            + " amin'ny \"Ora famakiana tiana\" ny ora sy ny feo.",
                    "Eny, tiako", new Runnable() {
                        public void run() {
                            Reminders.prepare(OnboardingActivity.this);
                            if (Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(OnboardingActivity.this)) {
                                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, ASK);
                            } else {
                                verseAnswered(true);
                            }
                        }
                    }, "Tsia, misaotra", new Runnable() {
                        public void run() {
                            verseAnswered(false);
                        }
                    });
            return;
        }
        page("Efa mahay mampiasa ny appli ve ianao?", "Azonao ialana ny fampianarana.", "Ampiasa avy hatrany",
                new Runnable() {
                    public void run() {
                        // The whole succession, not only the first: one leads to the other.
                        Tutorials.markDone(OnboardingActivity.this, Tutorials.ONBOARDING);
                        Tutorials.markDone(OnboardingActivity.this, Tutorials.CULT);
                        finish();
                    }
                }, "Tsia, asehoy ahy", new Runnable() {
                    public void run() {
                        finish();
                    }
                });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == ASK) verseAnswered(true);
    }

    /** The verse pops up with its sound; the slot's own screen changes that. */
    private void verseAnswered(boolean yes) {
        if (yes && Reminders.allowed(this)) {
            Reminders.save(this, new Reminders.Slot(Reminders.DAILY_VERSE_SLOT, true, "verse", Boolean.TRUE, "07:00",
                    "daily", -1));
        }
        prefs.edit().putString(PROMPTED, "true").commit();
        render();
    }

    private void page(String title, String subtitle, String primary, Runnable onPrimary, String secondary,
                      Runnable onSecondary) {
        int accent = p.navBackground;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        // A 480 dp column on tablets.
        int side = Ui.dp(this, 24 + Math.max(0, (Ui.screenDp(this, true) - 48 - 480) / 2));
        c.setPadding(side, Ui.dp(this, 24), side, Ui.dp(this, 32));
        if (cult) {
            c.addView(new HelpActivity.TourIcon(this, "church", accent, p.backgroundPrimary), new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        TextView t = Ui.centered(this, title, 22, p.textPrimary, true);
        t.setPadding(0, Ui.dp(this, 24), 0, 0);
        c.addView(t, fill(0));
        TextView s = Ui.centered(this, subtitle, 15, p.textSecondary, false);
        s.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 28));
        c.addView(s, fill(0));
        c.addView(button(primary, 0xFFFFFFFF, accent, accent, onPrimary), fill(14));
        c.addView(button(secondary, accent, 0, accent, onSecondary), fill(0));
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(c);
        root.addView(sv);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        Ui.statusBar(this, p.backgroundPrimary);
    }

    private LinearLayout.LayoutParams fill(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, bottom);
        return lp;
    }

    private View button(String label, int ink, int fill, int border, final Runnable run) {
        TextView b = Ui.centered(this, label, 16, ink, true);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        b.setBackgroundDrawable(Ui.rounded(this, fill, 999, border));
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }
}
