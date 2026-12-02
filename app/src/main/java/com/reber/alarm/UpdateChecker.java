package com.reber.alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** GitHub'da yeni sürüm olup olmadığını kontrol eder, varsa bildirim gösterir. */
public class UpdateChecker {

    private static final String API =
            "https://api.github.com/repos/onrcnctn1-sys/varsak-sosyal/releases?per_page=30";
    private static final String DL =
            "https://github.com/onrcnctn1-sys/varsak-sosyal/releases/download/reber-alarm-v1.0.%d/ReberAlarm.apk";
    private static final String CHANNEL = "reber_update";
    private static final int NOTIF_ID = 77;

    public interface Callback {
        void onUpdate(int latest, String url);
    }

    public static long currentVersion(Context c) {
        try {
            PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    public static String urlFor(int version) {
        return String.format(Locale.US, DL, version);
    }

    /** Ağ isteği yapar; ana iş parçacığında çağırma. Hata olursa -1. */
    private static int fetchLatest() {
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(API).openConnection();
            con.setConnectTimeout(10000);
            con.setReadTimeout(10000);
            con.setRequestProperty("Accept", "application/vnd.github+json");
            con.setRequestProperty("User-Agent", "ReberAlarm");
            if (con.getResponseCode() != 200) return -1;
            StringBuilder sb = new StringBuilder();
            try (BufferedReader r = new BufferedReader(
                    new InputStreamReader(con.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line);
            }
            JSONArray arr = new JSONArray(sb.toString());
            Pattern p = Pattern.compile("^reber-alarm-v1\\.0\\.(\\d+)$");
            int max = -1;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o.optBoolean("draft")) continue;
                Matcher m = p.matcher(o.optString("tag_name"));
                if (m.find()) max = Math.max(max, Integer.parseInt(m.group(1)));
            }
            return max;
        } catch (Exception e) {
            return -1;
        } finally {
            if (con != null) con.disconnect();
        }
    }

    /** Arka planda kontrol eder. Yeni sürüm varsa bir kez bildirim gösterir. */
    public static void checkAsync(Context ctx, Callback cb, Runnable done) {
        final Context c = ctx.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                int latest = fetchLatest();
                if (latest > 0 && latest > currentVersion(c)) {
                    String url = urlFor(latest);
                    Prefs p = new Prefs(c);
                    p.setLatest(latest);
                    if (p.getNotified() < latest) {
                        showNotification(c, latest, url);
                        p.setNotified(latest);
                    }
                    if (cb != null) main.post(() -> cb.onUpdate(latest, url));
                }
            } finally {
                if (done != null) done.run();
            }
        }).start();
    }

    private static void showNotification(Context c, int latest, String url) {
        try {
            NotificationManager nm = c.getSystemService(NotificationManager.class);
            if (nm.getNotificationChannel(CHANNEL) == null) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "Güncellemeler",
                        NotificationManager.IMPORTANCE_DEFAULT);
                ch.setDescription("Reber Alarm'ın yeni sürümü çıktığında haber verir");
                nm.createNotificationChannel(ch);
            }
            Intent view = new Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PendingIntent pi = PendingIntent.getActivity(c, 20, view,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_alarm)
                    .setContentTitle("Reber Alarm güncellemesi var")
                    .setContentText("Yeni sürüm hazır. İndirmek için dokun.")
                    .setStyle(new Notification.BigTextStyle().bigText(
                            "Reber Alarm'ın yeni sürümü (" + latest + ") hazır. İndirmek için dokun, "
                                    + "inen dosyayı açıp güncelle. Ayarların ve notların silinmez."))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIF_ID, n);
        } catch (Exception ignored) {
        }
    }
}
