package com.ashencrusade.desktop;

import com.ashencrusade.core.BiomeMapGenerator;

/** Android-parity campaign quests and automatically rewarded achievements. */
public final class DesktopProgression {
    public static final int QUEST_KILLS = 0;
    public static final int QUEST_DEPTH = 1;
    public static final int QUEST_BOSS = 2;
    public static final int QUEST_COUNT = 3;
    public static final int ACHIEVEMENT_COUNT = 8;

    private static final int[] ACHIEVEMENT_TARGETS = {50, 10, 3, 10, 10, 3, 4, 3};
    private static final int[] ACHIEVEMENT_REWARDS = {100, 150, 250, 200, 150, 250, 300, 150};
    private static final String[] ACHIEVEMENT_NAMES = {
            "Истребитель", "Охотник на элиту", "Падение Стражей", "Покоритель глубин",
            "Опытный герой", "Коллекционер реликтов", "Собиратель комплекта", "Выполняющий поручения"
    };
    private static final String[] ACHIEVEMENT_DESCRIPTIONS = {
            "Победить 50 врагов", "Победить 10 элитных врагов", "Победить 3 боссов",
            "Достичь 10 этажа", "Достичь 10 уровня", "Найти 3 легендарных предмета",
            "Надеть 4 части одного комплекта", "Завершить 3 задания"
    };
    private static final String[] BIOMES = {
            "Забытые катакомбы", "Чёрный лес", "Ледяные склепы", "Пепельные пустоши"
    };

    private int questId;
    private int questProgress;
    private int questsCompleted;
    private int pendingAchievementGold;
    private final int[] achievementProgress = new int[ACHIEVEMENT_COUNT];
    private final boolean[] achievementClaimed = new boolean[ACHIEVEMENT_COUNT];

    public void reset() {
        questId = 0;
        questProgress = 0;
        questsCompleted = 0;
        pendingAchievementGold = 0;
        for (int i = 0; i < ACHIEVEMENT_COUNT; i++) {
            achievementProgress[i] = 0;
            achievementClaimed[i] = false;
        }
    }

    public int biomeId(int floor) {
        return BiomeMapGenerator.biomeForFloor(floor);
    }

    public String biomeName(int floor) { return BIOMES[biomeId(floor)]; }

    public String questName() {
        if (questId == QUEST_KILLS) return "Уничтожить 15 противников";
        if (questId == QUEST_DEPTH) return "Достичь 5-го этажа";
        if (questId == QUEST_BOSS) return "Победить босса";
        return "Уничтожить 15 противников";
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
    public int achievementProgress(int index) { checkAchievement(index); return achievementProgress[index]; }
    public boolean achievementClaimed(int index) { checkAchievement(index); return achievementClaimed[index]; }
    public int achievementTarget(int index) { checkAchievement(index); return ACHIEVEMENT_TARGETS[index]; }
    public int achievementReward(int index) { checkAchievement(index); return ACHIEVEMENT_REWARDS[index]; }
    public String achievementName(int index) { checkAchievement(index); return ACHIEVEMENT_NAMES[index]; }
    public String achievementDescription(int index) { checkAchievement(index); return ACHIEVEMENT_DESCRIPTIONS[index]; }

    /** Returns quest gold; achievement gold is collected separately with takePendingAchievementGold(). */
    public int onKill(boolean boss, boolean elite, int level) {
        updateAchievement(0, achievementProgress[0] + 1);
        if (elite) updateAchievement(1, achievementProgress[1] + 1);
        if (boss) updateAchievement(2, achievementProgress[2] + 1);
        if (questId == QUEST_KILLS) return advanceQuest(1, 100 + level * 20);
        if (questId == QUEST_BOSS && boss) return advanceQuest(1, 100 + level * 20);
        return 0;
    }

    public int onFloorReached(int floor, int level) {
        updateAchievement(3, floor);
        if (questId == QUEST_DEPTH && floor >= 5) return advanceQuest(5, 100 + level * 20);
        return 0;
    }

    public void onLevelReached(int level) { updateAchievement(4, level); }
    public void onLegendaryFound() { updateAchievement(5, achievementProgress[5] + 1); }
    public void onSetPieceEquipped(int pieces) { updateAchievement(6, pieces); }
    public void onQuestRewardClaimed() { updateAchievement(7, questsCompleted); }

    /** Gold from achievements is granted automatically when a target is reached. */
    public int takePendingAchievementGold() {
        int reward = pendingAchievementGold;
        pendingAchievementGold = 0;
        return reward;
    }

    /** Legacy manual claim path for old saves; normally the achievement is already auto-claimed. */
    public int claimAchievement(int index) {
        checkAchievement(index);
        if (achievementClaimed[index] || achievementProgress[index] < ACHIEVEMENT_TARGETS[index]) return 0;
        achievementClaimed[index] = true;
        return ACHIEVEMENT_REWARDS[index];
    }

    private int advanceQuest(int amount, int reward) {
        questProgress += amount;
        if (questProgress < questTarget()) return 0;
        // Android rotates the three campaign contracts indefinitely.
        questId = (questId + 1) % QUEST_COUNT;
        questProgress = 0;
        questsCompleted++;
        onQuestRewardClaimed();
        return reward;
    }

    private void updateAchievement(int index, int value) {
        achievementProgress[index] = Math.max(achievementProgress[index],
                Math.min(ACHIEVEMENT_TARGETS[index], Math.max(0, value)));
        if (!achievementClaimed[index] && achievementProgress[index] >= ACHIEVEMENT_TARGETS[index]) {
            achievementClaimed[index] = true;
            pendingAchievementGold += ACHIEVEMENT_REWARDS[index];
        }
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
        // Older Windows builds stored QUEST_COUNT after the final contract.
        // Normalize that legacy terminal value to the first repeating contract,
        // matching Android's (questId + 1) % 3 progression.
        questId = clamp(store.getInt("desktop-progression-quest", 0), 0, QUEST_COUNT - 1);
        questProgress = Math.max(0, store.getInt("desktop-progression-quest-progress", 0));
        questsCompleted = Math.max(0, store.getInt("desktop-progression-quests-completed", 0));
        pendingAchievementGold = 0;
        if (questId < QUEST_COUNT) questProgress = Math.min(questProgress, questTarget());
        else questProgress = 0;
        for (int i = 0; i < ACHIEVEMENT_COUNT; i++) {
            achievementProgress[i] = clamp(store.getInt("desktop-progression-ach-" + i, 0),
                    0, ACHIEVEMENT_TARGETS[i]);
            achievementClaimed[i] = store.getBoolean("desktop-progression-ach-claimed-" + i, false);
            // Recover older saves that reached a target before automatic rewards were added.
            if (!achievementClaimed[i] && achievementProgress[i] >= ACHIEVEMENT_TARGETS[i]) {
                achievementClaimed[i] = true;
                pendingAchievementGold += ACHIEVEMENT_REWARDS[i];
            }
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
