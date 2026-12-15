package com.ashencrusade;

/** Static game data: specializations, talents, gems, companions, town NPCs. */
final class Defs {
    private Defs() {
    }

    // modifier slots
    static final int M_DMG = 0, M_ARM = 1, M_HP = 2, M_MOVE = 3, M_ASPD = 4, M_CDR = 5, M_CRIT = 6,
            M_LS = 7, M_SKILL = 8, M_RES = 9, M_GOLD = 10, M_XP = 11, M_COMP = 12, MODS = 13;

    static final String[] MOD_NAME = {"Damage", "Armor", "Health", "Move Speed", "Attack Speed",
            "Cooldown Reduction", "Crit Chance", "Life Steal", "Skill Damage", "Resource Gain",
            "Gold Find", "Experience", "Companion Damage"};

    static String num(float v) {
        if (v == (int) v) return String.valueOf((int) v);
        return String.valueOf(Math.round(v * 10f) / 10f);
    }

    static String modLine(int m, float v) {
        return (v >= 0 ? "+" : "") + num(v) + "% " + MOD_NAME[m];
    }

    // ---------- specializations: 3 per hero ----------
    static final String[][] SPEC_NAME = {
            {"Berserker", "Guardian", "Warlord"},
            {"Cinder Mage", "Stormweaver", "Mistwarden"},
            {"Deadeye", "Skirmisher", "Beastbond"}};

    static final float[][][] SPEC_MOD = new float[3][3][MODS];

    static {
        spec(0, 0, M_DMG, 18, M_ASPD, 15, M_CRIT, 5, M_RES, 30);
        spec(0, 1, M_ARM, 50, M_HP, 25, M_LS, 2, M_SKILL, 10);
        spec(0, 2, M_CDR, 30, M_MOVE, 8, M_SKILL, 25, M_DMG, 8);
        spec(1, 0, M_DMG, 20, M_SKILL, 25, M_CRIT, 5);
        spec(1, 1, M_ASPD, 20, M_CDR, 15, M_RES, 40, M_MOVE, 5);
        spec(1, 2, M_HP, 30, M_LS, 3, M_ARM, 30, M_RES, 20);
        spec(2, 0, M_CRIT, 12, M_DMG, 15, M_SKILL, 10);
        spec(2, 1, M_ASPD, 25, M_MOVE, 12, M_CDR, 10);
        spec(2, 2, M_COMP, 60, M_DMG, 8, M_HP, 10, M_XP, 10);
    }

    private static void spec(int c, int s, float... kv) {
        for (int i = 0; i + 1 < kv.length; i += 2) SPEC_MOD[c][s][(int) kv[i]] = kv[i + 1];
    }

    // ---------- talent tree: 3 branches x 4 tiers, id = branch * 4 + tier ----------
    static final String[] BRANCH = {"OFFENSE", "DEFENSE", "UTILITY"};
    static final String[] T_NAME = {
            "Brutality", "Precision", "Swiftness", "Execution",
            "Toughness", "Plating", "Vampirism", "Resolve",
            "Fleetfoot", "Greed", "Wisdom", "Companionship"};
    static final int[] T_MOD = {M_DMG, M_CRIT, M_ASPD, M_SKILL, M_HP, M_ARM, M_LS, M_CDR,
            M_MOVE, M_GOLD, M_XP, M_COMP};
    static final float[] T_VAL = {4, 2, 4, 6, 5, 6, 0.8f, 3, 3, 6, 6, 8};
    static final int T_MAX = 3;

    // ---------- gems ----------
    static final String[] GEM_NAME = {"Ruby", "Emerald", "Sapphire", "Topaz"};
    static final String[] GEM_TIER = {"Chipped", "Flawed", "Perfect"};
    static final int[] GEM_COL = {0xFFE03030, 0xFF30D060, 0xFF3070F0, 0xFFF0C030};
    static final float[][] GEM_VAL = {{3, 6, 10}, {2, 4, 7}, {20, 45, 90}, {8, 18, 35}};
    static final int[] GEM_COST = {100, 400, 1500};

    /** gem code: 0 = empty, otherwise type * 3 + tier + 1 */
    static String gemLine(int code) {
        int type = (code - 1) / 3, tier = (code - 1) % 3;
        float v = GEM_VAL[type][tier];
        switch (type) {
            case 0: return "+" + num(v) + "% Damage";
            case 1: return "+" + num(v) + "% Crit Chance";
            case 2: return "+" + num(v) + " Health";
            default: return "+" + num(v) + " Armor";
        }
    }

    static String gemName(int code) {
        int type = (code - 1) / 3, tier = (code - 1) % 3;
        return GEM_TIER[tier] + " " + GEM_NAME[type];
    }

    // ---------- companions ----------
    static final String[] COMP_NAME = {"Bulwark", "Scout", "Mender"};
    static final String[] COMP_ROLE = {"Shield Knight", "Archer", "Healer"};
    static final String[] COMP_DESC1 = {"Fights in melee", "Shoots from range", "Heals you over time"};
    static final String[] COMP_DESC2 = {"Heavy hits", "Fast arrows", "Weak magic bolts"};
    static final float[] COMP_DMG = {0.55f, 0.45f, 0.30f};
    static final int[] COMP_COL = {0xFF8FA6C8, 0xFF7FB05A, 0xFFE8E0F0};

    // ---------- town npcs ----------
    static final String[] NPC_NAME = {"Orsk", "Veyla", "Captain Dross", "Sage Elowen"};
    static final String[] NPC_ROLE = {"Blacksmith", "Jeweler", "Mercenaries", "Talents"};
}
