package com.ashencrusade.core;

import java.util.SplittableRandom;

/**
 * Deterministic procedural character design data shared by Android and Windows.
 *
 * The forge generates a complete visual recipe, not a pre-rendered bitmap:
 * proportions, face, hair, armor silhouette, materials, palette and ornaments.
 * Platform renderers consume this immutable recipe to draw at their native
 * resolution while gameplay stats remain independent from cosmetic variation.
 */
public final class CharacterForge {
    public static final int WARRIOR = 0;
    public static final int MAGE = 1;
    public static final int RANGER = 2;
    public static final int ARCHETYPES = 3;

    public static final int COMMON = 0;
    public static final int RARE = 1;
    public static final int EPIC = 2;
    public static final int LEGENDARY = 3;

    public static final int HAIR_NONE = 0;
    public static final int HAIR_SHORT = 1;
    public static final int HAIR_LONG = 2;
    public static final int HAIR_MOHAWK = 3;
    public static final int HAIR_HOOD = 4;
    public static final int HAIR_HELMET = 5;

    public static final int ARMOR_LIGHT = 0;
    public static final int ARMOR_MEDIUM = 1;
    public static final int ARMOR_HEAVY = 2;
    public static final int ARMOR_ROBE = 3;
    public static final int ARMOR_LEATHER = 4;

    private CharacterForge() { }

    /** Builds a reproducible appearance. The same seed and inputs always match. */
    public static Appearance generate(long seed, int archetype, int rarity) {
        int hero = clamp(archetype, 0, ARCHETYPES - 1);
        int tier = clamp(rarity, COMMON, LEGENDARY);
        SplittableRandom random = new SplittableRandom(mix(seed ^ (hero * 0x9E3779B97F4A7C15L)
                ^ (tier * 0xD1B54A32D192ED03L)));

        float height = range(random, .91f, 1.10f);
        float shoulder = range(random, .88f, 1.14f);
        float head = range(random, .92f, 1.08f);
        float torso = range(random, .91f, 1.12f);
        float leg = range(random, .90f, 1.12f);
        float skin = range(random, .82f, 1.16f);
        int face = random.nextInt(8);
        int hairStyle = random.nextInt(HAIR_SHORT, HAIR_HELMET + 1);
        int hairColor = pick(random, new int[] {0x241A18, 0x493027, 0x8A5936, 0xC6A46A, 0xB9B7B0, 0x6B2630});
        int eyeColor = pick(random, new int[] {0x4A8A6A, 0x6B9BC4, 0xA67A42, 0x7C5AA6, 0xB8B8A0});
        int armor = hero == WARRIOR ? pick(random, new int[] {ARMOR_HEAVY, ARMOR_MEDIUM})
                : hero == MAGE ? pick(random, new int[] {ARMOR_ROBE, ARMOR_MEDIUM})
                : pick(random, new int[] {ARMOR_LEATHER, ARMOR_LIGHT});
        int palette = random.nextInt(8);
        int primary = palettePrimary(palette);
        int secondary = paletteSecondary(palette);
        int metal = pick(random, new int[] {0x8996A7, 0xB7A16B, 0x6F8292, 0xC7C4B8});
        int accent = pick(random, new int[] {0xA83B35, 0x397A9B, 0x668A43, 0x8B5AA6, 0xC28B36});
        int ornament = tier == COMMON ? random.nextInt(3)
                : tier == RARE ? 2 + random.nextInt(3)
                : tier == EPIC ? 4 + random.nextInt(3) : 7 + random.nextInt(4);
        int shoulderPads = hero == WARRIOR ? 1 + random.nextInt(2) : random.nextInt(2);
        int cape = random.nextInt(4);
        int weaponStyle = hero == WARRIOR ? random.nextInt(3)
                : hero == MAGE ? 3 + random.nextInt(3) : 6 + random.nextInt(3);
        int emblem = tier == LEGENDARY ? random.nextInt(8) : random.nextInt(4);
        int glow = tier >= EPIC ? (tier == LEGENDARY ? 2 : 1) : 0;
        int variation = random.nextInt(1_000_000);

        // Silhouette bias keeps each class readable even with random equipment.
        if (hero == WARRIOR) shoulder = Math.max(1.02f, shoulder);
        if (hero == MAGE) torso = Math.max(1.0f, torso);
        if (hero == RANGER) leg = Math.max(1.0f, leg);
        if (hero == MAGE && random.nextBoolean()) hairStyle = HAIR_HOOD;
        if (hero == WARRIOR && tier == LEGENDARY) hairStyle = HAIR_HELMET;

        return new Appearance(seed, hero, tier, height, shoulder, head, torso, leg, skin,
                face, hairStyle, hairColor, eyeColor, armor, primary, secondary, metal,
                accent, ornament, shoulderPads, cape, weaponStyle, emblem, glow, variation);
    }

    /** Mixes equipped item identity and quality into the cosmetic seed. */
    public static long equipmentSeed(long seed, int[] visualKeys, int[] rarities) {
        long value = seed;
        if (visualKeys == null) return value;
        for (int slot = 0; slot < visualKeys.length; slot++) {
            int key = visualKeys[slot];
            int rarity = rarities != null && slot < rarities.length ? rarities[slot] : 0;
            if (key == 0) continue;
            value = mix(value ^ (key * 0x9E3779B97F4A7C15L)
                    ^ ((long) slot * 0xD1B54A32D192ED03L)
                    ^ ((long) clamp(rarity, COMMON, LEGENDARY) << (slot % 8)));
        }
        return value;
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static float range(SplittableRandom r, float min, float max) {
        return min + r.nextFloat() * (max - min);
    }

    private static int pick(SplittableRandom r, int[] values) {
        return values[r.nextInt(values.length)];
    }

    private static int palettePrimary(int index) {
        int[] values = {0x762F32, 0x344D79, 0x48653C, 0x665080,
                0x80552F, 0x3D6667, 0x777777, 0x563C34};
        return values[index];
    }

    private static int paletteSecondary(int index) {
        int[] values = {0xC1A16A, 0x8DA8C8, 0xA9B77A, 0xB39BCB,
                0xD1B28A, 0x91B8AE, 0xC4C4C4, 0xB18B78};
        return values[index];
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Immutable output of the character generator. Colors are packed RGB values. */
    public static final class Appearance {
        public final long seed;
        public final int archetype, rarity;
        public final float height, shoulderWidth, headScale, torsoScale, legScale, skinTone;
        public final int faceShape, hairStyle, hairColor, eyeColor, armorStyle;
        public final int primaryColor, secondaryColor, metalColor, accentColor;
        public final int ornamentLevel, shoulderPads, capeStyle, weaponStyle, emblem, glowLevel;
        public final int variationId;

        private Appearance(long seed, int archetype, int rarity,
                float height, float shoulderWidth, float headScale, float torsoScale,
                float legScale, float skinTone, int faceShape, int hairStyle,
                int hairColor, int eyeColor, int armorStyle, int primaryColor,
                int secondaryColor, int metalColor, int accentColor, int ornamentLevel,
                int shoulderPads, int capeStyle, int weaponStyle, int emblem,
                int glowLevel, int variationId) {
            this.seed = seed;
            this.archetype = archetype;
            this.rarity = rarity;
            this.height = height;
            this.shoulderWidth = shoulderWidth;
            this.headScale = headScale;
            this.torsoScale = torsoScale;
            this.legScale = legScale;
            this.skinTone = skinTone;
            this.faceShape = faceShape;
            this.hairStyle = hairStyle;
            this.hairColor = hairColor;
            this.eyeColor = eyeColor;
            this.armorStyle = armorStyle;
            this.primaryColor = primaryColor;
            this.secondaryColor = secondaryColor;
            this.metalColor = metalColor;
            this.accentColor = accentColor;
            this.ornamentLevel = ornamentLevel;
            this.shoulderPads = shoulderPads;
            this.capeStyle = capeStyle;
            this.weaponStyle = weaponStyle;
            this.emblem = emblem;
            this.glowLevel = glowLevel;
            this.variationId = variationId;
        }

        /** Stable compact signature useful for saves, caching and regression tests. */
        public long signature() {
            long h = seed ^ ((long) archetype << 56) ^ ((long) rarity << 52);
            h = h * 31 + Float.floatToIntBits(height);
            h = h * 31 + Float.floatToIntBits(shoulderWidth);
            h = h * 31 + Float.floatToIntBits(headScale);
            h = h * 31 + faceShape * 17L + hairStyle * 31L + hairColor;
            h = h * 31 + eyeColor * 17L + armorStyle * 31L + primaryColor;
            h = h * 31 + secondaryColor * 17L + metalColor * 31L + accentColor;
            h = h * 31 + ornamentLevel * 17L + capeStyle * 31L + weaponStyle;
            return h * 31 + variationId;
        }
    }
}
