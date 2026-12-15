package com.ashencrusade.desktop;

import com.ashencrusade.core.GameMath;

/** Platform-neutral layout and interaction rules for the Emberfall hub. */
public final class DesktopTownSystem {
    public static final int NPC_COUNT = 4;
    public static final int SMITH = 0, JEWELER = 1, MERCENARY_CAPTAIN = 2, SAGE = 3;
    public static final String[] NPC_NAMES = {
            "Орск — кузнец", "Вейла — ювелир",
            "Капитан Дросс — наёмники", "Мудрец Элоуэн — история"
    };
    public static final String[] SHORT_NAMES = {"ОРСК", "ВЕЙЛА", "ДРОСС", "ЭЛОУЭН"};

    private static final float[][] NPC_TILES = {
            {10.5f, 12.0f}, {37.5f, 12.0f}, {10.5f, 35.5f}, {37.5f, 35.5f}
    };
    private static final int[][] BUILDINGS = {
            {8, 7, 5, 4}, {35, 7, 5, 4}, {8, 31, 5, 4}, {35, 31, 5, 4}
    };

    private DesktopTownSystem() { }

    public static void generate(byte[] map, int width, int height) {
        if (map == null || width < 40 || height < 40 || map.length < width * height) {
            throw new IllegalArgumentException("Town map must be at least 40x40");
        }
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                map[y * width + x] = (byte) (x == 0 || y == 0 || x == width - 1 || y == height - 1 ? 0 : 1);
            }
        }
        for (int y = 6; y < height - 6; y++) {
            for (int x = 4; x < width - 4; x++) {
                if (map[y * width + x] != 0) map[y * width + x] = 1;
            }
        }
        for (int[] building : BUILDINGS) {
            int bx = Math.round(building[0] * width / 48f);
            int by = Math.round(building[1] * height / 48f);
            int bw = Math.max(3, Math.round(building[2] * width / 48f));
            int bh = Math.max(3, Math.round(building[3] * height / 48f));
            for (int y = by; y < Math.min(height - 1, by + bh); y++)
                for (int x = bx; x < Math.min(width - 1, bx + bw); x++)
                    map[y * width + x] = 3;
        }
        // Keep the central square open for the portal and safe passage.
        int cx = width / 2, cy = height / 2;
        for (int y = cy - 2; y <= cy + 2; y++)
            for (int x = cx - 2; x <= cx + 2; x++) map[y * width + x] = 1;
    }

    public static int nearbyNpc(float x, float y, float tileSize) {
        for (int i = 0; i < NPC_COUNT; i++) {
            if (GameMath.distanceSquared(x, y, npcX(i, 48, tileSize), npcY(i, 48, tileSize)) < 78f * 78f) return i;
        }
        return -1;
    }

    public static boolean nearPortal(float x, float y, float tileSize) {
        return GameMath.distanceSquared(x, y, portalX(48, tileSize), portalY(48, tileSize)) < 64f * 64f;
    }

    public static float npcX(int id, int mapWidth, float tileSize) {
        checkNpc(id); return NPC_TILES[id][0] * mapWidth / 48f * tileSize;
    }
    public static float npcY(int id, int mapHeight, float tileSize) {
        checkNpc(id); return NPC_TILES[id][1] * mapHeight / 48f * tileSize;
    }
    public static float portalX(int mapWidth, float tileSize) { return mapWidth * tileSize * 0.5f; }
    public static float portalY(int mapHeight, float tileSize) { return mapHeight * tileSize * 0.5f; }
    public static float spawnX(int mapWidth, float tileSize) { return portalX(mapWidth, tileSize); }
    public static float spawnY(int mapHeight, float tileSize) { return portalY(mapHeight, tileSize) + tileSize * 4f; }

    private static void checkNpc(int id) {
        if (id < 0 || id >= NPC_COUNT) throw new IndexOutOfBoundsException("NPC " + id);
    }
}
