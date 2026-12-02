package com.reber.alarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Alarm zamanı geldiğinde çalar. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String a = intent.getAction();
        if (AlarmScheduler.ACTION_FIRE.equals(a) || AlarmScheduler.ACTION_SNOOZE_FIRE.equals(a)) {
            Intent s = new Intent(context, AlarmService.class).setAction(AlarmService.ACTION_RING);
            try {
                context.startForegroundService(s);
            } catch (Exception ignored) {
            }
            if (AlarmScheduler.ACTION_FIRE.equals(a)) {
                // Bir sonraki nöbet için alarmı hemen kur.
                AlarmScheduler.schedule(context);
                // Nöbet günlerinde güncelleme kontrolü de yap.
                final PendingResult pr = goAsync();
                UpdateChecker.checkAsync(context, null, pr::finish);
            }
        }
    }
}
