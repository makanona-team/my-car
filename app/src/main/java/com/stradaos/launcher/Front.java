package com.stradaos.launcher;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.HashMap;

/**
 * My Car 1.4.4 · بوابة واحدة لكل «رجوع My Car للواجهة» التلقائي.
 * ما نقفز فوق كاميرا الرجوع للخلف أبداً:
 *  - إذا كاميرا صارت مشغولة من تطبيق تاني (كاميرا الرجوع) → ممنوع طول ما هي مشغولة و10 ثوانٍ بعدها.
 *  - إذا وصلت رسالة رجوع للخلف (REVERSE/BACKCAR) → نفس الشي.
 *  - كاميرا تبقى مشغولة أكثر من 3 دقائق (مسجّل DVR) نعتبرها عادية ونتجاهلها.
 * وكل رجوع أو منع ينكتب بسجل «رسائل الشاشة» مع السبب.
 */
final class Front {

    static volatile boolean mainResumed;
    private static final HashMap<String, Long> busySince = new HashMap<String, Long>();
    private static final java.util.HashSet<String> dvr = new java.util.HashSet<String>();
    private static volatile long camFreeAt, revOnAt, revOffAt;
    private static volatile boolean revOn;
    private static long regAt;
    private static boolean camReg;
    private static final long AFTER = 10000, DVR = 180000;

    /** كاميرات الشاشة: نعرف متى فتحها تطبيق تاني (بدون أي إذن). */
    static void init(Context c) {
        if (camReg || android.os.Build.VERSION.SDK_INT < 21) return;
        camReg = true;
        final Context app = c.getApplicationContext();
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager) app.getSystemService(Context.CAMERA_SERVICE);
            regAt = SystemClock.elapsedRealtime();
            cm.registerAvailabilityCallback(new android.hardware.camera2.CameraManager.AvailabilityCallback() {
                @Override public void onCameraUnavailable(String id) {
                    long now = SystemClock.elapsedRealtime();
                    if (now - regAt < 1500) { markDvr(app, id); return; }
                    synchronized (busySince) { busySince.put(id, now); }
                    CarSignals.note("📷 كاميرا " + id + " اشتغلت (رجوع للخلف؟)");
                }
                @Override public void onCameraAvailable(String id) {
                    Long s;
                    synchronized (busySince) { s = busySince.remove(id); }
                    if (s != null) { camFreeAt = SystemClock.elapsedRealtime(); CarSignals.note("📷 كاميرا " + id + " انطفت"); }
                }
            }, new Handler(Looper.getMainLooper()));
        } catch (Throwable e) { Guard.log("Front cam: " + e); }
    }

    /** كاميرا مشغولة دائماً (مسجّل): بالذاكرة فقط، تنعاد كل تشغيل. */
    private static void markDvr(Context c, String id) {
        synchronized (dvr) { if (dvr.add(id)) CarSignals.note("كاميرا " + id + " مشغولة دائماً (مسجّل؟) · ما منوقف عليها"); }
    }

    /** رسالة رجوع للخلف من الشاشة (إن وُجدت). */
    static void reverse(boolean on) {
        long now = SystemClock.elapsedRealtime();
        revOn = on;
        if (on) revOnAt = now; else revOffAt = now;
    }

    /** null = مسموح، وإلا سبب المنع. */
    static String blocked(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (revOn && now - revOnAt < 10 * 60000L) return "رجوع للخلف (R)";
        if (revOffAt > 0 && now - revOffAt < AFTER) return "بعد الرجوع للخلف بقليل";
        synchronized (busySince) {
            for (java.util.Map.Entry<String, Long> e : busySince.entrySet()) {
                synchronized (dvr) { if (dvr.contains(e.getKey())) continue; }
                if (now - e.getValue() > DVR) { markDvr(c, e.getKey()); continue; }   // مسجّل دائم، مو كاميرا رجوع
                return "الكاميرا شغالة";
            }
        }
        if (camFreeAt > 0 && now - camFreeAt < AFTER) return "الكاميرا انطفت للتو";
        return null;
    }

    /** نرجّع My Car للواجهة إذا مسموح. reason يظهر بالسجل. */
    static boolean go(Context c, String reason, String extraKey) {
        String b = blocked(c);
        if (b != null) { CarSignals.note("⛔ ما رجعنا للواجهة (" + reason + "): " + b); return false; }
        if (mainResumed) return false;
        try {
            Intent i = new Intent(c.getApplicationContext(), Main.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
            if (extraKey != null) i.putExtra(extraKey, true);
            c.getApplicationContext().startActivity(i);
            CarSignals.note("↩ رجعنا للواجهة: " + reason);
            return true;
        } catch (Throwable e) { Guard.log("Front: " + e); return false; }
    }
}
