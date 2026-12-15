package com.ashencrusade.desktop;

import com.ashencrusade.core.EnemyBrain;
import com.ashencrusade.core.GameEntities;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.List;

/** Java2D world VFX: soft additive glows, projectile trails, ambient motes and radial lighting. */
final class DesktopVfxRenderer {
    private static BufferedImage lightBuffer;
    private static final float[][] DUNGEON_TORCHES = {
            // Four braziers frame the first chamber, so the entrance is never unlit.
            {18.5f * 48f, 18.5f * 48f}, {29.5f * 48f, 18.5f * 48f},
            {18.5f * 48f, 29.5f * 48f}, {29.5f * 48f, 29.5f * 48f},
            // Additional braziers mark the distant chambers.
            {6.5f * 48f, 6.5f * 48f}, {41.5f * 48f, 6.5f * 48f},
            {6.5f * 48f, 40.5f * 48f}, {41.5f * 48f, 40.5f * 48f}
    };
    private DesktopVfxRenderer() { }

    static void drawWorld(Graphics2D g, int width, int height, float cameraX, float cameraY,
                          float time, boolean inTown, int floor, float playerX, float playerY,
                          List<GameEntities.Enemy> enemies,
                          List<GameEntities.PlayerProjectile> playerShots,
                          List<GameEntities.Projectile> enemyShots,
                          List<DesktopLootSystem.Drop> drops) {
        Graphics2D fx = (Graphics2D) g.create();
        try {
            fx.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            drawEnvironment(fx, width, height, cameraX, cameraY, time, inTown, floor);
            drawLootGlows(fx, cameraX, cameraY, time, drops);
            drawEnemyGlows(fx, cameraX, cameraY, time, enemies);
            drawProjectiles(fx, cameraX, cameraY, time, playerShots, enemyShots);
            drawPlayerAura(fx, playerX - cameraX, playerY - cameraY, time);
            drawLighting(g, width, height, cameraX, cameraY, time, inTown, floor,
                    playerX, playerY, enemies, playerShots, enemyShots, drops);
            drawMotes(fx, width, height, time, inTown, floor);
            if (!inTown) drawBiomeWeather(fx, width, height, time, floor);
        } finally {
            fx.dispose();
        }
    }

    private static void drawEnvironment(Graphics2D g, int w, int h, float cx, float cy,
                                        float time, boolean town, int floor) {
        if (town) {
            drawTownTorches(g, cx, cy, time);
            float px = DesktopTownSystem.portalX(48, 48f) - cx;
            float py = DesktopTownSystem.portalY(48, 48f) - cy;
            glow(g, px, py, 82f + (float)Math.sin(time * 3f) * 7f,
                    new Color(65, 155, 255, 115), new Color(65, 155, 255, 0));
            for (int i = 0; i < DesktopTownSystem.NPC_COUNT; i++) {
                float nx = DesktopTownSystem.npcX(i, 48, 48f) - cx;
                float ny = DesktopTownSystem.npcY(i, 48, 48f) - cy;
                glow(g, nx, ny - 30, 48, new Color(255, 183, 92, 48), new Color(255, 183, 92, 0));
            }
        } else {
            drawDungeonTorches(g, cx, cy, time, floor);
            // Subtle drifting ember haze gives the dungeon a living atmosphere.
            for (int i = 0; i < 7; i++) {
                float wx = (float)(7 + i * 5 + Math.sin(time * .17 + i * 2.1) * 1.8) * 48f;
                float wy = (float)(9 + (i * 13 + floor * 3) % 29) * 48f;
                float sx = wx - cx, sy = wy - cy;
                if (sx > -100 && sx < w + 100 && sy > -100 && sy < h + 100)
                    glow(g, sx, sy, 38, new Color(255, 112, 48, 28), new Color(255, 112, 48, 0));
            }
        }
    }

    private static void drawDungeonTorches(Graphics2D g, float cx, float cy, float time, int floor) {
        int biome = floor <= 5 ? 0 : floor <= 10 ? 1 : floor <= 15 ? 2 : 3;
        Color flame = biome == 1 ? new Color(108, 210, 103) : biome == 2
                ? new Color(112, 205, 255) : biome == 3 ? new Color(255, 104, 45) : new Color(255, 125, 45);
        Color core = biome == 1 ? new Color(207, 255, 164) : biome == 2
                ? new Color(218, 249, 255) : biome == 3 ? new Color(255, 194, 110) : new Color(255, 218, 125);
        for (int i = 0; i < DUNGEON_TORCHES.length; i++) {
            float x = DUNGEON_TORCHES[i][0] - cx, y = DUNGEON_TORCHES[i][1] - cy;
            if (x < -90 || x > 820 || y < -90 || y > 660) continue;
            float flicker = 1f + .15f * (float)Math.sin(time * 16f + i * 1.7f)
                    + .07f * (float)Math.sin(time * 27f + i * 2.4f);
            glow(g, x, y - 10, 64f * flicker,
                    new Color(flame.getRed(), flame.getGreen(), flame.getBlue(), 130),
                    new Color(flame.getRed(), flame.getGreen(), flame.getBlue(), 0));
            g.setColor(new Color(37, 31, 31));
            g.fillRoundRect(Math.round(x - 7), Math.round(y - 3), 14, 25, 4, 4);
            g.setColor(new Color(105, 71, 48));
            g.fillRoundRect(Math.round(x - 4), Math.round(y - 8), 8, 14, 3, 3);
            g.setColor(new Color(flame.getRed(), flame.getGreen(), flame.getBlue(), 225));
            g.fill(new Ellipse2D.Float(x - 6, y - 21 - flicker * 2, 12, 22 * flicker));
            g.setColor(new Color(core.getRed(), core.getGreen(), core.getBlue(), 245));
            g.fill(new Ellipse2D.Float(x - 2.6f, y - 17 - flicker, 5.2f, 14 * flicker));
            for (int k = 0; k < 3; k++) {
                float phase = time * (1.7f + k * .25f) + i * 2.2f + k;
                float sx = x + (float)Math.sin(phase * 2.1f) * (4 + k * 2);
                float sy = y - 23 - (phase * 13f % 25f);
                g.setColor(new Color(core.getRed(), core.getGreen(), core.getBlue(), 120 + k * 35));
                g.fill(new Ellipse2D.Float(sx, sy, 2.5f, 2.5f));
            }
        }
    }

    private static void drawTownTorches(Graphics2D g, float cx, float cy, float time) {
        // Four wall braziers frame the Emberfall square and animate independently.
        float[][] positions = {
                {5.5f * 48f, 5.5f * 48f}, {42.5f * 48f, 5.5f * 48f},
                {5.5f * 48f, 42.5f * 48f}, {42.5f * 48f, 42.5f * 48f}
        };
        for (int i = 0; i < positions.length; i++) {
            float x = positions[i][0] - cx;
            float y = positions[i][1] - cy;
            if (x < -90 || x > 730 || y < -90 || y > 570) continue;
            float flicker = 1f + .13f * (float)Math.sin(time * 17f + i * 2.4f)
                    + .06f * (float)Math.sin(time * 29f + i);
            glow(g, x, y - 9, 58f * flicker,
                    new Color(255, 139, 55, 112), new Color(255, 100, 25, 0));
            g.setColor(new Color(65, 49, 39));
            g.fillRoundRect(Math.round(x - 5), Math.round(y - 2), 10, 23, 4, 4);
            g.setColor(new Color(255, 105, 35, 210));
            g.fill(new Ellipse2D.Float(x - 5, y - 17 - 2 * flicker, 10, 20 * flicker));
            g.setColor(new Color(255, 220, 125, 235));
            g.fill(new Ellipse2D.Float(x - 2.2f, y - 14 - 2 * flicker, 4.4f, 12 * flicker));
            for (int spark = 0; spark < 3; spark++) {
                float phase = time * (1.3f + spark * .2f) + i * 1.9f + spark * 2.1f;
                float sx = x + (float)Math.sin(phase * 2f) * (3 + spark * 2);
                float sy = y - 18 - (phase * 11f % 23f);
                int alpha = 90 + (int)(80 * (0.5f + 0.5f * Math.sin(phase * 4f)));
                g.setColor(new Color(255, 180 + spark * 18, 75, Math.min(255, alpha)));
                g.fill(new Ellipse2D.Float(sx, sy, 2.2f, 2.2f));
            }
        }
    }

    private static void drawLootGlows(Graphics2D g, float cx, float cy, float time,
                                      List<DesktopLootSystem.Drop> drops) {
        for (DesktopLootSystem.Drop d : drops) {
            float x = d.x - cx, y = d.y - cy + (float)Math.sin(time * 3f + d.x) * 2f;
            Color color = d.kind == 0 ? new Color(255, 205, 72, 120)
                    : d.kind == 1 ? new Color(92, 235, 145, 130)
                    : rarityColor(d.item == null ? 0 : d.item.rarity, 130);
            glow(g, x, y, d.kind == 2 ? 34 : 24, color, new Color(color.getRed(), color.getGreen(), color.getBlue(), 0));
            g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), 210));
            g.fill(new Ellipse2D.Float(x - 4, y - 4, 8, 8));
        }
    }

    private static Color rarityColor(int rarity, int alpha) {
        if (rarity >= 3) return new Color(255, 116, 55, alpha);
        if (rarity == 2) return new Color(255, 210, 72, alpha);
        if (rarity == 1) return new Color(94, 160, 255, alpha);
        return new Color(205, 210, 220, alpha);
    }

    private static void drawEnemyGlows(Graphics2D g, float cx, float cy, float time,
                                       List<GameEntities.Enemy> enemies) {
        for (GameEntities.Enemy e : enemies) {
            if (e.dead) continue;
            float x = e.x - cx, y = e.y - cy - e.r * .5f;
            if (e.type == EnemyBrain.BOSS) {
                Color boss = e.bossPhase >= 3 ? new Color(255, 70, 55, 125)
                        : e.bossPhase == 2 ? new Color(255, 150, 65, 105)
                        : new Color(170, 95, 255, 100);
                glow(g, x, y, e.r * (2.1f + .08f * (float)Math.sin(time * 5f)), boss,
                        new Color(boss.getRed(), boss.getGreen(), boss.getBlue(), 0));
                if (e.bossWarn > 0f) {
                    g.setColor(new Color(255, 70, 55, 105));
                    g.setStroke(new java.awt.BasicStroke(2.5f));
                    float radius = e.r + 18f + (0.75f - e.bossWarn) * 24f;
                    g.draw(new Ellipse2D.Float(x - radius, y - radius, radius * 2, radius * 2));
                }
            } else if (e.elite) {
                Color elite = e.eliteAffix == 0 ? new Color(100, 160, 255, 90)
                        : e.eliteAffix == 1 ? new Color(255, 205, 70, 95)
                        : new Color(185, 115, 255, 95);
                glow(g, x, y, e.r * 1.8f, elite,
                        new Color(elite.getRed(), elite.getGreen(), elite.getBlue(), 0));
            } else if (e.aggro) {
                Color alert = new Color(235, 65, 55, 35);
                glow(g, x, y, e.r * 1.4f, alert, new Color(235, 65, 55, 0));
            }
        }
    }

    private static void drawProjectiles(Graphics2D g, float cx, float cy, float time,
                                        List<GameEntities.PlayerProjectile> friendly,
                                        List<GameEntities.Projectile> hostile) {
        for (GameEntities.PlayerProjectile p : friendly) {
            float x = p.x - cx, y = p.y - cy;
            float speed = (float)Math.hypot(p.vx, p.vy);
            float ux = speed > .001f ? p.vx / speed : 1f;
            float uy = speed > .001f ? p.vy / speed : 0f;
            Color c = p.kind == 0 ? new Color(70, 170, 255) : new Color(255, 210, 95);
            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 90));
            g.setStroke(new java.awt.BasicStroke(p.kind == 0 ? 9f : 5f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.drawLine(Math.round(x - ux * 26), Math.round(y - uy * 26), Math.round(x), Math.round(y));
            glow(g, x, y, p.kind == 0 ? 26 : 20,
                    new Color(c.getRed(), c.getGreen(), c.getBlue(), 125),
                    new Color(c.getRed(), c.getGreen(), c.getBlue(), 0));
            g.setColor(c); g.fill(new Ellipse2D.Float(x - 4.5f, y - 4.5f, 9, 9));
            g.setColor(new Color(245, 250, 255, 220));
            g.fill(new Ellipse2D.Float(x - 1.8f, y - 1.8f, 3.6f, 3.6f));
        }
        for (GameEntities.Projectile p : hostile) {
            float x = p.x - cx, y = p.y - cy;
            float speed = (float)Math.hypot(p.vx, p.vy);
            float ux = speed > .001f ? p.vx / speed : -1f;
            float uy = speed > .001f ? p.vy / speed : 0f;
            g.setColor(new Color(255, 91, 48, 95));
            g.setStroke(new java.awt.BasicStroke(8f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            g.drawLine(Math.round(x - ux * 22), Math.round(y - uy * 22), Math.round(x), Math.round(y));
            glow(g, x, y, 27, new Color(255, 82, 35, 145), new Color(255, 82, 35, 0));
            g.setColor(new Color(255, 125, 55)); g.fill(new Ellipse2D.Float(x - 5, y - 5, 10, 10));
            g.setColor(new Color(255, 230, 160)); g.fill(new Ellipse2D.Float(x - 2, y - 2, 4, 4));
        }
    }

    private static void drawPlayerAura(Graphics2D g, float x, float y, float time) {
        float pulse = 1f + .08f * (float)Math.sin(time * 4f);
        glow(g, x, y, 42f * pulse, new Color(85, 145, 255, 32), new Color(85, 145, 255, 0));
    }

    private static void drawLighting(Graphics2D target, int w, int h, float cx, float cy,
                                     float time, boolean town, int floor, float px, float py,
                                     List<GameEntities.Enemy> enemies,
                                     List<GameEntities.PlayerProjectile> friendly,
                                     List<GameEntities.Projectile> hostile,
                                     List<DesktopLootSystem.Drop> drops) {
        if (lightBuffer == null || lightBuffer.getWidth() != w || lightBuffer.getHeight() != h)
            lightBuffer = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D mask = lightBuffer.createGraphics();
        try {
            mask.setComposite(AlphaComposite.Src);
            mask.setColor(town ? new Color(9, 14, 25, 112) : new Color(5, 4, 12, 174));
            mask.fillRect(0, 0, w, h);
            mask.setComposite(AlphaComposite.DstOut);
            mask.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            float flicker = 1f + .035f * (float)Math.sin(time * 11f);
            cutLight(mask, px - cx, py - cy, (town ? 285f : 235f) * flicker);
            if (town) {
                float[][] torches = {
                        {5.5f * 48f, 5.5f * 48f}, {42.5f * 48f, 5.5f * 48f},
                        {5.5f * 48f, 42.5f * 48f}, {42.5f * 48f, 42.5f * 48f}
                };
                for (float[] torch : torches)
                    cutLight(mask, torch[0] - cx, torch[1] - cy, 118f);
                cutLight(mask, DesktopTownSystem.portalX(48, 48f) - cx,
                        DesktopTownSystem.portalY(48, 48f) - cy, 205f);
                for (int i = 0; i < DesktopTownSystem.NPC_COUNT; i++)
                    cutLight(mask, DesktopTownSystem.npcX(i, 48, 48f) - cx,
                            DesktopTownSystem.npcY(i, 48, 48f) - cy, 105f);
            } else {
                for (float[] torch : DUNGEON_TORCHES)
                    cutLight(mask, torch[0] - cx, torch[1] - cy, 138f);
            }
            for (GameEntities.Enemy e : enemies) if (!e.dead && e.type == EnemyBrain.BOSS)
                cutLight(mask, e.x - cx, e.y - cy, 150f);
            for (GameEntities.PlayerProjectile p : friendly) cutLight(mask, p.x - cx, p.y - cy, 58f);
            for (GameEntities.Projectile p : hostile) cutLight(mask, p.x - cx, p.y - cy, 58f);
            for (DesktopLootSystem.Drop d : drops)
                if (d.kind == 2 && d.item != null && d.item.rarity >= 2)
                    cutLight(mask, d.x - cx, d.y - cy, 65f);
        } finally {
            mask.dispose();
        }
        target.drawImage(lightBuffer, 0, 0, null);
    }

    private static void cutLight(Graphics2D g, float x, float y, float radius) {
        if (radius <= 0f) return;
        g.setPaint(new RadialGradientPaint(x, y, radius,
                new float[]{0f, .58f, 1f},
                new Color[]{new Color(0, 0, 0, 238), new Color(0, 0, 0, 125),
                        new Color(0, 0, 0, 0)}));
        g.fill(new Ellipse2D.Float(x - radius, y - radius, radius * 2, radius * 2));
    }

    static void drawBiomeWeather(Graphics2D g, int width, int height, float time, int floor) {
        int biome = floor <= 5 ? 0 : floor <= 10 ? 1 : floor <= 15 ? 2 : 3;
        Color haze = biome == 1 ? new Color(92, 170, 95)
                : biome == 2 ? new Color(112, 183, 224)
                : biome == 3 ? new Color(205, 103, 65) : new Color(132, 112, 157);
        Graphics2D fog = (Graphics2D) g.create();
        try {
            fog.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (int i = 0; i < 4; i++) {
                float radius = Math.max(90f, width * (0.20f + (i % 2) * 0.06f));
                float x = (float) ((i * 0.29 + time * (biome == 2 ? 0.012 : 0.018)) % 1.25) * width;
                float y = height * (0.48f + (i % 3) * 0.17f)
                        + (float) Math.sin(time * 0.22 + i * 2.1) * 16f;
                Color center = new Color(haze.getRed(), haze.getGreen(), haze.getBlue(),
                        biome == 2 ? 22 : 17);
                Color middle = new Color(haze.getRed(), haze.getGreen(), haze.getBlue(), 8);
                fog.setPaint(new RadialGradientPaint(x, y, radius,
                        new float[]{0f, .62f, 1f},
                        new Color[]{center, middle, new Color(haze.getRed(), haze.getGreen(), haze.getBlue(), 0)}));
                fog.fill(new Ellipse2D.Float(x - radius, y - radius * .42f,
                        radius * 2f, radius * .84f));
            }
            // Fine drifting streaks distinguish snow and ash from the slower forest mist.
            if (biome == 2 || biome == 3) {
                for (int i = 0; i < 18; i++) {
                    float seed = ((hash(i * 97 + floor * 13) & 0x7fffffff) % 10000) / 10000f;
                    float x = (seed * width + time * (biome == 2 ? 34f : 17f)) % Math.max(1, width);
                    float y = ((i * 47f + time * (biome == 2 ? 52f : 18f)) % Math.max(1, height));
                    int alpha = biome == 2 ? 65 : 48;
                    fog.setColor(new Color(haze.getRed(), haze.getGreen(), haze.getBlue(), alpha));
                    if (biome == 2) fog.drawLine(Math.round(x), Math.round(y),
                            Math.round(x - 2), Math.round(y + 9 + i % 5));
                    else fog.fillOval(Math.round(x), Math.round(y), 2 + i % 2, 2 + i % 2);
                }
            }
        } finally { fog.dispose(); }
    }

    private static void drawMotes(Graphics2D g, int w, int h, float time, boolean town, int floor) {
        for (int i = 0; i < 42; i++) {
            float seedX = ((hash(i * 73 + floor * 17) & 0x7fffffff) % 10000) / 10000f;
            float seedY = ((hash(i * 131 + 9) & 0x7fffffff) % 10000) / 10000f;
            float speed = 5f + (i % 7) * 1.7f;
            float x = (seedX * w + time * speed * (town ? .32f : .52f)) % Math.max(1, w);
            float y = (seedY * h - time * speed * .42f) % Math.max(1, h);
            if (y < 0) y += h;
            float alpha = .12f + .18f * (float)Math.sin(time * 1.8f + i * 1.7f);
            int biome = floor <= 5 ? 0 : floor <= 10 ? 1 : floor <= 15 ? 2 : 3;
            int a = Math.max(0, Math.min(255, (int)(alpha * 255)));
            Color c;
            if (town) c = new Color(255, 222, 150, a);
            else if (biome == 1) c = new Color(139, 231, 125, a);
            else if (biome == 2) c = new Color(190, 231, 255, a);
            else if (biome == 3) c = new Color(255, 126, 67, a);
            else c = new Color(255, 169, 104, a);
            g.setColor(c);
            float r = biome == 2 && !town ? 1.6f + (i % 3) * .65f : 1f + (i % 3) * .55f;
            if (!town && biome == 2) {
                g.drawLine(Math.round(x), Math.round(y), Math.round(x - 1), Math.round(y + 4 + i % 4));
            } else {
                g.fill(new Ellipse2D.Float(x, y, r * 2, r * 2));
            }
            if (!town && biome == 1 && i % 7 == 0) {
                glow(g, x, y, 13f, new Color(115, 230, 115, a), new Color(115, 230, 115, 0));
            }
        }
    }

    private static int hash(int x) {
        x ^= x >>> 16; x *= 0x7feb352d; x ^= x >>> 15; x *= 0x846ca68b; x ^= x >>> 16;
        return x;
    }

    private static void glow(Graphics2D g, float x, float y, float radius, Color center, Color edge) {
        if (radius <= 0f) return;
        g.setPaint(new RadialGradientPaint(x, y, radius,
                new float[]{0f, .45f, 1f},
                new Color[]{center, new Color(center.getRed(), center.getGreen(), center.getBlue(),
                        Math.max(0, center.getAlpha() / 3)), edge}));
        g.fill(new Ellipse2D.Float(x - radius, y - radius, radius * 2, radius * 2));
    }
}
