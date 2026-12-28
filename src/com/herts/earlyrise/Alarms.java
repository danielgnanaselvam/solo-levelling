package com.herts.earlyrise;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

final class Alarms {
    static final int WAKE = 1, CHECK = 2, BED = 3, INSTA = 4, TEST = 5;
    static final int N_WAKE = 100, N_CHECK = 101, N_BED = 102, N_INSTA = 103;
    private static final int IMM = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;

    static PendingIntent fire(Context c, int kind) {
        return PendingIntent.getBroadcast(c, kind, new Intent(c, AlarmReceiver.class).putExtra("kind", kind), IMM);
    }
    static PendingIntent open(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), IMM);
    }
    static long ms(LocalDateTime t) { return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(); }

    static void scheduleAll(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        LocalDate[] st = Store.starts(c);
        LocalDateTime now = LocalDateTime.now();
        if (Store.alarmOn(c)) alarmClock(c, am, WAKE, ms(Plan.nextWake(st, now)));
        else am.cancel(fire(c, WAKE));
        if (Store.remindersOn(c)) {
            exact(c, am, CHECK, ms(Plan.nextBefore(st, now, 60)));
            exact(c, am, BED, ms(Plan.nextBefore(st, now, 15)));
        } else { am.cancel(fire(c, CHECK)); am.cancel(fire(c, BED)); }
        LockService.sync(c);
        if (Store.usageAllowed(c) && !LockService.ready(c))
            am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 5 * 60_000L, 5 * 60_000L, fire(c, INSTA));
        else am.cancel(fire(c, INSTA));
    }
    static void test(Context c) {
        alarmClock(c, (AlarmManager) c.getSystemService(Context.ALARM_SERVICE), TEST, System.currentTimeMillis() + 10_000);
    }
    private static void alarmClock(Context c, AlarmManager am, int kind, long at) {
        try { am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open(c)), fire(c, kind)); }
        catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(c, kind)); }
    }
    private static void exact(Context c, AlarmManager am, int kind, long at) {
        try { am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(c, kind)); }
        catch (SecurityException e) { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, fire(c, kind)); }
    }

    static void channels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        Uri snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (snd == null) snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        NotificationChannel w = new NotificationChannel("wake", "Wake alarm", NotificationManager.IMPORTANCE_HIGH);
        w.setSound(snd, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        w.enableVibration(true);
        w.setVibrationPattern(new long[]{0, 700, 500, 700, 500});
        w.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(w);
        nm.createNotificationChannel(new NotificationChannel("remind", "Evening reminders", NotificationManager.IMPORTANCE_HIGH));
        nm.createNotificationChannel(new NotificationChannel("lock", "App lock running", NotificationManager.IMPORTANCE_MIN));
        nm.createNotificationChannel(new NotificationChannel("insta", "App limits", NotificationManager.IMPORTANCE_HIGH));
    }
    static void ring(Context c, boolean test) {
        channels(c);
        Intent i = new Intent(c, AlarmActivity.class).putExtra("test", test).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent full = PendingIntent.getActivity(c, test ? 11 : 10, i, IMM);
        Notification n = new Notification.Builder(c, "wake").setSmallIcon(R.drawable.ic_stat)
                .setContentTitle(test ? "Test alarm" : "Time to get up").setContentText("Tap to stop the alarm")
                .setCategory(Notification.CATEGORY_ALARM).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true).setContentIntent(full).setFullScreenIntent(full, true)
                .setTimeoutAfter(10 * 60_000L).build();
        n.flags |= Notification.FLAG_INSISTENT;
        c.getSystemService(NotificationManager.class).notify(N_WAKE, n);
    }
    static void note(Context c, int id, String channel, String title, String text) {
        channels(c);
        c.getSystemService(NotificationManager.class).notify(id, new Notification.Builder(c, channel)
                .setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(open(c)).build());
    }
}
