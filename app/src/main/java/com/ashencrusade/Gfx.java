package com.ashencrusade;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.Random;

/** Procedural texture and sprite factory. Everything is drawn once at startup. */
final class Gfx {
    private Gfx() {
    }

    static final int TEX = 96;
    static final Bitmap[] floor = new Bitmap[8];
    static final Bitmap[] cobble = new Bitmap[6];
    static final Bitmap[] wallFace = new Bitmap[4];
    static final Bitmap[] wallTop = new Bitmap[3];
    static final Bitmap[] bld = new Bitmap[4];
    static final Bitmap[] glow = new Bitmap[5];   // warm, cool, red, gold, green
    static Bitmap shadow, light, panel;
    static boolean ready;

    static final int G_WARM = 0, G_COOL = 1, G_RED = 2, G_GOLD = 3, G_GREEN = 4;

    static void init() {
        if (ready) return;
        for (int i = 0; i < floor.length; i++) floor[i] = makeFloor(i);
        for (int i = 0; i < cobble.length; i++) cobble[i] = makeCobble(i);
        for (int i = 0; i < wallFace.length; i++) wallFace[i] = makeWallFace(i);
        for (int i = 0; i < wallTop.length; i++) wallTop[i] = makeWallTop(i);
        shadow = makeShadow();
        light = makeLight();
        glow[G_WARM] = makeGlow(0xFFA03C);
        glow[G_COOL] = makeGlow(0x6EAAFF);
        glow[G_RED] = makeGlow(0xFF3C28);
        glow[G_GOLD] = makeGlow(0xFFDC5A);
        glow[G_GREEN] = makeGlow(0x6EFF96);
        panel = makePanel();
        bld[0] = makeSmith();
        bld[1] = makeJeweler();
        bld[2] = makeTent();
        bld[3] = makeShrine();
        ready = true;
    }

    // ---------- helpers ----------
    private static Bitmap newBmp(int w, int h) {
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    }

    private static int c255(int v) {
        return v < 0 ? 0 : (v > 255 ? 255 : v);
    }

    private static void noiseFill(Bitmap b, Random r, int cr, int cg, int cb, int amp) {
        int w = b.getWidth(), h = b.getHeight();
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int n = r.nextInt(amp * 2 + 1) - amp;
                px[y * w + x] = 0xFF000000 | (c255(cr + n) << 16) | (c255(cg + n) << 8) | c255(cb + n);
            }
        }
        b.setPixels(px, 0, w, 0, 0, w, h);
    }

    private static Paint paint() {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        return p;
    }

    // ---------- tiles ----------
    private static Bitmap makeFloor(int seed) {
        Random r = new Random(seed * 977L + 13);
        Bitmap b = newBmp(TEX, TEX);
        int base = r.nextInt(8);
        noiseFill(b, r, 52 + base, 47 + base, 60 + base, 7);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 6; i++) {
            p.setColor(r.nextInt(2) == 0 ? 0x14000000 : 0x0CFFFFFF);
            float rx = r.nextInt(TEX - 20), ry = r.nextInt(TEX - 20);
            cv.drawOval(new RectF(rx, ry, rx + 26 + r.nextInt(30), ry + 22 + r.nextInt(28)), p);
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0xCC050408);
        cv.drawRect(1.5f, 1.5f, TEX - 1.5f, TEX - 1.5f, p);
        p.setStrokeWidth(2);
        p.setColor(0x2AFFFFFF);
        cv.drawLine(4, 4, TEX - 4, 4, p);
        cv.drawLine(4, 4, 4, TEX - 4, p);
        p.setColor(0x33000000);
        cv.drawLine(TEX - 4, 4, TEX - 4, TEX - 4, p);
        cv.drawLine(4, TEX - 4, TEX - 4, TEX - 4, p);
        int cracks = r.nextInt(3);
        for (int k = 0; k < cracks; k++) {
            float x = 12 + r.nextInt(TEX - 24), y = 12 + r.nextInt(TEX - 24);
            for (int s = 0; s < 5; s++) {
                float nx = Math.max(6, Math.min(TEX - 6, x + (r.nextFloat() - 0.4f) * 22));
                float ny = Math.max(6, Math.min(TEX - 6, y + (r.nextFloat() - 0.3f) * 22));
                p.setStrokeWidth(1.6f);
                p.setColor(0x88000000);
                cv.drawLine(x, y, nx, ny, p);
                p.setStrokeWidth(1f);
                p.setColor(0x16FFFFFF);
                cv.drawLine(x + 1, y + 1, nx + 1, ny + 1, p);
                x = nx;
                y = ny;
            }
        }
        p.setStyle(Paint.Style.FILL);
        if (r.nextInt(3) == 0) {
            for (int i = 0; i < 5; i++) {
                p.setColor(0x44486A34);
                cv.drawCircle(r.nextInt(TEX), r.nextInt(2) == 0 ? r.nextInt(14) : TEX - r.nextInt(14), 4 + r.nextInt(7), p);
            }
        }
        if (seed % 5 == 3) {
            p.setColor(0x33601010);
            cv.drawOval(new RectF(20, 30, 70, 62), p);
        }
        for (int i = 0; i < 30; i++) {
            p.setColor(r.nextInt(2) == 0 ? 0x22000000 : 0x1AFFFFFF);
            cv.drawCircle(r.nextInt(TEX), r.nextInt(TEX), 1 + r.nextFloat() * 1.5f, p);
        }
        return b;
    }

    private static Bitmap makeCobble(int variant) {
        Random r = new Random(variant * 631L + 5);
        Bitmap b = newBmp(TEX, TEX);
        noiseFill(b, r, 40, 36, 34, 5);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        int cell = 16;
        RectF rc = new RectF();
        for (int row = 0; row < 6; row++) {
            for (int col = 0; col < 6; col++) {
                float ox = (row % 2 == 0) ? 0 : 8;
                int g = 84 + r.nextInt(34);
                int color = 0xFF000000 | (c255(g + 6) << 16) | (c255(g) << 8) | c255(g - 8);
                for (int wrap = 0; wrap < 2; wrap++) {
                    float l = col * cell + ox + 1 - wrap * TEX, t = row * cell + 1;
                    if (l + 14 < 0 || l > TEX) continue;
                    rc.set(l, t, l + 13.5f, t + 13.5f);
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(color);
                    cv.drawRoundRect(rc, 4, 4, p);
                    p.setStyle(Paint.Style.STROKE);
                    p.setStrokeWidth(1.5f);
                    p.setColor(0x38FFFFFF);
                    cv.drawLine(l + 3, t + 1.5f, l + 10, t + 1.5f, p);
                    p.setColor(0x44000000);
                    cv.drawLine(l + 3, t + 12.5f, l + 11, t + 12.5f, p);
                }
            }
        }
        p.setStyle(Paint.Style.STROKE);
        if (variant >= 4) {
            for (int i = 0; i < 46; i++) {
                float x = r.nextInt(TEX), y = 4 + r.nextInt(TEX - 4);
                int gg = 110 + r.nextInt(70);
                p.setColor(0xFF000000 | (c255(gg - 70) << 16) | (c255(gg) << 8) | 0x30);
                p.setStrokeWidth(1.4f);
                cv.drawLine(x, y, x + r.nextInt(7) - 3, y - 4 - r.nextInt(5), p);
            }
        }
        if (variant == 5) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(0x40684A2E);
            cv.drawOval(new RectF(18, 24, 66, 60), p);
        }
        return b;
    }

    private static Bitmap makeWallTop(int v) {
        Random r = new Random(v * 313L + 1);
        Bitmap b = newBmp(TEX, TEX);
        noiseFill(b, r, 22, 19, 30, 4);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        p.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 5; i++) {
            p.setColor(0x10FFFFFF);
            float x = r.nextInt(TEX - 20), y = r.nextInt(TEX - 20);
            cv.drawOval(new RectF(x, y, x + 24, y + 18), p);
        }
        return b;
    }

    private static Bitmap makeWallFace(int v) {
        Random r = new Random(v * 211L + 9);
        Bitmap b = newBmp(TEX, TEX);
        noiseFill(b, r, 68, 62, 80, 6);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        int topH = (int) (TEX * 0.40f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1E1B28);
        cv.drawRect(0, 0, TEX, topH, p);
        p.setColor(0x14FFFFFF);
        cv.drawRect(0, 0, TEX, 3, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0xFF706889);
        cv.drawLine(0, topH + 1.5f, TEX, topH + 1.5f, p);
        int rows = 3;
        float rh = (TEX - topH - 3f) / rows;
        for (int row = 0; row < rows; row++) {
            float y0 = topH + 3 + row * rh;
            p.setStyle(Paint.Style.FILL);
            for (int k = 0; k < 3; k++) {
                float bx = k * 32 + (row % 2 == 0 ? 0 : 16);
                p.setColor(r.nextInt(2) == 0 ? 0x16FFFFFF : 0x16000000);
                cv.drawRect(bx + 1, y0 + 1, bx + 31, y0 + rh - 1, p);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.6f);
            p.setColor(0x88000000);
            cv.drawLine(0, y0 + rh, TEX, y0 + rh, p);
            for (int k = 0; k < 4; k++) {
                float bx = k * 32 + (row % 2 == 0 ? 0 : 16);
                cv.drawLine(bx, y0, bx, y0 + rh, p);
            }
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, topH, 0, TEX, 0x00000000, 0x80000000, Shader.TileMode.CLAMP));
        cv.drawRect(0, topH, TEX, TEX, p);
        p.setShader(null);
        if (v % 2 == 1) {
            p.setColor(0x55486A34);
            float mx = 10 + r.nextInt(60);
            cv.drawRect(mx, topH + 3, mx + 10, topH + 12 + r.nextInt(14), p);
        }
        return b;
    }

    // ---------- light and glow sprites ----------
    private static Bitmap makeShadow() {
        Bitmap b = newBmp(64, 64);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        p.setShader(new RadialGradient(32, 32, 32, new int[]{0xB0000000, 0x70000000, 0x00000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(32, 32, 32, p);
        return b;
    }

    private static Bitmap makeLight() {
        Bitmap b = newBmp(128, 128);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        p.setShader(new RadialGradient(64, 64, 64, new int[]{0xFFFFFFFF, 0xE6FFFFFF, 0x66FFFFFF, 0x00FFFFFF},
                new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(64, 64, 64, p);
        return b;
    }

    private static Bitmap makeGlow(int rgb) {
        Bitmap b = newBmp(128, 128);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        p.setShader(new RadialGradient(64, 64, 64,
                new int[]{(0xC0 << 24) | rgb, (0x60 << 24) | rgb, (0x20 << 24) | rgb, rgb & 0x00FFFFFF},
                new float[]{0f, 0.3f, 0.65f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(64, 64, 64, p);
        return b;
    }

    private static Bitmap makePanel() {
        Random r = new Random(77);
        Bitmap b = newBmp(128, 128);
        noiseFill(b, r, 30, 26, 38, 5);
        Canvas cv = new Canvas(b);
        Paint p = paint();
        p.setShader(new RadialGradient(64, 64, 90, new int[]{0x00000000, 0x66000000},
                new float[]{0.3f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(0, 0, 128, 128, p);
        return b;
    }

    // ---------- buildings (5 x 4 tiles each) ----------
    private static void shingles(Canvas cv, Paint p, float x0, float x1, float y0, float y1, int line) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(line);
        for (float y = y0; y < y1; y += 20) {
            cv.drawLine(x0, y, x1, y, p);
            int k = (int) ((y - y0) / 20) % 2;
            for (float x = x0 + 12 + k * 14; x < x1; x += 28) cv.drawLine(x, y, x, y + 20, p);
        }
    }

    private static void glowWindow(Canvas cv, Paint p, float l, float t, float r, float b, int inner, int outer) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1A1210);
        cv.drawRect(l - 5, t - 5, r + 5, b + 5, p);
        p.setShader(new RadialGradient((l + r) / 2, (t + b) / 2, (r - l) * 0.8f, inner, outer, Shader.TileMode.CLAMP));
        cv.drawRect(l, t, r, b, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0xFF2A1C14);
        cv.drawLine((l + r) / 2, t, (l + r) / 2, b, p);
        cv.drawLine(l, (t + b) / 2, r, (t + b) / 2, p);
    }

    private static Bitmap makeSmith() {
        int w = 5 * TEX, h = 4 * TEX;
        Bitmap bm = newBmp(w, h);
        Canvas cv = new Canvas(bm);
        Paint p = paint();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55000000);
        cv.drawOval(new RectF(6, h - 52, w - 6, h - 4), p);
        // walls
        p.setColor(0xFF5B4535);
        cv.drawRect(30, 170, w - 30, h - 34, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(0x30000000);
        for (int x = 30; x < w - 30; x += 24) cv.drawLine(x, 170, x, h - 34, p);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 170, 0, h - 34, 0x00000000, 0x66000000, Shader.TileMode.CLAMP));
        cv.drawRect(30, 170, w - 30, h - 34, p);
        p.setShader(null);
        // stone foundation
        p.setColor(0xFF55515C);
        cv.drawRect(24, h - 66, w - 24, h - 30, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0x55000000);
        for (int x = 24; x < w - 24; x += 38) cv.drawLine(x, h - 66, x, h - 30, p);
        cv.drawLine(24, h - 48, w - 24, h - 48, p);
        // roof
        Path roof = new Path();
        roof.moveTo(6, 186);
        roof.lineTo(92, 40);
        roof.lineTo(w - 92, 40);
        roof.lineTo(w - 6, 186);
        roof.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF3B2F40);
        cv.drawPath(roof, p);
        shingles(cv, p, 20, w - 20, 62, 182, 0x44000000);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF2A2230);
        cv.drawRect(2, 178, w - 2, 198, p);
        p.setColor(0x30FFFFFF);
        cv.drawRect(2, 178, w - 2, 182, p);
        // chimney with fire glow
        p.setColor(0xFF4E4A55);
        cv.drawRect(340, 4, 404, 130, p);
        p.setColor(0xFF3A3640);
        cv.drawRect(334, 0, 410, 16, p);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0x55000000);
        for (int y = 30; y < 130; y += 22) cv.drawLine(340, y, 404, y, p);
        // windows and door
        glowWindow(cv, p, 62, 232, 150, 300, 0xFFFFC060, 0xFFCC4A10);
        glowWindow(cv, p, 330, 232, 418, 300, 0xFFFFE9A0, 0xFFC08030);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF2A1C14);
        cv.drawRect(194, 244, 286, h - 34, p);
        cv.drawOval(new RectF(194, 214, 286, 274), p);
        p.setColor(0xFF4A3426);
        cv.drawRect(202, 252, 278, h - 34, p);
        p.setColor(0xFFC8A040);
        cv.drawCircle(266, 306, 4, p);
        // sign with anvil
        p.setColor(0xFF6B4A2B);
        cv.drawRect(196, 190, 284, 226, p);
        p.setColor(0xFF2A1C14);
        cv.drawRect(212, 196, 268, 204, p);
        cv.drawRect(228, 204, 252, 214, p);
        cv.drawRect(218, 214, 262, 220, p);
        // props: anvil on the left
        p.setColor(0xFF2E2C34);
        cv.drawRect(30, h - 78, 78, h - 66, p);
        cv.drawRect(42, h - 66, 66, h - 50, p);
        cv.drawRect(34, h - 50, 74, h - 40, p);
        p.setColor(0x40FFFFFF);
        cv.drawRect(30, h - 78, 78, h - 74, p);
        return bm;
    }

    private static Bitmap makeJeweler() {
        int w = 5 * TEX, h = 4 * TEX;
        Bitmap bm = newBmp(w, h);
        Canvas cv = new Canvas(bm);
        Paint p = paint();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55000000);
        cv.drawOval(new RectF(6, h - 52, w - 6, h - 4), p);
        p.setColor(0xFF7A7688);
        cv.drawRect(30, 170, w - 30, h - 34, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(0x33000000);
        for (int y = 190; y < h - 34; y += 28) cv.drawLine(30, y, w - 30, y, p);
        for (int y = 170, k = 0; y < h - 34; y += 28, k++) {
            for (int x = 30 + (k % 2) * 20; x < w - 30; x += 40) cv.drawLine(x, y, x, y + 28, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 170, 0, h - 34, 0x00000000, 0x55000000, Shader.TileMode.CLAMP));
        cv.drawRect(30, 170, w - 30, h - 34, p);
        p.setShader(null);
        Path roof = new Path();
        roof.moveTo(10, 186);
        roof.lineTo(w / 2f, 20);
        roof.lineTo(w - 10, 186);
        roof.close();
        p.setColor(0xFF4A2F6B);
        cv.drawPath(roof, p);
        shingles(cv, p, 60, w - 60, 62, 182, 0x44000000);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor(0xFFD8B050);
        cv.drawLine(10, 186, w / 2f, 20, p);
        cv.drawLine(w / 2f, 20, w - 10, 186, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFD8B050);
        cv.drawRect(2, 180, w - 2, 192, p);
        // big display window with gems
        p.setColor(0xFF2A2236);
        cv.drawRect(60, 226, 188, 312, p);
        p.setShader(new RadialGradient(124, 270, 90, 0xFFB890FF, 0xFF3A2A66, Shader.TileMode.CLAMP));
        cv.drawRect(66, 232, 182, 306, p);
        p.setShader(null);
        int[] gc = {0xFFE03030, 0xFF30D060, 0xFF3070F0, 0xFFF0C030};
        for (int i = 0; i < 4; i++) {
            p.setColor(gc[i]);
            float gx = 84 + i * 28;
            Path g = new Path();
            g.moveTo(gx, 276);
            g.lineTo(gx + 9, 268);
            g.lineTo(gx + 18, 276);
            g.lineTo(gx + 9, 292);
            g.close();
            cv.drawPath(g, p);
        }
        // door
        p.setColor(0xFF2A2236);
        cv.drawRect(300, 236, 392, h - 34, p);
        cv.drawOval(new RectF(300, 206, 392, 266), p);
        p.setColor(0xFF5A3F8A);
        cv.drawRect(308, 246, 384, h - 34, p);
        p.setColor(0xFFD8B050);
        cv.drawCircle(372, 306, 4, p);
        // sign with diamond
        p.setColor(0xFF2A2236);
        cv.drawRect(200, 196, 284, 232, p);
        p.setColor(0xFF9AE0FF);
        Path d = new Path();
        d.moveTo(242, 202);
        d.lineTo(262, 214);
        d.lineTo(242, 228);
        d.lineTo(222, 214);
        d.close();
        cv.drawPath(d, p);
        return bm;
    }

    private static Bitmap makeTent() {
        int w = 5 * TEX, h = 4 * TEX;
        Bitmap bm = newBmp(w, h);
        Canvas cv = new Canvas(bm);
        Paint p = paint();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55000000);
        cv.drawOval(new RectF(6, h - 52, w - 6, h - 4), p);
        Path left = new Path();
        left.moveTo(20, h - 36);
        left.lineTo(w / 2f, 50);
        left.lineTo(w / 2f, h - 36);
        left.close();
        p.setColor(0xFFB8A27C);
        cv.drawPath(left, p);
        Path right = new Path();
        right.moveTo(w - 20, h - 36);
        right.lineTo(w / 2f, 50);
        right.lineTo(w / 2f, h - 36);
        right.close();
        p.setColor(0xFF9A8662);
        cv.drawPath(right, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(10);
        p.setColor(0xFF9E2A2A);
        cv.drawLine(20, h - 36, w / 2f, 50, p);
        cv.drawLine(w - 20, h - 36, w / 2f, 50, p);
        p.setStrokeWidth(3);
        p.setColor(0x33000000);
        for (int i = 1; i < 6; i++) {
            float t = i / 6f;
            cv.drawLine(20 + (w / 2f - 20) * t, h - 36 - (h - 86) * t, w / 2f, h - 36, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF1E1410);
        Path door = new Path();
        door.moveTo(190, h - 36);
        door.lineTo(w / 2f, 200);
        door.lineTo(290, h - 36);
        door.close();
        cv.drawPath(door, p);
        // banner
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor(0xFF5A3A1E);
        cv.drawLine(w / 2f, 50, w / 2f, 0, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFFB02020);
        Path flag = new Path();
        flag.moveTo(w / 2f, 2);
        flag.lineTo(w / 2f + 46, 14);
        flag.lineTo(w / 2f, 30);
        flag.close();
        cv.drawPath(flag, p);
        // weapon rack and barrel
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(4);
        p.setColor(0xFF6B4A2B);
        for (int i = 0; i < 3; i++) cv.drawLine(380 + i * 16, h - 40, 392 + i * 16, h - 150, p);
        p.setColor(0xFFC8CCD8);
        p.setStrokeWidth(5);
        for (int i = 0; i < 3; i++) cv.drawLine(392 + i * 16, h - 150, 396 + i * 16, h - 172, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xFF6B4A2B);
        cv.drawOval(new RectF(52, h - 96, 110, h - 40), p);
        p.setColor(0xFF4A3220);
        cv.drawOval(new RectF(52, h - 100, 110, h - 84), p);
        return bm;
    }

    private static Bitmap makeShrine() {
        int w = 5 * TEX, h = 4 * TEX;
        Bitmap bm = newBmp(w, h);
        Canvas cv = new Canvas(bm);
        Paint p = paint();
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x55000000);
        cv.drawOval(new RectF(6, h - 60, w - 6, h - 4), p);
        p.setColor(0xFF4A4658);
        cv.drawOval(new RectF(30, h - 100, w - 30, h - 24), p);
        p.setColor(0xFF65617A);
        cv.drawOval(new RectF(30, h - 112, w - 30, h - 44), p);
        p.setColor(0xFF55516A);
        cv.drawOval(new RectF(90, h - 104, w - 90, h - 58), p);
        // obelisk
        Path ob = new Path();
        ob.moveTo(200, h - 76);
        ob.lineTo(220, 90);
        ob.lineTo(260, 90);
        ob.lineTo(280, h - 76);
        ob.close();
        p.setColor(0xFF4D4A60);
        cv.drawPath(ob, p);
        p.setColor(0xFF3A3750);
        Path ob2 = new Path();
        ob2.moveTo(240, h - 76);
        ob2.lineTo(240, 90);
        ob2.lineTo(260, 90);
        ob2.lineTo(280, h - 76);
        ob2.close();
        cv.drawPath(ob2, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(0xFF70C8FF);
        for (int i = 0; i < 5; i++) {
            float y = 130 + i * 38;
            cv.drawLine(226, y, 254, y, p);
            cv.drawLine(240, y - 10, 240, y + 10, p);
        }
        // floating crystal
        p.setStyle(Paint.Style.FILL);
        p.setShader(new RadialGradient(240, 50, 60, new int[]{0xAA70C8FF, 0x00000000}, null, Shader.TileMode.CLAMP));
        cv.drawCircle(240, 50, 60, p);
        p.setShader(null);
        p.setColor(0xFFBFEAFF);
        Path cr = new Path();
        cr.moveTo(240, 16);
        cr.lineTo(262, 52);
        cr.lineTo(240, 84);
        cr.lineTo(218, 52);
        cr.close();
        cv.drawPath(cr, p);
        p.setColor(0xFF70C8FF);
        Path cr2 = new Path();
        cr2.moveTo(240, 16);
        cr2.lineTo(262, 52);
        cr2.lineTo(240, 84);
        cr2.close();
        cv.drawPath(cr2, p);
        // braziers
        for (int s = 0; s < 2; s++) {
            float bx = s == 0 ? 90 : w - 90;
            p.setColor(0xFF3A3640);
            cv.drawRect(bx - 12, h - 140, bx + 12, h - 70, p);
            cv.drawOval(new RectF(bx - 22, h - 156, bx + 22, h - 130), p);
            p.setShader(new RadialGradient(bx, h - 160, 26, 0xFFFFE090, 0x00FF6A10, Shader.TileMode.CLAMP));
            cv.drawCircle(bx, h - 160, 26, p);
            p.setShader(null);
        }
        return bm;
    }

    // ---------- icons ----------
    static final int I_SWORD = 0, I_BOLT = 1, I_BOW = 2, I_CLEAVE = 3, I_NOVA = 4, I_VOLLEY = 5, I_RUSH = 6,
            I_BLINK = 7, I_ROLL = 8, I_POTION = 9, I_BAG = 10, I_STAR = 11, I_PORTAL = 12, I_SOUND = 13,
            I_MUTE = 14, I_HELM = 15, I_CHEST = 16, I_BOOTS = 17, I_RING = 18, I_AMULET = 19, I_STAFF = 20,
            I_BOWW = 21, I_GEM = 22;

    static int slotIcon(int slot, int cls) {
        switch (slot) {
            case 0: return cls == 0 ? I_SWORD : (cls == 1 ? I_STAFF : I_BOWW);
            case 1: return I_HELM;
            case 2: return I_CHEST;
            case 3: return I_BOOTS;
            case 4: return I_RING;
            default: return I_AMULET;
        }
    }

    /** f must be FILL style, s must be STROKE style; path is scratch. */
    static void icon(Canvas c, Paint f, Paint s, Path pa, RectF rc, int id, float x, float y, float r, int col) {
        f.setColor(col);
        s.setColor(col);
        s.setStrokeWidth(Math.max(1.5f, r * 0.17f));
        switch (id) {
            case I_SWORD: {
                s.setStrokeWidth(r * 0.3f);
                c.drawLine(x - 0.7f * r, y + 0.7f * r, x + 0.8f * r, y - 0.8f * r, s);
                s.setStrokeWidth(r * 0.2f);
                c.drawLine(x - 0.7f * r, y + 0.05f * r, x - 0.05f * r, y + 0.7f * r, s);
                break;
            }
            case I_STAFF: {
                s.setStrokeWidth(r * 0.2f);
                c.drawLine(x - 0.7f * r, y + 0.9f * r, x + 0.5f * r, y - 0.5f * r, s);
                c.drawCircle(x + 0.6f * r, y - 0.6f * r, r * 0.38f, f);
                break;
            }
            case I_BOWW:
            case I_BOW: {
                rc.set(x - 0.6f * r, y - 0.9f * r, x + 1.2f * r, y + 0.9f * r);
                c.drawArc(rc, 110, 140, false, s);
                float a1 = (float) Math.toRadians(110), a2 = (float) Math.toRadians(250);
                float cx = x + 0.3f * r;
                s.setStrokeWidth(Math.max(1f, r * 0.08f));
                c.drawLine(cx + 0.9f * r * (float) Math.cos(a1), y + 0.9f * r * (float) Math.sin(a1),
                        cx + 0.9f * r * (float) Math.cos(a2), y + 0.9f * r * (float) Math.sin(a2), s);
                if (id == I_BOW) {
                    s.setStrokeWidth(r * 0.14f);
                    c.drawLine(x - 0.8f * r, y, x + 0.9f * r, y, s);
                    c.drawCircle(x + 0.9f * r, y, r * 0.14f, f);
                }
                break;
            }
            case I_BOLT: {
                pa.reset();
                pa.moveTo(x - 0.95f * r, y - 0.95f * r);
                pa.lineTo(x - 0.25f * r, y + 0.35f * r);
                pa.lineTo(x + 0.35f * r, y - 0.25f * r);
                pa.close();
                c.drawPath(pa, f);
                c.drawCircle(x + 0.15f * r, y + 0.15f * r, r * 0.5f, f);
                break;
            }
            case I_CLEAVE: {
                for (int k = 0; k < 3; k++) {
                    float rr = r * (0.9f - k * 0.25f);
                    rc.set(x - rr, y - rr, x + rr, y + rr);
                    c.drawArc(rc, -70, 140, false, s);
                }
                c.drawCircle(x - 0.2f * r, y, r * 0.12f, f);
                break;
            }
            case I_NOVA: {
                c.drawCircle(x, y, r * 0.5f, s);
                for (int k = 0; k < 8; k++) {
                    float a = (float) (k * Math.PI / 4);
                    c.drawLine(x + (float) Math.cos(a) * r * 0.7f, y + (float) Math.sin(a) * r * 0.7f,
                            x + (float) Math.cos(a) * r, y + (float) Math.sin(a) * r, s);
                }
                break;
            }
            case I_VOLLEY: {
                float[] ty = {-0.7f, 0f, 0.7f};
                for (int k = 0; k < 3; k++) {
                    c.drawLine(x - 0.8f * r, y, x + 0.8f * r, y + ty[k] * r, s);
                    c.drawCircle(x + 0.8f * r, y + ty[k] * r, r * 0.13f, f);
                }
                break;
            }
            case I_RUSH: {
                for (int k = 0; k < 2; k++) {
                    float o = k * 0.6f * r;
                    c.drawLine(x - 0.7f * r + o, y - 0.7f * r, x - 0.1f * r + o, y, s);
                    c.drawLine(x - 0.1f * r + o, y, x - 0.7f * r + o, y + 0.7f * r, s);
                }
                break;
            }
            case I_BLINK: {
                c.drawCircle(x, y, r * 0.7f, s);
                f.setAlpha(120);
                c.drawCircle(x, y, r * 0.4f, f);
                f.setColor(col);
                for (int k = 0; k < 4; k++) {
                    float a = (float) (k * Math.PI / 2 + Math.PI / 4);
                    c.drawLine(x + (float) Math.cos(a) * r * 0.8f, y + (float) Math.sin(a) * r * 0.8f,
                            x + (float) Math.cos(a) * r * 1.05f, y + (float) Math.sin(a) * r * 1.05f, s);
                }
                break;
            }
            case I_ROLL: {
                rc.set(x - 0.7f * r, y - 0.7f * r, x + 0.7f * r, y + 0.7f * r);
                c.drawArc(rc, -30, 250, false, s);
                pa.reset();
                pa.moveTo(x + 0.55f * r, y - 0.95f * r);
                pa.lineTo(x + 0.95f * r, y - 0.3f * r);
                pa.lineTo(x + 0.2f * r, y - 0.45f * r);
                pa.close();
                c.drawPath(pa, f);
                break;
            }
            case I_POTION: {
                c.drawCircle(x, y + 0.25f * r, r * 0.6f, f);
                c.drawRect(x - 0.2f * r, y - 0.85f * r, x + 0.2f * r, y - 0.2f * r, f);
                f.setColor(0xFF5A3A1E);
                c.drawRect(x - 0.27f * r, y - 1f * r, x + 0.27f * r, y - 0.8f * r, f);
                f.setColor(0x66FFFFFF);
                c.drawCircle(x - 0.2f * r, y + 0.1f * r, r * 0.15f, f);
                f.setColor(col);
                break;
            }
            case I_BAG: {
                c.drawCircle(x, y + 0.25f * r, r * 0.7f, f);
                c.drawRect(x - 0.3f * r, y - 0.7f * r, x + 0.3f * r, y - 0.2f * r, f);
                s.setColor(0xFF2A1C14);
                c.drawLine(x - 0.35f * r, y - 0.25f * r, x + 0.35f * r, y - 0.25f * r, s);
                break;
            }
            case I_STAR: {
                pa.reset();
                for (int k = 0; k < 10; k++) {
                    float a = (float) (-Math.PI / 2 + k * Math.PI / 5);
                    float rr = (k % 2 == 0) ? r : r * 0.45f;
                    float px = x + (float) Math.cos(a) * rr, py = y + (float) Math.sin(a) * rr;
                    if (k == 0) pa.moveTo(px, py);
                    else pa.lineTo(px, py);
                }
                pa.close();
                c.drawPath(pa, f);
                break;
            }
            case I_PORTAL: {
                c.drawCircle(x, y, r * 0.85f, s);
                rc.set(x - 0.5f * r, y - 0.5f * r, x + 0.5f * r, y + 0.5f * r);
                c.drawArc(rc, 40, 250, false, s);
                c.drawCircle(x, y, r * 0.12f, f);
                break;
            }
            case I_SOUND:
            case I_MUTE: {
                pa.reset();
                pa.moveTo(x - 0.8f * r, y - 0.3f * r);
                pa.lineTo(x - 0.35f * r, y - 0.3f * r);
                pa.lineTo(x + 0.1f * r, y - 0.75f * r);
                pa.lineTo(x + 0.1f * r, y + 0.75f * r);
                pa.lineTo(x - 0.35f * r, y + 0.3f * r);
                pa.lineTo(x - 0.8f * r, y + 0.3f * r);
                pa.close();
                c.drawPath(pa, f);
                if (id == I_SOUND) {
                    rc.set(x - 0.2f * r, y - 0.5f * r, x + 0.6f * r, y + 0.5f * r);
                    c.drawArc(rc, -50, 100, false, s);
                    rc.set(x - 0.4f * r, y - 0.85f * r, x + 0.95f * r, y + 0.85f * r);
                    c.drawArc(rc, -50, 100, false, s);
                } else {
                    s.setColor(0xFFFF5050);
                    c.drawLine(x + 0.3f * r, y - 0.5f * r, x + 0.95f * r, y + 0.5f * r, s);
                    c.drawLine(x + 0.95f * r, y - 0.5f * r, x + 0.3f * r, y + 0.5f * r, s);
                }
                break;
            }
            case I_HELM: {
                rc.set(x - 0.8f * r, y - 0.8f * r, x + 0.8f * r, y + 0.8f * r);
                c.drawArc(rc, 180, 180, true, f);
                c.drawRect(x - 0.8f * r, y, x + 0.8f * r, y + 0.7f * r, f);
                f.setColor(0xFF15121C);
                c.drawRect(x - 0.5f * r, y - 0.05f * r, x + 0.5f * r, y + 0.22f * r, f);
                f.setColor(col);
                break;
            }
            case I_CHEST: {
                pa.reset();
                pa.moveTo(x - 0.9f * r, y - 0.7f * r);
                pa.lineTo(x - 0.35f * r, y - 0.85f * r);
                pa.lineTo(x, y - 0.5f * r);
                pa.lineTo(x + 0.35f * r, y - 0.85f * r);
                pa.lineTo(x + 0.9f * r, y - 0.7f * r);
                pa.lineTo(x + 0.7f * r, y + 0.85f * r);
                pa.lineTo(x - 0.7f * r, y + 0.85f * r);
                pa.close();
                c.drawPath(pa, f);
                f.setColor(0x44000000);
                c.drawRect(x - 0.05f * r, y - 0.4f * r, x + 0.05f * r, y + 0.85f * r, f);
                f.setColor(col);
                break;
            }
            case I_BOOTS: {
                c.drawRect(x - 0.45f * r, y - 0.85f * r, x + 0.2f * r, y + 0.3f * r, f);
                pa.reset();
                pa.moveTo(x - 0.45f * r, y + 0.3f * r);
                pa.lineTo(x + 0.2f * r, y + 0.3f * r);
                pa.lineTo(x + 0.9f * r, y + 0.55f * r);
                pa.lineTo(x + 0.9f * r, y + 0.85f * r);
                pa.lineTo(x - 0.45f * r, y + 0.85f * r);
                pa.close();
                c.drawPath(pa, f);
                break;
            }
            case I_RING: {
                c.drawCircle(x, y + 0.15f * r, r * 0.6f, s);
                f.setColor(0xFFFFFFFF);
                c.drawCircle(x, y - 0.55f * r, r * 0.25f, f);
                f.setColor(col);
                break;
            }
            case I_AMULET: {
                c.drawLine(x - 0.8f * r, y - 0.85f * r, x, y + 0.1f * r, s);
                c.drawLine(x + 0.8f * r, y - 0.85f * r, x, y + 0.1f * r, s);
                pa.reset();
                pa.moveTo(x, y + 0.05f * r);
                pa.lineTo(x + 0.4f * r, y + 0.5f * r);
                pa.lineTo(x, y + 0.95f * r);
                pa.lineTo(x - 0.4f * r, y + 0.5f * r);
                pa.close();
                c.drawPath(pa, f);
                break;
            }
            default: {  // gem
                pa.reset();
                pa.moveTo(x - 0.6f * r, y - 0.3f * r);
                pa.lineTo(x - 0.3f * r, y - 0.75f * r);
                pa.lineTo(x + 0.3f * r, y - 0.75f * r);
                pa.lineTo(x + 0.6f * r, y - 0.3f * r);
                pa.lineTo(x, y + 0.8f * r);
                pa.close();
                c.drawPath(pa, f);
                f.setColor(0x55FFFFFF);
                pa.reset();
                pa.moveTo(x - 0.3f * r, y - 0.75f * r);
                pa.lineTo(x, y - 0.3f * r);
                pa.lineTo(x - 0.6f * r, y - 0.3f * r);
                pa.close();
                c.drawPath(pa, f);
                f.setColor(col);
                break;
            }
        }
    }
}
