package com.reber.alarm;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final int[] CYCLES = {3, 4, 2};
    private static final String[] CYCLE_LABELS = {
            "24/48  (3 günde bir nöbet)",
            "24/72  (4 günde bir nöbet)",
            "24/24  (2 günde bir nöbet)"
    };
    private static final int[] SNOOZES = {5, 10, 15, 20};
    private static final String[] SNOOZE_LABELS = {"5 dakika", "10 dakika", "15 dakika", "20 dakika"};

    private final Locale tr = new Locale("tr", "TR");

    private Prefs p;
    private TextView tvToday, tvNext, tvNextIn, tvList, tvWarn;
    private Button btnStart, btnTime, btnSkip, btnFix, btnTest;
    private Switch swEnabled;
    private Spinner spCycle, spSnooze;
    private View warnBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        p = new Prefs(this);

        tvToday = findViewById(R.id.tvToday);
        tvNext = findViewById(R.id.tvNext);
        tvNextIn = findViewById(R.id.tvNextIn);
        tvList = findViewById(R.id.tvList);
        tvWarn = findViewById(R.id.tvWarn);
        warnBox = findViewById(R.id.warnBox);
        btnStart = findViewById(R.id.btnStart);
        btnTime = findViewById(R.id.btnTime);
        btnSkip = findViewById(R.id.btnSkip);
        btnFix = findViewById(R.id.btnFix);
        btnTest = findViewById(R.id.btnTest);
        swEnabled = findViewById(R.id.swEnabled);
        spCycle = findViewById(R.id.spCycle);
        spSnooze = findViewById(R.id.spSnooze);

        ArrayAdapter<String> ca = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, CYCLE_LABELS);
        ca.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCycle.setAdapter(ca);
        ArrayAdapter<String> sa = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, SNOOZE_LABELS);
        sa.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spSnooze.setAdapter(sa);

        spCycle.setOnItemSelectedListener(new SimpleSelect(pos -> {
            if (CYCLES[pos] != p.getCycle()) {
                p.setCycle(CYCLES[pos]);
                p.setSkip(null);
                refresh();
            }
        }));
        spSnooze.setOnItemSelectedListener(new SimpleSelect(pos -> {
            if (SNOOZES[pos] != p.getSnooze()) p.setSnooze(SNOOZES[pos]);
        }));

        swEnabled.setOnCheckedChangeListener((b, checked) -> {
            if (checked != p.isEnabled()) {
                p.setEnabled(checked);
                refresh();
            }
        });

        btnStart.setOnClickListener(v -> {
            LocalDate s = p.getStart();
            new DatePickerDialog(this, (dp, y, m, d) -> {
                p.setStart(LocalDate.of(y, m + 1, d));
                p.setSkip(null);
                refresh();
            }, s.getYear(), s.getMonthValue() - 1, s.getDayOfMonth()).show();
        });

        btnTime.setOnClickListener(v -> new TimePickerDialog(this, (tp, h, m) -> {
            p.setTime(h, m);
            refresh();
        }, p.getHour(), p.getMinute(), true).show());

        btnSkip.setOnClickListener(v -> {
            if (p.getSkip() != null) {
                p.setSkip(null);
                toast("Atlama iptal edildi");
            } else {
                LocalDate d = AlarmScheduler.nextShiftDayIgnoringSkip(p, LocalDateTime.now());
                if (d != null) {
                    p.setSkip(d);
                    toast(d.format(DateTimeFormatter.ofPattern("d MMMM", tr)) + " nöbeti atlanacak");
                }
            }
            refresh();
        });

        btnTest.setOnClickListener(v -> {
            Intent i = new Intent(this, AlarmService.class).setAction(AlarmService.ACTION_RING);
            startForegroundService(i);
        });

        btnFix.setOnClickListener(v -> fixNextProblem());

        // Notlar: otomatik kayıt
        EditText etNotes = findViewById(R.id.etNotes);
        etNotes.setText(p.getNotes());
        etNotes.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { p.setNotes(s.toString()); }
        });

        // Sürüm ve güncelleme
        ((TextView) findViewById(R.id.tvVersion)).setText(
                "Reber Alarm " + UpdateChecker.versionName(this)
                        + " (" + UpdateChecker.currentVersion(this) + ")");
        findViewById(R.id.btnUpdate).setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(UpdateChecker.urlFor(p.getLatest()))));
            } catch (Exception ignored) {
            }
        });
        UpdateChecker.checkAsync(this, (latest, url) -> showUpdateBox(), null);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refresh();
    }

    private void refresh() {
        DateTimeFormatter full = DateTimeFormatter.ofPattern("d MMMM yyyy, EEEE", tr);
        DateTimeFormatter shortF = DateTimeFormatter.ofPattern("d MMMM EEEE", tr);

        swEnabled.setChecked(p.isEnabled());
        btnStart.setText(p.getStart().format(full));
        btnTime.setText(String.format(Locale.US, "%02d:%02d", p.getHour(), p.getMinute()));
        for (int i = 0; i < CYCLES.length; i++) if (CYCLES[i] == p.getCycle()) spCycle.setSelection(i);
        for (int i = 0; i < SNOOZES.length; i++) if (SNOOZES[i] == p.getSnooze()) spSnooze.setSelection(i);

        LocalDate today = LocalDate.now();
        boolean todayShift = AlarmScheduler.isShiftDay(p.getStart(), p.getCycle(), today);
        boolean tomorrowShift = AlarmScheduler.isShiftDay(p.getStart(), p.getCycle(), today.plusDays(1));
        if (todayShift) tvToday.setText("Bugün NÖBET günü");
        else if (tomorrowShift) tvToday.setText("Yarın nöbet var");
        else tvToday.setText("Bugün izinlisin");

        LocalDateTime next = AlarmScheduler.schedule(this);
        if (!p.isEnabled()) {
            tvNext.setText("Alarm kapalı");
            tvNextIn.setText("Açmak için yukarıdaki anahtarı kullan");
        } else if (next == null) {
            tvNext.setText("Kurulacak alarm yok");
            tvNextIn.setText("");
        } else {
            tvNext.setText(next.format(DateTimeFormatter.ofPattern("d MMMM EEEE  •  HH:mm", tr)));
            tvNextIn.setText(remaining(Duration.between(LocalDateTime.now(), next)));
        }

        LocalDate skip = p.getSkip();
        if (skip != null) {
            btnSkip.setText("Atlamayı geri al (" + skip.format(DateTimeFormatter.ofPattern("d MMMM", tr)) + ")");
        } else {
            btnSkip.setText("Sıradaki nöbeti atla (izin / rapor)");
        }

        StringBuilder sb = new StringBuilder();
        int found = 0;
        for (int i = 0; i < 120 && found < 10; i++) {
            LocalDate d = today.plusDays(i);
            if (AlarmScheduler.isShiftDay(p.getStart(), p.getCycle(), d)) {
                if (found > 0) sb.append('\n');
                sb.append("•  ").append(d.format(shortF));
                if (i == 0) sb.append("  (bugün)");
                else if (i == 1) sb.append("  (yarın)");
                if (d.equals(skip)) sb.append("  — atlanacak");
                found++;
            }
        }
        tvList.setText(sb.toString());

        updateWarnings();
        showUpdateBox();
    }

    private void showUpdateBox() {
        boolean has = p.getLatest() > UpdateChecker.currentVersion(this);
        findViewById(R.id.updateBox).setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private String remaining(Duration d) {
        long mins = Math.max(0, d.toMinutes());
        long days = mins / (60 * 24);
        long hours = (mins / 60) % 24;
        long m = mins % 60;
        StringBuilder sb = new StringBuilder();
        if (days > 0) sb.append(days).append(" gün ");
        if (hours > 0) sb.append(hours).append(" saat ");
        if (days == 0) sb.append(m).append(" dakika ");
        return sb.append("sonra çalacak").toString().trim();
    }

    /** Eksik izin/ayar varsa ilkini döndürür, yoksa null. */
    private String currentProblem() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        AlarmManager am = getSystemService(AlarmManager.class);
        PowerManager pm = getSystemService(PowerManager.class);
        if (!nm.areNotificationsEnabled()) return "notif";
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) return "exact";
        if (Build.VERSION.SDK_INT >= 34 && !nm.canUseFullScreenIntent()) return "fullscreen";
        if (!pm.isIgnoringBatteryOptimizations(getPackageName())) return "battery";
        return null;
    }

    private void updateWarnings() {
        String prob = currentProblem();
        if (prob == null) {
            warnBox.setVisibility(View.GONE);
            return;
        }
        warnBox.setVisibility(View.VISIBLE);
        switch (prob) {
            case "notif":
                tvWarn.setText("Bildirim izni kapalı. Alarm ekranı görünmeyebilir.");
                btnFix.setText("Bildirimlere izin ver");
                break;
            case "exact":
                tvWarn.setText("Tam zamanlı alarm izni gerekli, yoksa alarm gecikebilir.");
                btnFix.setText("Alarm iznini aç");
                break;
            case "fullscreen":
                tvWarn.setText("Kilit ekranında tam ekran alarm izni kapalı.");
                btnFix.setText("Tam ekran iznini aç");
                break;
            default:
                tvWarn.setText("Pil tasarrufu alarmı geciktirebilir. Reber Alarm'ı kısıtlamadan çıkar.");
                btnFix.setText("Pil kısıtlamasını kaldır");
                break;
        }
    }

    private void fixNextProblem() {
        String prob = currentProblem();
        if (prob == null) return;
        Uri pkg = Uri.parse("package:" + getPackageName());
        Intent i;
        switch (prob) {
            case "notif":
                if (Build.VERSION.SDK_INT >= 33
                        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
                    return;
                }
                i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
                break;
            case "exact":
                i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg);
                break;
            case "fullscreen":
                i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg);
                break;
            default:
                i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg);
                break;
        }
        try {
            startActivity(i);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg));
            } catch (Exception ignored) {
            }
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private interface OnPos { void on(int pos); }

    private static class SimpleSelect implements AdapterView.OnItemSelectedListener {
        private final OnPos cb;
        SimpleSelect(OnPos cb) { this.cb = cb; }
        @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { cb.on(position); }
        @Override public void onNothingSelected(AdapterView<?> parent) { }
    }
}
