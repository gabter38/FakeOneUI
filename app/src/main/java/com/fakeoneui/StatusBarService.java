package com.fakeoneui;

import android.accessibilityservice.AccessibilityService;
import android.app.WallpaperManager;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/** Pose la fausse barre d'état par-dessus la vraie. Le reste (fond d'écran, icônes, widgets) n'est pas touché. */
public class StatusBarService extends AccessibilityService {
    private WindowManager wm;
    private StatusBarView bar;
    private boolean expanded;
    private final Skin skin = Skin.samsung();

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (getSharedPreferences("cfg", MODE_PRIVATE).getBoolean("lock_on_off", true)) {
                Intent l = new Intent(c, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(l);
            }
        }
    };

    @Override protected void onServiceConnected() {
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        bar = new StatusBarView(this, skin);
        int h = statusBarHeight();
        bar.setBarHeight(h);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, h * 2,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT);
        lp.gravity = android.view.Gravity.TOP;
        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        bar.setBackgroundStrip(wallpaperStrip(h * 2));
        wm.addView(bar, lp);
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : (int) (28 * getResources().getDisplayMetrics().density);
    }

    /** Bande du haut du fond d'écran réel, pour que la barre garde son fond. Noir si illisible. */
    private Bitmap wallpaperStrip(int h) {
        try {
            android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
            Drawable d = WallpaperManager.getInstance(this).getDrawable();
            if (d == null) return null;
            float dw = d.getIntrinsicWidth(), dh = d.getIntrinsicHeight();
            float s = Math.max(dm.widthPixels / dw, dm.heightPixels / dh);
            Bitmap b = Bitmap.createBitmap(dm.widthPixels, h, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b);
            c.translate((dm.widthPixels - dw * s) / 2f, (dm.heightPixels - dh * s) / 2f);
            d.setBounds(0, 0, (int) (dw * s), (int) (dh * s));
            d.draw(c);
            return b;
        } catch (Throwable t) { return null; }
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (bar == null || e.getPackageName() == null) return;
        boolean now = shadeOpen();
        if (now != expanded) {
            expanded = now;
            bar.setMode(expanded ? StatusBarView.EXPANDED : StatusBarView.COLLAPSED);
        }
    }

    /** Le panneau déroulé = fenêtre système plein écran (sans titre) active. */
    private boolean shadeOpen() {
        android.util.DisplayMetrics dm = getResources().getDisplayMetrics();
        java.util.List<android.view.accessibility.AccessibilityWindowInfo> ws = getWindows();
        if (ws == null) return false;
        for (android.view.accessibility.AccessibilityWindowInfo w : ws) {
            Rect r = new Rect();
            w.getBoundsInScreen(r);
            if (w.getType() == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM && w.isActive()
                && r.width() >= dm.widthPixels * 0.9 && r.height() >= dm.heightPixels * 0.9) return true;
        }
        return false;
    }

    @Override public void onInterrupt() {}

    @Override public boolean onUnbind(Intent i) {
        try { unregisterReceiver(screenOff); if (bar != null) wm.removeView(bar); } catch (Throwable ignored) {}
        return super.onUnbind(i);
    }
}
