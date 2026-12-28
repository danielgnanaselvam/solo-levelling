package com.herts.earlyrise;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.provider.Telephony;
import android.telecom.TelecomManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    private WebView web;

    @SuppressLint("SetJavaScriptEnabled")
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Alarms.channels(this);
        web = new WebView(this);
        web.setBackgroundColor(0xFF111827);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(new Bridge(), "Native");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }
    @Override protected void onResume() {
        super.onResume();
        Alarms.scheduleAll(this);
        web.evaluateJavascript("window.refresh&&refresh()", null);
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        web.evaluateJavascript("window.refresh&&refresh()", null);
    }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }

    private void go(Intent i) {
        try { startActivity(i); }
        catch (ActivityNotFoundException | SecurityException e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }
    private Uri self() { return Uri.parse("package:" + getPackageName()); }

    final class Bridge {
        @JavascriptInterface public String load() { return Store.prefs(MainActivity.this).getString("state", ""); }
        @JavascriptInterface public void save(String s) {
            Store.prefs(MainActivity.this).edit().putString("state", s).commit();
            Alarms.scheduleAll(MainActivity.this);
        }
        @JavascriptInterface public String status() {
            MainActivity a = MainActivity.this;
            try {
                NotificationManager nm = a.getSystemService(NotificationManager.class);
                return new JSONObject()
                    .put("notif", nm.areNotificationsEnabled())
                    .put("full", Build.VERSION.SDK_INT < 34 || nm.canUseFullScreenIntent())
                    .put("overlay", Settings.canDrawOverlays(a))
                    .put("mins", minutes())
                    .put("usage", Store.usageAllowed(a))
                    .put("battery", a.getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()))
                    .put("up", Store.prefs(a).getString("up", ""))
                    .put("today", Store.instaMinutes(a, LocalDate.now()))
                    .put("yesterday", Store.instaMinutes(a, LocalDate.now().minusDays(1))).toString();
            } catch (Exception e) { return "{}"; }
        }
        private JSONObject minutes() throws Exception {
            JSONObject out = new JSONObject(), apps = Store.lock(Store.state(MainActivity.this), LocalDate.now()).optJSONObject("apps");
            if (apps != null && Store.usageAllowed(MainActivity.this))
                for (java.util.Iterator<String> i = apps.keys(); i.hasNext(); ) {
                    String p = i.next();
                    out.put(p, Store.usedMs(MainActivity.this, LocalDate.now(), p) / 60000);
                }
            return out;
        }
        /** Launchable apps as [[package, name]]. Leaves out the ones that must never be locked. */
        @JavascriptInterface public String apps() {
            PackageManager pm = getPackageManager();
            HashSet<String> skip = new HashSet<>();
            skip.add(getPackageName());
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) skip.add(r.activityInfo.packageName);
            TelecomManager tm = getSystemService(TelecomManager.class);
            if (tm != null && tm.getDefaultDialerPackage() != null) skip.add(tm.getDefaultDialerPackage());
            String sms = Telephony.Sms.getDefaultSmsPackage(MainActivity.this);
            if (sms != null) skip.add(sms);
            ComponentName set = new Intent(Settings.ACTION_SETTINGS).resolveActivity(pm);
            if (set != null) skip.add(set.getPackageName());
            skip.add("com.android.settings");
            TreeMap<String, String> byName = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
                String p = r.activityInfo.packageName;
                if (skip.add(p)) byName.put(r.loadLabel(pm) + "\n" + p, p);
            }
            JSONArray out = new JSONArray();
            for (String k : byName.keySet()) out.put(new JSONArray().put(byName.get(k)).put(k.substring(0, k.lastIndexOf('\n'))));
            return out.toString();
        }
        @JavascriptInterface public void testAlarm() { Alarms.test(MainActivity.this); }
        @JavascriptInterface public void fix(String what) {
            runOnUiThread(() -> {
                switch (what) {
                    case "notif": go(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName())); break;
                    case "full": go(new Intent("android.settings.MANAGE_APP_USE_FULL_SCREEN_INTENT", self())); break;
                    case "usage": go(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)); break;
                    case "battery": go(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); break;
                    case "overlay": go(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, self())); break;
                    case "app": go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, self())); break;
                }
            });
        }
    }
}
