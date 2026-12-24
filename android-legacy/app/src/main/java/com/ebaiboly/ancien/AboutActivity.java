package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Calendar;

/**
 * "Mombamomba" (AboutScreen.tsx): the rating link, the developer, the project's
 * support, the version and credits, advice, then the two switches (slow phone,
 * screen kept on while reading) and the links. The RN screen also has the Play
 * Store ask for a review by itself: there is no such call outside Play.
 */
public class AboutActivity extends Activity {
    static final String EMAIL = "arotianarandria@proton.me", PHONE = "+261342569879";
    private static final String DEVELOPER = "Arotiana Randrianasolo", PHONE_SHOWN = "+261 34 25 698 79",
            LINKEDIN = "https://www.linkedin.com/in/arotiana/", WEBSITE = "https://arotiana137-51.github.io/e-Baiboly/",
            STORE_ID = "com.ebaiboly.app", KEEP_SCREEN_ON = "@keep_screen_on";
    private Palette p;
    private LinearLayout links;

    /** getKeepScreenOn: on unless turned off. */
    static boolean keepScreenOn(SharedPreferences prefs) {
        return !"false".equals(prefs.getString(KEEP_SCREEN_ON, null));
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Mombamomba", null));
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        c.setPadding(pad, pad, pad, Ui.dp(this, 28));
        TextView title = Ui.text(this, "Mombamomba", 22, p.textPrimary, true);
        title.setPadding(0, 0, 0, pad);
        c.addView(title);

        LinearLayout rate = card(c, "Omeo naoty ny application", "Manampy be ny naoty omenao");
        TextView button = Ui.centered(this, "Hanome naoty", 14, 0xFFFFFFFF, true);
        button.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        button.setBackgroundDrawable(Ui.rounded(this, p.accent, 10, 0));
        Ui.dimWhenPressed(button);
        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (!open("market://details?id=" + STORE_ID)) {
                    open("https://play.google.com/store/apps/details?id=" + STORE_ID);
                }
            }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.topMargin = Ui.dp(this, 4);
        rate.addView(button, bl);

        card(c, "Mpamorona", DEVELOPER, "Mpamorona rindranasa",
                "Aza misalasala mifandray amiko raha misy fanehoan-kevitra, bugs, na soso-kevitra.");
        card(c, "Hanohana ny tetikasa",
                "Ity Application ity dia karakaraina sy hatsaraina amin'ny fotoanako malalaka.",
                "Tena ilaina ny fanampianao ahafahana mitazona ny application ho azon'ny rehetra, ary ny fanampiana"
                        + " ara-bola ataonao dia andoavana ny droits App Store sy ireo hetra sy haba mety hiseho isaky ny"
                        + " firenena ampiasana ny application. Mandraisa anjara amin'ny.",
                "Mobile Money: " + PHONE_SHOWN);
        card(c, "Fampahafantarana", "Version: " + Tutorials.version(this), "Misy amin'ny Android sy iOS.",
                "Concordance: OpenBible.info (CC BY)",
                "Diksionera: Evans sy Randzavola Henri, Diksionera amin' ny Baiboly (Librairie Protestante, 1952)",
                "Baiboly: MG1865. Nodinihina tamin'ny soratra tany am-boalohany (hebreo, aramea, grika) sy ny dikan-teny"
                        + " latina (Vulgata) ny dikan'ny teny sarotra sy ny andininy tsy mazava; ny fanamarihana « Dikany »"
                        + " no manazava azy ireo.");
        card(c, "Torohevitra",
                "Ataovy 'Mise à jour matetika ny Application mba hahazoana fanitsiana sy fanamboarana.",
                "Lazao ny lesoka na tsy fitoviana amin'ny alalan'ny bokotra Tatero.",
                "Hajao ny privacy policy: jereo ny politika raha ilaina.");

        links = card(c, "Rohy");
        fillLinks();
        TextView footer = Ui.centered(this, "© " + Calendar.getInstance().get(Calendar.YEAR) + " " + DEVELOPER, 12,
                p.textSecondary, false);
        footer.setPadding(0, Ui.dp(this, 6), 0, 0);
        c.addView(footer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        ScrollView sv = new ScrollView(this);
        sv.addView(c);
        column.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
    }

    private LinearLayout card(LinearLayout parent, String title, String... lines) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 14);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, p.divider));
        TextView t = Ui.text(this, title, 16, p.navBackground, true);
        t.setPadding(0, 0, 0, Ui.dp(this, 8));
        card.addView(t);
        for (String line : lines) {
            TextView l = Ui.text(this, line, 14, p.textSecondary, false);
            Ui.lineHeight(l, 20);
            l.setPadding(0, 0, 0, Ui.dp(this, 6));
            card.addView(l);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 12);
        parent.addView(card, lp);
        return card;
    }

    private void fillLinks() {
        while (links.getChildCount() > 1) links.removeViewAt(1);
        toggle("settings.lowEndMode", Palette.slowPhone(this), "Ho an'ny finday somary miadana",
                "Tsy mandeha haingana ny telefonanao? Alefaso ity");
        toggle(KEEP_SCREEN_ON, keepScreenOn(getSharedPreferences(Palette.PREFS, MODE_PRIVATE)),
                "Tsy maty ny écran rehefa mamaky", "Toy ny boky misokatra. Vonoy raha te hitsitsy bateria");
        link("Hifandray amin'ny mpamorona", EMAIL, new Intent(Intent.ACTION_VIEW, Uri.parse("mailto:" + EMAIL)));
        link("Finday", PHONE_SHOWN, new Intent(Intent.ACTION_VIEW, Uri.parse("tel:" + PHONE)));
        link("LinkedIn", LINKEDIN, new Intent(Intent.ACTION_VIEW, Uri.parse(LINKEDIN)));
        link("Tranonkala", WEBSITE, new Intent(Intent.ACTION_VIEW, Uri.parse(WEBSITE)));
        link("Privacy Policy", "Sokafy", new Intent(this, PrivacyPolicyActivity.class));
    }

    private void toggle(final String key, final boolean on, String title, String hint) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        row.addView(new Toggle(this, on, on ? p.accent : 0xFF767577, on ? 0xFFFFFFFF : 0xFFF4F3F4),
                new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 32)));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        wl.leftMargin = Ui.dp(this, 12);
        row.addView(words(title, hint), wl);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                getSharedPreferences(Palette.PREFS, MODE_PRIVATE).edit().putString(key, on ? "false" : "true").commit();
                fillLinks();
            }
        });
        links.addView(row);
    }

    private void link(String title, String hint, final Intent open) {
        View row = words(title, hint);
        row.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                open(open);
            }
        });
        links.addView(row);
    }

    private View words(String title, String hint) {
        LinearLayout w = new LinearLayout(this);
        w.setOrientation(LinearLayout.VERTICAL);
        w.addView(Ui.text(this, title, 14, p.accent, true));
        TextView h = Ui.text(this, hint, 12, p.textSecondary, false);
        h.setPadding(0, Ui.dp(this, 2), 0, 0);
        w.addView(h);
        return w;
    }

    private boolean open(String url) {
        return open(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    }

    /** False when no app on the phone can open it. */
    private boolean open(Intent i) {
        try {
            startActivity(i);
            return true;
        } catch (ActivityNotFoundException e) {
            return false;
        }
    }
}
