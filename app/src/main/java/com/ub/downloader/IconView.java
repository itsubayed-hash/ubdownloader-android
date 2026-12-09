package com.ub.downloader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Hand-drawn minimal line icons for the bottom navigation. */
public class IconView extends View {
    public static final int HOME = 0;
    public static final int DOWNLOAD = 1;
    public static final int HISTORY = 2;
    public static final int SETTINGS = 3;

    private final int type;
    private int iconColor = Color.WHITE;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconView(Context context, int type) {
        super(context);
        this.type = type;
    }

    public void setIconColor(int color) {
        iconColor = color;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desired = Ui.dp(getContext(), 24);
        setMeasuredDimension(resolveSize(desired, widthMeasureSpec),
                resolveSize(desired, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float u = Math.min(w, h);
        float cx = w / 2f;
        float cy = h / 2f;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setColor(iconColor);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(u * 0.1f);

        switch (type) {
            case HOME: {
                Path p = new Path();
                p.moveTo(cx - u * 0.34f, cy + u * 0.02f);
                p.lineTo(cx, cy - u * 0.32f);
                p.lineTo(cx + u * 0.34f, cy + u * 0.02f);
                canvas.drawPath(p, paint);
                canvas.drawRect(cx - u * 0.24f, cy - u * 0.08f, cx + u * 0.24f, cy + u * 0.32f, paint);
                break;
            }
            case DOWNLOAD: {
                canvas.drawLine(cx, cy - u * 0.36f, cx, cy + u * 0.16f, paint);
                Path head = new Path();
                head.moveTo(cx - u * 0.18f, cy + u * 0.02f);
                head.lineTo(cx, cy + u * 0.22f);
                head.lineTo(cx + u * 0.18f, cy + u * 0.02f);
                canvas.drawPath(head, paint);
                canvas.drawLine(cx - u * 0.32f, cy + u * 0.36f, cx + u * 0.32f, cy + u * 0.36f, paint);
                break;
            }
            case HISTORY: {
                canvas.drawCircle(cx, cy, u * 0.36f, paint);
                canvas.drawLine(cx, cy, cx, cy - u * 0.2f, paint);
                canvas.drawLine(cx, cy, cx + u * 0.14f, cy + u * 0.08f, paint);
                break;
            }
            case SETTINGS: {
                canvas.drawCircle(cx, cy, u * 0.14f, paint);
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(i * 60 - 90);
                    float x1 = (float) (cx + Math.cos(a) * u * 0.24);
                    float y1 = (float) (cy + Math.sin(a) * u * 0.24);
                    float x2 = (float) (cx + Math.cos(a) * u * 0.4);
                    float y2 = (float) (cy + Math.sin(a) * u * 0.4);
                    canvas.drawLine(x1, y1, x2, y2, paint);
                }
                break;
            }
            default:
                break;
        }
    }
}
