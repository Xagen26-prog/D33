package com.ashencrusade;

import com.ashencrusade.core.CharacterForge;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.util.Log;

import com.ashencrusade.GameView.Enemy;
import com.ashencrusade.GameView.FText;
import com.ashencrusade.GameView.Item;
import com.ashencrusade.GameView.Loot;
import com.ashencrusade.GameView.PProj;
import com.ashencrusade.GameView.Part;
import com.ashencrusade.GameView.Proj;

/** All drawing: world, lighting, characters, town, HUD and menus. */
final class Renderer {

    static final String PLAYER = "player", COMP = "comp";

    final GameView g;
    final float d;
    int W, H;
    float time;

    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint textP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint bmpP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint addP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint outP = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint vigP = new Paint();
    final Path path = new Path();
    final RectF rect = new RectF();
    final RectF rect2 = new RectF();
    final RectF rectI = new RectF();

    Bitmap heroAtlas;
    Bitmap enemyAtlas;
    final Paint spritePaint = new Paint();
    final Rect spriteSrc = new Rect();
    final RectF spriteDst = new RectF();
    Bitmap darkBmp;
    Canvas darkCv;
    final float[] torch = new float[256];
    int torchN;

    final float[] dy = new float[256];
    final Object[] dobj = new Object[256];
    int dn;

    Renderer(GameView g, float d) {
        this.g = g;
        this.d = d;
        spritePaint.setFilterBitmap(false);
        try {
            heroAtlas = BitmapFactory.decodeStream(g.getContext().getAssets().open("sprites/hero_knight.png"));
            enemyAtlas = BitmapFactory.decodeStream(g.getContext().getAssets().open("sprites/enemy_atlas.png"));
        } catch (Exception ignored) {
            heroAtlas = null;
            enemyAtlas = null;
        }
        textP.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD));
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        bmpP.setFilterBitmap(true);
        addP.setFilterBitmap(true);
        addP.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.ADD));
        outP.setFilterBitmap(true);
        outP.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.DST_OUT));
    }

    void onSize(int w, int h) {
        W = w;
        H = h;
        vigP.setShader(new RadialGradient(W / 2f, H / 2f, Math.max(W, H) * 0.72f,
                new int[]{0x00000000, 0x00000000, 0xCC000000}, new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        int dw = Math.max(8, W / 6), dh = Math.max(8, H / 6);
        if (darkBmp == null || darkBmp.getWidth() != dw || darkBmp.getHeight() != dh) {
            darkBmp = Bitmap.createBitmap(dw, dh, Bitmap.Config.ARGB_8888);
            darkCv = new Canvas(darkBmp);
        }
    }

    static int hash(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 13;
        h *= 0x5bd1e995;
        h ^= h >>> 15;
        return h & 0x7fffffff;
    }

    // =================================================================
    // main entry
    // =================================================================
    void render(Canvas c) {
        time = g.time;
        c.drawColor(0xFF050406);
        int st = g.state;
        if (st == GameView.STATE_TITLE || st == GameView.STATE_CLASS) {
            drawMenuBackdrop(c);
            if (st == GameView.STATE_TITLE) drawTitle(c);
            else drawClassSelect(c);
            return;
        }
        float z = d;
        float viewW = W / z, viewH = H / z;
        float camX = GameView.camClamp(g.px - viewW / 2, viewW);
        float camY = GameView.camClamp(g.py - viewH / 2, viewH);
        if (g.shake > 0) {
            float k = Math.min(1f, g.shake * 4);
            camX += (g.rnd.nextFloat() - 0.5f) * 14 * k;
            camY += (g.rnd.nextFloat() - 0.5f) * 14 * k;
        }
        c.save();
        c.scale(z, z);
        c.translate(-camX, -camY);

        drawGround(c, camX, camY, viewW, viewH);
        if (g.inTown) drawTownDecor(c);
        else drawStairs(c);
        drawLoot(c);
        if (g.inTown) drawBuildings(c);

        dn = 0;
        for (int i = 0; i < g.enemies.size(); i++) {
            Enemy e = g.enemies.get(i);
            if (!e.dead) addDraw(e.y, e);
        }
        if (g.inTown) for (int i = 0; i < 4; i++) addDraw(g.npcPos[i][1], Integer.valueOf(i));
        if (g.compType >= 0) addDraw(g.compY, COMP);
        if (g.state != GameView.STATE_DEAD) addDraw(g.py, PLAYER);
        for (int i = 1; i < dn; i++) {
            float ky = dy[i];
            Object ko = dobj[i];
            int j = i - 1;
            while (j >= 0 && dy[j] > ky) {
                dy[j + 1] = dy[j];
                dobj[j + 1] = dobj[j];
                j--;
            }
            dy[j + 1] = ky;
            dobj[j + 1] = ko;
        }
        for (int i = 0; i < dn; i++) {
            Object o = dobj[i];
            if (o instanceof Enemy) drawEnemy(c, (Enemy) o);
            else if (o instanceof Integer) drawNpc(c, ((Integer) o).intValue());
            else if (o == COMP) drawCompanion(c);
            else drawPlayer(c);
        }

        drawProjectiles(c);
        drawGlows(c);
        for (int i = 0; i < g.parts.size(); i++) {
            Part p = g.parts.get(i);
            int a = (int) (255 * Math.max(0, p.life / p.max));
            fill.setColor((p.color & 0x00FFFFFF) | (a << 24));
            c.drawCircle(p.x, p.y, p.size, fill);
        }
        c.restore();

        drawLighting(c, camX, camY, z);
        drawMotes(c);
        drawBiomeAtmosphere(c);
        c.drawRect(0, 0, W, H, vigP);
        // floating texts live above the darkness so they always read
        c.save();
        c.scale(z, z);
        c.translate(-camX, -camY);
        for (int i = 0; i < g.texts.size(); i++) {
            FText t = g.texts.get(i);
            text(c, t.s, t.x, t.y, t.size, t.color, Math.min(1f, t.t * 2.5f), true);
        }
        if (g.inTown) drawNpcLabels(c);
        c.restore();

        if (g.hurtFlash > 0) {
            fill.setColor(((int) (110 * Math.min(1f, g.hurtFlash * 4)) << 24) | 0x00CC0000);
            c.drawRect(0, 0, W, H, fill);
        }
        drawHud(c);
        if (st == GameView.STATE_INV) drawInventory(c);
        else if (st == GameView.STATE_MENU) drawMenu(c);
        else if (st == GameView.STATE_TALENT) drawTalents(c);
        else if (st == GameView.STATE_ACHIEVEMENTS) drawAchievements(c);
        else if (st == GameView.STATE_DEAD) drawDead(c);
    }

    void addDraw(float y, Object o) {
        if (dn < dy.length) {
            dy[dn] = y;
            dobj[dn] = o;
            dn++;
        }
    }

    // =================================================================
    // text and widgets
    // =================================================================
    void text(Canvas c, String s, float x, float y, float size, int color, float alpha, boolean center) {
        textP.setTextSize(size);
        textP.setTextAlign(center ? Paint.Align.CENTER : Paint.Align.LEFT);
        paintText(c, LocaleRU.tr(s), x, y, size, color, alpha);
    }

    void textR(Canvas c, String s, float x, float y, float size, int color) {
        textP.setTextSize(size);
        textP.setTextAlign(Paint.Align.RIGHT);
        paintText(c, LocaleRU.tr(s), x, y, size, color, 1f);
    }

    void paintText(Canvas c, String s, float x, float y, float size, int color, float alpha) {
        int a = (int) (255 * alpha);
        textP.setStyle(Paint.Style.STROKE);
        textP.setStrokeWidth(Math.max(2f, size * 0.16f));
        textP.setColor(a << 24);
        c.drawText(s, x, y, textP);
        textP.setStyle(Paint.Style.FILL);
        textP.setColor((color & 0x00FFFFFF) | (a << 24));
        c.drawText(s, x, y, textP);
    }

    void shadow(Canvas c, float x, float y, float r) {
        rect2.set(x - r, y - r * 0.38f, x + r, y + r * 0.38f);
        if (Gfx.shadow != null && !Gfx.shadow.isRecycled()) {
            c.drawBitmap(Gfx.shadow, null, rect2, bmpP);
        } else {
            fill.setColor(0x55000000);
            c.drawOval(rect2, fill);
        }
    }

    void glow(Canvas c, int idx, float x, float y, float r, int alpha) {
        addP.setAlpha(alpha);
        rect2.set(x - r, y - r, x + r, y + r);
        c.drawBitmap(Gfx.glow[idx], null, rect2, addP);
    }

    void icon(Canvas c, int id, float x, float y, float r, int col) {
        Gfx.icon(c, fill, stroke, path, rectI, id, x, y, r, col);
    }

    void panel(Canvas c, float l, float t, float w, float h) {
        fill.setColor(0x88000000);
        rect.set(l + 4 * d, t + 6 * d, l + w + 4 * d, t + h + 6 * d);
        c.drawRoundRect(rect, 12 * d, 12 * d, fill);
        fill.setColor(0xFF1C1822);
        rect.set(l, t, l + w, t + h);
        c.drawRoundRect(rect, 12 * d, 12 * d, fill);
        c.save();
        path.reset();
        path.addRoundRect(rect, 12 * d, 12 * d, Path.Direction.CW);
        c.clipPath(path);
        bmpP.setAlpha(210);
        c.drawBitmap(Gfx.panel, null, rect, bmpP);
        bmpP.setAlpha(255);
        c.restore();
        stroke.setColor(0xFF050308);
        stroke.setStrokeWidth(4 * d);
        c.drawRoundRect(rect, 12 * d, 12 * d, stroke);
        stroke.setColor(0xFFB8913A);
        stroke.setStrokeWidth(2 * d);
        rect.set(l + 2 * d, t + 2 * d, l + w - 2 * d, t + h - 2 * d);
        c.drawRoundRect(rect, 10 * d, 10 * d, stroke);
        stroke.setColor(0x44FFE9A0);
        stroke.setStrokeWidth(1 * d);
        rect.set(l + 6 * d, t + 6 * d, l + w - 6 * d, t + h - 6 * d);
        c.drawRoundRect(rect, 8 * d, 8 * d, stroke);
        fill.setColor(0xFFD8B050);
        float[] cx = {l + 8 * d, l + w - 8 * d};
        float[] cy = {t + 8 * d, t + h - 8 * d};
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                path.reset();
                path.moveTo(cx[i], cy[j] - 4 * d);
                path.lineTo(cx[i] + 4 * d, cy[j]);
                path.lineTo(cx[i], cy[j] + 4 * d);
                path.lineTo(cx[i] - 4 * d, cy[j]);
                path.close();
                c.drawPath(path, fill);
            }
        }
    }

    void button(Canvas c, float l, float t, float w, float h, String label, int col, boolean enabled) {
        fill.setColor(0x99000000);
        rect.set(l + 2 * d, t + 3 * d, l + w + 2 * d, t + h + 3 * d);
        c.drawRoundRect(rect, 8 * d, 8 * d, fill);
        fill.setColor(enabled ? (0xFF000000 | (col & 0x00FFFFFF)) : 0xFF2A2830);
        rect.set(l, t, l + w, t + h);
        c.drawRoundRect(rect, 8 * d, 8 * d, fill);
        fill.setColor(enabled ? 0x30FFFFFF : 0x10FFFFFF);
        rect.set(l + 2 * d, t + 2 * d, l + w - 2 * d, t + h * 0.5f);
        c.drawRoundRect(rect, 6 * d, 6 * d, fill);
        stroke.setColor(enabled ? 0xFFD8B050 : 0xFF5A5560);
        stroke.setStrokeWidth(2 * d);
        rect.set(l, t, l + w, t + h);
        c.drawRoundRect(rect, 8 * d, 8 * d, stroke);
        text(c, label, l + w / 2, t + h / 2 + 5 * d, 13 * d, enabled ? 0xFFFFFFFF : 0xFF8A8590, 1f, true);
    }

    void buttonR(Canvas c, float[] r, String label, int col, boolean enabled) {
        button(c, r[0], r[1], r[2], r[3], label, col, enabled);
    }

    // =================================================================
    // world
    // =================================================================
    void drawGround(Canvas c, float camX, float camY, float vw, float vh) {
        int n = GameView.N;
        float ts = GameView.TS;
        int x0 = Math.max(0, (int) Math.floor(camX / ts));
        int x1 = Math.min(n - 1, (int) Math.floor((camX + vw) / ts));
        int y0 = Math.max(0, (int) Math.floor(camY / ts));
        int y1 = Math.min(n - 1, (int) Math.floor((camY + vh) / ts));
        torchN = 0;
        for (int ty = y0; ty <= y1; ty++) {
            for (int tx = x0; tx <= x1; tx++) {
                int h = hash(tx, ty);
                float l = tx * ts, t = ty * ts;
                rect.set(l, t, l + ts + 0.7f, t + ts + 0.7f);
                if (g.tiles[ty * n + tx] != 0) {
                    Bitmap tex;
                    if (g.inTown) {
                        int v = (h % 7 == 0) ? 4 + ((h >> 4) & 1) : (h & 3);
                        tex = Gfx.cobble[v];
                    } else {
                        tex = Gfx.floor[h & 7];
                    }
                    c.drawBitmap(tex, null, rect, bmpP);
                    if (!g.inTown) {
                        fill.setColor(biomeTint(g.biomeId(), 0x42));
                        c.drawRect(rect, fill);
                        drawBiomeFloorProps(c, tx, ty, l, t, ts, g.biomeId());
                    }
                } else {
                    boolean below = ty + 1 < n && g.tiles[(ty + 1) * n + tx] != 0;
                    Bitmap tex = below ? Gfx.wallFace[h & 3] : Gfx.wallTop[h % 3];
                    c.drawBitmap(tex, null, rect, bmpP);
                    if (!g.inTown) {
                        fill.setColor(biomeTint(g.biomeId(), below ? 0x58 : 0x48));
                        c.drawRect(rect, fill);
                    }
                    if (below && h % 29 == 0 && torchN < torch.length - 2) {
                        torch[torchN++] = l + ts / 2;
                        torch[torchN++] = t + ts - 20;
                    }
                }
            }
        }
        for (int i = 0; i + 1 < torchN; i += 2) {
            float f = (float) Math.sin(time * 9 + torch[i]) * 1.5f;
            float x = torch[i], y = torch[i + 1];
            stroke.setColor(0xFF2A2230);
            stroke.setStrokeWidth(4);
            c.drawLine(x, y + 12, x, y + 2, stroke);
            fill.setColor(0xFFFF8A2A);
            path.reset();
            path.moveTo(x - 5, y + 2);
            path.quadTo(x - 6, y - 8 + f, x, y - 14 + f);
            path.quadTo(x + 6, y - 8 + f, x + 5, y + 2);
            path.close();
            c.drawPath(path, fill);
            fill.setColor(0xFFFFE090);
            c.drawCircle(x, y - 2, 3, fill);
        }
        stroke.setColor(0xFF05030A);
        stroke.setStrokeWidth(10);
    }

    /** Android biome palette matching the desktop renderer. */
    int biomeTint(int biome, int alpha) {
        int rgb;
        switch (biome) {
            case 1: rgb = 0x00548E5B; break; // Black forest
            case 2: rgb = 0x005B9DD3; break; // Frozen crypts
            case 3: rgb = 0x00AE5B3A; break; // Ashen wastes
            default: rgb = 0x008A74A4; break; // Forgotten catacombs
        }
        return (alpha << 24) | rgb;
    }

    /**
     * Deterministic biome props are drawn on walkable floor tiles only.
     * They are decorative and never modify collision or dungeon generation.
     */
    void drawBiomeFloorProps(Canvas c, int tx, int ty, float x, float y, float size, int biome) {
        int h = hash(tx * 3 + 17, ty * 5 - 11);
        if (h % 5 != 0) return;
        int variant = (h >>> 7) & 3;
        float u = size / 48f;
        float left = x + 5f * u, top = y + 5f * u;
        float cx = x + size * 0.5f, cy = y + size * 0.5f;
        Paint.Style oldFill = fill.getStyle();
        Paint.Style oldStroke = stroke.getStyle();
        float oldWidth = stroke.getStrokeWidth();
        fill.setStyle(Paint.Style.FILL);
        stroke.setStyle(Paint.Style.STROKE);
        if (biome == 1) {
            // Black forest: creeping roots and tiny luminous fungi.
            stroke.setStrokeWidth(2.4f * u);
            stroke.setColor(0xB226492B);
            float edge = (variant & 1) == 0 ? x + 2f * u : x + size - 2f * u;
            c.drawLine(edge, y + 8f * u, cx, y + 22f * u, stroke);
            c.drawLine(cx, y + 22f * u, x + ((variant & 1) == 0 ? 17f : 31f) * u,
                    y + 42f * u, stroke);
            stroke.setColor(0xB2598743);
            c.drawLine(edge, y + 8f * u, cx, y + 22f * u, stroke);
            if (variant == 0 || variant == 2) {
                float bob = (float) Math.sin(time * 2.2f + tx * 0.7f + ty) * 1.4f * u;
                fill.setColor(0xD282CD67);
                c.drawOval(x + 29f * u, y + 29f * u + bob, x + 36f * u, y + 34f * u + bob, fill);
                c.drawOval(x + 36f * u, y + 33f * u + bob, x + 41f * u, y + 37f * u + bob, fill);
                fill.setColor(0xDCD5FFA6);
                c.drawCircle(x + 32f * u, y + 31f * u + bob, 1.3f * u, fill);
            }
        } else if (biome == 2) {
            // Frozen crypts: faceted crystal cluster with a moving glint.
            float base = y + 42f * u;
            float crystalX = cx + (variant - 1.5f) * 3f * u;
            fill.setColor(0xB0458BB7);
            path.reset();
            path.moveTo(crystalX - 10f*u, base); path.lineTo(crystalX - 5f*u, base - 20f*u);
            path.lineTo(crystalX - 3f*u, base); path.close(); c.drawPath(path, fill);
            path.reset();
            path.moveTo(crystalX - 3f*u, base); path.lineTo(crystalX + 3f*u, base - 28f*u);
            path.lineTo(crystalX + 8f*u, base); path.close(); c.drawPath(path, fill);
            path.reset();
            path.moveTo(crystalX + 4f*u, base); path.lineTo(crystalX + 10f*u, base - 16f*u);
            path.lineTo(crystalX + 14f*u, base); path.close(); c.drawPath(path, fill);
            stroke.setStrokeWidth(1.2f * u);
            stroke.setColor(0xD2C3EBFF);
            c.drawLine(crystalX + 3f*u, base - 26f*u, crystalX + 3f*u, base - 3f*u, stroke);
            c.drawLine(crystalX - 5f*u, base - 17f*u, crystalX - 4f*u, base - 3f*u, stroke);
            float shimmer = 0.5f + 0.5f * (float) Math.sin(time * 2.7f + tx * 0.8f + ty * 0.55f);
            fill.setColor(((65 + (int)(shimmer * 150)) << 24) | 0x00E8FAFF);
            c.drawCircle(crystalX + 3f*u, base - 20f*u, 2f*u, fill);
        } else if (biome == 3) {
            // Ashen wastes: glowing fissures and charred splinters.
            stroke.setStrokeWidth(2.2f * u);
            stroke.setColor(0xBE5F2A1E);
            c.drawLine(x + 7f*u, y + 10f*u, x + 19f*u, y + 22f*u, stroke);
            c.drawLine(x + 19f*u, y + 22f*u, x + 13f*u, y + 37f*u, stroke);
            c.drawLine(x + 19f*u, y + 22f*u, x + 39f*u, y + 32f*u, stroke);
            stroke.setStrokeWidth(1f * u);
            stroke.setColor(0xC0FF6F36);
            c.drawLine(x + 8f*u, y + 10f*u, x + 19f*u, y + 22f*u, stroke);
            c.drawLine(x + 19f*u, y + 22f*u, x + 14f*u, y + 34f*u, stroke);
            float glow = 0.65f + 0.35f * (float) Math.sin(time * 3.1f + tx + ty * 0.4f);
            fill.setColor(((Math.max(35, Math.min(150, (int)(glow * 150))) << 24)) | 0x00FFA04C);
            c.drawCircle(x + 19f*u, y + 22f*u, 2.5f*u, fill);
            path.reset();
            path.moveTo(x + 30f*u, y + 8f*u); path.lineTo(x + 38f*u, y + 17f*u);
            path.lineTo(x + 34f*u, y + 20f*u); path.close();
            fill.setColor(0xC0342722); c.drawPath(path, fill);
        } else {
            // Forgotten catacombs: old rune circles and a wandering spark.
            float pulse = 0.5f + 0.5f * (float) Math.sin(time * 2.1f + tx * 0.45f + ty * 0.6f);
            stroke.setStrokeWidth(1.5f * u);
            stroke.setColor(((90 + (int)(pulse * 95)) << 24) | 0x00937A5B);
            c.drawCircle(cx, cy, 12f*u, stroke);
            c.drawCircle(cx, cy, 7f*u, stroke);
            c.drawLine(cx, y + 10f*u, cx, y + 38f*u, stroke);
            c.drawLine(x + 10f*u, cy, x + 38f*u, cy, stroke);
            double angle = time * 0.9 + tx * 0.7 + ty;
            float sparkX = cx + (float)Math.cos(angle) * 13f*u;
            float sparkY = cy + (float)Math.sin(angle) * 13f*u;
            fill.setColor(((80 + (int)(pulse * 150)) << 24) | 0x00DAC69B);
            c.drawCircle(sparkX, sparkY, 2f*u, fill);
            stroke.setColor(0xA0CDBEA0);
            c.drawLine(x + 5f*u, y + 40f*u, x + 16f*u, y + 35f*u, stroke);
            c.drawLine(x + 13f*u, y + 35f*u, x + 17f*u, y + 37f*u, stroke);
        }
        fill.setStyle(oldFill);
        stroke.setStyle(oldStroke);
        stroke.setStrokeWidth(oldWidth);
    }

    /** Subtle screen-space particles make each dungeon biome immediately recognizable. */
    void drawBiomeAtmosphere(Canvas c) {
        if (g.inTown) return;
        int biome = g.biomeId();
        int color = biome == 1 ? 0x997FCB78 : (biome == 2 ? 0x99D8F2FF
                : (biome == 3 ? 0x99FF9860 : 0x998F7AC0));

        // Broad, slow-moving haze layers mirror the desktop atmosphere without
        // allocating bitmaps or touching the world/collision layers.
        int hazeRgb = biome == 1 ? 0x005CAA5F : biome == 2 ? 0x0070B7E0
                : biome == 3 ? 0x00CD6741 : 0x0084709D;
        for (int i = 0; i < 4; i++) {
            float radius = Math.max(90f * d, W * (0.20f + (i % 2) * 0.06f));
            float x = (float) ((i * 0.29f + time * (biome == 2 ? 0.012f : 0.018f)) % 1.25f) * W;
            float y = H * (0.48f + (i % 3) * 0.17f)
                    + (float) Math.sin(time * 0.22f + i * 2.1f) * 16f * d;
            int centerAlpha = biome == 2 ? 22 : 17;
            fill.setShader(new RadialGradient(x, y, radius,
                    new int[]{(centerAlpha << 24) | hazeRgb, (8 << 24) | hazeRgb, hazeRgb},
                    new float[]{0f, 0.62f, 1f}, Shader.TileMode.CLAMP));
            c.drawOval(x - radius, y - radius * 0.42f, x + radius, y + radius * 0.42f, fill);
        }
        fill.setShader(null);

        // Snow and ash drift at a different speed; forest and catacomb motes
        // remain soft points of light.
        if (biome == 2 || biome == 3) {
            for (int i = 0; i < 18; i++) {
                int h = hash(i * 97 + biome * 13, i * 31 + 5);
                float seed = (h % 10000) / 10000f;
                float x = (seed * W + time * (biome == 2 ? 34f : 17f) * d) % Math.max(1, W);
                float y = (i * 47f + time * (biome == 2 ? 52f : 18f) * d) % Math.max(1, H);
                stroke.setColor(biome == 2 ? 0xA6D8F2FF : 0x88FF9860);
                if (biome == 2) {
                    stroke.setStrokeWidth(1.2f * d);
                    c.drawLine(x, y, x - 2f * d, y + (9f + i % 5) * d, stroke);
                } else {
                    fill.setColor(0x66FF9860);
                    c.drawCircle(x, y, (1f + (i % 2) * 0.5f) * d, fill);
                }
            }
        }
        for (int i = 0; i < 34; i++) {
            int h = hash(i * 37 + biome * 101, i * 19 + 7);
            float x = h % Math.max(1, W);
            float speed = 8f + (h % 17);
            float y = (hash(i + 91, biome + 13) % Math.max(1, H)
                    + time * speed * (biome == 2 ? 0.55f : 1f)) % Math.max(1, H);
            fill.setColor(color);
            if (biome == 2) {
                stroke.setColor(color);
                stroke.setStrokeWidth(1.2f * d);
                c.drawLine(x, y, x - 3 * d, y + 7 * d, stroke);
            } else {
                float radius = (0.8f + (h % 3) * 0.45f) * d;
                c.drawCircle(x, y, radius, fill);
            }
        }
    }

    void drawStairs(Canvas c) {
        float sx = g.stairsX, sy = g.stairsY;
        for (int i = 0; i < 5; i++) {
            float s = 34 - i * 6;
            int base = g.stairsActive ? 30 + i * 10 : 46 + i * 6;
            fill.setColor(g.stairsActive ? (0xFF000000 | ((base) << 16) | ((base + 6) << 8) | (base + 40)) : (0xFF000000 | ((base + 20) << 16) | ((base - 16) << 8) | (base - 16)));
            rect.set(sx - s, sy - s, sx + s, sy + s);
            c.drawRoundRect(rect, 5, 5, fill);
        }
        fill.setColor(0xFF05040A);
        c.drawRect(sx - 8, sy - 8, sx + 8, sy + 8, fill);
        stroke.setColor(g.stairsActive ? 0xFF9ACBFF : 0xFFFF5050);
        stroke.setStrokeWidth(2);
        float pulse = 38 + (float) Math.sin(time * 3) * 3;
        c.drawCircle(sx, sy, pulse, stroke);
    }

    void drawTownDecor(Canvas c) {
        // portal pad
        float px = g.portalX, py = g.portalY;
        shadow(c, px, py + 10, 70);
        fill.setColor(0xFF24202E);
        c.drawCircle(px, py, 58, fill);
        stroke.setStrokeWidth(4);
        stroke.setColor(0xFFB8913A);
        c.drawCircle(px, py, 58, stroke);
        stroke.setStrokeWidth(2);
        stroke.setColor(0xFF6EAAFF);
        for (int k = 0; k < 3; k++) {
            float rr = 46 - k * 11;
            rect.set(px - rr, py - rr, px + rr, py + rr);
            c.drawArc(rect, time * (60 + k * 40) * (k % 2 == 0 ? 1 : -1), 110, false, stroke);
            c.drawArc(rect, time * (60 + k * 40) * (k % 2 == 0 ? 1 : -1) + 180, 110, false, stroke);
        }
        fill.setColor(0xAA9AC8FF);
        c.drawCircle(px, py, 12 + (float) Math.sin(time * 4) * 2, fill);
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(px, py, 5, fill);
        // lamps
        for (int i = 0; i < g.lamps.size(); i++) {
            float[] lp = g.lamps.get(i);
            shadow(c, lp[0], lp[1] + 6, 14);
            stroke.setColor(0xFF2A2630);
            stroke.setStrokeWidth(5);
            c.drawLine(lp[0], lp[1] + 4, lp[0], lp[1] - 46, stroke);
            fill.setColor(0xFF3A3640);
            c.drawRect(lp[0] - 8, lp[1] - 62, lp[0] + 8, lp[1] - 44, fill);
            float f = (float) Math.sin(time * 7 + lp[0]) * 1.2f;
            fill.setColor(0xFFFFD070);
            c.drawRect(lp[0] - 5, lp[1] - 59 + f * 0.3f, lp[0] + 5, lp[1] - 47, fill);
            fill.setColor(0xFFFFF4C0);
            c.drawRect(lp[0] - 2, lp[1] - 56, lp[0] + 2, lp[1] - 50, fill);
        }
    }

    void drawBuildings(Canvas c) {
        float ts = GameView.TS;
        for (int i = 0; i < g.buildings.length; i++) {
            int[] b = g.buildings[i];
            rect.set(b[0] * ts, b[1] * ts, (b[0] + b[2]) * ts, (b[1] + b[3]) * ts);
            c.drawBitmap(Gfx.bld[b[4]], null, rect, bmpP);
        }
    }

    void drawLoot(Canvas c) {
        for (int i = 0; i < g.loots.size(); i++) {
            Loot l = g.loots.get(i);
            float b = (float) Math.sin(time * 4 + l.bob) * 3;
            shadow(c, l.x, l.y + 6, 10);
            if (l.kind == 0) {
                fill.setColor(0xFFB8860B);
                c.drawCircle(l.x, l.y + b, 7.5f, fill);
                fill.setColor(0xFFE8B923);
                c.drawCircle(l.x, l.y + b, 6, fill);
                fill.setColor(0xFFFFEE90);
                c.drawCircle(l.x - 2, l.y + b - 2, 2.5f, fill);
            } else if (l.kind == 3) {
                shadow(c, l.x, l.y + 5, 16);
                fill.setColor(0xFF49301F);
                rect.set(l.x - 15, l.y - 10 + b, l.x + 15, l.y + 11 + b);
                c.drawRoundRect(rect, 4, 4, fill);
                fill.setColor(0xFFB77B2D);
                rect.set(l.x - 16, l.y - 4 + b, l.x + 16, l.y + 1 + b);
                c.drawRect(rect, fill);
                fill.setColor(0xFFFFD978);
                c.drawRect(l.x - 2, l.y - 5 + b, l.x + 2, l.y + 3 + b, fill);
                stroke.setColor(0xFFFFD978);
                stroke.setStrokeWidth(1.5f);
                c.drawRoundRect(l.x - 16, l.y - 11 + b, l.x + 16, l.y + 12 + b, 4, 4, stroke);
            } else if (l.kind == 1) {
                fill.setColor(0xFF7A0E0E);
                c.drawCircle(l.x, l.y + b, 9, fill);
                fill.setColor(0xFFD01818);
                c.drawCircle(l.x, l.y + b, 7.5f, fill);
                fill.setColor(0xAAFF9A9A);
                c.drawCircle(l.x - 2.5f, l.y + b - 3, 3, fill);
            } else {
                int col = GameView.RARITY_COL[l.item.rarity];
                for (int k = 0; k < 3; k++) {
                    fill.setColor((col & 0x00FFFFFF) | ((0x40 - k * 0x12) << 24));
                    c.drawRect(l.x - 8 + k * 2, l.y - 40 - k * 28, l.x + 8 - k * 2, l.y, fill);
                }
                fill.setColor(0xFF1A1620);
                rect.set(l.x - 12, l.y + b - 12, l.x + 12, l.y + b + 12);
                c.drawRoundRect(rect, 5, 5, fill);
                stroke.setColor(col);
                stroke.setStrokeWidth(2);
                c.drawRoundRect(rect, 5, 5, stroke);
                icon(c, Gfx.slotIcon(l.item.slot, g.cls), l.x, l.y + b, 8, col);
                text(c, g.itemName(l.item), l.x, l.y - 20, 12, col, 1f, true);
            }
        }
    }

    void drawProjectiles(Canvas c) {
        for (int i = 0; i < g.projs.size(); i++) {
            Proj p = g.projs.get(i);
            fill.setColor(0x44FF5A1E);
            c.drawCircle(p.x, p.y, 13, fill);
            fill.setColor(0xFFFF7A22);
            c.drawCircle(p.x, p.y, 7.5f, fill);
            fill.setColor(0xFFFFE090);
            c.drawCircle(p.x, p.y, 4, fill);
        }
        for (int i = 0; i < g.pprojs.size(); i++) {
            PProj p = g.pprojs.get(i);
            if (p.kind == 0) {
                fill.setColor(0x5570B8FF);
                c.drawCircle(p.x, p.y, 13, fill);
                fill.setColor(0xFF3A8AE0);
                c.drawCircle(p.x, p.y, 7.5f, fill);
                fill.setColor(0xFFD8F2FF);
                c.drawCircle(p.x, p.y, 4, fill);
            } else {
                float l = (float) Math.sqrt(p.vx * p.vx + p.vy * p.vy) + 0.001f;
                float ux = p.vx / l, uy = p.vy / l;
                stroke.setColor(0x66FFFFFF);
                stroke.setStrokeWidth(2);
                c.drawLine(p.x - ux * 30, p.y - uy * 30, p.x - ux * 14, p.y - uy * 14, stroke);
                stroke.setColor(0xFFE8D8A0);
                stroke.setStrokeWidth(3);
                c.drawLine(p.x - ux * 14, p.y - uy * 14, p.x + ux * 6, p.y + uy * 6, stroke);
                fill.setColor(0xFFF4F4F4);
                path.reset();
                path.moveTo(p.x + ux * 12, p.y + uy * 12);
                path.lineTo(p.x + ux * 4 - uy * 4, p.y + uy * 4 + ux * 4);
                path.lineTo(p.x + ux * 4 + uy * 4, p.y + uy * 4 - ux * 4);
                path.close();
                c.drawPath(path, fill);
            }
        }
    }

    // additive glows (world coordinates)
    void drawGlows(Canvas c) {
        for (int i = 0; i + 1 < torchN; i += 2) {
            float f = 0.85f + 0.15f * (float) Math.sin(time * 9 + torch[i]);
            glow(c, Gfx.G_WARM, torch[i], torch[i + 1], 120 * f, 150);
        }
        if (g.inTown) {
            for (int i = 0; i < g.lamps.size(); i++) {
                float[] lp = g.lamps.get(i);
                float f = 0.9f + 0.1f * (float) Math.sin(time * 7 + lp[0]);
                glow(c, Gfx.G_WARM, lp[0], lp[1] - 52, 110 * f, 140);
            }
            glow(c, Gfx.G_COOL, g.portalX, g.portalY, 130 + (float) Math.sin(time * 3) * 8, 170);
            float ts = GameView.TS, sc = ts / Gfx.TEX;
            int[] sb = g.buildings[0];
            glow(c, Gfx.G_WARM, sb[0] * ts + 106 * sc, sb[1] * ts + 266 * sc, 70, 190);
            glow(c, Gfx.G_WARM, sb[0] * ts + 372 * sc, sb[1] * ts + 12 * sc, 60 + (float) Math.sin(time * 8) * 6, 190);
            int[] jb = g.buildings[1];
            glow(c, Gfx.G_COOL, jb[0] * ts + 124 * sc, jb[1] * ts + 270 * sc, 80, 120);
            int[] hb = g.buildings[3];
            glow(c, Gfx.G_COOL, hb[0] * ts + 240 * sc, hb[1] * ts + 52 * sc, 90 + (float) Math.sin(time * 2) * 6, 190);
            glow(c, Gfx.G_WARM, hb[0] * ts + 90 * sc, hb[1] * ts + (256 - 160) * sc + 160 * sc, 60, 150);
            glow(c, Gfx.G_WARM, hb[0] * ts + 390 * sc, hb[1] * ts + (256 - 160) * sc + 160 * sc, 60, 150);
        } else {
            glow(c, g.stairsActive ? Gfx.G_COOL : Gfx.G_RED, g.stairsX, g.stairsY, 110, 150);
        }
        for (int i = 0; i < g.projs.size(); i++) {
            Proj p = g.projs.get(i);
            glow(c, Gfx.G_WARM, p.x, p.y, 50, 200);
        }
        for (int i = 0; i < g.pprojs.size(); i++) {
            PProj p = g.pprojs.get(i);
            glow(c, p.kind == 0 ? Gfx.G_COOL : Gfx.G_GOLD, p.x, p.y, 40, 170);
        }
        for (int i = 0; i < g.loots.size(); i++) {
            Loot l = g.loots.get(i);
            if (l.kind == 0) glow(c, Gfx.G_GOLD, l.x, l.y, 24, 130);
            else if (l.kind == 1) glow(c, Gfx.G_RED, l.x, l.y, 30, 150);
            else {
                int r = l.item.rarity;
                glow(c, r == 3 ? Gfx.G_WARM : (r == 2 ? Gfx.G_GOLD : (r == 1 ? Gfx.G_COOL : Gfx.G_GREEN)), l.x, l.y, 46, 170);
            }
        }
        for (int i = 0; i < g.enemies.size(); i++) {
            Enemy e = g.enemies.get(i);
            if (e.dead) continue;
            if (e.type == GameView.T_BOSS) glow(c, Gfx.G_RED, e.x, e.y - 10, e.r * 3.2f, 140);
            else if (e.aggro) glow(c, e.type == GameView.T_ARCHER ? Gfx.G_GREEN : Gfx.G_RED, e.x, e.y - e.r * 0.8f, e.r * 1.6f, 60);
        }
        if (g.townChannel > 0) glow(c, Gfx.G_COOL, g.px, g.py, 90, 200);
        if (g.invT > 0) glow(c, Gfx.G_COOL, g.px, g.py, 60, 180);
        if (g.compType >= 0 && g.compType == 2) glow(c, Gfx.G_GREEN, g.compX, g.compY - 20, 40, 80);
    }

    // =================================================================
    // lighting
    // =================================================================
    void light(float x, float y, float r, float camX, float camY, float z, float ms) {
        float sx = (x - camX) * z * ms, sy = (y - camY) * z * ms, rs = r * z * ms;
        rect2.set(sx - rs, sy - rs, sx + rs, sy + rs);
        darkCv.drawBitmap(Gfx.light, null, rect2, outP);
    }

    void drawLighting(Canvas c, float camX, float camY, float z) {
        if (darkBmp == null) return;
        float ms = darkBmp.getWidth() / (float) W;
        darkBmp.eraseColor(g.inTown ? 0xA0101830 : 0xE2070510);
        float flick = 1f + 0.03f * (float) Math.sin(time * 11);
        light(g.px, g.py, (g.inTown ? 420f : 310f) * flick, camX, camY, z, ms);
        for (int i = 0; i + 1 < torchN; i += 2) light(torch[i], torch[i + 1], 175f, camX, camY, z, ms);
        if (g.inTown) {
            for (int i = 0; i < g.lamps.size(); i++) {
                float[] lp = g.lamps.get(i);
                light(lp[0], lp[1] - 50, 220f, camX, camY, z, ms);
            }
            light(g.portalX, g.portalY, 240f, camX, camY, z, ms);
            for (int i = 0; i < 4; i++) light(g.npcPos[i][0], g.npcPos[i][1], 130f, camX, camY, z, ms);
        } else {
            light(g.stairsX, g.stairsY, 170f, camX, camY, z, ms);
        }
        for (int i = 0; i < g.projs.size(); i++) light(g.projs.get(i).x, g.projs.get(i).y, 120f, camX, camY, z, ms);
        for (int i = 0; i < g.pprojs.size(); i++) light(g.pprojs.get(i).x, g.pprojs.get(i).y, 110f, camX, camY, z, ms);
        for (int i = 0; i < g.loots.size(); i++) {
            Loot l = g.loots.get(i);
            if (l.kind == 2 && l.item.rarity >= 2) light(l.x, l.y, 100f, camX, camY, z, ms);
        }
        for (int i = 0; i < g.enemies.size(); i++) {
            Enemy e = g.enemies.get(i);
            if (!e.dead && e.type == GameView.T_BOSS) light(e.x, e.y, 200f, camX, camY, z, ms);
        }
        if (g.compType >= 0) light(g.compX, g.compY, 110f, camX, camY, z, ms);
        rect.set(0, 0, W, H);
        c.drawBitmap(darkBmp, null, rect, bmpP);
    }

    void drawMotes(Canvas c) {
        for (int i = 0; i < 36; i++) {
            float sx = (hash(i, 3) % 1000) / 1000f, sy = (hash(i, 9) % 1000) / 1000f;
            float spd = 6 + (hash(i, 5) % 10);
            float x = ((sx * W + time * spd * d * 0.6f) % W);
            float y = ((sy * H - time * spd * d) % H + H) % H;
            float a = 0.25f + 0.25f * (float) Math.sin(time * 2 + i);
            fill.setColor(((int) (a * 255) << 24) | (g.inTown ? 0x00FFE0A0 : 0x00FF9A50));
            c.drawCircle(x, y, (1f + (i % 3) * 0.5f) * d, fill);
        }
    }

    // =================================================================
    // characters
    // =================================================================
    void drawPlayer(Canvas c) {
        float bob = (float) Math.sin(time * 14) * (g.moving ? 2f : 0.6f);
        float swing = g.atkAnim > 0 ? 1f - g.atkAnim / GameView.ATK_ANIM : -1f;
        drawHero(c, g.px, g.py, g.cls, g.faceX, g.faceY, swing, bob, g.moving, g.dashT > 0);
        if (g.hurtFlash > 0.1f) {
            fill.setColor(0x66FF0000);
            c.drawCircle(g.px, g.py - 4 + bob, 18, fill);
        }
        if (g.dashT > 0) {
            fill.setColor(0x55B0C4FF);
            c.drawCircle(g.px - g.dashDx * 20, g.py - g.dashDy * 20, 16, fill);
        }
        if (g.invT > 0) {
            stroke.setColor(0xAA70B8FF);
            stroke.setStrokeWidth(2);
            c.drawCircle(g.px, g.py - 4, 25, stroke);
        }
        if (g.townChannel > 0) {
            stroke.setColor(0xFF9AC8FF);
            stroke.setStrokeWidth(3);
            float k = 1f - g.townChannel / 2.5f;
            rect.set(g.px - 34, g.py - 34, g.px + 34, g.py + 34);
            c.drawArc(rect, time * 200, 360 * k, false, stroke);
        }
    }

    void drawHero(Canvas c, float x, float y, int cl, float fx, float fy, float swing, float bob, boolean walking, boolean dash) {
        float ang = (float) Math.atan2(fy, fx);
        // Class previews are rendered before a campaign exists, so equipment
        // may not have been allocated yet. Treat that state as an empty loadout.
        Item[] equippedItems = g.equip;
        int equipmentSlots = equippedItems == null ? 0 : equippedItems.length;
        int[] gearVisualKeys = new int[equipmentSlots];
        int[] gearRarities = new int[equipmentSlots];
        for (int slot = 0; slot < equipmentSlots; slot++) {
            Item item = equippedItems[slot];
            if (item != null) {
                int nameKey = item.name == null ? 0 : item.name.hashCode();
                gearVisualKeys[slot] = nameKey ^ (item.setId * 0x45D9F3B)
                        ^ (item.plus * 0x119DE1F3) ^ (item.sockets * 0x3449)
                        ^ (item.gem[0] * 0x27D4EB2D) ^ (item.gem[1] * 0x165667B1);
                if (gearVisualKeys[slot] == 0) gearVisualKeys[slot] = slot + 1;
                gearRarities[slot] = item.rarity;
            }
        }
        CharacterForge.Appearance forge = CharacterForge.generate(
                CharacterForge.equipmentSeed(g.appearanceSeed ^ (cl * 0x9E3779B97F4A7C15L),
                        gearVisualKeys, gearRarities), cl, CharacterForge.RARE);
        shadow(c, x, y + 14, 24);
        float step = walking ? (float) Math.sin(time * 14) : 0f;
        // legs and boots
        int boot = cl == 0 ? 0xFF3A3F4C : (cl == 1 ? 0xFF2A2030 : 0xFF4A3524);
        float stride = walking ? step * 2.2f : 0f;
        float leftX = x - 10 + stride, rightX = x + 3 - stride;
        float leftY = y + 2 + step * 3, rightY = y + 2 - step * 3;
        fill.setColor(boot);
        rect.set(leftX, leftY, leftX + 7, leftY + 14);
        c.drawRoundRect(rect, 3, 3, fill);
        rect.set(rightX, rightY, rightX + 7, rightY + 14);
        c.drawRoundRect(rect, 3, 3, fill);
        stroke.setColor(0x990F0D14);
        stroke.setStrokeWidth(1.5f);
        c.drawLine(leftX + 1, leftY + 13, leftX + 6, leftY + 13, stroke);
        c.drawLine(rightX + 1, rightY + 13, rightX + 6, rightY + 13, stroke);
        fill.setColor(0x55FFFFFF);
        c.drawRect(leftX + 1, leftY + 2, leftX + 3, leftY + 9, fill);
        c.drawRect(rightX + 1, rightY + 2, rightX + 3, rightY + 9, fill);
        fill.setColor(0x99D8B070);
        c.drawOval(leftX + 2 + fx * 1.5f, leftY + 10 + fy * 1.5f,
                leftX + 5 + fx * 1.5f, leftY + 12 + fy * 1.5f, fill);
        c.drawOval(rightX + 2 + fx * 1.5f, rightY + 10 + fy * 1.5f,
                rightX + 5 + fx * 1.5f, rightY + 12 + fy * 1.5f, fill);

        float qx = -fy, qy = fx;
        float flutter = (float) Math.sin(time * 9) * (walking ? 4f : 1.5f);
        fill.setColor(cl == 0 ? 0xFF8A1C1C : (cl == 1 ? 0xFF2A3A8A : 0xFF2F5A2A));
        path.reset();
        if (cl == 1) {
            path.moveTo(x - 14, y - 6 + bob);
            path.lineTo(x + 14, y - 6 + bob);
            path.lineTo(x + 22 + flutter * 0.5f, y + 16);
            path.lineTo(x - 22 - flutter * 0.5f, y + 16);
            path.close();
        } else {
            path.moveTo(x + qx * 13, y - 8 + qy * 13 + bob);
            path.lineTo(x - qx * 13, y - 8 - qy * 13 + bob);
            path.lineTo(x - fx * 34 + qx * flutter, y + 8 - fy * 34 + qy * flutter);
            path.close();
        }
        c.drawPath(path, fill);
        fill.setColor(0x33000000);
        path.reset();
        path.moveTo(x, y - 6 + bob);
        path.lineTo(x - fx * 34 + qx * flutter, y + 8 - fy * 34 + qy * flutter);
        path.lineTo(x - qx * 13, y - 8 - qy * 13 + bob);
        path.close();
        if (cl != 1) c.drawPath(path, fill);

        // Human silhouette: articulated arms, shaped torso and separate legs.
        int body = 0xFF000000 | (forge.primaryColor & 0x00FFFFFF);
        int outline = 0xFF000000 | (forge.metalColor & 0x00FFFFFF);
        float armY = y - 10 + bob;
        float armSwing = walking ? step * 4.2f : 0f;
        float leftElbowX = x - 15f - fx * 1.5f - armSwing * .55f;
        float rightElbowX = x + 15f + fx * 1.5f + armSwing * .55f;
        float leftElbowY = y - 2f + bob + step * 1.2f;
        float rightElbowY = y - 2f + bob - step * 1.2f;
        float leftHandX = x - 17f - fx * 3f - armSwing;
        float leftHandY = y + 1f + bob - fy * 3f + step * 1.5f;
        float rightHandX = x + 17f + fx * 3f + armSwing;
        float rightHandY = y + 1f + bob + fy * 3f - step * 1.5f;
        stroke.setColor(0xFF241E20);
        stroke.setStrokeWidth(8f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        c.drawLine(x - 11f, armY, leftElbowX, leftElbowY, stroke);
        c.drawLine(leftElbowX, leftElbowY, leftHandX, leftHandY, stroke);
        c.drawLine(x + 11f, armY, rightElbowX, rightElbowY, stroke);
        c.drawLine(rightElbowX, rightElbowY, rightHandX, rightHandY, stroke);
        stroke.setColor(body);
        stroke.setStrokeWidth(cl == 0 ? 6.5f : 5f);
        c.drawLine(x - 11f, armY, leftElbowX, leftElbowY, stroke);
        c.drawLine(leftElbowX, leftElbowY, leftHandX, leftHandY, stroke);
        c.drawLine(x + 11f, armY, rightElbowX, rightElbowY, stroke);
        c.drawLine(rightElbowX, rightElbowY, rightHandX, rightHandY, stroke);
        fill.setColor(body);
        c.drawCircle(leftElbowX, leftElbowY, 2.7f, fill);
        c.drawCircle(rightElbowX, rightElbowY, 2.7f, fill);
        fill.setColor(0xFFE0B48C);
        c.drawCircle(leftHandX, leftHandY, 3.2f, fill);
        c.drawCircle(rightHandX, rightHandY, 3.2f, fill);
        float shoulderHalf = (cl == 0 ? 14f : (cl == 1 ? 10f : 11f)) * forge.shoulderWidth;
        float waistHalf = (cl == 0 ? 9f : (cl == 1 ? 8f : 8.5f)) * forge.torsoScale;
        float hemHalf = (cl == 1 ? 15f : (cl == 0 ? 10f : 9f)) * forge.torsoScale;
        fill.setColor(0xFFE0B48C);
        rect.set(x - 4f, y - 24f + bob, x + 4f, y - 16f + bob);
        c.drawRect(rect, fill);
        fill.setColor(body);
        path.reset();
        path.moveTo(x - shoulderHalf, y - 18f + bob);
        path.quadTo(x, y - 23f + bob, x + shoulderHalf, y - 18f + bob);
        path.lineTo(x + waistHalf, y - 3f + bob);
        path.lineTo(x + hemHalf, y + 8f + bob);
        path.lineTo(x - hemHalf, y + 8f + bob);
        path.lineTo(x - waistHalf, y - 3f + bob);
        path.close();
        c.drawPath(path, fill);
        stroke.setColor(outline);
        stroke.setStrokeWidth(2f);
        c.drawPath(path, stroke);
        fill.setColor(0x30000000);
        path.reset();
        path.moveTo(x + 1f, y - 16f + bob);
        path.lineTo(x + waistHalf - 1f, y - 3f + bob);
        path.lineTo(x + hemHalf - 2f, y + 7f + bob);
        path.lineTo(x + 2f, y + 7f + bob);
        path.close();
        c.drawPath(path, fill);
        // belt
        stroke.setColor(0xFF2A1C14);
        stroke.setStrokeWidth(3);
        c.drawLine(x - 12, y + 2 + bob, x + 12, y + 2 + bob, stroke);
        fill.setColor(0xFFD8B050);
        c.drawRect(x - 2.5f, y - 0.5f + bob, x + 2.5f, y + 4.5f + bob, fill);
        // chest highlight
        fill.setColor(0x44FFFFFF);
        c.drawCircle(x - 6, y - 12 + bob, 5, fill);
        // shoulders
        if (cl == 0) {
            fill.setColor(0xFFA8B4CC);
            c.drawCircle(x - 15, y - 11 + bob, 6, fill);
            c.drawCircle(x + 15, y - 11 + bob, 6, fill);
            stroke.setColor(0xFF4A5368);
            stroke.setStrokeWidth(2);
            c.drawCircle(x - 15, y - 11 + bob, 6, stroke);
            c.drawCircle(x + 15, y - 11 + bob, 6, stroke);
        } else if (cl == 2) {
            stroke.setColor(0xFF4A3524);
            stroke.setStrokeWidth(3);
            c.drawLine(x - 12, y - 16 + bob, x + 10, y + 2 + bob, stroke);
        }
        // head
        float hx = x + fx * 3, hy = y - 24 + bob + fy * 2;
        float headRadius = 9f * forge.headScale;
        int skinColor = 0xFF000000 | (forge.skinTone > 1.04f ? 0xFFECC49B : (forge.skinTone < 0.94f ? 0xFFB87955 : 0xFFE0B48C));
        fill.setColor(skinColor);
        c.drawCircle(hx, hy, headRadius, fill);
        fill.setColor(0x22000000);
        rect.set(hx - 9, hy - 2, hx + 9, hy + 9);
        c.drawArc(rect, 0, 180, true, fill);
        // Face: eyes, brows, nose and mouth make the head read as a person at game scale.
        float eyeY = hy - 1f + fy * 1.2f;
        fill.setColor(0xFF000000 | (forge.eyeColor & 0x00FFFFFF));
        c.drawCircle(hx - 3.2f + fx, eyeY, 1.15f, fill);
        c.drawCircle(hx + 3.2f + fx, eyeY, 1.15f, fill);
        fill.setColor(0xFF241A18);
        c.drawCircle(hx - 3.2f + fx, eyeY, 0.48f, fill);
        c.drawCircle(hx + 3.2f + fx, eyeY, 0.48f, fill);
        stroke.setColor(0xFF493027);
        stroke.setStrokeWidth(0.9f);
        c.drawLine(hx - 5f, eyeY - 2f, hx - 2f, eyeY - 2.4f, stroke);
        c.drawLine(hx + 2f, eyeY - 2.4f, hx + 5f, eyeY - 2f, stroke);
        fill.setColor(0x66834D3C);
        c.drawCircle(hx + fx * 2f, hy + 2.2f, 1.1f, fill);
        stroke.setColor(0xFF704438);
        stroke.setStrokeWidth(0.8f);
        c.drawLine(hx - 2f, hy + 5f, hx + 2f, hy + 5f, stroke);
        // Procedural hair silhouette varies with the generated appearance.
        int hairColor = 0xFF000000 | (forge.hairColor & 0x00FFFFFF);
        if (forge.hairStyle == CharacterForge.HAIR_LONG) {
            fill.setColor(hairColor);
            rect.set(hx - 10f, hy - 7f, hx + 10f, hy + 13f);
            c.drawRoundRect(rect, 5f, 5f, fill);
        } else if (forge.hairStyle == CharacterForge.HAIR_MOHAWK) {
            fill.setColor(hairColor);
            path.reset(); path.moveTo(hx - 3f, hy - 7f); path.lineTo(hx, hy - 15f);
            path.lineTo(hx + 3f, hy - 7f); path.close(); c.drawPath(path, fill);
        } else if (forge.hairStyle == CharacterForge.HAIR_SHORT) {
            fill.setColor(hairColor);
            rect.set(hx - 8f, hy - 10f, hx + 8f, hy - 3f);
            c.drawArc(rect, 180, 180, true, fill);
        }
        if (cl == 0) {
            fill.setColor(0xFF6B778F);
            rect.set(hx - 10, hy - 10, hx + 10, hy + 10);
            c.drawArc(rect, 180, 180, true, fill);
            fill.setColor(0xFFA8B4CC);
            c.drawRect(hx - 10, hy - 2, hx + 10, hy + 1, fill);
            fill.setColor(0xFFC03030);
            path.reset();
            path.moveTo(hx - 2, hy - 10);
            path.quadTo(hx - 4 - flutter * 0.3f, hy - 20, hx - 11 - flutter, hy - 14);
            path.lineTo(hx - 1, hy - 8);
            path.close();
            c.drawPath(path, fill);
        } else if (cl == 1) {
            fill.setColor(0xFF22306E);
            path.reset();
            path.moveTo(hx - 13, hy - 3);
            path.lineTo(hx + 13, hy - 3);
            path.lineTo(hx + 3 + flutter * 0.4f, hy - 30);
            path.close();
            c.drawPath(path, fill);
            fill.setColor(0xFF3A4FA0);
            c.drawRect(hx - 13, hy - 5, hx + 13, hy - 2, fill);
            fill.setColor(0xFFFFD24A);
            c.drawCircle(hx + 2, hy - 13, 2, fill);
        } else {
            fill.setColor(0xFF2F5A2A);
            rect.set(hx - 12, hy - 12, hx + 12, hy + 10);
            c.drawArc(rect, 180, 180, true, fill);
            fill.setColor(0xFF3C7034);
            c.drawRect(hx - 12, hy - 2, hx - 7, hy + 6, fill);
            c.drawRect(hx + 7, hy - 2, hx + 12, hy + 6, fill);
            fill.setColor(0xFFE8D8A0);
            c.drawRect(hx + 4, hy - 19, hx + 6.5f, hy - 9, fill);
        }

        if (gearVisualKeys == null || gearVisualKeys.length == 0 || gearVisualKeys[0] == 0) {
        float cy0 = y - 6 + bob;
        if (cl == 0) {
            float sa = swing >= 0 ? ang + (-1.1f + 2.2f * swing) : ang + 0.55f;
            float cx = x + (float) Math.cos(sa) * 15, cy = cy0 + (float) Math.sin(sa) * 15;
            float ex = x + (float) Math.cos(sa) * 58, ey = cy0 + (float) Math.sin(sa) * 58;
            stroke.setColor(0xFF4A2E18);
            stroke.setStrokeWidth(6);
            c.drawLine(x + (float) Math.cos(sa) * 6, cy0 + (float) Math.sin(sa) * 6, cx, cy, stroke);
            stroke.setColor(0xFFD8B050);
            stroke.setStrokeWidth(4);
            c.drawLine(cx - (float) Math.sin(sa) * 6, cy + (float) Math.cos(sa) * 6, cx + (float) Math.sin(sa) * 6, cy - (float) Math.cos(sa) * 6, stroke);
            stroke.setColor(0xFF8A94A6);
            stroke.setStrokeWidth(6);
            c.drawLine(cx, cy, ex, ey, stroke);
            stroke.setColor(0xFFEFF4FB);
            stroke.setStrokeWidth(3);
            c.drawLine(cx, cy, ex, ey, stroke);
            if (swing >= 0) {
                rect.set(x - 72, cy0 - 72, x + 72, cy0 + 72);
                int al = (int) (200 * (1f - swing));
                stroke.setColor(0x00FFFFFF | (al << 24));
                stroke.setStrokeWidth(10);
                c.drawArc(rect, (float) Math.toDegrees(ang) - 63, 126 * swing, false, stroke);
                stroke.setColor(0x00BFD8FF | ((al / 2) << 24));
                stroke.setStrokeWidth(18);
                rect.set(x - 66, cy0 - 66, x + 66, cy0 + 66);
                c.drawArc(rect, (float) Math.toDegrees(ang) - 63, 126 * swing, false, stroke);
            }
        } else if (cl == 1) {
            float sa = ang + 0.45f;
            float bx = x + (float) Math.cos(sa) * 10, by = cy0 + (float) Math.sin(sa) * 10;
            float tx = x + (float) Math.cos(sa) * 46, ty = cy0 + (float) Math.sin(sa) * 46;
            stroke.setColor(0xFF6B4A2B);
            stroke.setStrokeWidth(4);
            c.drawLine(bx, by, tx, ty, stroke);
            float orb = swing >= 0 ? 9 : 6 + (float) Math.sin(time * 5);
            fill.setColor(0x4466E0FF);
            c.drawCircle(tx, ty, orb + 6, fill);
            fill.setColor(0xFF58C8FF);
            c.drawCircle(tx, ty, orb, fill);
            fill.setColor(0xFFE8FAFF);
            c.drawCircle(tx - 1.5f, ty - 1.5f, orb * 0.4f, fill);
        } else {
            float bx = x + fx * 24, by = cy0 + fy * 24;
            rect.set(bx - 18, by - 18, bx + 18, by + 18);
            stroke.setColor(0xFF7A5230);
            stroke.setStrokeWidth(4);
            float deg = (float) Math.toDegrees(ang);
            c.drawArc(rect, deg - 70, 140, false, stroke);
            float a1 = (float) Math.toRadians(deg - 70), a2 = (float) Math.toRadians(deg + 70);
            float pull = swing >= 0 ? 0 : 5;
            stroke.setColor(0xFFE8E0D0);
            stroke.setStrokeWidth(1.5f);
            c.drawLine(bx + (float) Math.cos(a1) * 18, by + (float) Math.sin(a1) * 18, bx - fx * pull, by - fy * pull, stroke);
            c.drawLine(bx - fx * pull, by - fy * pull, bx + (float) Math.cos(a2) * 18, by + (float) Math.sin(a2) * 18, stroke);
        }
        }
        drawForgeDetails(c, x, y, fx, fy, bob, forge, gearVisualKeys, gearRarities);
    }

    /** Draws the same generated cosmetic recipe on the Android renderer. */
    void drawForgeDetails(Canvas c, float x, float y, float fx, float fy, float bob,
                          CharacterForge.Appearance a, int[] equipmentKeys, int[] equipmentRarities) {
        float shoulder = 15f * a.shoulderWidth;
        float hx = x + fx * 3f, hy = y - 24f + bob + fy * 2f;
        stroke.setColor(0xFF000000 | a.primaryColor);
        stroke.setStrokeWidth(3f);
        rect.set(x - 13, y - 17 + bob, x + 13, y + 8 + bob);
        c.drawArc(rect, 205, 130, false, stroke);
        stroke.setColor(0xFF000000 | a.secondaryColor);
        stroke.setStrokeWidth(3f);
        c.drawLine(x - 9, y - 12 + bob, x + 9, y - 12 + bob, stroke);
        for (int side : new int[]{-1, 1}) {
            float sx = x + side * shoulder, sy = y - 12f + bob;
            fill.setColor(0xFF000000 | a.primaryColor);
            c.drawCircle(sx, sy, 6f, fill);
            stroke.setColor(0xFF000000 | a.metalColor);
            stroke.setStrokeWidth(1.5f);
            c.drawCircle(sx, sy, 6f, stroke);
            fill.setColor(0xFF000000 | a.accentColor);
            c.drawCircle(sx, sy, 1.7f, fill);
        }
        fill.setColor(0xFF000000 | a.metalColor);
        c.drawCircle(x, y - 10.3f + bob, 3.2f, fill);
        fill.setColor(0xFF000000 | a.accentColor);
        c.drawCircle(x, y - 10.3f + bob, 1.6f, fill);

        // Distinct chest construction for plate, mail, leather and robe archetypes.
        if (a.armorStyle == CharacterForge.ARMOR_HEAVY) {
            fill.setColor(0xFF000000 | a.metalColor);
            path.reset();
            path.moveTo(x - 9f, y - 16f + bob);
            path.lineTo(x, y - 19f + bob);
            path.lineTo(x + 9f, y - 16f + bob);
            path.lineTo(x + 7f, y - 5f + bob);
            path.lineTo(x, y - 2f + bob);
            path.lineTo(x - 7f, y - 5f + bob);
            path.close();
            c.drawPath(path, fill);
            stroke.setColor(0xFF000000 | a.primaryColor);
            stroke.setStrokeWidth(1.7f);
            c.drawPath(path, stroke);
            stroke.setColor(0xFF000000 | a.secondaryColor);
            stroke.setStrokeWidth(1.2f);
            c.drawLine(x, y - 17f + bob, x, y - 4f + bob, stroke);
        } else if (a.armorStyle == CharacterForge.ARMOR_ROBE) {
            fill.setColor(0x77000000 | a.secondaryColor);
            path.reset();
            path.moveTo(x - 5f, y - 17f + bob);
            path.lineTo(x + 5f, y - 17f + bob);
            path.lineTo(x + 8f, y + 7f + bob);
            path.lineTo(x - 8f, y + 7f + bob);
            path.close();
            c.drawPath(path, fill);
            stroke.setColor(0xFF000000 | a.accentColor);
            stroke.setStrokeWidth(1.6f);
            c.drawLine(x, y - 16f + bob, x, y + 6f + bob, stroke);
        } else if (a.armorStyle == CharacterForge.ARMOR_LEATHER) {
            stroke.setColor(0xFF000000 | a.metalColor);
            stroke.setStrokeWidth(2.2f);
            c.drawLine(x - 8f, y - 16f + bob, x + 7f, y - 3f + bob, stroke);
            c.drawLine(x + 8f, y - 16f + bob, x - 7f, y - 3f + bob, stroke);
            fill.setColor(0xFF000000 | a.secondaryColor);
            c.drawCircle(x, y - 9f + bob, 2.4f, fill);
        } else {
            stroke.setColor(0xFF000000 | a.secondaryColor);
            stroke.setStrokeWidth(1.6f);
            c.drawLine(x - 7f, y - 14f + bob, x + 7f, y - 14f + bob, stroke);
            c.drawLine(x - 6f, y - 8f + bob, x + 6f, y - 8f + bob, stroke);
        }
        if (a.hairStyle == CharacterForge.HAIR_HELMET) {
            fill.setColor(0xFF000000 | a.metalColor);
            rect.set(hx - 11, hy - 11, hx + 11, hy + 10);
            c.drawArc(rect, 180, 180, true, fill);
            fill.setColor(0xFF000000 | a.primaryColor);
            c.drawRect(hx - 10, hy - 2 + bob, hx + 10, hy + 2 + bob, fill);
            fill.setColor(0xFF000000 | a.accentColor);
            c.drawRect(hx - 1.5f, hy - 11 + bob, hx + 1.5f, hy - 2 + bob, fill);
        } else if (a.hairStyle == CharacterForge.HAIR_HOOD) {
            fill.setColor(0xFF000000 | a.primaryColor);
            rect.set(hx - 12, hy - 13, hx + 12, hy + 11);
            c.drawArc(rect, 180, 180, true, fill);
            stroke.setColor(0xFF000000 | a.secondaryColor);
            stroke.setStrokeWidth(1.5f);
            c.drawArc(hx - 10, hy - 11, hx + 10, hy + 9, 180, 180, false, stroke);
        } else {
            fill.setColor(0xFF000000 | a.hairColor);
            if (a.hairStyle == CharacterForge.HAIR_LONG) {
                c.drawOval(hx - 10, hy - 12, hx + 10, hy, fill);
                c.drawRect(hx - 10, hy - 5, hx - 6, hy + 10, fill);
                c.drawRect(hx + 6, hy - 5, hx + 10, hy + 10, fill);
            } else if (a.hairStyle == CharacterForge.HAIR_MOHAWK) {
                c.drawRect(hx - 2, hy - 17, hx + 2, hy - 8, fill);
            } else {
                rect.set(hx - 10, hy - 12, hx + 10, hy + 2);
                c.drawArc(rect, 180, 180, true, fill);
            }
        }
        if (a.ornamentLevel >= 4) {
            fill.setColor(0xFF000000 | a.accentColor);
            c.drawCircle(x, y - 25 + bob, 2.2f, fill);
        }
        drawEquippedDetails(c, x, y, fx, fy, bob, a, equipmentKeys, equipmentRarities);
    }

    /** Slot-specific silhouettes: weapon, helmet, chest, boots, ring and amulet. */
    private void drawEquippedDetails(Canvas c, float x, float y, float fx, float fy, float bob,
                                     CharacterForge.Appearance a, int[] keys, int[] rarities) {
        if (keys == null) return;
        for (int slot = 0; slot < Math.min(6, keys.length); slot++) {
            int key = keys[slot];
            if (key == 0) continue;
            int color = 0xFF000000 | (key & 0x00FFFFFF);
            int rarity = rarities != null && slot < rarities.length ? rarities[slot] : 0;
            int trim = rarity >= CharacterForge.LEGENDARY ? 0xFFFFD66B
                    : rarity >= CharacterForge.EPIC ? 0xFFB88CFF : 0xFFB7C7D8;
            fill.setColor(color);
            stroke.setColor(rarity >= CharacterForge.LEGENDARY ? 0xFFFFD66B
                    : rarity >= CharacterForge.EPIC ? 0xFFB88CFF : 0xFFB7C7D8);
            stroke.setStrokeWidth(rarity >= CharacterForge.EPIC ? 2.4f : 1.3f);
            if (slot == 0) { // individual weapon silhouette: sword, axe, staff or bow
                float wx = x + fx * 18f, wy = y - 6f + bob + fy * 18f;
                int save = c.save();
                c.translate(wx, wy);
                c.rotate((float)Math.toDegrees(Math.atan2(fy, fx)));
                int style = Math.floorMod(key, 4);
                stroke.setColor(0xFF241D1B); stroke.setStrokeWidth(6f);
                if (style == 0) {
                    c.drawLine(-7f, 0f, 24f, 0f, stroke);
                    stroke.setColor(0xFFD7DCE5); stroke.setStrokeWidth(3f);
                    c.drawLine(1f, 0f, 24f, 0f, stroke);
                    stroke.setColor(color); stroke.setStrokeWidth(3f);
                    c.drawLine(0f, -6f, 0f, 6f, stroke);
                } else if (style == 1) {
                    c.drawLine(-7f, 0f, 16f, 0f, stroke);
                    fill.setColor(color);
                    Path head = new Path(); head.moveTo(12f,-2f); head.lineTo(17f,-11f);
                    head.lineTo(26f,-8f); head.lineTo(22f,0f); head.lineTo(26f,8f);
                    head.lineTo(17f,11f); head.lineTo(12f,2f); head.close(); c.drawPath(head,fill);
                    stroke.setColor(trim); stroke.setStrokeWidth(1.5f); c.drawPath(head,stroke);
                } else if (style == 2) {
                    c.drawLine(-8f, 0f, 26f, 0f, stroke);
                    stroke.setColor(color); stroke.setStrokeWidth(3f); c.drawLine(-8f,0f,26f,0f,stroke);
                    fill.setColor(trim); c.drawCircle(25f,0f,5f,fill);
                    stroke.setColor(color); stroke.setStrokeWidth(1.5f); c.drawCircle(25f,0f,5f,stroke);
                } else {
                    rect.set(4f,-12f,25f,12f);
                    stroke.setColor(color); stroke.setStrokeWidth(3f);
                    c.drawArc(rect,-90f,180f,false,stroke);
                    stroke.setColor(trim); stroke.setStrokeWidth(1.2f);
                    c.drawLine(4f,-12f,4f,12f,stroke);
                }
                c.restoreToCount(save);
            } else if (slot == 1) { // full helmet with brow, cheek guards and a key-shaped crest
                float hx = x + fx * 3f, hy = y - 24f + bob + fy * 2f;
                rect.set(hx - 11f, hy - 12f, hx + 11f, hy + 8f);
                c.drawArc(rect, 180f, 180f, true, fill);
                rect.set(hx - 10f, hy - 3f, hx + 10f, hy + 9f);
                c.drawRoundRect(rect, 3f, 3f, fill);
                c.drawRoundRect(rect, 3f, 3f, stroke);
                stroke.setStrokeWidth(2f);
                c.drawLine(hx - 8f, hy + 1f, hx + 8f, hy + 1f, stroke);
                c.drawLine(hx - 8f, hy + 3f, hx - 6f, hy + 8f, stroke);
                c.drawLine(hx + 8f, hy + 3f, hx + 6f, hy + 8f, stroke);
                int helmStyle = Math.floorMod(key, 3);
                if (helmStyle == 0) {
                    c.drawLine(hx, hy - 11f, hx, hy - 19f, stroke);
                    c.drawLine(hx - 4f, hy - 16f, hx + 4f, hy - 16f, stroke);
                } else if (helmStyle == 1) {
                    rect.set(hx - 3f, hy - 18f, hx + 3f, hy - 7f);
                    c.drawOval(rect, fill);
                } else {
                    c.drawLine(hx - 7f, hy - 10f, hx, hy - 16f, stroke);
                    c.drawLine(hx, hy - 16f, hx + 7f, hy - 10f, stroke);
                }
            } else if (slot == 2) { // shaped cuirass, shoulder plates and visible gauntlets
                path.reset();
                path.moveTo(x - 10f, y - 17f + bob); path.lineTo(x - 5f, y - 19f + bob);
                path.lineTo(x + 5f, y - 19f + bob); path.lineTo(x + 10f, y - 17f + bob);
                path.lineTo(x + 8f, y - 3f + bob); path.lineTo(x, y + 1f + bob);
                path.lineTo(x - 8f, y - 3f + bob); path.close();
                c.drawPath(path, fill); c.drawPath(path, stroke);
                stroke.setStrokeWidth(1.8f);
                c.drawLine(x, y - 16f + bob, x, y - 2f + bob, stroke);
                c.drawLine(x - 7f, y - 10f + bob, x + 7f, y - 10f + bob, stroke);
                for (int side : new int[]{-1, 1}) {
                    float gx = x + side * 15f, gy = y - 1f + bob;
                    rect.set(gx - 3.5f, gy - 4f, gx + 3.5f, gy + 4f);
                    c.drawRoundRect(rect, 2f, 2f, fill); c.drawRoundRect(rect, 2f, 2f, stroke);
                    c.drawLine(gx - 2f, gy + 1f, gx + 2f, gy + 1f, stroke);
                    float sx = x + side * 11f, sy = y - 15f + bob;
                    c.drawCircle(sx, sy, 4.5f, fill); c.drawCircle(sx, sy, 4.5f, stroke);
                }
            } else if (slot == 3) { // shaped greaves and boots, not just narrow cuffs
                for (int side : new int[]{-1, 1}) {
                    float bx = x + side * 7f;
                    path.reset();
                    path.moveTo(bx - 4f, y + 2f); path.lineTo(bx + 4f, y + 2f);
                    path.lineTo(bx + 4f, y + 11f); path.lineTo(bx + 7f, y + 13f);
                    path.lineTo(bx - 5f, y + 13f); path.lineTo(bx - 4f, y + 9f);
                    path.close();
                    c.drawPath(path, fill); c.drawPath(path, stroke);
                    c.drawLine(bx - 3f, y + 5f, bx + 3f, y + 5f, stroke);
                }
            } else if (slot == 4) { // ring glint on weapon hand
                c.drawCircle(x + fx * 15f - fy * 3f, y - 1f + fy * 15f, 3f, stroke);
            } else { // amulet at the collar
                c.drawCircle(x + fx * 2f, y - 6f + bob, 3.2f, fill);
                c.drawCircle(x + fx * 2f, y - 6f + bob, 3.2f, stroke);
            }
        }
    }

    /** Generic townsperson / companion figure. */
    void person(Canvas c, float x, float y, int body, int trim, int skin, int hair, int hat, int tool, float fx, float bob, boolean walking) {
        shadow(c, x, y + 14, 22);
        float step = walking ? (float) Math.sin(time * 12) : 0f;
        fill.setColor(0xFF2A2430);
        rect.set(x - 9, y + 2 + step * 3, x - 2, y + 16 + step * 3);
        c.drawRoundRect(rect, 3, 3, fill);
        rect.set(x + 2, y + 2 - step * 3, x + 9, y + 16 - step * 3);
        c.drawRoundRect(rect, 3, 3, fill);
        fill.setColor(body);
        path.reset();
        path.moveTo(x - 12, y - 12 + bob);
        path.lineTo(x + 12, y - 12 + bob);
        path.lineTo(x + 16, y + 12);
        path.lineTo(x - 16, y + 12);
        path.close();
        c.drawPath(path, fill);
        fill.setColor(0x33000000);
        rect.set(x - 16, y + 2, x + 16, y + 14);
        c.drawArc(rect, 0, 180, true, fill);
        fill.setColor(trim);
        c.drawRect(x - 13, y - 1 + bob, x + 13, y + 3 + bob, fill);
        fill.setColor(0x33FFFFFF);
        c.drawCircle(x - 5, y - 8 + bob, 5, fill);
        // head
        float hy = y - 22 + bob;
        fill.setColor(skin);
        c.drawCircle(x, hy, 9, fill);
        fill.setColor(0xFF1A1420);
        c.drawCircle(x - 3 + fx * 1.5f, hy - 1, 1.2f, fill);
        c.drawCircle(x + 3 + fx * 1.5f, hy - 1, 1.2f, fill);
        if (hair != 0) {
            fill.setColor(hair);
            rect.set(x - 8, hy + 1, x + 8, hy + 18);
            c.drawArc(rect, 0, 180, true, fill);
        }
        switch (hat) {
            case 1:  // helmet with plume
                fill.setColor(0xFF7A8499);
                rect.set(x - 10, hy - 10, x + 10, hy + 10);
                c.drawArc(rect, 180, 180, true, fill);
                fill.setColor(0xFFB02020);
                path.reset();
                path.moveTo(x, hy - 10);
                path.quadTo(x + 6, hy - 20, x + 12, hy - 12);
                path.lineTo(x + 2, hy - 8);
                path.close();
                c.drawPath(path, fill);
                break;
            case 2:  // pointed hat
                fill.setColor(0xFF4A2F6B);
                path.reset();
                path.moveTo(x - 13, hy - 4);
                path.lineTo(x + 13, hy - 4);
                path.lineTo(x + 2, hy - 28);
                path.close();
                c.drawPath(path, fill);
                break;
            case 3:  // hood
                fill.setColor(body);
                rect.set(x - 12, hy - 12, x + 12, hy + 10);
                c.drawArc(rect, 180, 180, true, fill);
                break;
            case 4:  // cap
                fill.setColor(0xFF5A3A1E);
                rect.set(x - 10, hy - 10, x + 10, hy + 6);
                c.drawArc(rect, 180, 180, true, fill);
                break;
            default:
                break;
        }
        // tool
        float side = fx >= 0 ? 1 : -1;
        stroke.setStrokeWidth(4);
        switch (tool) {
            case 1:  // hammer
                stroke.setColor(0xFF6B4A2B);
                c.drawLine(x + side * 14, y + 4, x + side * 22, y - 16, stroke);
                fill.setColor(0xFF8A94A6);
                c.drawRect(x + side * 22 - 8, y - 22, x + side * 22 + 8, y - 14, fill);
                break;
            case 2:  // spear
                stroke.setColor(0xFF6B4A2B);
                c.drawLine(x + side * 16, y + 10, x + side * 16, y - 44, stroke);
                fill.setColor(0xFFD0D6E0);
                path.reset();
                path.moveTo(x + side * 16, y - 56);
                path.lineTo(x + side * 16 + 5, y - 42);
                path.lineTo(x + side * 16 - 5, y - 42);
                path.close();
                c.drawPath(path, fill);
                break;
            case 3:  // staff with orb
                stroke.setColor(0xFF6B4A2B);
                c.drawLine(x + side * 16, y + 10, x + side * 16, y - 40, stroke);
                fill.setColor(0x6670C8FF);
                c.drawCircle(x + side * 16, y - 44, 10, fill);
                fill.setColor(0xFFB8E8FF);
                c.drawCircle(x + side * 16, y - 44, 5, fill);
                break;
            case 4:  // bow
                stroke.setColor(0xFF7A5230);
                rect.set(x + side * 12 - 12, y - 24, x + side * 12 + 12, y + 8);
                c.drawArc(rect, side > 0 ? -80 : 100, 160, false, stroke);
                break;
            case 5:  // shield and sword
                fill.setColor(0xFF6B7A99);
                rect.set(x - side * 18 - 9, y - 14, x - side * 18 + 9, y + 10);
                c.drawRoundRect(rect, 5, 5, fill);
                stroke.setColor(0xFFD8B050);
                stroke.setStrokeWidth(2);
                c.drawRoundRect(rect, 5, 5, stroke);
                stroke.setColor(0xFFDDE4EE);
                stroke.setStrokeWidth(4);
                c.drawLine(x + side * 14, y + 2, x + side * 22, y - 22, stroke);
                break;
            case 6:  // jeweler's loupe and gem
                fill.setColor(0xFF9AE0FF);
                path.reset();
                path.moveTo(x + side * 16, y - 8);
                path.lineTo(x + side * 21, y - 2);
                path.lineTo(x + side * 16, y + 6);
                path.lineTo(x + side * 11, y - 2);
                path.close();
                c.drawPath(path, fill);
                break;
            default:
                break;
        }
    }

    void drawNpc(Canvas c, int i) {
        float x = g.npcPos[i][0], y = g.npcPos[i][1];
        float bob = (float) Math.sin(time * 2 + i) * 0.8f;
        float fx = g.px >= x ? 1 : -1;
        switch (i) {
            case 0: person(c, x, y, 0xFF6B4A2B, 0xFF3A2A1C, 0xFFD8A878, 0xFF3A2A1C, 0, 1, fx, bob, false); break;
            case 1: person(c, x, y, 0xFF5A3F8A, 0xFFD8B050, 0xFFE8C8A0, 0xFF6A4A2A, 2, 6, fx, bob, false); break;
            case 2: person(c, x, y, 0xFF8A2A2A, 0xFFD8B050, 0xFFD8A878, 0, 1, 2, fx, bob, false); break;
            default: person(c, x, y, 0xFF2A4A8A, 0xFFE8E0F0, 0xFFE8C8A0, 0xFFE8E8F0, 3, 3, fx, bob, false); break;
        }
        // quest-style marker
        float mb = (float) Math.sin(time * 3 + i) * 3;
        fill.setColor(0xFFFFD24A);
        path.reset();
        path.moveTo(x, y - 52 + mb);
        path.lineTo(x + 6, y - 60 + mb);
        path.lineTo(x, y - 68 + mb);
        path.lineTo(x - 6, y - 60 + mb);
        path.close();
        c.drawPath(path, fill);
    }

    void drawNpcLabels(Canvas c) {
        for (int i = 0; i < 4; i++) {
            float dx = g.px - g.npcPos[i][0], dy = g.py - g.npcPos[i][1];
            float dist = (float) Math.sqrt(dx * dx + dy * dy);
            if (dist < 260) {
                float a = Math.min(1f, (260 - dist) / 100f);
                text(c, Defs.NPC_NAME[i], g.npcPos[i][0], g.npcPos[i][1] + 34, 14, 0xFFFFE090, a, true);
                text(c, Defs.NPC_ROLE[i], g.npcPos[i][0], g.npcPos[i][1] + 48, 11, 0xFFCCCCCC, a, true);
            }
        }
        float dx = g.px - g.portalX, dy = g.py - g.portalY;
        if (dx * dx + dy * dy < 300 * 300) text(c, "PORTAL TO THE DEPTHS", g.portalX, g.portalY + 78, 13, 0xFF9AC8FF, 1f, true);
    }

    void drawCompanion(Canvas c) {
        int t = g.compType;
        float bob = (float) Math.sin(time * 10) * (g.compMoving ? 1.5f : 0.5f);
        switch (t) {
            case 0: person(c, g.compX, g.compY, 0xFF6B7A99, 0xFFD8B050, 0xFFD8A878, 0, 1, 5, g.compFx, bob, g.compMoving); break;
            case 1: person(c, g.compX, g.compY, 0xFF3F6A34, 0xFF6B4A2B, 0xFFD8A878, 0, 3, 4, g.compFx, bob, g.compMoving); break;
            default: person(c, g.compX, g.compY, 0xFFE8E0F0, 0xFFD8B050, 0xFFE8C8A0, 0xFFC8A060, 3, 3, g.compFx, bob, g.compMoving); break;
        }
        if (g.compSwing > 0) {
            stroke.setColor(0x88FFFFFF);
            stroke.setStrokeWidth(3);
            c.drawCircle(g.compX + g.compFx * 20, g.compY - 6 + g.compFy * 20, 8, stroke);
        }
        fill.setColor(Defs.COMP_COL[t]);
        path.reset();
        path.moveTo(g.compX, g.compY - 70 + bob);
        path.lineTo(g.compX + 4, g.compY - 64 + bob);
        path.lineTo(g.compX - 4, g.compY - 64 + bob);
        path.close();
        c.drawPath(path, fill);
    }

    void drawEnemy(Canvas c, Enemy e) {
        float x = e.x, y = e.y, r = e.r;
        boolean flash = e.hitFlash > 0;
        shadow(c, x, y + r * 0.7f, r * 1.4f);
        if (e.elite) {
            int eliteColor = e.eliteAffix == 0 ? 0xFF8FB8FF : (e.eliteAffix == 1 ? 0xFFFFD45A : 0xFFB78AFF);
            stroke.setColor(eliteColor);
            stroke.setStrokeWidth(3f);
            c.drawCircle(x, y - r * 0.35f, r + 5f, stroke);
            fill.setColor(eliteColor);
            path.reset();
            path.moveTo(x, y - r * 2.45f);
            path.lineTo(x - 8, y - r * 1.75f);
            path.lineTo(x + 8, y - r * 1.75f);
            path.close();
            c.drawPath(path, fill);
        }
        if (e.type == GameView.T_BOSS) {
            int bossColor = e.bossPhase == 3 ? 0xFFFF654F : (e.bossPhase == 2 ? 0xFFFFB34D : 0xFFB78AFF);
            stroke.setColor(bossColor);
            stroke.setStrokeWidth(3.5f);
            c.drawCircle(x, y - r * 0.2f, r + 8f + (float)Math.sin(time * 5) * 2f, stroke);
            if (e.bossWarn > 0) {
                stroke.setColor(0xFFFF5A4A);
                stroke.setStrokeWidth(2.5f);
                c.drawCircle(x, y, r + 22f + (0.75f - e.bossWarn) * 28f, stroke);
            }
        }
        if (enemyAtlas != null) {
            int row = Math.max(0, Math.min(3, e.type));
            int frame = e.aggro ? (((int) (time * 7f + e.x * 0.03f)) & 3) : 0;
            spriteSrc.set(frame * 32, row * 32, frame * 32 + 32, row * 32 + 32);
            float bobSprite = (float) Math.sin(time * 8 + x) * 1.5f;
            spriteDst.set(x - r * 1.55f, y - r * 2.15f + bobSprite, x + r * 1.55f, y + r * 0.85f + bobSprite);
            if (flash) { spritePaint.setAlpha(175); } else { spritePaint.setAlpha(255); }
            c.drawBitmap(enemyAtlas, spriteSrc, spriteDst, spritePaint);
            spritePaint.setAlpha(255);
            if (e.type != GameView.T_BOSS && e.hp < e.maxHp) {
                float w = r * 2.2f;
                fill.setColor(0xAA000000);
                c.drawRect(x - w / 2 - 1, y - r * 2.3f - 1, x + w / 2 + 1, y - r * 2.3f + 5, fill);
                fill.setColor(0xFFCC2222);
                c.drawRect(x - w / 2, y - r * 2.3f, x - w / 2 + w * Math.max(0, e.hp / e.maxHp), y - r * 2.3f + 4, fill);
            }
            return;
        }
        float bob = (float) Math.sin(time * 8 + x) * 1.5f;
        boolean walk = e.aggro;
        float step = walk ? (float) Math.sin(time * 10 + x) : 0f;

        int body, dark;
        switch (e.type) {
            case GameView.T_ARCHER: body = 0xFF3C5A3C; dark = 0xFF24382A; break;
            case GameView.T_BRUTE: body = 0xFF7A3B2E; dark = 0xFF4E2218; break;
            case GameView.T_BOSS: body = 0xFF4E2468; dark = 0xFF2E1440; break;
            default: body = 0xFFC9C2A8; dark = 0xFF8C8670; break;
        }
        if (flash) {
            body = 0xFFFFFFFF;
            dark = 0xFFDDDDDD;
        }

        if (e.type == GameView.T_ARCHER) {
            fill.setColor(0xFF1A1E1A);
            rect.set(x - 6, y + r * 0.2f + step * 2, x - 1, y + r * 0.9f + step * 2);
            c.drawRect(rect, fill);
            rect.set(x + 1, y + r * 0.2f - step * 2, x + 6, y + r * 0.9f - step * 2);
            c.drawRect(rect, fill);
            path.reset();
            path.moveTo(x, y - r * 2 + bob);
            path.lineTo(x + r * 1.1f, y + r * 0.6f);
            path.lineTo(x - r * 1.1f, y + r * 0.6f);
            path.close();
            fill.setColor(body);
            c.drawPath(path, fill);
            fill.setColor(dark);
            path.reset();
            path.moveTo(x, y - r * 2 + bob);
            path.lineTo(x + r * 1.1f, y + r * 0.6f);
            path.lineTo(x + r * 0.2f, y + r * 0.6f);
            path.close();
            c.drawPath(path, fill);
            fill.setColor(0xFF10140F);
            c.drawCircle(x, y - r * 1.25f + bob, r * 0.6f, fill);
            fill.setColor(0xFFFFE04A);
            c.drawCircle(x - 3, y - r * 1.25f + bob, 1.9f, fill);
            c.drawCircle(x + 3, y - r * 1.25f + bob, 1.9f, fill);
            stroke.setColor(0xFF6B4A2B);
            stroke.setStrokeWidth(3);
            rect.set(x + e.fx * r - 11, y + e.fy * r - 11, x + e.fx * r + 11, y + e.fy * r + 11);
            c.drawArc(rect, (float) Math.toDegrees(Math.atan2(e.fy, e.fx)) - 80, 160, false, stroke);
            stroke.setColor(0xFFE8E0D0);
            stroke.setStrokeWidth(1);
            c.drawLine(x + e.fx * r * 0.9f - e.fy * 10, y + e.fy * r * 0.9f + e.fx * 10,
                    x + e.fx * r * 0.9f + e.fy * 10, y + e.fy * r * 0.9f - e.fx * 10, stroke);
        } else {
            // legs
            fill.setColor(dark);
            rect.set(x - r * 0.6f, y + r * 0.1f + step * 2, x - r * 0.15f, y + r * 0.85f + step * 2);
            c.drawRoundRect(rect, 2, 2, fill);
            rect.set(x + r * 0.15f, y + r * 0.1f - step * 2, x + r * 0.6f, y + r * 0.85f - step * 2);
            c.drawRoundRect(rect, 2, 2, fill);
            // body
            fill.setColor(body);
            c.drawCircle(x, y - r * 0.5f + bob, r, fill);
            fill.setColor(dark);
            rect.set(x - r, y - r * 0.5f + bob, x + r, y + r * 0.5f + bob);
            c.drawArc(rect, 0, 180, true, fill);
            stroke.setColor(0x77000000);
            stroke.setStrokeWidth(2.5f);
            c.drawCircle(x, y - r * 0.5f + bob, r, stroke);
            if (e.type == GameView.T_HOLLOW) {  // ribs
                stroke.setColor(0x66000000);
                stroke.setStrokeWidth(1.6f);
                for (int k = 0; k < 3; k++) {
                    float ry = y - r * 0.15f + k * r * 0.28f + bob;
                    c.drawLine(x - r * 0.55f, ry, x + r * 0.55f, ry, stroke);
                }
            }
            float ex = x + e.fx * r * 0.35f, ey = y - r * 0.75f + bob + e.fy * r * 0.2f;
            fill.setColor(e.type == GameView.T_BOSS ? 0xFFFFB347 : 0xFF140E0E);
            c.drawCircle(ex - r * 0.3f, ey, r * 0.19f, fill);
            c.drawCircle(ex + r * 0.3f, ey, r * 0.19f, fill);
            if (e.aggro) {
                fill.setColor(e.type == GameView.T_BOSS ? 0xFFFFF0B0 : 0xFFFF4A2A);
                c.drawCircle(ex - r * 0.3f, ey, r * 0.08f, fill);
                c.drawCircle(ex + r * 0.3f, ey, r * 0.08f, fill);
            }
            if (e.type == GameView.T_BRUTE) {
                fill.setColor(0xFFD8D0B8);
                path.reset();
                path.moveTo(x - r * 0.8f, y - r * 1.1f + bob);
                path.lineTo(x - r * 0.4f, y - r * 2f + bob);
                path.lineTo(x - r * 0.2f, y - r * 1.3f + bob);
                path.close();
                path.moveTo(x + r * 0.8f, y - r * 1.1f + bob);
                path.lineTo(x + r * 0.4f, y - r * 2f + bob);
                path.lineTo(x + r * 0.2f, y - r * 1.3f + bob);
                path.close();
                c.drawPath(path, fill);
                fill.setColor(0xFF4A4650);
                c.drawCircle(x - r * 0.95f, y - r * 0.9f + bob, r * 0.32f, fill);
                c.drawCircle(x + r * 0.95f, y - r * 0.9f + bob, r * 0.32f, fill);
            }
            if (e.type == GameView.T_BOSS) {
                for (int k = -2; k <= 2; k++) {
                    float fl = (float) Math.sin(time * 9 + k) * r * 0.08f;
                    fill.setColor(0xFFFF8A2A);
                    path.reset();
                    float bx = x + k * r * 0.32f;
                    path.moveTo(bx - r * 0.15f, y - r * 1.35f + bob);
                    path.lineTo(bx, y - r * (1.95f + (k == 0 ? 0.4f : 0.1f)) + bob + fl);
                    path.lineTo(bx + r * 0.15f, y - r * 1.35f + bob);
                    path.close();
                    c.drawPath(path, fill);
                    fill.setColor(0xFFFFE090);
                    path.reset();
                    path.moveTo(bx - r * 0.07f, y - r * 1.35f + bob);
                    path.lineTo(bx, y - r * (1.6f + (k == 0 ? 0.2f : 0.05f)) + bob + fl);
                    path.lineTo(bx + r * 0.07f, y - r * 1.35f + bob);
                    path.close();
                    c.drawPath(path, fill);
                }
                fill.setColor(0x88FFB347);
                c.drawCircle(x, y - r * 0.3f + bob, r * 0.28f, fill);
            }
            stroke.setColor(e.type == GameView.T_BOSS ? 0xFFFF8A2A : 0xFF8A8A8A);
            stroke.setStrokeWidth(e.type == GameView.T_BOSS ? 7 : 4);
            c.drawLine(x + e.fx * r * 0.7f, y - r * 0.4f + e.fy * r * 0.7f, x + e.fx * r * 1.7f, y - r * 0.4f + e.fy * r * 1.7f, stroke);
            if (e.type != GameView.T_BOSS) {
                stroke.setColor(0xFF5A3A24);
                stroke.setStrokeWidth(2);
                c.drawLine(x + e.fx * r * 0.7f, y - r * 0.4f + e.fy * r * 0.7f, x + e.fx * r * 1.1f, y - r * 0.4f + e.fy * r * 1.1f, stroke);
            }
        }
        if (e.type != GameView.T_BOSS && e.hp < e.maxHp) {
            float w = r * 2.2f;
            fill.setColor(0xAA000000);
            c.drawRect(x - w / 2 - 1, y - r * 2.3f - 1, x + w / 2 + 1, y - r * 2.3f + 5, fill);
            fill.setColor(0xFFCC2222);
            c.drawRect(x - w / 2, y - r * 2.3f, x - w / 2 + w * Math.max(0, e.hp / e.maxHp), y - r * 2.3f + 4, fill);
        }
    }

    // =================================================================
    // HUD
    // =================================================================
    void drawOrb(Canvas c, float cx, float cy, float r, float frac, int top, int bottom, String label) {
        fill.setColor(0xFF0C0608);
        c.drawCircle(cx, cy, r, fill);
        c.save();
        path.reset();
        path.addCircle(cx, cy, r - 4 * d, Path.Direction.CW);
        c.clipPath(path);
        float inner = r - 4 * d;
        float y = cy + inner - 2 * inner * Math.max(0f, Math.min(1f, frac));
        fill.setColor(bottom);
        c.drawRect(cx - r, y, cx + r, cy + r, fill);
        // wavy surface
        fill.setColor(top);
        path.reset();
        path.moveTo(cx - r, y + 6 * d);
        for (int k = 0; k <= 8; k++) {
            float px = cx - r + k * (2 * r / 8f);
            path.lineTo(px, y + (float) Math.sin(time * 3 + k) * 2 * d);
        }
        path.lineTo(cx + r, y + 6 * d);
        path.close();
        c.drawPath(path, fill);
        fill.setColor(0x22000000);
        c.drawRect(cx - r, cy + r * 0.3f, cx + r, cy + r, fill);
        for (int k = 0; k < 4; k++) {
            float bx = cx - r * 0.5f + ((hashf(k) * r)), by = cy + r - ((time * (12 + k * 5) * d + k * 20 * d) % (2 * inner));
            fill.setColor(0x33FFFFFF);
            c.drawCircle(bx, by, (1.5f + k * 0.4f) * d, fill);
        }
        fill.setColor(0x33FFFFFF);
        rect.set(cx - r * 0.7f, cy - r * 0.85f, cx + r * 0.1f, cy - r * 0.15f);
        c.drawOval(rect, fill);
        c.restore();
        stroke.setColor(0xFF1A1208);
        stroke.setStrokeWidth(7 * d);
        c.drawCircle(cx, cy, r, stroke);
        stroke.setColor(0xFFB8913A);
        stroke.setStrokeWidth(4 * d);
        c.drawCircle(cx, cy, r, stroke);
        stroke.setColor(0x88FFEBA0);
        stroke.setStrokeWidth(1.5f * d);
        rect.set(cx - r, cy - r, cx + r, cy + r);
        c.drawArc(rect, 200, 90, false, stroke);
        text(c, label, cx, cy + 5 * d, 12 * d, 0xFFFFFFFF, 1f, true);
    }

    float hashf(int k) {
        return (hash(k, 77) % 1000) / 1000f;
    }

    void skillBtn(Canvas c, float cx, float cy, float r, int ic, String label, float cdFrac, boolean ready, int col) {
        fill.setColor(0x99000000);
        c.drawCircle(cx + 2 * d, cy + 3 * d, r, fill);
        fill.setColor(0xFF15121A);
        c.drawCircle(cx, cy, r, fill);
        fill.setColor(ready ? (0xAA000000 | (col & 0x00FFFFFF)) : 0x88222228);
        c.drawCircle(cx, cy, r - 3 * d, fill);
        fill.setColor(0x22FFFFFF);
        rect.set(cx - r * 0.8f, cy - r * 0.9f, cx + r * 0.8f, cy);
        c.drawOval(rect, fill);
        icon(c, ic, cx, cy - 3 * d, r * 0.5f, ready ? 0xFFFFFFFF : 0xFF8A8A94);
        if (cdFrac > 0) {
            fill.setColor(0xB0000000);
            rect.set(cx - r, cy - r, cx + r, cy + r);
            c.drawArc(rect, -90, 360 * cdFrac, true, fill);
        }
        stroke.setColor(ready ? 0xFFD8B050 : 0xFF6A6050);
        stroke.setStrokeWidth(3 * d);
        c.drawCircle(cx, cy, r, stroke);
        text(c, label, cx, cy + r - 5 * d, 9 * d, 0xFFFFFFFF, 1f, true);
    }

    void drawHud(Canvas c) {
        int st = g.state;
        // joystick
        float jx = g.joyId != -1 ? g.joyCx : 110 * d;
        float jy = g.joyId != -1 ? g.joyCy : H - 100 * d;
        fill.setColor(0x26FFFFFF);
        c.drawCircle(jx, jy, 55 * d, fill);
        stroke.setColor(0x66FFE9A0);
        stroke.setStrokeWidth(2 * d);
        c.drawCircle(jx, jy, 55 * d, stroke);
        fill.setColor(0x99FFE9A0);
        c.drawCircle(jx + g.joyDx * 55 * d, jy + g.joyDy * 55 * d, 22 * d, fill);
        fill.setColor(0x55FFFFFF);
        c.drawCircle(jx + g.joyDx * 55 * d - 5 * d, jy + g.joyDy * 55 * d - 6 * d, 8 * d, fill);

        int cls = g.cls;
        int atkIc = cls == 0 ? Gfx.I_SWORD : (cls == 1 ? Gfx.I_BOLT : Gfx.I_BOW);
        int atkCol = cls == 0 ? 0xFFB02020 : (cls == 1 ? 0xFF2050B0 : 0xFF3A8A30);
        skillBtn(c, g.atkX(), g.atkY(), g.atkR(), atkIc, GameView.ATK_NAME[cls], 0, true, atkCol);
        int s1Ic = cls == 0 ? Gfx.I_CLEAVE : (cls == 1 ? Gfx.I_NOVA : Gfx.I_VOLLEY);
        int s2Ic = cls == 0 ? Gfx.I_RUSH : (cls == 1 ? Gfx.I_BLINK : Gfx.I_ROLL);
        float cd1 = 3f * g.cdrMul, cd2 = (cls == 2 ? 3.5f : 4f) * g.cdrMul, cd3 = 10f * g.cdrMul;
        skillBtn(c, g.s1X(), g.s1Y(), g.sR(), s1Ic, GameView.SK1_NAME[cls], g.s1Cd > 0 ? g.s1Cd / cd1 : 0, g.res >= 30 && g.s1Cd <= 0, GameView.RES_BOT[cls]);
        skillBtn(c, g.s2X(), g.s2Y(), g.sR(), s2Ic, GameView.SK2_NAME[cls], g.s2Cd > 0 ? g.s2Cd / cd2 : 0, g.s2Cd <= 0, 0xFF3050B0);
        skillBtn(c, g.s3X(), g.s3Y(), g.sR(), Gfx.I_POTION, "HEAL", g.s3Cd > 0 ? g.s3Cd / cd3 : 0, g.s3Cd <= 0, 0xFF208030);

        // bottom bar
        fill.setColor(0xAA000000);
        rect.set(W / 2f - 130 * d, H - 62 * d, W / 2f + 130 * d, H + 10 * d);
        c.drawRoundRect(rect, 20 * d, 20 * d, fill);
        float orbR = 40 * d;
        drawOrb(c, W / 2f - 52 * d, H - 46 * d, orbR, g.hp / g.maxHp, 0xFFFF6A6A, 0xFFAA1414, (int) g.hp + "/" + (int) g.maxHp);
        drawOrb(c, W / 2f + 52 * d, H - 46 * d, orbR, g.res / g.maxRes, GameView.RES_TOP[cls], GameView.RES_BOT[cls],
                GameView.RES_NAME[cls] + " " + (int) g.res);
        // xp bar
        fill.setColor(0xCC000000);
        c.drawRect(0, H - 6 * d, W, H, fill);
        fill.setColor(0xFF8A5CD0);
        c.drawRect(0, H - 5 * d, W * (g.xp / g.xpNext), H - 1 * d, fill);
        fill.setColor(0x55FFFFFF);
        c.drawRect(0, H - 5 * d, W * (g.xp / g.xpNext), H - 3.5f * d, fill);

        // top left
        float x = 14 * d, y = 24 * d;
        text(c, GameView.CLASS_NAME[cls] + "  Lv " + g.level, x, y, 16 * d, 0xFFFFD24A, 1f, false);
        text(c, Defs.SPEC_NAME[cls][g.spec], x, y + 16 * d, 11 * d, 0xFFB8C8E8, 1f, false);
        drawMinimap(c, x, y + 26 * d);
        if (!g.inTown) {
            float qy = y + 174 * d;
            text(c, "ЗАДАНИЕ", x, qy, 10 * d, 0xFFFFD24A, 1f, false);
            text(c, g.questTitle(), x, qy + 14 * d, 9 * d, 0xFFE8E0D0, 1f, false);
            String qp = g.questId == 1 ? Math.min(g.floor, g.questTarget()) + "/" + g.questTarget()
                    : g.questProgress + "/" + g.questTarget();
            text(c, qp + "  -  Выполнено: " + g.questCompletions, x, qy + 27 * d, 9 * d, 0xFFB8C8E8, 1f, false);
        }

        // top right
        float rx = W - 14 * d;
        textR(c, g.inTown ? "Emberfall" : "Этаж " + g.floor, rx, 24 * d, 18 * d, 0xFFFFFFFF);
        if (!g.inTown) textR(c, g.biomeName(), rx, 42 * d, 11 * d,
                new int[]{0xFFBDA9D8, 0xFF8FCB91, 0xFF9DD9FF, 0xFFFFA078}[g.biomeId()]);
        textR(c, "Gold " + g.gold, rx, 60 * d, 14 * d, 0xFFE8B923);
        textR(c, "Kills " + g.kills, rx, 78 * d, 12 * d, 0xFFCCCCCC);
        int[] ics = {Gfx.I_BAG, Gfx.I_STAR, Gfx.I_PORTAL, g.snd.isMuted() ? Gfx.I_MUTE : Gfx.I_SOUND, Gfx.I_STAR};
        String[] labs = {"BAG", "TALENTS", "TOWN", g.snd.isMuted() ? "OFF" : "SOUND", "ACH"};
        for (int i = 0; i < 5; i++) {
            float l = g.hbL(i), t = g.hbT(), w = g.hbW(), h = g.hbH();
            fill.setColor(0xCC15121A);
            rect.set(l, t, l + w, t + h);
            c.drawRoundRect(rect, 7 * d, 7 * d, fill);
            stroke.setColor(0xFFB8913A);
            stroke.setStrokeWidth(2 * d);
            c.drawRoundRect(rect, 7 * d, 7 * d, stroke);
            icon(c, ics[i], l + 14 * d, t + h / 2, 8 * d, 0xFFFFE9A0);
            text(c, labs[i], l + w / 2 + 8 * d, t + h / 2 + 4 * d, 8.5f * d, 0xFFFFFFFF, 1f, true);
        }
        if (g.freePoints() > 0) {
            fill.setColor(0xFFE03030);
            c.drawCircle(g.hbL(1) + g.hbW() - 3 * d, g.hbT() + 3 * d, 8 * d, fill);
            text(c, String.valueOf(g.freePoints()), g.hbL(1) + g.hbW() - 3 * d, g.hbT() + 7 * d, 11 * d, 0xFFFFFFFF, 1f, true);
        }

        // town portal channel
        if (g.townChannel > 0) {
            float bw = 200 * d, bx = W / 2f - bw / 2, by = H * 0.18f;
            fill.setColor(0xCC000000);
            c.drawRect(bx - 3 * d, by - 3 * d, bx + bw + 3 * d, by + 15 * d, fill);
            fill.setColor(0xFF6EAAFF);
            c.drawRect(bx, by, bx + bw * (1f - g.townChannel / 2.5f), by + 12 * d, fill);
            text(c, "Opening portal to town...", W / 2f, by - 8 * d, 12 * d, 0xFFFFFFFF, 1f, true);
        }

        for (int i = 0; i < g.enemies.size(); i++) {
            Enemy e = g.enemies.get(i);
            if (e.type == GameView.T_BOSS && !e.dead && e.aggro) {
                float bw = Math.min(W * 0.4f, 380 * d);
                float bx = W / 2f - bw / 2;
                fill.setColor(0xCC000000);
                c.drawRect(bx - 3 * d, 14 * d, bx + bw + 3 * d, 34 * d, fill);
                fill.setColor(0xFF9A1A1A);
                c.drawRect(bx, 17 * d, bx + bw * Math.max(0, e.hp / e.maxHp), 31 * d, fill);
                fill.setColor(0x33FFFFFF);
                c.drawRect(bx, 17 * d, bx + bw * Math.max(0, e.hp / e.maxHp), 22 * d, fill);
                text(c, "THE ASH WARDEN", W / 2f, 28 * d, 12 * d, 0xFFFFFFFF, 1f, true);
            }
        }
        if (g.bannerT > 0 && st == GameView.STATE_PLAY) {
            text(c, g.bannerText, W / 2f, H * 0.3f, 28 * d, 0xFFFFD24A, Math.min(1f, g.bannerT), true);
        }
    }

    void drawMinimap(Canvas c, float x0, float y0) {
        int n = GameView.N;
        float ms = 1.8f * d;
        fill.setColor(0x88000000);
        c.drawRect(x0 - 2 * d, y0 - 2 * d, x0 + n * ms + 2 * d, y0 + n * ms + 2 * d, fill);
        for (int ty = 0; ty < n; ty++) {
            for (int tx = 0; tx < n; tx++) {
                int i = ty * n + tx;
                if (g.seen[i] && g.tiles[i] != 0) {
                    fill.setColor(g.tiles[i] == 3 ? 0xAA6B5A8A : 0xAA9A9484);
                    c.drawRect(x0 + tx * ms, y0 + ty * ms, x0 + (tx + 1) * ms, y0 + (ty + 1) * ms, fill);
                }
            }
        }
        if (!g.inTown) {
            int sx = (int) (g.stairsX / GameView.TS), sy = (int) (g.stairsY / GameView.TS);
            if (sx >= 0 && sy >= 0 && sx < n && sy < n && g.seen[sy * n + sx]) {
                fill.setColor(g.stairsActive ? 0xFF60A0FF : 0xFFFF4040);
                c.drawRect(x0 + sx * ms - ms, y0 + sy * ms - ms, x0 + sx * ms + 2 * ms, y0 + sy * ms + 2 * ms, fill);
            }
            // Only show enemies inside explored tiles; the map never reveals hidden rooms.
            for (int i = 0; i < g.enemies.size(); i++) {
                Enemy enemy = g.enemies.get(i);
                if (enemy.dead) continue;
                int ex = (int) (enemy.x / GameView.TS), ey = (int) (enemy.y / GameView.TS);
                if (ex < 0 || ey < 0 || ex >= n || ey >= n || !g.seen[ey * n + ex]) continue;
                fill.setColor(enemy.elite || enemy.type >= 4 ? 0xFFFFB34D : 0xFFFF5B55);
                c.drawCircle(x0 + (ex + 0.5f) * ms, y0 + (ey + 0.5f) * ms,
                        (enemy.elite ? 2.2f : 1.6f) * d, fill);
            }
        } else {
            fill.setColor(0xFF60A0FF);
            c.drawCircle(x0 + g.portalX / GameView.TS * ms, y0 + g.portalY / GameView.TS * ms, 2.5f * d, fill);
        }
        fill.setColor(0xFFFFE04A);
        c.drawCircle(x0 + g.px / GameView.TS * ms, y0 + g.py / GameView.TS * ms, 2.5f * d, fill);
    }

    // =================================================================
    // inventory, smith, jeweler
    // =================================================================
    void drawItemCell(Canvas c, float l, float t, Item it, int slot, boolean selected) {
        float s = g.cellS();
        fill.setColor(0xFF120F18);
        rect.set(l, t, l + s, t + s);
        c.drawRoundRect(rect, 6 * d, 6 * d, fill);
        if (it != null) {
            int col = GameView.RARITY_COL[it.rarity];
            fill.setColor((col & 0x00FFFFFF) | 0x2E000000);
            c.drawRoundRect(rect, 6 * d, 6 * d, fill);
            icon(c, Gfx.slotIcon(it.slot, g.cls), l + s / 2, t + s / 2 - 2 * d, s * 0.3f, col);
            if (it.plus > 0) text(c, "+" + it.plus, l + s - 4 * d, t + s - 4 * d, 11 * d, 0xFFFFFFFF, 1f, false);
            for (int k = 0; k < it.sockets && k < 2; k++) {
                float sx = l + 8 * d + k * 11 * d, sy = t + s - 8 * d;
                if (it.gem[k] > 0) {
                    fill.setColor(Defs.GEM_COL[(it.gem[k] - 1) / 3]);
                    c.drawCircle(sx, sy, 4 * d, fill);
                } else {
                    stroke.setColor(0xFF8A8590);
                    stroke.setStrokeWidth(1.5f * d);
                    c.drawCircle(sx, sy, 3.5f * d, stroke);
                }
            }
            stroke.setColor(col);
        } else {
            if (slot >= 0) {
                icon(c, Gfx.slotIcon(slot, g.cls), l + s / 2, t + s / 2 - 4 * d, s * 0.26f, 0xFF4A4654);
                text(c, GameView.SLOT_NAME[slot], l + s / 2, t + s - 5 * d, 9 * d, 0xFF6A6470, 1f, true);
            }
            stroke.setColor(0xFF3A3540);
        }
        stroke.setStrokeWidth(2 * d);
        c.drawRoundRect(rect, 6 * d, 6 * d, stroke);
        if (selected) {
            stroke.setColor(0xFFFFFFFF);
            stroke.setStrokeWidth(3 * d);
            rect2.set(l - 2 * d, t - 2 * d, l + s + 2 * d, t + s + 2 * d);
            c.drawRoundRect(rect2, 8 * d, 8 * d, stroke);
        }
    }

    void drawInventory(Canvas c) {
        fill.setColor(0xB0000000);
        c.drawRect(0, 0, W, H, fill);
        float l = g.ipL(), t = g.ipT(), w = g.ipW(), h = g.ipH();
        panel(c, l, t, w, h);
        String[] titles = {"INVENTORY", "BLACKSMITH ORSK", "JEWELER VEYLA"};
        text(c, titles[g.invMode], l + 18 * d, t + 28 * d, 18 * d, 0xFFFFD24A, 1f, false);
        button(c, l + w - 48 * d, t + 6 * d, 42 * d, 32 * d, "X", 0xFF601818, true);

        text(c, "EQUIPPED", g.eqX(0), g.eqY(0) - 6 * d, 11 * d, 0xFFAAAAAA, 1f, false);
        for (int i = 0; i < 6; i++) drawItemCell(c, g.eqX(i), g.eqY(i), g.equip[i], i, g.selType == 1 && g.selIdx == i);
        text(c, "BACKPACK", g.bgX(0), g.bgY(0) - 6 * d, 11 * d, 0xFFAAAAAA, 1f, false);
        for (int i = 0; i < 12; i++) drawItemCell(c, g.bgX(i), g.bgY(i), g.bag[i], -1, g.selType == 2 && g.selIdx == i);

        float sx = l + 18 * d, sy = t + h - 16 * d;
        text(c, "Gold " + g.gold, sx, sy, 13 * d, 0xFFE8B923, 1f, false);
        text(c, "Dmg " + (int) g.dmgTotal + "  Armor " + (int) g.armor + "  HP " + (int) g.maxHp, sx + 100 * d, sy, 11 * d, 0xFFCCCCCC, 1f, false);

        float dx = g.dtX(), dyy = g.dtY(), dw = g.dtW(), dh = g.dtH();
        fill.setColor(0xFF110E16);
        rect.set(dx, dyy, dx + dw, dyy + dh);
        c.drawRoundRect(rect, 8 * d, 8 * d, fill);
        stroke.setColor(0xFF3A3540);
        stroke.setStrokeWidth(2 * d);
        c.drawRoundRect(rect, 8 * d, 8 * d, stroke);
        Item it = g.selItem();
        if (it == null) {
            String hint = g.invMode == 1 ? "Select an item to upgrade" : (g.invMode == 2 ? "Select an item to socket" : "Tap an item");
            text(c, hint, dx + 12 * d, dyy + 26 * d, 13 * d, 0xFF8A8590, 1f, false);
        } else {
            float ty = dyy + 22 * d;
            text(c, g.itemName(it), dx + 10 * d, ty, 12 * d, GameView.RARITY_COL[it.rarity], 1f, false);
            ty += 17 * d;
            text(c, GameView.RARITY_NAME[it.rarity] + " " + GameView.SLOT_NAME[it.slot], dx + 10 * d, ty, 11 * d, 0xFF9A95A5, 1f, false);
            ty += 19 * d;
            text(c, g.primaryLine(it), dx + 10 * d, ty, 13 * d, 0xFFFFFFFF, 1f, false);
            for (int a = 0; a < it.nAff; a++) {
                ty += 16 * d;
                text(c, g.affixLine(it, a), dx + 10 * d, ty, 11.5f * d, 0xFF8FB0FF, 1f, false);
            }
            if (it.uniqueEffect >= 0) {
                ty += 17 * d;
                text(c, g.uniqueLine(it), dx + 10 * d, ty, 11 * d, 0xFFFFB45C, 1f, false);
            }
            if (it.setId >= 0) {
                ty += 17 * d;
                text(c, g.setLine(it), dx + 10 * d, ty, 10.5f * d, 0xFFFFD36A, 1f, false);
            }
            for (int k = 0; k < it.sockets && k < 2; k++) {
                ty += 16 * d;
                if (it.gem[k] > 0) {
                    icon(c, Gfx.I_GEM, dx + 16 * d, ty - 4 * d, 6 * d, Defs.GEM_COL[(it.gem[k] - 1) / 3]);
                    text(c, Defs.gemLine(it.gem[k]), dx + 28 * d, ty, 11 * d, Defs.GEM_COL[(it.gem[k] - 1) / 3], 1f, false);
                } else {
                    stroke.setColor(0xFF8A8590);
                    stroke.setStrokeWidth(1.5f * d);
                    c.drawCircle(dx + 16 * d, ty - 4 * d, 5 * d, stroke);
                    text(c, "Empty socket", dx + 28 * d, ty, 11 * d, 0xFF8A8590, 1f, false);
                }
            }
            if (g.invMode == 0) {
                if (g.selType == 2) {
                    Item cur = g.equip[it.slot];
                    ty += 20 * d;
                    if (cur == null) {
                        text(c, "Slot is empty", dx + 10 * d, ty, 11 * d, 0xFF6BE06B, 1f, false);
                    } else {
                        int diff = (int) it.val - (int) cur.val;
                        text(c, "vs equipped: " + (diff >= 0 ? "+" : "") + diff, dx + 10 * d, ty, 11 * d, diff >= 0 ? 0xFF6BE06B : 0xFFFF6B6B, 1f, false);
                    }
                    ty += 15 * d;
                    text(c, "Sell price: " + g.sellValue(it) + "g", dx + 10 * d, ty, 11 * d, 0xFFE8B923, 1f, false);
                }
                float bw = (dw - 8 * d) / 2f, by = dyy + dh - 38 * d;
                if (g.selType == 2) {
                    button(c, dx, by, bw, 36 * d, "EQUIP", 0xFF204820, true);
                    button(c, dx + bw + 8 * d, by, bw, 36 * d, "SELL", 0xFF483018, true);
                } else {
                    button(c, dx, by, bw, 36 * d, "UNEQUIP", 0xFF303050, true);
                }
            } else if (g.invMode == 1) {
                ty += 18 * d;
                text(c, "Upgrade: +10% main stat (max +5)", dx + 10 * d, ty, 10 * d, 0xFF9A95A5, 1f, false);
                float[] u = g.smithRect(0), rf = g.smithRect(1);
                boolean canU = it.plus < 5;
                button(c, u[0], u[1], u[2], u[3], canU ? "UPGRADE " + g.upgradeCost(it) + "g" : "MAX", 0xFF204820, canU && g.gold >= g.upgradeCost(it));
                button(c, rf[0], rf[1], rf[2], rf[3], "REFORGE " + g.reforgeCost(it) + "g", 0xFF483018, it.nAff > 0 && g.gold >= g.reforgeCost(it));
            } else {
                float[] tr = g.jewelRect(0);
                button(c, tr[0], tr[1], tr[2], tr[3], Defs.GEM_TIER[g.gemTier] + " gems: " + Defs.GEM_COST[g.gemTier] + "g", 0xFF303050, true);
                for (int k = 1; k <= 4; k++) {
                    float[] r = g.jewelRect(k);
                    fill.setColor(0xFF15121A);
                    rect.set(r[0], r[1], r[0] + r[2], r[1] + r[3]);
                    c.drawRoundRect(rect, 6 * d, 6 * d, fill);
                    stroke.setColor(Defs.GEM_COL[k - 1]);
                    stroke.setStrokeWidth(2 * d);
                    c.drawRoundRect(rect, 6 * d, 6 * d, stroke);
                    icon(c, Gfx.I_GEM, r[0] + r[2] / 2, r[1] + r[3] / 2 - 3 * d, 9 * d, Defs.GEM_COL[k - 1]);
                    text(c, Defs.GEM_NAME[k - 1].substring(0, 3), r[0] + r[2] / 2, r[1] + r[3] - 3 * d, 8 * d, 0xFFFFFFFF, 1f, true);
                }
                float[] rm = g.jewelRect(5);
                button(c, rm[0], rm[1], rm[2], rm[3], "REMOVE LAST GEM", 0xFF481818, true);
            }
        }
        if (g.invMsgT > 0) text(c, g.invMsg, dx + dw / 2, dyy + dh - 46 * d - (g.invMode == 2 ? 70 * d : 0), 12 * d, 0xFFFF6B6B, 1f, true);
    }

    // =================================================================
    // talents and specializations
    // =================================================================
    void drawTalents(Canvas c) {
        fill.setColor(0xB0000000);
        c.drawRect(0, 0, W, H, fill);
        float l = g.ipL(), t = g.ipT(), w = g.ipW(), h = g.ipH();
        panel(c, l, t, w, h);
        text(c, "TALENTS", l + 18 * d, t + 28 * d, 18 * d, 0xFFFFD24A, 1f, false);
        text(c, "Points: " + g.freePoints(), l + 120 * d, t + 28 * d, 13 * d, g.freePoints() > 0 ? 0xFF6BE06B : 0xFFAAAAAA, 1f, false);
        button(c, l + w - 48 * d, t + 6 * d, 42 * d, 32 * d, "X", 0xFF601818, true);
        float[] rs = g.talentRect(1);
        button(c, rs[0], rs[1], rs[2], rs[3], "RESET " + g.resetCost() + "g", 0xFF483018, g.spent() > 0);

        for (int i = 0; i < 3; i++) {
            float[] r = g.talentRect(2 + i);
            boolean sel = g.spec == i;
            fill.setColor(sel ? 0xFF2A2440 : 0xFF15121C);
            rect.set(r[0], r[1], r[0] + r[2], r[1] + r[3]);
            c.drawRoundRect(rect, 8 * d, 8 * d, fill);
            stroke.setColor(sel ? 0xFFFFD24A : 0xFF4A4458);
            stroke.setStrokeWidth((sel ? 3 : 2) * d);
            c.drawRoundRect(rect, 8 * d, 8 * d, stroke);
            text(c, Defs.SPEC_NAME[g.cls][i], r[0] + 8 * d, r[1] + 17 * d, 13 * d, sel ? 0xFFFFD24A : 0xFFFFFFFF, 1f, false);
            if (sel) text(c, "ACTIVE", r[0] + r[2] - 8 * d - 36 * d, r[1] + 16 * d, 9 * d, 0xFF6BE06B, 1f, false);
            float ly = r[1] + 31 * d;
            for (int m = 0; m < Defs.MODS; m++) {
                float v = Defs.SPEC_MOD[g.cls][i][m];
                if (v != 0 && ly < r[1] + r[3] - 2 * d) {
                    text(c, Defs.modLine(m, v), r[0] + 8 * d, ly, 9.5f * d, 0xFF9FC4FF, 1f, false);
                    ly += 11.5f * d;
                }
            }
        }
        for (int b = 0; b < 3; b++) {
            float[] r0 = g.talentRect(5 + b * 4);
            text(c, Defs.BRANCH[b], r0[0] + 4 * d, r0[1] - 4 * d, 10 * d, 0xFFB8913A, 1f, false);
        }
        for (int i = 0; i < 12; i++) {
            float[] r = g.talentRect(5 + i);
            boolean unlocked = g.talentUnlocked(i);
            int rank = g.talent[i];
            boolean can = unlocked && rank < Defs.T_MAX && g.freePoints() > 0;
            fill.setColor(unlocked ? 0xFF1E1A28 : 0xFF121016);
            rect.set(r[0], r[1], r[0] + r[2], r[1] + r[3]);
            c.drawRoundRect(rect, 7 * d, 7 * d, fill);
            stroke.setColor(rank >= Defs.T_MAX ? 0xFFFFD24A : (can ? 0xFF6BE06B : (unlocked ? 0xFF5A5468 : 0xFF2E2A36)));
            stroke.setStrokeWidth(2 * d);
            c.drawRoundRect(rect, 7 * d, 7 * d, stroke);
            int tc = unlocked ? 0xFFFFFFFF : 0xFF6A6470;
            text(c, Defs.T_NAME[i], r[0] + 8 * d, r[1] + 16 * d, 12 * d, tc, 1f, false);
            for (int k = 0; k < Defs.T_MAX; k++) {
                fill.setColor(k < rank ? 0xFFFFD24A : 0xFF3A3548);
                c.drawCircle(r[0] + r[2] - 10 * d - k * 12 * d, r[1] + 12 * d, 4 * d, fill);
            }
            String eff = unlocked ? Defs.modLine(Defs.T_MOD[i], Defs.T_VAL[i]) + " / rank" : "Needs " + ((i % 4) * 2) + " points";
            text(c, eff, r[0] + 8 * d, r[1] + 33 * d, 10 * d, unlocked ? 0xFF9FC4FF : 0xFF6A6470, 1f, false);
        }
        String note = g.inTown ? "Tap a specialization to switch (free in town)" : "Specialization can be changed only in town";
        text(c, note, l + 18 * d, t + h - 8 * d, 10 * d, 0xFF9A95A5, 1f, false);
        if (g.invMsgT > 0) text(c, g.invMsg, l + w / 2, t + 28 * d, 12 * d, 0xFFFF6B6B, 1f, true);
    }

    void drawAchievements(Canvas c) {
        fill.setColor(0xB0000000); c.drawRect(0, 0, W, H, fill);
        float l = g.mpL(), t = g.mpT(), w = g.mpW(), h = g.mpH(); panel(c, l, t, w, h);
        text(c, "ДОСТИЖЕНИЯ", l + 18 * d, t + 28 * d, 18 * d, 0xFFFFD24A, 1f, false);
        button(c, l + w - 48 * d, t + 6 * d, 42 * d, 32 * d, "X", 0xFF601818, true);
        int done = 0; for (boolean claimed : g.achievementClaimed) if (claimed) done++;
        text(c, "Открыто: " + done + "/8", l + 18 * d, t + 48 * d, 11 * d, 0xFF9FC4FF, 1f, false);
        float rowH = Math.min(48 * d, (h - 76 * d) / 8f);
        for (int i = 0; i < 8; i++) {
            float y = t + 62 * d + i * rowH; boolean complete = g.achievementClaimed[i];
            fill.setColor(complete ? 0xFF202C20 : 0xFF17141D);
            rect.set(l + 12 * d, y, l + w - 12 * d, y + rowH - 3 * d); c.drawRoundRect(rect, 5 * d, 5 * d, fill);
            text(c, (complete ? "✓ " : "◇ ") + GameView.ACH_NAME[i], l + 20 * d, y + 15 * d, 11 * d, complete ? 0xFF8FE08F : 0xFFE8E0D8, 1f, false);
            text(c, GameView.ACH_DESC[i], l + 20 * d, y + 29 * d, 9 * d, 0xFFAAA5B0, 1f, false);
            float bx = l + w - 100 * d, by = y + rowH - 13 * d, bw = 78 * d;
            fill.setColor(0xFF393440); c.drawRoundRect(bx, by, bx + bw, by + 5 * d, 3 * d, 3 * d, fill);
            fill.setColor(complete ? 0xFF6BE06B : 0xFFE0AE42);
            c.drawRoundRect(bx, by, bx + bw * Math.min(1f, g.achievementProgress[i] / (float) GameView.ACH_TARGET[i]), by + 5 * d, 3 * d, 3 * d, fill);
            textR(c, complete ? "ВЫПОЛНЕНО" : (g.achievementProgress[i] + "/" + GameView.ACH_TARGET[i] + "  +" + GameView.ACH_REWARD[i] + " зол."), l + w - 18 * d, y + 16 * d, 8.5f * d, complete ? 0xFF8FE08F : 0xFFE8B923);
        }
        text(c, "Награда выдаётся автоматически при выполнении", l + w / 2, t + h - 8 * d, 9 * d, 0xFF9A95A5, 1f, true);
    }

    // =================================================================
    // portal and mercenary menus
    // =================================================================
    void drawMenu(Canvas c) {
        fill.setColor(0xB0000000);
        c.drawRect(0, 0, W, H, fill);
        float l = g.mpL(), t = g.mpT(), w = g.mpW(), h = g.mpH();
        panel(c, l, t, w, h);
        float[] cl = g.menuClose();
        button(c, cl[0], cl[1], cl[2], cl[3], "X", 0xFF601818, true);
        if (g.menuType == 4) {
            text(c, "PORTAL TO THE DEPTHS", l + 18 * d, t + 28 * d, 18 * d, 0xFFFFD24A, 1f, false);
            float cx = l + w / 2f, cy = t + h / 2f;
            icon(c, Gfx.I_PORTAL, cx, cy - 56 * d, 22 * d, 0xFF8FC0FF);
            text(c, "FLOOR " + g.selFloor, cx, cy + 10 * d, 34 * d, 0xFFFFFFFF, 1f, true);
            text(c, "Deepest reached: " + g.bestFloor, cx, cy + 82 * d - 18 * d, 11 * d, 0xFF9A95A5, 1f, true);
            float[] mn = g.portalRect(0), pl = g.portalRect(1), mx = g.portalRect(2), en = g.portalRect(3), cs = g.portalRect(4);
            button(c, mn[0], mn[1], mn[2], mn[3], "-", 0xFF303050, g.selFloor > 1);
            button(c, pl[0], pl[1], pl[2], pl[3], "+", 0xFF303050, g.selFloor < g.bestFloor);
            button(c, mx[0], mx[1], mx[2], mx[3], "DEEPEST", 0xFF303050, true);
            button(c, en[0], en[1], en[2], en[3], "ENTER", 0xFF204820, true);
            button(c, cs[0], cs[1], cs[2], cs[3], "STAY", 0xFF483018, true);
        } else if (g.menuType == 5) {
            text(c, g.storySpeaker(), l + 18 * d, t + 34 * d, 19 * d, 0xFFFFD24A, 1f, false);
            text(c, "ХРОНИКИ ПЕПЕЛЬФОЛЛА", l + 18 * d, t + 62 * d, 11 * d, 0xFF9FC4FF, 1f, false);
            String line = g.storyLine();
            String[] words = line.split(" ");
            String row = "";
            int lineNo = 0;
            float yy = t + 112 * d;
            for (int i = 0; i < words.length; i++) {
                String candidate = row.length() == 0 ? words[i] : row + " " + words[i];
                if (candidate.length() > 42 && row.length() > 0) {
                    text(c, row, l + 22 * d, yy + lineNo * 24 * d, 13 * d, 0xFFE6E0D8, 1f, false);
                    lineNo++;
                    row = words[i];
                } else row = candidate;
            }
            if (row.length() > 0) text(c, row, l + 22 * d, yy + lineNo * 24 * d, 13 * d, 0xFFE6E0D8, 1f, false);
            text(c, g.storyPage < 3 ? "КОСНИТЕСЬ, ЧТОБЫ ПРОДОЛЖИТЬ" : "КОСНИТЕСЬ, ЧТОБЫ ЗАКРЫТЬ", l + w / 2, t + h - 28 * d, 11 * d, 0xFFFFD24A, 1f, true);
        } else {
            text(c, "CAPTAIN DROSS: MERCENARIES", l + 18 * d, t + 28 * d, 18 * d, 0xFFFFD24A, 1f, false);
            for (int i = 0; i < 3; i++) {
                float[] r = g.mercRect(i);
                boolean hired = g.compType == i;
                fill.setColor(hired ? 0xFF1E2A22 : 0xFF15121C);
                rect.set(r[0], r[1], r[0] + r[2], r[1] + r[3]);
                c.drawRoundRect(rect, 8 * d, 8 * d, fill);
                stroke.setColor(hired ? 0xFF6BE06B : 0xFF4A4458);
                stroke.setStrokeWidth(2 * d);
                c.drawRoundRect(rect, 8 * d, 8 * d, stroke);
                c.save();
                c.translate(r[0] + r[2] / 2, r[1] + 62 * d);
                c.scale(d * 1.4f, d * 1.4f);
                switch (i) {
                    case 0: person(c, 0, 0, 0xFF6B7A99, 0xFFD8B050, 0xFFD8A878, 0, 1, 5, 1, 0, false); break;
                    case 1: person(c, 0, 0, 0xFF3F6A34, 0xFF6B4A2B, 0xFFD8A878, 0, 3, 4, 1, 0, false); break;
                    default: person(c, 0, 0, 0xFFE8E0F0, 0xFFD8B050, 0xFFE8C8A0, 0xFFC8A060, 3, 3, 1, 0, false); break;
                }
                c.restore();
                text(c, Defs.COMP_NAME[i], r[0] + r[2] / 2, r[1] + 108 * d, 14 * d, Defs.COMP_COL[i], 1f, true);
                text(c, Defs.COMP_ROLE[i], r[0] + r[2] / 2, r[1] + 122 * d, 10 * d, 0xFFCCCCCC, 1f, true);
                text(c, hired ? "HIRED (rank " + g.compRank + ")" : "Hire: " + g.hireCost() + "g", r[0] + r[2] / 2, r[1] + 140 * d, 11 * d,
                        hired ? 0xFF6BE06B : (g.gold >= g.hireCost() ? 0xFFE8B923 : 0xFFFF6B6B), 1f, true);
            }
            float[] tr = g.mercRect(3), dm = g.mercRect(4);
            String tl = g.compRank >= 5 ? "TRAINING MAX" : "TRAIN +20% DMG " + g.trainCost() + "g";
            button(c, tr[0], tr[1], tr[2], tr[3], tl, 0xFF204820, g.compType >= 0 && g.compRank < 5 && g.gold >= g.trainCost());
            button(c, dm[0], dm[1], dm[2], dm[3], "DISMISS", 0xFF483018, g.compType >= 0);
            text(c, "Gold " + g.gold, l + w - 18 * d - 70 * d, t + h - 22 * d, 13 * d, 0xFFE8B923, 1f, false);
        }
        if (g.invMsgT > 0) text(c, g.invMsg, l + w / 2, t + h - 64 * d, 12 * d, 0xFFFF6B6B, 1f, true);
    }

    // =================================================================
    // title, class select, death
    // =================================================================
    void drawMenuBackdrop(Canvas c) {
        float ts = 128 * d / 1.5f;
        float off = (time * 12 * d) % ts;
        for (int ty = -1; ty * ts < H + ts; ty++) {
            for (int tx = -1; tx * ts < W + ts; tx++) {
                rect.set(tx * ts - off, ty * ts - off * 0.5f, (tx + 1) * ts - off + 1, (ty + 1) * ts - off * 0.5f + 1);
                c.drawBitmap(Gfx.cobble[(tx * 7 + ty * 3 + 64) & 3], null, rect, bmpP);
            }
        }
        fill.setColor(0xB8060408);
        c.drawRect(0, 0, W, H, fill);
        for (int i = 0; i < 40; i++) {
            float sx = (hash(i, 31) % 1000) / 1000f, sy = (hash(i, 17) % 1000) / 1000f;
            float spd = 14 + (hash(i, 5) % 20);
            float x = (sx * W + (float) Math.sin(time + i) * 16 * d) % W;
            float y = ((sy * H - time * spd * d) % H + H) % H;
            float a = 0.35f + 0.35f * (float) Math.sin(time * 2 + i);
            fill.setColor(((int) (a * 255) << 24) | 0x00FF9A3A);
            c.drawCircle(x, y, (1.2f + (i % 3) * 0.7f) * d, fill);
        }
        c.drawRect(0, 0, W, H, vigP);
    }

    void drawTitle(Canvas c) {
        text(c, "ASHEN CRUSADE", W / 2f, H * 0.30f + 3 * d, 52 * d, 0xFF3A1A08, 1f, true);
        text(c, "ASHEN CRUSADE", W / 2f, H * 0.30f, 52 * d, 0xFFE8B040, 1f, true);
        text(c, "Descend. Slay. Collect.", W / 2f, H * 0.30f + 32 * d, 16 * d, 0xFFCCCCCC, 1f, true);
        float bw = 230 * d, bh = 44 * d;
        int row = 0;
        if (g.hasSave) {
            String info = GameView.CLASS_NAME[GameView.clampI(g.prefs.getInt("cls", 0), 0, 2)] + " Lv " + g.prefs.getInt("level", 1) + "  Floor " + g.prefs.getInt("floor", 1);
            button(c, W / 2f - bw / 2, g.titleBtnY(0) - bh / 2, bw, bh, "CONTINUE", 0xFF204820, true);
            text(c, info, W / 2f, g.titleBtnY(0) + bh / 2 + 14 * d, 11 * d, 0xFFAAAAAA, 1f, true);
            row = 1;
        }
        button(c, W / 2f - bw / 2, g.titleBtnY(row) - bh / 2 + (g.hasSave ? 10 * d : 0), bw, bh, "NEW GAME", 0xFF402818, true);
    }

    void drawClassSelect(Canvas c) {
        text(c, "CHOOSE YOUR HERO", W / 2f, g.cardT() - 16 * d, 26 * d, 0xFFE8B040, 1f, true);
        for (int i = 0; i < 3; i++) {
            float cw = g.cardW(), l = g.cardCx(i) - cw / 2, t = g.cardT(), h = g.cardH();
            panel(c, l, t, cw, h);
            c.save();
            try {
                c.translate(g.cardCx(i), t + 74 * d);
                c.scale(d * 1.7f, d * 1.7f);
                drawHero(c, 0, 0, i, 1, 0.35f, -1f, (float) Math.sin(time * 3 + i) * 1.5f, false, false);
            } catch (RuntimeException | LinkageError previewError) {
                // Never hide a broken preview behind the old two-circle placeholder.
                Log.e("AshenCrusade", "Hero preview failed for class " + i, previewError);
                drawHumanPreviewFallback(c, i);
            } finally {
                c.restore();
            }
            text(c, GameView.CLASS_NAME[i], g.cardCx(i), t + 134 * d, 16 * d, GameView.RES_TOP[i], 1f, true);
            text(c, GameView.CLASS_DESC1[i], g.cardCx(i), t + 150 * d, 10 * d, 0xFFCCCCCC, 1f, true);
            text(c, GameView.CLASS_DESC2[i], g.cardCx(i), t + 163 * d, 10 * d, 0xFFAAAAAA, 1f, true);
            text(c, Defs.SPEC_NAME[i][0] + " / " + Defs.SPEC_NAME[i][1].substring(0, Math.min(5, Defs.SPEC_NAME[i][1].length())) + ".", g.cardCx(i), t + 177 * d, 9 * d, 0xFF8FB0FF, 1f, true);
            text(c, "Resource: " + GameView.RES_NAME[i], g.cardCx(i), t + 191 * d, 9.5f * d, 0xFF888888, 1f, true);
        }
        text(c, "Tap a hero to begin", W / 2f, g.cardT() + g.cardH() + 28 * d, 14 * d, 0xFFFFFFFF, 1f, true);
    }

    /** Independent, class-shaped human fallback used only if the detailed renderer fails. */
    void drawHumanPreviewFallback(Canvas c, int cl) {
        int armor = cl == 0 ? 0xFF65758E : (cl == 1 ? 0xFF344A82 : 0xFF52633D);
        int trim = cl == 0 ? 0xFFD7C28A : (cl == 1 ? 0xFF8DBCE0 : 0xFFC39A62);
        int leather = cl == 1 ? 0xFF34243D : 0xFF493326;
        int skin = 0xFFE0B48C;
        int hair = cl == 0 ? 0xFF4A3025 : (cl == 1 ? 0xFF25202A : 0xFF593A24);

        // Separate boots and legs, with class-specific stance.
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(7f);
        stroke.setColor(0xFF17151A);
        c.drawLine(-6, 1, -9, 14, stroke);
        c.drawLine(6, 1, 9, 14, stroke);
        stroke.setStrokeWidth(5f);
        stroke.setColor(armor);
        c.drawLine(-6, 1, -9, 12, stroke);
        c.drawLine(6, 1, 9, 12, stroke);
        fill.setColor(0xFF211B1B);
        c.drawRoundRect(-14, 11, -3, 16, 2, 2, fill);
        c.drawRoundRect(3, 11, 14, 16, 2, 2, fill);

        // Arms are articulated and visibly separated from the torso.
        stroke.setColor(0xFF211B1B);
        stroke.setStrokeWidth(cl == 0 ? 8f : 6f);
        c.drawLine(-10, -13, -17, -2, stroke);
        c.drawLine(10, -13, 17, -2, stroke);
        stroke.setColor(cl == 0 ? armor : leather);
        stroke.setStrokeWidth(cl == 0 ? 5.5f : 4.5f);
        c.drawLine(-10, -13, -17, -2, stroke);
        c.drawLine(10, -13, 17, -2, stroke);
        fill.setColor(skin);
        c.drawCircle(-17, -2, 2.8f, fill);
        c.drawCircle(17, -2, 2.8f, fill);

        // Different torso silhouettes: plate, long robe and fitted leather.
        fill.setColor(cl == 0 ? armor : (cl == 1 ? 0xFF303D72 : leather));
        path.reset();
        if (cl == 0) {
            path.moveTo(-13, -19); path.lineTo(13, -19); path.lineTo(10, -2);
            path.lineTo(7, 5); path.lineTo(-7, 5); path.lineTo(-10, -2);
        } else if (cl == 1) {
            path.moveTo(-10, -19); path.lineTo(10, -19); path.lineTo(14, 8);
            path.lineTo(9, 12); path.lineTo(-9, 12); path.lineTo(-14, 8);
        } else {
            path.moveTo(-11, -18); path.lineTo(11, -18); path.lineTo(8, -2);
            path.lineTo(11, 6); path.lineTo(-11, 6); path.lineTo(-8, -2);
        }
        path.close();
        c.drawPath(path, fill);
        stroke.setColor(0xFF17151A);
        stroke.setStrokeWidth(1.8f);
        c.drawPath(path, stroke);
        stroke.setColor(trim);
        stroke.setStrokeWidth(2f);
        c.drawLine(-8, -12, 8, -12, stroke);
        c.drawLine(-7, -4, 7, -4, stroke);
        fill.setColor(trim);
        c.drawRect(-2, 1, 2, 5, fill);

        // Neck, head, facial features and class-specific headgear.
        fill.setColor(skin);
        c.drawRect(-3, -23, 3, -18, fill);
        c.drawOval(-8, -39, 8, -22, fill);
        fill.setColor(hair);
        if (cl == 0) {
            rect.set(-9, -41, 9, -25);
            c.drawArc(rect, 180, 180, true, fill);
            fill.setColor(armor);
            path.reset(); path.moveTo(-10, -29); path.lineTo(-8, -42);
            path.lineTo(0, -45); path.lineTo(8, -42); path.lineTo(10, -29);
            path.close(); c.drawPath(path, fill);
            fill.setColor(trim); c.drawRect(-9, -31, 9, -28, fill);
        } else if (cl == 1) {
            path.reset(); path.moveTo(-10, -30); path.lineTo(-8, -41);
            path.lineTo(0, -47); path.lineTo(8, -41); path.lineTo(10, -30);
            path.close(); c.drawPath(path, fill);
            fill.setColor(trim); c.drawCircle(0, -36, 2, fill);
        } else {
            rect.set(-10, -42, 10, -24);
            c.drawArc(rect, 180, 180, true, fill);
            fill.setColor(leather);
            c.drawRect(-10, -31, -7, -22, fill);
            c.drawRect(7, -31, 10, -22, fill);
        }
        fill.setColor(0xFF241A18);
        c.drawCircle(-3, -31, 0.9f, fill);
        c.drawCircle(3, -31, 0.9f, fill);
        stroke.setColor(0xFF704438);
        stroke.setStrokeWidth(0.8f);
        c.drawLine(-2, -26, 2, -26, stroke);

        // Readable weapon silhouettes make the three roles distinct.
        stroke.setStrokeCap(Paint.Cap.ROUND);
        if (cl == 0) {
            stroke.setColor(0xFF5A3920); stroke.setStrokeWidth(4f);
            c.drawLine(19, -4, 30, -29, stroke);
            stroke.setColor(0xFFDCE4EF); stroke.setStrokeWidth(3f);
            c.drawLine(19, -4, 30, -29, stroke);
            stroke.setColor(trim); stroke.setStrokeWidth(3f);
            c.drawLine(16, -10, 23, -7, stroke);
        } else if (cl == 1) {
            stroke.setColor(0xFF79542F); stroke.setStrokeWidth(3f);
            c.drawLine(18, -3, 21, -32, stroke);
            fill.setColor(0xFF62C8F2); c.drawCircle(21, -34, 4, fill);
            fill.setColor(0x99A8E8FF); c.drawCircle(21, -34, 7, fill);
        } else {
            stroke.setColor(0xFF79542F); stroke.setStrokeWidth(3f);
            rect.set(14, -23, 34, -3);
            c.drawArc(rect, 265, 190, false, stroke);
            stroke.setColor(0xFFE6DCCB); stroke.setStrokeWidth(1.5f);
            c.drawLine(17, -4, 31, -22, stroke);
        }
    }

    void drawDead(Canvas c) {
        fill.setColor(((int) (190 * Math.min(1f, g.stateT)) << 24) | 0x00200000);
        c.drawRect(0, 0, W, H, fill);
        text(c, "YOU HAVE FALLEN", W / 2f, H * 0.4f, 46 * d, 0xFFC02020, Math.min(1f, g.stateT), true);
        text(c, "Floor " + g.floor + "   Level " + g.level + "   Kills " + g.kills + "   Gold " + g.gold,
                W / 2f, H * 0.4f + 36 * d, 18 * d, 0xFFDDDDDD, Math.min(1f, g.stateT), true);
        if (g.stateT > 1.2f) {
            float a = 0.5f + 0.5f * (float) Math.sin(time * 3);
            text(c, "TAP TO RETURN TO TOWN (lose 10% gold)", W / 2f, H * 0.7f, 20 * d, 0xFFFFFFFF, a, true);
        }
    }
}
