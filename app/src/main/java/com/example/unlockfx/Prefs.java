package com.example.unlockfx;

import android.content.Context;
import android.content.SharedPreferences;

/** Settings. Each sensor type keeps its own effect, so switching does not lose a choice. */
final class Prefs {
    enum N {
        ENABLED(0), SENSOR(0), EDGE(1), SIDE_HEIGHT(38), CENTER_X(50), CENTER_HEIGHT(80),
        SIDE_EFFECT(0), CENTER_EFFECT(0), COLOR(0x6CF0FF), COLOR2(0x8B5CFF),
        SIZE(100), DURATION(900), DELAY(0), HAPTIC(1);

        final int fallback;
        N(int fallback) { this.fallback = fallback; }
    }

    static SharedPreferences of(Context c) {
        return c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }
    static int get(Context c, N n) { return of(c).getInt(n.name(), n.fallback); }
    static void set(Context c, N n, int v) { of(c).edit().putInt(n.name(), v).apply(); }
}
