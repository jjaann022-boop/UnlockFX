package com.example.unlockfx;

import android.content.*;
import android.graphics.PixelFormat;
import android.os.*;
import android.view.WindowManager;
import com.example.unlockfx.Prefs.N;

/** Listens for unlocks and plays the effect over the screen. Shared by both services. */
final class EffectPlayer {
    private final Context context;
    private final WindowManager windows;
    private final int windowType;
    private final Handler main = new Handler(Looper.getMainLooper());
    private EffectView overlay;
    private boolean started;

    private final BroadcastReceiver events = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            main.removeCallbacksAndMessages(null);
            if (!Intent.ACTION_USER_PRESENT.equals(i.getAction())) {
                remove();                    // the screen went off
            } else if (Prefs.get(c, N.ENABLED) != 0) {
                main.postDelayed(EffectPlayer.this::show, Prefs.get(c, N.DELAY));
            }
        }
    };

    EffectPlayer(Context context, int windowType) {
        this.context = context;
        this.windows = context.getSystemService(WindowManager.class);
        this.windowType = windowType;
    }

    void start() {
        if (started) return;
        IntentFilter filter = new IntentFilter(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        context.registerReceiver(events, filter);
        started = true;
    }

    void stop() {
        if (!started) return;
        started = false;
        main.removeCallbacksAndMessages(null);
        context.unregisterReceiver(events);
        remove();
    }

    private void show() {
        remove();
        EffectView view = new EffectView(context);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT);
        // Android 12+ only lets touches pass through app overlays that are not fully opaque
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
        if (Prefs.get(context, N.HAPTIC) != 0) vibrate();
        view.play(this::remove);
    }

    private void vibrate() {
        Vibrator v = context.getSystemService(Vibrator.class);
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
}
