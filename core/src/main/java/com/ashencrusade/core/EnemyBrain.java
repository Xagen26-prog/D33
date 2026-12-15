package com.ashencrusade.core;

/** Platform-neutral enemy steering decisions. Collision and effects remain host responsibilities. */
public final class EnemyBrain {
    public static final int MELEE = 0;
    public static final int ARCHER = 1;
    public static final int BOSS = 3;

    public static final class Decision {
        public final boolean wake, rangedAttack, meleeAttack;
        public final float moveX, moveY, nextAttackCooldown;

        private Decision(boolean wake, float moveX, float moveY,
                         boolean rangedAttack, boolean meleeAttack, float cooldown) {
            this.wake = wake;
            this.moveX = moveX;
            this.moveY = moveY;
            this.rangedAttack = rangedAttack;
            this.meleeAttack = meleeAttack;
            this.nextAttackCooldown = cooldown;
        }
    }

    private EnemyBrain() { }

    /**
     * Chooses pursuit, kiting, strafing and attack intent. lineOfSight is supplied
     * by the platform's world/collision implementation.
     */
    public static Decision decide(int type, boolean aggro, float distance, float enemyRadius,
                                  float playerRadius, float attackCooldown, float wakeDistance,
                                  boolean lineOfSight) {
        if (distance < 0f || enemyRadius < 0f || playerRadius < 0f) {
            throw new IllegalArgumentException("Distances and radii must be non-negative");
        }
        boolean wake = !aggro && distance < wakeDistance && lineOfSight;
        boolean active = aggro || wake;
        if (!active) return new Decision(false, 0f, 0f, false, false, attackCooldown);

        float nx = distance > 0.001f ? 1f : 0f;
        // Caller applies the normalized direction to these local steering coefficients.
        float moveX = 0f, moveY = 0f;
        boolean ranged = false, melee = false;
        float cooldown = attackCooldown;
        if (type == ARCHER) {
            if (distance < 250f) { moveX = -1f; }
            else if (distance > 360f) { moveX = 1f; }
            else { moveY = 0.6f; }
            if (attackCooldown <= 0f && distance < 520f && lineOfSight) {
                ranged = true;
                cooldown = 2f;
            }
        } else if (distance > enemyRadius + playerRadius + 4f) {
            moveX = 1f;
        } else if (attackCooldown <= 0f) {
            melee = true;
            cooldown = type == BOSS ? 0.9f : 1.1f;
        }
        return new Decision(wake, moveX, moveY, ranged, melee, cooldown);
    }
}
