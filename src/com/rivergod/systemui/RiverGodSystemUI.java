/*
 * RiverGod OS - RiverGod SystemUI
 * Статусбар + Шторка уведомлений + Quick Settings
 */
package com.rivergod.systemui;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.BatteryManager;
import android.os.IBinder;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import com.rivergod.settings.godmode.GodModeManager;

public class RiverGodSystemUI extends Service {

    private WindowManager mWindowManager;
    private View mStatusBarView;
    private View mShadeView;
    private boolean mShadeOpen = false;
    private BroadcastReceiver mSystemReceiver;

    private TextView mClockText;
    private TextView mBatteryText;

    @Override
    public void onCreate() {
        super.onCreate();
        mWindowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        setupStatusBar();
        registerSystemReceiver();
    }

    // ── Статусбар ─────────────────────────────────────────────────────────────

    private void setupStatusBar() {
        mStatusBarView = LayoutInflater.from(this)
                .inflate(R.layout.rivergod_statusbar, null);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            getStatusBarHeight(),
            WindowManager.LayoutParams.TYPE_STATUS_BAR,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP;
        mWindowManager.addView(mStatusBarView, params);

        mClockText   = mStatusBarView.findViewById(R.id.clock);
        mBatteryText = mStatusBarView.findViewById(R.id.battery);

        updateClock();

        mStatusBarView.setOnTouchListener(new SwipeDownDetector() {
            @Override
            public void onSwipeDown() { openShade(); }
        });
    }

    private void updateClock() {
        if (mClockText == null) return;
        mClockText.setText(
            new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date()));
    }

    private void updateBattery(int level, boolean charging) {
        if (mBatteryText == null) return;
        mBatteryText.setText((charging ? "⚡" : "🔋") + level + "%");
        mBatteryText.setTextColor(level < 20 ? Color.parseColor("#FF4444") : Color.WHITE);
    }

    // ── Шторка ───────────────────────────────────────────────────────────────

    private void openShade() {
        if (mShadeOpen) return;
        mShadeOpen = true;

        mShadeView = LayoutInflater.from(this)
                .inflate(R.layout.rivergod_notification_shade, null);

        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_STATUS_BAR_PANEL,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP;

        mShadeView.setTranslationY(-2000f);
        mWindowManager.addView(mShadeView, params);
        mShadeView.animate()
            .translationY(0)
            .setDuration(280)
            .setInterpolator(new android.view.animation.DecelerateInterpolator())
            .start();

        setupQuickSettings();

        // Закрытие по свайпу вверх или нажатию на handle
        View handle = mShadeView.findViewById(R.id.shade_close_handle);
        if (handle != null) handle.setOnClickListener(v -> closeShade());

        mShadeView.setOnTouchListener(new SwipeUpDetector() {
            @Override
            public void onSwipeUp() { closeShade(); }
        });
    }

    private void closeShade() {
        if (!mShadeOpen || mShadeView == null) return;
        mShadeView.animate()
            .translationY(-mShadeView.getHeight())
            .setDuration(220)
            .setInterpolator(new android.view.animation.AccelerateInterpolator())
            .withEndAction(() -> {
                if (mShadeView != null) {
                    mWindowManager.removeView(mShadeView);
                    mShadeView = null;
                }
                mShadeOpen = false;
            }).start();
    }

    // ── Quick Settings ────────────────────────────────────────────────────────

    private void setupQuickSettings() {
        if (mShadeView == null) return;
        LinearLayout grid = mShadeView.findViewById(R.id.qs_grid);
        if (grid == null) return;

        addQsTile(grid, "Wi-Fi",        R.drawable.ic_qs_wifi,      this::toggleWifi);
        addQsTile(grid, "Bluetooth",    R.drawable.ic_qs_bluetooth, this::toggleBluetooth);
        addQsTile(grid, "Авиарежим",    R.drawable.ic_qs_airplane,  this::toggleAirplane);
        addQsTile(grid, "Не беспокоить",R.drawable.ic_qs_dnd,       this::toggleDnd);
        addQsTile(grid, "Фонарик",      R.drawable.ic_qs_torch,     this::toggleTorch);
        addQsTile(grid, "Авторотация",  R.drawable.ic_qs_rotate,    this::toggleRotation);
        addGodModeTile(grid);
        addQsTile(grid, "Настройки",    R.drawable.ic_qs_settings,  () -> {
            Intent intent = new Intent();
            intent.setClassName("com.rivergod.settings",
                "com.rivergod.settings.RiverGodSettingsActivity");
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            closeShade();
        });
    }

    private void addQsTile(LinearLayout parent, String label, int iconRes, Runnable action) {
        View tile = LayoutInflater.from(this).inflate(R.layout.qs_tile, parent, false);
        ImageView icon = tile.findViewById(R.id.tile_icon);
        TextView lbl  = tile.findViewById(R.id.tile_label);
        if (icon != null) icon.setImageResource(iconRes);
        if (lbl != null) lbl.setText(label);
        tile.setOnClickListener(v -> {
            action.run();
            tile.animate().scaleX(0.88f).scaleY(0.88f).setDuration(70)
                .withEndAction(() -> tile.animate().scaleX(1f).scaleY(1f).setDuration(70).start())
                .start();
        });
        parent.addView(tile);
    }

    private void addGodModeTile(LinearLayout parent) {
        View tile = LayoutInflater.from(this).inflate(R.layout.qs_tile_godmode, parent, false);
        TextView label = tile.findViewById(R.id.tile_label);
        TextView freq  = tile.findViewById(R.id.god_freq);
        GodModeManager gm = new GodModeManager(this);
        refreshGodTile(tile, label, freq, gm.isEnabled());
        tile.setOnClickListener(v -> {
            boolean now = gm.isEnabled();
            new Thread(() -> {
                GodModeManager.GodModeResult r = now ? gm.disable() : gm.enable();
                runOnUiThread(() -> refreshGodTile(tile, label, freq, !now));
            }).start();
        });
        parent.addView(tile);
    }

    private void refreshGodTile(View tile, TextView label, TextView freq, boolean active) {
        if (active) {
            if (label != null) { label.setText("⚡ God Mode"); label.setTextColor(Color.parseColor("#FFD700")); }
            if (freq  != null) freq.setText("CPU: Max | GPU: Max");
            tile.setBackgroundColor(Color.parseColor("#1A2500"));
        } else {
            if (label != null) { label.setText("God Mode"); label.setTextColor(Color.parseColor("#8B949E")); }
            if (freq  != null) freq.setText("Нажми для активации");
            tile.setBackgroundColor(Color.parseColor("#161B22"));
        }
    }

    // ── QS Actions ────────────────────────────────────────────────────────────

    private void toggleWifi() {
        android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager)
            getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        if (wm != null) wm.setWifiEnabled(!wm.isWifiEnabled());
    }

    private void toggleBluetooth() {
        android.bluetooth.BluetoothAdapter bt = android.bluetooth.BluetoothAdapter.getDefaultAdapter();
        if (bt != null) {
            if (bt.isEnabled()) bt.disable(); else bt.enable();
        }
    }

    private void toggleAirplane() {
        int cur = android.provider.Settings.Global.getInt(
            getContentResolver(), android.provider.Settings.Global.AIRPLANE_MODE_ON, 0);
        android.provider.Settings.Global.putInt(
            getContentResolver(), android.provider.Settings.Global.AIRPLANE_MODE_ON, cur == 0 ? 1 : 0);
        sendBroadcast(new Intent(Intent.ACTION_AIRPLANE_MODE_CHANGED));
    }

    private void toggleDnd() {
        android.app.NotificationManager nm =
            (android.app.NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && nm.isNotificationPolicyAccessGranted()) {
            int cur = nm.getCurrentInterruptionFilter();
            nm.setInterruptionFilter(cur == android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                ? android.app.NotificationManager.INTERRUPTION_FILTER_NONE
                : android.app.NotificationManager.INTERRUPTION_FILTER_ALL);
        }
    }

    private void toggleTorch() {
        android.hardware.camera2.CameraManager cm =
            (android.hardware.camera2.CameraManager) getSystemService(Context.CAMERA_SERVICE);
        if (cm == null) return;
        try {
            String[] ids = cm.getCameraIdList();
            if (ids.length > 0) cm.setTorchMode(ids[0], true);
        } catch (android.hardware.camera2.CameraAccessException e) {
            android.util.Log.e("RGSystemUI", "Torch error: " + e.getMessage());
        }
    }

    private void toggleRotation() {
        int cur = android.provider.Settings.System.getInt(
            getContentResolver(), android.provider.Settings.System.ACCELEROMETER_ROTATION, 0);
        android.provider.Settings.System.putInt(
            getContentResolver(), android.provider.Settings.System.ACCELEROMETER_ROTATION, cur == 0 ? 1 : 0);
    }

    // ── BroadcastReceiver ─────────────────────────────────────────────────────

    private void registerSystemReceiver() {
        mSystemReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getAction();
                if (action == null) return;
                switch (action) {
                    case Intent.ACTION_TIME_TICK:
                    case Intent.ACTION_TIME_CHANGED:
                        updateClock();
                        break;
                    case Intent.ACTION_BATTERY_CHANGED:
                        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
                        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
                        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING
                                        || status == BatteryManager.BATTERY_STATUS_FULL;
                        int pct = scale > 0 ? level * 100 / scale : 0;
                        updateBattery(pct, charging);
                        break;
                }
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        registerReceiver(mSystemReceiver, filter);
    }

    // ── Утилиты ──────────────────────────────────────────────────────────────

    private int getStatusBarHeight() {
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : (int)(24 * getResources().getDisplayMetrics().density);
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        // Правильный unregister — не null
        if (mSystemReceiver != null) {
            unregisterReceiver(mSystemReceiver);
            mSystemReceiver = null;
        }
        if (mStatusBarView != null) { mWindowManager.removeView(mStatusBarView); mStatusBarView = null; }
        if (mShadeOpen && mShadeView != null) { mWindowManager.removeView(mShadeView); mShadeView = null; }
    }

    // ── Детектор свайпов ─────────────────────────────────────────────────────

    private abstract static class SwipeDownDetector implements View.OnTouchListener {
        private float startY;
        public abstract void onSwipeDown();
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { startY = e.getRawY(); return true; }
            if (e.getAction() == MotionEvent.ACTION_UP && e.getRawY() - startY > 80) { onSwipeDown(); return true; }
            return false;
        }
    }

    private abstract static class SwipeUpDetector implements View.OnTouchListener {
        private float startY;
        public abstract void onSwipeUp();
        @Override
        public boolean onTouch(View v, MotionEvent e) {
            if (e.getAction() == MotionEvent.ACTION_DOWN) { startY = e.getRawY(); return true; }
            if (e.getAction() == MotionEvent.ACTION_UP && startY - e.getRawY() > 80) { onSwipeUp(); return true; }
            return false;
        }
    }
}
