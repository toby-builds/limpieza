package com.toby.limpieza;

import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.media.MediaScannerConnection;
import android.provider.MediaStore;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Cleaner {

    /** Nunca se toca nada mas nuevo que esto: evita borrar lo que acaba de tomar. */
    public static final long MIN_AGE_MS = 60L * 60L * 1000L;
    /** Lo que va a la papelera se guarda 30 dias y despues se purga. */
    public static final long TRASH_MS = 30L * 24L * 60L * 60L * 1000L;

    public static class Result {
        public int trashed = 0;
        public int deleted = 0;
        public int failed = 0;
        public int skippedRecent = 0;
        public long bytes = 0L;
        /** Como se llama la edad minima en esta corrida ("más de 1 hora", "más de 5 minutos"). */
        public String ageLabel = "más de 1 hora";

        public int total() { return trashed + deleted; }

        public String lineFor(String name) {
            return lineFor(name, ageLabel);
        }

        public String lineFor(String name, String age) {
            String n = name == null ? "esta limpieza" : name;
            String a = age == null ? "más de 1 hora" : age;
            if (total() == 0) {
                if (skippedRecent > 0) {
                    return "Nada de " + a + " en «" + n + "»: " + skippedRecent
                            + (skippedRecent == 1 ? " reciente." : " recientes.");
                }
                return "Nada en «" + n + "».";
            }
            StringBuilder sb = new StringBuilder("Limpieza «" + n + "»: ");
            if (deleted > 0) sb.append(deleted).append(deleted == 1 ? " archivo" : " archivos");
            if (trashed > 0) {
                if (deleted > 0) sb.append(" y ");
                sb.append(trashed).append(trashed == 1 ? " archivo en la papelera" : " archivos en la papelera");
            }
            if (failed > 0) sb.append(", ").append(failed).append(" no se pudo");
            if (bytes > 0) sb.append(" (").append(mb(bytes)).append(")");
            sb.append(".");
            return sb.toString();
        }

        public String line(Context ctx) {
            if (total() == 0) {
                if (skippedRecent > 0) {
                    return "Nada de " + ageLabel + ": " + skippedRecent
                            + (skippedRecent == 1 ? " archivo es reciente." : " archivos son recientes.");
                }
                return "No había nada en esas carpetas.";
            }
            StringBuilder sb = new StringBuilder();
            if (deleted > 0) sb.append(deleted).append(deleted == 1 ? " archivo eliminado" : " archivos eliminados");
            if (trashed > 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(trashed).append(trashed == 1 ? " en la papelera" : " en la papelera");
            }
            if (failed > 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(failed).append(" no se pudo");
            }
            if (bytes > 0) sb.append(" (").append(mb(bytes)).append(")");
            return sb.toString();
        }
    }

    public static class Album {
        public String id;
        public String name;
        public int count;
        public Album(String id, String name, int count) { this.id = id; this.name = name; this.count = count; }
    }

    public static String mb(long bytes) {
        if (bytes >= 1024L * 1024L * 1024L) return String.format("%.1f GB", bytes / 1073741824.0);
        return String.format("%.0f MB", bytes / 1048576.0);
    }

    /** Albumes reales del telefono, los que tengan fotos o videos. */
    public static List<Album> queryAlbums(Context ctx) {
        List<Album> out = new ArrayList<Album>();
        Map<String, Album> map = new LinkedHashMap<String, Album>();
        ContentResolver cr = ctx.getContentResolver();
        Uri uri = MediaStore.Files.getContentUri("external");
        String[] proj = new String[]{
                MediaStore.MediaColumns.BUCKET_ID,
                MediaStore.MediaColumns.BUCKET_DISPLAY_NAME
        };
        Cursor c = null;
        try {
            c = cr.query(uri, proj, "media_type IN (1,3) AND bucket_id IS NOT NULL", null, null);
            if (c != null) {
                while (c.moveToNext()) {
                    String id = c.getString(0);
                    String name = c.getString(1);
                    if (id == null) continue;
                    if (name == null || name.trim().length() == 0) name = "Carpeta " + id;
                    Album a = map.get(id);
                    if (a == null) { a = new Album(id, name, 0); map.put(id, a); }
                    a.count++;
                }
            }
        } catch (Throwable t) {
            // sin permiso o proveedor caido: devolvemos lo que haya
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
        out.addAll(map.values());
        // los mas llenos primero
        java.util.Collections.sort(out, new java.util.Comparator<Album>() {
            @Override public int compare(Album a, Album b) { return b.count - a.count; }
        });
        return out;
    }

    public static Result run(Context ctx, Rule r) {
        Result res = new Result();
        res.ageLabel = r.ageLabel();
        long floor = r.minAgeMs();
        purgeTrash(ctx);
        for (int i = 0; i < r.folders.size(); i++) {
            String key = r.folders.get(i);
            try {
                if (key.startsWith("album:")) {
                    String body = key.substring(6);
                    int bar = body.indexOf('|');
                    String bucketId = bar > 0 ? body.substring(0, bar) : body;
                    cleanAlbum(ctx, bucketId, r.useTrash, floor, res);
                } else if (key.startsWith("tree:")) {
                    String body = key.substring(5);
                    int bar = body.indexOf('|');
                    String uri = bar > 0 ? body.substring(0, bar) : body;
                    Saf.clean(ctx, Uri.parse(uri), r.useTrash, floor, res);
                }
            } catch (Throwable t) {
                res.failed++;
            }
        }
        return res;
    }

    private static void cleanAlbum(Context ctx, String bucketId, boolean useTrash, long minAge, Result res) {
        ContentResolver cr = ctx.getContentResolver();
        Uri uri = MediaStore.Files.getContentUri("external");
        String[] proj = new String[]{
                MediaStore.MediaColumns._ID,
                MediaStore.MediaColumns.DATA,
                MediaStore.MediaColumns.DATE_ADDED,
                MediaStore.MediaColumns.SIZE,
                MediaStore.MediaColumns.DISPLAY_NAME
        };
        Cursor c = null;
        List<long[]> ids = new ArrayList<long[]>();
        List<String> paths = new ArrayList<String>();
        long now = System.currentTimeMillis();
        try {
            c = cr.query(uri, proj, "media_type IN (1,3) AND bucket_id=?", new String[]{bucketId}, null);
            if (c != null) {
                while (c.moveToNext()) {
                    long addedSec = c.getLong(2);
                    long when = addedSec > 0 ? addedSec * 1000L : 0L;
                    if (when == 0L) continue;
                    if (now - when < minAge) { res.skippedRecent++; continue; }
                    String path = c.getString(1);
                    ids.add(new long[]{c.getLong(0)});
                    paths.add(path);
                }
            }
        } catch (Throwable t) {
            res.failed++;
            return;
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }

        for (int i = 0; i < paths.size(); i++) {
            String path = paths.get(i);
            if (path == null) continue;
            File f = new File(path);
            long size = f.length();
            boolean ok;
            if (useTrash) ok = moveToTrash(ctx, f);
            else ok = f.delete();
            if (ok) {
                if (useTrash) res.trashed++; else res.deleted++;
                res.bytes += size;
                try {
                    MediaScannerConnection.scanFile(ctx, new String[]{path}, null, null);
                } catch (Throwable ignored) {
                    // la galeria lo reindexa sola
                }
            } else {
                res.failed++;
            }
        }
    }

    /** Lo que la galeria tiene en su papelera ("Eliminado recientemente"). */
    public static List<Uri> trashedUris(Context ctx) {
        List<Uri> out = new ArrayList<Uri>();
        try {
            ContentResolver cr = ctx.getContentResolver();
            Bundle q = new Bundle();
            q.putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY);
            Uri base = MediaStore.Files.getContentUri("external");
            Cursor c = cr.query(base, new String[]{MediaStore.MediaColumns._ID}, q, null);
            if (c != null) {
                while (c.moveToNext() && out.size() < 2000) {
                    out.add(ContentUris.withAppendedId(base, c.getLong(0)));
                }
                c.close();
            }
        } catch (Throwable ignored) {}
        return out;
    }

    public static File trashDir(Context ctx) {
        File dir = new File(ctx.getExternalFilesDir(null), "papelera");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static boolean moveToTrash(Context ctx, File src) {
        try {
            File dir = trashDir(ctx);
            File dst = new File(dir, System.currentTimeMillis() + "_" + src.getName());
            if (src.renameTo(dst)) { addIndex(ctx, dst.getName(), src.getAbsolutePath()); return true; }
            InputStream in = new FileInputStream(src);
            OutputStream out = new FileOutputStream(dst);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            out.close();
            if (src.delete()) { addIndex(ctx, dst.getName(), src.getAbsolutePath()); return true; }
            dst.delete();
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    public static File indexFile(Context ctx) {
        return new File(trashDir(ctx), "index.tsv");
    }

    public static synchronized void addIndex(Context ctx, String trashName, String originalPath) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(indexFile(ctx), true);
            w.write(trashName.replace("\t", " ") + "\t" + originalPath.replace("\t", " ") + "\n");
            w.close();
        } catch (Throwable ignored) {}
    }

    /** Devuelve pares {nombreEnPapelera, rutaOriginal}. */
    public static List<String[]> readIndex(Context ctx) {
        List<String[]> out = new ArrayList<String[]>();
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(indexFile(ctx)));
            String line;
            while ((line = r.readLine()) != null) {
                int tab = line.indexOf('\t');
                if (tab <= 0) continue;
                out.add(new String[]{line.substring(0, tab), line.substring(tab + 1)});
            }
            r.close();
        } catch (Throwable ignored) {}
        return out;
    }

    public static void rewriteIndex(Context ctx, List<String[]> rows) {
        try {
            java.io.FileWriter w = new java.io.FileWriter(indexFile(ctx), false);
            for (int i = 0; i < rows.size(); i++) {
                w.write(rows.get(i)[0] + "\t" + rows.get(i)[1] + "\n");
            }
            w.close();
        } catch (Throwable ignored) {}
    }

    public static boolean restore(Context ctx, String trashName, String originalPath) {
        try {
            File src = new File(trashDir(ctx), trashName);
            if (!src.exists()) return false;
            File dst = new File(originalPath);
            File parent = dst.getParentFile();
            if (parent != null && !parent.exists()) parent.mkdirs();
            boolean ok = src.renameTo(dst);
            if (!ok) {
                InputStream in = new FileInputStream(src);
                OutputStream out = new FileOutputStream(dst);
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                out.close();
                ok = src.delete();
            }
            if (ok) {
                List<String[]> rows = readIndex(ctx);
                for (int i = rows.size() - 1; i >= 0; i--) if (rows.get(i)[0].equals(trashName)) rows.remove(i);
                rewriteIndex(ctx, rows);
            }
            return ok;
        } catch (Throwable t) {
            return false;
        }
    }

    public static void emptyOne(Context ctx, String trashName) {
        try {
            new File(trashDir(ctx), trashName).delete();
            List<String[]> rows = readIndex(ctx);
            for (int i = rows.size() - 1; i >= 0; i--) if (rows.get(i)[0].equals(trashName)) rows.remove(i);
            rewriteIndex(ctx, rows);
        } catch (Throwable ignored) {}
    }

    public static void emptyTrash(Context ctx) {
        try {
            File[] files = trashDir(ctx).listFiles();
            if (files != null) for (int i = 0; i < files.length; i++) files[i].delete();
            rewriteIndex(ctx, new ArrayList<String[]>());
        } catch (Throwable ignored) {}
    }

    public static int trashCount(Context ctx) {
        try {
            File[] files = trashDir(ctx).listFiles();
            if (files == null) return 0;
            int n = 0;
            for (int i = 0; i < files.length; i++) if (!files[i].getName().equals("index.tsv")) n++;
            return n;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static void purgeTrash(Context ctx) {
        try {
            File dir = trashDir(ctx);
            File[] files = dir.listFiles();
            if (files == null) return;
            long now = System.currentTimeMillis();
            for (int i = 0; i < files.length; i++) {
                File f = files[i];
                String name = f.getName();
                int us = name.indexOf('_');
                long stamp = 0L;
                if (us > 0) {
                    try { stamp = Long.parseLong(name.substring(0, us)); } catch (Throwable ignored) {}
                }
                if (stamp == 0L) stamp = f.lastModified();
                if (now - stamp > TRASH_MS) f.delete();
            }
            // limpia del indice lo que ya no existe
            List<String[]> rows = readIndex(ctx);
            List<String[]> keep = new ArrayList<String[]>();
            for (int i = 0; i < rows.size(); i++) {
                if (new File(dir, rows.get(i)[0]).exists()) keep.add(rows.get(i));
            }
            if (keep.size() != rows.size()) rewriteIndex(ctx, keep);
        } catch (Throwable ignored) {}
    }

    public static long trashSize(Context ctx) {
        long total = 0L;
        try {
            File[] files = trashDir(ctx).listFiles();
            if (files != null) for (int i = 0; i < files.length; i++) total += files[i].length();
        } catch (Throwable ignored) {}
        return total;
    }
}
