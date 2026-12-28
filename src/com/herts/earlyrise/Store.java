package com.herts.earlyrise;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Process;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONObject;

final class Store {
    static final String INSTA = "com.instagram.android";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("earlyrise", Context.MODE_PRIVATE); }
    static JSONObject state(Context c) {
        try { return new JSONObject(prefs(c).getString("state", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    static LocalDate[] starts(Context c) {
        try {
            JSONArray a = state(c).getJSONArray("starts");
            LocalDate[] r = new LocalDate[4];
            for (int i = 0; i < 4; i++) r[i] = LocalDate.parse(a.getString(i));
            return r;
        } catch (Exception e) {
            LocalDate d = LocalDate.of(2026, 12, 29);
            return new LocalDate[]{d, d.plusDays(7), d.plusDays(14), d.plusDays(21)};
        }
    }
    static boolean alarmOn(Context c) { return state(c).optBoolean("alarm", true); }
    static boolean remindersOn(Context c) { return state(c).optBoolean("reminders", true); }
    static int limit(Context c) { return state(c).optInt("limit", 30); }

    static boolean usageAllowed(Context c) {
        AppOpsManager a = (AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE);
        return a.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }
    /** Lock settings in force on d: {"apps":{package:minutes},"morning":bool}. A loosened setting waits in "next". */
    static JSONObject lock(JSONObject s, LocalDate d) {
        JSONObject n = s.optJSONObject("next");
        if (n != null && n.optJSONObject("lock") != null && n.optString("date").compareTo(d.toString()) <= 0) return n.optJSONObject("lock");
        JSONObject l = s.optJSONObject("lock");
        if (l != null) return l;
        try { return new JSONObject().put("apps", new JSONObject().put(INSTA, s.optInt("limit", 30))).put("morning", true); }
        catch (Exception e) { return new JSONObject(); }
    }
    static boolean morningDone(JSONObject s, LocalDate d) {
        JSONObject days = s.optJSONObject("days"), r = days == null ? null : days.optJSONObject(d.toString());
        return r != null && kept(r.optString("bible")) && kept(r.optString("move"));
    }
    private static boolean kept(String v) { return v.equals("y") || v.equals("m"); }

    static int instaMinutes(Context c, LocalDate d) {
        long ms = usedMs(c, d, INSTA);
        return ms < 0 ? -1 : (int) (ms / 60000);
    }
    /** Foreground time of an app on a day, or -1 when usage access is off. */
    static long usedMs(Context c, LocalDate d, String pkg) {
        if (!usageAllowed(c)) return -1;
        ZoneId z = ZoneId.systemDefault();
        long from = d.atStartOfDay(z).toInstant().toEpochMilli();
        long to = Math.min(System.currentTimeMillis(), d.plusDays(1).atStartOfDay(z).toInstant().toEpochMilli());
        UsageEvents ev = ((UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE)).queryEvents(from - 3 * 3600_000L, to);
        ArrayList<Plan.Ev> list = new ArrayList<>();
        if (ev != null) {
            UsageEvents.Event e = new UsageEvents.Event();
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                int t = e.getEventType();
                if (t == 16 || t == 26) list.add(new Plan.Ev(e.getTimeStamp(), 3, ""));   // screen off, shutdown
                else if (pkg.equals(e.getPackageName())) {
                    if (t == 1) list.add(new Plan.Ev(e.getTimeStamp(), 1, String.valueOf(e.getClassName())));
                    else if (t == 2 || t == 23) list.add(new Plan.Ev(e.getTimeStamp(), 2, String.valueOf(e.getClassName())));
                }
            }
        }
        return Plan.foreground(list, from, to);
    }
}
