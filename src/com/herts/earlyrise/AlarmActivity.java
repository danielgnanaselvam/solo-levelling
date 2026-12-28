package com.herts.earlyrise;

import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextClock;
import android.widget.TextView;
import java.time.LocalDate;

public class AlarmActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true); }
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final boolean test = getIntent().getBooleanExtra("test", false);
        float dp = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding((int) (28 * dp), 0, (int) (28 * dp), 0);
        TextClock t = new TextClock(this);
        t.setFormat12Hour("h:mm"); t.setFormat24Hour("H:mm");
        t.setTextSize(88); t.setTextColor(Color.rgb(245, 177, 76)); t.setGravity(Gravity.CENTER);
        TextView m = new TextView(this);
        m.setText(test ? "Test alarm. This is how your morning will start." : "Get up. Water, wash your face, lights on.\nThen your Bible.");
        m.setTextSize(19); m.setTextColor(Color.rgb(232, 236, 244)); m.setGravity(Gravity.CENTER);
        m.setPadding(0, (int) (12 * dp), 0, (int) (56 * dp));
        Button up = new Button(this);
        up.setText(test ? "Stop test" : "I'm up"); up.setAllCaps(false); up.setTextSize(22); up.setTextColor(Color.rgb(17, 24, 39));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.rgb(245, 177, 76)); bg.setCornerRadius(16 * dp);
        up.setBackground(bg);
        up.setOnClickListener(v -> {
            getSystemService(NotificationManager.class).cancel(Alarms.N_WAKE);
            if (!test) {
                Store.prefs(this).edit().putString("up", LocalDate.now().toString()).apply();
                startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            finish();
        });
        l.addView(t); l.addView(m);
        l.addView(up, new LinearLayout.LayoutParams(-1, (int) (76 * dp)));
        setContentView(l);
    }
    @Override public void onBackPressed() { }
}
