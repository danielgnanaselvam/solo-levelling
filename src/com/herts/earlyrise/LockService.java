package com.herts.earlyrise;

import android.app.Notification;
import android.app.Service;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import org.json.JSONObject;

/** Watches which app is open while the screen is on and covers it when it is locked. */
public class LockService extends Service {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final HashSet<String> warned = new HashSet<>();
    private long readTo;                 // usage events are read up to here
    private String top, topClass;        // app on screen
    private String usedPkg; private long usedMs, usedAt;
    private View cover; private long coverAt;

    static boolean ready(Context c) { return Store.usageAllowed(c) && Settings.canDrawOverlays(c); }
    static void sync(Context c) {
        JSONObject apps = Store.lock(Store.state(c), LocalDate.now()).optJSONObject("apps");
        Intent i = new Intent(c, LockService.class);
        try {
            if (ready(c) && apps != null && apps.length() > 0) c.startForegroundService(i);
            else c.stopService(i);
        } catch (RuntimeException e) { /* not allowed from the background right now; the next alarm or app open retries */ }
    }

    private final Runnable loop = new Runnable() {
        @Override public void run() {
            try { tick(); } catch (RuntimeException e) { android.util.Log.e("SoloLevelling", "lock check failed", e); }
            h.postDelayed(this, 1000);
        }
    };
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            h.removeCallbacks(loop);
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) h.post(loop);
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        Alarms.channels(this);
        startForeground(200, new Notification.Builder(this, "lock").setSmallIcon(R.drawable.ic_stat)
                .setContentTitle("App lock is on").setContentIntent(Alarms.open(this)).setOngoing(true).build());
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(screen, f);
        readTo = System.currentTimeMillis() - 3600_000L;
        if (getSystemService(PowerManager.class).isInteractive()) h.post(loop);
    }
    @Override public int onStartCommand(Intent i, int flags, int id) { usedPkg = null; return START_STICKY; }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onDestroy() {
        h.removeCallbacksAndMessages(null);
        unregisterReceiver(screen);
        uncover();
        super.onDestroy();
    }

    private void readEvents() {
        long now = System.currentTimeMillis();
        if (now < readTo) readTo = now - 60_000L;      // clock was moved back
        UsageEvents ev = ((UsageStatsManager) getSystemService(USAGE_STATS_SERVICE)).queryEvents(readTo, now);
        if (ev == null) return;
        UsageEvents.Event e = new UsageEvents.Event();
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e);
            int t = e.getEventType();
            if (t == 1) { top = e.getPackageName(); topClass = e.getClassName(); }
            else if ((t == 2 || t == 23) && e.getPackageName().equals(top) && String.valueOf(topClass).equals(e.getClassName())) top = null;
            readTo = Math.max(readTo, e.getTimeStamp() + 1);
        }
    }

    private void tick() {
        readEvents();
        LocalDate day = LocalDate.now();
        JSONObject s = Store.state(this), lock = Store.lock(s, day), apps = lock.optJSONObject("apps");
        String pkg = top;
        int why = Plan.OPEN;
        if (pkg != null && apps != null && apps.has(pkg)) {
            int limit = apps.optInt(pkg, 0);
            long t = SystemClock.elapsedRealtime();
            if (!pkg.equals(usedPkg) || t - usedAt > 15_000) { usedMs = Store.usedMs(this, day, pkg); usedPkg = pkg; usedAt = t; }
            why = Plan.lock(Store.starts(this), LocalDateTime.now(), lock.optBoolean("morning", true), Store.morningDone(s, day), limit, usedMs);
            long left = limit - usedMs / 60000;
            if (why == Plan.OPEN && limit > 5 && left <= 5 && warned.add(day + pkg))
                Alarms.note(this, Alarms.N_INSTA, "insta", label(pkg) + ": " + left + " min left today", "It locks when the time is up.");
        }
        if (why != Plan.OPEN) { if (cover == null) block(pkg, why); }
        else if (cover != null && SystemClock.elapsedRealtime() - coverAt > 8000) uncover();   // never stay over other apps or a call
    }

    private String label(String pkg) {
        try { return getPackageManager().getApplicationInfo(pkg, 0).loadLabel(getPackageManager()).toString(); }
        catch (Exception e) { return "This app"; }
    }
    private void home() {
        try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (RuntimeException e) { /* the cover stays up and returns while the app is open */ }
    }
    private void block(String pkg, int why) {
        String text = why == Plan.LIMIT ? "Today's time is used up. It opens again tomorrow."
                : why == Plan.NIGHT ? "It's past lights out. Put the phone down and sleep."
                : "Bible and exercise first. Mark both in Solo Levelling to unlock. The minimum counts.";
        float dp = getResources().getDisplayMetrics().density;
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding((int) (28 * dp), 0, (int) (28 * dp), 0);
        l.setBackgroundColor(Color.rgb(17, 24, 39));
        l.addView(text(label(pkg) + " is locked", 28, Color.rgb(245, 177, 76), 0));
        l.addView(text(text, 18, Color.rgb(232, 236, 244), (int) (12 * dp)));
        Button ok = button("Close", Color.rgb(245, 177, 76), Color.rgb(17, 24, 39), dp);
        ok.setOnClickListener(v -> { home(); h.postDelayed(this::uncover, 400); });
        Button open = button("Open Solo Levelling", Color.rgb(46, 58, 82), Color.rgb(232, 236, 244), dp);
        open.setOnClickListener(v -> {
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            h.postDelayed(this::uncover, 400);
        });
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(-1, (int) (60 * dp)), b = new LinearLayout.LayoutParams(-1, (int) (60 * dp));
        a.topMargin = (int) (44 * dp); b.topMargin = (int) (12 * dp);
        l.addView(ok, a); l.addView(open, b);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.OPAQUE);
        getSystemService(WindowManager.class).addView(l, p);
        cover = l; coverAt = SystemClock.elapsedRealtime();
        home();      // sends the app to the background so video and sound stop
    }
    private TextView text(String s, int sp, int color, int top) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setPadding(0, top, 0, 0);
        return t;
    }
    private Button button(String s, int bg, int fg, float dp) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextSize(18); b.setTextColor(fg);
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg); d.setCornerRadius(14 * dp);
        b.setBackground(d);
        return b;
    }
    private void uncover() {
        if (cover == null) return;
        try { getSystemService(WindowManager.class).removeView(cover); } catch (RuntimeException e) { /* already gone */ }
        cover = null;
    }
}
