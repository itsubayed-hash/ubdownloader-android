package com.ub.downloader;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.File;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** History tab: backend download folder files + legacy folder imports. */
public class HistoryTab {
    private final MainActivity act;
    private final LinearLayout root;
    private final TextView countText;
    private final ListView listView;
    private final Adapter adapter = new Adapter();

    private static class Entry {
        String filename = "";
        long size = 0;
        long modified = 0;
        boolean backend = false;
        long legacyId = -1;
    }

    private List<Entry> entries = new ArrayList<>();

    public HistoryTab(final MainActivity activity) {
        this.act = activity;
        root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(activity, 16);
        root.setPadding(pad, Ui.dp(activity, 12), pad, Ui.dp(activity, 8));

        TextView title = Ui.text(activity, "History", 22, Ui.TEXT, true);
        root.addView(title);

        countText = Ui.text(activity, "Loading…", 13.5f, Ui.TEXT_MID, false);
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
        listView.setOnItemClickListener((parent, view, position, id) -> showOptions(entries.get(position)));
    }

    public View root() {
        return root;
    }

    public void refresh() {
        new Thread(() -> {
            List<Entry> merged = new ArrayList<>();
            Set<String> seen = new HashSet<>();
            try {
                for (Backend.FileItem f : Backend.listFiles()) {
                    Entry e = new Entry();
                    e.filename = f.name;
                    e.size = f.size;
                    e.modified = f.modified;
                    e.backend = true;
                    merged.add(e);
                    seen.add(f.name);
                }
            } catch (Exception ignored) {
            }
            try {
                for (DbHelper.HistoryItem h : act.db.getHistory()) {
                    if (seen.contains(h.filename)) continue;
                    Entry e = new Entry();
                    e.filename = h.filename;
                    e.size = h.sizeBytes;
                    e.modified = h.downloadedAt;
                    e.backend = false;
                    e.legacyId = h.id;
                    merged.add(e);
                    seen.add(h.filename);
                }
            } catch (Exception ignored) {
            }
            Collections.sort(merged, new Comparator<Entry>() {
                @Override public int compare(Entry a, Entry b) {
                    return Long.compare(b.modified, a.modified);
                }
            });
            final List<Entry> result = merged;
            act.runOnUiThread(() -> {
                entries = result;
                adapter.notifyDataSetChanged();
                countText.setText(result.size() + " files • Download/UBDownloader (+ old folder)");
            });
        }).start();
    }

    private void showOptions(final Entry e) {
        String[] items = e.backend
                ? new String[]{"▶ Play / Open", "⬇ Save in Browser", "🗑 Delete"}
                : new String[]{"🗑 Delete (record only)"};
        new AlertDialog.Builder(act)
                .setTitle(e.filename)
                .setItems(items, (dialog, which) -> {
                    if (!e.backend) {
                        if (e.legacyId > 0) {
                            try { act.db.deleteHistory(e.legacyId); } catch (Exception ignored) { }
                        }
                        File f = new File("/sdcard/Download/UB Downloader/" + e.filename);
                        boolean deleted = false;
                        try { deleted = f.exists() && f.delete(); } catch (Exception ignored) { }
                        UiToast.show(act, deleted ? "File deleted" : "Removed from history");
                        refresh();
                        return;
                    }
                    if (which == 0 || which == 1) {
                        try {
                            String url = Backend.BASE + "/files/"
                                    + URLEncoder.encode(e.filename, "UTF-8");
                            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                            act.startActivity(i);
                        } catch (Exception ex) {
                            UiToast.show(act, "Could not open: " + ex.getMessage());
                        }
                    } else if (which == 2) {
                        new Thread(() -> {
                            Backend.Result r = Backend.deleteFile(e.filename);
                            act.runOnUiThread(() -> {
                                UiToast.show(act, r.ok ? "Deleted" : "Delete failed: " + r.error);
                                refresh();
                            });
                        }).start();
                    }
                })
                .show();
    }

    private class Adapter extends BaseAdapter {
        @Override public int getCount() { return entries.size(); }
        @Override public Object getItem(int p) { return entries.get(p); }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Entry e = entries.get(position);
            LinearLayout card = new LinearLayout(act);
            card.setOrientation(LinearLayout.HORIZONTAL);
            card.setGravity(Gravity.CENTER_VERTICAL);
            card.setBackground(Ui.ripple(Ui.rounded(act, Ui.CARD, 16), Ui.CYAN));
            Ui.shadow(act, card);
            int p = Ui.dp(act, 12);
            card.setPadding(p, Ui.dp(act, 11), p, Ui.dp(act, 11));
            card.setClickable(true);

            String low = e.filename.toLowerCase();
            boolean audio = low.endsWith(".mp3") || low.endsWith(".m4a");
            TextView icon = Ui.text(act, audio ? "🎵" : "▶", 21, Ui.CYAN, true);
            card.addView(icon);

            LinearLayout texts = new LinearLayout(act);
            texts.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tLp.leftMargin = Ui.dp(act, 12);
            texts.setLayoutParams(tLp);
            TextView nameView = Ui.text(act, e.filename, 14.5f, Ui.TEXT, true);
            nameView.setMaxLines(2);
            nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            texts.addView(nameView);
            String meta = MainActivity.formatSize(e.size)
                    + (e.modified > 0 ? " • " + MainActivity.formatDate(e.modified) : "")
                    + (e.backend ? " • " + (audio ? "Audio" : "Video") : " • Old download");
            texts.addView(Ui.text(act, meta, 12.5f, Ui.TEXT_MID, false));
            card.addView(texts);
            return card;
        }
    }
}
