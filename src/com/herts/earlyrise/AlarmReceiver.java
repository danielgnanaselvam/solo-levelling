package com.herts.earlyrise;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.time.LocalDate;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int kind = i.getIntExtra("kind", 0);
        if (kind == Alarms.WAKE) Alarms.ring(c, false);
        else if (kind == Alarms.TEST) { Alarms.ring(c, true); return; }
        else if (kind == Alarms.CHECK) Alarms.note(c, Alarms.N_CHECK, "remind", "Mark today", "One hour to lights out. It takes a minute.");
        else if (kind == Alarms.BED) Alarms.note(c, Alarms.N_BED, "remind", "Lights out in 15 minutes", "Put the phone on charge outside the bedroom.");
        else if (kind == Alarms.INSTA) { insta(c); return; }
        Alarms.scheduleAll(c);
    }
    private void insta(Context c) {
        LocalDate d = LocalDate.now();
        int used = Store.instaMinutes(c, d), limit = Store.limit(c);
        if (used < 0) return;
        int level = used >= limit ? 2 : used * 10 >= limit * 8 ? 1 : 0;
        SharedPreferences p = Store.prefs(c);
        String was = p.getString("instaWarn", "");
        int seen = was.startsWith(d + ":") ? Integer.parseInt(was.substring(11)) : 0;
        if (level <= seen) return;
        p.edit().putString("instaWarn", d + ":" + level).apply();
        if (level == 2) Alarms.note(c, Alarms.N_INSTA, "insta", "Instagram limit reached", used + " minutes today. Your limit is " + limit + ". Close it until tomorrow.");
        else Alarms.note(c, Alarms.N_INSTA, "insta", "Instagram: " + (limit - used) + " minutes left", used + " of " + limit + " minutes used today.");
    }
}
