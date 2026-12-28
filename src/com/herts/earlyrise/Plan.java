package com.herts.earlyrise;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Pure date logic, no Android classes. Mirrors stage() in assets/index.html. */
final class Plan {
    static final int[] WAKE = {330, 300, 270, 240};       // minutes after midnight
    static final int[] LIGHTS = {1350, 1320, 1290, 1260};

    static int stage(LocalDate[] starts, LocalDate d) {
        int s = 0;
        for (int i = 1; i < starts.length; i++) if (!d.isBefore(starts[i])) s = i;
        return s;
    }
    static LocalDateTime wake(LocalDate[] st, LocalDate d) {
        return d.atStartOfDay().plusMinutes(WAKE[stage(st, d)]);
    }
    /** Bedtime on the evening of d belongs to the next morning's stage, so every night is 7 h. */
    static LocalDateTime lights(LocalDate[] st, LocalDate d) {
        return d.atStartOfDay().plusMinutes(LIGHTS[stage(st, d.plusDays(1))]);
    }
    static LocalDateTime nextWake(LocalDate[] st, LocalDateTime now) {
        LocalDate d = now.toLocalDate();
        if (d.isBefore(st[0])) d = st[0];
        while (!wake(st, d).isAfter(now)) d = d.plusDays(1);
        return wake(st, d);
    }
    static LocalDateTime nextBefore(LocalDate[] st, LocalDateTime now, int minutesBefore) {
        LocalDate d = now.toLocalDate();
        while (!lights(st, d).minusMinutes(minutesBefore).isAfter(now)) d = d.plusDays(1);
        return lights(st, d).minusMinutes(minutesBefore);
    }

    static final int OPEN = 0, LIMIT = 1, NIGHT = 2, MORNING = 3;
    /** Why an app is locked right now. usedMs is -1 when unknown; limitMin 0 means always locked. */
    static int lock(LocalDate[] st, LocalDateTime now, boolean nightLock, boolean morningDone, int limitMin, long usedMs) {
        if (limitMin <= 0 || usedMs >= limitMin * 60000L) return LIMIT;
        LocalDate d = now.toLocalDate();
        if (!nightLock || d.isBefore(st[0])) return OPEN;
        if (now.isBefore(wake(st, d)) || !now.isBefore(lights(st, d))) return NIGHT;
        return morningDone ? OPEN : MORNING;
    }

    static final class Ev {
        final long t; final int type; final String cls;   // type 1 = resumed, 2 = paused/stopped, 3 = screen off/shutdown
        Ev(long t, int type, String cls) { this.t = t; this.type = type; this.cls = cls; }
    }
    /** Foreground milliseconds between from and to. */
    static long foreground(List<Ev> evs, long from, long to) {
        java.util.HashSet<String> open = new java.util.HashSet<>();
        long since = 0, sum = 0;
        for (Ev e : evs) {
            boolean was = !open.isEmpty();
            if (e.type == 1) open.add(e.cls);
            else if (e.type == 2) open.remove(e.cls);
            else open.clear();
            boolean is = !open.isEmpty();
            if (!was && is) since = e.t;
            if (was && !is) sum += Math.max(0, Math.min(e.t, to) - Math.max(since, from));
        }
        if (!open.isEmpty()) sum += Math.max(0, to - Math.max(since, from));
        return sum;
    }
}
