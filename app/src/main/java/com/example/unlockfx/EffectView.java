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
    // the first six of each keep their places so saved choices stay the same
    static final String[] SIDE_EFFECTS =
            {"Wave", "Light beam", "Comets", "Sparks", "Rings", "Aurora",
             "Lightning", "Hearts", "Stars", "Fireworks", "Bubbles", "Confetti", "Petals",
             "Rainbow", "Equalizer", "Laser", "Neon frame", "Ribbons", "Heartbeat", "Code rain",
             "Liquid"};
    static final String[] CENTER_EFFECTS =
            {"Ripple", "Fingerprint", "Burst", "Glow", "Orbit", "Spiral",
             "Lightning", "Hearts", "Stars", "Fireworks", "Bubbles", "Confetti", "Petals",
             "Rainbow", "Hexagons", "Sonar", "Sunburst", "Helix", "Shockwave", "Vortex",
             "Liquid"};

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
            case 5:   // drifting clouds of color along the edge
                for (int i = 0; i < 14; i++) {
                    float spread = (seeds[i] - 0.5f) * h * 0.9f * grow;
                    float drift = (float) Math.sin(t * 6 + i) * 24 * u;
                    glow(canvas, x + in * seeds[i + 20] * 30 * u + in * drift * 0.4f, y + spread + drift,
                            (55 + 70 * seeds[i + 40]) * u, i % 2 == 0 ? color : color2,
                            0.55f * (float) Math.sin(Math.PI * t));
                }
                break;
            case 14:  // equalizer bars along the edge
                for (int i = -14; i <= 14; i++) {
                    float near = 1 - Math.abs(i) / 16f;
                    float beat = 0.35f + 0.65f * Math.abs((float) Math.sin(t * 14 + seeds[i + 20] * 6));
                    float len = 130 * u * near * beat * (float) Math.sin(Math.PI * t);
                    stroke(mix(Math.abs(i) / 14f), fade, 6 * u);
                    canvas.drawLine(x, y + i * 11 * u, x + in * len, y + i * 11 * u, paint);
                }
                break;
            case 15: { // a beam that shoots across and splits along the edge
                float reach = getWidth() * out(Math.min(1, t * 2));
                for (int i = 3; i >= 1; i--) {
                    stroke(color, fade / i, i * i * 2.5f * u);
                    canvas.drawLine(x, y, x + in * reach, y, paint);
                    stroke(color2, fade / i, i * i * 1.5f * u);
                    canvas.drawLine(x + in * 3 * u, y - h * 0.4f * grow,
                            x + in * 3 * u, y + h * 0.4f * grow, paint);
                }
                stroke(Color.WHITE, fade, 2 * u);
                canvas.drawLine(x, y, x + in * reach, y, paint);
                dot(canvas, x + in * reach, y, 8 * u, Color.WHITE, 1 - t);
                break;
            }
            case 16: { // light runs from the sensor around the whole screen
                Path frame = new Path();
                float m = 5 * u;
                frame.addRoundRect(m, m, getWidth() - m, h - m, 34 * u, 34 * u, Path.Direction.CW);
                PathMeasure measure = new PathMeasure(frame, true);
                float total = measure.getLength();
                float start = nearest(measure, x, y);
                for (int way = -1; way <= 1; way += 2) {
                    Path part = new Path();
                    float length = total / 2 * grow;
                    segment(measure, part, way > 0 ? start : start - length, length);
                    for (int i = 3; i >= 1; i--) {
                        stroke(way > 0 ? color : color2, fade / i, i * i * 1.6f * u);
                        canvas.drawPath(part, paint);
                    }
                }
                glow(canvas, x, y, 90 * u, Color.WHITE, 0.7f * (1 - t));
                break;
            }
            case 17:  // silk ribbons waving out of the edge
                for (int r = 0; r < 5; r++) {
                    Path ribbon = new Path();
                    for (int i = 0; i <= 40; i++) {
                        float k = i / 40f;
                        float px = x + in * 230 * u * k * grow;
                        float py = y + (r - 2) * 55 * u * k
                                + (float) Math.sin(k * 8 - t * 12 + r) * 26 * u * k;
                        if (i == 0) ribbon.moveTo(px, py);
                        else ribbon.lineTo(px, py);
                    }
                    stroke(mix(r / 4f), fade * 0.85f, (6 - Math.abs(r - 2)) * u);
                    canvas.drawPath(ribbon, paint);
                }
                break;
            case 18: { // a heartbeat line running along the edge
                Path beat = new Path();
                float span = h * 0.7f * grow;
                for (int i = -60; i <= 60; i++) {
                    float k = i / 60f;
                    float spike = (float) (Math.exp(-k * k * 90) - 0.5 * Math.exp(-(k - 0.18) * (k - 0.18) * 300)
                            - 0.4 * Math.exp(-(k + 0.17) * (k + 0.17) * 300));
                    float px = x + in * (8 * u + spike * 110 * u * (float) Math.sin(Math.PI * t));
                    if (i == -60) beat.moveTo(px, y + k * span);
                    else beat.lineTo(px, y + k * span);
                }
                for (int i = 3; i >= 1; i--) {
                    stroke(color, fade / i, i * i * 1.5f * u);
                    canvas.drawPath(beat, paint);
                }
                break;
            }
            case 19:  // columns of glyphs falling beside the edge
                paint.setStyle(Paint.Style.FILL);
                paint.setTypeface(Typeface.MONOSPACE);
                paint.setTextSize(15 * u);
                for (int col = 0; col < 8; col++) {
                    float head = y - 220 * u + (380 + 200 * seeds[col]) * u * t;
                    for (int i = 0; i < 12; i++) {
                        paint.setColor(alpha(i == 0 ? Color.WHITE : color, fade * (1 - i / 12f)));
                        String glyph = String.valueOf((char) ('0' + (int) (seeds[col * 12 + i] * 42)));
                        canvas.drawText(glyph, x + in * (10 + col * 18) * u - 4 * u,
                                head - i * 16 * u, paint);
                    }
                }
                break;
            case 20:
                liquid(canvas, x, y, in, u);
                break;
            default:  // effects shared with the center style, fanned into the screen
                shared(canvas, effect, x, y, in > 0 ? -Math.PI / 2 : Math.PI / 2, Math.PI, u, grow, fade);
        }
    }

    private Liquid liquid;
    private Bitmap liquidImage;
    private int liquidSide = 2;

    private void liquid(Canvas canvas, float x, float y, int inward, float u) {
        if (liquid == null || liquidSide != inward) {
            liquid = new Liquid(inward);
            liquidSide = inward;
            liquidImage = Bitmap.createBitmap(liquid.width, liquid.height, Bitmap.Config.ARGB_8888);
        }
        liquid.render(t, color, color2);
        liquidImage.setPixels(liquid.pixels, 0, liquid.width, 0, 0, liquid.width, liquid.height);
        float scale = Liquid.CELL * u;
        float left = x - liquid.originX * scale, top = y - liquid.originY * scale;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.WHITE);
        paint.setFilterBitmap(true);
        canvas.drawBitmap(liquidImage, null, new RectF(left, top,
                left + liquid.width * scale, top + liquid.height * scale), paint);
    }

    private int mix(float k) {
        k = Math.max(0, Math.min(1, k));
        return Color.rgb(
                Math.round(Color.red(color) + (Color.red(color2) - Color.red(color)) * k),
                Math.round(Color.green(color) + (Color.green(color2) - Color.green(color)) * k),
                Math.round(Color.blue(color) + (Color.blue(color2) - Color.blue(color)) * k));
    }

    private static float nearest(PathMeasure measure, float x, float y) {
        float best = 0, bestDistance = Float.MAX_VALUE;
        float[] point = new float[2];
        for (int i = 0; i < 400; i++) {
            float at = measure.getLength() * i / 400f;
            measure.getPosTan(at, point, null);
            float d = (point[0] - x) * (point[0] - x) + (point[1] - y) * (point[1] - y);
            if (d < bestDistance) {
                bestDistance = d;
                best = at;
            }
        }
        return best;
    }

    /** A piece of a closed path that may wrap past its starting point. */
    private static void segment(PathMeasure measure, Path into, float from, float length) {
        float total = measure.getLength();
        float a = ((from % total) + total) % total;
        measure.getSegment(a, Math.min(total, a + length), into, true);
        if (a + length > total) measure.getSegment(0, a + length - total, into, true);
    }

    private void heart(Canvas canvas, float x, float y, float r, int c, float a) {
        Path p = new Path();
        p.moveTo(x, y + r);
        p.cubicTo(x - r * 1.7f, y - r * 0.1f, x - r * 0.8f, y - r * 1.3f, x, y - r * 0.4f);
        p.cubicTo(x + r * 0.8f, y - r * 1.3f, x + r * 1.7f, y - r * 0.1f, x, y + r);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(c, a));
        canvas.drawPath(p, paint);
    }

    private void polygon(Canvas canvas, float x, float y, float outer, float inner, int points,
            float turn) {
        Path p = new Path();
        for (int i = 0; i < points; i++) {
            double a = turn + Math.PI * 2 * i / points;
            float r = i % 2 == 0 ? outer : inner;
            float px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
            if (i == 0) p.moveTo(px, py);
            else p.lineTo(px, py);
        }
        p.close();
        canvas.drawPath(p, paint);
    }

    /**
     * Effects 6 to 13. Angles are measured from straight up; `aim` is the middle of the fan
     * and `fan` is half a circle from the side or, with fan = 2 PI, all around.
     */
    private void shared(Canvas canvas, int which, float x, float y, double aim, double fan,
            float u, float grow, float fade) {
        boolean around = fan > Math.PI * 1.5;
        // turns "measured from straight up" into canvas angles; the side fan points inward
        double middle = around ? -Math.PI / 2 : (aim < 0 ? 0 : Math.PI);
        glow(canvas, x, y, 90 * u, color, 0.8f * (1 - t));
        if (which == 6) {                              // lightning
            int flicker = (int) (t * 14);
            for (int bolt = 0; bolt < 7; bolt++) {
                double a = middle + (bolt / 6.0 - 0.5) * fan * 0.9;
                Path p = new Path();
                p.moveTo(x, y);
                for (int i = 1; i <= 8; i++) {
                    float r = 30 * u * i * Math.min(1, grow * 1.3f);
                    double bend = a + (seeds[(flicker * 17 + bolt * 9 + i) % seeds.length] - 0.5) * 0.45;
                    p.lineTo(x + (float) Math.cos(bend) * r, y + (float) Math.sin(bend) * r);
                }
                stroke(bolt % 2 == 0 ? color : color2, fade * 0.5f, 8 * u);
                canvas.drawPath(p, paint);
                stroke(Color.WHITE, fade, 2 * u);
                canvas.drawPath(p, paint);
            }
            return;
        }
        if (which == 13) {                             // rainbow arcs
            int[] bands = {0xFFFF4D4D, 0xFFFF9F40, 0xFFFFE14D, 0xFF4DDC6A, 0xFF4DC3FF,
                    0xFF5A6BFF, 0xFFB45CFF};
            float start = (float) Math.toDegrees(middle - fan / 2);
            for (int i = 0; i < bands.length; i++) {
                float r = (190 - i * 13) * u * grow;
                stroke(bands[i], fade * 0.9f, 11 * u);
                canvas.drawArc(x - r, y - r, x + r, y + r, start,
                        (float) Math.toDegrees(fan) * Math.min(1, t * 1.8f), false, paint);
            }
            return;
        }
        if (which == 9) {                              // fireworks: three bursts in turn
            for (int burst = 0; burst < 3; burst++) {
                float p = Math.max(0, Math.min(1, (t - burst * 0.18f) / 0.64f));
                if (p <= 0 || p >= 1) continue;
                double a = middle + (burst - 1) * fan * 0.25;
                float far = (around ? 90 : 120) * u;
                float bx = x + (float) Math.cos(a) * far, by = y + (float) Math.sin(a) * far;
                for (int i = 0; i < 22; i++) {
                    double ray = Math.PI * 2 * i / 22;
                    float r = 95 * u * out(p) * (0.7f + 0.3f * seeds[i]);
                    int c = burst == 1 ? color2 : burst == 2 ? Color.WHITE : color;
                    dot(canvas, bx + (float) Math.cos(ray) * r,
                            by + (float) Math.sin(ray) * r + 40 * u * p * p, 2.8f * u * (1 - p * 0.5f),
                            c, 1 - p);
                }
            }
            return;
        }
        // flying pieces: hearts, stars, bubbles, confetti, petals
        for (int i = 0; i < 34; i++) {
            double a = middle + (seeds[i] - 0.5) * fan * (around ? 1 : 0.95);
            float reach = (55 + 220 * seeds[i + 40]) * u * grow;
            float px = x + (float) Math.cos(a) * reach;
            float py = y + (float) Math.sin(a) * reach;
            float r = (6 + 9 * seeds[i + 80]) * u * Math.min(1, t * 5);
            int c = i % 3 == 0 ? color2 : i % 3 == 1 ? color : mix(0.5f);
            float spin = t * 8 * (seeds[i + 120] - 0.5f) + seeds[i + 160] * 6;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(alpha(c, fade));
            if (which == 7) {
                heart(canvas, px, py - 50 * u * t * t, r, c, fade);
            } else if (which == 8) {
                polygon(canvas, px, py, r * 1.2f, r * 0.5f, 10, spin);
            } else if (which == 10) {
                py -= 90 * u * t * t;
                stroke(c, fade, 2 * u);
                canvas.drawCircle(px, py, r, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(alpha(Color.WHITE, fade * 0.8f));
                canvas.drawCircle(px - r * 0.35f, py - r * 0.35f, r * 0.2f, paint);
            } else {
                py += 150 * u * t * t;
                canvas.save();
                canvas.rotate((float) Math.toDegrees(spin), px, py);
                if (which == 11) {
                    float thin = Math.max(0.15f, Math.abs((float) Math.cos(spin * 1.7f)));
                    int bright = i % 5 == 0 ? 0xFFFFD166 : i % 5 == 1 ? 0xFFFF5D8F : c;
                    paint.setColor(alpha(bright, fade));
                    canvas.drawRect(px - r * 0.8f, py - r * 0.45f * thin, px + r * 0.8f,
                            py + r * 0.45f * thin, paint);
                } else {
                    canvas.drawOval(px - r, py - r * 0.5f, px + r, py + r * 0.5f, paint);
                }
                canvas.restore();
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
            case 5:   // spiral galaxy
                glow(canvas, x, y, 80 * u, color, 0.8f * press);
                for (int i = 0; i < 90; i++) {
                    float k = i / 90f;
                    double a = k * Math.PI * 7 + grow * 5;
                    float r = 230 * u * k * grow;
                    dot(canvas, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r,
                            (1.2f + 3 * (1 - k)) * u, i % 2 == 0 ? color : color2, fade);
                }
                break;
            case 14:  // a honeycomb lighting up outwards
                glow(canvas, x, y, 80 * u, color, 0.8f * press);
                for (int q = -4; q <= 4; q++) {
                    for (int r = -4; r <= 4; r++) {
                        int ring = (Math.abs(q) + Math.abs(r) + Math.abs(q + r)) / 2;
                        if (ring > 4) continue;
                        float lit = 1 - Math.abs(t * 6 - ring - 0.6f) / 1.4f;
                        if (lit <= 0) continue;
                        stroke(mix(ring / 4f), lit, 2.5f * u);
                        polygon(canvas, x + 38 * u * (q + r / 2f), y + 33 * u * r,
                                20 * u, 20 * u, 6, (float) Math.PI / 6);
                    }
                }
                break;
            case 15: { // radar sweep with blips
                float r = 170 * u * Math.min(1, t * 3);
                for (int i = 1; i <= 3; i++) {
                    stroke(color, 0.5f * fade, 1.5f * u);
                    canvas.drawCircle(x, y, r * i / 3, paint);
                }
                for (int i = 0; i < 24; i++) {
                    stroke(color2, fade * (1 - i / 24f), 4 * u);
                    double a = t * 12 - i * 0.07;
                    canvas.drawLine(x, y, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, paint);
                }
                for (int i = 0; i < 7; i++) {
                    double a = seeds[i] * Math.PI * 2;
                    float far = r * (0.25f + 0.7f * seeds[i + 20]);
                    dot(canvas, x + (float) Math.cos(a) * far, y + (float) Math.sin(a) * far,
                            4 * u, Color.WHITE, fade * Math.max(0, (float) Math.sin(t * 9 + i)));
                }
                break;
            }
            case 16:  // rotating rays of light
                glow(canvas, x, y, 120 * u, color, 0.9f * press);
                for (int i = 0; i < 24; i++) {
                    double a = Math.PI * 2 * i / 24 + t * 1.5;
                    float from = 34 * u + 40 * u * grow;
                    float to = from + (i % 2 == 0 ? 190 : 110) * u * grow;
                    stroke(i % 2 == 0 ? color : color2, fade * (1 - t * 0.5f), (i % 2 == 0 ? 5 : 3) * u);
                    canvas.drawLine(x + (float) Math.cos(a) * from, y + (float) Math.sin(a) * from,
                            x + (float) Math.cos(a) * to, y + (float) Math.sin(a) * to, paint);
                }
                break;
            case 17:  // a double helix rising from the sensor
                glow(canvas, x, y, 70 * u, color, press);
                for (int i = 0; i < 34; i++) {
                    float k = i / 34f;
                    if (k > grow * 1.1f) break;
                    float py = y - k * 330 * u;
                    float swing = (float) Math.sin(k * 14 - t * 10) * 55 * u;
                    if (i % 3 == 0) {
                        stroke(Color.WHITE, 0.35f * fade, 1.5f * u);
                        canvas.drawLine(x - swing, py, x + swing, py, paint);
                    }
                    dot(canvas, x + swing, py, 4 * u, color, fade * (1 - k * 0.6f));
                    dot(canvas, x - swing, py, 4 * u, color2, fade * (1 - k * 0.6f));
                }
                break;
            case 18: { // one heavy ring that tears across the screen
                float r = Math.max(getWidth(), getHeight()) * grow;
                glow(canvas, x, y, 150 * u, Color.WHITE, Math.max(0, 1 - t * 3));
                stroke(color2, 0.35f * (1 - t), 60 * u * (1 - t) + 1);
                canvas.drawCircle(x, y, r * 0.88f, paint);
                stroke(color, 1 - t, 16 * u * (1 - t) + 1);
                canvas.drawCircle(x, y, r, paint);
                stroke(Color.WHITE, 1 - t, 2 * u);
                canvas.drawCircle(x, y, r * 1.05f, paint);
                break;
            }
            case 19:  // light being pulled into the sensor, then a flash
                for (int i = 0; i < 70; i++) {
                    float k = Math.min(1, t * (1.2f + seeds[i + 70]));
                    if (k >= 1) continue;
                    double a = seeds[i] * Math.PI * 2 + k * 4;
                    float r = (90 + 170 * seeds[i + 140]) * u * (1 - k * k);
                    dot(canvas, x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r,
                            2.8f * u, i % 2 == 0 ? color : color2, k);
                }
                float flash = (float) Math.sin(Math.PI * Math.max(0, Math.min(1, (t - 0.45f) / 0.55f)));
                glow(canvas, x, y, 170 * u * flash, color, flash);
                glow(canvas, x, y, 60 * u * flash, Color.WHITE, flash);
                break;
            case 20:
                liquid(canvas, x, y, 0, u);
                break;
            default:
                shared(canvas, effect, x, y, 0, Math.PI * 2, u, grow, fade);
        }
    }
}
