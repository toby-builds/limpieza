package com.toby.limpieza;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

public class Saf {

    public static void clean(Context ctx, Uri tree, boolean useTrash, Cleaner.Result res) {
        clean(ctx, tree, useTrash, Cleaner.MIN_AGE_MS, res);
    }

    public static void clean(Context ctx, Uri tree, boolean useTrash, long minAge, Cleaner.Result res) {
        try {
            String rootId = DocumentsContract.getTreeDocumentId(tree);
            walk(ctx, tree, rootId, useTrash, minAge, res, 0);
        } catch (Throwable t) {
            res.failed++;
        }
    }

    private static void walk(Context ctx, Uri tree, String docId, boolean useTrash, long minAge, Cleaner.Result res, int depth) {
        if (depth > 6) return;
        ContentResolver cr = ctx.getContentResolver();
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId);
        String[] proj = new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_SIZE
        };
        Cursor c = null;
        try {
            c = cr.query(children, proj, null, null, null);
            if (c == null) return;
            while (c.moveToNext()) {
                String childId = c.getString(0);
                String mime = c.getString(2);
                long modified = c.isNull(3) ? 0L : c.getLong(3);
                long size = c.isNull(4) ? 0L : c.getLong(4);
                if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                    walk(ctx, tree, childId, useTrash, minAge, res, depth + 1);
                    continue;
                }
                long now = System.currentTimeMillis();
                if (modified == 0L || now - modified < minAge) continue;
                Uri doc = DocumentsContract.buildDocumentUriUsingTree(tree, childId);
                boolean ok;
                if (useTrash) {
                    String name = c.getString(1);
                    ok = copyToTrash(ctx, doc, name) && deleteDoc(ctx, doc);
                } else {
                    ok = deleteDoc(ctx, doc);
                }
                if (ok) {
                    if (useTrash) res.trashed++; else res.deleted++;
                    res.bytes += size;
                } else {
                    res.failed++;
                }
            }
        } catch (Throwable t) {
            res.failed++;
        } finally {
            if (c != null) try { c.close(); } catch (Throwable ignored) {}
        }
    }

    private static boolean deleteDoc(Context ctx, Uri doc) {
        try {
            return DocumentsContract.deleteDocument(ctx.getContentResolver(), doc);
        } catch (Throwable t) {
            return false;
        }
    }

    private static boolean copyToTrash(Context ctx, Uri doc, String name) {
        try {
            java.io.File dst = new java.io.File(Cleaner.trashDir(ctx),
                    System.currentTimeMillis() + "_" + (name == null ? "archivo" : name));
            java.io.InputStream in = ctx.getContentResolver().openInputStream(doc);
            if (in == null) return false;
            java.io.OutputStream out = new java.io.FileOutputStream(dst);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            out.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
