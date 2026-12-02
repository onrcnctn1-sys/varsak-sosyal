package com.reber.alarm;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Kilit ekranının üstünde açılan tam ekran alarm. */
public class AlarmActivity extends Activity {

    private final BroadcastReceiver closeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            finish();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_alarm);

        Locale tr = new Locale("tr", "TR");
        ((TextView) findViewById(R.id.tvClock)).setText(
                LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        ((TextView) findViewById(R.id.tvDate)).setText(
                LocalDate.now().format(DateTimeFormatter.ofPattern("d MMMM EEEE", tr)));

        Button snooze = findViewById(R.id.btnSnooze);
        snooze.setText("ERTELE (" + new Prefs(this).getSnooze() + " dk)");
        snooze.setOnClickListener(v -> send(AlarmService.ACTION_SNOOZE));
        findViewById(R.id.btnStop).setOnClickListener(v -> send(AlarmService.ACTION_STOP));

        IntentFilter f = new IntentFilter(AlarmService.ACTION_CLOSE_UI);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(closeReceiver, f, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(closeReceiver, f);
        }
    }

    private void send(String action) {
        try {
            startService(new Intent(this, AlarmService.class).setAction(action));
        } catch (Exception ignored) {
        }
        finish();
    }

    @Override
    public void onBackPressed() {
        // Yanlışlıkla kapanmasın diye geri tuşu devre dışı.
    }

    @Override
    protected void onDestroy() {
        try {
            unregisterReceiver(closeReceiver);
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }
}
