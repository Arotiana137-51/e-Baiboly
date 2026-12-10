package com.ebaiboly.ancien;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.os.StatFs;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * The bundled Bible and Hymns databases (yarn build:legacy-db), copied out of
 * the APK on first launch, and again when a new APK carries a newer content
 * version (PRAGMA user_version), like DatabaseService does in the RN app.
 */
final class Db {
    static final String BIBLE = "BibleMG65.db";
    static final String HYMNS = "Hymns.db";

    private static SQLiteDatabase bible, hymns;

    /** Thrown when the phone has no room for the databases. */
    static final class NoSpaceException extends IOException {
        final long neededBytes;

        NoSpaceException(long neededBytes) {
            super("No space");
            this.neededBytes = neededBytes;
        }
    }

    static synchronized SQLiteDatabase bible(Context c) throws IOException {
        if (bible == null) bible = open(c, BIBLE);
        return bible;
    }

    /**
     * The Bible is copied and current. A widget or an alarm checks this first:
     * the 30 MB copy belongs to the app's own start, not to a broadcast.
     */
    static synchronized boolean ready(Context c) {
        if (bible != null) return true;
        File file = c.getDatabasePath(BIBLE);
        try {
            return file.exists() && version(file) >= bundledVersion(c, BIBLE);
        } catch (IOException e) {
            return false;
        }
    }

    static synchronized SQLiteDatabase hymns(Context c) throws IOException {
        if (hymns == null) hymns = open(c, HYMNS);
        return hymns;
    }

    private static SQLiteDatabase open(Context c, String name) throws IOException {
        File file = c.getDatabasePath(name);
        int bundled = bundledVersion(c, name);
        // Newer than the app's: text fixes came from the site (Patches); they stay.
        if (!file.exists() || version(file) < bundled) copy(c, name, file);
        // NO_LOCALIZED_COLLATORS: a read-only file can't take android_metadata.
        return SQLiteDatabase.openDatabase(file.getPath(), null,
                SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
    }

    /** PRAGMA user_version: the date of its texts; -1 when it can't be read. */
    static int version(File file) {
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(file.getPath(), null,
                    SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            return db.getVersion();
        } catch (RuntimeException e) {
            return -1;
        } finally {
            if (db != null) db.close();
        }
    }

    /** user_version is the big-endian int at offset 60 of the SQLite header. */
    private static int bundledVersion(Context c, String name) throws IOException {
        InputStream in = c.getAssets().open(name);
        try {
            byte[] header = new byte[64];
            int read = 0;
            while (read < header.length) {
                int n = in.read(header, read, header.length - read);
                if (n < 0) break;
                read += n;
            }
            return ((header[60] & 0xff) << 24) | ((header[61] & 0xff) << 16)
                    | ((header[62] & 0xff) << 8) | (header[63] & 0xff);
        } finally {
            in.close();
        }
    }

    private static void copy(Context c, String name, File dest) throws IOException {
        File dir = dest.getParentFile();
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        long size = c.getAssets().openFd(name).getLength();
        StatFs fs = new StatFs(dir.getPath());
        long free = (long) fs.getAvailableBlocks() * (long) fs.getBlockSize();
        long old = dest.exists() ? dest.length() : 0;
        if (free + old < size + 1024 * 1024) throw new NoSpaceException(size);

        File tmp = new File(dir, name + ".tmp");
        InputStream in = c.getAssets().open(name);
        OutputStream out = new FileOutputStream(tmp);
        try {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            in.close();
            out.close();
        }
        if (dest.exists() && !dest.delete()) throw new IOException("Cannot replace " + dest);
        if (!tmp.renameTo(dest)) throw new IOException("Cannot rename " + tmp);
    }

    private Db() {}
}
