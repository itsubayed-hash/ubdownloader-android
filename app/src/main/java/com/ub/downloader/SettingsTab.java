package com.ub.downloader;

import android.graphics.Color;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Settings tab: backend status, yt-dlp update, default quality, cookies. */
public class SettingsTab {
    private final MainActivity act;
    private final ScrollView scroll;
    private final TextView serverStatus;
    private final TextView updateStatus;
    private final TextView cookiesStatus;
    private final EditText cookiesInput;
    private final List<TextView> qualityChips = new ArrayList<>();
    private Button updateBtn;

    private static final String[][] QUALITIES = {
            {"best", "Best"}, {"1080", "1080p"}, {"720", "720p"}, {"480", "480p"},
            {"360", "360p"}, {"mp3", "MP3"},
    };

    public SettingsTab(final MainActivity activity) {
        this.act = activity;
        LinearLayout root = new LinearLayout(activity);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        int pad = Ui.dp(activity, 16);
        root.setPadding(pad, pad, pad, Ui.dp(activity, 24));

        TextView title = Ui.text(activity, "Settings", 22, Ui.TEXT, true);
        root.addView(title);

        root.addView(section(activity, "Backend Server"));
        LinearLayout serverCard = card(activity);
        serverStatus = Ui.text(activity, "Checking…", 14, Ui.TEXT, false);
        serverCard.addView(serverStatus);
        Button refreshBtn = Ui.ghostButton(activity, "↻ Refresh");
        refreshBtn.setTextSize(13);
        LinearLayout.LayoutParams rbLp = Ui.matchWrap(activity, 10, 44);
        refreshBtn.setLayoutParams(rbLp);
        refreshBtn.setOnClickListener(v -> refresh());
        serverCard.addView(refreshBtn);
        root.addView(serverCard);

        root.addView(section(activity, "yt-dlp Update"));
        LinearLayout updateCard = card(activity);
        TextView updateInfo = Ui.text(activity,
                "If the download engine (yt-dlp) is outdated, YouTube/Facebook downloads fail. "
                        + "Tap Update to install the latest version with pip and restart the server. "
                        + "The first time, you may need to allow UB Downloader in KernelSU.",
                13.5f, Ui.TEXT_MID, false);
        updateCard.addView(updateInfo);
        updateBtn = Ui.button(activity, "⬆ Update yt-dlp",
                Ui.brandGradient(activity, 12), Color.parseColor("#081120"));
        LinearLayout.LayoutParams ubLp = Ui.matchWrap(activity, 12, 50);
        updateBtn.setLayoutParams(ubLp);
        updateBtn.setOnClickListener(v -> runUpdate());
        updateCard.addView(updateBtn);
        updateStatus = Ui.text(activity, "", 13, Ui.CYAN, false);
        LinearLayout.LayoutParams usLp = Ui.matchWrap(activity, 8, 0);
        updateStatus.setLayoutParams(usLp);
        updateCard.addView(updateStatus);
        root.addView(updateCard);

        root.addView(section(activity, "Default Quality"));
        LinearLayout qCard = card(activity);
        LinearLayout qRow = new LinearLayout(activity);
        qRow.setOrientation(LinearLayout.HORIZONTAL);
        for (String[] q : QUALITIES) {
            TextView chip = Ui.text(activity, q[1], 12.5f, Ui.TEXT, true);
            chip.setTag(q[0]);
            int ph = Ui.dp(activity, 11);
            int pv = Ui.dp(activity, 8);
            chip.setPadding(ph, pv, ph, pv);
            LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipLp.rightMargin = Ui.dp(activity, 6);
            chip.setLayoutParams(chipLp);
            chip.setClickable(true);
            final String val = q[0];
            chip.setOnClickListener(v -> {
                act.prefs.edit().putString("quality", val).apply();
                if (act.homeTab != null) act.homeTab.setQuality(val);
                styleQualityChips();
                UiToast.show(act, "Default quality: " + val);
            });
            qRow.addView(chip);
            qualityChips.add(chip);
        }
        qCard.addView(qRow);
        root.addView(qCard);

        root.addView(section(activity, "Cookies (Facebook / Instagram)"));
        LinearLayout cookiesCard = card(activity);
        cookiesStatus = Ui.text(activity, "—", 13.5f, Ui.TEXT_MID, false);
        cookiesCard.addView(cookiesStatus);
        cookiesInput = new EditText(activity);
        cookiesInput.setHint("Paste the full cookies.txt content (if needed) — it will never be shown again");
        cookiesInput.setHintTextColor(Color.parseColor("#5E7295"));
        cookiesInput.setTextColor(Ui.TEXT);
        cookiesInput.setTextSize(12);
        cookiesInput.setMinLines(3);
        cookiesInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        cookiesInput.setBackground(Ui.roundedStroke(activity,
                Color.parseColor("#0A1322"), Ui.STROKE, 12));
        int ip = Ui.dp(activity, 12);
        cookiesInput.setPadding(ip, Ui.dp(activity, 10), ip, Ui.dp(activity, 10));
        LinearLayout.LayoutParams ciLp = Ui.matchWrap(activity, 10, 0);
        cookiesInput.setLayoutParams(ciLp);
        cookiesCard.addView(cookiesInput);
        Button saveCookiesBtn = Ui.ghostButton(activity, "Save Cookies");
        saveCookiesBtn.setTextSize(14);
        LinearLayout.LayoutParams scLp = Ui.matchWrap(activity, 10, 46);
        saveCookiesBtn.setLayoutParams(scLp);
        saveCookiesBtn.setOnClickListener(v -> {
            String text = cookiesInput.getText() == null ? ""
                    : cookiesInput.getText().toString().trim();
            if (text.length() < 20 || !text.contains("\t")) {
                UiToast.show(act, "That does not look like valid cookies.txt content");
                return;
            }
            new Thread(() -> {
                Backend.Result r = Backend.saveCookies(text);
                act.runOnUiThread(() -> {
                    UiToast.show(act, r.ok ? "Cookies saved" : "Save failed: " + r.error);
                    if (r.ok) cookiesInput.setText("");
                    refreshCookiesStatus();
                });
            }).start();
        });
        cookiesCard.addView(saveCookiesBtn);
        root.addView(cookiesCard);

        root.addView(section(activity, "Download Folder"));
        LinearLayout folderCard = card(activity);
        TextView folderInfo = Ui.text(activity,
                "New downloads: /sdcard/Download/UBDownloader/\n"
                        + "Old app files: /sdcard/Download/UB Downloader/\n"
                        + "(Both folders are in the phone's Download folder)",
                13.5f, Ui.TEXT_MID, false);
        folderCard.addView(folderInfo);
        root.addView(folderCard);

        root.addView(section(activity, "Old Records"));
        LinearLayout clearCard = card(activity);
        Button clearBtn = Ui.ghostButton(activity, "🗑 Clear finished download list");
        clearBtn.setTextSize(14);
        clearBtn.setTextColor(Ui.RED);
        LinearLayout.LayoutParams clLp = Ui.matchWrap(activity, 0, 48);
        clearBtn.setLayoutParams(clLp);
        clearBtn.setOnClickListener(v -> {
            try {
                act.db.clearFinished();
            } catch (Exception ignored) {
            }
            act.refreshTabs();
            UiToast.show(act, "Finished records cleared (files were not deleted)");
        });
        clearCard.addView(clearBtn);
        root.addView(clearCard);

        scroll = new ScrollView(activity);
        scroll.setBackgroundColor(Ui.BG);
        scroll.addView(root);
        styleQualityChips();
    }

    public View root() {
        return scroll;
    }

    private TextView section(android.content.Context ctx, String s) {
        TextView t = Ui.sectionTitle(ctx, s);
        LinearLayout.LayoutParams lp = Ui.matchWrap(ctx, 20, 0);
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout card(android.content.Context ctx) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(Ui.rounded(ctx, Ui.CARD, 16));
        Ui.shadow(ctx, c);
        int p = Ui.dp(ctx, 14);
        c.setPadding(p, p, p, p);
        LinearLayout.LayoutParams lp = Ui.matchWrap(ctx, 8, 0);
        c.setLayoutParams(lp);
        return c;
    }

    private void styleQualityChips() {
        String sel = act.prefs.getString("quality", "720");
        for (TextView chip : qualityChips) {
            boolean on = sel.equals(chip.getTag());
            chip.setBackground(on
                    ? Ui.ripple(Ui.brandGradient(act, 50), Color.WHITE)
                    : Ui.ripple(Ui.roundedStroke(act, Ui.CARD_2, Ui.STROKE, 50), Ui.CYAN));
            chip.setTextColor(on ? Color.parseColor("#081120") : Ui.TEXT_MID);
        }
    }

    public void refresh() {
        styleQualityChips();
        new Thread(() -> {
            Backend.Result h = Backend.health();
            String msg;
            if (h.ok && h.json != null) {
                msg = "● Server ON (127.0.0.1:8898)\n"
                        + "yt-dlp: " + h.json.optString("ytdlp", "?") + "\n"
                        + "ffmpeg: " + (h.json.optBoolean("ffmpeg", false) ? "yes" : "no") + "\n"
                        + "Folder: " + h.json.optString("outdir", "-");
            } else {
                msg = "● Server OFF\n" + h.error
                        + "\nThe watchdog will retry in 1 minute, or reopen UB Downloader.";
            }
            final String m = msg;
            act.runOnUiThread(() -> serverStatus.setText(m));
        }).start();
        refreshCookiesStatus();
    }

    private void refreshCookiesStatus() {
        new Thread(() -> {
            Backend.Result r = Backend.cookiesStatus();
            String msg = r.ok && r.json != null
                    ? (r.json.optBoolean("has_cookies", false)
                            ? "Cookies are set (for Facebook/Instagram login)"
                            : "No cookies set — public videos do not need them")
                    : "Could not get cookies status (server off?)";
            act.runOnUiThread(() -> cookiesStatus.setText(msg));
        }).start();
    }

    private void runUpdate() {
        updateBtn.setEnabled(false);
        updateStatus.setText("Updating… this may take a few minutes. Do not close the app.");
        new Thread(() -> {
            String result = Backend.updateYtDlp();
            act.runOnUiThread(() -> {
                updateStatus.setText(result);
                updateBtn.setEnabled(true);
                refresh();
            });
        }).start();
    }
}
