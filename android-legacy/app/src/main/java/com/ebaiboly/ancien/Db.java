package com.ebaiboly.ancien;

import android.content.Context;
import android.content.res.AssetManager;
import android.database.sqlite.SQLiteDatabase;
import android.os.StatFs;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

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
        return bible != null || ready(c, BIBLE);
    }

    /** Both are: the reader opens at once. Else it unpacks them first, away from the main thread. */
    static synchronized boolean allReady(Context c) {
        return ready(c) && (hymns != null || ready(c, HYMNS));
    }

    private static boolean ready(Context c, String name) {
        File file = c.getDatabasePath(name);
        try {
            return file.exists() && version(file) >= bundledVersion(c, name);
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

    /** The packed database (packLegacyDb in build.gradle): its user_version, its size, then its bytes deflated. */
    private static DataInputStream packed(Context c, String name) throws IOException {
        return new DataInputStream(c.getAssets().open(name + "z", AssetManager.ACCESS_STREAMING));
    }

    private static int bundledVersion(Context c, String name) throws IOException {
        DataInputStream in = packed(c, name);
        try {
            return in.readInt();
        } finally {
            in.close();
        }
    }

    private static void copy(Context c, String name, File dest) throws IOException {
        File dir = dest.getParentFile();
        if (!dir.exists() && !dir.mkdirs()) throw new IOException("Cannot create " + dir);
        DataInputStream in = packed(c, name);
        File tmp = new File(dir, name + ".tmp");
        try {
            in.readInt();
            long size = in.readInt();
            StatFs fs = new StatFs(dir.getPath());
            long free = (long) fs.getAvailableBlocks() * (long) fs.getBlockSize();
            long old = dest.exists() ? dest.length() : 0;
            if (free + old < size + 1024 * 1024) throw new NoSpaceException(size);
            InputStream db = new InflaterInputStream(in, new Inflater(), 32 * 1024);
            OutputStream out = new FileOutputStream(tmp);
            try {
                byte[] buf = new byte[64 * 1024];
                int n;
                while ((n = db.read(buf)) > 0) out.write(buf, 0, n);
            } finally {
                out.close();
            }
            if (tmp.length() != size) throw new IOException("Incomplete " + name);
        } finally {
            in.close();
        }
        if (dest.exists() && !dest.delete()) throw new IOException("Cannot replace " + dest);
        if (!tmp.renameTo(dest)) throw new IOException("Cannot rename " + tmp);
    }

    private Db() {}
}
