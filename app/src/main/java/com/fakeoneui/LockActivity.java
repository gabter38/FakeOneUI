package com.fakeoneui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Écran de verrouillage One UI avec code PIN (1108). Le fond d'écran réel est visible derrière. */
public class LockActivity extends Activity {
    public static volatile boolean showing;
    private final Skin skin = Skin.samsung();
    private final StringBuilder entry = new StringBuilder();
    private LinearLayout dots;
    private TextView msg;
    private static final String[] LETTERS = {"", "", "ABC", "DEF", "GHI", "JKL", "MNO", "PQRS", "TUV", "WXYZ"};

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + .5f); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0x66000000); // léger voile pour la lisibilité, fond d'écran visible dessous

        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        int sbh = id > 0 ? getResources().getDimensionPixelSize(id) : dp(28);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int nid = getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        int nav = nid > 0 ? getResources().getDimensionPixelSize(nid) : dp(48);
        col.setPadding(dp(30), sbh + dp(36), dp(30), nav + dp(12));

        TextView clock = text(new SimpleDateFormat("HH:mm", Locale.FRANCE).format(new Date()), 76, Typeface.create("sans-serif-light", Typeface.NORMAL));
        TextView date = text(new SimpleDateFormat("EEE d MMM", Locale.FRANCE).format(new Date()), 15, Typeface.DEFAULT);
        col.addView(clock); col.addView(date);

        msg = text("Saisissez le code PIN", 15, Typeface.DEFAULT);
        msg.setPadding(0, dp(46), 0, dp(16));
        col.addView(msg);
        dots = new LinearLayout(this);
        dots.setGravity(Gravity.CENTER);
        col.addView(dots);
        refreshDots();

        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        GridLayout g = new GridLayout(this);
        g.setColumnCount(3);
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "", "0", "⌫"};
        for (String k : keys) g.addView(key(k));
        col.addView(g, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL));
        

        TextView sos = text("Appel d'urgence", 13, Typeface.DEFAULT);
        sos.setPadding(0, dp(18), 0, 0);
        col.addView(sos);

        root.addView(col, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);
    }

    private TextView text(String s, int sp, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(Color.WHITE); t.setTypeface(tf);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private View key(final String k) {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
        lp.width = dp(76); lp.height = dp(76);
        lp.setMargins(dp(10), dp(5), dp(10), dp(5));
        v.setLayoutParams(lp);
        if (k.isEmpty()) return v;
        boolean digit = Character.isDigit(k.charAt(0));
        if (digit) {
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL); bg.setColor(0x33FFFFFF);
            v.setBackground(bg);
            v.addView(text(k, 28, Typeface.create("sans-serif-light", Typeface.NORMAL)));
            int n = k.charAt(0) - '0';
            if (!LETTERS[n].isEmpty()) { TextView l = text(LETTERS[n], 8, Typeface.DEFAULT); l.setLetterSpacing(.15f); v.addView(l); }
        } else v.addView(text(k, 26, Typeface.DEFAULT));
        v.setOnClickListener(x -> press(k));
        return v;
    }

    private void press(String k) {
        if (k.equals("⌫")) { if (entry.length() > 0) entry.deleteCharAt(entry.length() - 1); }
        else if (entry.length() < skin.pin.length()) entry.append(k);
        refreshDots();
        if (entry.length() == skin.pin.length()) {
            if (entry.toString().equals(skin.pin)) { finish(); return; }
            msg.setText("Code PIN incorrect. Réessayez.");
            dots.animate().translationX(dp(14)).setDuration(60).withEndAction(() ->
                dots.animate().translationX(-dp(14)).setDuration(60).withEndAction(() ->
                    dots.animate().translationX(0).setDuration(60).start()).start()).start();
            Vibrator vb = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vb != null) vb.vibrate(80);
            dots.postDelayed(() -> { entry.setLength(0); refreshDots(); }, 350);
        } else if (entry.length() == 1) msg.setText("Saisissez le code PIN");
    }

    private void refreshDots() {
        dots.removeAllViews();
        for (int i = 0; i < skin.pin.length(); i++) {
            View d = new View(this);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            if (i < entry.length()) g.setColor(Color.WHITE); else { g.setColor(Color.TRANSPARENT); g.setStroke(dp(1.5f), Color.WHITE); }
            d.setBackground(g);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(12), dp(12));
            lp.setMargins(dp(8), 0, dp(8), 0);
            dots.addView(d, lp);
        }
    }

    @Override protected void onResume() { super.onResume(); showing = true; }
    @Override protected void onPause() { super.onPause(); showing = false; }

    @Override public void onBackPressed() { /* pas de retour sans PIN */ }
}
