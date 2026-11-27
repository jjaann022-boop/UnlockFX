package com.example.unlockfx;

/**
 * Sticky liquid: every drop adds to a field and the liquid is wherever the field is strong
 * enough, so drops that come close grow necks and melt into one another. Plain Java that
 * fills a small ARGB image; the view scales it up. Lengths are in effect units.
 */
final class Liquid {
    static final float CELL = 2.4f;          // units per image pixel
    static final float REACH = 330f;         // how far from the sensor the image extends
    private static final int DROPS = 18;

    final int width, height;
    final float originX, originY;            // the sensor, in image pixels
    final int[] pixels;
    private final int inward;                // 1 or -1 from a side edge, 0 for in-screen
    private final float[] x = new float[DROPS], y = new float[DROPS], rr = new float[DROPS];
    private final float[] tint = new float[DROPS];

    Liquid(int inward) {
        this.inward = inward;
        int full = (int) (2 * REACH / CELL);
        width = inward == 0 ? full : full / 2;
        height = full;
        originX = inward == 0 ? width / 2f : inward > 0 ? 0 : width;
        originY = height / 2f;
        pixels = new int[width * height];
    }

    private static float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }

    private static float smooth(float v) {
        v = clamp(v);
        return v * v * (3 - 2 * v);
    }

    private void move(float t) {
        // the main pool swells at the sensor and drains at the end
        float swell = smooth(t / 0.18f) * (1 - smooth((t - 0.72f) / 0.28f));
        x[0] = 0;
        y[0] = 0;
        rr[0] = 50 * swell * (1 + 0.08f * (float) Math.sin(t * 22));
        tint[0] = 0;
        for (int i = 1; i < DROPS; i++) {
            float a = noise(i), b = noise(i + 31), c = noise(i + 67);
            float local = clamp((t - 0.16f * c) / 0.84f);
            // out quickly, hang, then get pulled part of the way back like something sticky
            float go = 1 - (float) Math.pow(1 - clamp(local / 0.62f), 3);
            float back = smooth((local - 0.62f) / 0.38f);
            float far = (70 + 175 * b) * go * (1 - 0.55f * back);
            double spread = (i - 1 + 0.7f * a) / (DROPS - 1);
            double angle = inward == 0 ? spread * Math.PI * 2 : (spread - 0.5) * Math.PI * 0.95;
            angle += 0.22 * Math.sin(t * 7 + i * 2.1);
            x[i] = (float) Math.cos(angle) * far * (inward == 0 ? 1 : inward * 1.05f);
            y[i] = (float) Math.sin(angle) * far * (inward == 0 ? 1 : 1.3f);
            rr[i] = (inward == 0 ? 1 : 0.88f) * (11 + 19 * c) * smooth(local / 0.12f) * (1 - smooth((t - 0.76f) / 0.24f))
                    * (1 + 0.14f * (float) Math.sin(t * 19 + i));
            tint[i] = clamp(far / 220f + 0.25f * (a - 0.5f));
        }
    }

    private static float noise(int i) {
        double v = Math.sin(i * 127.1 + 311.7) * 43758.5453;
        return (float) (v - Math.floor(v));
    }

    void render(float t, int inner, int outer) {
        move(t);
        for (int py = 0; py < height; py++) {
            float uy = (py + 0.5f - originY) * CELL;
            for (int px = 0; px < width; px++) {
                float ux = (px + 0.5f - originX) * CELL;
                float field = 0, gx = 0, gy = 0, mixed = 0;
                for (int i = 0; i < DROPS; i++) {
                    if (rr[i] <= 0.5f) continue;
                    float dx = ux - x[i], dy = uy - y[i];
                    float d2 = dx * dx + dy * dy + 1;
                    float f = rr[i] * rr[i] / d2;
                    field += f;
                    mixed += f * tint[i];
                    float slope = -2 * f / d2;
                    gx += slope * dx;
                    gy += slope * dy;
                }
                pixels[py * width + px] = shade(field, gx, gy, mixed, inner, outer);
            }
        }
    }

    /** Colors one point: soft halo outside, glossy surface with a bright rim inside. */
    private static int shade(float field, float gx, float gy, float mixed, int inner, int outer) {
        if (field < 0.45f) return 0;
        float k = clamp(mixed / field);
        float r = lerp((inner >> 16) & 255, (outer >> 16) & 255, k);
        float g = lerp((inner >> 8) & 255, (outer >> 8) & 255, k);
        float b = lerp(inner & 255, outer & 255, k);
        float body = smooth((field - 0.94f) / 0.14f);
        float halo = smooth((field - 0.45f) / 0.55f) * 0.28f;
        float rim = body * (1 - smooth((field - 1.05f) / 0.75f));
        float steep = (float) Math.sqrt(gx * gx + gy * gy) + 1e-6f;
        // the light comes from the upper left; the surface slopes away from the field gradient
        float facing = clamp((gx * 0.6f + gy * 0.8f) / steep);
        float shine = (float) Math.pow(facing, 5) * body
                * (1 - smooth(Math.abs(field - 1.45f) / 0.5f));
        float white = clamp(rim * 0.35f + shine * 0.9f);
        float alpha = Math.max(halo, body * (0.78f + 0.22f * rim));
        return ((int) (alpha * 255) << 24)
                | ((int) lerp(r, 255, white) << 16)
                | ((int) lerp(g, 255, white) << 8)
                | (int) lerp(b, 255, white);
    }

    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }
}
