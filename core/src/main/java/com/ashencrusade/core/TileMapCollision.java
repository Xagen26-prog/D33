package com.ashencrusade.core;

/**
 * Platform-independent tile collision and sampled line-of-sight queries.
 * Tile values 0 and 3 are solid, matching the game's current map format.
 */
public final class TileMapCollision {
    private TileMapCollision() { }

    public static boolean isSolidAt(byte[] tiles, int width, int height,
                                    float tileSize, float x, float y) {
        validate(tiles, width, height, tileSize);
        return isSolidAtValidated(tiles, width, height, tileSize, x, y);
    }

    /**
     * Samples the segment at the same spacing-based cadence used by gameplay.
     * Endpoints are intentionally excluded; callers retain their existing
     * endpoint/collision checks.
     */
    public static boolean hasLineOfSight(byte[] tiles, int width, int height,
                                          float tileSize, float x1, float y1,
                                          float x2, float y2, float sampleSpacing) {
        validate(tiles, width, height, tileSize);
        if (sampleSpacing <= 0f) throw new IllegalArgumentException("sampleSpacing must be positive");
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);
        int samples = (int) (length / sampleSpacing);
        for (int i = 1; i < samples; i++) {
            float t = i / (float) samples;
            if (isSolidAtValidated(tiles, width, height, tileSize, x1 + dx * t, y1 + dy * t)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSolidAtValidated(byte[] tiles, int width, int height,
                                               float tileSize, float x, float y) {
        int tileX = (int) Math.floor(x / tileSize);
        int tileY = (int) Math.floor(y / tileSize);
        if (tileX < 0 || tileY < 0 || tileX >= width || tileY >= height) return true;
        byte tile = tiles[tileY * width + tileX];
        return tile == 0 || tile == 3;
    }

    private static void validate(byte[] tiles, int width, int height, float tileSize) {
        if (tiles == null) throw new IllegalArgumentException("tiles must not be null");
        if (width <= 0 || height <= 0) throw new IllegalArgumentException("map dimensions must be positive");
        if (tiles.length < (long) width * height) throw new IllegalArgumentException("tile array is too small");
        if (tileSize <= 0f) throw new IllegalArgumentException("tileSize must be positive");
    }
}
