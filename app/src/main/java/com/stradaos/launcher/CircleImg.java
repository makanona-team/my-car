package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** My Car · صورة داخل دائرة مع حلقة (للثيم الدائري وثيم الشعار). fit=true: الصورة كاملة داخل الدائرة. */
public class CircleImg extends View {
    private Bitmap b;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
    private boolean fit;

    public CircleImg(Context c, Bitmap b, int ringColor, float ringW, int bgColor, boolean fit) {
        super(c);
        this.b = b; this.fit = fit;
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(ringColor);
        ring.setStrokeWidth(ringW);
        bg.setColor(bgColor);
    }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight(), r = Math.min(w, h) / 2f - ring.getStrokeWidth() / 2f;
        float cx = w / 2f, cy = h / 2f;
        c.drawCircle(cx, cy, r, bg);
        if (b != null) {
            if (fit) {
                float s = Math.min(2 * r * 0.78f / b.getWidth(), 2 * r * 0.78f / b.getHeight());
                Matrix mx = new Matrix();
                mx.setScale(s, s);
                mx.postTranslate(cx - b.getWidth() * s / 2f, cy - b.getHeight() * s / 2f);
                c.drawBitmap(b, mx, p);
            } else {
                BitmapShader sh = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                float s = Math.max(2 * r / b.getWidth(), 2 * r / b.getHeight());
                Matrix mx = new Matrix();
                mx.setScale(s, s);
                mx.postTranslate(cx - b.getWidth() * s / 2f, cy - b.getHeight() * s / 2f);
                sh.setLocalMatrix(mx);
                p.setShader(sh);
                c.drawCircle(cx, cy, r, p);
                p.setShader(null);
            }
        }
        c.drawCircle(cx, cy, r, ring);
    }
}
