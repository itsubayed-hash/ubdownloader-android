package com.ub.downloader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * UB Downloader native app (updated replacement for com.ub.downloader 0.2.0).
 * Same beautiful tab interface + share-sheet entry as the old app, but the
 * download engine is the updated local backend (yt-dlp 2026.x, port 8898).
 */
public class MainActivity extends Activity {

    DbHelper db;
    SharedPreferences prefs;
    HomeTab homeTab;
    DownloadsTab downloadsTab;
    HistoryTab historyTab;
    SettingsTab settingsTab;

    private FrameLayout content;
    private TextView serverBadge;
    private final List<View> navItems = new ArrayList<>();
    private final List<IconView> navIcons = new ArrayList<>();
    private final List<TextView> navLabels = new ArrayList<>();
    private final List<View> tabRoots = new ArrayList<>();
    private final List<Runnable> tabRefreshers = new ArrayList<>();
    private int currentTab = 0;

    private final Set<Long> polling = Collections.synchronizedSet(new HashSet<Long>());
    private static final Pattern URL_RE = Pattern.compile("https?://[^\\s\"'<>]+");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        db = new DbHelper(this);
        prefs = getSharedPreferences("ub_settings", MODE_PRIVATE);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        // Header (same look as old app)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setBackground(Ui.primaryGradient(this));
        int hp = Ui.dp(this, 16);
        header.setPadding(hp, Ui.dp(this, 13), hp, Ui.dp(this, 15));
        header.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView logoBox = Ui.text(this, "⬇", 20, Color.WHITE, true);
        logoBox.setGravity(Gravity.CENTER);
        logoBox.setBackground(Ui.brandGradient(this, 12));
        int logoSz = Ui.dp(this, 42);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(logoSz, logoSz);
        logoLp.rightMargin = Ui.dp(this, 12);
        logoBox.setLayoutParams(logoLp);
        Ui.shadow(this, logoBox);
        header.addView(logoBox);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams titlesLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        titles.setLayoutParams(titlesLp);
        TextView brand = Ui.text(this, "UB Downloader", 20, Color.WHITE, true);
        titles.addView(brand);
        TextView tagline = Ui.text(this,
                "Save what you're allowed to keep", 11,
                Color.parseColor("#9FB6E8"), false);
        titles.addView(tagline);
        header.addView(titles);

        serverBadge = Ui.chip(this, "● Server …",
                Color.parseColor("#1F2C47"), Color.parseColor("#9FB6E8"));
        header.addView(serverBadge);
        root.addView(header);

        content = new FrameLayout(this);
        content.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(content);

        homeTab = new HomeTab(this);
        addTab(homeTab.root(), () -> homeTab.refresh());
        downloadsTab = new DownloadsTab(this);
        addTab(downloadsTab.root(), () -> downloadsTab.refresh());
        historyTab = new HistoryTab(this);
        addTab(historyTab.root(), () -> historyTab.refresh());
        settingsTab = new SettingsTab(this);
        addTab(settingsTab.root(), () -> settingsTab.refresh());

        // Bottom navigation
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackground(Ui.primaryGradient(this));
        nav.setElevation(Ui.dp(this, 8));
        int navPad = Ui.dp(this, 8);
        nav.setPadding(navPad, Ui.dp(this, 7), navPad, Ui.dp(this, 7));
        nav.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 68)));

        int[] iconTypes = {IconView.HOME, IconView.DOWNLOAD, IconView.HISTORY, IconView.SETTINGS};
        String[] labels = {"Home", "Downloads", "History", "Settings"};
        for (int i = 0; i < labels.length; i++) {
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setClickable(true);
            item.setFocusable(true);
            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            int m = Ui.dp(this, 3);
            itemLp.setMargins(m, 0, m, 0);
            item.setLayoutParams(itemLp);

            IconView icon = new IconView(this, iconTypes[i]);
            icon.setIconColor(Ui.TEXT_MID);
            LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            iconLp.gravity = Gravity.CENTER_HORIZONTAL;
            icon.setLayoutParams(iconLp);
            item.addView(icon);

            TextView label = Ui.text(this, labels[i], 11, Ui.TEXT_MID, false);
            label.setGravity(Gravity.CENTER);
            item.addView(label);

            final int idx = i;
            item.setOnClickListener(v -> switchTab(idx));
            navItems.add(item);
            navIcons.add(icon);
            navLabels.add(label);
            nav.addView(item);
        }
        root.addView(nav);

        setContentView(root);
        switchTab(0);
        importLegacyHistory();
        handleIntent(getIntent());
        handleStartExtra(getIntent());
        reconcilePolling();
        refreshServerBadge();
    }

    private void addTab(View view, Runnable refresher) {
        tabRoots.add(view);
        tabRefreshers.add(refresher);
    }

    void switchTab(int idx) {
        currentTab = idx;
        content.removeAllViews();
        View v = tabRoots.get(idx);
        if (v.getParent() != null) {
            ((ViewGroup) v.getParent()).removeView(v);
        }
        content.addView(v, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        content.setAlpha(0f);
        content.setTranslationY(Ui.dp(this, 8));
        content.animate().alpha(1f).translationY(0f).setDuration(200).start();

        for (int i = 0; i < navItems.size(); i++) {
            View item = navItems.get(i);
            IconView icon = navIcons.get(i);
            TextView label = navLabels.get(i);
            if (i == idx) {
                item.setBackground(Ui.ripple(Ui.brandGradient(this, 16), Color.WHITE));
                icon.setIconColor(Color.parseColor("#081120"));
                label.setTextColor(Color.parseColor("#081120"));
                label.setTypeface(Typeface.DEFAULT_BOLD);
            } else {
                item.setBackground(Ui.ripple(Ui.rounded(this, Color.TRANSPARENT, 16), Ui.CYAN));
                icon.setIconColor(Ui.TEXT_MID);
                label.setTextColor(Ui.TEXT_MID);
                label.setTypeface(Typeface.DEFAULT);
            }
        }
        Runnable r = tabRefreshers.get(idx);
        if (r != null) r.run();
    }

    void refreshTabs() {
        runOnUiThread(() -> {
            for (Runnable r : tabRefreshers) {
                if (r != null) r.run();
            }
            refreshServerBadge();
        });
    }

    private void refreshServerBadge() {
        new Thread(() -> {
            boolean on = Backend.isHealthy();
            runOnUiThread(() -> {
                if (serverBadge == null) return;
                serverBadge.setText(on ? "● Server ON" : "● Server OFF");
                serverBadge.setTextColor(on
                        ? Ui.GREEN_BRIGHT : Ui.AMBER);
            });
        }).start();
    }

    // ---------- Intent handling (share / view) ----------

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
        handleStartExtra(intent);
    }

    /** One-tap download from the share sheet: jump straight to Downloads and start. */
    private void handleStartExtra(Intent intent) {
        if (intent == null) return;
        String url = intent.getStringExtra("start_url");
        if (url == null || url.isEmpty()) return;
        String quality = intent.getStringExtra("start_quality");
        if (quality == null || quality.isEmpty()) {
            quality = prefs.getString("quality", "720");
        }
        String cacheKey = intent.getStringExtra("start_cache_key");
        String title = intent.getStringExtra("start_title");
        String thumb = intent.getStringExtra("start_thumbnail");
        intent.removeExtra("start_url");
        intent.removeExtra("start_quality");
        intent.removeExtra("start_cache_key");
        intent.removeExtra("start_title");
        intent.removeExtra("start_thumbnail");
        switchTab(1);
        startDownloadFlow(url, quality,
                cacheKey == null ? "" : cacheKey,
                title == null ? "" : title,
                thumb == null ? "" : thumb);
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String text = null;
        if (Intent.ACTION_SEND.equals(intent.getAction())) {
            text = intent.getStringExtra(Intent.EXTRA_TEXT);
        } else if (Intent.ACTION_VIEW.equals(intent.getDataString())) {
            text = intent.getDataString();
        } else if (intent.getData() != null) {
            text = intent.getData().toString();
        }
        String url = extractUrl(text);
        if (url != null && !url.isEmpty()) {
            if (homeTab != null) homeTab.setUrlText(url);
            switchTab(0);
            UiToast.show(this, "Link received — getting video info…");
        }
    }

    static String extractUrl(String text) {
        if (text == null) return null;
        Matcher m = URL_RE.matcher(text);
        if (m.find()) {
            String u = m.group();
            while (!u.isEmpty() && ".,)]}>\"'".indexOf(u.charAt(u.length() - 1)) >= 0
                    && !u.endsWith("youtu.be/")) {
                // keep trailing slash of a clean URL, strip sentence punctuation
                char last = u.charAt(u.length() - 1);
                if (last == '/' ) break;
                u = u.substring(0, u.length() - 1);
                if (u.isEmpty()) break;
                if (".,)]}>\"'".indexOf(u.charAt(u.length() - 1)) < 0) break;
            }
            return u;
        }
        String t = text.trim();
        return t.startsWith("http") ? t : null;
    }

    // ---------- Download flow ----------

    void startDownloadFromHome() {
        if (homeTab != null) homeTab.onDownloadPressed();
    }

    void startDownloadFlow(final String url, final String quality) {
        startDownloadFlow(url, quality, "", "", "");
    }

    /**
     * Start a download. When cacheKey comes from an earlier probe (Home
     * auto-parse or the share sheet), the redundant second probe is skipped
     * and the server starts downloading instantly from the cached info.
     */
    void startDownloadFlow(final String url, final String quality, final String cacheKey,
                           final String knownTitle, final String thumbnail) {
        final boolean hasCache = cacheKey != null && !cacheKey.isEmpty();
        homeTab.setStatus(hasCache ? "Starting download…"
                : "Checking server and video info (updated yt-dlp)…");
        new Thread(() -> {
            if (!Backend.ensureServer()) {
                homeTab.setStatus("Server is off. Allow UB Downloader in KernelSU, "
                        + "or try again in 1 minute (the watchdog will start it).");
                return;
            }
            String title = (knownTitle != null && !knownTitle.isEmpty()) ? knownTitle : url;
            Backend.Result probe = null;
            if (!hasCache) {
                probe = Backend.probe(url);
                if (probe.ok && probe.json != null) {
                    title = probe.json.optString("title", url);
                }
            }
            final long localId = db.insertDownload(url, title, quality, formatLabel(quality),
                    thumbnail == null ? "" : thumbnail);
            if (!hasCache && probe != null && !probe.ok) {
                db.updateDownload(localId, null, "FAILED", 0, null, 0, probe.error);
                homeTab.setStatus("Failed: " + firstLine(probe.error));
                refreshTabs();
                return;
            }
            homeTab.setStatus("Download starting: " + title);
            Backend.Result started = Backend.startDownload(url, quality, hasCache ? cacheKey : "");
            String backendId = started.ok && started.json != null
                    ? started.json.optString("id", "") : "";
            if (backendId.isEmpty()) {
                db.updateDownload(localId, null, "FAILED", 0, null, 0, started.error);
                homeTab.setStatus("Download could not start: " + firstLine(started.error));
                refreshTabs();
                return;
            }
            db.updateDownload(localId, backendId, "DOWNLOADING", 0, null, 0, "");
            runOnUiThread(() -> switchTab(1));
            startPolling(localId, backendId);
        }).start();
    }

    void retryDownload(final DbHelper.DownloadItem d) {
        new Thread(() -> {
            if (!Backend.ensureServer()) {
                UiToast.show(MainActivity.this, "Server is off, please try again");
                return;
            }
            Backend.Result started = Backend.startDownload(d.url, d.quality);
            String backendId = started.ok && started.json != null
                    ? started.json.optString("id", "") : "";
            if (backendId.isEmpty()) {
                db.updateDownload(d.id, null, "FAILED", 0, null, 0, started.error);
                refreshTabs();
                return;
            }
            db.updateDownload(d.id, backendId, "DOWNLOADING", 0, "", 0, "");
            refreshTabs();
            startPolling(d.id, backendId);
        }).start();
    }

    void cancelDownload(final DbHelper.DownloadItem d) {
        new Thread(() -> {
            if (d.backendId != null && !d.backendId.isEmpty()) {
                Backend.cancel(d.backendId);
            }
            db.setStatus(d.id, "STOPPED");
            refreshTabs();
        }).start();
    }

    private void startPolling(final long localId, final String backendId) {
        synchronized (polling) {
            if (polling.contains(localId)) return;
            polling.add(localId);
        }
        new Thread(() -> {
            int netFails = 0;
            try {
                for (int i = 0; i < 1800; i++) {
                    Backend.Result r = Backend.job(backendId);
                    if (!r.ok || r.json == null) {
                        netFails++;
                        if (netFails > 15) {
                            db.updateDownload(localId, backendId, "FAILED", 0, null, 0,
                                    "Connection to the server was lost");
                            break;
                        }
                        Thread.sleep(2000);
                        continue;
                    }
                    netFails = 0;
                    JSONObject j = r.json;
                    String st = j.optString("status", "");
                    double prog = j.optDouble("progress", 0);
                    String filename = j.optString("filename", "");
                    long size = j.optLong("size", 0);
                    if ("done".equals(st)) {
                        db.updateProgress(localId, backendId, "COMPLETED", 100,
                                filename, size, "", size, size, "", "");
                        String src = "Video";
                        try {
                            for (DbHelper.DownloadItem d : db.getDownloads()) {
                                if (d.id == localId) {
                                    src = sourceFromUrl(d.url);
                                    break;
                                }
                            }
                        } catch (Exception ignored) {
                        }
                        if (!filename.isEmpty()) db.addHistory(filename, size, src);
                        break;
                    } else if ("error".equals(st)) {
                        String err = j.optString("error", "Download failed");
                        String detail = j.optString("detail", "");
                        if (!detail.isEmpty()) err = err + "\n" + detail;
                        db.updateDownload(localId, backendId, "FAILED", prog, filename, size, err);
                        break;
                    } else {
                        db.updateProgress(localId, backendId, "DOWNLOADING", prog,
                                filename.isEmpty() ? null : filename, size, "",
                                j.optLong("downloaded_bytes", 0),
                                j.optLong("total_bytes", 0),
                                j.optString("speed_text", ""),
                                j.optString("eta_text", ""));
                    }
                    downloadsTabRefreshSafe();
                    Thread.sleep(2000);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } finally {
                synchronized (polling) {
                    polling.remove(localId);
                }
            }
            refreshTabs();
        }).start();
    }

    private void downloadsTabRefreshSafe() {
        runOnUiThread(() -> {
            if (downloadsTab != null) downloadsTab.refresh();
        });
    }

    private void reconcilePolling() {
        new Thread(() -> {
            try {
                for (DbHelper.DownloadItem d : db.getDownloads()) {
                    if (("DOWNLOADING".equals(d.status) || "QUEUED".equals(d.status))
                            && d.backendId != null && !d.backendId.isEmpty()) {
                        startPolling(d.id, d.backendId);
                    }
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    void showDownloadDetails(DbHelper.DownloadItem d) {
        StringBuilder sb = new StringBuilder();
        sb.append(d.title == null || d.title.isEmpty() ? d.url : d.title).append("\n\n");
        sb.append("Link: ").append(d.url).append("\n");
        sb.append("Quality: ").append(d.formatLabel == null ? d.quality : d.formatLabel).append("\n");
        sb.append("Status: ").append(d.status);
        if (d.filename != null && !d.filename.isEmpty()) {
            sb.append("\nFile: ").append(d.filename);
            if (d.sizeBytes > 0) sb.append(" (").append(formatSize(d.sizeBytes)).append(")");
        }
        if (d.error != null && !d.error.isEmpty()) {
            sb.append("\n\nError:\n").append(d.error);
        }
        new AlertDialog.Builder(this)
                .setTitle("Download details")
                .setMessage(sb.toString())
                .setPositiveButton("OK", null)
                .show();
    }

    void openBackendFile(String filename) {
        try {
            String url = Backend.BASE + "/files/" + URLEncoder.encode(filename, "UTF-8");
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            UiToast.show(this, "Could not open: " + e.getMessage());
        }
    }

    private void importLegacyHistory() {
        new Thread(() -> {
            try {
                File dir = new File("/sdcard/Download/UB Downloader");
                File[] files = dir.listFiles();
                if (files == null) return;
                for (File f : files) {
                    if (f.isFile()) {
                        db.addHistory(f.getName(), f.length(), "Old download");
                    }
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshTabs();
        reconcilePolling();
    }

    // ---------- Helpers ----------

    static String formatLabel(String quality) {
        if ("best".equals(quality)) return "Best · MP4";
        if ("1080".equals(quality)) return "1080p · MP4";
        if ("720".equals(quality)) return "720p · MP4";
        if ("480".equals(quality)) return "480p · MP4";
        if ("360".equals(quality)) return "360p · MP4";
        if ("mp3".equals(quality)) return "Audio · MP3";
        return quality + " · MP4";
    }

    static String sourceFromUrl(String url) {
        if (url == null) return "Direct link";
        String u = url.toLowerCase(Locale.ENGLISH);
        if (u.contains("youtube") || u.contains("youtu.be")) return "YouTube";
        if (u.contains("facebook") || u.contains("fb.watch") || u.contains("fb.com")) return "Facebook";
        if (u.contains("instagram")) return "Instagram";
        return "Direct link";
    }

    static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        double kb = bytes / 1024.0;
        if (kb < 1024) return String.format(Locale.ENGLISH, "%.1f KB", kb);
        double mb = kb / 1024.0;
        if (mb < 1024) return String.format(Locale.ENGLISH, "%.1f MB", mb);
        return String.format(Locale.ENGLISH, "%.2f GB", mb / 1024.0);
    }

    static String formatDate(long ms) {
        if (ms <= 0) return "-";
        return new SimpleDateFormat("d MMM, h:mm a", Locale.ENGLISH).format(new Date(ms));
    }

    private static String firstLine(String s) {
        if (s == null) return "";
        int i = s.indexOf('\n');
        return i >= 0 ? s.substring(0, i) : s;
    }
}
