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

    public static float approach(float value, float target, float maxDelta) {
        if (maxDelta < 0f) throw new IllegalArgumentException("maxDelta must be non-negative");
        if (value < target) return Math.min(value + maxDelta, target);
        return Math.max(value - maxDelta, target);
    }
}
