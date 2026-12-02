package com.reber.alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.widget.Toast;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/** Alarm sesini çalan, titreşimi ve bildirimi yöneten servis. */
public class AlarmService extends Service {

    public static final String ACTION_RING = "com.reber.alarm.RING";
    public static final String ACTION_STOP = "com.reber.alarm.STOP";
    public static final String ACTION_SNOOZE = "com.reber.alarm.SNOOZE";
    public static final String ACTION_CLOSE_UI = "com.reber.alarm.CLOSE_UI";

    private static final String CHANNEL = "reber_alarm_v1";
    private static final int NOTIF_ID = 42;
    private static final long MAX_RING_MS = 10 * 60 * 1000L; // 10 dakika

    private MediaPlayer player;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private boolean ringing = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String a = intent != null ? intent.getAction() : null;
        if (ACTION_STOP.equals(a)) {
            stopAll();
            return START_NOT_STICKY;
        }
        if (ACTION_SNOOZE.equals(a)) {
            AlarmScheduler.scheduleSnooze(this);
            Toast.makeText(this, new Prefs(this).getSnooze() + " dakika ertelendi",
                    Toast.LENGTH_SHORT).show();
            stopAll();
            return START_NOT_STICKY;
        }
        startRinging();
        return START_NOT_STICKY;
    }

    private void ensureChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Nöbet alarmı",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Nöbet günlerinde çalan alarm");
            ch.setSound(null, null); // ses servis tarafından çalınıyor
            ch.enableVibration(false);
            ch.setBypassDnd(true);
            ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(ch);
        }
    }

    private void startRinging() {
        ensureChannel();

        Intent full = new Intent(this, AlarmActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent fullPi = PendingIntent.getActivity(this, 10, full,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stopPi = PendingIntent.getService(this, 11,
                new Intent(this, AlarmService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent snoozePi = PendingIntent.getService(this, 12,
                new Intent(this, AlarmService.class).setAction(ACTION_SNOOZE),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        String now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_alarm)
                .setContentTitle("Reber Alarm • " + now)
                .setContentText("Nöbet zamanı! Kalkma vakti.")
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setFullScreenIntent(fullPi, true)
                .setContentIntent(fullPi)
                .addAction(new Notification.Action.Builder((Icon) null, "Ertele", snoozePi).build())
                .addAction(new Notification.Action.Builder((Icon) null, "Kapat", stopPi).build())
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }

        if (ringing) return;
        ringing = true;

        try {
            PowerManager pm = getSystemService(PowerManager.class);
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ReberAlarm:ring");
            wakeLock.acquire(MAX_RING_MS + 60_000L);
        } catch (Exception ignored) {
        }

        ensureAudible();
        playSound();
        startVibration();

        // Ekran kapalı değilse de alarm ekranını açmayı dene.
        try {
            startActivity(full);
        } catch (Exception ignored) {
        }

        // 10 dakika boyunca kapatılmazsa otomatik ertele.
        handler.postDelayed(() -> {
            AlarmScheduler.scheduleSnooze(this);
            stopAll();
        }, MAX_RING_MS);
    }

    /** Alarm sesi çok kısıksa duyulabilir seviyeye çıkarır. */
    private void ensureAudible() {
        try {
            AudioManager am = getSystemService(AudioManager.class);
            int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
            int cur = am.getStreamVolume(AudioManager.STREAM_ALARM);
            if (cur < max / 2) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, Math.max(1, (int) (max * 0.8)), 0);
            }
        } catch (Exception ignored) {
        }
    }

    private void playSound() {
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        try {
            Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            player = new MediaPlayer();
            player.setAudioAttributes(attrs);
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            if (player != null) {
                try { player.release(); } catch (Exception ignored) { }
                player = null;
            }
            try {
                ringtone = RingtoneManager.getRingtone(this, Settings.System.DEFAULT_RINGTONE_URI);
                if (ringtone != null) {
                    ringtone.setAudioAttributes(attrs);
                    if (Build.VERSION.SDK_INT >= 28) ringtone.setLooping(true);
                    ringtone.play();
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void startVibration() {
        try {
            vibrator = getSystemService(Vibrator.class);
            if (vibrator != null && vibrator.hasVibrator()) {
                AudioAttributes attrs = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM).build();
                vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 1000, 700}, 0), attrs);
            }
        } catch (Exception ignored) {
        }
    }

    private void cleanup() {
        handler.removeCallbacksAndMessages(null);
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) { }
            try { player.release(); } catch (Exception ignored) { }
            player = null;
        }
        if (ringtone != null) {
            try { ringtone.stop(); } catch (Exception ignored) { }
            ringtone = null;
        }
        if (vibrator != null) {
            try { vibrator.cancel(); } catch (Exception ignored) { }
        }
        if (wakeLock != null && wakeLock.isHeld()) {
            try { wakeLock.release(); } catch (Exception ignored) { }
        }
        ringing = false;
    }

    private void stopAll() {
        cleanup();
        sendBroadcast(new Intent(ACTION_CLOSE_UI).setPackage(getPackageName()));
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        cleanup();
        super.onDestroy();
    }
}
