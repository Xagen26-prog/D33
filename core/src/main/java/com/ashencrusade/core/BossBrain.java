package com.ashencrusade.core;

/** Deterministic boss phase and attack tuning shared by game front ends. */
public final class BossBrain {
    private BossBrain() { }

    public static int phaseForHealth(float hp, float maxHp) {
        if (maxHp <= 0f) return 1;
        float ratio = hp / maxHp;
        return ratio < 0.33f ? 3 : (ratio < 0.66f ? 2 : 1);
    }
    public static float summonInterval(int phase) { return phase >= 3 ? 6.5f : 9f; }
    public static int summonCount(int phase) { return phase >= 3 ? 4 : 3; }
    public static float volleyInterval(int phase) { return phase >= 3 ? 3f : 4.5f; }
    public static int volleyCount(int phase) { return phase >= 3 ? 26 : (phase == 2 ? 20 : 14); }
    public static float volleySpeed(int phase) { return phase >= 3 ? 270f : 230f; }
    public static float volleyDamageScale(int phase) { return phase >= 3 ? 0.58f : 0.5f; }
    public static float phaseSpeedMultiplier(int phase) { return phase == 2 ? 1.12f : 1.18f; }
    public static float phaseDamageMultiplier(int phase) { return phase == 2 ? 1.12f : 1.2f; }
}
