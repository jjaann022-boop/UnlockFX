package com.example.unlockfx;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * "Always on" mode. The system itself keeps an enabled accessibility service connected, so
 * the app does not have to stay open. It asks for no events and cannot read the screen.
 */
public class AlwaysOnService extends AccessibilityService {
    private EffectPlayer player;

    static boolean isOn(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on == null) return false;
        ComponentName mine = new ComponentName(c, AlwaysOnService.class);
        for (String name : on.split(":")) {
            if (mine.equals(ComponentName.unflattenFromString(name))) return true;
        }
        return false;
    }

    @Override protected void onServiceConnected() {
        if (player != null) player.stop();
        player = new EffectPlayer(this, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY);
        player.start();
        // only one of the two services may play, or the effect would run twice
        stopService(new Intent(this, UnlockService.class));
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {}

    @Override public void onInterrupt() {}

    @Override public void onDestroy() {
        if (player != null) player.stop();
        super.onDestroy();
    }
}
