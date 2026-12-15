package com.ashencrusade.desktop;

import java.util.Arrays;

/**
 * Persistent character progression shared by the Windows frontend.
 * Mirrors Android's three hero archetypes, nine specializations, talent
 * branches, socket gems and companion roster without platform dependencies.
 */
public final class DesktopCharacterSystems {
    public static final int HERO_WARRIOR = 0, HERO_MAGE = 1, HERO_RANGER = 2;
    public static final int HERO_COUNT = 3, SPEC_COUNT = 3, TALENT_COUNT = 12;
    public static final int MOD_DAMAGE = 0, MOD_ARMOR = 1, MOD_HEALTH = 2, MOD_MOVE = 3,
            MOD_ATTACK_SPEED = 4, MOD_COOLDOWN = 5, MOD_CRIT = 6, MOD_LIFESTEAL = 7,
            MOD_SKILL = 8, MOD_RESOURCE = 9, MOD_GOLD = 10, MOD_XP = 11,
            MOD_COMPANION = 12, MOD_COUNT = 13;
    public static final int INVENTORY_SIZE = 24, EQUIPMENT_SLOTS = 6, GEM_TYPES = 4, GEM_TIER_COUNT = 3;

    public static final String[] HERO_NAMES = {"Воин", "Маг", "Ловчий"};
    public static final String[][] SPECIALIZATIONS = {
            {"Берсерк", "Страж", "Полководец"},
            {"Маг углей", "Ткач бури", "Хранитель тумана"},
            {"Меткий стрелок", "Застрельщик", "Повелитель зверей"}
    };
    private static final float[][][] SPECIALIZATION_MODIFIERS = new float[HERO_COUNT][SPEC_COUNT][MOD_COUNT];
    static {
        setSpec(0, 0, MOD_DAMAGE, 18, MOD_ATTACK_SPEED, 15, MOD_CRIT, 5, MOD_RESOURCE, 30);
        setSpec(0, 1, MOD_ARMOR, 50, MOD_HEALTH, 25, MOD_LIFESTEAL, 2, MOD_SKILL, 10);
        setSpec(0, 2, MOD_COOLDOWN, 30, MOD_MOVE, 8, MOD_SKILL, 25, MOD_DAMAGE, 8);
        setSpec(1, 0, MOD_DAMAGE, 20, MOD_SKILL, 25, MOD_CRIT, 5);
        setSpec(1, 1, MOD_ATTACK_SPEED, 20, MOD_COOLDOWN, 15, MOD_RESOURCE, 40, MOD_MOVE, 5);
        setSpec(1, 2, MOD_HEALTH, 30, MOD_LIFESTEAL, 3, MOD_ARMOR, 30, MOD_RESOURCE, 20);
        setSpec(2, 0, MOD_CRIT, 12, MOD_DAMAGE, 15, MOD_SKILL, 10);
        setSpec(2, 1, MOD_ATTACK_SPEED, 25, MOD_MOVE, 12, MOD_COOLDOWN, 10);
        setSpec(2, 2, MOD_COMPANION, 60, MOD_DAMAGE, 8, MOD_HEALTH, 10, MOD_XP, 10);
    }

    private static void setSpec(int hero, int spec, float... pairs) {
        for (int i = 0; i + 1 < pairs.length; i += 2)
            SPECIALIZATION_MODIFIERS[hero][spec][(int) pairs[i]] = pairs[i + 1];
    }

    public static final String[] TALENT_BRANCHES = {"Атака", "Защита", "Поддержка"};
    public static final String[] TALENT_NAMES = {
            "Жестокость", "Меткость", "Проворство", "Казнь",
            "Стойкость", "Броня", "Вампиризм", "Решимость",
            "Лёгкий шаг", "Алчность", "Мудрость", "Спутники"
    };
    public static final int[] TALENT_MODIFIERS = {0, 6, 4, 8, 2, 1, 7, 5, 3, 10, 11, 12};
    public static final float[] TALENT_VALUES = {4, 2, 4, 6, 5, 6, .8f, 3, 3, 6, 6, 8};
    public static final String[] GEM_NAMES = {"Рубин", "Изумруд", "Сапфир", "Топаз"};
    public static final String[] GEM_TIERS = {"Крошечный", "Тусклый", "Совершенный"};
    public static final int[] GEM_COSTS = {100, 400, 1500};
    public static final String[] COMPANIONS = {"Бастион", "Следопыт", "Целитель"};
    public static final String[] TOWN_NPCS = {"Орск — кузнец", "Вейла — ювелир",
            "Капитан Дросс — наёмники", "Мудрец Элоуэн — таланты"};

    private int heroClass;
    private int specialization;
    private int talentPoints;
    private int companion = -1;
    private final int[] talentRanks = new int[TALENT_COUNT];
    private final int[] inventory = new int[INVENTORY_SIZE];
    private final int[] equipment = new int[EQUIPMENT_SLOTS];
    private final int[] gemCounts = new int[GEM_TYPES * GEM_TIER_COUNT];

    public void reset() {
        heroClass = HERO_WARRIOR;
        specialization = 0;
        talentPoints = 0;
        companion = -1;
        Arrays.fill(talentRanks, 0);
        Arrays.fill(inventory, -1);
        Arrays.fill(equipment, -1);
        Arrays.fill(gemCounts, 0);
    }

    public int heroClass() { return heroClass; }
    public int specialization() { return specialization; }
    public int talentPoints() { return talentPoints; }
    public int talentRank(int id) { check(id, TALENT_COUNT); return talentRanks[id]; }
    public int inventoryItem(int slot) { check(slot, INVENTORY_SIZE); return inventory[slot]; }
    public int equippedItem(int slot) { check(slot, EQUIPMENT_SLOTS); return equipment[slot]; }
    public int companion() { return companion; }

    /** Effective Android-parity modifiers from the chosen specialization and purchased talents. */
    public float[] modifiers() {
        float[] result = specializationModifiers(heroClass, specialization);
        for (int i = 0; i < TALENT_COUNT; i++) {
            result[TALENT_MODIFIERS[i]] += TALENT_VALUES[i] * talentRanks[i];
        }
        return result;
    }

    public static float[] specializationModifiers(int hero, int spec) {
        check(hero, HERO_COUNT);
        check(spec, SPEC_COUNT);
        return Arrays.copyOf(SPECIALIZATION_MODIFIERS[hero][spec], MOD_COUNT);
    }

    public boolean chooseHero(int hero) {
        if (hero < 0 || hero >= HERO_COUNT) return false;
        heroClass = hero;
        specialization = 0;
        return true;
    }

    public boolean chooseSpecialization(int spec) {
        if (spec < 0 || spec >= SPEC_COUNT) return false;
        specialization = spec;
        return true;
    }

    public void grantTalentPoints(int amount) {
        talentPoints = Math.max(0, Math.min(999, talentPoints + Math.max(0, amount)));
    }

    public int spentTalentPoints() { int spent = 0; for (int rank : talentRanks) spent += rank; return spent; }

    /** Refunds purchased ranks for the Android-equivalent cost of 50 gold per level. */
    public int resetTalents(int level, int availableGold) {
        int spent = spentTalentPoints();
        if (spent == 0) return 0;
        int cost = 50 * Math.max(1, level);
        if (availableGold < cost) return -1;
        Arrays.fill(talentRanks, 0);
        talentPoints = Math.min(999, talentPoints + spent);
        return cost;
    }

    public boolean upgradeTalent(int id, int level) {
        check(id, TALENT_COUNT);
        int spent = 0;
        for (int rank : talentRanks) spent += rank;
        int required = (id % 4) * 2;
        if (talentRanks[id] >= 3 || talentPoints <= 0 || Math.max(0, level - 1 - spent) <= 0 || spent < required) return false;
        talentRanks[id]++;
        talentPoints--;
        return true;
    }

    /** Adds an item id to the first free inventory slot. */
    public int addItem(int itemId) {
        if (itemId < 0) return -1;
        for (int i = 0; i < inventory.length; i++) {
            if (inventory[i] < 0) { inventory[i] = itemId; return i; }
        }
        return -1;
    }

    public boolean equip(int inventorySlot, int equipmentSlot) {
        check(inventorySlot, INVENTORY_SIZE);
        check(equipmentSlot, EQUIPMENT_SLOTS);
        if (inventory[inventorySlot] < 0) return false;
        int previous = equipment[equipmentSlot];
        equipment[equipmentSlot] = inventory[inventorySlot];
        inventory[inventorySlot] = previous;
        return true;
    }

    public boolean socketGem(int equipmentSlot, int gemType, int tier) {
        check(equipmentSlot, EQUIPMENT_SLOTS);
        check(gemType, GEM_TYPES);
        check(tier, GEM_TIER_COUNT);
        if (equipment[equipmentSlot] < 0) return false;
        int index = gemType * GEM_TIER_COUNT + tier;
        if (gemCounts[index] <= 0) return false;
        gemCounts[index]--;
        return true;
    }

    public void grantGem(int type, int tier, int amount) {
        check(type, GEM_TYPES); check(tier, GEM_TIER_COUNT);
        int index = type * GEM_TIER_COUNT + tier;
        gemCounts[index] = Math.min(999, gemCounts[index] + Math.max(0, amount));
    }

    public int gemCount(int type, int tier) {
        check(type, GEM_TYPES); check(tier, GEM_TIER_COUNT);
        return gemCounts[type * GEM_TIER_COUNT + tier];
    }

    public boolean hireCompanion(int id, int goldCost, int availableGold) {
        if (id < 0 || id >= COMPANIONS.length || goldCost < 0 || availableGold < goldCost) return false;
        companion = id;
        return true;
    }

    public void save(DesktopSaveStore store) {
        store.putInt("desktop-character-hero", heroClass);
        store.putInt("desktop-character-spec", specialization);
        store.putInt("desktop-character-talent-points", talentPoints);
        store.putInt("desktop-character-companion", companion);
        for (int i = 0; i < TALENT_COUNT; i++) store.putInt("desktop-character-talent-" + i, talentRanks[i]);
        for (int i = 0; i < INVENTORY_SIZE; i++) store.putInt("desktop-character-inventory-" + i, inventory[i]);
        for (int i = 0; i < EQUIPMENT_SLOTS; i++) store.putInt("desktop-character-equipment-" + i, equipment[i]);
        for (int i = 0; i < gemCounts.length; i++) store.putInt("desktop-character-gems-" + i, gemCounts[i]);
    }

    public void load(DesktopSaveStore store) {
        reset();
        heroClass = clamp(store.getInt("desktop-character-hero", HERO_WARRIOR), 0, HERO_COUNT - 1);
        specialization = clamp(store.getInt("desktop-character-spec", 0), 0, SPEC_COUNT - 1);
        talentPoints = clamp(store.getInt("desktop-character-talent-points", 0), 0, 999);
        companion = clamp(store.getInt("desktop-character-companion", -1), -1, COMPANIONS.length - 1);
        for (int i = 0; i < TALENT_COUNT; i++) talentRanks[i] = clamp(store.getInt("desktop-character-talent-" + i, 0), 0, 3);
        for (int i = 0; i < INVENTORY_SIZE; i++) inventory[i] = Math.max(-1, store.getInt("desktop-character-inventory-" + i, -1));
        for (int i = 0; i < EQUIPMENT_SLOTS; i++) equipment[i] = Math.max(-1, store.getInt("desktop-character-equipment-" + i, -1));
        for (int i = 0; i < gemCounts.length; i++) gemCounts[i] = clamp(store.getInt("desktop-character-gems-" + i, 0), 0, 999);
    }

    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
    private static void check(int value, int size) {
        if (value < 0 || value >= size) throw new IndexOutOfBoundsException("index " + value);
    }
}
