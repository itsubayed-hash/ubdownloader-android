package com.ub.downloader;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Downloads tab: local records mirrored from backend jobs. */
public class DownloadsTab {
    private final MainActivity act;
    private final LinearLayout root;
    private final TextView countText;
    private final ListView listView;
    private final Adapter adapter = new Adapter();
    private List<DbHelper.DownloadItem> items = new ArrayList<>();
    private static final Map<String, Bitmap> THUMB_CACHE = new HashMap<>();

    public DownloadsTab(final MainActivity activity) {
        this.act = activity;
        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(activity, 16);
        root.setPadding(pad, Ui.dp(activity, 12), pad, Ui.dp(activity, 8));

        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = Ui.text(activity, "Downloads", 22, Ui.TEXT, true);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        title.setLayoutParams(titleLp);
        header.addView(title);
        root.addView(header);

        countText = Ui.text(activity, "", 13.5f, Ui.TEXT_MID, false);
        LinearLayout.LayoutParams ctLp = Ui.matchWrap(activity, 4, 0);
        ctLp.bottomMargin = Ui.dp(activity, 10);
        countText.setLayoutParams(ctLp);
        root.addView(countText);

        listView = new ListView(activity);
        listView.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        listView.setDividerHeight(Ui.dp(activity, 8));
        listView.setCacheColorHint(Color.TRANSPARENT);
        listView.setAdapter(adapter);
        LinearLayout.LayoutParams lvLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        listView.setLayoutParams(lvLp);
        root.addView(listView);
        listView.setOnItemClickListener((parent, view, position, id) -> {
            DbHelper.DownloadItem d = items.get(position);
            act.showDownloadDetails(d);
        });
    }

    public View root() {
        return root;
    }

    public void refresh() {
        try {
            items = act.db.getDownloads();
        } catch (Exception e) {
            items = new ArrayList<>();
        }
        adapter.notifyDataSetChanged();
        int active = 0;
        int failed = 0;
        int done = 0;
        for (DbHelper.DownloadItem d : items) {
            if ("DOWNLOADING".equals(d.status) || "QUEUED".equals(d.status)) active++;
            else if ("FAILED".equals(d.status)) failed++;
            else if ("COMPLETED".equals(d.status)) done++;
        }
        StringBuilder sb = new StringBuilder();
        if (active > 0) sb.append(active).append(" downloading • ");
        if (failed > 0) sb.append(failed).append(" failed • ");
        sb.append(done).append(" completed");
        countText.setText(sb.toString());
    }

    private String statusLabel(DbHelper.DownloadItem d) {
        if ("DOWNLOADING".equals(d.status)) {
            StringBuilder sb = new StringBuilder();
            sb.append("Downloading ").append(String.format(java.util.Locale.ENGLISH, "%.1f%%", d.progress));
            if (d.speedText != null && !d.speedText.isEmpty()) {
                sb.append(" • ").append(d.speedText);
            }
            if (d.totalBytes > 0) {
                sb.append(" • ").append(MainActivity.formatSize(d.downloadedBytes))
                        .append(" / ").append(MainActivity.formatSize(d.totalBytes));
            }
            if (d.etaText != null && !d.etaText.isEmpty() && !"Unknown".equals(d.etaText)) {
                sb.append(" • ETA ").append(d.etaText);
            }
            return sb.toString();
        }
        if ("QUEUED".equals(d.status)) return "Queued…";
        if ("COMPLETED".equals(d.status)) return "Completed";
        if ("STOPPED".equals(d.status)) return "Paused — tap Retry to resume";
        if ("FAILED".equals(d.status)) return "Failed";
        return d.status;
    }

    private void loadThumbnail(final String url, final ImageView iv) {
        iv.setTag(url);
        if (url == null || url.isEmpty()) {
            iv.setImageDrawable(null);
            return;
        }
        Bitmap cached;
        synchronized (THUMB_CACHE) {
            cached = THUMB_CACHE.get(url);
        }
        if (cached != null) {
            iv.setImageBitmap(cached);
            return;
        }
        new Thread(() -> {
            Bitmap bmp = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(15000);
                InputStream in = conn.getInputStream();
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inJustDecodeBounds = true;
                BitmapFactory.decodeStream(in, null, opts);
                in.close();
                conn.disconnect();
                int sample = 1;
                while (opts.outWidth / (sample * 2) >= 240 && sample < 16) sample *= 2;
                opts.inSampleSize = sample;
                opts.inJustDecodeBounds = false;
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(15000);
                in = conn.getInputStream();
                bmp = BitmapFactory.decodeStream(in, null, opts);
                in.close();
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            if (bmp != null) {
                synchronized (THUMB_CACHE) {
                    if (THUMB_CACHE.size() > 60) THUMB_CACHE.clear();
                    THUMB_CACHE.put(url, bmp);
                }
                final Bitmap b = bmp;
                act.runOnUiThread(() -> {
                    if (url.equals(iv.getTag())) iv.setImageBitmap(b);
                });
            }
        }).start();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int p) { return items.get(p); }
        @Override public long getItemId(int p) { return items.get(p).id; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            final DbHelper.DownloadItem d = items.get(position);
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(Ui.ripple(Ui.rounded(act, Ui.CARD, 16), Ui.CYAN));
            Ui.shadow(act, card);
            int p = Ui.dp(act, 14);
            card.setPadding(p, p, p, p);
            card.setClickable(true);

            String title = (d.title != null && !d.title.isEmpty()) ? d.title : d.url;

            LinearLayout topRow = new LinearLayout(act);
            topRow.setOrientation(LinearLayout.HORIZONTAL);
            topRow.setGravity(Gravity.CENTER_VERTICAL);
            card.addView(topRow);

            ImageView thumb = new ImageView(act);
            thumb.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.setBackground(Ui.rounded(act, Ui.CARD_2, 10));
            LinearLayout.LayoutParams thumbLp = new LinearLayout.LayoutParams(
                    Ui.dp(act, 92), Ui.dp(act, 64));
            thumbLp.rightMargin = Ui.dp(act, 12);
            thumb.setLayoutParams(thumbLp);
            topRow.addView(thumb);
            loadThumbnail(d.thumbnailUrl, thumb);

            LinearLayout texts = new LinearLayout(act);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams textsLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            texts.setLayoutParams(textsLp);
            topRow.addView(texts);

            TextView titleView = Ui.text(act, title, 15.5f, Ui.TEXT, true);
            titleView.setMaxLines(2);
            titleView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(titleView);

            LinearLayout metaRow = new LinearLayout(act);
            metaRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams mrLp = Ui.matchWrap(act, 6, 0);
            metaRow.setLayoutParams(mrLp);
            TextView srcChip = Ui.chip(act, MainActivity.sourceFromUrl(d.url),
                    Ui.CARD_2, Ui.CYAN);
            metaRow.addView(srcChip);
            TextView fmt = Ui.text(act,
                    (d.formatLabel == null || d.formatLabel.isEmpty()) ? d.quality : d.formatLabel,
                    13, Ui.TEXT_MID, false);
            LinearLayout.LayoutParams fmtLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fmtLp.leftMargin = Ui.dp(act, 10);
            fmtLp.gravity = Gravity.CENTER_VERTICAL;
            fmt.setLayoutParams(fmtLp);
            metaRow.addView(fmt);
            texts.addView(metaRow);

            TextView statusView = Ui.text(act, statusLabel(d), 13.5f,
                    "FAILED".equals(d.status) ? Ui.RED
                            : "COMPLETED".equals(d.status) ? Ui.GREEN_BRIGHT : Ui.TEXT_MID, true);
            LinearLayout.LayoutParams stLp = Ui.matchWrap(act, 8, 0);
            statusView.setLayoutParams(stLp);
            texts.addView(statusView);

            if ("DOWNLOADING".equals(d.status) || "QUEUED".equals(d.status)) {
                ProgressBar bar = new ProgressBar(act, null,
                        android.R.attr.progressBarStyleHorizontal);
                bar.setMax(100);
                bar.setProgress((int) d.progress);
                try {
                    bar.getProgressDrawable().setTint(Ui.CYAN);
                } catch (Exception ignored) {
                }
                LinearLayout.LayoutParams barLp = Ui.matchWrap(act, 6, 0);
                bar.setLayoutParams(barLp);
                card.addView(bar);
            }

            if (d.sizeBytes > 0) {
                TextView sizeView = Ui.text(act,
                        MainActivity.formatSize(d.sizeBytes)
                                + (d.filename != null && !d.filename.isEmpty() ? " • " + d.filename : ""),
                        12.5f, Ui.TEXT_MID, false);
                sizeView.setMaxLines(2);
                sizeView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                LinearLayout.LayoutParams szLp = Ui.matchWrap(act, 4, 0);
                sizeView.setLayoutParams(szLp);
                card.addView(sizeView);
            }

            if ("FAILED".equals(d.status) && d.error != null && !d.error.isEmpty()) {
                TextView errView = Ui.text(act, d.error, 12.5f, Ui.RED, false);
                errView.setMaxLines(3);
                errView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                errView.setBackground(Ui.rounded(act, Color.parseColor("#2A1219"), 10));
                int ep = Ui.dp(act, 10);
                errView.setPadding(ep, Ui.dp(act, 8), ep, Ui.dp(act, 8));
                LinearLayout.LayoutParams eLp = Ui.matchWrap(act, 8, 0);
                errView.setLayoutParams(eLp);
                card.addView(errView);
            }

            LinearLayout btnRow = new LinearLayout(act);
            btnRow.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams brLp = Ui.matchWrap(act, 10, 0);
            btnRow.setLayoutParams(brLp);
            if ("FAILED".equals(d.status) || "STOPPED".equals(d.status)) {
                Button retry = Ui.ghostButton(act, "↻ Retry");
                retry.setTextSize(13);
                retry.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(act, 42)));
                retry.setOnClickListener(v -> act.retryDownload(d));
                btnRow.addView(retry);
            }
            if ("DOWNLOADING".equals(d.status) || "QUEUED".equals(d.status)) {
                Button cancel = Ui.ghostButton(act, "✕ Cancel");
                cancel.setTextSize(13);
                cancel.setTextColor(Ui.RED);
                LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(act, 42));
                cLp.leftMargin = Ui.dp(act, 8);
                cancel.setLayoutParams(cLp);
                cancel.setOnClickListener(v -> act.cancelDownload(d));
                btnRow.addView(cancel);
            }
            if ("COMPLETED".equals(d.status) && d.filename != null && !d.filename.isEmpty()) {
                Button open = Ui.ghostButton(act, "▶ Open");
                open.setTextSize(13);
                open.setLayoutParams(new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(act, 42)));
                open.setOnClickListener(v -> act.openBackendFile(d.filename));
                btnRow.addView(open);
            }
            if (btnRow.getChildCount() > 0) card.addView(btnRow);
            return card;
        }
    }
}
