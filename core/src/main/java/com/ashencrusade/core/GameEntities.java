package com.ashencrusade.core;

/**
 * Platform-neutral gameplay data models.
 *
 * These mutable state containers deliberately contain no Android, AWT, rendering,
 * input, persistence, or audio types so both platform front ends can share them.
 */
public final class GameEntities {
    private GameEntities() { }

    public static class Item {
        public int slot, rarity, nAff, plus, sockets, uniqueEffect = -1, setId = -1;
        public int[] gem = new int[2];
        public float val;
        public int[] affT = new int[3];
        public float[] affV = new float[3];
        public String name;
    }

    public static class Enemy {
        public int type;
        public float x, y, hp, maxHp, speed, dmg, r, atkCd, hitFlash, kx, ky, fx = 1, fy;
        public float t1, t2, xp;
        public int dashId = -1;
        public int eliteAffix, bossPhase = 1;
        public float bossWarn;
        public boolean dead, aggro, elite;
    }

    public static class Projectile {
        public float x, y, vx, vy, dmg, life;
    }

    public static class PlayerProjectile {
        public float x, y, vx, vy, mult, life;
        public int kind;
        public boolean comp;
    }

    public static class Loot {
        public int kind;
        public float x, y, amount, bob;
        public Item item;
    }

    public static class FloatingText {
        public String s;
        public float x, y, t, size;
        public int color;
    }

    public static class Particle {
        public float x, y, vx, vy, life, max, size;
        public int color;
    }
}
