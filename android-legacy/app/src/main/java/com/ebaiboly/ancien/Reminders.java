package com.ebaiboly.ancien;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Random;

/**
 * "Ora famakiana tiana" (readingReminder.ts): reminder slots under the RN key
 * and JSON, each an inexact AlarmManager alarm (no exact-alarm permission).
 * The receiver posts the notification and sets the next alarm, so a verse
 * slot reads its verse on the day: the same verse the RN app schedules 12
 * days ahead, without its 12-day gap. Re-armed at launch, after a reboot and
 * after an update, as ensureRemindersScheduled does.
 */
final class Reminders {
    private static final String KEY = "settings.readingReminder.slots";
    private static final String FIRE = "com.ebaiboly.ancien.REMINDER";
    // Same channels as the RN app: quiet and prominent verses differ by channel.
    private static final String CHANNEL = "reading-reminder-v2", QUIET = "daily-verse-quiet",
            PROMINENT = "daily-verse-v2";
    static final int MAX_SLOTS = 5;
    /** The slot the first launch offers: always the same one, so it can't be added twice. */
    static final String DAILY_VERSE_SLOT = "daily-verse";

    /** ReminderSlot: time "HH:mm", frequency daily or weekly, dayOfWeek 0 (Sunday) to 6 or -1, kind null or "verse". */
    static final class Slot {
        final String id, time, frequency, kind;
        final boolean enabled;
        final int dayOfWeek;
        final Boolean prominent;

        Slot(String id, boolean enabled, String kind, Boolean prominent, String time, String frequency, int dayOfWeek) {
            this.id = id;
            this.enabled = enabled;
            this.kind = kind;
            this.prominent = prominent;
            this.time = time;
            this.frequency = frequency;
            this.dayOfWeek = dayOfWeek;
        }

        Slot enabled(boolean on) {
            return new Slot(id, on, kind, prominent, time, frequency, dayOfWeek);
        }

        boolean verse() {
            return "verse".equals(kind);
        }

        boolean weekly() {
            return "weekly".equals(frequency);
        }
    }

    static String newId() {
        return System.currentTimeMillis() + "-" + Long.toHexString(new Random().nextLong() >>> 12);
    }

    // ---- Storage (getReminderSlots / persistSlots) ----

    static List<Slot> load(Context c) {
        List<Slot> out = new ArrayList<Slot>();
        String raw = c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE).getString(KEY, null);
        if (raw == null) return out;
        try {
            JSONArray a = new JSONArray(raw);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null || !(o.opt("id") instanceof String) || !(o.opt("time") instanceof String)) continue;
                Object kind = o.opt("kind"), prominent = o.opt("prominent"), day = o.opt("dayOfWeek");
                out.add(new Slot(o.getString("id"), o.optBoolean("enabled"), kind instanceof String ? (String) kind : null,
                        prominent instanceof Boolean ? (Boolean) prominent : null, o.getString("time"),
                        "weekly".equals(o.opt("frequency")) ? "weekly" : "daily",
                        day instanceof Number ? ((Number) day).intValue() : -1));
            }
        } catch (JSONException e) {
            return new ArrayList<Slot>();
        }
        return out;
    }

    private static void persist(Context c, List<Slot> slots) {
        JSONArray a = new JSONArray();
        try {
            for (Slot s : slots) {
                // JSON.stringify leaves the undefined fields out.
                JSONObject o = new JSONObject().put("id", s.id).put("enabled", s.enabled);
                if (s.kind != null) o.put("kind", s.kind);
                if (s.prominent != null) o.put("prominent", s.prominent.booleanValue());
                o.put("time", s.time).put("frequency", s.frequency);
                if (s.dayOfWeek >= 0) o.put("dayOfWeek", s.dayOfWeek);
                a.put(o);
            }
        } catch (JSONException e) {
            return;
        }
        c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE).edit().putString(KEY, a.toString()).commit();
    }

    /** saveReminderSlot: upsert by id, then clear its alarm and set it again if it is on. */
    static void save(Context c, Slot slot) {
        List<Slot> slots = load(c);
        boolean found = false;
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).id.equals(slot.id)) {
                slots.set(i, slot);
                found = true;
            }
        }
        if (!found) slots.add(slot);
        persist(c, slots);
        cancel(c, slot.id);
        if (slot.enabled) arm(c, slot);
    }

    static void delete(Context c, String id) {
        List<Slot> slots = load(c);
        for (int i = slots.size() - 1; i >= 0; i--) if (slots.get(i).id.equals(id)) slots.remove(i);
        persist(c, slots);
        cancel(c, id);
    }

    /** ensureRemindersScheduled: every slot that is on, armed again (skipped while notifications are off). */
    static void ensure(Context c) {
        if (!allowed(c)) return;
        for (Slot s : load(c)) if (s.enabled) arm(c, s);
    }

    /** Notifications allowed: the switch in the phone's settings exists from Android 7 (and asks from 13). */
    static boolean allowed(Context c) {
        if (Build.VERSION.SDK_INT < 24) return true;
        return ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled();
    }

    // ---- Alarms ----

    /** nextDailyOccurrence / nextWeeklyOccurrence: the slot's next local time strictly after now. */
    static long next(Slot s, long now) {
        String[] hm = s.time.split(":");
        Calendar t = Calendar.getInstance();
        t.setTimeInMillis(now);
        t.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
        t.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
        t.set(Calendar.SECOND, 0);
        t.set(Calendar.MILLISECOND, 0);
        if (s.weekly()) {
            int ahead = ((s.dayOfWeek < 0 ? 0 : s.dayOfWeek) - (t.get(Calendar.DAY_OF_WEEK) - 1) + 7) % 7;
            if (ahead == 0 && t.getTimeInMillis() <= now) ahead = 7;
            t.add(Calendar.DAY_OF_MONTH, ahead);
        } else if (t.getTimeInMillis() <= now) {
            t.add(Calendar.DAY_OF_MONTH, 1);
        }
        return t.getTimeInMillis();
    }

    /** PendingIntents must say they are immutable from Android 12; the flag exists from 6. */
    private static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    }

    private static PendingIntent alarm(Context c, String id) {
        Intent i = new Intent(c, Fire.class).setAction(FIRE).setData(Uri.fromParts("reminder", id, null));
        return PendingIntent.getBroadcast(c, 0, i, flags());
    }

    private static void arm(Context c, Slot s) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        long at = next(s, System.currentTimeMillis());
        // Inexact, like setAndAllowWhileIdle in the RN app: a few minutes of drift, still fires in Doze.
        if (Build.VERSION.SDK_INT >= 23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarm(c, s.id));
        else am.set(AlarmManager.RTC_WAKEUP, at, alarm(c, s.id));
    }

    private static void cancel(Context c, String id) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(alarm(c, id));
    }

    /** The alarm of a slot, a reboot and an app update all land here. */
    public static final class Fire extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent intent) {
            if (!FIRE.equals(intent.getAction())) {
                ensure(c);
                return;
            }
            String id = intent.getData() == null ? null : intent.getData().getSchemeSpecificPart();
            for (Slot s : load(c)) {
                if (!s.id.equals(id) || !s.enabled) continue;
                // NOTE: reads the Bible on the main thread; one verse, well within a receiver's 10 s.
                post(c, s);
                arm(c, s);
            }
        }
    }

    // ---- The notification ----

    /** The day's verse: a "Teny ho anao" plan's when one is live and shown in reminders, else the calendar's. */
    private static Object[] verseToday(Context c) throws java.io.IOException {
        if (!Db.ready(c)) return null; // no verse that day, as the RN app skips one it can't read
        LifeSituations plans = TenyStore.plans(c);
        TenyStore.State state = TenyStore.load(c, plans);
        int today = TenyStore.today();
        List<LifeSituations.Scheduled> day = plans.schedule(state.inReminders ? state.situations
                : new ArrayList<LifeSituations.Active>(), today, 1, state.since).get(0);
        LifeSituations.Verse ref;
        if (!day.isEmpty()) {
            ref = day.get(0).ref;
        } else {
            String[] ymd = LifeSituations.isoDay(today).split("-");
            ref = TenyStore.calendar(c).forDate(Integer.parseInt(ymd[0]), Integer.parseInt(ymd[1]),
                    Integer.parseInt(ymd[2]));
        }
        boolean jesoa = "jesoa".equals(c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE)
                .getString("jesus_name", "jesosy"));
        String[] verse = DailyVerses.read(c, ref, jesoa);
        return verse == null ? null : new Object[]{verse, ref};
    }

    private static Uri sound(Context c) {
        return Uri.parse("android.resource://" + c.getPackageName() + "/" + R.raw.ebaiboly_notification);
    }

    /** ensureChannels: Android 8 and later. Channel names as the RN app's. */
    private static void channels(Context c, NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26) return;
        android.media.AudioAttributes audio = new android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION).build();
        android.app.NotificationChannel plain = new android.app.NotificationChannel(CHANNEL, "Ora famakiana",
                NotificationManager.IMPORTANCE_DEFAULT);
        plain.setSound(sound(c), audio);
        android.app.NotificationChannel quiet = new android.app.NotificationChannel(QUIET, "Sakafom-panahy",
                NotificationManager.IMPORTANCE_LOW);
        quiet.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
        android.app.NotificationChannel loud = new android.app.NotificationChannel(PROMINENT,
                "Sakafom-panahy (mipoitra)", NotificationManager.IMPORTANCE_HIGH);
        loud.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        loud.setSound(sound(c), audio);
        loud.enableVibration(true);
        loud.setShowBadge(true);
        nm.createNotificationChannel(plain);
        nm.createNotificationChannel(quiet);
        nm.createNotificationChannel(loud);
    }

    /** Creates the channels ahead (Android 13 asks for the permission when the first one appears). */
    static void prepare(Context c) {
        channels(c, (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE));
    }

    @SuppressWarnings("deprecation")
    private static void post(Context c, Slot s) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        channels(c, nm);
        boolean verse = s.verse(), prominent = verse && Boolean.TRUE.equals(s.prominent), sounds = !verse || prominent;
        String title = "Ora famakiana Baiboly", body = "Tonga ny fotoana hamakiana ny Tenin'Andriamanitra";
        // A plain reminder opens the app where the reading stopped; a verse opens that verse.
        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (verse) {
            Object[] v;
            try {
                v = verseToday(c);
            } catch (java.io.IOException e) {
                v = null;
            }
            if (v == null) return;
            String[] text = (String[]) v[0];
            LifeSituations.Verse ref = (LifeSituations.Verse) v[1];
            title = text[0];
            body = text[1];
            open.putExtra("readBook", ref.b).putExtra("readChapter", ref.c).putExtra("readFrom", ref.v).putExtra("readTo", ref.v)
                    .putExtra("readRange", false).setData(Uri.fromParts("verse", s.id, null));
        }
        PendingIntent tap = PendingIntent.getActivity(c, 0, open, flags());
        Integer primary = Palette.parseHex(c.getSharedPreferences(Palette.PREFS, Context.MODE_PRIVATE)
                .getString("primary_color", null));
        int color = primary != null ? primary.intValue() : Palette.LIGHT.accent;
        Notification n;
        if (Build.VERSION.SDK_INT >= 11) {
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, !verse ? CHANNEL : prominent ? PROMINENT : QUIET)
                    : new Notification.Builder(c);
            b.setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(body)
                    .setContentIntent(tap).setAutoCancel(true).setWhen(System.currentTimeMillis());
            if (Build.VERSION.SDK_INT >= 16) {
                b.setStyle(new Notification.BigTextStyle().bigText(body));
                b.setPriority(!verse ? Notification.PRIORITY_DEFAULT
                        : prominent ? Notification.PRIORITY_HIGH : Notification.PRIORITY_LOW);
            }
            if (Build.VERSION.SDK_INT >= 21) {
                b.setColor(color);
                if (prominent) b.setVisibility(Notification.VISIBILITY_PUBLIC);
            }
            if (sounds) b.setSound(sound(c)); // before Android 8; the channel's after
            if (prominent) b.setDefaults(Notification.DEFAULT_VIBRATE);
            n = Build.VERSION.SDK_INT >= 16 ? b.build() : b.getNotification();
        } else {
            n = new Notification(R.drawable.ic_notification, title, System.currentTimeMillis());
            try {
                // Left the SDK with Android 6; the phones before Android 3 still have it.
                Notification.class.getMethod("setLatestEventInfo", Context.class, CharSequence.class,
                        CharSequence.class, PendingIntent.class).invoke(n, c, title, body, tap);
            } catch (Exception e) {
                return;
            }
            n.flags |= Notification.FLAG_AUTO_CANCEL;
            if (sounds) n.sound = sound(c);
            if (prominent) n.defaults |= Notification.DEFAULT_VIBRATE;
        }
        nm.notify(s.id.hashCode(), n);
    }

    private Reminders() {}
}
