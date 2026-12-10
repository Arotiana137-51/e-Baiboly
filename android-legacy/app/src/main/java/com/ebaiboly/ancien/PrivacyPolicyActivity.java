package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;

/**
 * The privacy policy (PrivacyPolicyScreen.tsx), in Malagasy then English: the
 * RN text itself, from assets/privacy-policy.txt (scripts/legacyTexts.mjs). The
 * buttons speak the language on screen. Mandatory on the first launch: accept
 * and go on to the colours, or refuse and leave the app.
 */
public class PrivacyPolicyActivity extends Activity {
    private static final String ACCEPTED = "privacy_policy_accepted_v1";
    /** "Tsy manaiky": the reader under it closes too. */
    static boolean refused;
    private Palette p;
    private boolean mandatory, english;
    private TextView agree, close;
    private View englishCard;

    static boolean accepted(SharedPreferences prefs) {
        return "true".equals(prefs.getString(ACCEPTED, null));
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        mandatory = getIntent().getBooleanExtra("mandatory", false);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(mandatory ? Ui.rootHeader(this, p, "Privacy Policy")
                : Ui.stackHeader(this, p, "Privacy Policy", null));

        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        c.setPadding(pad, pad, pad, Ui.dp(this, 8));
        TextView title = Ui.text(this, "Politique de confidentialité", 22, p.textPrimary, true);
        title.setPadding(0, 0, 0, pad);
        c.addView(title);
        String[] texts = {"", ""};
        try {
            texts = TenyStore.asset(this, "privacy-policy.txt").replace("\r", "").split("\n=====\n");
        } catch (IOException e) {
            // packed with the app: always there
        }
        c.addView(card("MG", texts[0]), under(16));
        englishCard = card("EN", texts[1]);
        c.addView(englishCard, under(16));
        ScrollView sv = new ScrollView(this) {
            @Override
            protected void onScrollChanged(int l, int t, int ol, int ot) {
                super.onScrollChanged(l, t, ol, ot);
                boolean now = t >= englishCard.getTop();
                if (now == english) return;
                english = now;
                label();
            }
        };
        sv.addView(c);
        column.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));

        View rule = new View(this);
        rule.setBackgroundColor(p.divider);
        column.addView(rule, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, Ui.dp(this, 1)));
        LinearLayout footer = new LinearLayout(this);
        footer.setGravity(Gravity.RIGHT);
        footer.setPadding(pad, pad, pad, pad);
        final SharedPreferences prefs = getSharedPreferences(Palette.PREFS, MODE_PRIVATE);
        if (mandatory || !accepted(prefs)) {
            agree = button(0xFFFFFFFF, p.accent, 0, new Runnable() {
                public void run() {
                    prefs.edit().putString(ACCEPTED, "true").commit();
                    if (mandatory) {
                        startActivity(new Intent(PrivacyPolicyActivity.this, PersonalizationActivity.class)
                                .putExtra("firstRun", true));
                    }
                    finish();
                }
            });
            LinearLayout.LayoutParams al = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            al.rightMargin = Ui.dp(this, 12);
            footer.addView(agree, al);
        }
        // Refusing is as easy as accepting: it leaves the app, which asks again next time.
        close = button(p.textPrimary, 0, p.divider, new Runnable() {
            public void run() {
                refused = mandatory;
                finish();
            }
        });
        footer.addView(close);
        column.addView(footer);
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        label();
    }

    private void label() {
        if (agree != null) agree.setText(english ? "I agree" : "Ekeko");
        close.setText(!mandatory ? "Close" : english ? "Decline" : "Tsy manaiky");
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        return mandatory && code == KeyEvent.KEYCODE_BACK || super.onKeyDown(code, e);
    }

    private LinearLayout.LayoutParams under(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, bottom);
        return lp;
    }

    private TextView button(int ink, int fill, int border, final Runnable run) {
        TextView b = Ui.centered(this, "", 14, ink, true);
        b.setPadding(Ui.dp(this, 16), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 12));
        b.setBackgroundDrawable(Ui.rounded(this, fill, 10, border));
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }

    private View card(String language, String text) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 18);
        card.setPadding(pad, pad, pad, pad);
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, p.divider));
        TextView badge = Ui.text(this, language, 11, p.accent, true);
        badge.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        badge.setBackgroundDrawable(Ui.rounded(this, 0x1F0066CC, 999, 0));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bl.bottomMargin = Ui.dp(this, 10);
        card.addView(badge, bl);
        TextView body = Ui.text(this, lines(text), 15, p.textSecondary, false);
        Ui.lineHeight(body, 24);
        card.addView(body);
        return card;
    }

    /** renderPolicyLines: the first line is the title, "## " a heading, "- " a bullet, the date small and slanted. */
    private CharSequence lines(String text) {
        SpannableStringBuilder out = new SpannableStringBuilder();
        String[] all = text.split("\n", -1);
        for (int i = 0; i < all.length; i++) {
            String line = all[i];
            int from = out.length();
            boolean heading = line.startsWith("## ");
            if (heading) out.append(line.substring(3));
            else if (i > 0 && line.startsWith("- ")) out.append("• ").append(line.substring(2));
            else out.append(line);
            if (i == 0 || heading) {
                span(out, new StyleSpan(Typeface.BOLD), from);
                span(out, new ForegroundColorSpan(p.textPrimary), from);
            }
            if (i == 0) span(out, size(17), from);
            if (line.startsWith("Nohavaozina farany:") || line.startsWith("Last updated:")) {
                span(out, new StyleSpan(Typeface.ITALIC), from);
                span(out, size(12), from);
            }
            if (i < all.length - 1) out.append("\n");
        }
        return out;
    }

    private AbsoluteSizeSpan size(int sp) {
        return new AbsoluteSizeSpan(Math.round(sp * getResources().getDisplayMetrics().scaledDensity));
    }

    private static void span(SpannableStringBuilder out, Object what, int from) {
        out.setSpan(what, from, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
