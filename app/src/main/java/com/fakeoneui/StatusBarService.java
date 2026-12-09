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
    private int curMode = StatusBarView.COLLAPSED;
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
        wm.addView(bar, lp);
        hnd.post(sampler);
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }

    private int statusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : (int) (28 * getResources().getDisplayMetrics().density);
    }

    private final android.os.Handler hnd = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable sampler = new Runnable() {
        @Override public void run() { updateMode(); sample(); hnd.postDelayed(this, 1200); }
    };

    /** Reprend la couleur réelle autour des zones masquées pour que la fausse barre se fonde dans l'écran. */
    private void sample() {
        if (android.os.Build.VERSION.SDK_INT < 30 || bar == null) return;
        takeScreenshot(android.view.Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
            @Override public void onSuccess(ScreenshotResult r) {
                try {
                    Bitmap hw = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
                    Bitmap b = hw.copy(Bitmap.Config.ARGB_8888, false);
                    r.getHardwareBuffer().close();
                    float d = getResources().getDisplayMetrics().density;
                    int W = b.getWidth(), sbh = statusBarHeight();
                    int right, left;
                    if (curMode == StatusBarView.EXPANDED) {
                        int y = Math.max(1, (int) (0.7f * sbh) - 3);
                        right = b.getPixel(W - (int) (66 * d), y);
                        left = b.getPixel((int) (50 * d), y);
                    } else {
                        right = b.getPixel(W - (int) (140 * d), 1);
                        left = curMode == StatusBarView.KEYGUARD ? b.getPixel((int) (60 * d), 1) : right;
                    }
                    bar.setColors(right | 0xFF000000, left | 0xFF000000);
                    b.recycle(); hw.recycle();
                } catch (Throwable ignored) {}
            }
            @Override public void onFailure(int code) {}
        });
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (bar == null || e.getPackageName() == null) return;
        updateMode();
    }

    private void updateMode() {
        android.app.KeyguardManager km = (android.app.KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        int m = km.isKeyguardLocked() || LockActivity.showing ? StatusBarView.KEYGUARD : shadeOpen() ? StatusBarView.EXPANDED : StatusBarView.COLLAPSED;
        if (m != curMode) { curMode = m; bar.setMode(m); }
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
        hnd.removeCallbacksAndMessages(null);
        try { unregisterReceiver(screenOff); if (bar != null) wm.removeView(bar); } catch (Throwable ignored) {}
        return super.onUnbind(i);
    }
}
