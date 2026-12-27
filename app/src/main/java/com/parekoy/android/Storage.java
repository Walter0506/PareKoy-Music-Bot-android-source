package com.parekoy.android;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;

import java.io.File;

/**
 * Where the Parekoy folder lives. With file access allowed it is Parekoy/playlist in the phone's
 * main storage (the same place a file manager shows as Internal storage), so playlist .json files
 * can be copied between the PC and the phone. Without it the app uses its own folder,
 * Android/data/com.parekoy.android/files/Parekoy/playlist, until access is allowed.
 */
final class Storage {
    private Storage() { }

    /** True when the app may write to the shared Parekoy folder. */
    static boolean hasAccess(Context c) {
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                return Environment.isExternalStorageManager();
            } catch (RuntimeException e) {
                return false; // no shared storage mounted
            }
        }
        return c.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    static File sharedRoot() {
        return new File(Environment.getExternalStorageDirectory(), "Parekoy");
    }

    static File appRoot(Context c) {
        File base = c.getExternalFilesDir(null);
        if (base == null) base = c.getFilesDir();
        return new File(base, "Parekoy");
    }

    /** 2.17: the Parekoy folder itself, the one the user sees (playlist, ITB and the rest live here). */
    static File parekoyFolder(Context c) {
        return hasAccess(c) ? sharedRoot() : appRoot(c);
    }

    /** 2.17: Parekoy/ITB, where IPTV playlists go. Made if it isn't there. */
    static File itbDir(Context c) {
        File d = new File(parekoyFolder(c), "ITB");
        if (!d.isDirectory()) d.mkdirs();
        return d;
    }

    /** The playlist folder to use now, made if it isn't there. */
    static File playlistDir(Context c) {
        if (hasAccess(c)) {
            File d = new File(sharedRoot(), "playlist");
            if (d.isDirectory() || d.mkdirs()) {
                copyOldPlaylists(appRoot(c), d);
                return d;
            }
        }
        File d = new File(appRoot(c), "playlist");
        d.mkdirs();
        return d;
    }

    /** Playlists saved in the app's own folder before access was allowed move to the shared one
     *  (only ones not there yet; nothing is overwritten). */
    private static synchronized void copyOldPlaylists(File appRoot, File shared) {
        File[] old = new File(appRoot, "playlist").listFiles((dir, n) -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".json"));
        if (old == null) return;
        for (File f : old) {
            File to = new File(shared, f.getName());
            if (!f.isFile() || to.exists()) continue;
            File tmp = null;
            try {
                tmp = File.createTempFile("playlist-", ".tmp", shared);
                copyFile(f, tmp); // java.nio.file is unavailable on Android 7.
                if (!to.exists() && tmp.renameTo(to)) f.delete();
            } catch (java.io.IOException ignored) {
                // A failed or partial copy is not a playlist. Keep the source for retry.
            } finally {
                if (tmp != null) tmp.delete();
            }
        }
    }

    /** 2.6: the whole file as bytes. java.nio.file (Files.readAllBytes, File.toPath) only came with
     *  Android 8, and calling it on Android 7 closes the app, so it is read with plain java.io. */
    static byte[] readAllBytes(File f) throws java.io.IOException {
        try (java.io.InputStream in = new java.io.FileInputStream(f)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream((int) Math.max(256, Math.min(f.length(), 64L << 20)));
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    static void copyFile(File src, File dst) throws java.io.IOException {
        try (java.io.InputStream in = new java.io.FileInputStream(src);
             java.io.OutputStream out = new java.io.FileOutputStream(dst)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
