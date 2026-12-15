package com.ashencrusade.core;

/** Platform-neutral projectile kinematics. Collision remains owned by the world host. */
public final class ProjectileMotion {
    private ProjectileMotion() { }

    public static float nextPosition(float position, float velocity, float deltaSeconds) {
        if (deltaSeconds < 0f) throw new IllegalArgumentException("deltaSeconds must be non-negative");
        return position + velocity * deltaSeconds;
    }

    public static float remainingLife(float life, float deltaSeconds) {
        if (deltaSeconds < 0f) throw new IllegalArgumentException("deltaSeconds must be non-negative");
        return life - deltaSeconds;
    }

    public static boolean expired(float remainingLife) { return remainingLife <= 0f; }

    public static boolean overlaps(float ax, float ay, float bx, float by, float radius) {
        if (radius < 0f) throw new IllegalArgumentException("radius must be non-negative");
        float dx = ax - bx, dy = ay - by;
        return dx * dx + dy * dy < radius * radius;
    }
}
