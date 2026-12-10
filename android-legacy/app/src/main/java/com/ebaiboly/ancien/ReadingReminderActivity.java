package com.ebaiboly.ancien;

import android.app.Activity;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.AlphaAnimation;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.TimePicker;

import java.util.Calendar;
import java.util.List;

/**
 * "Ora famakiana tiana" (ReadingReminderScreen.tsx): the reminder slots, each
 * with its switch, a tap to edit and ✕ to remove; up to five; the editor (what
 * is sent, how it shows, how often, which day, what time); and the soft ask
 * before the phone's own permission request (Android 13 and later).
 */
public class ReadingReminderActivity extends Activity {
    // Placeholder MG copy in the RN app, index 0 (Sunday) .. 6 (Saturday).
    private static final String[] DAY_LABELS = {"Alahady", "Alatsinainy", "Talata", "Alarobia", "Alakamisy", "Zoma",
            "Sabotsy"};
    private static final String[] DAY_SHORT = {"Alh", "Alt", "Tal", "Alr", "Alk", "Zom", "Sab"};
    private static final int ASK = 1;

    private Palette p;
    private LinearLayout list;
    private List<Reminders.Slot> slots;

    // The editor's draft.
    private Dialog editor;
    private LinearLayout editorBody;
    private String editingId, draftKind, draftFrequency, draftTime;
    private boolean draftProminent, permissionDenied;
    private int draftDay;
    /** What runs once notifications are allowed (pendingActionRef). */
    private Runnable pending;

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        p = Palette.of(this);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(p.backgroundPrimary);
        if (Build.VERSION.SDK_INT >= 14) root.setFitsSystemWindows(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(Ui.stackHeader(this, p, "Ora famakiana tiana", null));
        ScrollView sv = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 32));
        sv.addView(list);
        column.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 0, 1));
        root.addView(column);
        Ui.blueLightVeil(root, p);
        setContentView(root);
        render();
    }

    private LinearLayout.LayoutParams below(int top) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, top);
        return lp;
    }

    private static String summary(Reminders.Slot s) {
        String when = s.weekly() ? DAY_LABELS[s.dayOfWeek < 0 ? 0 : s.dayOfWeek] + " • " + s.time
                : "Isan'andro • " + s.time;
        if (!s.verse()) return when;
        return "Andinin-teny • " + when + (Boolean.TRUE.equals(s.prominent) ? " • mipoitra" : "");
    }

    private void render() {
        slots = Reminders.load(this);
        list.removeAllViews();
        TextView subtitle = Ui.text(this, "Fampahatsiarovana tsy tery hamaky ny Baiboly, amin'ny ora sy fotoana tianao."
                + " Azonao ampiana maromaro — isan'andro, isan-kerinandro, na impiry isan'andro no tianao.", 14,
                p.textSecondary, false);
        Ui.lineHeight(subtitle, 20);
        list.addView(subtitle);
        if (slots.isEmpty()) {
            TextView empty = Ui.text(this, "Mbola tsy misy fampahatsiarovana. Ampio iray.", 14, p.textSecondary, false);
            empty.setTypeface(Typeface.DEFAULT, Typeface.ITALIC);
            list.addView(empty, below(16));
        } else {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 12, p.divider));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            for (int i = 0; i < slots.size(); i++) {
                if (i > 0) {
                    View line = new View(this);
                    line.setBackgroundColor(p.divider);
                    LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT, 1);
                    ll.topMargin = ll.bottomMargin = Ui.dp(this, 10);
                    card.addView(line, ll);
                }
                card.addView(slotRow(slots.get(i)));
            }
            list.addView(card, below(16));
        }
        final boolean atCap = slots.size() >= Reminders.MAX_SLOTS;
        TextView add = Ui.centered(this, "+ Ampio fampahatsiarovana", 14, p.accent, true);
        add.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 12));
        add.setBackgroundDrawable(Ui.rounded(this, 0, 10, p.accent));
        if (atCap) {
            AlphaAnimation a = new AlphaAnimation(0.4f, 0.4f);
            a.setFillAfter(true);
            add.startAnimation(a);
        } else {
            add.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    openEditor(null);
                }
            });
        }
        list.addView(add, below(slots.isEmpty() ? 16 : 12));
        if (atCap) {
            TextView cap = Ui.centered(this, "Feno ny " + Reminders.MAX_SLOTS + " fampahatsiarovana azo ampiana.", 12,
                    p.textSecondary, false);
            list.addView(cap, below(8));
        }
    }

    private View slotRow(final Reminders.Slot s) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        Toggle t = new Toggle(this, s.enabled, s.enabled ? p.accent : 0xFF767577, s.enabled ? 0xFFFFFFFF : 0xFFF4F3F4);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (s.enabled) {
                    Reminders.save(ReadingReminderActivity.this, s.enabled(false));
                    render();
                    return;
                }
                whenAllowed(new Runnable() {
                    public void run() {
                        Reminders.save(ReadingReminderActivity.this, s.enabled(true));
                        render();
                    }
                });
            }
        });
        row.addView(t, new LinearLayout.LayoutParams(Ui.dp(this, 52), Ui.dp(this, 32)));
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(Ui.text(this, summary(s), 15, p.textPrimary, true));
        TextView hint = Ui.text(this, "Tsindrio hanova", 12, p.textSecondary, false);
        Ui.lineHeight(hint, 17);
        text.addView(hint, below(2));
        text.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                openEditor(s);
            }
        });
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        tl.leftMargin = Ui.dp(this, 12);
        row.addView(text, tl);
        TextView remove = Ui.centered(this, "✕", 16, p.textSecondary, true);
        remove.setContentDescription("Fafao");
        remove.setPadding(Ui.dp(this, 8 + 10), Ui.dp(this, 6 + 10), Ui.dp(this, 8 + 10), Ui.dp(this, 6 + 10));
        remove.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Reminders.delete(ReadingReminderActivity.this, s.id);
                render();
            }
        });
        // hitSlop 10: the padding grows the target, the negative margin keeps the layout.
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.rightMargin = -Ui.dp(this, 10);
        row.addView(remove, rl);
        return row;
    }

    // ---- Permission (requestPermissionOrRun, the soft ask) ----

    private void whenAllowed(Runnable action) {
        if (Reminders.allowed(this)) {
            action.run();
            return;
        }
        pending = action;
        final Dialog ask = modal();
        LinearLayout card = card(ask);
        card.addView(title("Ora famakiana tiana"));
        TextView body = Ui.text(this, "Mila alalana hampiseho fampahatsiarovana ny finday mba hampahatsiahivana anao"
                + " hamaky ny Baiboly.", 14, p.textSecondary, false);
        Ui.lineHeight(body, 20);
        card.addView(body);
        card.addView(actions("Tsy izao", new Runnable() {
            public void run() {
                ask.dismiss();
                pending = null;
            }
        }, "Alefaso", new Runnable() {
            public void run() {
                ask.dismiss();
                askPhone();
            }
        }));
        ask.show();
    }

    /** notifee.requestPermission: the phone asks from Android 13; before, only its settings can turn them back on. */
    private void askPhone() {
        Reminders.prepare(this);
        if (Build.VERSION.SDK_INT >= 33 && !Reminders.allowed(this)) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, ASK);
            return;
        }
        answered();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        if (code == ASK) answered();
    }

    private void answered() {
        if (Reminders.allowed(this)) {
            permissionDenied = false;
            if (pending != null) pending.run();
        } else {
            permissionDenied = true;
            if (editor != null && editor.isShowing()) fillEditor();
        }
        pending = null;
    }

    // ---- The editor ----

    private void openEditor(Reminders.Slot s) {
        if (s == null && slots.size() >= Reminders.MAX_SLOTS) return;
        int today = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1;
        editingId = s == null ? null : s.id;
        draftKind = s == null ? null : s.kind;
        // A new verse reminder rings: "Mangina" stays one tap away.
        draftProminent = s == null || Boolean.TRUE.equals(s.prominent);
        draftFrequency = s == null ? "daily" : s.frequency;
        draftDay = s == null || s.dayOfWeek < 0 ? today : s.dayOfWeek;
        draftTime = s == null ? "07:00" : s.time;
        permissionDenied = false;
        editor = modal();
        LinearLayout card = card(editor);
        ScrollView sv = new ScrollView(this);
        editorBody = new LinearLayout(this);
        editorBody.setOrientation(LinearLayout.VERTICAL);
        sv.addView(editorBody);
        card.addView(sv);
        fillEditor();
        editor.show();
    }

    private void fillEditor() {
        editorBody.removeAllViews();
        editorBody.addView(title(editingId != null ? "Ovay ny fampahatsiarovana" : "Fampahatsiarovana vaovao"));
        editorBody.addView(choices("Inona no alefa?", new String[][]{
                {"Fampahatsiarovana", "Hafatra fohy: \"Tonga ny fotoana hamakiana ny Baiboly.\" Tsy misy andininy ao."},
                {"Andinin-teny", "Andinin-teny iray avy ao amin'ny Baiboly, hafa isan'andro. Tsindrio dia misokatra eo"
                        + " ny Baiboly."}}, "verse".equals(draftKind) ? 1 : 0, new Pick() {
            public void pick(int i) {
                draftKind = i == 1 ? "verse" : null;
            }
        }));
        if ("verse".equals(draftKind)) {
            editorBody.addView(choices("Ahoana no fisehony?", new String[][]{
                    {"Mipoitra sy misy feo", "Mipoitra eo amin'ny écran sady maneno ny finday. Hita eo amin'ny"
                            + " écran mihidy koa ny andininy."},
                    {"Mangina", "Tsy maneno, tsy mipoitra. Hita ao amin'ny lisitry ny notifications ihany rehefa"
                            + " sokafanao."}}, draftProminent ? 0 : 1, new Pick() {
                public void pick(int i) {
                    draftProminent = i == 0;
                }
            }));
        }
        editorBody.addView(choices("Impiry?", new String[][]{
                {"Isan'andro", "Isan'andro, amin'ny ora fidinao eto ambany."},
                {"Isan-kerinandro", "Indray mandeha isan-kerinandro, amin'ny andro sy ny ora fidinao eto ambany."}},
                "weekly".equals(draftFrequency) ? 1 : 0, new Pick() {
                    public void pick(int i) {
                        draftFrequency = i == 1 ? "weekly" : "daily";
                    }
                }));
        if ("weekly".equals(draftFrequency)) {
            editorBody.addView(label("Andro inona?"));
            Flow days = new Flow(this, 8);
            for (int d = 0; d < 7; d++) {
                final int day = d;
                boolean active = d == draftDay;
                TextView pill = Ui.centered(this, DAY_SHORT[d], 12, active ? 0xFFFFFFFF : p.accent, true);
                pill.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
                pill.setBackgroundDrawable(Ui.rounded(this, active ? p.accent : 0, 999, p.accent));
                pill.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        draftDay = day;
                        fillEditor();
                    }
                });
                days.addView(pill);
            }
            LinearLayout.LayoutParams dl = below(6);
            dl.bottomMargin = Ui.dp(this, 12);
            editorBody.addView(days, dl);
        }
        editorBody.addView(label("Amin'ny firy?"));
        TextView time = Ui.centered(this, draftTime, 20, p.accent, true);
        time.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        time.setBackgroundDrawable(Ui.rounded(this, 0, 10, p.accent));
        time.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                String[] hm = draftTime.split(":");
                new TimePickerDialog(pickerTheme(), new TimePickerDialog.OnTimeSetListener() {
                    public void onTimeSet(TimePicker view, int h, int m) {
                        draftTime = (h < 10 ? "0" : "") + h + ":" + (m < 10 ? "0" : "") + m;
                        fillEditor();
                    }
                }, Integer.parseInt(hm[0]), Integer.parseInt(hm[1]), true).show();
            }
        });
        LinearLayout.LayoutParams tl = below(8);
        tl.bottomMargin = Ui.dp(this, 8);
        editorBody.addView(time, tl);
        if (permissionDenied) {
            TextView denied = Ui.text(this, "Tsy nomena alalana ny fampahatsiarovana. Afaka ovaina ao amin'ny"
                    + " paramaetatry ny finday.", 12, p.textSecondary, false);
            Ui.lineHeight(denied, 17);
            editorBody.addView(denied, below(10 + 2));
            TextView open = Ui.text(this, "Sokafy ny paramaetatra", 14, p.accent, true);
            open.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    startActivity(new Intent("android.settings.APPLICATION_DETAILS_SETTINGS",
                            Uri.fromParts("package", getPackageName(), null)));
                }
            });
            editorBody.addView(open, below(6));
        }
        editorBody.addView(actions("Aoka izay", new Runnable() {
            public void run() {
                editor.dismiss();
            }
        }, "Tahirizo", new Runnable() {
            public void run() {
                save();
            }
        }));
    }

    /** PickerThemeModule: the phone's time picker in the app's colour, from Android 5. */
    private android.content.Context pickerTheme() {
        if (Build.VERSION.SDK_INT < 21) return this;
        android.view.ContextThemeWrapper c = new android.view.ContextThemeWrapper(this, p.dark
                ? android.R.style.Theme_Material : android.R.style.Theme_Material_Light);
        String chosen = getSharedPreferences(Palette.PREFS, MODE_PRIVATE).getString("primary_color", null);
        String id = Palette.options(this).get(0)[0];
        for (String[] o : Palette.options(this)) if (o[1].equalsIgnoreCase(chosen)) id = o[0];
        int style = getResources().getIdentifier("PickerAccent_" + id, "style", getPackageName());
        if (style != 0) c.getTheme().applyStyle(style, true);
        return c;
    }

    private void save() {
        final Reminders.Slot slot = new Reminders.Slot(editingId != null ? editingId : Reminders.newId(), true,
                draftKind, "verse".equals(draftKind) ? Boolean.valueOf(draftProminent) : null, draftTime,
                draftFrequency, "weekly".equals(draftFrequency) ? draftDay : -1);
        whenAllowed(new Runnable() {
            public void run() {
                Reminders.save(ReadingReminderActivity.this, slot);
                render();
                editor.dismiss();
            }
        });
    }

    private interface Pick {
        void pick(int index);
    }

    /** ChoiceRow: a small label, the pills, and what the selected pill will do. */
    private View choices(String name, String[][] options, int selected, final Pick onPick) {
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);
        block.addView(label(name));
        LinearLayout pills = new LinearLayout(this);
        for (int i = 0; i < options.length; i++) {
            final int index = i;
            boolean active = i == selected;
            TextView pill = Ui.centered(this, options[i][0], 13, active ? 0xFFFFFFFF : p.accent, true);
            pill.setPadding(Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8));
            pill.setBackgroundDrawable(Ui.rounded(this, active ? p.accent : 0, 999, p.accent));
            pill.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) {
                    onPick.pick(index);
                    fillEditor();
                }
            });
            LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
            if (i > 0) pl.leftMargin = Ui.dp(this, 10);
            pills.addView(pill, pl);
        }
        block.addView(pills, below(6));
        TextView hint = Ui.text(this, options[selected][1], 12, p.textSecondary, false);
        Ui.lineHeight(hint, 17);
        block.addView(hint, below(6 + 2));
        LinearLayout.LayoutParams bl = below(0);
        bl.bottomMargin = Ui.dp(this, 14);
        block.setLayoutParams(bl);
        return block;
    }

    private TextView label(String s) {
        return Ui.text(this, s, 12, p.textPrimary, true);
    }

    private TextView title(String s) {
        TextView t = Ui.text(this, s, 17, p.textPrimary, true);
        t.setPadding(0, 0, 0, Ui.dp(this, 12));
        return t;
    }

    /** modalActions: right-aligned, the quiet one first, then the filled one. */
    private View actions(String quiet, final Runnable onQuiet, String main, final Runnable onMain) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        TextView q = Ui.text(this, quiet, 14, p.textPrimary, true);
        q.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
        q.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                onQuiet.run();
            }
        });
        row.addView(q);
        TextView m = Ui.text(this, main, 14, 0xFFFFFFFF, true);
        m.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), Ui.dp(this, 10));
        m.setBackgroundDrawable(Ui.rounded(this, p.accent, 10, 0));
        Ui.dimWhenPressed(m);
        m.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                onMain.run();
            }
        });
        LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        ml.leftMargin = Ui.dp(this, 12);
        row.addView(m, ml);
        return row;
    }

    /** Modal transparent, fade: the dimmed backdrop closes it, like onRequestClose. */
    private Dialog modal() {
        final Dialog d = new Dialog(this, android.R.style.Theme_Translucent_NoTitleBar);
        d.getWindow().setWindowAnimations(android.R.style.Animation_Toast);
        if (Build.VERSION.SDK_INT >= 21) {
            // An RN Modal leaves the status bar as it was.
            d.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            d.getWindow().setStatusBarColor(getWindow().getStatusBarColor());
        }
        return d;
    }

    private LinearLayout card(final Dialog d) {
        FrameLayout backdrop = new FrameLayout(this);
        backdrop.setBackgroundColor(0x59000000);
        backdrop.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24));
        backdrop.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                d.dismiss();
            }
        });
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true); // a tap on the card stays on the card
        card.setBackgroundDrawable(Ui.rounded(this, p.backgroundSecondary, 14, 0));
        card.setPadding(Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18), Ui.dp(this, 18));
        backdrop.addView(card, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.FILL_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        d.setContentView(backdrop);
        return card;
    }
}
