package com.fakeoneui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        int p = (int) (20 * getResources().getDisplayMetrics().density);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(p, p * 2, p, p);

        TextView t = new TextView(this);
        t.setTextSize(16);
        t.setText("Skin actif : Samsung One UI\nOpérateur SFR · 4G · 3 barres\n\n"
            + "1) Active « One UI Fake » dans Accessibilité > Applications installées.\n"
            + "2) La fausse barre d'état se superpose à la vraie : fond d'écran, icônes et widgets ne sont pas touchés.");
        l.addView(t);

        Button acc = new Button(this);
        acc.setText("Ouvrir les réglages d'accessibilité");
        acc.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        l.addView(acc);

        Button bat = new Button(this);
        bat.setText("Ne pas restreindre la batterie");
        bat.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            android.net.Uri.parse("package:" + getPackageName()))));
        l.addView(bat);
        setContentView(l);
    }
}
