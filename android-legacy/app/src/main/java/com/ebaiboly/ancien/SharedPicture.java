package com.ebaiboly.ancien;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.UUID;

/**
 * Hands the last shared picture to the app the person picks. Open to every app
 * because Android only grants a shared picture's address since 4.1, so each
 * picture has a name no one can guess and only the last one exists.
 */
public class SharedPicture extends ContentProvider {
    private static final String AUTHORITY = "com.ebaiboly.ancien.share";

    private static File folder(Context c) {
        return new File(c.getCacheDir(), "share");
    }

    /** Writes the picture in place of the last one; null when the phone is full. */
    static Uri put(Context c, Bitmap picture) {
        File dir = folder(c);
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) f.delete();
        dir.mkdirs();
        File f = new File(dir, UUID.randomUUID() + ".png");
        try {
            FileOutputStream out = new FileOutputStream(f);
            try {
                if (!picture.compress(Bitmap.CompressFormat.PNG, 100, out)) return null;
            } finally {
                out.close();
            }
        } catch (IOException e) {
            f.delete();
            return null;
        }
        return Uri.parse("content://" + AUTHORITY + "/" + f.getName());
    }

    /** The file of an address, only ever one directly in the folder. */
    private File file(Uri uri) {
        String name = uri.getLastPathSegment();
        File[] files = folder(getContext()).listFiles();
        if (files != null) for (File f : files) if (f.getName().equals(name)) return f;
        return null;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        return "image/png";
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File f = file(uri);
        if (f == null || !"r".equals(mode)) throw new FileNotFoundException(uri.toString());
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        File f = file(uri);
        String[] columns = projection != null ? projection
                : new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        MatrixCursor c = new MatrixCursor(columns);
        if (f == null) return c;
        Object[] row = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) row[i] = "e-Baiboly.png";
            else if (OpenableColumns.SIZE.equals(columns[i])) row[i] = Long.valueOf(f.length());
        }
        c.addRow(row);
        return c;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] args) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] args) {
        return 0;
    }
}
