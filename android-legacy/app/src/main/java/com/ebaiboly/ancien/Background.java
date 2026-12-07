package com.ebaiboly.ancien;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.Handler;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Searches off the UI thread, as the RN screens do: a search starts a delay
 * after the last keystroke, and one outrun by a newer search is dropped.
 * One worker thread for the whole app, so old phones never run two at once.
 */
final class Background {
    interface Task {
        /** On the UI thread, when the delay is over and the work starts. */
        void loading();

        /** On the worker thread. */
        Object work() throws Exception;

        /** On the UI thread; result is null if work() failed. */
        void show(Object result);
    }

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    private final Handler ui = new Handler();
    private volatile int generation;
    private Runnable pending;

    void later(final Task t, long delayMs) {
        cancel();
        final int g = generation;
        pending = new Runnable() {
            public void run() {
                pending = null;
                t.loading();
                WORKER.execute(new Runnable() {
                    public void run() {
                        if (g != generation) return;
                        Object r;
                        try {
                            r = t.work();
                        } catch (Exception e) {
                            r = null;
                        }
                        final Object result = r;
                        ui.post(new Runnable() {
                            public void run() {
                                if (g == generation) t.show(result);
                            }
                        });
                    }
                });
            }
        };
        ui.postDelayed(pending, delayMs);
    }

    void cancel() {
        generation++;
        if (pending != null) ui.removeCallbacks(pending);
        pending = null;
    }

    /** Search.Sql over an Android database. */
    static Search.Sql sql(final SQLiteDatabase db) {
        return new Search.Sql() {
            public Search.Rows query(String sql, String[] args) {
                final Cursor c = db.rawQuery(sql, args);
                return new Search.Rows() {
                    public boolean next() {
                        return c.moveToNext();
                    }

                    public String text(int column) {
                        return c.getString(column);
                    }

                    public long number(int column) {
                        return c.getLong(column);
                    }

                    public boolean isNull(int column) {
                        return c.isNull(column);
                    }

                    public void close() {
                        c.close();
                    }
                };
            }
        };
    }
}
