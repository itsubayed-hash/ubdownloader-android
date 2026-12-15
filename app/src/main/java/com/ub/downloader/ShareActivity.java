package com.ub.downloader;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Share-sheet activity: opens straight from YouTube/Facebook/Instagram share.
 * Shows video title + thumbnail + per-quality estimated sizes, then one tap
 * on Download starts the download (no second download press inside Home).
 */
public class ShareActivity extends Activity {

    private static class Option {
        String quality = "";
        String label = "";
        long totalSize = 0;
    }

    private String url;
    private String cacheKey = "";
    private String parsedTitle = "";
    private String parsedThumb = "";
    private String selectedQuality = "720";
    private final List<Option> options = new ArrayList<>();

    private TextView titleText;
    private TextView metaText;
    private TextView statusText;
    private TextView thumbPlaceholder;
    private ImageView thumbView;
    private LinearLayout optionsContainer;
    private Button downloadBtn;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("ub_settings", MODE_PRIVATE);
        selectedQuality = prefs.getString("quality", "720");

        String shared = null;
        if (Intent.ACTION_SEND.equals(getIntent().getAction())) {
            shared = getIntent().getStringExtra(Intent.EXTRA_TEXT);
        } else if (getIntent().getData() != null) {
            shared = getIntent().getData().toString();
        }
        url = MainActivity.extractUrl(shared);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(this, 18);
        root.setPadding(pad, Ui.dp(this, 16), pad, Ui.dp(this, 20));

        TextView heading = Ui.text(this, "Download this video?", 21, Ui.TEXT, true);
        root.addView(heading);

        thumbView = new ImageView(this);
        thumbView.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbView.setBackground(Ui.rounded(this, Ui.CARD, 16));
        LinearLayout.LayoutParams thumbLp = Ui.matchWrap(this, 14, 190);
        thumbView.setLayoutParams(thumbLp);
        root.addView(thumbView);
        thumbPlaceholder = Ui.text(this, "▶", 34, Ui.CYAN, true);
        thumbPlaceholder.setGravity(Gravity.CENTER);
        // placeholder overlays the empty thumb area via same slot: keep simple,
        // the ImageView background shows when no bitmap is loaded yet.
        thumbView.setContentDescription("Video thumbnail");

        titleText = Ui.text(this, "Getting video info…", 16, Ui.TEXT, true);
        titleText.setMaxLines(3);
        LinearLayout.LayoutParams titleLp = Ui.matchWrap(this, 14, 0);
        titleText.setLayoutParams(titleLp);
        root.addView(titleText);

        metaText = Ui.text(this, "", 13, Ui.TEXT_MID, false);
        LinearLayout.LayoutParams metaLp = Ui.matchWrap(this, 4, 0);
        metaText.setLayoutParams(metaLp);
        root.addView(metaText);

        statusText = Ui.text(this, "", 13, Ui.CYAN, false);
        LinearLayout.LayoutParams stLp = Ui.matchWrap(this, 6, 0);
        statusText.setLayoutParams(stLp);
        root.addView(statusText);

        TextView qLabel = Ui.sectionTitle(this, "Select quality");
        LinearLayout.LayoutParams qlLp = Ui.matchWrap(this, 18, 0);
        qLabel.setLayoutParams(qlLp);
        root.addView(qLabel);

        optionsContainer = new LinearLayout(this);
        optionsContainer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams ocLp = Ui.matchWrap(this, 8, 0);
        optionsContainer.setLayoutParams(ocLp);
        root.addView(optionsContainer);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brLp = Ui.matchWrap(this, 16, 54);
        btnRow.setLayoutParams(brLp);

        Button cancelBtn = Ui.ghostButton(this, "Cancel");
        LinearLayout.LayoutParams cancelLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        cancelLp.rightMargin = Ui.dp(this, 6);
        cancelBtn.setLayoutParams(cancelLp);
        cancelBtn.setOnClickListener(v -> finish());
        btnRow.addView(cancelBtn);

        downloadBtn = Ui.button(this, "⬇ Download",
                Ui.brandGradient(this, 14), Color.parseColor("#081120"));
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1.4f);
        dlLp.leftMargin = Ui.dp(this, 6);
        downloadBtn.setLayoutParams(dlLp);
        downloadBtn.setEnabled(false);
        downloadBtn.setOnClickListener(v -> startFromShare());
        btnRow.addView(downloadBtn);
        root.addView(btnRow);

        TextView note = Ui.text(this,
                "File will be saved in Download/UBDownloader",
                12.5f, Ui.TEXT_MID, false);
        LinearLayout.LayoutParams noteLp = Ui.matchWrap(this, 10, 0);
        note.setLayoutParams(noteLp);
        root.addView(note);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.addView(root);
        setContentView(scroll);

        if (url == null || url.isEmpty()) {
            titleText.setText("No link found");
            statusText.setText("The shared text did not contain a video link.");
            buildFallbackOptions();
            renderOptions();
            return;
        }
        new Thread(this::loadInfo).start();
    }

    private void loadInfo() {
        boolean serverOk = Backend.ensureServer();
        Backend.Result probe;
        if (serverOk) {
            probe = Backend.probe(url);
        } else {
            probe = new Backend.Result();
            probe.ok = false;
            probe.error = "Server is off. Allow UB Downloader in KernelSU, then reopen the share.";
        }
        final Backend.Result result = probe;
        runOnUiThread(() -> applyProbe(result));
    }

    private void applyProbe(Backend.Result probe) {
        if (probe.ok && probe.json != null) {
            JSONObject j = probe.json;
            String title = j.optString("title", "Video");
            parsedTitle = title;
            cacheKey = j.optString("cache_key", "");
            titleText.setText(title);
            String uploader = j.optString("uploader", "");
            long duration = j.optLong("duration", 0);
            int maxHeight = j.optInt("max_height", -1);
            StringBuilder meta = new StringBuilder();
            if (!uploader.isEmpty()) meta.append(uploader);
            if (duration > 0) {
                if (meta.length() > 0) meta.append(" • ");
                meta.append(formatDuration(duration));
            }
            if (maxHeight > 0) {
                if (meta.length() > 0) meta.append(" • ");
                meta.append("Up to ").append(maxHeight).append("p");
            }
            metaText.setText(meta.toString());

            options.clear();
            long bestSize = j.optLong("best_filesize", 0);
            options.add(makeOption("best", "Best Video", bestSize));
            JSONArray arr = j.optJSONArray("size_options");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    options.add(makeOption(
                            o.optString("quality", ""),
                            o.optString("label", o.optString("quality", "")),
                            o.optLong("total_filesize", 0)));
                }
            }
            options.add(makeOption("mp3", "Audio MP3", j.optLong("audio_filesize", 0)));

            String thumbUrl = j.optString("thumbnail", "");
            parsedThumb = thumbUrl;
            if (!thumbUrl.isEmpty()) {
                loadThumbnail(thumbUrl);
            }
            statusText.setText("Select a quality, then tap Download.");
        } else {
            titleText.setText("Video info could not be loaded");
            statusText.setText(probe.error == null || probe.error.isEmpty()
                    ? "Please try again."
                    : probe.error + "\nYou can still try downloading.");
            buildFallbackOptions();
        }
        pickDefaultSelection();
        renderOptions();
        downloadBtn.setEnabled(true);
    }

    private Option makeOption(String quality, String label, long size) {
        Option o = new Option();
        o.quality = quality;
        o.label = label;
        o.totalSize = size;
        return o;
    }

    private void buildFallbackOptions() {
        options.clear();
        options.add(makeOption("best", "Best Video", 0));
        options.add(makeOption("1080", "1080p", 0));
        options.add(makeOption("720", "720p", 0));
        options.add(makeOption("480", "480p", 0));
        options.add(makeOption("360", "360p", 0));
        options.add(makeOption("mp3", "Audio MP3", 0));
    }

    private void pickDefaultSelection() {
        String pref = prefs.getString("quality", "720");
        for (Option o : options) {
            if (o.quality.equals(pref)) {
                selectedQuality = pref;
                return;
            }
        }
        for (Option o : options) {
            if (o.quality.equals("720")) {
                selectedQuality = "720";
                return;
            }
        }
        if (!options.isEmpty()) selectedQuality = options.get(0).quality;
    }

    private void renderOptions() {
        optionsContainer.removeAllViews();
        for (Option o : options) {
            boolean sel = o.quality.equals(selectedQuality);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(sel
                    ? Ui.ripple(Ui.brandGradient(this, 14), Color.WHITE)
                    : Ui.ripple(Ui.roundedStroke(this, Ui.CARD, Ui.STROKE, 14), Ui.CYAN));
            int ph = Ui.dp(this, 14);
            row.setPadding(ph, Ui.dp(this, 12), ph, Ui.dp(this, 12));
            LinearLayout.LayoutParams rowLp = Ui.matchWrap(this, 0, 0);
            rowLp.bottomMargin = Ui.dp(this, 8);
            row.setLayoutParams(rowLp);
            row.setClickable(true);

            int fg = sel ? Color.parseColor("#081120") : Ui.TEXT;
            int fgMid = sel ? Color.parseColor("#26324D") : Ui.TEXT_MID;
            TextView radio = Ui.text(this, sel ? "◉" : "○", 17, fg, true);
            row.addView(radio);

            TextView label = Ui.text(this, o.label, 15.5f, fg, true);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            labelLp.leftMargin = Ui.dp(this, 10);
            label.setLayoutParams(labelLp);
            row.addView(label);

            String sizeText = o.totalSize > 0
                    ? "≈ " + MainActivity.formatSize(o.totalSize)
                    : "Size unknown";
            TextView size = Ui.text(this, sizeText, 13, fgMid, true);
            row.addView(size);

            final String q = o.quality;
            row.setOnClickListener(v -> {
                selectedQuality = q;
                prefs.edit().putString("quality", q).apply();
                renderOptions();
            });
            optionsContainer.addView(row);
        }
    }

    private void loadThumbnail(final String thumbUrl) {
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(thumbUrl).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(15000);
                InputStream in = conn.getInputStream();
                final Bitmap bmp = BitmapFactory.decodeStream(in);
                in.close();
                if (bmp != null) {
                    runOnUiThread(() -> {
                        try {
                            thumbView.setImageBitmap(bmp);
                        } catch (Exception ignored) {
                        }
                    });
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        }).start();
    }

    private void startFromShare() {
        if (url == null || url.isEmpty()) return;
        Intent i = new Intent(this, MainActivity.class);
        i.putExtra("start_url", url);
        i.putExtra("start_quality", selectedQuality);
        i.putExtra("start_cache_key", cacheKey);
        i.putExtra("start_title", parsedTitle);
        i.putExtra("start_thumbnail", parsedThumb);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(i);
        finish();
    }

    private static String formatDuration(long sec) {
        if (sec <= 0) return "";
        long h = sec / 3600;
        long m = (sec % 3600) / 60;
        long s = sec % 60;
        if (h > 0) return String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, s);
        return String.format(Locale.ENGLISH, "%d:%02d", m, s);
    }
}
