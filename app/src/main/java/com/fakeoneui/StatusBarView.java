package com.fakeoneui;

import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.*;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/** Fausse barre d'état One UI : heure / SFR, 5G + flèches alternées, 3 barres, batterie. */
public class StatusBarView extends View {
    public static final int COLLAPSED = 0, EXPANDED = 1, LOCK = 2;
    private final Skin skin;
    private int mode;
    private int arrows; // bit0 = descendante, bit1 = montante
    private Bitmap bg;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Random rnd = new Random();
    private final SimpleDateFormat fmt = new SimpleDateFormat("HH:mm", Locale.FRANCE);
    private int battery = 100;
    private boolean charging;

    private final Runnable arrowTick = new Runnable() {
        @Override public void run() {
            // comme un vrai réseau : pauses, rafales descendantes, parfois montant ou les deux
            int r = rnd.nextInt(10);
            arrows = r < 2 ? 0 : r < 6 ? 1 : r < 8 ? 2 : 3;
            invalidate();
            h.postDelayed(this, 250 + rnd.nextInt(900));
        }
    };
    private final Runnable clockTick = new Runnable() {
        @Override public void run() {
            Intent i = getContext().registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (i != null) {
                int l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 100), s = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                battery = Math.round(100f * l / Math.max(1, s));
                int st = i.getIntExtra(BatteryManager.EXTRA_STATUS, 0);
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL;
            }
            invalidate();
            h.postDelayed(this, 5000);
        }
    };

    public StatusBarView(Context c, Skin skin) {
        super(c);
        this.skin = skin;
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
    }

    public void setMode(int m) { mode = m; invalidate(); }
    public void setBackgroundStrip(Bitmap b) { bg = b; invalidate(); }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); h.post(arrowTick); h.post(clockTick); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); h.removeCallbacksAndMessages(null); }

    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    @Override protected void onDraw(Canvas c) {
        float w = getWidth(), hh = getHeight(), cy = hh / 2f, pad = dp(16);
        if (mode != LOCK) {
            if (bg != null) c.drawBitmap(bg, null, new RectF(0, 0, w, hh), null);
            else c.drawColor(Color.BLACK);
        }
        p.setColor(Color.WHITE);
        p.setStyle(Paint.Style.FILL);

        // gauche : heure en mode réduit, opérateur SFR dans le panneau / écran verrouillé
        p.setTextSize(hh * 0.46f);
        p.setTextAlign(Paint.Align.LEFT);
        String left = mode == COLLAPSED ? fmt.format(new Date()) : skin.carrier;
        c.drawText(left, pad, cy - (p.ascent() + p.descent()) / 2f, p);

        // droite : batterie
        float x = w - pad;
        float bw = dp(22), bh = dp(11);
        p.setTextSize(hh * 0.40f);
        p.setTextAlign(Paint.Align.RIGHT);
        String pct = battery + "%";
        c.drawText(pct, x, cy - (p.ascent() + p.descent()) / 2f, p);
        x -= p.measureText(pct) + dp(4);
        RectF body = new RectF(x - bw, cy - bh / 2, x, cy + bh / 2);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.2f));
        p.setAlpha(150);
        c.drawRoundRect(body, dp(3), dp(3), p);
        p.setAlpha(255); p.setStyle(Paint.Style.FILL);
        p.setColor(charging ? Color.rgb(60, 220, 110) : battery <= 15 ? Color.rgb(255, 70, 70) : Color.WHITE);
        float in = dp(1.8f);
        c.drawRoundRect(new RectF(body.left + in, body.top + in, body.left + in + (bw - 2 * in) * battery / 100f, body.bottom - in), dp(1.5f), dp(1.5f), p);
        p.setColor(Color.WHITE);
        x -= bw + dp(9);

        // barres de réseau : 3 pleines sur 4
        float barW = dp(2.8f), gap = dp(1.6f), maxH = dp(11);
        float sx = x - (skin.signalMax * barW + (skin.signalMax - 1) * gap);
        for (int i = 0; i < skin.signalMax; i++) {
            float bh2 = maxH * (i + 1) / skin.signalMax + dp(1.5f);
            p.setAlpha(i < skin.signalBars ? 255 : 90);
            float l = sx + i * (barW + gap);
            c.drawRoundRect(new RectF(l, cy + maxH / 2 - bh2 + dp(1), l + barW, cy + maxH / 2 + dp(1)), dp(0.8f), dp(0.8f), p);
        }
        p.setAlpha(255);
        x = sx - dp(6);

        // "5G" avec les flèches de transfert dessous
        p.setTextSize(hh * 0.36f);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        float gw = p.measureText(skin.network);
        float gx = x - gw / 2f;
        c.drawText(skin.network, gx, cy - dp(1.5f), p);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        float ay = cy + dp(2.2f), as = dp(3.2f);
        if ((arrows & 1) != 0) arrow(c, gx - gw * 0.22f, ay, as, true);
        if ((arrows & 2) != 0) arrow(c, gx + gw * 0.22f, ay, as, false);
    }

    private void arrow(Canvas c, float x, float y, float s, boolean down) {
        float H = s * 2.4f, tip = down ? y + H : y, base = down ? tip - s * 0.9f : tip + s * 0.9f, end = down ? y : y + H;
        c.drawRect(x - dp(0.5f), Math.min(end, base), x + dp(0.5f), Math.max(end, base), p);
        Path a = new Path();
        a.moveTo(x - s * 0.75f, base);
        a.lineTo(x + s * 0.75f, base);
        a.lineTo(x, tip);
        a.close();
        c.drawPath(a, p);
    }
}
