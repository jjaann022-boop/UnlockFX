package com.example.unlockfx;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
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
    private EffectPlayer player;

    static void sync(Context c) {
        Intent i = new Intent(c, UnlockService.class);
        if (Prefs.get(c, N.ENABLED) != 0 && Settings.canDrawOverlays(c) && !AlwaysOnService.isOn(c)) {
            c.startForegroundService(i);
        } else {
            c.stopService(i);
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        player = new EffectPlayer(this, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);
        player.start();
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

    @Override public void onDestroy() {
        player.stop();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
