package com.ebaiboly.ancien;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * On-device state of "Teny ho anao" (services/lifeSituations/situationStore.ts)
 * under the RN key "settings.tenyHoAnao", the same JSON. It is about someone's
 * private life, so it never leaves the phone. The plans and the verse
 * calendar are read once from the app's assets.
 */
final class TenyStore {
    private static final String KEY = "settings.tenyHoAnao";

    /** TenyHoAnaoState: plans in the person's rank order, the day positions were frozen, and where verses show. */
    static final class State {
        final List<LifeSituations.Active> situations;
        final String since;
        final boolean onWidget, inReminders;

        State(List<LifeSituations.Active> situations, String since, boolean onWidget, boolean inReminders) {
            this.situations = situations;
            this.since = since;
            this.onWidget = onWidget;
            this.inReminders = inReminders;
        }

        State with(List<LifeSituations.Active> s) {
            return new State(s, since, onWidget, inReminders);
        }
    }

    static final State EMPTY = new State(new ArrayList<LifeSituations.Active>(), null, true, true);

    private static LifeSituations plans;
    private static DailyVerses calendar;

    static synchronized LifeSituations plans(Context c) throws IOException {
        if (plans == null) plans = LifeSituations.parse(asset(c, "life-situations.txt"));
        return plans;
    }

    static synchronized DailyVerses calendar(Context c) throws IOException {
        if (calendar == null) calendar = DailyVerses.parse(asset(c, "daily-verses.txt"));
        return calendar;
    }

    private static String asset(Context c, String name) throws IOException {
        InputStream in = c.getAssets().open(name);
        try {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }

    /** Today as a day number, on the phone's own calendar. */
    static int today() {
        Calendar c = Calendar.getInstance();
        return LifeSituations.daysFromCivil(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    // ---- Storage (loadTenyHoAnao, saveTenyHoAnao) ----

    static State load(Context c, LifeSituations l) {
        String raw = c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE).getString(KEY, null);
        if (raw == null) return EMPTY;
        try {
            JSONObject o = new JSONObject(raw);
            List<LifeSituations.Active> list = new ArrayList<LifeSituations.Active>();
            JSONArray a = o.optJSONArray("situations");
            for (int i = 0; a != null && i < a.length(); i++) {
                JSONObject s = a.optJSONObject(i);
                if (s == null) continue;
                Object id = s.opt("id"), started = s.opt("startedOn");
                if (!(id instanceof String) || l.byId((String) id) == null || !(started instanceof String)) continue;
                Object checked = s.opt("checkedOn"), shown = s.opt("shown");
                list.add(new LifeSituations.Active((String) id, (String) started,
                        checked instanceof String ? (String) checked : null,
                        shown instanceof Number ? ((Number) shown).intValue() : -1));
            }
            Object since = o.opt("since");
            return new State(list, since instanceof String ? (String) since : null,
                    !Boolean.FALSE.equals(o.opt("onWidget")), !Boolean.FALSE.equals(o.opt("inReminders")));
        } catch (JSONException e) {
            return EMPTY;
        }
    }

    static void save(Context c, State s) {
        try {
            JSONArray a = new JSONArray();
            for (LifeSituations.Active x : s.situations) {
                JSONObject o = new JSONObject().put("id", x.id).put("startedOn", x.startedOn);
                if (x.checkedOn != null) o.put("checkedOn", x.checkedOn);
                if (x.shown >= 0) o.put("shown", x.shown);
                a.put(o);
            }
            JSONObject o = new JSONObject().put("situations", a);
            if (s.since != null) o.put("since", s.since);
            o.put("onWidget", s.onWidget).put("inReminders", s.inReminders);
            c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE).edit().putString(KEY, o.toString()).commit();
            Widget.refresh(c);
        } catch (JSONException e) {
            // not saved, as the RN app warns and goes on
        }
    }

    // ---- Pure transitions ----

    /** rebaseState: positions frozen at today, ended plans dropped, today as the new since. */
    static State rebase(LifeSituations l, State s, int today) {
        return new State(l.rebase(s.situations, s.since, today), LifeSituations.isoDay(today), s.onWidget, s.inReminders);
    }

    static State add(State s, String id, int today) {
        for (LifeSituations.Active a : s.situations) if (a.id.equals(id)) return s;
        List<LifeSituations.Active> next = new ArrayList<LifeSituations.Active>(s.situations);
        next.add(new LifeSituations.Active(id, LifeSituations.isoDay(today), null, -1));
        return s.with(next);
    }

    static State remove(State s, String id) {
        List<LifeSituations.Active> next = new ArrayList<LifeSituations.Active>();
        for (LifeSituations.Active a : s.situations) if (!a.id.equals(id)) next.add(a);
        return s.with(next);
    }

    static State move(State s, String id, int delta) {
        int from = -1;
        for (int i = 0; i < s.situations.size(); i++) if (s.situations.get(i).id.equals(id)) from = i;
        int to = from + delta;
        if (from == -1 || to < 0 || to >= s.situations.size()) return s;
        List<LifeSituations.Active> next = new ArrayList<LifeSituations.Active>(s.situations);
        LifeSituations.Active x = next.get(from);
        next.set(from, next.get(to));
        next.set(to, x);
        return s.with(next);
    }

    /** confirmStillIn: "Mbola eo", the next check-in moves forward. */
    static State stillIn(State s, String id, int today) {
        List<LifeSituations.Active> next = new ArrayList<LifeSituations.Active>();
        for (LifeSituations.Active a : s.situations) {
            next.add(a.id.equals(id) ? new LifeSituations.Active(a.id, a.startedOn, LifeSituations.isoDay(today), a.shown) : a);
        }
        return s.with(next);
    }

    /**
     * todaysWidgetRef: the next plan verse, or the calendar's when there is none
     * (or the plans are kept off the widget); null on a check-in day.
     */
    static LifeSituations.Verse todaysRef(LifeSituations l, DailyVerses d, State s, int today) {
        List<LifeSituations.Active> situations = s.onWidget ? s.situations : new ArrayList<LifeSituations.Active>();
        if (l.isCheckInDay(today, situations)) return null;
        List<LifeSituations.Scheduled> day = l.schedule(situations, today, 1, s.since).get(0);
        if (!day.isEmpty()) return day.get(0).ref;
        String[] ymd = LifeSituations.isoDay(today).split("-");
        return d.forDate(Integer.parseInt(ymd[0]), Integer.parseInt(ymd[1]), Integer.parseInt(ymd[2]));
    }

    private TenyStore() {}
}
