package com.ebaiboly.ancien;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * "Teny ho anao" (constants/lifeSituations.ts, utils/lifeSituations.ts,
 * utils/isoDay.ts): the verse plans for what a reader is living through, and
 * which plan verse a day gets. The plans come from the app's
 * life-situations.txt (scripts/tenyHoAnaoFixtures.mjs writes it from the RN
 * constants). Days are whole day numbers since 1970-01-01, as RN's dayNumber.
 * Checked against the RN code by LifeSituationsTest.
 */
final class LifeSituations {
    static final int CHECK_IN_GRACE_DAYS = 3;

    /** SituationVerse: book, chapter, verse, last verse (0: one verse), and whether it is a correction verse. */
    static final class Verse {
        final int b, c, v, to;
        final boolean correction;

        Verse(int b, int c, int v, int to, boolean correction) {
            this.b = b;
            this.c = c;
            this.v = v;
            this.to = to;
            this.correction = correction;
        }
    }

    /** LifeSituation: kind short / season / long; days 0 for long plans. */
    static final class Situation {
        String id, label, kind;
        int days, checkEvery;
        boolean safetyNote;
        final List<Verse> verses = new ArrayList<Verse>();
    }

    /** ActiveSituation: startedOn and checkedOn as yyyy-MM-dd (checkedOn null when never answered), shown -1 when unset. */
    static final class Active {
        final String id, startedOn, checkedOn;
        final int shown;

        Active(String id, String startedOn, String checkedOn, int shown) {
            this.id = id;
            this.startedOn = startedOn;
            this.checkedOn = checkedOn;
            this.shown = shown;
        }
    }

    /** ScheduledVerse. */
    static final class Scheduled {
        final String situationId;
        final Verse ref;

        Scheduled(String situationId, Verse ref) {
            this.situationId = situationId;
            this.ref = ref;
        }
    }

    final List<Situation> all = new ArrayList<Situation>();
    private final Map<String, Situation> byId = new HashMap<String, Situation>();
    /** SITUATION_THEMES: {theme, title} in order; SITUATION_THEME: a situation's theme. */
    final List<String[]> themes = new ArrayList<String[]>();
    final Map<String, String> themeOf = new HashMap<String, String>();
    /** FEELINGS: {id, label} and the situations each brings to the top. */
    final List<String[]> feelings = new ArrayList<String[]>();
    final Map<String, List<String>> feelingSituations = new HashMap<String, List<String>>();

    /** The plans from life-situations.txt: S id kind days checkEvery safety label, then V id b c v to correction. */
    static LifeSituations parse(String text) {
        LifeSituations l = new LifeSituations();
        for (String line : text.split("\n")) {
            line = line.replace("\r", "");
            if (line.length() == 0 || line.startsWith("#")) continue;
            String[] f = line.split("\t", -1);
            if (f[0].equals("S")) {
                Situation s = new Situation();
                s.id = f[1];
                s.kind = f[2];
                s.days = f[3].equals("-") ? 0 : Integer.parseInt(f[3]);
                s.checkEvery = Integer.parseInt(f[4]);
                s.safetyNote = f[5].equals("1");
                s.label = f[6];
                l.all.add(s);
                l.byId.put(s.id, s);
            } else if (f[0].equals("T")) {
                l.themes.add(new String[]{f[1], f[2]});
            } else if (f[0].equals("M")) {
                l.themeOf.put(f[1], f[2]);
            } else if (f[0].equals("F")) {
                l.feelings.add(new String[]{f[1], f[2]});
                List<String> ids = new ArrayList<String>();
                for (String id : f[3].split(",")) if (id.length() > 0) ids.add(id);
                l.feelingSituations.put(f[1], ids);
            } else if (f[0].equals("V")) {
                Situation s = l.byId.get(f[1]);
                if (s != null) {
                    s.verses.add(new Verse(Integer.parseInt(f[2]), Integer.parseInt(f[3]), Integer.parseInt(f[4]),
                            f[5].equals("-") ? 0 : Integer.parseInt(f[5]), f[6].equals("1")));
                }
            }
        }
        return l;
    }

    Situation byId(String id) {
        return byId.get(id);
    }

    // ---- isoDay.ts ----

    /** dayNumber: days since 1970-01-01 for a yyyy-MM-dd calendar date (whole-day arithmetic, no time zone). */
    static int dayNumber(String iso) {
        String[] p = iso.split("-");
        return daysFromCivil(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
    }

    /** dayNumber for year, month (1-12), day. */
    static int daysFromCivil(int y, int m, int d) {
        y -= m <= 2 ? 1 : 0;
        int era = (y >= 0 ? y : y - 399) / 400;
        int yoe = y - era * 400;
        int doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        int doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /** isoDay: the yyyy-MM-dd of a day number. */
    static String isoDay(int day) {
        int z = day + 719468;
        int era = (z >= 0 ? z : z - 146096) / 146097;
        int doe = z - era * 146097;
        int yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        int y = yoe + era * 400;
        int doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        int mp = (5 * doy + 2) / 153;
        int d = doy - (153 * mp + 2) / 5 + 1;
        int m = mp + (mp < 10 ? 3 : -9);
        if (m <= 2) y++;
        return y + "-" + (m < 10 ? "0" : "") + m + "-" + (d < 10 ? "0" : "") + d;
    }

    // ---- utils/lifeSituations.ts ----

    private static int nextCheckInDay(Active a, Situation s) {
        return dayNumber(a.checkedOn != null ? a.checkedOn : a.startedOn) + s.checkEvery;
    }

    private static boolean isLiveOn(Active a, Situation s, int day) {
        if (day < dayNumber(a.startedOn)) return false;
        if (s.kind.equals("long")) return true;
        return day < nextCheckInDay(a, s) + CHECK_IN_GRACE_DAYS;
    }

    boolean isLive(Active a, int day) {
        Situation s = byId(a.id);
        return s != null && isLiveOn(a, s, day);
    }

    /** checkInsDue: situations whose check-in is due on day or overdue, and still live. */
    List<Active> checkInsDue(int day, List<Active> actives) {
        List<Active> out = new ArrayList<Active>();
        for (Active a : actives) {
            Situation s = byId(a.id);
            if (s != null && isLiveOn(a, s, day) && day >= nextCheckInDay(a, s)) out.add(a);
        }
        return out;
    }

    /** isCheckInDay: a live situation's check-in falls exactly on day. */
    boolean isCheckInDay(int day, List<Active> actives) {
        for (Active a : actives) {
            Situation s = byId(a.id);
            if (s != null && isLiveOn(a, s, day) && day == nextCheckInDay(a, s)) return true;
        }
        return false;
    }

    private interface OnDay {
        void day(int day, Scheduled verse);
    }

    /**
     * walk: replays the days from since (null: the earliest start) up to end
     * (exclusive); live situations take turns, one per day, in rank order, and
     * no plan verse falls on a check-in day. Returns each plan's position at end.
     */
    private Map<String, Integer> walk(List<Active> actives, String since, int end, OnDay onDay) {
        List<Active> known = new ArrayList<Active>();
        for (Active a : actives) if (byId(a.id) != null) known.add(a);
        Map<String, Integer> shown = new LinkedHashMap<String, Integer>();
        for (Active a : known) shown.put(a.id, Integer.valueOf(a.shown < 0 ? 0 : a.shown));
        if (known.isEmpty()) return shown;
        int turn = 0;
        int start;
        if (since != null) {
            start = dayNumber(since);
        } else {
            start = Integer.MAX_VALUE;
            for (Active a : known) start = Math.min(start, dayNumber(a.startedOn));
        }
        for (int day = start; day < end; day++) {
            List<Active> live = new ArrayList<Active>();
            for (Active a : known) if (isLiveOn(a, byId(a.id), day)) live.add(a);
            if (live.isEmpty()) continue;
            boolean checkIn = false;
            for (Active a : live) if (day == nextCheckInDay(a, byId(a.id))) checkIn = true;
            if (checkIn) continue;
            Active a = live.get(turn % live.size());
            Situation s = byId(a.id);
            Integer count = shown.get(a.id);
            int n = count == null ? 0 : count.intValue();
            shown.put(a.id, Integer.valueOf(n + 1));
            if (onDay != null) onDay.day(day, new Scheduled(a.id, s.verses.get(n % s.verses.size())));
            turn++;
        }
        return shown;
    }

    /** situationSchedule: the plan verses of each of `days` days from `from` (an empty day: the daily calendar's). */
    List<List<Scheduled>> schedule(List<Active> actives, final int from, int days, String since) {
        final List<List<Scheduled>> result = new ArrayList<List<Scheduled>>();
        for (int i = 0; i < Math.max(0, days); i++) result.add(new ArrayList<Scheduled>());
        walk(actives, since, from + days, new OnDay() {
            public void day(int day, Scheduled verse) {
                if (day >= from) result.get(day - from).add(verse);
            }
        });
        return result;
    }

    /** rebaseSituations: each plan's position frozen at today, the plans that ended dropped. */
    List<Active> rebase(List<Active> actives, String since, int today) {
        Map<String, Integer> shown = walk(actives, since, today, null);
        List<Active> out = new ArrayList<Active>();
        for (Active a : actives) {
            if (!isLive(a, today)) continue;
            Integer n = shown.get(a.id);
            out.add(new Active(a.id, a.startedOn, a.checkedOn, n == null ? 0 : n.intValue()));
        }
        return out;
    }

    /** planPositions: every plan's position by the end of today, capped at its length. */
    Map<String, Integer> planPositions(List<Active> actives, int today, String since) {
        Map<String, Integer> shown = walk(actives, since, today + 1, null);
        for (Map.Entry<String, Integer> e : shown.entrySet()) {
            Situation s = byId(e.getKey());
            if (s != null && s.days > 0) e.setValue(Integer.valueOf(Math.min(e.getValue().intValue(), s.days)));
        }
        return shown;
    }
}
