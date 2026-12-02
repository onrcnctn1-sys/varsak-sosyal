package com.reber.alarm;

import android.content.Context;
import android.content.SharedPreferences;

import java.time.LocalDate;

/** Uygulama ayarları. */
public class Prefs {
    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getApplicationContext().getSharedPreferences("reber", Context.MODE_PRIVATE);
    }

    public boolean isEnabled() { return sp.getBoolean("enabled", true); }
    public void setEnabled(boolean v) { sp.edit().putBoolean("enabled", v).apply(); }

    /** Nöbete girilen herhangi bir gün (döngünün referans günü). */
    public LocalDate getStart() {
        String s = sp.getString("start", null);
        if (s == null) {
            LocalDate today = LocalDate.now();
            setStart(today);
            return today;
        }
        try {
            return LocalDate.parse(s);
        } catch (Exception e) {
            return LocalDate.now();
        }
    }
    public void setStart(LocalDate d) { sp.edit().putString("start", d.toString()).apply(); }

    public int getHour() { return sp.getInt("hour", 7); }
    public int getMinute() { return sp.getInt("minute", 0); }
    public void setTime(int h, int m) { sp.edit().putInt("hour", h).putInt("minute", m).apply(); }

    /** Döngü uzunluğu (gün). 24/48 = 3 gün. */
    public int getCycle() { return sp.getInt("cycle", 3); }
    public void setCycle(int c) { sp.edit().putInt("cycle", c).apply(); }

    public int getSnooze() { return sp.getInt("snooze", 5); }
    public void setSnooze(int m) { sp.edit().putInt("snooze", m).apply(); }

    public String getNotes() { return sp.getString("notes", ""); }
    public void setNotes(String s) { sp.edit().putString("notes", s).apply(); }

    public int getLatest() { return sp.getInt("latest", 0); }
    public void setLatest(int v) { sp.edit().putInt("latest", v).apply(); }

    public int getNotified() { return sp.getInt("notified", 0); }
    public void setNotified(int v) { sp.edit().putInt("notified", v).apply(); }

    /** Atlanacak nöbet günü (izin, rapor vb.). */
    public LocalDate getSkip() {
        String s = sp.getString("skip", null);
        if (s == null) return null;
        try {
            LocalDate d = LocalDate.parse(s);
            return d.isBefore(LocalDate.now()) ? null : d;
        } catch (Exception e) {
            return null;
        }
    }
    public void setSkip(LocalDate d) {
        if (d == null) sp.edit().remove("skip").apply();
        else sp.edit().putString("skip", d.toString()).apply();
    }
}
