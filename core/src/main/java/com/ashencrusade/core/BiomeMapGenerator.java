package com.ashencrusade.core;

import java.util.Arrays;
import java.util.Random;

/**
 * Seeded, platform-independent procedural dungeon layouts shared by Android and desktop.
 * A floor seed is shared by generate() and rooms() so spawns always match the carved map.
 * Tile 0 is solid; tile 1 is walkable.
 */
public final class BiomeMapGenerator {
    private static final int SIZE = 48;
    private static final byte FLOOR = 1;
    private static final byte WALL = 0;
    private static final int ROOM_COUNT = 5;

    private BiomeMapGenerator() { }

    /** Backwards-compatible deterministic layout for callers that do not supply a floor seed. */
    public static void generate(byte[] map, int width, int height, int biome) {
        generate(map, width, height, biome, defaultSeed(biome));
    }

    /** Creates a fresh layout from the supplied seed. Reuse the same seed when requesting rooms(). */
    public static void generate(byte[] map, int width, int height, int biome, long seed) {
        validateMap(map, width, height);
        Layout layout = createLayout(biome, seed);
        for (int y = 0; y < height; y++) {
            int sourceY = Math.min(SIZE - 1, y * SIZE / height);
            for (int x = 0; x < width; x++) {
                int sourceX = Math.min(SIZE - 1, x * SIZE / width);
                map[y * width + x] = layout.tiles[sourceY * SIZE + sourceX];
            }
        }
    }

    /** Returns the five generated chambers as {x, y, width, height}. */
    public static int[][] rooms(int width, int height, int biome) {
        return rooms(width, height, biome, defaultSeed(biome));
    }

    /** Returns chambers for exactly the same seeded layout passed to generate(). */
    public static int[][] rooms(int width, int height, int biome, long seed) {
        validateDimensions(width, height);
        int[][] source = createLayout(biome, seed).rooms;
        int[][] result = new int[source.length][4];
        for (int i = 0; i < source.length; i++) {
            int left = source[i][0] * width / SIZE;
            int top = source[i][1] * height / SIZE;
            int right = (source[i][0] + source[i][2]) * width / SIZE;
            int bottom = (source[i][1] + source[i][3]) * height / SIZE;
            result[i][0] = left;
            result[i][1] = top;
            result[i][2] = Math.max(1, right - left);
            result[i][3] = Math.max(1, bottom - top);
        }
        return result;
    }

    private static long defaultSeed(int biome) {
        return 0x415348454EL + (long) clampBiome(biome) * 0x9E3779B97F4A7C15L;
    }

    private static void validateMap(byte[] map, int width, int height) {
        validateDimensions(width, height);
        if (map == null || map.length < width * height)
            throw new IllegalArgumentException("Dungeon map buffer is too small");
    }

    private static void validateDimensions(int width, int height) {
        if (width < 32 || height < 32)
            throw new IllegalArgumentException("Dungeon map must be at least 32x32");
    }

    private static int clampBiome(int biome) { return Math.max(0, Math.min(3, biome)); }

    /** Maps every five-floor region to one shared biome across all platforms. */
    public static int biomeForFloor(int floor) {
        return Math.min(3, (Math.max(1, floor) - 1) / 5);
    }

    private static final class Layout {
        final byte[] tiles;
        final int[][] rooms;
        Layout(byte[] tiles, int[][] rooms) { this.tiles = tiles; this.rooms = rooms; }
    }

    private static Layout createLayout(int biome, long seed) {
        int b = clampBiome(biome);
        Random random = new Random(seed ^ (0x9E3779B97F4A7C15L * (b + 1)));
        byte[] tiles = new byte[SIZE * SIZE];
        Arrays.fill(tiles, WALL);
        int[][] rooms = new int[ROOM_COUNT][4];

        // Five broad regions keep the start, central junction and exit well separated,
        // while randomized offsets and room dimensions make every floor feel different.
        int[][] anchors = {{10,10},{38,10},{24,24},{10,38},{38,38}};
        for (int i = 0; i < ROOM_COUNT; i++) {
            int minHalf = (b == 2 ? 5 : 4);
            int halfW = minHalf + random.nextInt(3);
            int halfH = minHalf + random.nextInt(3);
            int jitterX = i == 2 ? random.nextInt(3) - 1 : random.nextInt(5) - 2;
            int jitterY = i == 2 ? random.nextInt(3) - 1 : random.nextInt(5) - 2;
            int cx = anchors[i][0] + jitterX;
            int cy = anchors[i][1] + jitterY;
            int left = Math.max(2, cx - halfW);
            int top = Math.max(2, cy - halfH);
            int right = Math.min(SIZE - 3, cx + halfW);
            int bottom = Math.min(SIZE - 3, cy + halfH);
            rooms[i][0] = left;
            rooms[i][1] = top;
            rooms[i][2] = right - left + 1;
            rooms[i][3] = bottom - top + 1;
            carveOrganicRoom(tiles, left, top, right, bottom, random, b);
        }

        // Always connect the five rooms in sequence. Randomized elbows change the
        // corridor shapes without risking isolated chambers.
        for (int i = 0; i < ROOM_COUNT - 1; i++) {
            int[] a = rooms[i], c = rooms[i + 1];
            int x1 = a[0] + a[2] / 2, y1 = a[1] + a[3] / 2;
            int x2 = c[0] + c[2] / 2, y2 = c[1] + c[3] / 2;
            boolean horizontalFirst = random.nextBoolean();
            carveBentCorridor(tiles, x1, y1, x2, y2, horizontalFirst);
        }

        // A central hub is kept open for the map marker, and optional loops add
        // alternate routes instead of forcing every dungeon into a single corridor.
        carveRoom(tiles, 20, 20, 27, 27);
        int loopCount = b == 1 ? 2 + random.nextInt(3)
                : b == 2 ? 1 + random.nextInt(2)
                : b == 3 ? 2 + random.nextInt(3)
                : 1 + random.nextInt(3);
        for (int i = 0; i < loopCount; i++) {
            int firstRoom = random.nextInt(ROOM_COUNT - 2);
            int secondRoom = firstRoom + 2 + random.nextInt(ROOM_COUNT - firstRoom - 2);
            int[] a = rooms[firstRoom], c = rooms[secondRoom];
            int x1 = a[0] + a[2] / 2, y1 = a[1] + a[3] / 2;
            int x2 = c[0] + c[2] / 2, y2 = c[1] + c[3] / 2;
            carveWindingCorridor(tiles, x1, y1, x2, y2, random);
        }

        // Optional side chambers create dead-end discoveries and alternate routes.
        // Each annex is carved first and connected directly to a parent chamber.
        carveSideChambers(tiles, rooms, random, b);

        // Small biome-flavoured stone pillars vary the silhouette but stay away
        // from room centres and corridor junctions.
        for (int i = 0; i < 10 + b * 2; i++) {
            int[] room = rooms[random.nextInt(ROOM_COUNT)];
            int roomW = Math.max(1, room[2] - 4), roomH = Math.max(1, room[3] - 4);
            int x = room[0] + 2 + random.nextInt(roomW);
            int y = room[1] + 2 + random.nextInt(roomH);
            if (!nearRoomCenter(rooms, x, y)) carvePillar(tiles, x, y);
        }
        return new Layout(tiles, rooms);
    }

    private static void carveSideChambers(byte[] map, int[][] rooms, Random random, int biome) {
        int annexCount = biome == 1 ? 2 + random.nextInt(3)
                : biome == 2 ? 1 + random.nextInt(2)
                : biome == 3 ? 2 + random.nextInt(2)
                : 1 + random.nextInt(3);
        for (int i = 0; i < annexCount; i++) {
            int[] parent = rooms[random.nextInt(rooms.length)];
            int parentX = parent[0] + parent[2] / 2;
            int parentY = parent[1] + parent[3] / 2;
            int annexMin = biome == 2 ? 3 : 2;
            int halfW = annexMin + random.nextInt(2);
            int halfH = annexMin + random.nextInt(2);
            int side = random.nextInt(4);
            int offsetX = parent[2] / 2 + halfW + 2 + random.nextInt(4);
            int offsetY = parent[3] / 2 + halfH + 2 + random.nextInt(4);
            int centerX = parentX;
            int centerY = parentY;
            if (side == 0) centerX -= offsetX;
            else if (side == 1) centerX += offsetX;
            else if (side == 2) centerY -= offsetY;
            else centerY += offsetY;

            centerX = Math.max(halfW + 2, Math.min(SIZE - halfW - 3, centerX));
            centerY = Math.max(halfH + 2, Math.min(SIZE - halfH - 3, centerY));
            int left = centerX - halfW;
            int right = centerX + halfW;
            int top = centerY - halfH;
            int bottom = centerY + halfH;
            carveOrganicRoom(map, left, top, right, bottom, random, biome);
            carveBentCorridor(map, parentX, parentY, centerX, centerY, random.nextBoolean());
        }
    }

    private static boolean nearRoomCenter(int[][] rooms, int x, int y) {
        for (int[] room : rooms) {
            int cx = room[0] + room[2] / 2, cy = room[1] + room[3] / 2;
            if (Math.abs(cx - x) <= 2 && Math.abs(cy - y) <= 2) return true;
        }
        return false;
    }

    /**
     * Carves a softly irregular chamber by clipping a few cells from randomized corners.
     * The middle remains open so room spawn points and connecting corridors stay valid.
     */
    private static void carveOrganicRoom(byte[] map, int left, int top, int right, int bottom,
                                         Random random, int biome) {
        // Each region has its own chamber silhouette: ice keeps cleaner edges,
        // while ash and overgrown ruins use deeper, more broken corner cuts.
        int minCut = 0;
        // Keep corner cuts within the proven 0..2-cell range so every
        // chamber retains enough width for its corridor and side connections.
        // Biomes still differ in how frequently they use the deepest cut.
        int cutRange = biome == 0 ? 2 : 3;
        int topLeft = minCut + random.nextInt(cutRange);
        int topRight = minCut + random.nextInt(cutRange);
        int bottomLeft = minCut + random.nextInt(cutRange);
        int bottomRight = minCut + random.nextInt(cutRange);
        for (int y = top; y <= bottom; y++) {
            for (int x = left; x <= right; x++) {
                int dxLeft = x - left, dxRight = right - x;
                int dyTop = y - top, dyBottom = bottom - y;
                boolean clipped =
                        (dxLeft + dyTop < topLeft)
                        || (dxRight + dyTop < topRight)
                        || (dxLeft + dyBottom < bottomLeft)
                        || (dxRight + dyBottom < bottomRight);
                if (!clipped) map[y * SIZE + x] = FLOOR;
            }
        }
    }

    private static void carveRoom(byte[] map, int left, int top, int right, int bottom) {
        for (int y = top; y <= bottom; y++)
            for (int x = left; x <= right; x++) map[y * SIZE + x] = FLOOR;
    }

    private static void carveBentCorridor(byte[] map, int x1, int y1, int x2, int y2,
                                          boolean horizontalFirst) {
        if (horizontalFirst) {
            carveCorridor(map, x1, y1, x2, y1);
            carveCorridor(map, x2, y1, x2, y2);
        } else {
            carveCorridor(map, x1, y1, x1, y2);
            carveCorridor(map, x1, y2, x2, y2);
        }
    }

    /** Adds a three-leg route between non-adjacent chambers for alternate paths. */
    private static void carveWindingCorridor(byte[] map, int x1, int y1, int x2, int y2,
                                             Random random) {
        boolean horizontalFirst = random.nextBoolean();
        if (horizontalFirst) {
            int bendX = Math.max(2, Math.min(SIZE - 4,
                    x1 + (x2 - x1) / 2 + random.nextInt(9) - 4));
            carveCorridor(map, x1, y1, bendX, y1);
            carveCorridor(map, bendX, y1, bendX, y2);
            carveCorridor(map, bendX, y2, x2, y2);
        } else {
            int bendY = Math.max(2, Math.min(SIZE - 4,
                    y1 + (y2 - y1) / 2 + random.nextInt(9) - 4));
            carveCorridor(map, x1, y1, x1, bendY);
            carveCorridor(map, x1, bendY, x2, bendY);
            carveCorridor(map, x2, bendY, x2, y2);
        }
    }

    private static void carveCorridor(byte[] map, int x1, int y1, int x2, int y2) {
        int dx = Integer.compare(x2, x1), dy = Integer.compare(y2, y1);
        int x = x1, y = y1;
        while (true) {
            for (int oy = 0; oy < 2; oy++) for (int ox = 0; ox < 2; ox++)
                if (x + ox > 0 && x + ox < SIZE - 1 && y + oy > 0 && y + oy < SIZE - 1)
                    map[(y + oy) * SIZE + x + ox] = FLOOR;
            if (x == x2 && y == y2) break;
            if (x != x2) x += dx;
            else if (y != y2) y += dy;
        }
    }

    private static void carvePillar(byte[] map, int x, int y) {
        if (x + 1 >= SIZE - 1 || y + 1 >= SIZE - 1) return;
        map[y * SIZE + x] = WALL;
        map[y * SIZE + x + 1] = WALL;
        map[(y + 1) * SIZE + x] = WALL;
        map[(y + 1) * SIZE + x + 1] = WALL;
    }
}
