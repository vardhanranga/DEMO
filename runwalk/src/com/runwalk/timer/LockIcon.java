package com.runwalk.timer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** A plain padlock glyph, drawn in code so it matches the white UI (no emoji, no resources). */
final class LockIcon extends Drawable {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int size;

    LockIcon(int sizePx, int color) {
        size = sizePx;
        paint.setColor(color);
    }

    @Override public void draw(Canvas c) {
        Rect b = getBounds();
        float w = b.width(), h = b.height(), x = b.left, y = b.top;
        // Body.
        paint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(new RectF(x + w * 0.16f, y + h * 0.44f, x + w * 0.84f, y + h * 0.94f),
                w * 0.1f, w * 0.1f, paint);
        // Shackle: a half circle on two short legs.
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(w * 0.12f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        c.drawArc(new RectF(x + w * 0.3f, y + h * 0.1f, x + w * 0.7f, y + h * 0.5f), 180, 180, false, paint);
        c.drawLine(x + w * 0.3f, y + h * 0.3f, x + w * 0.3f, y + h * 0.46f, paint);
        c.drawLine(x + w * 0.7f, y + h * 0.3f, x + w * 0.7f, y + h * 0.46f, paint);
    }

    @Override public int getIntrinsicWidth() {
        return size;
    }

    @Override public int getIntrinsicHeight() {
        return size;
    }

    @Override public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    @Override public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
