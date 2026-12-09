package com.ebaiboly.ancien;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Calendar;

/**
 * Reminders.next against nextDailyOccurrence / nextWeeklyOccurrence in
 * readingReminder.ts: today if the time is still ahead, else the next day or
 * the next such weekday. 9 December 2026 is a Wednesday (3).
 */
public class RemindersTest {
    private static long at(int day, int hour, int minute) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(2026, Calendar.DECEMBER, day, hour, minute);
        return c.getTimeInMillis();
    }

    private static Reminders.Slot slot(String time, String frequency, int dayOfWeek) {
        return new Reminders.Slot("x", true, null, null, time, frequency, dayOfWeek);
    }

    @Test
    public void daily() {
        assertEquals(at(9, 7, 0), Reminders.next(slot("07:00", "daily", -1), at(9, 6, 59)));
        assertEquals(at(10, 7, 0), Reminders.next(slot("07:00", "daily", -1), at(9, 7, 0)));
        assertEquals(at(10, 7, 0), Reminders.next(slot("07:00", "daily", -1), at(9, 23, 30)));
    }

    @Test
    public void weekly() {
        assertEquals(at(9, 20, 30), Reminders.next(slot("20:30", "weekly", 3), at(9, 8, 0)));
        assertEquals(at(16, 20, 30), Reminders.next(slot("20:30", "weekly", 3), at(9, 21, 0)));
        assertEquals(at(13, 20, 30), Reminders.next(slot("20:30", "weekly", 0), at(9, 21, 0)));
        assertEquals(at(15, 6, 5), Reminders.next(slot("06:05", "weekly", 2), at(9, 8, 0)));
    }
}
