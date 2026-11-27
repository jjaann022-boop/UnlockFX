package com.example.unlockfx;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.os.*;
import android.provider.Settings;
import android.view.WindowManager;
import com.example.unlockfx.Prefs.N;

/**
 * Waits for "the phone was unlocked" and plays the effect over the screen. Android does not
 * tell apps when the fingerprint sensor is touched, so this is the earliest moment available.
 */
public class UnlockService extends Service {
    private static final String CHANNEL = "unlock";
    private final Handler main = new Handler(Looper.getMainLooper());
    private WindowManager windows;
    private EffectView overlay;

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            main.removeCallbacksAndMessages(null);
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) {
                main.postDelayed(UnlockService.this::show, Prefs.get(c, N.DELAY));
            } else {
                remove();                    // the screen went off
            }
        }
    };

    static void sync(Context c) {
        Intent i = new Intent(c, UnlockService.class);
        if (Prefs.get(c, N.ENABLED) != 0 && Settings.canDrawOverlays(c)) {
            c.startForegroundService(i);
        } else {
            c.stopService(i);
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        windows = getSystemService(WindowManager.class);
        IntentFilter filter = new IntentFilter(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        registerReceiver(events, filter);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager notes = getSystemService(NotificationManager.class);
        notes.createNotificationChannel(new NotificationChannel(CHANNEL,
                getString(R.string.channel), NotificationManager.IMPORTANCE_MIN));
        Notification note = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(getString(R.string.running))
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .setOngoing(true)
                .build();
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, note, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        } else {
            startForeground(1, note);
        }
        return START_STICKY;
    }

    private void show() {
        remove();
        if (!Settings.canDrawOverlays(this)) return;
        EffectView view = new EffectView(this);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        // Android 12+ only lets touches pass through overlays that are not fully opaque
        p.alpha = 0.8f;
        if (Build.VERSION.SDK_INT >= 28) {
            p.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }
        if (Build.VERSION.SDK_INT >= 30) p.setFitInsetsTypes(0);   // cover the system bars too
        try {
            windows.addView(view, p);
        } catch (RuntimeException e) {
            return;                          // permission was just removed
        }
        overlay = view;
        if (Prefs.get(this, N.HAPTIC) != 0) vibrate();
        view.play(this::remove);
    }

    private void vibrate() {
        Vibrator v = getSystemService(Vibrator.class);
        if (v != null && v.hasVibrator()) {
            v.vibrate(VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE));
        }
    }

    private void remove() {
        if (overlay == null) return;
        EffectView old = overlay;
        overlay = null;
        if (old.isAttachedToWindow() || old.getParent() != null) windows.removeView(old);
    }

    @Override public void onDestroy() {
        main.removeCallbacksAndMessages(null);
        unregisterReceiver(events);
        remove();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
