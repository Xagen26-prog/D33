package com.ashencrusade.core;

/**
 * Platform-independent math primitives shared by Android and desktop builds.
 * Keep this class free of Android and AWT dependencies.
 */
public final class GameMath {
    private GameMath() { }

    public static int clampInt(int value, int min, int max) {
        if (min > max) throw new IllegalArgumentException("min must not exceed max");
        return value < min ? min : Math.min(value, max);
    }

    public static float clamp(float value, float min, float max) {
        if (min > max) throw new IllegalArgumentException("min must not exceed max");
        return value < min ? min : Math.min(value, max);
    }

    public static float distanceSquared(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return dx * dx + dy * dy;
    }

    /**
     * Normalizes a 2D input vector in-place when it exceeds maxLength.
     * Returns the resulting length, capped at maxLength. The output array is
     * supplied by the caller so a game loop can reuse it without allocations.
     */
    public static float normalizeVector(float x, float y, float maxLength, float[] out) {
        if (maxLength <= 0f) throw new IllegalArgumentException("maxLength must be positive");
        if (out == null || out.length < 2) throw new IllegalArgumentException("out must contain two elements");
        float lengthSquared = x * x + y * y;
        if (lengthSquared > maxLength * maxLength) {
            float scale = maxLength / (float) Math.sqrt(lengthSquared);
            out[0] = x * scale;
            out[1] = y * scale;
            return maxLength;
        }
        out[0] = x;
        out[1] = y;
        return (float) Math.sqrt(lengthSquared);
    }

    /**
     * Writes a unit direction into a caller-owned array and returns the original length.
     * A zero-length vector produces (0, 0), avoiding division by zero.
     */
    public static float normalizeDirection(float x, float y, float[] out) {
        if (out == null || out.length < 2) {
            throw new IllegalArgumentException("out must contain two elements");
        }
        float lengthSquared = x * x + y * y;
        if (lengthSquared <= 0f) {
            out[0] = 0f;
            out[1] = 0f;
            return 0f;
        }
        float length = (float) Math.sqrt(lengthSquared);
        out[0] = x / length;
        out[1] = y / length;
        return length;
    }

    public static float approach(float value, float target, float maxDelta) {
        if (maxDelta < 0f) throw new IllegalArgumentException("maxDelta must be non-negative");
        if (value < target) return Math.min(value + maxDelta, target);
        return Math.max(value - maxDelta, target);
    }
}
