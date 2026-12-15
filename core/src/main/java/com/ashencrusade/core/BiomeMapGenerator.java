package com.ashencrusade.core;

import java.util.Arrays;

/**
 * Deterministic, platform-independent dungeon layouts shared by Android and desktop.
 * Biome templates are authored on a 48x48 grid and scaled to the requested map size.
 * Tile 0 is solid; tile 1 is walkable.
 */
public final class BiomeMapGenerator {
    private static final int SIZE = 48;
    private static final byte FLOOR = 1;
    private static final byte WALL = 0;

    private static final int[][][] ROOM_LAYOUTS = {
        {{4,4,15,15}, {32,4,43,15}, {17,17,30,30}, {4,32,15,43}, {32,32,43,43}},
        {{3,5,16,16}, {31,3,44,16}, {16,17,31,30}, {3,31,16,44}, {31,31,44,44}},
        {{4,3,17,15}, {30,3,43,15}, {15,16,32,31}, {4,32,17,44}, {30,32,43,44}},
        {{3,4,15,16}, {32,4,44,16}, {17,17,30,30}, {3,32,15,44}, {32,32,44,44}}
    };
    private static final int[][][] LINKS = {
        {{9,15,9,23}, {9,23,17,23}, {38,15,38,23}, {30,23,38,23}, {9,30,9,32}, {9,30,17,30}, {38,30,38,32}, {30,30,38,30}},
        {{9,16,9,23}, {9,23,16,23}, {38,16,38,23}, {31,23,38,23}, {9,30,9,31}, {9,30,16,30}, {38,30,38,31}, {31,30,38,30}},
        {{10,15,10,23}, {10,23,15,23}, {37,15,37,23}, {32,23,37,23}, {10,31,10,32}, {10,31,15,31}, {37,31,37,32}, {32,31,37,31}},
        {{8,16,8,23}, {8,23,17,23}, {39,16,39,23}, {30,23,39,23}, {8,30,8,32}, {8,30,17,30}, {39,30,39,32}, {30,30,39,30}}
    };
    private static final int[][][] PILLARS = {
        {{8,8},{11,12},{36,8},{40,12},{8,36},{12,40},{36,36},{40,40}},
        {{5,8},{13,12},{34,7},{40,12},{6,35},{12,40},{35,35},{41,40}},
        {{6,6},{13,10},{33,6},{40,10},{6,35},{13,39},{33,35},{40,39}},
        {{6,7},{12,12},{35,7},{41,12},{6,35},{12,41},{35,35},{41,41}}
    };

    private BiomeMapGenerator() { }

    public static void generate(byte[] map, int width, int height, int biome) {
        if (map == null || width < 32 || height < 32 || map.length < width * height) {
            throw new IllegalArgumentException("Dungeon map must be at least 32x32");
        }
        byte[] template = new byte[SIZE * SIZE];
        Arrays.fill(template, WALL);
        int b = clampBiome(biome);
        for (int[] room : ROOM_LAYOUTS[b]) carveRoom(template, SIZE, room[0], room[1], room[2], room[3]);
        for (int[] link : LINKS[b]) carveCorridor(template, SIZE, link);
        for (int[] pillar : PILLARS[b]) carvePillar(template, SIZE, pillar[0], pillar[1]);
        carveRoom(template, SIZE, 20, 20, 27, 27);

        for (int y = 0; y < height; y++) {
            int sourceY = Math.min(SIZE - 1, y * SIZE / height);
            for (int x = 0; x < width; x++) {
                int sourceX = Math.min(SIZE - 1, x * SIZE / width);
                map[y * width + x] = template[sourceY * SIZE + sourceX];
            }
        }
    }

    /** Returns the five biome chambers as {x, y, width, height}, scaled to the map. */
    public static int[][] rooms(int width, int height, int biome) {
        if (width < 32 || height < 32) throw new IllegalArgumentException("Dungeon map must be at least 32x32");
        int[][] source = ROOM_LAYOUTS[clampBiome(biome)];
        int[][] result = new int[source.length][4];
        for (int i = 0; i < source.length; i++) {
            int left = source[i][0] * width / SIZE;
            int top = source[i][1] * height / SIZE;
            int right = (source[i][2] + 1) * width / SIZE;
            int bottom = (source[i][3] + 1) * height / SIZE;
            result[i][0] = left;
            result[i][1] = top;
            result[i][2] = Math.max(1, right - left);
            result[i][3] = Math.max(1, bottom - top);
        }
        return result;
    }

    private static int clampBiome(int biome) { return Math.max(0, Math.min(3, biome)); }

    private static void carveRoom(byte[] map, int width, int left, int top, int right, int bottom) {
        for (int y = top; y <= bottom; y++)
            for (int x = left; x <= right; x++) map[y * width + x] = FLOOR;
    }

    private static void carveCorridor(byte[] map, int width, int[] p) {
        int dx = Integer.compare(p[2], p[0]), dy = Integer.compare(p[3], p[1]);
        int x = p[0], y = p[1];
        while (true) {
            for (int oy = 0; oy < 2; oy++) for (int ox = 0; ox < 2; ox++)
                if (x + ox > 0 && x + ox < SIZE - 1 && y + oy > 0 && y + oy < SIZE - 1)
                    map[(y + oy) * width + x + ox] = FLOOR;
            if (x == p[2] && y == p[3]) break;
            if (x != p[2]) x += dx;
            else if (y != p[3]) y += dy;
        }
    }

    private static void carvePillar(byte[] map, int width, int x, int y) {
        map[y * width + x] = WALL;
        map[y * width + x + 1] = WALL;
        map[(y + 1) * width + x] = WALL;
        map[(y + 1) * width + x + 1] = WALL;
    }
}
