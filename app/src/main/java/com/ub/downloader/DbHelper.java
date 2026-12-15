package com.ub.downloader;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/** Local download records + history (same table spirit as the old app). */
public class DbHelper extends SQLiteOpenHelper {

    public static class DownloadItem {
        public long id;
        public String backendId = "";
        public String url = "";
        public String title = "";
        public String quality = "720";
        public String formatLabel = "";
        public String status = "QUEUED";
        public double progress = 0;
        public String filename = "";
        public long sizeBytes = 0;
        public long downloadedBytes = 0;
        public long totalBytes = 0;
        public String speedText = "";
        public String etaText = "";
        public String thumbnailUrl = "";
        public String error = "";
        public long createdAt = 0;
    }

    public static class HistoryItem {
        public long id;
        public String filename = "";
        public long sizeBytes = 0;
        public long downloadedAt = 0;
        public String source = "";
    }

    public DbHelper(Context ctx) {
        super(ctx, "ub_downloader.db", null, 3);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE downloads ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "backend_id TEXT,"
                + "url TEXT NOT NULL,"
                + "title TEXT,"
                + "quality TEXT,"
                + "format_label TEXT,"
                + "status TEXT,"
                + "progress REAL DEFAULT 0,"
                + "filename TEXT,"
                + "size_bytes INTEGER DEFAULT 0,"
                + "downloaded_bytes INTEGER DEFAULT 0,"
                + "total_bytes INTEGER DEFAULT 0,"
                + "speed_text TEXT,"
                + "eta_text TEXT,"
                + "thumbnail_url TEXT,"
                + "error TEXT,"
                + "created_at INTEGER)");
        db.execSQL("CREATE TABLE history ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "filename TEXT NOT NULL,"
                + "size_bytes INTEGER DEFAULT 0,"
                + "downloaded_at INTEGER,"
                + "source TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV < 2) {
            String[] cols = {
                    "ALTER TABLE downloads ADD COLUMN downloaded_bytes INTEGER DEFAULT 0",
                    "ALTER TABLE downloads ADD COLUMN total_bytes INTEGER DEFAULT 0",
                    "ALTER TABLE downloads ADD COLUMN speed_text TEXT",
            };
            for (String sql : cols) {
                try {
                    db.execSQL(sql);
                } catch (Exception ignored) {
                }
            }
        }
        if (oldV < 3) {
            String[] cols3 = {
                    "ALTER TABLE downloads ADD COLUMN eta_text TEXT",
                    "ALTER TABLE downloads ADD COLUMN thumbnail_url TEXT",
            };
            for (String sql : cols3) {
                try {
                    db.execSQL(sql);
                } catch (Exception ignored) {
                }
            }
        }
    }

    public long insertDownload(String url, String title, String quality, String formatLabel) {
        return insertDownload(url, title, quality, formatLabel, "");
    }

    public long insertDownload(String url, String title, String quality, String formatLabel,
                               String thumbnailUrl) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("url", url);
        v.put("title", title);
        v.put("quality", quality);
        v.put("format_label", formatLabel);
        v.put("thumbnail_url", thumbnailUrl == null ? "" : thumbnailUrl);
        v.put("status", "QUEUED");
        v.put("created_at", System.currentTimeMillis());
        long id = db.insert("downloads", null, v);
        db.close();
        return id;
    }

    public void updateDownload(long id, String backendId, String status, double progress,
                               String filename, long sizeBytes, String error) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        if (backendId != null) v.put("backend_id", backendId);
        if (status != null) v.put("status", status);
        v.put("progress", progress);
        if (filename != null) v.put("filename", filename);
        v.put("size_bytes", sizeBytes);
        if (error != null) v.put("error", error);
        db.update("downloads", v, "id=?", new String[]{String.valueOf(id)});
        db.close();
    }

    public void updateProgress(long id, String backendId, String status, double progress,
                               String filename, long sizeBytes, String error,
                               long downloadedBytes, long totalBytes, String speedText,
                               String etaText) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        if (backendId != null) v.put("backend_id", backendId);
        if (status != null) v.put("status", status);
        v.put("progress", progress);
        if (filename != null) v.put("filename", filename);
        v.put("size_bytes", sizeBytes);
        if (error != null) v.put("error", error);
        v.put("downloaded_bytes", downloadedBytes);
        v.put("total_bytes", totalBytes);
        v.put("speed_text", speedText == null ? "" : speedText);
        v.put("eta_text", etaText == null ? "" : etaText);
        db.update("downloads", v, "id=?", new String[]{String.valueOf(id)});
        db.close();
    }

    public void setStatus(long id, String status) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        v.put("status", status);
        db.update("downloads", v, "id=?", new String[]{String.valueOf(id)});
        db.close();
    }

    public List<DownloadItem> getDownloads() {
        List<DownloadItem> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query("downloads", null, null, null, null, null,
                "created_at DESC");
        while (c.moveToNext()) {
            DownloadItem d = new DownloadItem();
            d.id = c.getLong(c.getColumnIndexOrThrow("id"));
            d.backendId = s(c.getString(c.getColumnIndexOrThrow("backend_id")));
            d.url = s(c.getString(c.getColumnIndexOrThrow("url")));
            d.title = s(c.getString(c.getColumnIndexOrThrow("title")));
            d.quality = s(c.getString(c.getColumnIndexOrThrow("quality")));
            d.formatLabel = s(c.getString(c.getColumnIndexOrThrow("format_label")));
            d.status = s(c.getString(c.getColumnIndexOrThrow("status")));
            d.progress = c.getDouble(c.getColumnIndexOrThrow("progress"));
            d.filename = s(c.getString(c.getColumnIndexOrThrow("filename")));
            d.sizeBytes = c.getLong(c.getColumnIndexOrThrow("size_bytes"));
            d.downloadedBytes = c.getLong(c.getColumnIndexOrThrow("downloaded_bytes"));
            d.totalBytes = c.getLong(c.getColumnIndexOrThrow("total_bytes"));
            d.speedText = s(c.getString(c.getColumnIndexOrThrow("speed_text")));
            int etaIdx = c.getColumnIndex("eta_text");
            d.etaText = etaIdx >= 0 ? s(c.getString(etaIdx)) : "";
            int thumbIdx = c.getColumnIndex("thumbnail_url");
            d.thumbnailUrl = thumbIdx >= 0 ? s(c.getString(thumbIdx)) : "";
            d.error = s(c.getString(c.getColumnIndexOrThrow("error")));
            d.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
            out.add(d);
        }
        c.close();
        db.close();
        return out;
    }

    public void deleteDownload(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("downloads", "id=?", new String[]{String.valueOf(id)});
        db.close();
    }

    public void clearFinished() {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("downloads", "status IN ('COMPLETED','FAILED','STOPPED')", null);
        db.close();
    }

    public void addHistory(String filename, long sizeBytes, String source) {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.query("history", new String[]{"id"}, "filename=?",
                new String[]{filename}, null, null, null);
        boolean exists = c.moveToFirst();
        c.close();
        if (exists) {
            ContentValues v = new ContentValues();
            v.put("size_bytes", sizeBytes);
            db.update("history", v, "filename=?", new String[]{filename});
        } else {
            ContentValues v = new ContentValues();
            v.put("filename", filename);
            v.put("size_bytes", sizeBytes);
            v.put("downloaded_at", System.currentTimeMillis());
            v.put("source", source);
            db.insert("history", null, v);
        }
        db.close();
    }

    public List<HistoryItem> getHistory() {
        List<HistoryItem> out = new ArrayList<>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query("history", null, null, null, null, null,
                "downloaded_at DESC");
        while (c.moveToNext()) {
            HistoryItem h = new HistoryItem();
            h.id = c.getLong(c.getColumnIndexOrThrow("id"));
            h.filename = s(c.getString(c.getColumnIndexOrThrow("filename")));
            h.sizeBytes = c.getLong(c.getColumnIndexOrThrow("size_bytes"));
            h.downloadedAt = c.getLong(c.getColumnIndexOrThrow("downloaded_at"));
            h.source = s(c.getString(c.getColumnIndexOrThrow("source")));
            out.add(h);
        }
        c.close();
        db.close();
        return out;
    }

    public void deleteHistory(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.delete("history", "id=?", new String[]{String.valueOf(id)});
        db.close();
    }

    private static String s(String v) {
        return v == null ? "" : v;
    }
}
