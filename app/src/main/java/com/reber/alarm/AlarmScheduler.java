package com.reber.alarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/** Nöbet günlerini hesaplar ve alarmı sisteme kurar. */
public class AlarmScheduler {

    public static final String ACTION_FIRE = "com.reber.alarm.FIRE";
    public static final String ACTION_SNOOZE_FIRE = "com.reber.alarm.SNOOZE_FIRE";

    private static final int REQ_FIRE = 1;
    private static final int REQ_SHOW = 2;
    private static final int REQ_SNOOZE = 3;

    public static boolean isShiftDay(LocalDate start, int cycle, LocalDate day) {
        long diff = ChronoUnit.DAYS.between(start, day);
        return Math.floorMod(diff, (long) cycle) == 0;
    }

    /** "after" anından sonraki ilk nöbet alarmı (atlanan gün hariç). */
    public static LocalDateTime nextAlarm(Prefs p, LocalDateTime after) {
        LocalDate start = p.getStart();
        int cycle = p.getCycle();
        LocalDate skip = p.getSkip();
        LocalTime time = LocalTime.of(p.getHour(), p.getMinute());
        LocalDate d = after.toLocalDate();
        for (int i = 0; i < 400; i++) {
            LocalDate day = d.plusDays(i);
            if (!isShiftDay(start, cycle, day)) continue;
            if (day.equals(skip)) continue;
            LocalDateTime t = LocalDateTime.of(day, time);
            if (t.isAfter(after)) return t;
        }
        return null;
    }

    /** Atlama dikkate alınmadan sıradaki nöbet günü. */
    public static LocalDate nextShiftDayIgnoringSkip(Prefs p, LocalDateTime after) {
        LocalTime time = LocalTime.of(p.getHour(), p.getMinute());
        LocalDate d = after.toLocalDate();
        for (int i = 0; i < 400; i++) {
            LocalDate day = d.plusDays(i);
            if (isShiftDay(p.getStart(), p.getCycle(), day)
                    && LocalDateTime.of(day, time).isAfter(after)) return day;
        }
        return null;
    }

    private static PendingIntent firePi(Context c) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_FIRE);
        return PendingIntent.getBroadcast(c, REQ_FIRE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent showPi(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        return PendingIntent.getActivity(c, REQ_SHOW, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setExact(Context c, long ms, PendingIntent pi) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi);
        } else {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(ms, showPi(c)), pi);
        }
    }

    /** Sıradaki nöbet alarmını kurar; kurulan zamanı döndürür (kapalıysa null). */
    public static LocalDateTime schedule(Context c) {
        Prefs p = new Prefs(c);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = firePi(c);
        if (!p.isEnabled()) {
            if (am != null) am.cancel(pi);
            return null;
        }
        LocalDateTime next = nextAlarm(p, LocalDateTime.now().plusSeconds(30));
        if (next == null) {
            if (am != null) am.cancel(pi);
            return null;
        }
        long ms = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        setExact(c, ms, pi);
        return next;
    }

    public static void scheduleSnooze(Context c) {
        Prefs p = new Prefs(c);
        long ms = System.currentTimeMillis() + p.getSnooze() * 60_000L;
        Intent i = new Intent(c, AlarmReceiver.class).setAction(ACTION_SNOOZE_FIRE);
        PendingIntent pi = PendingIntent.getBroadcast(c, REQ_SNOOZE, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        setExact(c, ms, pi);
    }
}
