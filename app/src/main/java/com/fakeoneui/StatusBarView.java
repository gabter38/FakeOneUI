package com.fakeoneui;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.*;
import android.media.AudioManager;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * Fausse zone d'icônes système One UI (ordre réel de droite à gauche) :
 * batterie verticale, pourcentage, barres réseau, "4G" + flèches alternées, wifi, mute.
 * En mode COLLAPSED seule la zone droite est peinte (heure et notifications réelles restent visibles).
 */
public class StatusBarView extends View {
    public static final int COLLAPSED = 0, EXPANDED = 1, LOCK = 2, KEYGUARD = 3;
    private static final float PATCH_DP = 132;
    private final Skin skin;
    private int mode, barH;
    private int arrows; // bit0 = descendante, bit1 = montante
    private int colR = Color.BLACK, colL = Color.BLACK;
    private ConnectivityManager.NetworkCallback netCb;
    private final android.content.BroadcastReceiver rx = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refreshState(); }
    };
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.FRANCE);
    private int battery = 100;
    private boolean charging, silent, wifi;

    private final Runnable arrowTick = new Runnable() {
        @Override public void run() {
            int r = rnd.nextInt(10);
            arrows = r < 2 ? 0 : r < 6 ? 1 : r < 8 ? 2 : 3;
            invalidate();
            h.postDelayed(this, 300 + rnd.nextInt(1200));
        }
    };
    private void refreshState() {
        Context c = getContext();
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (i != null) {
            int l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 100), s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            battery = Math.round(100f * l / Math.max(1, s));
            int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
            charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
        }
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        silent = am != null && am.getRingerMode() != AudioManager.RINGER_MODE_NORMAL;
        invalidate();
    }

    private void watchWifi() {
        ConnectivityManager cm = (ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        netCb = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(android.net.Network n) { wifi = true; postInvalidate(); }
            @Override public void onLost(android.net.Network n) { wifi = false; postInvalidate(); }
        };
        cm.registerNetworkCallback(new android.net.NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), netCb);
    }

    public StatusBarView(Context c, Skin skin) {
        super(c);
        this.skin = skin;
    }

    public void setBarHeight(int h) { barH = h; }
    public void setMode(int m) { mode = m; invalidate(); }
    public void setColors(int right, int left) { colR = right; colL = left; invalidate(); }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); h.post(arrowTick);
        IntentFilter f = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        getContext().registerReceiver(rx, f);
        refreshState();
        try { watchWifi(); } catch (Throwable t) { wifi = false; }
    }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); h.removeCallbacksAndMessages(null);
        try { getContext().unregisterReceiver(rx); } catch (Throwable ignored) {}
        try { if (netCb != null) ((ConnectivityManager) getContext().getSystemService(Context.CONNECTIVITY_SERVICE)).unregisterNetworkCallback(netCb); } catch (Throwable ignored) {}
    }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), hh = barH > 0 ? barH : getHeight();
        float cy = mode == EXPANDED ? hh * 1.3f : hh / 2f;
        p.setStyle(Paint.Style.FILL);
        if (mode != LOCK) {
            p.setColor(colR);
            if (mode == COLLAPSED) c.drawRect(w - dp(PATCH_DP), 0, w, hh, p);
            else if (mode == KEYGUARD) {
                c.drawRect(w - dp(PATCH_DP), 0, w, hh, p);
                p.setColor(colL);
                c.drawRect(0, 0, w - dp(PATCH_DP), hh, p);
            } else {
                c.drawRect(w - dp(PATCH_DP), cy - hh * 0.6f, w, cy + hh * 0.6f, p);
                p.setColor(colL);
                c.drawRect(0, cy - hh * 0.6f, dp(104), cy + hh * 0.6f, p);
            }
        }

        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.WHITE);
        p.setAlpha(255);

        // gauche (panneau / verrouillage) : heure puis SFR
        if (mode != COLLAPSED) {
            p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            p.setTextSize(dp(mode == EXPANDED ? 17 : 15.5f));
            p.setTextAlign(Paint.Align.LEFT);
            float x = dp(mode == EXPANDED ? 22 : mode == KEYGUARD ? 23 : 15);
            float ty = cy - (p.ascent() + p.descent()) / 2f;
            if (mode == EXPANDED) {
                String t = fmt.format(new Date());
                c.drawText(t, x, ty, p);
                x += p.measureText(t) + dp(10);
            }
            c.drawText(skin.carrier, x, ty, p);
        }

        // ---- droite, de droite à gauche ----
        float x = w - dp(10);

        // batterie verticale (niveau en bas, éclair si charge)
        float bw = dp(9), bh = dp(14.5f);
        RectF body = new RectF(x - bw, cy - bh / 2 + dp(1), x, cy + bh / 2 + dp(1));
        c.drawRoundRect(new RectF(body.centerX() - dp(2), body.top - dp(1.6f), body.centerX() + dp(2), body.top + dp(.5f)), dp(.6f), dp(.6f), p);
        p.setAlpha(115);
        c.drawRoundRect(body, dp(1.8f), dp(1.8f), p);
        p.setAlpha(255);
        c.save();
        c.clipRect(body.left, body.bottom - bh * Math.max(battery, 6) / 100f, body.right, body.bottom);
        p.setColor(battery <= 15 && !charging ? Color.rgb(255, 80, 80) : Color.WHITE);
        c.drawRoundRect(body, dp(1.8f), dp(1.8f), p);
        c.restore();
        p.setColor(Color.WHITE);
        if (charging) {
            Path b = new Path();
            float cx = body.centerX(), cyb = body.centerY();
            b.moveTo(cx + dp(.8f), cyb - dp(4.6f));
            b.lineTo(cx - dp(2.6f), cyb + dp(.6f));
            b.lineTo(cx - dp(.2f), cyb + dp(.6f));
            b.lineTo(cx - dp(.8f), cyb + dp(4.6f));
            b.lineTo(cx + dp(2.6f), cyb - dp(.8f));
            b.lineTo(cx + dp(.2f), cyb - dp(.8f));
            b.close();
            p.setColor(Color.rgb(70, 70, 70));
            c.drawPath(b, p);
            p.setColor(Color.WHITE);
        }
        x = body.left - dp(3);

        // pourcentage
        p.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        p.setTextSize(dp(14));
        p.setTextAlign(Paint.Align.RIGHT);
        String pct = battery + "%";
        c.drawText(pct, x, cy - (p.ascent() + p.descent()) / 2f, p);
        x -= p.measureText(pct) + dp(4);

        // barres de réseau : 3 pleines sur 4
        float barW = dp(1.9f), gap = dp(1.3f);
        float[] hs = {4f, 6.8f, 9.6f, 12.4f};
        float sx = x - (4 * barW + 3 * gap);
        float baseY = cy + dp(6.2f);
        for (int i = 0; i < skin.signalMax; i++) {
            p.setAlpha(i < skin.signalBars ? 255 : 90);
            float l = sx + i * (barW + gap);
            c.drawRoundRect(new RectF(l, baseY - dp(hs[i]), l + barW, baseY), dp(.6f), dp(.6f), p);
        }
        p.setAlpha(255);
        x = sx - dp(5);

        // "4G" avec flèches de transfert dessous
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        p.setTextSize(dp(9));
        p.setTextAlign(Paint.Align.CENTER);
        float gw = p.measureText(skin.network);
        float gx = x - gw / 2f;
        c.drawText(skin.network, gx, cy - dp(.8f), p);
        float ay = cy + dp(1.6f), as = dp(1.5f);
        if ((arrows & 1) != 0) arrow(c, gx - gw * 0.22f, ay, as, true);
        if ((arrows & 2) != 0) arrow(c, gx + gw * 0.22f, ay, as, false);
        x -= gw + dp(6);

        // wifi
        if (wifi) {
            float ww = dp(14), wcx = x - ww / 2f, wby = cy + dp(5.5f);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1.5f));
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 1; i <= 3; i++) {
                float r = dp(3.8f) * i;
                c.drawArc(new RectF(wcx - r, wby - r, wcx + r, wby + r), 225, 90, false, p);
            }
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(wcx, wby - dp(.2f), dp(1.3f), p);
            p.setColor(Color.GRAY);
            arrow(c, wcx + dp(4.5f), cy + dp(1.6f), dp(1.3f), true);
            arrow(c, wcx + dp(7.8f), cy + dp(1.6f), dp(1.3f), false);
            p.setColor(Color.WHITE);
            x -= ww + dp(5);
        }

        // mute
        if (silent) {
            float mx = x - dp(11), my = cy;
            Path s = new Path();
            s.moveTo(mx, my - dp(2.5f)); s.lineTo(mx + dp(3), my - dp(2.5f));
            s.lineTo(mx + dp(7), my - dp(5.5f)); s.lineTo(mx + dp(7), my + dp(5.5f));
            s.lineTo(mx + dp(3), my + dp(2.5f)); s.lineTo(mx, my + dp(2.5f)); s.close();
            c.drawPath(s, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.4f)); p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLine(mx - dp(1), my - dp(6), mx + dp(8.5f), my + dp(6), p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void arrow(Canvas c, float x, float y, float s, boolean down) {
        float H = s * 2.4f, tip = down ? y + H : y, base = down ? tip - s * 0.9f : tip + s * 0.9f, end = down ? y : y + H;
        c.drawRect(x - dp(0.4f), Math.min(end, base), x + dp(0.4f), Math.max(end, base), p);
        Path a = new Path();
        a.moveTo(x - s * 0.75f, base);
        a.lineTo(x + s * 0.75f, base);
        a.lineTo(x, tip);
        a.close();
        c.drawPath(a, p);
    }
}
