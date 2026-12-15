package com.ashencrusade.desktop;

import java.util.Arrays;

/**
 * Builds connected dungeon layouts with biome-specific room shapes and
 * obstacle patterns. Tile value 0 is solid wall; non-zero tiles are walkable.
 */
final class DesktopBiomeMapGenerator {
    private static final byte FLOOR = 1;
    private static final byte WALL = 0;

    private DesktopBiomeMapGenerator() { }

    static void generate(byte[] map, int width, int height, int biome) {
        if (map == null || width < 32 || height < 32 || map.length < width * height) {
            throw new IllegalArgumentException("Dungeon map must be at least 32x32");
        }
        Arrays.fill(map, WALL);
        int b = Math.max(0, Math.min(3, biome));
        switch (b) {
            case 1: generateForest(map, width, height); break;
            case 2: generateIce(map, width, height); break;
            case 3: generateAsh(map, width, height); break;
            default: generateCatacombs(map, width, height); break;
        }
        // Every layout keeps a clear arrival hub around the portal/player spawn.
        carveRoom(map, width, 20, 20, 27, 27);
    }

    private static void generateCatacombs(byte[] map, int w, int h) {
        rooms(map, w, new int[][]{
                {4,4,15,15}, {32,4,43,15}, {17,17,30,30}, {4,32,15,43}, {32,32,43,43}
        });
        links(map, w, new int[][]{
                {9,15,9,23}, {9,23,17,23}, {38,15,38,23}, {30,23,38,23},
                {9,30,9,32}, {9,30,17,30}, {38,30,38,32}, {30,30,38,30}
        });
        pillars(map, w, new int[][]{{8,8},{11,12},{36,8},{40,12},{8,36},{12,40},{36,36},{40,40}});
    }

    private static void generateForest(byte[] map, int w, int h) {
        rooms(map, w, new int[][]{
                {3,5,16,16}, {31,3,44,16}, {16,17,31,30}, {3,31,16,44}, {31,31,44,44}
        });
        links(map, w, new int[][]{
                {9,16,9,23}, {9,23,16,23}, {38,16,38,23}, {31,23,38,23},
                {9,30,9,31}, {9,30,16,30}, {38,30,38,31}, {31,30,38,30}
        });
        // Root-choked clearings: paired stumps leave broad lanes around them.
        pillars(map, w, new int[][]{{5,8},{13,12},{34,7},{40,12},{6,35},{12,40},{35,35},{41,40}});
    }

    private static void generateIce(byte[] map, int w, int h) {
        rooms(map, w, new int[][]{
                {4,3,17,15}, {30,3,43,15}, {15,16,32,31}, {4,32,17,44}, {30,32,43,44}
        });
        links(map, w, new int[][]{
                {10,15,10,23}, {10,23,15,23}, {37,15,37,23}, {32,23,37,23},
                {10,31,10,32}, {10,31,15,31}, {37,31,37,32}, {32,31,37,31}
        });
        // Frozen columns form staggered banks rather than the catacomb grid.
        pillars(map, w, new int[][]{{6,6},{13,10},{33,6},{40,10},{6,35},{13,39},{33,35},{40,39}});
    }

    private static void generateAsh(byte[] map, int w, int h) {
        rooms(map, w, new int[][]{
                {3,4,15,16}, {32,4,44,16}, {17,17,30,30}, {3,32,15,44}, {32,32,44,44}
        });
        links(map, w, new int[][]{
                {8,16,8,23}, {8,23,17,23}, {39,16,39,23}, {30,23,39,23},
                {8,30,8,32}, {8,30,17,30}, {39,30,39,32}, {30,30,39,30}
        });
        // Broken basalt ridges create offset cover islands in each outer chamber.
        pillars(map, w, new int[][]{{6,7},{12,12},{35,7},{41,12},{6,35},{12,41},{35,35},{41,41}});
    }

    private static void rooms(byte[] map, int w, int[][] rooms) {
        for (int[] r : rooms) carveRoom(map, w, r[0], r[1], r[2], r[3]);
    }

    private static void links(byte[] map, int w, int[][] links) {
        for (int[] p : links) carveCorridor(map, w, p[0], p[1], p[2], p[3]);
    }

    private static void carveRoom(byte[] map, int w, int left, int top, int right, int bottom) {
        for (int y = top; y <= bottom; y++)
            for (int x = left; x <= right; x++) map[y * w + x] = FLOOR;
    }

    private static void carveCorridor(byte[] map, int w, int x1, int y1, int x2, int y2) {
        int dx = Integer.compare(x2, x1), dy = Integer.compare(y2, y1);
        int x = x1, y = y1;
        while (true) {
            for (int oy = 0; oy < 2; oy++) for (int ox = 0; ox < 2; ox++)
                if (x + ox > 0 && x + ox < w - 1 && y + oy > 0 && y + oy < 47)
                    map[(y + oy) * w + x + ox] = FLOOR;
            if (x == x2 && y == y2) break;
            if (x != x2) x += dx;
            else if (y != y2) y += dy;
        }
    }

    private static void pillars(byte[] map, int w, int[][] points) {
        for (int[] p : points) {
            int x = p[0], y = p[1];
            map[y * w + x] = WALL;
            map[y * w + x + 1] = WALL;
            map[(y + 1) * w + x] = WALL;
            map[(y + 1) * w + x + 1] = WALL;
        }
    }
}
