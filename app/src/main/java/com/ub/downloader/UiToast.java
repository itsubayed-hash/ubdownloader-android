package com.ub.downloader;

import android.widget.Toast;

class UiToast {
    static void show(android.content.Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show();
    }

    static void showLong(android.content.Context ctx, String msg) {
        Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show();
    }
}
