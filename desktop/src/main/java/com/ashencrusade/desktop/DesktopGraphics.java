package com.ashencrusade.desktop;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Java2D port of Android Gfx's procedural world textures.
 * Textures are generated once and cached; no Android classes or runtime assets
 * are required, so the same deterministic world palette works on Windows.
 */
final class DesktopGraphics {
    static final int TEX = 96;
    private final BufferedImage[] floor = new BufferedImage[8];
    private final BufferedImage[] cobble = new BufferedImage[6];
    private final BufferedImage[] wallFace = new BufferedImage[4];
    private final BufferedImage[] wallTop = new BufferedImage[3];
    private final BufferedImage[] glow = new BufferedImage[5];
    private final BufferedImage[][] biomeFloor = new BufferedImage[4][8];
    private final BufferedImage[][] biomeWallFace = new BufferedImage[4][4];
    private final BufferedImage[][] biomeWallTop = new BufferedImage[4][3];
    private final BufferedImage shadow;
    private final BufferedImage panel;

    DesktopGraphics() {
        for (int i = 0; i < floor.length; i++) floor[i] = makeFloor(i);
        for (int i = 0; i < cobble.length; i++) cobble[i] = makeCobble(i);
        for (int i = 0; i < wallFace.length; i++) wallFace[i] = makeWallFace(i);
        for (int i = 0; i < wallTop.length; i++) wallTop[i] = makeWallTop(i);
        Color[] biomeTints = {
                new Color(138, 116, 164), // Forgotten catacombs: violet stone
                new Color(84, 142, 91),   // Black forest: moss and deep green
                new Color(91, 157, 211),  // Frozen crypts: glacial blue
                new Color(174, 91, 58)    // Ashen wastes: scorched rust
        };
        for (int biome = 0; biome < 4; biome++) {
            for (int i = 0; i < floor.length; i++) biomeFloor[biome][i] = tint(floor[i], biomeTints[biome], 86);
            for (int i = 0; i < wallFace.length; i++) biomeWallFace[biome][i] = tint(wallFace[i], biomeTints[biome], 92);
            for (int i = 0; i < wallTop.length; i++) biomeWallTop[biome][i] = tint(wallTop[i], biomeTints[biome], 84);
        }
        glow[0] = makeGlow(new Color(255, 160, 60));
        glow[1] = makeGlow(new Color(110, 170, 255));
        glow[2] = makeGlow(new Color(255, 60, 40));
        glow[3] = makeGlow(new Color(255, 220, 90));
        glow[4] = makeGlow(new Color(110, 255, 150));
        shadow = makeShadow();
        panel = makePanel();
    }

    void drawTile(Graphics2D g, byte tile, boolean town, int tx, int ty,
                  byte[] map, int mapWidth, int mapHeight, int sx, int sy, int size) {
        drawTile(g, tile, town, tx, ty, map, mapWidth, mapHeight, sx, sy, size, 0);
    }

    void drawTile(Graphics2D g, byte tile, boolean town, int tx, int ty,
                  byte[] map, int mapWidth, int mapHeight, int sx, int sy, int size, int biome) {
        int h = hash(tx, ty);
        int palette = Math.max(0, Math.min(3, biome));
        BufferedImage texture;
        if (tile != 0) {
            if (town) {
                int variant = Math.floorMod(h, 7) == 0 ? 4 + ((h >>> 4) & 1) : (h & 3);
                texture = cobble[variant];
            } else {
                texture = biomeFloor[palette][h & 7];
            }
        } else {
            boolean below = ty + 1 < mapHeight && map[(ty + 1) * mapWidth + tx] != 0;
            texture = below ? biomeWallFace[palette][h & 3]
                    : biomeWallTop[palette][Math.floorMod(h, wallTop.length)];
        }
        g.drawImage(texture, sx, sy, size + 1, size + 1, null);
    }

    private static BufferedImage tint(BufferedImage source, Color color, int alpha) {
        BufferedImage result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(source, 0, 0, null);
        g.setComposite(AlphaComposite.SrcAtop);
        g.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
        g.fillRect(0, 0, result.getWidth(), result.getHeight());
        g.dispose();
        return result;
    }

    /**
     * Adds architectural relief to the exposed dungeon wall face. These are
     * purely visual details; they never alter the collision grid.
     */
    void drawDungeonArchitecture(Graphics2D g, int tx, int ty, int sx, int sy, int size, int biome) {
        int h = hash(tx, ty);
        Color stone = biome == 1 ? new Color(91, 125, 83, 190)
                : biome == 2 ? new Color(115, 157, 184, 195)
                : biome == 3 ? new Color(142, 83, 61, 190)
                : new Color(117, 105, 128, 190);
        Color highlight = biome == 1 ? new Color(157, 187, 124, 170)
                : biome == 2 ? new Color(194, 224, 239, 175)
                : biome == 3 ? new Color(208, 126, 78, 165)
                : new Color(183, 166, 192, 165);
        Graphics2D a = (Graphics2D) g.create();
        try {
            a.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // A continuous carved cornice makes the wall read as a structure.
            a.setColor(new Color(8, 7, 12, 125));
            a.fillRect(sx + 1, sy + 3, size - 2, 5);
            a.setColor(stone);
            a.fillRect(sx + 2, sy + 4, size - 4, 3);
            a.setColor(highlight);
            a.drawLine(sx + 3, sy + 4, sx + size - 4, sy + 4);
            switch (Math.floorMod(h, 7)) {
                case 0:
                case 1:
                    // Recessed stone pilaster with a broad capital and foot.
                    a.setColor(new Color(7, 6, 11, 135));
                    a.fillRoundRect(sx + 7, sy + 7, 34, 39, 5, 5);
                    a.setColor(stone);
                    a.fillRoundRect(sx + 11, sy + 8, 26, 37, 4, 4);
                    a.setColor(highlight);
                    a.fillRect(sx + 13, sy + 10, 3, 32);
                    a.fillRect(sx + 8, sy + 8, 32, 4);
                    a.fillRect(sx + 8, sy + 41, 32, 4);
                    break;
                case 2:
                    // Old iron chain and a small wall anchor.
                    a.setColor(new Color(25, 28, 31, 205));
                    a.setStroke(new BasicStroke(2f));
                    a.drawOval(sx + 21, sy + 8, 7, 9);
                    a.drawLine(sx + 24, sy + 17, sx + 24, sy + 35);
                    a.drawOval(sx + 21, sy + 28, 7, 9);
                    a.setColor(highlight);
                    a.drawLine(sx + 17, sy + 8, sx + 31, sy + 8);
                    break;
                case 3:
                    // Carved arch-stone motif with a worn central keystone.
                    a.setColor(new Color(12, 10, 15, 145));
                    a.drawArc(sx + 7, sy + 5, 34, 34, 0, 180);
                    a.setColor(highlight);
                    a.drawArc(sx + 9, sy + 7, 30, 30, 0, 180);
                    a.fillPolygon(new int[]{sx + 21, sx + 27, sx + 24},
                            new int[]{sy + 7, sy + 7, sy + 14}, 3);
                    break;
                case 4:
                    // Mossy or frost-bitten seams, depending on the region.
                    a.setColor(new Color(highlight.getRed(), highlight.getGreen(), highlight.getBlue(), 95));
                    a.fillOval(sx + 6, sy + 27, 15, 8);
                    a.fillOval(sx + 14, sy + 32, 19, 7);
                    a.drawLine(sx + 9, sy + 28, sx + 18, sy + 25);
                    break;
                default:
                    a.setColor(new Color(8, 7, 12, 90));
                    a.drawLine(sx + 7, sy + 16, sx + 17, sy + 23);
                    a.drawLine(sx + 17, sy + 23, sx + 13, sy + 37);
                    a.setColor(highlight);
                    a.drawLine(sx + 8, sy + 15, sx + 18, sy + 22);
                    break;
            }
        } finally {
            a.dispose();
        }
    }

    /** Biome-specific floor props: roots and fungi, ice shards, ash fissures and old runes. */
    void drawBiomeFloorProps(Graphics2D g, int tx, int ty, int sx, int sy, int size,
                             int biome, float time) {
        int h = hash(tx * 3 + 17, ty * 5 - 11);
        // More frequent biome landmarks make the floor identity readable at a glance.
        if (Math.floorMod(h, 4) != 0) return;
        int variant = Math.floorMod(h >>> 7, 4);
        Graphics2D p = (Graphics2D) g.create();
        try {
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            if (biome == 1) {
                // Black forest: creeping roots and small bioluminescent fungi.
                p.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                p.setColor(new Color(38, 67, 39, 175));
                int edge = variant % 2 == 0 ? sx + 2 : sx + size - 2;
                p.drawLine(edge, sy + 8, sx + size / 2, sy + 22);
                p.drawLine(sx + size / 2, sy + 22, sx + (variant % 2 == 0 ? 17 : 31), sy + 42);
                p.setColor(new Color(89, 135, 67, 180));
                p.drawLine(edge, sy + 8, sx + size / 2, sy + 22);
                if (variant == 0 || variant == 2) {
                    float bob = (float) Math.sin(time * 2.2 + tx * 0.7 + ty) * 1.4f;
                    p.setColor(new Color(130, 205, 103, 210));
                    p.fillOval(sx + 29, sy + 29 + Math.round(bob), 7, 5);
                    p.fillOval(sx + 36, sy + 33 + Math.round(bob), 5, 4);
                    p.setColor(new Color(213, 255, 166, 220));
                    p.fillOval(sx + 31, sy + 30 + Math.round(bob), 2, 2);
                }
            } else if (biome == 2) {
                // Frozen crypts: faceted crystal clusters with bright ice edges.
                int cx = sx + 24 + (variant - 1) * 3, base = sy + 39;
                p.setColor(new Color(69, 139, 183, 175));
                p.fillPolygon(new int[]{cx - 10, cx - 5, cx - 3, cx - 13},
                        new int[]{base, base - 20, base, base + 1}, 4);
                p.fillPolygon(new int[]{cx - 3, cx + 3, cx + 8, cx + 1},
                        new int[]{base, base - 28, base, base + 1}, 4);
                p.fillPolygon(new int[]{cx + 4, cx + 10, cx + 14, cx + 8},
                        new int[]{base, base - 16, base, base + 1}, 4);
                p.setColor(new Color(195, 235, 255, 205));
                p.drawLine(cx + 3, base - 26, cx + 3, base - 3);
                p.drawLine(cx - 5, base - 17, cx - 4, base - 3);
                p.setColor(new Color(126, 202, 242, 80));
                p.fillOval(cx - 14, base - 5, 30, 8);
                // A slow glint travels across the crystal faces instead of leaving them static.
                float shimmer = 0.5f + 0.5f * (float) Math.sin(time * 2.7f + tx * 0.8f + ty * 0.55f);
                int glintAlpha = 65 + Math.round(shimmer * 150);
                p.setColor(new Color(232, 250, 255, glintAlpha));
                p.setStroke(new BasicStroke(1.2f));
                p.drawLine(cx + 3, base - 25, cx + 3, base - 13);
                p.drawLine(cx - 2, base - 20, cx + 2, base - 16);
                p.fillOval(cx + 1, base - 23, 3, 3);
            } else if (biome == 3) {
                // Ashen wastes: glowing hairline fissures and charred stone splinters.
                p.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                p.setColor(new Color(95, 42, 30, 190));
                p.drawLine(sx + 7, sy + 10, sx + 19, sy + 22);
                p.drawLine(sx + 19, sy + 22, sx + 13, sy + 37);
                p.drawLine(sx + 19, sy + 22, sx + 39, sy + 32);
                p.setStroke(new BasicStroke(1f));
                p.setColor(new Color(255, 111, 54, 185));
                p.drawLine(sx + 8, sy + 10, sx + 19, sy + 22);
                p.drawLine(sx + 19, sy + 22, sx + 14, sy + 34);
                float glow = 0.65f + 0.35f * (float) Math.sin(time * 3.1 + tx + ty * 0.4);
                p.setColor(new Color(255, 160, 76, Math.max(35, Math.min(150, (int) (glow * 150)))));
                p.fillOval(sx + 16, sy + 19, 5, 5);
                p.setColor(new Color(52, 39, 34, 190));
                p.fillPolygon(new int[]{sx + 30, sx + 38, sx + 34}, new int[]{sy + 8, sy + 17, sy + 20}, 3);
            } else {
                // Catacombs: worn rune rings and scattered old bone fragments.
                float runePulse = 0.5f + 0.5f * (float) Math.sin(time * 2.1f + tx * 0.45f + ty * 0.6f);
                p.setColor(new Color(147, 122, 91, 90 + Math.round(runePulse * 95)));
                p.setStroke(new BasicStroke(1.5f));
                p.drawOval(sx + 12, sy + 12, 24, 24);
                p.drawOval(sx + 17, sy + 17, 14, 14);
                p.drawLine(sx + 24, sy + 10, sx + 24, sy + 38);
                p.drawLine(sx + 10, sy + 24, sx + 38, sy + 24);
                // A faint rune spark circles the old seal.
                double angle = time * 0.9 + tx * 0.7 + ty;
                int sparkX = sx + 24 + Math.round((float) Math.cos(angle) * 13);
                int sparkY = sy + 24 + Math.round((float) Math.sin(angle) * 13);
                p.setColor(new Color(218, 198, 155, 80 + Math.round(runePulse * 150)));
                p.fillOval(sparkX - 2, sparkY - 2, 4, 4);
                p.setColor(new Color(205, 190, 160, 160));
                p.drawLine(sx + 5, sy + 40, sx + 16, sy + 35);
                p.drawLine(sx + 13, sy + 35, sx + 17, sy + 37);
                p.drawLine(sx + 5, sy + 40, sx + 8, sy + 43);
            }
        } finally { p.dispose(); }
    }

    void drawDungeonDetail(Graphics2D g, int tx, int ty, int sx, int sy, int size) {
        int h = hash(tx, ty);
        Graphics2D detail = (Graphics2D) g.create();
        try {
            detail.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            switch (Math.floorMod(h, 11)) {
                case 0:
                    detail.setColor(new Color(8, 7, 12, 105));
                    detail.fillOval(sx + 8, sy + 29, 18, 8);
                    detail.setColor(new Color(126, 118, 112, 145));
                    detail.fillPolygon(new int[]{sx + 10, sx + 18, sx + 23, sx + 14},
                            new int[]{sy + 30, sy + 22, sy + 29, sy + 35}, 4);
                    detail.setColor(new Color(195, 183, 162, 85));
                    detail.drawLine(sx + 12, sy + 29, sx + 18, sy + 25);
                    break;
                case 1:
                    detail.setColor(new Color(65, 92, 48, 92));
                    detail.fillOval(sx + 5, sy + 5, 15, 10);
                    detail.fillOval(sx + 11, sy + 11, 12, 8);
                    detail.setColor(new Color(120, 139, 76, 80));
                    detail.drawLine(sx + 9, sy + 8, sx + 16, sy + 7);
                    break;
                case 2:
                    detail.setColor(new Color(160, 112, 66, 75));
                    detail.drawOval(sx + 12, sy + 12, 23, 23);
                    detail.drawLine(sx + 23, sy + 15, sx + 23, sy + 32);
                    detail.drawLine(sx + 16, sy + 23, sx + 31, sy + 23);
                    detail.drawLine(sx + 18, sy + 18, sx + 28, sy + 28);
                    break;
                case 3:
                    detail.setColor(new Color(0, 0, 0, 105));
                    detail.drawLine(sx + 8, sy + 14, sx + 17, sy + 21);
                    detail.drawLine(sx + 17, sy + 21, sx + 13, sy + 31);
                    detail.drawLine(sx + 17, sy + 21, sx + 27, sy + 27);
                    detail.setColor(new Color(190, 177, 154, 65));
                    detail.drawLine(sx + 9, sy + 13, sx + 18, sy + 20);
                    break;
                case 4:
                    detail.setColor(new Color(30, 25, 20, 115));
                    detail.fillOval(sx + 27, sy + 8, 13, 9);
                    detail.setColor(new Color(122, 91, 56, 90));
                    detail.drawOval(sx + 27, sy + 8, 13, 9);
                    break;
                default:
                    break;
            }
        } finally {
            detail.dispose();
        }
    }

    void drawShadow(Graphics2D g, float cx, float cy, float radius, float alpha) {
        int d = Math.max(2, Math.round(radius * 2));
        Graphics2D copy = (Graphics2D) g.create();
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                Math.max(0f, Math.min(1f, alpha))));
        copy.drawImage(shadow, Math.round(cx - d / 2f), Math.round(cy - d / 2f), d, d, null);
        copy.dispose();
    }

    void drawGlow(Graphics2D g, int kind, float cx, float cy, float radius, float alpha) {
        int d = Math.max(2, Math.round(radius * 2));
        Graphics2D copy = (Graphics2D) g.create();
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                Math.max(0f, Math.min(1f, alpha))));
        copy.drawImage(glow[Math.floorMod(kind, glow.length)],
                Math.round(cx - d / 2f), Math.round(cy - d / 2f), d, d, null);
        copy.dispose();
    }

    static int floorVariant(int x, int y) { return hash(x, y) & 7; }
    static int cobbleVariant(int x, int y) {
        int h = hash(x, y);
        return Math.floorMod(h, 7) == 0 ? 4 + ((h >>> 4) & 1) : (h & 3);
    }

    private static int hash(int x, int y) {
        int h = x * 0x45d9f3b + y * 0x119de1f;
        h ^= h >>> 16; h *= 0x45d9f3b; h ^= h >>> 16;
        return h;
    }

    private static BufferedImage image(int w, int h, Random random, int r, int green, int b, int amp) {
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int n = random.nextInt(amp * 2 + 1) - amp;
            image.setRGB(x, y, new Color(clamp(r + n), clamp(green + n), clamp(b + n)).getRGB());
        }
        return image;
    }

    private static int clamp(int value) { return Math.max(0, Math.min(255, value)); }

    private static BufferedImage makeFloor(int seed) {
        Random random = new Random(seed * 977L + 13);
        int base = random.nextInt(8);
        BufferedImage image = image(TEX, TEX, random, 52 + base, 47 + base, 60 + base, 7);
        Graphics2D g = image.createGraphics();
        quality(g);
        for (int i = 0; i < 6; i++) {
            g.setColor(random.nextBoolean() ? new Color(0, 0, 0, 20) : new Color(255, 255, 255, 12));
            int x = random.nextInt(TEX - 20), y = random.nextInt(TEX - 20);
            g.fill(new Ellipse2D.Float(x, y, 26 + random.nextInt(30), 22 + random.nextInt(28)));
        }
        g.setColor(new Color(5, 4, 8, 205)); g.drawRect(1, 1, TEX - 3, TEX - 3);
        g.setColor(new Color(255, 255, 255, 42)); g.drawLine(4, 4, TEX - 4, 4); g.drawLine(4, 4, 4, TEX - 4);
        g.setColor(new Color(0, 0, 0, 52)); g.drawLine(TEX - 4, 4, TEX - 4, TEX - 4);
        g.drawLine(4, TEX - 4, TEX - 4, TEX - 4);
        int cracks = random.nextInt(3);
        for (int k = 0; k < cracks; k++) {
            float x = 12 + random.nextInt(TEX - 24), y = 12 + random.nextInt(TEX - 24);
            for (int step = 0; step < 5; step++) {
                float nx = Math.max(6, Math.min(TEX - 6, x + (random.nextFloat() - .4f) * 22));
                float ny = Math.max(6, Math.min(TEX - 6, y + (random.nextFloat() - .3f) * 22));
                g.setColor(new Color(0, 0, 0, 136)); g.drawLine(Math.round(x), Math.round(y), Math.round(nx), Math.round(ny));
                g.setColor(new Color(255, 255, 255, 22)); g.drawLine(Math.round(x + 1), Math.round(y + 1), Math.round(nx + 1), Math.round(ny + 1));
                x = nx; y = ny;
            }
        }
        if (random.nextInt(3) == 0) for (int i = 0; i < 5; i++) {
            g.setColor(new Color(72, 106, 52, 68));
            g.fill(new Ellipse2D.Float(random.nextInt(TEX), random.nextBoolean() ? random.nextInt(14) : TEX - random.nextInt(14),
                    4 + random.nextInt(7), 4 + random.nextInt(7)));
        }
        if (seed % 5 == 3) { g.setColor(new Color(96, 16, 16, 52)); g.fillOval(20, 30, 50, 32); }
        for (int i = 0; i < 30; i++) {
            g.setColor(random.nextBoolean() ? new Color(0, 0, 0, 34) : new Color(255, 255, 255, 26));
            int x = random.nextInt(TEX), y = random.nextInt(TEX), r = 1 + random.nextInt(2);
            g.fillOval(x, y, r, r);
        }
        g.dispose(); return image;
    }

    private static BufferedImage makeCobble(int variant) {
        Random random = new Random(variant * 631L + 5);
        BufferedImage image = image(TEX, TEX, random, 40, 36, 34, 5);
        Graphics2D g = image.createGraphics(); quality(g);
        for (int row = 0; row < 6; row++) for (int col = 0; col < 7; col++) {
            int x = col * 16 + (row % 2 == 0 ? 0 : 8) - 1, y = row * 16 + 1;
            int shade = 84 + random.nextInt(34);
            g.setColor(new Color(clamp(shade + 6), shade, clamp(shade - 8)));
            g.fillRoundRect(x, y, 14, 14, 7, 7);
            g.setColor(new Color(255, 255, 255, 56)); g.drawLine(x + 3, y + 2, x + 10, y + 2);
            g.setColor(new Color(0, 0, 0, 68)); g.drawLine(x + 3, y + 12, x + 11, y + 12);
        }
        if (variant >= 4) for (int i = 0; i < 46; i++) {
            int x = random.nextInt(TEX), y = 4 + random.nextInt(TEX - 4);
            g.setColor(new Color(40, 110 + random.nextInt(70), 48, 190));
            g.drawLine(x, y, x + random.nextInt(7) - 3, y - 4 - random.nextInt(5));
        }
        if (variant == 5) { g.setColor(new Color(104, 74, 46, 64)); g.fillOval(18, 24, 48, 36); }
        g.dispose(); return image;
    }

    private static BufferedImage makeWallTop(int variant) {
        Random random = new Random(variant * 313L + 1);
        BufferedImage image = image(TEX, TEX, random, 22, 19, 30, 4);
        Graphics2D g = image.createGraphics(); quality(g);
        for (int i = 0; i < 5; i++) {
            g.setColor(new Color(255, 255, 255, 16));
            int x = random.nextInt(TEX - 20), y = random.nextInt(TEX - 20);
            g.fillOval(x, y, 24, 18);
        }
        g.dispose(); return image;
    }

    private static BufferedImage makeWallFace(int variant) {
        Random random = new Random(variant * 211L + 9);
        BufferedImage image = image(TEX, TEX, random, 68, 62, 80, 6);
        Graphics2D g = image.createGraphics(); quality(g);
        g.setColor(new Color(30, 27, 40)); g.fillRect(0, 0, TEX, 38);
        g.setColor(new Color(255, 255, 255, 20)); g.fillRect(0, 0, TEX, 3);
        g.setColor(new Color(112, 104, 137)); g.drawLine(0, 40, TEX, 40);
        for (int row = 0; row < 3; row++) {
            int y = 41 + row * 18;
            g.setColor(new Color(0, 0, 0, 136)); g.drawLine(0, y + 17, TEX, y + 17);
            for (int col = 0; col < 4; col++) {
                int x = col * 32 + (row % 2 == 0 ? 0 : 16);
                g.setColor(random.nextBoolean() ? new Color(255, 255, 255, 22) : new Color(0, 0, 0, 22));
                g.fillRect(x + 1, y + 1, 30, 16);
                g.setColor(new Color(0, 0, 0, 136)); g.drawLine(x, y, x, y + 18);
            }
        }
        g.setPaint(new LinearGradientPaint(0, 40, 0, TEX,
                new float[]{0f, 1f}, new Color[]{new Color(0,0,0,0), new Color(0,0,0,128)}));
        g.fillRect(0, 40, TEX, TEX - 40);
        if (variant % 2 == 1) { g.setColor(new Color(72, 106, 52, 85)); g.fillRect(10 + random.nextInt(60), 43, 10, 20); }
        g.dispose(); return image;
    }

    private static BufferedImage makeGlow(Color color) {
        BufferedImage image = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new RadialGradientPaint(64, 64, 64,
                new float[]{0f, .3f, .65f, 1f},
                new Color[]{new Color(color.getRed(),color.getGreen(),color.getBlue(),192),
                        new Color(color.getRed(),color.getGreen(),color.getBlue(),96),
                        new Color(color.getRed(),color.getGreen(),color.getBlue(),32),
                        new Color(color.getRed(),color.getGreen(),color.getBlue(),0)}));
        g.fillOval(0, 0, 128, 128); g.dispose(); return image;
    }

    void drawPanel(Graphics2D g,int x,int y,int width,int height) {
        g.drawImage(panel,x,y,width,height,null);
    }

    private static BufferedImage makePanel() {
        BufferedImage b=new BufferedImage(128,128,BufferedImage.TYPE_INT_ARGB);
        Random random=new Random(77);
        for(int y=0;y<128;y++)for(int x=0;x<128;x++){
            int n=random.nextInt(11)-5;
            int r=Math.max(0,Math.min(255,30+n));
            int green=Math.max(0,Math.min(255,26+n));
            int blue=Math.max(0,Math.min(255,38+n));
            b.setRGB(x,y,0xFF000000|(r<<16)|(green<<8)|blue);
        }
        Graphics2D g=b.createGraphics();
        try{
            g.setPaint(new RadialGradientPaint(64,64,90,
                    new float[]{0.3f,1f},new Color[]{new Color(0,0,0,0),new Color(0,0,0,105)}));
            g.fillRect(0,0,128,128);
            g.setColor(new Color(255,255,255,12));
            g.drawLine(4,4,124,4);g.drawLine(4,4,4,124);
        }finally{g.dispose();}
        return b;
    }

    private static BufferedImage makeShadow() {
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new RadialGradientPaint(32, 32, 32,
                new float[]{0f, .55f, 1f},
                new Color[]{new Color(0,0,0,176), new Color(0,0,0,112), new Color(0,0,0,0)}));
        g.fillOval(0, 0, 64, 64); g.dispose(); return image;
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
    }
}
