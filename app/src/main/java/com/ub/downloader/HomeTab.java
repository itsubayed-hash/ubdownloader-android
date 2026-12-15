package com.ub.downloader;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Home tab: paste link, quality picker, quick access, recent downloads. */
public class HomeTab {
    private final MainActivity act;
    private final ScrollView scroll;
    private final EditText urlInput;
    private final TextView statusText;
    private final TextView videoCount;
    private final TextView audioCount;
    private final LinearLayout recentList;
    private final List<TextView> qualityChips = new ArrayList<>();
    private String selectedQuality = "720";

    // SnapTube-style parsed options, filled by the auto-parse after paste.
    private static class Option {
        String quality = "";
        String label = "";
        long totalSize = 0;
    }

    private final List<Option> parsedOptions = new ArrayList<>();
    private String lastParsedUrl = "";
    private String cacheKey = "";
    private String parsedTitle = "";
    private String parsedThumb = "";
    private LinearLayout optionsList;
    private TextView optionsTitle;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private Runnable pendingParse;

    private static final String[][] QUALITIES = {
            {"best", "Best Video"},
            {"1080", "1080p"},
            {"720", "720p"},
            {"480", "480p"},
            {"360", "360p"},
            {"mp3", "Audio MP3"},
    };

    public HomeTab(final MainActivity activity) {
        this.act = activity;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(activity, 18);
        root.setPadding(pad, Ui.dp(activity, 6), pad, Ui.dp(activity, 24));

        TextView label = Ui.text(activity, "Paste a link to get started", 15, Ui.TEXT, true);
        root.addView(label);

        urlInput = new EditText(activity);
        urlInput.setHint("https://…");
        urlInput.setHintTextColor(Color.parseColor("#5E7295"));
        urlInput.setTextColor(Ui.TEXT);
        urlInput.setTextSize(16);
        urlInput.setSingleLine(false);
        urlInput.setMaxLines(3);
        urlInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        urlInput.setBackground(Ui.roundedStroke(activity, Color.parseColor("#0A1322"),
                Ui.STROKE, 14));
        int ip = Ui.dp(activity, 14);
        urlInput.setPadding(ip, Ui.dp(activity, 13), ip, Ui.dp(activity, 13));
        LinearLayout.LayoutParams urlLp = Ui.matchWrap(activity, 10, 0);
        urlInput.setLayoutParams(urlLp);
        root.addView(urlInput);
        urlInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override public void afterTextChanged(Editable s) {
                String u = MainActivity.extractUrl(s == null ? "" : s.toString());
                if (pendingParse != null) uiHandler.removeCallbacks(pendingParse);
                if (u != null && u.length() > 12 && !u.equals(lastParsedUrl)) {
                    final String url = u;
                    pendingParse = () -> parseUrl(url);
                    uiHandler.postDelayed(pendingParse, 900);
                }
            }
        });

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams btnLp = Ui.matchWrap(activity, 12, 54);
        btnRow.setLayoutParams(btnLp);

        Button pasteBtn = Ui.ghostButton(activity, "📋 Paste");
        LinearLayout.LayoutParams pasteLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        pasteLp.rightMargin = Ui.dp(activity, 6);
        pasteBtn.setLayoutParams(pasteLp);
        pasteBtn.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) act.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null
                    && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(act);
                if (t != null) {
                    setUrlText(t.toString().trim());
                    parseUrl(t.toString());
                    return;
                }
            }
            UiToast.show(act, "Clipboard is empty — copy a link first");
        });
        btnRow.addView(pasteBtn);

        Button dlBtn = Ui.button(activity, "⬇ Download",
                Ui.brandGradient(activity, 14), Color.parseColor("#081120"));
        LinearLayout.LayoutParams dlLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1.4f);
        dlLp.leftMargin = Ui.dp(activity, 6);
        dlBtn.setLayoutParams(dlLp);
        dlBtn.setOnClickListener(v -> onDownloadPressed());
        btnRow.addView(dlBtn);
        root.addView(btnRow);

        statusText = Ui.text(activity,
                "Downloads use the updated yt-dlp engine. Paste a link and tap Download.",
                13, Ui.TEXT_MID, false);
        LinearLayout.LayoutParams stLp = Ui.matchWrap(activity, 10, 0);
        statusText.setLayoutParams(stLp);
        root.addView(statusText);

        optionsTitle = Ui.sectionTitle(activity, "Available downloads");
        LinearLayout.LayoutParams otLp = Ui.matchWrap(activity, 16, 0);
        optionsTitle.setLayoutParams(otLp);
        optionsTitle.setVisibility(View.GONE);
        root.addView(optionsTitle);

        optionsList = new LinearLayout(activity);
        optionsList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams olLp = Ui.matchWrap(activity, 8, 0);
        optionsList.setLayoutParams(olLp);
        root.addView(optionsList);

        TextView worksLabel = Ui.text(activity, "Works with", 13, Ui.TEXT_MID, true);
        LinearLayout.LayoutParams wlLp = Ui.matchWrap(activity, 18, 0);
        worksLabel.setLayoutParams(wlLp);
        root.addView(worksLabel);

        LinearLayout worksRow = new LinearLayout(activity);
        worksRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams wrLp = Ui.matchWrap(activity, 8, 0);
        worksRow.setLayoutParams(wrLp);
        for (String s : new String[]{"Direct link", "YouTube", "Facebook", "Instagram"}) {
            TextView chip = Ui.chip(activity, s, Ui.CARD_2, Ui.TEXT);
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.rightMargin = Ui.dp(activity, 8);
            chip.setLayoutParams(chipLp);
            worksRow.addView(chip);
        }
        root.addView(worksRow);

        TextView qLabel = Ui.text(activity, "Which quality should be downloaded?", 15, Ui.TEXT, true);
        LinearLayout.LayoutParams qlLp = Ui.matchWrap(activity, 22, 0);
        qLabel.setLayoutParams(qlLp);
        root.addView(qLabel);

        HorizontalScrollView qScroll = new HorizontalScrollView(activity);
        LinearLayout qRow = new LinearLayout(activity);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String[] q : QUALITIES) {
            TextView chip = Ui.text(activity, q[1], 13.5f, Ui.TEXT, true);
            chip.setTag(q[0]);
            int ph = Ui.dp(activity, 14);
            int pv = Ui.dp(activity, 9);
            chip.setPadding(ph, pv, ph, pv);
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.rightMargin = Ui.dp(activity, 8);
            chip.setLayoutParams(chipLp);
            chip.setClickable(true);
            chip.setOnClickListener(v -> setQuality((String) chip.getTag()));
            qRow.addView(chip);
            qualityChips.add(chip);
        }
        qScroll.addView(qRow);
        LinearLayout.LayoutParams qsLp = Ui.matchWrap(activity, 10, 0);
        qScroll.setLayoutParams(qsLp);
        root.addView(qScroll);

        TextView qaLabel = Ui.text(activity, "Quick access", 13, Ui.TEXT_MID, true);
        LinearLayout.LayoutParams qaLp = Ui.matchWrap(activity, 22, 0);
        qaLabel.setLayoutParams(qaLp);
        root.addView(qaLabel);

        LinearLayout quickRow = new LinearLayout(activity);
        quickRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams qrLp = Ui.matchWrap(activity, 8, 92);
        quickRow.setLayoutParams(qrLp);

        LinearLayout videoCard = quickCard(activity, "▶ Video", true);
        videoCount = (TextView) videoCard.getTag();
        LinearLayout.LayoutParams vcLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        vcLp.rightMargin = Ui.dp(activity, 6);
        videoCard.setLayoutParams(vcLp);
        videoCard.setOnClickListener(v -> {
            setQuality("720");
            urlInput.requestFocus();
            UiToast.show(act, "Video mode — paste a link and tap Download");
        });
        quickRow.addView(videoCard);

        LinearLayout audioCard = quickCard(activity, "🎵 Audio", false);
        audioCount = (TextView) audioCard.getTag();
        LinearLayout.LayoutParams acLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
        acLp.leftMargin = Ui.dp(activity, 6);
        audioCard.setLayoutParams(acLp);
        audioCard.setOnClickListener(v -> {
            setQuality("mp3");
            urlInput.requestFocus();
            UiToast.show(act, "Audio MP3 mode on");
        });
        quickRow.addView(audioCard);
        root.addView(quickRow);

        LinearLayout recentHeader = new LinearLayout(activity);
        recentHeader.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rhLp = Ui.matchWrap(activity, 22, 0);
        recentHeader.setLayoutParams(rhLp);
        TextView recentTitle = Ui.text(activity, "Recent downloads", 16, Ui.TEXT, true);
        LinearLayout.LayoutParams rtLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        recentTitle.setLayoutParams(rtLp);
        recentHeader.addView(recentTitle);
        TextView seeAll = Ui.text(activity, "See all", 13, Ui.CYAN, true);
        seeAll.setOnClickListener(v -> act.switchTab(2));
        recentHeader.addView(seeAll);
        root.addView(recentHeader);

        recentList = new LinearLayout(activity);
        recentList.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rlLp = Ui.matchWrap(activity, 8, 0);
        recentList.setLayoutParams(rlLp);
        root.addView(recentList);

        scroll = new ScrollView(activity);
        scroll.setBackgroundColor(Ui.BG);
        scroll.addView(root);

        selectedQuality = act.prefs.getString("quality", "720");
        styleQualityChips();
    }

    private LinearLayout quickCard(android.content.Context ctx, String title, boolean isVideo) {
        LinearLayout card = new LinearLayout(ctx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(Ui.ripple(Ui.rounded(ctx, Ui.CARD, 16), Ui.CYAN));
        Ui.shadow(ctx, card);
        int p = Ui.dp(ctx, 14);
        card.setPadding(p, p, p, p);
        card.setClickable(true);
        TextView t = Ui.text(ctx, title, 17, Ui.TEXT, true);
        card.addView(t);
        TextView count = Ui.text(ctx, "— saved", 13, Ui.TEXT_MID, false);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.topMargin = Ui.dp(ctx, 6);
        count.setLayoutParams(cLp);
        card.addView(count);
        card.setTag(count);
        return card;
    }

    public View root() {
        return scroll;
    }

    public String getUrlText() {
        return urlInput.getText() == null ? "" : urlInput.getText().toString().trim();
    }

    public void setUrlText(String t) {
        if (t == null) return;
        urlInput.setText(t);
        urlInput.setSelection(urlInput.getText().length());
    }

    public String getSelectedQuality() {
        return selectedQuality;
    }

    public void setQuality(String q) {
        selectedQuality = q;
        act.prefs.edit().putString("quality", q).apply();
        styleQualityChips();
        renderParsedOptions();
    }

    private void styleQualityChips() {
        for (TextView chip : qualityChips) {
            boolean sel = selectedQuality.equals(chip.getTag());
            chip.setBackground(sel
                    ? Ui.ripple(Ui.brandGradient(act, 50), android.graphics.Color.WHITE)
                    : Ui.ripple(Ui.roundedStroke(act, Ui.CARD, Ui.STROKE, 50), Ui.CYAN));
            chip.setTextColor(sel ? Color.parseColor("#081120") : Ui.TEXT_MID);
        }
    }

    public void setStatus(final String msg) {
        act.runOnUiThread(() -> statusText.setText(msg == null ? "" : msg));
    }

    /** Download button: parse first if needed, otherwise start instantly from the probe cache. */
    public void onDownloadPressed() {
        final String url = MainActivity.extractUrl(getUrlText());
        if (url == null || url.isEmpty()) {
            UiToast.show(act, "Please paste a video link first");
            return;
        }
        if (!url.equals(lastParsedUrl) || parsedOptions.isEmpty()) {
            parseUrl(url);
            return;
        }
        act.startDownloadFlow(url, selectedQuality, cacheKey, parsedTitle, parsedThumb);
    }

    private void parseUrl(final String rawUrl) {
        final String url = MainActivity.extractUrl(rawUrl);
        if (url == null || url.isEmpty()) return;
        setStatus("Getting video info…");
        new Thread(() -> {
            Backend.Result probe;
            if (Backend.ensureServer()) {
                probe = Backend.probe(url);
            } else {
                probe = new Backend.Result();
                probe.ok = false;
                probe.error = "Server is off. Allow UB Downloader in KernelSU, "
                        + "or try again in 1 minute (the watchdog will start it).";
            }
            final Backend.Result result = probe;
            act.runOnUiThread(() -> applyProbe(url, result));
        }).start();
    }

    private void applyProbe(String url, Backend.Result probe) {
        if (!probe.ok || probe.json == null) {
            setStatus("Failed: " + firstLineText(probe.error));
            return;
        }
        JSONObject j = probe.json;
        lastParsedUrl = url;
        cacheKey = j.optString("cache_key", "");
        parsedTitle = j.optString("title", "Video");
        parsedThumb = j.optString("thumbnail", "");
        parsedOptions.clear();
        parsedOptions.add(makeOption("best", "Best Video", j.optLong("best_filesize", 0)));
        JSONArray arr = j.optJSONArray("size_options");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                parsedOptions.add(makeOption(o.optString("quality", ""),
                        o.optString("label", o.optString("quality", "")),
                        o.optLong("total_filesize", 0)));
            }
        }
        parsedOptions.add(makeOption("mp3", "Audio MP3", j.optLong("audio_filesize", 0)));

        String pref = act.prefs.getString("quality", "720");
        boolean picked = false;
        for (Option o : parsedOptions) {
            if (o.quality.equals(pref)) {
                selectedQuality = pref;
                picked = true;
                break;
            }
        }
        if (!picked) {
            for (Option o : parsedOptions) {
                if ("720".equals(o.quality)) {
                    selectedQuality = "720";
                    picked = true;
                    break;
                }
            }
            if (!picked && !parsedOptions.isEmpty()) selectedQuality = parsedOptions.get(0).quality;
        }
        styleQualityChips();
        renderParsedOptions();
        String uploader = j.optString("uploader", "");
        setStatus(parsedTitle + (uploader.isEmpty() ? "" : "  •  " + uploader)
                + "\nTap a quality's download button, or tap Download below.");
    }

    private Option makeOption(String q, String label, long size) {
        Option o = new Option();
        o.quality = q;
        o.label = label;
        o.totalSize = size;
        return o;
    }

    private void renderParsedOptions() {
        if (optionsList == null) return;
        optionsList.removeAllViews();
        optionsTitle.setVisibility(parsedOptions.isEmpty() ? View.GONE : View.VISIBLE);
        for (final Option o : parsedOptions) {
            final boolean sel = o.quality.equals(selectedQuality);
            LinearLayout row = new LinearLayout(act);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(sel
                    ? Ui.ripple(Ui.brandGradient(act, 14), Color.WHITE)
                    : Ui.ripple(Ui.roundedStroke(act, Ui.CARD, Ui.STROKE, 14), Ui.CYAN));
            int ph = Ui.dp(act, 14);
            row.setPadding(ph, Ui.dp(act, 11), ph, Ui.dp(act, 11));
            LinearLayout.LayoutParams rowLp = Ui.matchWrap(act, 0, 0);
            rowLp.bottomMargin = Ui.dp(act, 8);
            row.setLayoutParams(rowLp);
            row.setClickable(true);

            int fg = sel ? Color.parseColor("#081120") : Ui.TEXT;
            int fgMid = sel ? Color.parseColor("#26324D") : Ui.TEXT_MID;
            row.addView(Ui.text(act, sel ? "◉" : "○", 17, fg, true));

            LinearLayout texts = new LinearLayout(act);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.leftMargin = Ui.dp(act, 10);
            texts.addView(Ui.text(act, o.label, 15.5f, fg, true));
            texts.addView(Ui.text(act,
                    o.totalSize > 0 ? "≈ " + MainActivity.formatSize(o.totalSize) : "Size unknown",
                    12.5f, fgMid, false));
            row.addView(texts);

            TextView dl = Ui.text(act, "⬇", 20, sel ? Color.parseColor("#081120") : Ui.CYAN, true);
            int dlp = Ui.dp(act, 8);
            dl.setPadding(dlp, dlp, dlp, dlp);
            dl.setOnClickListener(v -> {
                selectedQuality = o.quality;
                act.prefs.edit().putString("quality", o.quality).apply();
                styleQualityChips();
                act.startDownloadFlow(lastParsedUrl, o.quality, cacheKey, parsedTitle, parsedThumb);
            });
            row.addView(dl);

            row.setOnClickListener(v -> {
                selectedQuality = o.quality;
                act.prefs.edit().putString("quality", o.quality).apply();
                styleQualityChips();
                renderParsedOptions();
            });
            optionsList.addView(row);
        }
    }

    private static String firstLineText(String s) {
        if (s == null) return "could not get video info";
        int i = s.indexOf('\n');
        return i >= 0 ? s.substring(0, i) : s;
    }

    public void refresh() {
        // recent list from DB (UI thread, small query)
        try {
            List<DbHelper.DownloadItem> items = act.db.getDownloads();
            recentList.removeAllViews();
            int shown = 0;
            for (DbHelper.DownloadItem d : items) {
                if (shown >= 3) break;
                if (d.filename == null || d.filename.isEmpty()) continue;
                LinearLayout row = new LinearLayout(act);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(Ui.ripple(Ui.rounded(act, Ui.CARD, 14), Ui.CYAN));
                int p = Ui.dp(act, 12);
                row.setPadding(p, Ui.dp(act, 10), p, Ui.dp(act, 10));
                LinearLayout.LayoutParams rowLp = Ui.matchWrap(act, 0, 0);
                rowLp.bottomMargin = Ui.dp(act, 8);
                row.setLayoutParams(rowLp);

                TextView icon = Ui.text(act,
                        d.filename.toLowerCase().endsWith(".mp3") ? "🎵" : "▶", 20, Ui.CYAN, true);
                row.addView(icon);

                LinearLayout texts = new LinearLayout(act);
                texts.setOrientation(LinearLayout.VERTICAL);
                LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                tLp.leftMargin = Ui.dp(act, 12);
                texts.setLayoutParams(tLp);
                String title = (d.title != null && !d.title.isEmpty()) ? d.title : d.filename;
                TextView nameView = Ui.text(act, title, 14.5f, Ui.TEXT, true);
                nameView.setMaxLines(2);
                nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
                texts.addView(nameView);
                String meta = MainActivity.sourceFromUrl(d.url) + " • "
                        + (d.formatLabel == null || d.formatLabel.isEmpty() ? d.status : d.formatLabel)
                        + (d.sizeBytes > 0 ? " • " + MainActivity.formatSize(d.sizeBytes) : "");
                texts.addView(Ui.text(act, meta, 12.5f, Ui.TEXT_MID, false));
                row.addView(texts);
                final String fname = d.filename;
                row.setOnClickListener(v -> act.openBackendFile(fname));
                recentList.addView(row);
                shown++;
            }
            if (shown == 0) {
                TextView empty = Ui.text(act, "No downloads yet — try your first link.",
                        13.5f, Ui.TEXT_MID, false);
                recentList.addView(empty);
            }
        } catch (Exception ignored) {
        }

        // quick counts from backend files (background)
        new Thread(() -> {
            List<Backend.FileItem> files = Backend.listFiles();
            int videos = 0;
            int audios = 0;
            for (Backend.FileItem f : files) {
                String n = f.name.toLowerCase();
                if (n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".wav")) audios++;
                else videos++;
            }
            final int v = videos;
            final int a = audios;
            act.runOnUiThread(() -> {
                if (videoCount != null) videoCount.setText(v + " saved");
                if (audioCount != null) audioCount.setText(a + " saved");
            });
        }).start();
    }
}
