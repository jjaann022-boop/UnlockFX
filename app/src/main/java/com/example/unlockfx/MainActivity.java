package com.example.unlockfx;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.transition.TransitionManager;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.function.IntConsumer;
import com.example.unlockfx.Prefs.N;

public class MainActivity extends Activity {
    private static final int PAGE = 0xFF0F1115, CARD = 0xFF1A1D24, CHIP = 0xFF272B35;
    private static final int ACCENT = 0xFF6C63FF, MUTED = 0xFF9AA0AE, WHITE = 0xFFFFFFFF;

    private LinearLayout form;
    private FrameLayout phone;
    private View marker;
    private EffectView preview, full;
    private Switch enable;
    private TextView permission, alwaysButton;
    private LinearLayout sideCards, centerCards;
    private float dp;
    private boolean applying;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        getWindow().setStatusBarColor(PAGE);
        getWindow().setNavigationBarColor(PAGE);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(PAGE);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        page.setFitsSystemWindows(true);
        root.addView(page);

        TextView title = label(getString(R.string.app_name), 22, WHITE);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setPadding(px(20), px(10), px(20), px(8));
        page.addView(title);

        page.addView(buildPhone(), margins(-1, px(300), 0, 0, 0, 8));

        form = column();
        form.setPadding(px(16), 0, px(16), px(16));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(form);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = new LinearLayout(this);
        TextView test = button("Test", CHIP);
        test.setOnClickListener(v -> full.play(null));
        TextView applyButton = button("Apply", ACCENT);
        applyButton.setTextSize(18);
        applyButton.setOnClickListener(v -> applyEffect());
        LinearLayout.LayoutParams tp = margins(0, px(54), 0, 0, 10, 0);
        tp.weight = 1;
        bottom.addView(test, tp);
        LinearLayout.LayoutParams ap = margins(0, px(54), 0, 0, 0, 0);
        ap.weight = 2;
        bottom.addView(applyButton, ap);
        page.addView(bottom, margins(-1, -2, 16, 8, 16, 12));

        full = new EffectView(this);                 // draws above everything, ignores touch
        root.addView(full, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        buildOptions();
        refresh(false);
    }

    @Override protected void onResume() {
        super.onResume();
        boolean allowed = allowed();
        boolean always = AlwaysOnService.isOn(this);
        alwaysButton.setText(always ? "Always on: active ✓" : "Turn on “Always on”");
        alwaysButton.setBackground(round(always ? 0xFF1F7A55 : ACCENT, 14));
        permission.setVisibility(allowed ? View.GONE : View.VISIBLE);
        enable.setChecked(allowed && Prefs.get(this, N.ENABLED) != 0);
        UnlockService.sync(this);
        if (applying && allowed) {                    // back from the permission screen
            applying = false;
            applyEffect();
        }
    }

    /** Turns the effect on with the current choices, asking for permission first if needed. */
    private void applyEffect() {
        if (!allowed()) {
            applying = true;
            Prefs.set(this, N.ENABLED, 1);
            Toast.makeText(this, R.string.need_permission, Toast.LENGTH_LONG).show();
            askOverlay();
            return;
        }
        Prefs.set(this, N.ENABLED, 1);
        enable.setChecked(true);
        askNotifications();
        UnlockService.sync(this);
        full.play(null);
        Toast.makeText(this, R.string.applied, Toast.LENGTH_SHORT).show();
    }

    /** Either permission is enough to draw the effect. */
    private boolean allowed() {
        return Settings.canDrawOverlays(this) || AlwaysOnService.isOn(this);
    }

    private void explainAlwaysOn() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Always on")
                .setMessage(R.string.always_explain)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Open settings", (d, w) -> {
                    Prefs.set(this, N.ENABLED, 1);
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                }).show();
    }

    private View buildPhone() {
        FrameLayout holder = new FrameLayout(this);
        phone = new FrameLayout(this);
        GradientDrawable screen = round(0xFF05060A, 26);
        screen.setStroke(px(3), 0xFF3A3F4C);
        phone.setBackground(screen);
        phone.setClipToOutline(true);
        preview = new EffectView(this);
        preview.zoom = 0.4f;
        phone.addView(preview, new FrameLayout.LayoutParams(-1, -1));
        marker = new View(this);
        phone.addView(marker);
        phone.setOnClickListener(v -> preview.play(null));
        holder.addView(phone, new FrameLayout.LayoutParams(px(140), -1, Gravity.CENTER_HORIZONTAL));
        phone.addOnLayoutChangeListener((v, l, t, r, btm, ol, ot, or, ob) -> v.post(this::placeMarker));
        return holder;
    }

    /** Shows where the effect will start from. */
    private void placeMarker() {
        int w = phone.getWidth(), h = phone.getHeight();
        if (w == 0) return;
        boolean side = Prefs.get(this, N.SENSOR) == 0;
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(
                side ? px(5) : px(22), side ? px(40) : px(22));
        if (side) {
            p.leftMargin = Prefs.get(this, N.EDGE) == 0 ? 0 : w - px(5);
            p.topMargin = h * Prefs.get(this, N.SIDE_HEIGHT) / 100 - px(20);
        } else {
            p.leftMargin = w * Prefs.get(this, N.CENTER_X) / 100 - px(11);
            p.topMargin = h * Prefs.get(this, N.CENTER_HEIGHT) / 100 - px(11);
        }
        GradientDrawable d = round(0x00000000, 11);
        d.setStroke(px(2), 0x99FFFFFF);
        marker.setBackground(d);
        marker.setLayoutParams(p);
    }

    private void refresh(boolean play) {
        placeMarker();
        preview.load();
        if (play) preview.play(null);
    }

    private void buildOptions() {
        LinearLayout main = card(form, "Unlock effect");
        enable = toggle(main, "Enabled", Prefs.get(this, N.ENABLED) != 0);
        enable.setOnCheckedChangeListener((v, on) -> {
            if (on && !allowed()) {
                v.setChecked(false);
                Prefs.set(this, N.ENABLED, 1);        // turns on once permission is given
                askOverlay();
                return;
            }
            // unchecking above must not undo the request to enable
            if (!on && !allowed()) return;
            Prefs.set(this, N.ENABLED, on ? 1 : 0);
            if (on) askNotifications();
            UnlockService.sync(this);
        });
        permission = button("Allow “Display over other apps”", CHIP);
        permission.setOnClickListener(v -> askOverlay());
        main.addView(permission, margins(-1, px(46), 0, 6, 0, 0));
        alwaysButton = button("Turn on “Always on”", ACCENT);
        alwaysButton.setOnClickListener(v -> explainAlwaysOn());
        main.addView(alwaysButton, margins(-1, px(46), 0, 8, 0, 0));
        main.addView(label("Keeps the effect working after you close the app from recent apps.",
                13, MUTED), margins(-1, -2, 0, 4, 0, 8));
        main.addView(label("The effect plays right after the phone unlocks, whichever way you "
                + "unlock it.", 13, MUTED));

        LinearLayout sensor = card(form, "Sensor style");
        sideCards = column();
        centerCards = column();
        sensor.addView(pills(new String[] {"Side sensor", "In-screen (center)"},
                Prefs.get(this, N.SENSOR), i -> {
                    Prefs.set(this, N.SENSOR, i);
                    TransitionManager.beginDelayedTransition(form);
                    showSensor();
                    refresh(true);
                }));
        form.addView(sideCards);
        form.addView(centerCards);

        effects(card(sideCards, "Side effect"), EffectView.SIDE_EFFECTS, N.SIDE_EFFECT);
        LinearLayout sidePlace = card(sideCards, "Sensor position");
        sidePlace.addView(pills(new String[] {"Left edge", "Right edge"},
                Prefs.get(this, N.EDGE), i -> {
                    Prefs.set(this, N.EDGE, i);
                    refresh(true);
                }));
        slider(sidePlace, "Distance from top", N.SIDE_HEIGHT, 10, 90, "%");

        effects(card(centerCards, "Center effect"), EffectView.CENTER_EFFECTS, N.CENTER_EFFECT);
        LinearLayout centerPlace = card(centerCards, "Effect position");
        slider(centerPlace, "Distance from top", N.CENTER_HEIGHT, 30, 95, "%");
        slider(centerPlace, "Distance from left", N.CENTER_X, 10, 90, "%");
        showSensor();

        LinearLayout look = card(form, "Look");
        colorRow(look, "Main color", N.COLOR);
        colorRow(look, "Second color", N.COLOR2);
        slider(look, "Size", N.SIZE, 50, 180, "%");
        slider(look, "Duration", N.DURATION, 300, 2500, " ms");

        LinearLayout more = card(form, "Behavior");
        slider(more, "Delay after unlock", N.DELAY, 0, 600, " ms");
        Switch haptic = toggle(more, "Vibrate", Prefs.get(this, N.HAPTIC) != 0);
        haptic.setOnCheckedChangeListener((v, on) -> Prefs.set(this, N.HAPTIC, on ? 1 : 0));
        TextView battery = button("Battery settings", CHIP);
        battery.setOnClickListener(v -> startActivity(new Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:" + getPackageName()))));
        more.addView(battery, margins(-1, px(46), 0, 8, 0, 0));
        more.addView(label("If the effect stops after a while, let this app run without "
                + "battery limits.", 13, MUTED));
    }

    private void showSensor() {
        boolean side = Prefs.get(this, N.SENSOR) == 0;
        sideCards.setVisibility(side ? View.VISIBLE : View.GONE);
        centerCards.setVisibility(side ? View.GONE : View.VISIBLE);
    }

    private void askOverlay() {
        startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:" + getPackageName())));
    }

    private void askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    /** Two rows of three choices; tapping one plays it in the preview. */
    private void effects(LinearLayout card, String[] names, N key) {
        TextView[] chips = new TextView[names.length];
        LinearLayout line = null;
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            if (i % 3 == 0) {
                line = new LinearLayout(this);
                card.addView(line);
            }
            TextView chip = button(names[i], Prefs.get(this, key) == i ? ACCENT : CHIP);
            chip.setOnClickListener(v -> {
                Prefs.set(this, key, index);
                for (int k = 0; k < chips.length; k++) {
                    chips[k].setBackground(round(k == index ? ACCENT : CHIP, 14));
                }
                v.setScaleX(0.9f);
                v.setScaleY(0.9f);
                v.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
                refresh(true);
            });
            chips[i] = chip;
            LinearLayout.LayoutParams p = margins(0, px(48), 3, 3, 3, 3);
            p.weight = 1;
            line.addView(chip, p);
        }
    }

    // ---- building blocks ----

    private int px(float v) { return Math.round(v * dp); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    private GradientDrawable round(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radius));
        return d;
    }

    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private TextView button(String s, int color) {
        TextView t = label(s, 14, WHITE);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(round(color, 14));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private LinearLayout card(LinearLayout parent, String heading) {
        LinearLayout card = column();
        card.setBackground(round(CARD, 20));
        card.setPadding(px(16), px(12), px(16), px(14));
        TextView h = label(heading, 13, MUTED);
        h.setPadding(0, 0, 0, px(8));
        card.addView(h);
        parent.addView(card, margins(-1, -2, 0, 10, 0, 0));
        return card;
    }

    /** Segmented control with a sliding highlight. */
    private View pills(String[] names, int current, IntConsumer picked) {
        FrameLayout stack = new FrameLayout(this);
        stack.setBackground(round(CHIP, 14));
        View mark = new View(this);
        mark.setBackground(round(ACCENT, 14));
        stack.addView(mark, new FrameLayout.LayoutParams(0, px(44)));
        LinearLayout line = new LinearLayout(this);
        stack.addView(line, new FrameLayout.LayoutParams(-1, px(44)));
        int[] chosen = {current};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            TextView t = label(names[i], 14, WHITE);
            t.setGravity(Gravity.CENTER);
            t.setOnClickListener(v -> {
                chosen[0] = index;
                mark.animate().translationX(index * stack.getWidth() / names.length)
                        .setDuration(240).start();
                picked.accept(index);
            });
            line.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        }
        stack.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> v.post(() -> {
            int width = v.getWidth() / names.length;
            if (mark.getLayoutParams().width != width) {
                mark.getLayoutParams().width = width;
                mark.requestLayout();
                mark.setTranslationX(chosen[0] * width);
            }
        }));
        return stack;
    }

    private Switch toggle(LinearLayout card, String name, boolean on) {
        Switch s = new Switch(this);
        s.setText(name);
        s.setTextColor(WHITE);
        s.setTextSize(16);
        s.setChecked(on);
        card.addView(s, new LinearLayout.LayoutParams(-1, px(46)));
        return s;
    }

    private void slider(LinearLayout card, String name, N key, int min, int max, String unit) {
        TextView value = label(name + "  " + Prefs.get(this, key) + unit, 15, WHITE);
        value.setPadding(0, px(10), 0, px(4));
        card.addView(value);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(Prefs.get(this, key) - min);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int v, boolean user) {
                if (!user) return;
                Prefs.set(MainActivity.this, key, v + min);
                value.setText(name + "  " + (v + min) + unit);
                placeMarker();
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) { refresh(true); }
        });
        card.addView(bar);
    }

    private void colorRow(LinearLayout card, String name, N key) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.addView(label(name, 15, WHITE), new LinearLayout.LayoutParams(0, -2, 1));
        View dot = new View(this);
        Runnable paint = () -> {
            GradientDrawable d = round(0xFF000000 | Prefs.get(this, key), 18);
            d.setStroke(px(2), MUTED);
            dot.setBackground(d);
        };
        paint.run();
        line.addView(dot, new LinearLayout.LayoutParams(px(36), px(36)));
        line.setOnClickListener(v -> ColorPicker.show(this, name, Prefs.get(this, key), rgb -> {
            Prefs.set(this, key, rgb);
            paint.run();
            refresh(true);
        }));
        card.addView(line, new LinearLayout.LayoutParams(-1, px(46)));
    }
}
