package com.ashencrusade.core;

/** Platform-neutral combat formulas shared by all game front ends. */
public final class GameCombat {
    private GameCombat() { }

    /** Applies a supplied random damage factor and critical multiplier. */
    public static float outgoingDamage(float baseDamage, float skillMultiplier,
                                       float randomFactor, float criticalMultiplier) {
        if (baseDamage < 0f || skillMultiplier < 0f || randomFactor < 0f
                || criticalMultiplier < 0f) {
            throw new IllegalArgumentException("Combat multipliers and damage must be non-negative");
        }
        return baseDamage * skillMultiplier * randomFactor * criticalMultiplier;
    }

    /** Preserves the game's armor curve while keeping it platform independent. */
    public static float damageAfterArmor(float incomingDamage, float armor) {
        if (incomingDamage < 0f || armor < 0f) {
            throw new IllegalArgumentException("Damage and armor must be non-negative");
        }
        return incomingDamage * 60f / (60f + armor);
    }
}
