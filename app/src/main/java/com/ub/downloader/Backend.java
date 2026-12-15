package com.ub.downloader;

import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Client for the local UB Downloader backend (127.0.0.1:8898, yt-dlp engine). */
public class Backend {
    private static final String TAG = "UBDown";
    public static final String BASE = "http://127.0.0.1:8898";
    private static final String PROJECT_DIR =
            "/data/user/0/ai.antigem/files/home/projects/ubdownloader";
    private static final String START_CMD =
            "export PATH=/data/user/0/ai.antigem/files/usr/bin:$PATH; "
                    + "cd " + PROJECT_DIR + " && nohup ./run.sh >> server.log 2>&1 < /dev/null &";

    public static class Result {
        public boolean ok;
        public JSONObject json;
        public String error = "";
    }

    public static class FileItem {
        public String name = "";
        public long size = 0;
        public long modified = 0;
    }

    private static Result http(String method, String path, JSONObject body,
                               int connectMs, int readMs) {
        Result r = new Result();
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(BASE + path).openConnection();
            conn.setConnectTimeout(connectMs);
            conn.setReadTimeout(readMs);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept", "application/json");
            if (body != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                OutputStream os = conn.getOutputStream();
                os.write(body.toString().getBytes(StandardCharsets.UTF_8));
                os.close();
            }
            int code = conn.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? conn.getInputStream() : conn.getErrorStream();
            StringBuilder sb = new StringBuilder();
            if (in != null) {
                BufferedReader br = new BufferedReader(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                String line;
                while ((line = br.readLine()) != null) sb.append(line);
                br.close();
            }
            String text = sb.toString().trim();
            if (!text.isEmpty()) {
                try {
                    r.json = new JSONObject(text);
                } catch (Exception ignored) {
                }
            }
            r.ok = code >= 200 && code < 300;
            if (!r.ok) {
                r.error = r.json != null ? r.json.optString("error", "HTTP " + code)
                        : "HTTP " + code;
                String detail = r.json != null ? r.json.optString("detail", "") : "";
                if (!detail.isEmpty()) r.error = r.error + "\n" + detail;
            }
            return r;
        } catch (Exception e) {
            r.ok = false;
            r.error = "Could not connect to server: " + e.getMessage();
            return r;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static Result health() {
        return http("GET", "/api/health", null, 1500, 4000);
    }

    public static boolean isHealthy() {
        Result r = health();
        return r.ok;
    }

    public static boolean ensureServer() {
        if (isHealthy()) return true;
        tryStartViaSu();
        long deadline = System.currentTimeMillis() + 30000;
        while (System.currentTimeMillis() < deadline) {
            if (isHealthy()) return true;
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return isHealthy();
    }

    public static void tryStartViaSu() {
        String[] candidates = {"/system/bin/su", "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "su"};
        for (String su : candidates) {
            if (!su.equals("su") && !new File(su).exists()) continue;
            Process p = null;
            try {
                Log.d(TAG, "trying su start: " + su);
                p = Runtime.getRuntime().exec(new String[]{su, "-c", START_CMD});
                long deadline = System.currentTimeMillis() + 15000;
                while (System.currentTimeMillis() < deadline) {
                    if (isHealthy()) return;
                    if (!p.isAlive()) break;
                    Thread.sleep(400);
                }
                if (p.isAlive()) p.destroy();
                if (isHealthy()) return;
            } catch (Exception e) {
                Log.e(TAG, "su start failed: " + su, e);
                if (p != null) p.destroy();
            }
        }
    }

    public static Result probe(String url) {
        JSONObject b = new JSONObject();
        try {
            b.put("url", url);
        } catch (Exception ignored) {
        }
        return http("POST", "/api/probe", b, 10000, 95000);
    }

    public static Result startDownload(String url, String quality) {
        return startDownload(url, quality, "");
    }

    /** Start using a cached probe (cacheKey from a previous /api/probe): the
     *  server skips re-extracting the video, so the download starts instantly. */
    public static Result startDownload(String url, String quality, String cacheKey) {
        JSONObject b = new JSONObject();
        try {
            b.put("url", url);
            b.put("quality", quality);
            if (cacheKey != null && !cacheKey.isEmpty()) {
                b.put("cache_key", cacheKey);
            }
        } catch (Exception ignored) {
        }
        return http("POST", "/api/download", b, 10000, 15000);
    }

    public static Result job(String id) {
        return http("GET", "/api/job/" + id, null, 5000, 10000);
    }

    public static Result cancel(String id) {
        return http("POST", "/api/job/" + id + "/cancel", new JSONObject(), 5000, 10000);
    }

    public static List<FileItem> listFiles() {
        List<FileItem> out = new ArrayList<>();
        Result r = http("GET", "/api/jobs", null, 5000, 15000);
        if (!r.ok || r.json == null) return out;
        JSONArray arr = r.json.optJSONArray("files");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            FileItem f = new FileItem();
            f.name = o.optString("name", "");
            f.size = o.optLong("size", 0);
            f.modified = o.optLong("modified", 0) * 1000L;
            if (!f.name.isEmpty()) out.add(f);
        }
        return out;
    }

    public static Result cookiesStatus() {
        return http("GET", "/api/cookies", null, 5000, 10000);
    }

    public static Result saveCookies(String text) {
        JSONObject b = new JSONObject();
        try {
            b.put("text", text);
        } catch (Exception ignored) {
        }
        return http("POST", "/api/cookies", b, 5000, 15000);
    }

    public static Result deleteFile(String name) {
        JSONObject b = new JSONObject();
        try {
            b.put("name", name);
        } catch (Exception ignored) {
        }
        return http("POST", "/api/delete", b, 5000, 10000);
    }

    /** Update yt-dlp in the backend venv via su pip, then restart the server. Blocking: call off UI thread. */
    public static String updateYtDlp() {
        String pipCmd = "cd " + PROJECT_DIR
                + " && ./venv/bin/pip install -U yt-dlp >> update.log 2>&1; echo PIP_DONE >> update.log";
        if (!execSuWait(pipCmd, 5 * 60 * 1000L)) {
            return "su permission not granted. Allow UB Downloader in KernelSU first, then try again.";
        }
        String restartCmd = "export PATH=/data/user/0/ai.antigem/files/usr/bin:$PATH; "
                + "pkill -f 'ubdownloader/server.py' >/dev/null 2>&1; sleep 1; "
                + "cd " + PROJECT_DIR + " && nohup ./run.sh >> server.log 2>&1 < /dev/null &";
        execSuSpawn(restartCmd);
        long deadline = System.currentTimeMillis() + 30000;
        while (System.currentTimeMillis() < deadline) {
            if (isHealthy()) {
                Result h = health();
                String v = h.json != null ? h.json.optString("ytdlp", "?") : "?";
                return "Updated. Current yt-dlp: " + v;
            }
            try {
                Thread.sleep(600);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return "pip update seems done, but the server did not restart. Please reopen UB Downloader.";
    }

    private static boolean execSuWait(String cmd, long timeoutMs) {
        String[] candidates = {"/system/bin/su", "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "su"};
        for (String suBin : candidates) {
            if (!suBin.equals("su") && !new File(suBin).exists()) continue;
            Process p = null;
            try {
                p = Runtime.getRuntime().exec(new String[]{suBin, "-c", cmd});
                long deadline = System.currentTimeMillis() + timeoutMs;
                while (System.currentTimeMillis() < deadline) {
                    if (!p.isAlive()) return true;
                    Thread.sleep(500);
                }
                p.destroy();
                return false;
            } catch (Exception e) {
                Log.e(TAG, "execSuWait failed " + suBin, e);
                if (p != null) p.destroy();
            }
        }
        return false;
    }

    private static void execSuSpawn(String cmd) {
        String[] candidates = {"/system/bin/su", "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "su"};
        for (String suBin : candidates) {
            if (!suBin.equals("su") && !new File(suBin).exists()) continue;
            Process p = null;
            try {
                p = Runtime.getRuntime().exec(new String[]{suBin, "-c", cmd});
                long deadline = System.currentTimeMillis() + 5000;
                while (System.currentTimeMillis() < deadline) {
                    if (!p.isAlive()) break;
                    Thread.sleep(300);
                }
                if (p.isAlive()) p.destroy();
                return;
            } catch (Exception e) {
                if (p != null) p.destroy();
            }
        }
    }
}
