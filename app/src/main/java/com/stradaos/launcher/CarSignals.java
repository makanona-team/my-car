package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Bundle;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedList;
import java.util.Locale;

/**
 * My Car · رسائل شاشة TW التي كشفها «كاشف لانشر المصنع»:
 *  - الليل/النهار (مع أضواء السيارة): com.tw.service يرسل notify_theme_change، وتطبيق ربط الموبايل يستقبل OUT_DARK_START/STOP.
 *  - تشغيل السيارة/استيقاظ الشاشة: com.unisound.intent.action.ACC_ON / DO_WAKEUP و com.android.action_acc_on.
 * نسمعها كلها، نسجّلها، ونتصرّف: صورة الأضواء، والعودة لـ My Car عند تشغيل السيارة.
 */
final class CarSignals {

    static final String[] LIGHT = {
        "com.zjinnova.zlink.action.OUT_DARK_START", "com.zjinnova.zlink.action.OUT_DARK_STOP",
        "notify_theme_change", "NOTIFY_THEME_CHANGE", "com.tw.notify_theme_change", "com.tw.theme.change",
        "REQ_NIGHT_MODE_CMD", "REQ_DAY_MODE_CMD", "com.tw.action.NIGHT_MODE", "com.tw.action.DAY_MODE",
        "android.intent.action.DAY_NIGHT_CHANGED",
    };
    static final String[] WAKE = {
        "com.unisound.intent.action.ACC_ON", "com.unisound.intent.action.DO_WAKEUP", "com.unisound.intent.action.DO_WAKEUP_DOFUN",
        "com.android.action_acc_on", "android.intent.action.ACC_ON", "YZS_ACC_ON",
    };
    /** رسائل محتملة للرجوع للخلف (أسماؤها تختلف بين الشاشات؛ نسجّل أي وحدة توصل). */
    static final String[] REVERSE = {
        "com.tw.action.REVERSE", "com.tw.reverse", "com.tw.backcar", "com.tw.action.BACKCAR",
        "android.intent.action.REVERSE", "android.intent.action.BACK_CAR", "com.android.action.REVERSE_ON", "com.android.action.REVERSE_OFF",
        "com.unisound.intent.action.REVERSE_START", "com.unisound.intent.action.REVERSE_STOP", "com.unisound.intent.action.BACKCAR_START", "com.unisound.intent.action.BACKCAR_STOP",
        "com.zjinnova.zlink.action.REVERSE_START", "com.zjinnova.zlink.action.REVERSE_STOP", "com.zjinnova.zlink.action.BACKCAR_START", "com.zjinnova.zlink.action.BACKCAR_STOP",
        "com.ts.reverse", "com.ts.backcar", "com.dofun.reverse", "com.dofun.action.REVERSE", "action.reverse.status", "REVERSE_STATUS", "BACKCAR_STATUS",
    };
    static final String[] SLEEP = {
        "com.unisound.intent.action.ACC_OFF", "com.unisound.intent.action.DO_SLEEP", "com.unisound.intent.action.DO_SHUTDOWN",
        "com.android.action_acc_off", "YZS_ACC_OFF",
    };

    /** آخر حالة ليل/نهار من الشاشة: null = لم تصل رسالة واضحة بعد. */
    static volatile Boolean dark;
    static final LinkedList<String> log = new LinkedList<String>();
    private static boolean registered;
    static Runnable onLight;   // يعيد بناء الواجهة فوراً

    static void register(Context c) {
        if (registered) return;
        registered = true;
        final Context app = c.getApplicationContext();
        SharedPreferences p = app.getSharedPreferences("launcher", 0);
        if (p.contains("sig_dark") && System.currentTimeMillis() - p.getLong("sig_dark_at", 0) < 12 * 3600000L) dark = p.getBoolean("sig_dark", false);
        IntentFilter f = new IntentFilter();
        for (String a : LIGHT) f.addAction(a);
        for (String a : WAKE) f.addAction(a);
        for (String a : SLEEP) f.addAction(a);
        for (String a : REVERSE) f.addAction(a);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        try { app.registerReceiver(new BroadcastReceiver() { public void onReceive(Context x, Intent i) { handle(x, i); } }, f); }
        catch (Throwable e) { Guard.log("CarSignals: " + e); }
    }

    static String describe(Intent i) {
        StringBuilder b = new StringBuilder(String.valueOf(i.getAction()));
        try {
            Bundle e = i.getExtras();
            if (e != null) for (String k : e.keySet()) b.append(' ').append(k).append('=').append(e.get(k));
        } catch (Throwable ignored) { }
        return b.toString();
    }

    /** سطر بسجل «رسائل الشاشة». */
    static void note(String d) {
        synchronized (log) {
            log.addFirst(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + d);
            while (log.size() > 80) log.removeLast();
        }
        android.util.Log.i("MyCarSig", d);
    }

    /** آخر مرة نامت الشاشة: رسالة نوم، أو انطفاء، أو توقف المعالج (فرق elapsed − uptime). */
    private static volatile boolean sleptSinceWake = true;
    private static long lastDeep = -1, lastWakeAt = 0;
    static void slept() { sleptSinceWake = true; }

    private static boolean reallySlept() {
        long deep = android.os.SystemClock.elapsedRealtime() - android.os.SystemClock.uptimeMillis();
        long now = android.os.SystemClock.elapsedRealtime();
        boolean s = sleptSinceWake || (lastDeep >= 0 && deep - lastDeep > 20000) || now - lastWakeAt > 20 * 60000L;
        lastDeep = deep;
        if (s) lastWakeAt = now;
        return s;
    }

    static Boolean reverseOf(String a, String d) {
        String u = (a + " " + d).toUpperCase(Locale.US);
        if (!(u.contains("REVERSE") || u.contains("BACKCAR") || u.contains("BACK_CAR"))) return null;
        if (u.contains("STOP") || u.contains("_OFF") || u.contains("=FALSE") || u.contains("=0") || u.contains("EXIT") || u.contains("END")) return false;
        return true;
    }

    static void handle(Context c, Intent i) {
        String a = i.getAction();
        if (a == null) return;
        String d = describe(i);
        if (Intent.ACTION_SCREEN_OFF.equals(a)) { slept(); return; }
        synchronized (log) {
            log.addFirst(new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date()) + "  " + d);
            while (log.size() > 80) log.removeLast();
        }
        for (String r : REVERSE) if (r.equals(a)) { Boolean on = reverseOf(a, d); Front.reverse(on == null || on); note("🚗 رجوع للخلف: " + (on == null || on ? "R" : "انتهى")); return; }
        for (String s : SLEEP) if (s.equals(a)) { slept(); break; }
        Guard.log("signal: " + d);
        android.util.Log.i("MyCarSig", d + " -> night=" + nightOf(a, d));
        Boolean nd = nightOf(a, d);
        if (nd != null) {
            dark = nd;
            c.getSharedPreferences("launcher", 0).edit().putBoolean("sig_dark", nd).putLong("sig_dark_at", System.currentTimeMillis()).apply();
            Runnable r = onLight;
            if (r != null) try { r.run(); } catch (Throwable ignored) { }
        }
        for (String w : WAKE) if (w.equals(a)) { wake(c); break; }
    }

    /** نستخرج ليل/نهار من اسم الرسالة أو من محتواها. */
    static Boolean nightOf(String a, String d) {
        if (a.endsWith("OUT_DARK_START") || a.contains("NIGHT")) return true;
        if (a.endsWith("OUT_DARK_STOP") || a.contains("DAY_MODE")) return false;
        String low = d.toLowerCase(Locale.US);
        if (low.contains("night")) return true;
        if (low.contains("=day") || low.contains("day_")) return false;
        return null;
    }

    /**
     * تشغيل السيارة: My Car للواجهة بالثيم المحفوظ، ثم الترحيب.
     * 1.4.4: بس إذا الشاشة نامت فعلاً قبلها (مو كل رسالة «إيقاظ» بنص المشوار)،
     * وكل رجعة تمر من Front: تنلغى إذا اشتغلت كاميرا الرجوع.
     */
    static void wake(Context c) {
        try {
            if (!c.getSharedPreferences("launcher", 0).getBoolean("boot_open", true)) return;
            if (!reallySlept()) { note("تجاهلنا رسالة الإيقاظ: الشاشة ما كانت نايمة"); return; }
            sleptSinceWake = false;
            final Context app = c.getApplicationContext();
            Runnable open = new Runnable() { public void run() { Front.go(app, "تشغيل السيارة", "from_wake"); } };
            Runnable again = new Runnable() { public void run() {
                if (Front.mainResumed) return;
                Front.go(app, "تشغيل السيارة (مرة ثانية)", "from_wake");
            }};
            android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            h.post(open);
            h.postDelayed(again, 3000);   // إن فتح لانشر المصنع نفسه بعدنا بقليل
        } catch (Throwable e) { Guard.log("wake: " + e); }
    }
}
