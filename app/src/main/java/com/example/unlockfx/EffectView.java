package com.example.unlockfx;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;
import java.util.Random;
import com.example.unlockfx.Prefs.N;

/** Draws one run of the chosen effect. Used by both the overlay and the preview. */
class EffectView extends View {
    static final String[] SIDE_EFFECTS =
            {"Wave", "Light beam", "Comets", "Sparks", "Rings", "Aurora"};
    static final String[] CENTER_EFFECTS =
            {"Ripple", "Fingerprint", "Burst", "Glow", "Orbit", "Spiral"};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    private final float[] seeds = new float[240];
    private ValueAnimator animator;
    private float t = -1;                    // 0..1 while playing, -1 when idle
    private boolean side;
    private int effect, color, color2;
    private float size, edge, sideY, cx, cy;
    /** The preview is much smaller than the screen, so everything is drawn smaller. */
    float zoom = 1f;

    EffectView(Context c) {
        super(c);
        Random random = new Random(7);
        for (int i = 0; i < seeds.length; i++) seeds[i] = random.nextFloat();
        load();
    }

    void load() {
        Context c = getContext();
        side = Prefs.get(c, N.SENSOR) == 0;
        effect = Prefs.get(c, side ? N.SIDE_EFFECT : N.CENTER_EFFECT);
        color = 0xFF000000 | Prefs.get(c, N.COLOR);
        color2 = 0xFF000000 | Prefs.get(c, N.COLOR2);
        size = Prefs.get(c, N.SIZE) / 100f;
        edge = Prefs.get(c, N.EDGE);         // 0 left, 1 right
        sideY = Prefs.get(c, N.SIDE_HEIGHT) / 100f;
        cx = Prefs.get(c, N.CENTER_X) / 100f;
        cy = Prefs.get(c, N.CENTER_HEIGHT) / 100f;
        invalidate();
    }

    void play(Runnable end) {
        load();
        if (animator != null) animator.cancel();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(Prefs.get(getContext(), N.DURATION));
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> {
            t = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override public void onAnimationCancel(Animator a) { cancelled = true; }
            @Override public void onAnimationEnd(Animator a) {
                if (cancelled) return;
                t = -1;
                invalidate();
                if (end != null) end.run();
            }
        });
        animator.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    private static int alpha(int color, float a) {
        int v = Math.round(255 * Math.max(0f, Math.min(1f, a)));
        return (color & 0x00FFFFFF) | (v << 24);
    }

    private static float out(float x) { return 1 - (1 - x) * (1 - x) * (1 - x); }

    private void glow(Canvas canvas, float x, float y, float r, int c, float a) {
        if (r <= 0) return;
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(x, y, r,
                new int[] {alpha(c, a), alpha(c, a * 0.45f), alpha(c, 0)},
                new float[] {0f, 0.4f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(x, y, r, paint);
        paint.setShader(null);
    }

    private void stroke(int c, float a, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(width);
        paint.setColor(alpha(c, a));
    }

    private void dot(Canvas canvas, float x, float y, float r, int c, float a) {
        glow(canvas, x, y, r * 3.5f, c, a * 0.5f);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(c, a));
        canvas.drawCircle(x, y, r, paint);
    }

    @Override protected void onDraw(Canvas canvas) {
        if (t < 0) return;
        float unit = dp * size * zoom;
        float fade = t < 0.7f ? 1f : (1f - t) / 0.3f;
        float grow = out(t);
        if (side) {
            float x = edge == 0 ? 0 : getWidth();
            drawSide(canvas, x, getHeight() * sideY, edge == 0 ? 1 : -1, unit, grow, fade);
        } else {
            drawCenter(canvas, getWidth() * cx, getHeight() * cy, unit, grow, fade);
        }
    }

    /** `in` is the direction from the edge into the screen. */
    private void drawSide(Canvas canvas, float x, float y, int in, float u, float grow, float fade) {
        float h = getHeight();
        switch (effect) {
            case 0:   // soft waves bulging out of the edge
                glow(canvas, x, y, 150 * u * (0.4f + grow), color, 0.75f * fade);
                for (int i = 0; i < 3; i++) {
                    float p = out(Math.max(0, Math.min(1, t * 1.4f - i * 0.18f)));
                    if (p <= 0) continue;
                    float rx = 190 * u * p, ry = 300 * u * p;
                    stroke(i == 1 ? color2 : color, (1 - p) * 0.9f, (10 - 2 * i) * u);
                    canvas.drawOval(x - rx, y - ry, x + rx, y + ry, paint);
                }
                break;
            case 1: { // a bar of light that stretches along the edge
                float half = h * 0.6f * grow;
                for (int i = 4; i >= 1; i--) {
                    stroke(i > 2 ? color2 : color, fade * 0.8f / i, i * i * 3 * u);
                    canvas.drawLine(x, y - half, x, y + half, paint);
                }
                stroke(Color.WHITE, fade, 3 * u);
                canvas.drawLine(x, y - half * 0.7f, x, y + half * 0.7f, paint);
                glow(canvas, x, y, 120 * u, color, 0.8f * (1 - t));
                break;
            }
            case 2:   // two comets racing up and down the edge
                for (int way = -1; way <= 1; way += 2) {
                    for (int i = 18; i >= 0; i--) {
                        float p = out(Math.max(0, t - i * 0.012f));
                        float py = y + way * h * 0.75f * p;
                        dot(canvas, x + in * 5 * u, py, (7 - i * 0.32f) * u,
                                way < 0 ? color : color2, fade * (1 - i / 20f));
                    }
                }
                glow(canvas, x, y, 100 * u, Color.WHITE, 0.6f * (1 - grow));
                break;
            case 3:   // sparks flying into the screen
                glow(canvas, x, y, 110 * u, color, 1 - t);
                for (int i = 0; i < 60; i++) {
                    double a = (seeds[i] - 0.5) * Math.PI * 0.95;
                    float reach = (60 + 240 * seeds[i + 60]) * u * grow;
                    float px = x + in * (float) Math.cos(a) * reach;
                    float py = y + (float) Math.sin(a) * reach + 60 * u * t * t;
                    dot(canvas, px, py, (1.2f + 3 * seeds[i + 120]) * u * (1 - t * 0.6f),
                            i % 2 == 0 ? color : color2, fade);
                }
                break;
            case 4:   // clean rings
                for (int i = 0; i < 5; i++) {
                    float p = out(Math.max(0, Math.min(1, t * 1.5f - i * 0.12f)));
                    if (p <= 0) continue;
                    stroke(i % 2 == 0 ? color : color2, 1 - p, 3.5f * u);
                    canvas.drawCircle(x, y, 260 * u * p, paint);
                }
                dot(canvas, x, y, 14 * u * (1 - t), Color.WHITE, fade);
                break;
            default:  // drifting clouds of color along the edge
                for (int i = 0; i < 14; i++) {
                    float spread = (seeds[i] - 0.5f) * h * 0.9f * grow;
                    float drift = (float) Math.sin(t * 6 + i) * 24 * u;
                    glow(canvas, x + in * seeds[i + 20] * 30 * u + in * drift * 0.4f, y + spread + drift,
                            (55 + 70 * seeds[i + 40]) * u, i % 2 == 0 ? color : color2,
                            0.55f * (float) Math.sin(Math.PI * t));
                }
        }
    }

    private void drawCenter(Canvas canvas, float x, float y, float u, float grow, float fade) {
        float press = (float) Math.sin(Math.PI * Math.min(1, t * 1.6f));
        switch (effect) {
            case 0:   // water ripple
                glow(canvas, x, y, 90 * u, color, 0.85f * (1 - t));
                for (int i = 0; i < 4; i++) {
                    float p = out(Math.max(0, Math.min(1, t * 1.45f - i * 0.15f)));
                    if (p <= 0) continue;
                    stroke(i % 2 == 0 ? color : color2, 1 - p, (6 - i) * u);
                    canvas.drawCircle(x, y, 30 * u + 240 * u * p, paint);
                }
                break;
            case 1:   // print-like arcs that draw themselves, then spread
                glow(canvas, x, y, 100 * u, color2, 0.7f * press);
                for (int i = 0; i < 7; i++) {
                    float r = (9 + i * 7) * u * (1 + 0.5f * Math.max(0, t - 0.6f));
                    float sweep = 300 * Math.max(0, Math.min(1, t * 2.4f - i * 0.12f));
                    stroke(i % 2 == 0 ? color : color2, fade, 3 * u);
                    canvas.drawArc(x - r, y - r * 1.2f, x + r, y + r * 1.2f,
                            seeds[i] * 360, sweep, false, paint);
                }
                if (t > 0.45f) {
                    float p = (t - 0.45f) / 0.55f;
                    stroke(color, 1 - p, 3 * u);
                    canvas.drawCircle(x, y, 60 * u + 200 * u * out(p), paint);
                }
                break;
            case 2:   // particles exploding outwards
                glow(canvas, x, y, 130 * u * grow, Color.WHITE, 0.7f * (1 - t) * (1 - t));
                for (int i = 0; i < 80; i++) {
                    double a = seeds[i] * Math.PI * 2;
                    float reach = (50 + 210 * seeds[i + 80]) * u * grow;
                    dot(canvas, x + (float) Math.cos(a) * reach, y + (float) Math.sin(a) * reach,
                            (1 + 3.2f * seeds[i + 160]) * u * (1 - t * 0.7f),
                            i % 2 == 0 ? color : color2, fade);
                }
                break;
            case 3:   // one soft pulse of light
                glow(canvas, x, y, 280 * u * grow, color2, 0.7f * (1 - t));
                glow(canvas, x, y, 150 * u * (0.3f + press), color, 0.9f * press);
                glow(canvas, x, y, 55 * u, Color.WHITE, 0.8f * press);
                break;
            case 4:   // satellites circling the sensor
                for (int ring = 0; ring < 2; ring++) {
                    float r = (46 + ring * 30) * u * (0.5f + grow * 0.8f);
                    stroke(ring == 0 ? color : color2, 0.35f * fade, 1.5f * u);
                    canvas.drawCircle(x, y, r, paint);
                    for (int i = 0; i < 3; i++) {
                        for (int tail = 0; tail < 8; tail++) {
                            double a = i * Math.PI * 2 / 3
                                    + (ring == 0 ? 1 : -1) * (grow * 7 - tail * 0.09);
                            dot(canvas, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r,
                                    (5 - tail * 0.5f) * u, ring == 0 ? color : color2,
                                    fade * (1 - tail / 9f));
                        }
                    }
                }
                glow(canvas, x, y, 60 * u, color, press);
                break;
            default:  // spiral galaxy
                glow(canvas, x, y, 80 * u, color, 0.8f * press);
                for (int i = 0; i < 90; i++) {
                    float k = i / 90f;
                    double a = k * Math.PI * 7 + grow * 5;
                    float r = 230 * u * k * grow;
                    dot(canvas, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r,
                            (1.2f + 3 * (1 - k)) * u, i % 2 == 0 ? color : color2, fade);
                }
        }
    }
}
