package com.ashencrusade.desktop;

/**
 * Platform-neutral progression state mirrored from the Android campaign:
 * sequential quests, eight achievements, and the four dungeon biomes.
 */
public final class DesktopProgression {
    public static final int QUEST_KILLS = 0;
    public static final int QUEST_DEPTH = 1;
    public static final int QUEST_BOSS = 2;
    public static final int QUEST_COUNT = 3;
    public static final int ACHIEVEMENT_COUNT = 8;

    private static final int[] ACHIEVEMENT_TARGETS = {100, 10, 5, 20, 20, 10, 4, 3};
    private static final String[] BIOMES = {
            "Забытые катакомбы", "Чёрный лес", "Ледяные склепы", "Пепельные пустоши"
    };

    private int questId;
    private int questProgress;
    private int questsCompleted;
    private final int[] achievementProgress = new int[ACHIEVEMENT_COUNT];
    private final boolean[] achievementClaimed = new boolean[ACHIEVEMENT_COUNT];

    public void reset() {
        questId = 0;
        questProgress = 0;
        questsCompleted = 0;
        for (int i = 0; i < ACHIEVEMENT_COUNT; i++) {
            achievementProgress[i] = 0;
            achievementClaimed[i] = false;
        }
    }

    public int biomeId(int floor) {
        if (floor <= 5) return 0;
        if (floor <= 10) return 1;
        if (floor <= 15) return 2;
        return 3;
    }

    public String biomeName(int floor) {
        return BIOMES[biomeId(floor)];
    }

    public String questName() {
        if (questId == QUEST_KILLS) return "Уничтожить 15 противников";
        if (questId == QUEST_DEPTH) return "Достичь 5-го этажа";
        if (questId == QUEST_BOSS) return "Победить босса";
        return "Все задания выполнены";
    }

    public int questTarget() {
        if (questId == QUEST_KILLS) return 15;
        if (questId == QUEST_DEPTH) return 5;
        if (questId == QUEST_BOSS) return 1;
        return 0;
    }

    public int questId() { return questId; }
    public int questProgress() { return questProgress; }
    public int questsCompleted() { return questsCompleted; }
    public int achievementProgress(int index) { return achievementProgress[index]; }
    public boolean achievementClaimed(int index) { return achievementClaimed[index]; }
    public int achievementTarget(int index) { return ACHIEVEMENT_TARGETS[index]; }

    /** Returns the gold reward earned by completing the current quest, or zero. */
    public int onKill(boolean boss, boolean elite, int level) {
        increaseAchievement(0, 1);
        if (elite) increaseAchievement(1, 1);
        if (boss) increaseAchievement(2, 1);
        if (questId == QUEST_KILLS) return advanceQuest(1, 100 + level * 20);
        if (questId == QUEST_BOSS && boss) return advanceQuest(1, 100 + level * 20);
        return 0;
    }

    /** Returns the gold reward earned by reaching this floor, or zero. */
    public int onFloorReached(int floor, int level) {
        setAchievementAtLeast(3, floor);
        if (questId == QUEST_DEPTH && floor >= 5) return advanceQuest(1, 100 + level * 20);
        return 0;
    }

    public void onLevelReached(int level) { setAchievementAtLeast(4, level); }
    public void onLegendaryFound() { increaseAchievement(5, 1); }
    public void onSetPieceEquipped(int pieces) { setAchievementAtLeast(6, pieces); }

    public void onQuestRewardClaimed() {
        setAchievementAtLeast(7, questsCompleted);
    }

    /** Claims an achievement once and returns its gold reward; zero means unavailable. */
    public int claimAchievement(int index) {
        checkAchievement(index);
        if (achievementClaimed[index] || achievementProgress[index] < ACHIEVEMENT_TARGETS[index]) return 0;
        achievementClaimed[index] = true;
        return 50 + index * 25;
    }

    private int advanceQuest(int amount, int reward) {
        questProgress += amount;
        if (questProgress < questTarget()) return 0;
        questId++;
        questProgress = 0;
        questsCompleted++;
        onQuestRewardClaimed();
        return reward;
    }

    private void setAchievementAtLeast(int index, int value) {\n        achievementProgress[index] = Math.max(achievementProgress[index],\n                Math.min(ACHIEVEMENT_TARGETS[index], Math.max(0, value)));\n    }\n\n    private void increaseAchievement(int index, int amount) {
        achievementProgress[index] = Math.min(ACHIEVEMENT_TARGETS[index],
                achievementProgress[index] + Math.max(0, amount));
    }

    public void save(DesktopSaveStore store) {
        store.putInt("desktop-progression-quest", questId);
        store.putInt("desktop-progression-quest-progress", questProgress);
        store.putInt("desktop-progression-quests-completed", questsCompleted);
        for (int i = 0; i < ACHIEVEMENT_COUNT; i++) {
            store.putInt("desktop-progression-ach-" + i, achievementProgress[i]);
            store.putBoolean("desktop-progression-ach-claimed-" + i, achievementClaimed[i]);
        }
    }

    public void load(DesktopSaveStore store) {
        questId = clamp(store.getInt("desktop-progression-quest", 0), 0, QUEST_COUNT);
        questProgress = Math.max(0, store.getInt("desktop-progression-quest-progress", 0));
        questsCompleted = Math.max(0, store.getInt("desktop-progression-quests-completed", 0));
        if (questId < QUEST_COUNT) questProgress = Math.min(questProgress, questTarget());
        else questProgress = 0;
        for (int i = 0; i < ACHIEVEMENT_COUNT; i++) {
            achievementProgress[i] = clamp(store.getInt("desktop-progression-ach-" + i, 0),
                    0, ACHIEVEMENT_TARGETS[i]);
            achievementClaimed[i] = store.getBoolean("desktop-progression-ach-claimed-" + i, false);
        }
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static void checkAchievement(int index) {
        if (index < 0 || index >= ACHIEVEMENT_COUNT) {
            throw new IndexOutOfBoundsException("achievement index: " + index);
        }
    }
}
