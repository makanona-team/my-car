package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.view.View;

/** My Car · معادل صوت شكلي (أعمدة LED تتحرك عند تشغيل الموسيقى). لا يقرأ الصوت الحقيقي (لا صلاحية ميكروفون). */
public class EqView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int n = 28, seg = 9;
    private final float[] lv = new float[n], tg = new float[n];
    private final java.util.Random rnd = new java.util.Random();
    private boolean running;
    private final AudioManager am;

    public EqView(Context c) {
        super(c);
        am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        for (int i = 0; i < n; i++) lv[i] = tg[i] = 0.15f + 0.15f * rnd.nextFloat();
    }

    void setRunning(boolean r) { running = r; if (r) invalidate(); }

    @Override protected void onDraw(Canvas c) {
        boolean playing = false;
        try { playing = getContext() instanceof Main ? ((Main) getContext()).mediaPlayingPublic() : am != null && am.isMusicActive(); } catch (Throwable ignored) { }
        float w = getWidth(), h = getHeight();
        float gap = w * 0.25f / n, bw = (w - gap * (n - 1)) / n, sh = h / seg;
        for (int i = 0; i < n; i++) {
            if (playing && rnd.nextInt(3) == 0) tg[i] = 0.2f + 0.8f * rnd.nextFloat() * (1f - Math.abs(i - n / 2f) / n * 0.6f);
            if (!playing) tg[i] = 0.12f;
            lv[i] += (tg[i] - lv[i]) * 0.35f;
            int on = Math.max(1, Math.round(lv[i] * seg));
            float x = i * (bw + gap);
            for (int s = 0; s < seg; s++) {
                boolean lit = s < on;
                boolean peak = s == on - 1 && playing;
                p.setColor(peak ? 0xFF7FE3FF : lit ? 0xCC2E9BD6 : 0x2E8AA9D6);
                float y = h - (s + 1) * sh;
                c.drawRect(x, y + sh * 0.18f, x + bw, y + sh, p);
            }
        }
        if (running) postInvalidateDelayed(playing ? 90 : 800);
    }
}
