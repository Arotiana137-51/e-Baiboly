package com.ebaiboly.ancien;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * "Teny ho anao", the menu's Widget (TenyHoAnaoScreen.tsx, useTenyHoAnao.ts,
 * EarthSteps.tsx, useEarthTheme.ts): one question per screen on the sand
 * ground. Intro, an optional feeling, the situations to follow (by theme, a
 * sample verse each), their order, then the summary: check-ins, today's
 * verse, the plans with their day, where the verses show, clearing it all.
 * The widget's own parts (putting it on the home screen, its look and guide)
 * come with the widget, lot 13; the state is saved for it already.
 */
public class TenyHoAnaoActivity extends Activity {
    // useEarthTheme: the calm sand-and-paper palette; only the accent follows the theme.
    private int ground, card, quote, chip, ink, muted, line, edge, accent, onAccent, accentText, accentTint;
    private static final Map<String, Integer> THEME_DOT = new HashMap<String, Integer>();

    static {
        THEME_DOT.put("heart", 0xFFC49A86);
        THEME_DOT.put("family", 0xFFC8A96E);
        THEME_DOT.put("health", 0xFFA3AE96);
        THEME_DOT.put("life", 0xFFB9A58C);
        THEME_DOT.put("hardship", 0xFFB5735A);
        THEME_DOT.put("faith", 0xFF8F9A63);
        THEME_DOT.put("joy", 0xFFE2B07A);
    }

    private static final String LENGTH_TITLE = "Fe-potoana isehoany";

    private Palette p;
    private LifeSituations plans;
    private DailyVerses calendar;
    private boolean jesoa, loaded;
    private FrameLayout body;
    /** The stored state (ended plans kept until the next change) and the copy being edited. */
    private TenyStore.State state = TenyStore.EMPTY, draft, draftBase;
    private String step = "feeling";
    private boolean startedEmpty, confirmClear, showAll;
    /** null, a feeling id, or "unsure" ("Misafidy ny tsy hilaza"). */
    private String feeling, openTheme;
    /** The open sample: "default" (today's calendar verse), a situation id, or null; and its verse once read. */
    private String sampleId;
    private String[] sample, todayVerse;
    private final Background reader = new Background();

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        jesoa = "jesoa".equals(getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("jesus_name", "jesosy"));
        int color = p.accent;
        if (p.dark) {
            ground = 0xFF1E1A16; card = 0xFF2A241F; quote = 0xFF332C25; chip = 0xFF3A3129;
            ink = 0xFFEDE4D8; muted = 0xFFB5A898; line = 0xFF3E352D; edge = 0xFF5A4E43;
        } else {
            ground = 0xFFF3ECE2; card = 0xFFFBF7F1; quote = 0xFFF1E8DC; chip = 0xFFEADFD1;
            ink = 0xFF2E2924; muted = 0xFF6B5F53; line = 0xFFE7DCCD; edge = 0xFFD2C2AE;
        }
        // Checked on the chip, the surface closest to the text's own tone.
        accentText = ColorMath.readableAccent(color, chip);
        int[] fill = ColorMath.accentFill(p.dark ? accentText : color);
        accent = fill[0];
        onAccent = fill[1];
        accentTint = ColorMath.mixHex(card, color, p.dark ? 0.2f : 0.12f);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(ground);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(header());
        body = new FrameLayout(this);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);

        new Background().later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                plans = TenyStore.plans(TenyHoAnaoActivity.this);
                calendar = TenyStore.calendar(TenyHoAnaoActivity.this);
                return TenyStore.load(TenyHoAnaoActivity.this, plans);
            }

            public void show(Object result) {
                if (result == null) {
                    finish();
                    return;
                }
                state = (TenyStore.State) result;
                loaded = true;
                render();
            }
        }, 0);
    }

    /** A calm header on the sand ground, for this screen only: the back arrow and "Widget" in ink. */
    private View header() {
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(ground);
        TextView back = Ui.centered(this, "←", 24, ink, false);
        back.setContentDescription("Hiverina");
        back.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56)));
        bar.addView(Ui.text(this, "Widget", 18, ink, true));
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            getWindow().setStatusBarColor(ground);
            if (Build.VERSION.SDK_INT >= 23 && !p.dark) {
                getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
        }
        return bar;
    }

    // ---- State (useTenyHoAnao) ----

    /** The live plans only, as the screen shows them. */
    private List<LifeSituations.Active> live(TenyStore.State s) {
        List<LifeSituations.Active> out = new ArrayList<LifeSituations.Active>();
        int today = TenyStore.today();
        for (LifeSituations.Active a : s.situations) if (plans.isLive(a, today)) out.add(a);
        return out;
    }

    private void apply(TenyStore.State next) {
        state = next;
        TenyStore.save(this, next);
        // The widget feed and the verse reminders follow every change (lots 12 and 13).
        render();
    }

    /** A change to the list starts from positions frozen at today. */
    private TenyStore.State frozen() {
        return TenyStore.rebase(plans, state, TenyStore.today());
    }

    private void edit(String from) {
        startedEmpty = live(state).isEmpty();
        draftBase = frozen();
        draft = draftBase;
        step = from;
        render();
    }

    private void cancelEditing() {
        draft = null;
        render();
    }

    private void toggleDraft(String id) {
        for (LifeSituations.Active a : draft.situations) {
            if (a.id.equals(id)) {
                draft = TenyStore.remove(draft, id);
                render();
                return;
            }
        }
        // Ticked again: it comes back as it was, keeping its start and place in its plan.
        LifeSituations.Active kept = null;
        for (LifeSituations.Active a : draftBase.situations) if (a.id.equals(id)) kept = a;
        if (kept != null) {
            List<LifeSituations.Active> next = new ArrayList<LifeSituations.Active>(draft.situations);
            next.add(kept);
            draft = draft.with(next);
        } else {
            draft = TenyStore.add(draft, id, TenyStore.today());
        }
        render();
    }

    private void commitDraft() {
        TenyStore.State d = draft;
        draft = null;
        apply(d);
    }

    // ---- Screens ----

    /** The page shown last and its scroll, kept while it is only redrawn (a tick, a sample). */
    private String shownPage;
    private ScrollView scroller;

    private void render() {
        if (!loaded) return;
        final int y = scroller != null ? scroller.getScrollY() : 0;
        body.removeAllViews();
        scroller = null;
        List<LifeSituations.Active> shown = live(state);
        String page;
        if (draft != null && step.equals("feeling")) {
            page = step;
            feelingStep(shown);
        } else if (draft != null && step.equals("choose")) {
            page = step;
            chooseStep();
        } else if (draft != null && step.equals("order")) {
            page = step;
            orderStep();
        } else if (!shown.isEmpty()) {
            page = "summary";
            summary(shown);
        } else {
            page = "intro";
            intro();
        }
        if (page.equals(shownPage) && scroller != null) {
            final ScrollView sv = scroller;
            sv.post(new Runnable() {
                public void run() {
                    sv.scrollTo(0, y);
                }
            });
        }
        shownPage = page;
    }

    private boolean firstSetup() {
        return draft != null ? startedEmpty : live(state).isEmpty();
    }

    /** The steps this person will actually see, for the dots (no widget step before lot 13). */
    private int[] dots(String s) {
        List<String> steps = new ArrayList<String>();
        if (firstSetup()) steps.add("intro");
        steps.add("feeling");
        if (!"unsure".equals(feeling)) steps.add("choose");
        if ((draft != null ? draft : state).situations.size() > 1) steps.add("order");
        return new int[]{steps.size(), steps.indexOf(s)};
    }

    private void leave() {
        finish();
    }

    private ScrollView scroll(LinearLayout content, boolean tight) {
        ScrollView sv = new ScrollView(this);
        sv.setVerticalFadingEdgeEnabled(false);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(Ui.dp(this, 24), Ui.dp(this, 8), Ui.dp(this, 24), Ui.dp(this, tight ? 12 : 32));
        sv.addView(content);
        scroller = sv;
        return sv;
    }

    /** A column with its footer under it. */
    private void page(View content, View footer) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        if (footer != null) col.addView(footer);
        body.addView(col);
    }

    /** gap: the space a View gets above it in a stack (RN gap). */
    private LinearLayout.LayoutParams gap(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }

    private TextView serif(String s, float size, int lineHeight, int color) {
        TextView t = Ui.text(this, s, size, color, false);
        t.setTypeface(Typeface.SERIF, Typeface.BOLD);
        Ui.lineHeight(t, lineHeight);
        return t;
    }

    private void comingSoon() {
        Toast.makeText(this, "Ho avy tsy ho ela amin'ity version ity.", Toast.LENGTH_SHORT).show();
    }

    private View whatIsWidget() {
        TextView t = Ui.centered(this, "Inona ilay widget? ›", 16, accentText, true);
        t.setMinHeight(Ui.dp(this, 44));
        t.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), 0);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                comingSoon(); // WidgetGuide: lot 13
            }
        });
        return t;
    }

    private void intro() {
        LinearLayout c = new LinearLayout(this);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.addView(new Sunrise(this), new LinearLayout.LayoutParams(Ui.dp(this, 160), Ui.dp(this, 92 + 12)));
        TextView title = serif("Teny ho anao", 34, 40, ink);
        title.setGravity(Gravity.CENTER);
        c.addView(title, gap(18));
        TextView text = Ui.text(this, "Eto no misafidy ny teny hiseho ao amin'ny widget. Teny ampaherezana anao"
                + " mifanaraka amin'izay toe-javatra hiainanao.", 18, ink, false);
        text.setGravity(Gravity.CENTER);
        Ui.lineHeight(text, 28);
        c.addView(text, gap(18));
        c.addView(whatIsWidget(), gap(18));
        ScrollView sv = scroll(c, false);
        sv.setFillViewport(true);
        c.setGravity(Gravity.CENTER);
        c.setPadding(Ui.dp(this, 28), 0, Ui.dp(this, 28), 0);
        page(sv, footer(dots("intro"), "Hanohy", new Runnable() {
            public void run() {
                edit("feeling");
            }
        }, "Tsy izao", new Runnable() {
            public void run() {
                leave();
            }
        }));
    }

    private void feelingStep(List<LifeSituations.Active> shown) {
        LinearLayout c = new LinearLayout(this);
        c.addView(serif("Manahoana ny toe-ponao ankehitriny?", 25, 31, ink));
        // Under the question, small and in italics (MG1865 text, as in the reader).
        SpannableStringBuilder ep = new SpannableStringBuilder("“Mankanesa aty amiko, ianareo rehetra izay miasa fatratra"
                + " sy mavesatra entana, fa Izaho no hanome anareo fitsaharana.” ");
        int at = ep.length();
        ep.append("Matio 11:28");
        ep.setSpan(new StyleSpan(Typeface.BOLD), at, ep.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView epigraph = Ui.text(this, ep, 13, muted, false);
        epigraph.setTypeface(Typeface.SERIF, Typeface.ITALIC);
        Ui.lineHeight(epigraph, 19);
        c.addView(epigraph, gap(10));
        // Some choose not to say, and that choice comes first, only before a first choice.
        if (shown.isEmpty()) {
            c.addView(tile("Misafidy ny tsy hilaza", 0, "Ny programa tsotra no hiseho eo amin'ny widget.",
                    "unsure".equals(feeling), new Runnable() {
                        public void run() {
                            feeling = "unsure".equals(feeling) ? null : "unsure";
                            render();
                        }
                    }), gap(10));
        }
        // Optional: a feeling brings what may fit to the top, ticks nothing. Two per row.
        LinearLayout row = null;
        for (int i = 0; i < plans.feelings.size(); i++) {
            final String id = plans.feelings.get(i)[0];
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                c.addView(row, gap(i == 0 ? 10 : 12));
            }
            LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.FILL_PARENT, 1);
            if (i % 2 == 1) tl.leftMargin = Ui.dp(this, 12);
            row.addView(tile(plans.feelings.get(i)[1], art(id), null, id.equals(feeling), new Runnable() {
                public void run() {
                    feeling = id.equals(feeling) ? null : id;
                    showAll = false;
                    render();
                }
            }), tl);
        }
        // Choosing not to say ends here, keeping the Fampaherezana tsotra.
        page(scroll(c, true), footer(dots("feeling"), "unsure".equals(feeling) ? "Vita" : "Manaraka", new Runnable() {
            public void run() {
                if (!"unsure".equals(feeling)) {
                    step = "choose";
                    render();
                    return;
                }
                draft = null;
                leave();
            }
        }, "Hiverina", new Runnable() {
            public void run() {
                cancelEditing();
            }
        }));
    }

    private int art(String feelingId) {
        return getResources().getIdentifier("feeling_" + feelingId, "drawable", getPackageName());
    }

    /** FeelingTile: a picture and its word, centred, ticked in the corner when chosen; a hint makes it wide. */
    private View tile(String label, int artId, String hint, boolean on, final Runnable press) {
        FrameLayout f = new FrameLayout(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(this, hint != null ? 28 : 12), Ui.dp(this, hint != null ? 10 : 7),
                Ui.dp(this, hint != null ? 28 : 12), Ui.dp(this, hint != null ? 10 : 7));
        if (hint == null) box.setMinimumHeight(Ui.dp(this, 76));
        f.setBackgroundDrawable(framed(on ? accentTint : card, on ? accentText : line, 2, 18));
        if (artId != 0) {
            ImageView img = new ImageView(this);
            img.setImageResource(artId);
            box.addView(img, new LinearLayout.LayoutParams(Ui.dp(this, 40), Ui.dp(this, 40)));
        }
        TextView t = Ui.centered(this, label, 17, ink, true);
        Ui.lineHeight(t, 22);
        box.addView(t);
        if (hint != null) {
            TextView h = Ui.centered(this, hint, 13, muted, false);
            Ui.lineHeight(h, 17);
            box.addView(h);
        }
        f.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, ViewGroup.LayoutParams.FILL_PARENT));
        if (on) {
            TextView tick = Ui.text(this, "✓", 18, accentText, true);
            FrameLayout.LayoutParams kl = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.RIGHT);
            kl.topMargin = Ui.dp(this, 6);
            kl.rightMargin = Ui.dp(this, 10);
            f.addView(tick, kl);
        }
        f.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                press.run();
            }
        });
        return f;
    }

    private void chooseStep() {
        final int count = draft.situations.size();
        Set<String> chosen = new HashSet<String>();
        for (LifeSituations.Active a : draft.situations) chosen.add(a.id);
        LinearLayout c = new LinearLayout(this);
        c.addView(serif("Safidio ny karazana teny fampaherezana tianao hiseho eo amin'ny widget", 23, 30, ink));
        TextView lead = Ui.text(this, "Azonao atao ny misafidy maromaro.", 16, muted, false);
        Ui.lineHeight(lead, 24);
        c.addView(lead, gap(12));
        // The general calendar: ticked until a situation is chosen, and ticking it again clears them.
        c.addView(choice(null, "Fampaherezana tsotra", "Andininy iray isan'andro", count == 0, "default",
                new Runnable() {
                    public void run() {
                        draft = draft.with(new ArrayList<LifeSituations.Active>());
                        render();
                    }
                }, true), gap(20));
        String picked = null;
        for (String[] f : plans.feelings) if (f[0].equals(feeling)) picked = f[1];
        if (picked != null) {
            LinearLayout fc = new LinearLayout(this);
            fc.setGravity(Gravity.CENTER_VERTICAL);
            fc.setMinimumHeight(Ui.dp(this, 40));
            fc.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 14), 0);
            fc.setBackgroundDrawable(Ui.rounded(this, chip, 20, 0));
            ImageView img = new ImageView(this);
            img.setImageResource(art(feeling));
            fc.addView(img, new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)));
            TextView ft = Ui.text(this, "Ny safidinao · " + picked, 14, ink, true);
            ft.setPadding(Ui.dp(this, 6), 0, 0, 0);
            fc.addView(ft);
            fc.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    step = "feeling";
                    render();
                }
            });
            LinearLayout.LayoutParams fl = gap(12);
            fl.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            c.addView(fc, fl);
            for (String id : plans.feelingSituations.get(feeling)) {
                LifeSituations.Situation s = plans.byId(id);
                if (s != null) c.addView(situationChoice(s, chosen.contains(id), true), gap(12));
            }
            if (!showAll) {
                LinearLayout more = new LinearLayout(this);
                more.setGravity(Gravity.CENTER_VERTICAL);
                more.setMinimumHeight(Ui.dp(this, 52));
                more.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
                GradientDrawable dash = new GradientDrawable();
                dash.setCornerRadius(Ui.dp(this, 18));
                dash.setStroke(Ui.dp(this, 1.5f), edge, Ui.dp(this, 5), Ui.dp(this, 4));
                more.setBackgroundDrawable(dash);
                more.addView(Ui.text(this, "Hijery ny toe-javatra rehetra", 17, ink, true),
                        new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                more.addView(Ui.text(this, "▾", 16, muted, true));
                more.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        showAll = true;
                        render();
                    }
                });
                c.addView(more, gap(12));
            }
        }
        // Every situation, by theme, one theme open at a time.
        if (picked == null || showAll) {
            for (final String[] theme : plans.themes) {
                List<LifeSituations.Situation> list = new ArrayList<LifeSituations.Situation>();
                for (LifeSituations.Situation s : plans.all) if (theme[0].equals(plans.themeOf.get(s.id))) list.add(s);
                int ticked = 0;
                for (LifeSituations.Situation s : list) if (chosen.contains(s.id)) ticked++;
                final boolean open = theme[0].equals(openTheme);
                LinearLayout tc = new LinearLayout(this);
                tc.setOrientation(LinearLayout.VERTICAL);
                tc.setBackgroundDrawable(framed(card, line, 1.5f, 18));
                LinearLayout head = new LinearLayout(this);
                head.setGravity(Gravity.CENTER_VERTICAL);
                head.setMinimumHeight(Ui.dp(this, 60));
                head.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
                View dot = new View(this);
                dot.setBackgroundDrawable(Ui.rounded(this, THEME_DOT.get(theme[0]).intValue(), 6, 0));
                head.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12)));
                TextView tt = Ui.text(this, theme[1], 17, ink, true);
                Ui.lineHeight(tt, 22);
                LinearLayout.LayoutParams ttl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                ttl.leftMargin = Ui.dp(this, 12);
                ttl.rightMargin = Ui.dp(this, 12);
                head.addView(tt, ttl);
                head.addView(Ui.text(this, ticked > 0 ? ticked + " / " + list.size() : String.valueOf(list.size()), 14,
                        ticked > 0 ? accentText : muted, false));
                head.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        openTheme = open ? null : theme[0];
                        render();
                    }
                });
                tc.addView(head);
                if (open) {
                    LinearLayout tb = new LinearLayout(this);
                    tb.setOrientation(LinearLayout.VERTICAL);
                    tb.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), Ui.dp(this, 6));
                    for (LifeSituations.Situation s : list) tb.addView(situationChoice(s, chosen.contains(s.id), false));
                    tc.addView(tb);
                }
                c.addView(tc, gap(12));
            }
        }
        page(scroll(c, false), footer(dots("choose"), count > 1 ? "Manaraka" : "Vita", new Runnable() {
            public void run() {
                if (count > 1) {
                    step = "order";
                    render();
                    return;
                }
                commitDraft();
                // Fampaherezana tsotra: no plan to sum up, back where the person came from.
                if (count == 0) leave();
            }
        }, "Hiverina", new Runnable() {
            public void run() {
                step = "feeling";
                render();
            }
        }));
    }

    private View situationChoice(final LifeSituations.Situation s, boolean chosen, boolean framed) {
        return choice(s, null, null, chosen, s.id, new Runnable() {
            public void run() {
                toggleDraft(s.id);
            }
        }, framed);
    }

    /**
     * SituationChoice: the top ticks it; "Ohatra" is its own button and opens the
     * plan's first verse underneath (sampleKey "default": today's calendar verse).
     */
    private View choice(LifeSituations.Situation plan, String label, String hint, boolean chosen,
                        final String sampleKey, final Runnable toggle, boolean framed) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        if (framed) {
            box.setBackgroundDrawable(framed(card, chosen ? accentText : line, 2, 18));
            box.setPadding(Ui.dp(this, 18), Ui.dp(this, 12), Ui.dp(this, 16), Ui.dp(this, 10));
        } else {
            box.setBackgroundDrawable(topLine());
            box.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        }
        LinearLayout main = new LinearLayout(this);
        main.setGravity(Gravity.CENTER_VERTICAL);
        main.setMinimumHeight(Ui.dp(this, 44));
        View content;
        if (plan != null) {
            content = facts(plan, -1);
        } else {
            LinearLayout l = new LinearLayout(this);
            l.setOrientation(LinearLayout.VERTICAL);
            TextView t = Ui.text(this, label, 17, ink, true);
            Ui.lineHeight(t, 22);
            l.addView(t);
            TextView h = Ui.text(this, hint, 14, muted, false);
            Ui.lineHeight(h, 19);
            l.addView(h);
            content = l;
        }
        main.addView(content, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView check = Ui.centered(this, chosen ? "✓" : "", 15, onAccent, true);
        check.setBackgroundDrawable(chosen ? framed(accent, accent, 2, 14) : framed(0, accentText, 2, 14));
        LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28));
        cl.leftMargin = Ui.dp(this, 12);
        main.addView(check, cl);
        main.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggle.run();
            }
        });
        box.addView(main);
        final boolean open = sampleKey.equals(sampleId);
        TextView link = Ui.text(this, open ? "Ohatra ▾" : "Ohatra ▸", 14, accentText, true);
        link.setPadding(0, Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        link.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openSample(open ? null : sampleKey);
            }
        });
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        box.addView(link, ll);
        if (open && sample != null) {
            LinearLayout q = new LinearLayout(this);
            q.setOrientation(LinearLayout.VERTICAL);
            q.setBackgroundDrawable(Ui.rounded(this, quote, 12, 0));
            q.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            q.addView(verseQuote(sample, false));
            LinearLayout.LayoutParams ql = gap(4);
            ql.bottomMargin = Ui.dp(this, 6);
            box.addView(q, ql);
        }
        return box;
    }

    /** Opens a sample and reads its verse (cleared first, so another never shows meanwhile). */
    private void openSample(final String key) {
        sampleId = key;
        sample = null;
        render();
        if (key == null) return;
        final LifeSituations.Verse ref;
        if (key.equals("default")) {
            String[] ymd = LifeSituations.isoDay(TenyStore.today()).split("-");
            ref = calendar.forDate(Integer.parseInt(ymd[0]), Integer.parseInt(ymd[1]), Integer.parseInt(ymd[2]));
        } else {
            ref = plans.byId(key).verses.get(0);
        }
        reader.later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                return DailyVerses.read(TenyHoAnaoActivity.this, ref, jesoa);
            }

            public void show(Object result) {
                if (!key.equals(sampleId)) return;
                sample = (String[]) result;
                render();
            }
        }, 0);
    }

    /** VerseQuote: the verse in the phone's serif, its reference after a short accent rule. */
    private View verseQuote(String[] verse, boolean large) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        TextView text = Ui.text(this, verse[1], large ? 23 : 17, ink, false);
        text.setTypeface(Typeface.SERIF);
        Ui.lineHeight(text, large ? 33 : 26);
        v.addView(text);
        LinearLayout ref = new LinearLayout(this);
        ref.setGravity(Gravity.CENTER_VERTICAL);
        View rule = new View(this);
        rule.setBackgroundColor(accentText);
        ref.addView(rule, new LinearLayout.LayoutParams(Ui.dp(this, 24), Math.max(1, Ui.dp(this, 1.5f))));
        TextView r = Ui.text(this, verse[0], 14, accentText, true);
        r.setPadding(Ui.dp(this, 10), 0, 0, 0);
        ref.addView(r);
        v.addView(ref, gap(10));
        return v;
    }

    private static String lengthText(LifeSituations.Situation s) {
        return s.days > 0 ? s.days + " andro" : "Tsy voafetra";
    }

    /** A check-in before the plan's end (season and long plans) is said up front. */
    private static String cadenceText(LifeSituations.Situation s) {
        return s.checkEvery < (s.days > 0 ? s.days : Integer.MAX_VALUE) ? "Fanontaniana isaky ny " + s.checkEvery + " andro" : null;
    }

    /** PlanFacts: its subject under a small label, the length tag, the cadence, and the day reached (shown >= 0). */
    private View facts(LifeSituations.Situation s, int shown) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        TextView label = Ui.text(this, "Loahevitra", 13, muted, true);
        Ui.lineHeight(label, 17);
        f.addView(label);
        TextView title = Ui.text(this, s.label, 17, ink, true);
        Ui.lineHeight(title, 22);
        f.addView(title, gap(2));
        LinearLayout.LayoutParams tl = gap(6);
        tl.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        f.addView(lengthTag(s), tl);
        String cadence = cadenceText(s);
        if (cadence != null) {
            TextView c = Ui.text(this, cadence, 14, muted, false);
            Ui.lineHeight(c, 19);
            f.addView(c, gap(6));
        }
        if (shown >= 0 && s.days > 0) f.addView(progress(shown, s.days), gap(6 + 4));
        return f;
    }

    /** LengthTag: "Fe-potoana isehoany:" and the length, on the chip colour, 8 radius. */
    private View lengthTag(LifeSituations.Situation s) {
        Flow tag = new Flow(this, 6);
        tag.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));
        tag.setBackgroundDrawable(Ui.rounded(this, chip, 8, 0));
        TextView l = Ui.text(this, LENGTH_TITLE + ":", 13, muted, true);
        Ui.lineHeight(l, 19);
        tag.addView(l);
        TextView v = Ui.text(this, lengthText(s), 15, ink, true);
        Ui.lineHeight(v, 19);
        tag.addView(v);
        return tag;
    }

    /** PlanProgress: a 6-high bar and "shown / days". */
    private View progress(final int shown, final int days) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View bar = new View(this) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            protected void onDraw(Canvas c) {
                float r = getHeight() / 2f;
                paint.setColor(line);
                c.drawRoundRect(new RectF(0, 0, getWidth(), getHeight()), r, r, paint);
                paint.setColor(accentText);
                c.drawRoundRect(new RectF(0, 0, getWidth() * (float) shown / days, getHeight()), r, r, paint);
            }
        };
        row.addView(bar, new LinearLayout.LayoutParams(0, Ui.dp(this, 6), 1));
        TextView n = Ui.text(this, shown + " / " + days, 14, muted, false);
        n.setPadding(Ui.dp(this, 10), 0, 0, 0);
        row.addView(n);
        return row;
    }

    private void orderStep() {
        LinearLayout c = new LinearLayout(this);
        c.addView(serif("Alaharo araka izay tianao", 23, 30, ink));
        TextView lead = Ui.text(this, "Andininy iray isan'andro, mifandimby araka io filaharana io.", 16, muted, false);
        Ui.lineHeight(lead, 24);
        c.addView(lead, gap(12));
        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundDrawable(Ui.rounded(this, card, 20, 0));
        list.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        for (int i = 0; i < draft.situations.size(); i++) {
            final LifeSituations.Active a = draft.situations.get(i);
            LifeSituations.Situation s = plans.byId(a.id);
            if (s == null) continue;
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            if (i > 0) row.setBackgroundDrawable(topLine());
            row.addView(Ui.text(this, String.valueOf(i + 1), 17, accentText, true),
                    new LinearLayout.LayoutParams(Ui.dp(this, 24), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(facts(s, -1), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(arrow("▲", "Atsangano", i == 0, new Runnable() {
                public void run() {
                    draft = TenyStore.move(draft, a.id, -1);
                    render();
                }
            }));
            row.addView(arrow("▼", "Ampidino", i == draft.situations.size() - 1, new Runnable() {
                public void run() {
                    draft = TenyStore.move(draft, a.id, 1);
                    render();
                }
            }));
            list.addView(row);
        }
        c.addView(list, gap(12));
        page(scroll(c, false), footer(dots("order"), "Vita", new Runnable() {
            public void run() {
                commitDraft();
            }
        }, "Hiverina", new Runnable() {
            public void run() {
                step = "choose";
                render();
            }
        }));
    }

    private View arrow(String glyph, String name, boolean disabled, final Runnable run) {
        TextView t = Ui.centered(this, glyph, 16, muted, true);
        t.setContentDescription(name);
        t.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)));
        if (disabled) {
            fade(t, 0.35f);
        } else {
            t.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    run.run();
                }
            });
        }
        return t;
    }

    private static void fade(View v, float alpha) {
        AlphaAnimation a = new AlphaAnimation(alpha, alpha);
        a.setFillAfter(true);
        v.startAnimation(a);
    }

    private void summary(final List<LifeSituations.Active> shownPlans) {
        final int today = TenyStore.today();
        Map<String, Integer> positions = plans.planPositions(state.situations, today, state.since);
        LinearLayout c = new LinearLayout(this);
        boolean first = true;
        // A check-in takes the place of the verse.
        for (final LifeSituations.Active a : plans.checkInsDue(today, shownPlans)) {
            LifeSituations.Situation s = plans.byId(a.id);
            if (s == null) continue;
            LinearLayout hero = hero();
            TextView q = serif("Mbola ao amin'ny « " + s.label + " » ve ianao?", 24, 32, ink);
            q.setGravity(Gravity.CENTER);
            hero.addView(q);
            LinearLayout.LayoutParams tl = gap(16);
            tl.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            tl.gravity = Gravity.CENTER_HORIZONTAL;
            hero.addView(lengthTag(s), tl);
            if (s.days > 0) {
                Integer at = positions.get(a.id);
                hero.addView(progress(at == null ? 0 : at.intValue(), s.days), gap(16 + 4));
            }
            hero.addView(pill("Mbola eo", "filled", new Runnable() {
                public void run() {
                    apply(TenyStore.stillIn(frozen(), a.id, today));
                }
            }), gap(16));
            hero.addView(pill("Efa nihatsara", "outline", new Runnable() {
                public void run() {
                    apply(TenyStore.remove(frozen(), a.id));
                }
            }), gap(12));
            hero.addView(pill("Toe-javatra hafa", "quiet", new Runnable() {
                public void run() {
                    // This one ends, and the steps open to choose another.
                    apply(TenyStore.remove(frozen(), a.id));
                    edit("feeling");
                }
            }), gap(12));
            c.addView(hero, first ? gap(0) : gap(12));
            first = false;
        }
        if (todayVerse != null) {
            LinearLayout hero = hero();
            TextView eyebrow = Ui.text(this, "NY TENY ANIO", 13, muted, true);
            if (Build.VERSION.SDK_INT >= 21) eyebrow.setLetterSpacing(0.8f / 13);
            hero.addView(eyebrow);
            hero.addView(verseQuote(todayVerse, true), gap(16));
            c.addView(hero, first ? gap(0) : gap(12));
            first = false;
        }
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        head.addView(Ui.text(this, "Ny karazana teny ho anao", 15, ink, true),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView ovay = Ui.text(this, "Ovay", 15, accentText, true);
        ovay.setMinHeight(Ui.dp(this, 44));
        ovay.setGravity(Gravity.CENTER_VERTICAL);
        ovay.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        ovay.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                edit("choose");
            }
        });
        head.addView(ovay);
        c.addView(head, gap(first ? 8 : 12 + 8));
        LinearLayout planCard = cardBox();
        boolean safety = false;
        for (int i = 0; i < shownPlans.size(); i++) {
            LifeSituations.Situation s = plans.byId(shownPlans.get(i).id);
            if (s == null) continue;
            safety |= s.safetyNote;
            Integer at = positions.get(s.id);
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            if (i > 0) row.setBackgroundDrawable(topLine());
            row.addView(facts(s, at == null ? 0 : at.intValue()), gap(0));
            planCard.addView(row);
        }
        c.addView(planCard, gap(12));
        if (safety) {
            // NOTE: the RN app asks to confirm 117 (national emergency number) before release.
            TextView note = Ui.text(this, "Raha mavesatra loatra ny alahelo na olana manjo anao, manantona mpitsabo na"
                    + " mpitondra fivavahana, na antsoy ny 117.", 14, ink, false);
            Ui.lineHeight(note, 21);
            note.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 14));
            note.setBackgroundDrawable(Ui.rounded(this, chip, 16, 0));
            c.addView(note, gap(12));
        }
        TextView where = Ui.text(this, "Aiza no hisehoany?", 15, ink, true);
        where.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        c.addView(where, gap(12 + 8));
        LinearLayout switches = cardBox();
        switches.addView(switchRow("Ao amin'ny widget", null, state.onWidget, false, new Runnable() {
            public void run() {
                apply(new TenyStore.State(state.situations, state.since, !state.onWidget, state.inReminders));
            }
        }));
        switches.addView(switchRow("Ao amin'ny fampahatsiahivana",
                "Ho an'ny fampahatsiahivana « Sakafom-panahy » ao amin'ny Ora famakiana tiana.",
                state.inReminders, true, new Runnable() {
                    public void run() {
                        apply(new TenyStore.State(state.situations, state.since, state.onWidget, !state.inReminders));
                    }
                }));
        c.addView(switches, gap(12));
        c.addView(linkRow("Lokon'ny widget"), gap(12));
        c.addView(linkRow("Inona ilay widget?"), gap(12));
        if (confirmClear) {
            LinearLayout hero = hero();
            TextView t = Ui.text(this, "Hofafana daholo ve ny toe-javatra rehetra voafidy?", 17, ink, true);
            Ui.lineHeight(t, 22);
            hero.addView(t);
            hero.addView(pill("Fafao", "filled", new Runnable() {
                public void run() {
                    confirmClear = false;
                    apply(TenyStore.EMPTY);
                }
            }), gap(16));
            hero.addView(pill("Aoka izay", "quiet", new Runnable() {
                public void run() {
                    confirmClear = false;
                    render();
                }
            }), gap(12));
            c.addView(hero, gap(12));
        } else {
            TextView clear = Ui.centered(this, "Fafao ny zava-drehetra", 16, muted, true);
            clear.setMinHeight(Ui.dp(this, 48));
            clear.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    confirmClear = true;
                    render();
                }
            });
            c.addView(clear, gap(12));
        }
        page(scroll(c, false), null);
        loadTodayVerse(today);
    }

    /** "Ny teny anio": the verse the widget shows today, read once per change. */
    private String todayKey;

    private void loadTodayVerse(int today) {
        final LifeSituations.Verse ref = TenyStore.todaysRef(plans, calendar, state, today);
        final String key = ref == null ? "-" : ref.b + ":" + ref.c + ":" + ref.v + "-" + ref.to + "/" + state.onWidget;
        if (key.equals(todayKey)) return;
        todayKey = key;
        if (ref == null) {
            if (todayVerse != null) {
                todayVerse = null;
                render();
            }
            return;
        }
        new Background().later(new Background.Task() {
            public void loading() {
            }

            public Object work() throws Exception {
                return DailyVerses.read(TenyHoAnaoActivity.this, ref, jesoa);
            }

            public void show(Object result) {
                if (!key.equals(todayKey)) return;
                todayVerse = (String[]) result;
                render();
            }
        }, 0);
    }

    private LinearLayout hero() {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackgroundDrawable(Ui.rounded(this, card, 24, 0));
        h.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 22));
        return h;
    }

    private LinearLayout cardBox() {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setBackgroundDrawable(Ui.rounded(this, card, 20, 0));
        b.setPadding(Ui.dp(this, 18), 0, Ui.dp(this, 18), 0);
        return b;
    }

    private View linkRow(String label) {
        LinearLayout row = cardBox();
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 56));
        TextView t = Ui.text(this, label, 17, ink, true);
        row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Ui.text(this, "›", 16, muted, true));
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                comingSoon(); // WidgetLook / WidgetGuide: lot 13
            }
        });
        return row;
    }

    private View switchRow(String title, String hint, boolean on, boolean lined, final Runnable toggle) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(this, 60));
        row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        if (lined) row.setBackgroundDrawable(topLine());
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        TextView t = Ui.text(this, title, 17, ink, true);
        Ui.lineHeight(t, 22);
        text.addView(t);
        if (hint != null) {
            TextView h = Ui.text(this, hint, 14, muted, false);
            Ui.lineHeight(h, 19);
            text.addView(h);
        }
        row.addView(text, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Toggle s = new Toggle(this, on);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 32));
        sl.leftMargin = Ui.dp(this, 12);
        row.addView(s, sl);
        row.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                toggle.run();
            }
        });
        return row;
    }

    /** The phone's switch, drawn (it only came with Android 4.0): track edge / accent, thumb in the card colour. */
    private final class Toggle extends View {
        private final boolean on;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Toggle(Context c, boolean on) {
            super(c);
            this.on = on;
        }

        @Override
        protected void onDraw(Canvas c) {
            float h = getHeight(), w = getWidth(), u = getResources().getDisplayMetrics().density;
            paint.setColor(on ? accentText : edge);
            c.drawRoundRect(new RectF(0, h / 2 - 9 * u, w, h / 2 + 9 * u), 9 * u, 9 * u, paint);
            // The native thumb's elevation, so a card-coloured thumb still shows on the card.
            float r = 11 * u, x = on ? w - r - u : r + u;
            paint.setColor(0x40000000);
            c.drawCircle(x, h / 2 + u, r + 0.5f * u, paint);
            paint.setColor(card);
            c.drawCircle(x, h / 2, r, paint);
        }
    }

    /** Pill: the step's action filled, the others outlined ("quiet" for the one that changes nothing). */
    private View pill(String label, String kind, final Runnable run) {
        boolean filled = kind.equals("filled");
        int color = filled ? onAccent : kind.equals("outline") ? accentText : ink;
        TextView b = Ui.centered(this, label, 17, color, true);
        b.setMinHeight(Ui.dp(this, 54));
        b.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), Ui.dp(this, 12));
        b.setBackgroundDrawable(filled ? Ui.rounded(this, accent, 27, 0)
                : framed(0, kind.equals("outline") ? accentText : edge, 1.5f, 27));
        Ui.dimWhenPressed(b);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                run.run();
            }
        });
        return b;
    }

    /** StepFooter: the step dots, the next step as a wide pill, the quiet way back as text under it. */
    private View footer(int[] dots, String next, Runnable onNext, String back, final Runnable onBack) {
        LinearLayout f = new LinearLayout(this);
        f.setOrientation(LinearLayout.VERTICAL);
        f.setBackgroundColor(ground);
        f.setPadding(Ui.dp(this, 24), Ui.dp(this, 14), Ui.dp(this, 24), Ui.dp(this, 12));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER);
        for (int i = 0; i < dots[0]; i++) {
            View d = new View(this);
            d.setBackgroundDrawable(Ui.rounded(this, i == dots[1] ? accentText : edge, 3, 0));
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(Ui.dp(this, i == dots[1] ? 20 : 6), Ui.dp(this, 6));
            if (i > 0) dl.leftMargin = Ui.dp(this, 8);
            row.addView(d, dl);
        }
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.bottomMargin = Ui.dp(this, 12);
        f.addView(row, rl);
        f.addView(pill(next, "filled", onNext));
        TextView b = Ui.centered(this, back, 16, muted, true);
        b.setMinHeight(Ui.dp(this, 48));
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                onBack.run();
            }
        });
        f.addView(b);
        return f;
    }

    /** A rounded fill with a border (width in dp). */
    private GradientDrawable framed(int fill, int border, float width, float radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(Ui.dp(this, radius));
        d.setStroke(Ui.dp(this, width), border);
        return d;
    }

    /** rowLine: a 1-wide line along the top. */
    private android.graphics.drawable.Drawable topLine() {
        return new TopLine(line, Ui.dp(this, 1));
    }

    /** Draws only a line of the given height at the top of its bounds. */
    private static final class TopLine extends android.graphics.drawable.Drawable {
        private final Paint paint = new Paint();
        private final int height;

        TopLine(int color, int height) {
            paint.setColor(color);
            this.height = height;
        }

        @Override
        public void draw(Canvas c) {
            android.graphics.Rect b = getBounds();
            c.drawRect(b.left, b.top, b.right, b.top + height, paint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(android.graphics.ColorFilter cf) {
        }

        @Override
        public int getOpacity() {
            return android.graphics.PixelFormat.TRANSLUCENT;
        }
    }

    /** The intro's rising sun, washed from the theme colour into the ground. */
    private final class Sunrise extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Sunrise(Context c) {
            super(c);
        }

        private int tone(float t) {
            return ColorMath.mixHex(ground, accentText, t);
        }

        @Override
        protected void onDraw(Canvas c) {
            float u = getResources().getDisplayMetrics().density, base = 92 * u - 1.5f * u, cx = 80 * u;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * u);
            half(c, 75 * u, tone(0.25f), false, cx, base, u);
            half(c, 55 * u, tone(0.45f), false, cx, base, u);
            half(c, 32 * u, tone(0.3f), true, cx, base, u);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(tone(0.45f));
            c.drawRect(0, 92 * u - 1.5f * u, 160 * u, 92 * u, paint);
        }

        private void half(Canvas c, float r, int color, boolean filled, float cx, float base, float u) {
            paint.setColor(color);
            paint.setStyle(filled ? Paint.Style.FILL : Paint.Style.STROKE);
            float inset = filled ? 0 : 0.75f * u;
            c.save();
            c.clipRect(cx - r, base - r, cx + r, base);
            c.drawOval(new RectF(cx - r + inset, base - r + inset, cx + r - inset, base + r - inset), paint);
            c.restore();
        }
    }
}
