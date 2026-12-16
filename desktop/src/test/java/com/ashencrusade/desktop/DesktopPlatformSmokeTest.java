package com.ashencrusade.desktop;

import com.ashencrusade.core.GameMath;
import com.ashencrusade.core.GameCombat;
import com.ashencrusade.core.EnemyBrain;
import com.ashencrusade.core.BossBrain;
import com.ashencrusade.core.ProjectileMotion;
import com.ashencrusade.core.GameEntities;
import com.ashencrusade.core.TileMapCollision;
import com.ashencrusade.core.BiomeMapGenerator;
import com.ashencrusade.core.CharacterForge;

import java.awt.Canvas;
import java.awt.image.BufferedImage;
import java.awt.Graphics2D;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import javax.imageio.ImageIO;
import java.util.UUID;
import java.util.prefs.Preferences;

/** Dependency-free smoke checks for the desktop platform adapters. */
public final class DesktopPlatformSmokeTest {
    private DesktopPlatformSmokeTest() { }

    public static void main(String[] args) throws Exception {
        verifiesInputAndFocusHandling();
        verifiesHeldMouseTargetDoesNotFollowCamera();
        verifiesWindowUsesTheGameInput();
        verifiesPersistentPreferences();
        verifiesPortableSaveCodec();
        verifiesDesktopCampaignProgression();
        verifiesAndroidParityResumeVitals();
        verifiesSharedBiomeFloorProgression();
        verifiesAndroidParityPortalFloorSelection();
        verifiesAndroidParityStairGating();
        verifiesAndroidDeathPenalty();
        verifiesAndroidHudButtons();
        verifiesAndroidRoomEnemyDistribution();
        verifiesAndroidRoomLootDrops();
        verifiesAndroidCompanionPlacement();
        verifiesAndroidTownPortalChannel();
        verifiesAndroidParityMapExploration();
        verifiesAndroidParitySoundBank();
        verifiesBiomeAmbientProfiles();
        verifiesAndroidParityInventoryActions();
        verifiesAndroidParityGenericItemCrafting();
        verifiesAndroidParityTalentReset();
        verifiesDesktopTownSystem();
        verifiesLegendarySetBonuses();
        verifiesAndroidLootDropParity();
        verifiesAndroidReforgeBestFloorParity();
        verifiesBruteEnemyParity();
        verifiesBossSpawnStatParity();
        verifiesAndroidExperienceCurve();
        verifiesAndroidRangerVolleyTargeting();
        verifiesAndroidMeleeKnockback();
        verifiesAndroidEnemyDetectionAndRangedSpeed();
        verifiesSpecializationAndTalentModifiers();
        verifiesSharedGameMath();
        verifiesSharedInputVectorMath();
        verifiesSharedDirectionMath();
        verifiesSharedGameplayEntities();
        verifiesSharedCombatFormulas();
        verifiesSharedEnemyBrain();
        verifiesSharedBossBrain();
        verifiesSharedProjectileMotion();
        verifiesSharedTileCollision();
        verifiesAndroidStyleActorRendering();
        verifiesHeroSpriteAtlas();
        verifiesEnemySpriteAtlas();
        verifiesWindowsVfxAndLighting();
        verifiesDungeonTorchesAnimate();
        verifiesBiomePalettesDiffer();
        verifiesDistinctBiomeDungeonLayouts();
        verifiesBiomeTopologyProfiles();
        verifiesProceduralCharacterForge();
        verifiesEquipmentAppearanceSeed();
        verifiesRandomizedDungeonSeeds();
        verifiesOrganicDungeonChambers();
        verifiesSharedGeneratorScalesForAndroid();
        verifiesDungeonArchitectureRelief();
        verifiesDungeonPortalIsVisible();
        verifiesBiomeFloorPropsDiffer();
        verifiesBiomeFloorPropsAnimate();
        verifiesBiomeWeatherAnimates();
        verifiesDesktopCombatParticles();
        verifiesWindowsDamageFeedback();
        verifiesWindowsFloatingCombatText();
        verifiesDesktopDungeonPathfinding();
        verifiesDesktopGameLaunchAndRender();
        verifiesDesktopInventoryPanelRenders();
        System.out.println("Desktop platform smoke checks passed.");
    }

    private static void verifiesSharedBiomeFloorProgression() {
        DesktopProgression progression = new DesktopProgression();
        int[] floors = {1, 2, 5, 6, 7, 10, 11, 15, 16, 20, 21, 100};
        int[] expected = {0, 0, 0, 1, 1, 1, 2, 2, 3, 3, 3, 3};
        for (int i = 0; i < floors.length; i++) {
            int floor = floors[i];
            int sharedBiome = BiomeMapGenerator.biomeForFloor(floor);
            require(sharedBiome == expected[i],
                    "Floor " + floor + " mapped to the wrong shared biome");
            require(progression.biomeId(floor) == sharedBiome,
                    "Desktop biome progression diverged from the shared floor mapping");
        }
        require(BiomeMapGenerator.biomeForFloor(0) == 0,
                "Invalid floor numbers must safely map to the first biome");
    }

    private static void verifiesHeldMouseTargetDoesNotFollowCamera() {
        require(DesktopGame.shouldRefreshMoveTarget(false, 640, 360, 640, 360),
                "A fresh right-button press must establish a destination");
        require(!DesktopGame.shouldRefreshMoveTarget(true, 640, 360, 640, 360),
                "A stationary cursor must not replan when the camera follows the player");
        require(!DesktopGame.shouldRefreshMoveTarget(true, 641, 360, 640, 360),
                "Tiny pointer jitter must not constantly replan the destination");
        require(DesktopGame.shouldRefreshMoveTarget(true, 648, 360, 640, 360),
                "Deliberate horizontal pointer movement must refresh the destination");
        require(DesktopGame.shouldRefreshMoveTarget(true, 640, 368, 640, 360),
                "Deliberate vertical pointer movement must refresh the destination");
    }

    private static void verifiesInputAndFocusHandling() {
        Canvas canvas = new Canvas();
        DesktopInput input = new DesktopInput();
        input.attach(canvas);

        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_W, 'w'));
        require(input.isKeyDown(KeyEvent.VK_W), "W key press was not recorded");

        input.mousePressed(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 123, 234, 1, false, MouseEvent.BUTTON1));
        input.mousePressed(new MouseEvent(canvas, MouseEvent.MOUSE_PRESSED,
                System.currentTimeMillis(), 0, 321, 234, 1, false, MouseEvent.BUTTON3));
        require(input.isMouseDown(MouseEvent.BUTTON1), "Left mouse press was not recorded");
        require(input.isMouseDown(MouseEvent.BUTTON3), "Right mouse press was not recorded");
        require(input.mouseX() == 321 && input.mouseY() == 234, "Mouse coordinates are incorrect");

        input.focusLost(new FocusEvent(canvas, FocusEvent.FOCUS_LOST));
        require(!input.isKeyDown(KeyEvent.VK_W), "Held key survived focus loss");
        require(!input.isMouseDown(MouseEvent.BUTTON1), "Held left mouse button survived focus loss");
        require(!input.isMouseDown(MouseEvent.BUTTON3), "Held right mouse button survived focus loss");

        input.keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_W, 'w'));
        input.mouseReleased(new MouseEvent(canvas, MouseEvent.MOUSE_RELEASED,
                System.currentTimeMillis(), 0, 123, 234, 1, false, MouseEvent.BUTTON1));
    }

    private static void verifiesWindowUsesTheGameInput() {
        Canvas canvas = new Canvas();
        DesktopInput gameInput = new DesktopInput();
        DesktopInput windowInput = DesktopWindow.bindInput(canvas, gameInput);
        require(windowInput == gameInput, "Window created a different input object from the game");

        DesktopSaveStore saves = new DesktopSaveStore();
        saves.putBoolean("desktop-campaign-started", false);
        DesktopGame game = new DesktopGame(gameInput, saves);
        windowInput.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        game.update(1f / 60f);
        require(game.isSelectingHero(), "Enter from the window input did not open hero selection");
        windowInput.keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        game.update(1f / 60f);
        windowInput.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_1, '1'));
        game.update(1f / 60f);
        require(game.isPlaying(), "Choosing a hero from the window input did not start the game");
        windowInput.clear();
    }

    private static void verifiesPersistentPreferences() throws Exception {
        String key = "platform-smoke-" + UUID.randomUUID();
        DesktopSaveStore store = new DesktopSaveStore();
        store.putString(key, "ashen");
        store.putInt(key + "-int", 42);
        store.putLong(key + "-long", 0x415348454E123456L);
        store.putFloat(key + "-float", 1.25f);
        store.putBoolean(key + "-bool", true);
        store.flush();

        require("ashen".equals(store.getString(key, "")), "String preference did not round-trip");
        require(store.getInt(key + "-int", -1) == 42, "Integer preference did not round-trip");
        require(store.getLong(key + "-long", 0L) == 0x415348454E123456L,
                "Long character appearance seed did not round-trip");
        require(Math.abs(store.getFloat(key + "-float", 0f) - 1.25f) < 0.0001f,
                "Float preference did not round-trip");
        require(store.getBoolean(key + "-bool", false), "Boolean preference did not round-trip");

        Preferences node = Preferences.userRoot().node("com/ashencrusade/game");
        node.remove(key);
        node.remove(key + "-int");
        node.remove(key + "-long");
        node.remove(key + "-float");
        node.remove(key + "-bool");
        node.flush();
    }

    private static void verifiesAndroidParityStairGating() {
        require(!DesktopGame.isBossFloor(4) && DesktopGame.stairsAvailable(4, false),
                "Normal floors must have an active staircase");
        require(DesktopGame.isBossFloor(5) && !DesktopGame.stairsAvailable(5, false),
                "Boss floors must lock the staircase until the boss is defeated");
        require(DesktopGame.stairsAvailable(5, true), "Defeating the boss must unlock the staircase");
    }

    private static void verifiesAndroidTownPortalChannel() {
        require(Math.abs(DesktopGame.townPortalChannelSeconds() - 2.5f) < 0.0001f,
                "Town portal channel must match Android's 2.5 seconds");
    }

    private static void verifiesAndroidRoomEnemyDistribution() {
        require(DesktopGame.roomEnemyCount(1,0)==3,"Floor 1 room should start with 3 enemies");
        require(DesktopGame.roomEnemyCount(6,2)==7,"Room enemy count must scale with floor depth");
        require(DesktopGame.roomEnemyCount(30,2)==8,"Room enemy count must be capped at 8");
        require(DesktopGame.roomEnemyType(0,1,0.10f)==EnemyBrain.MELEE,
                "Early catacomb floors should not spawn archers or brutes yet");
        require(DesktopGame.roomEnemyType(0,3,0.10f)==EnemyBrain.BRUTE,
                "Catacomb brute threshold was not preserved");
        require(DesktopGame.roomEnemyType(1,1,0.20f)==EnemyBrain.ARCHER,
                "Forest biome archer threshold was not preserved");
    }

    private static void verifiesAndroidRoomLootDrops() {
        DesktopLootSystem loot = new DesktopLootSystem();
        loot.dropGold(100,120,7);
        loot.dropHealthOrb(140,160);
        require(loot.drops().size()==2,"Room gold and entrance health orb must be spawned");
        loot.clearFloorDrops();
        require(loot.drops().isEmpty(),"Floor transition must clear previous floor drops");
    }

    private static void verifiesAndroidCompanionPlacement() {
        DesktopCompanionSystem companion = new DesktopCompanionSystem();
        companion.place(500f, 600f);
        require(Math.abs(companion.x()-470f)<0.001f && Math.abs(companion.y()-600f)<0.001f,
                "Companion must be repositioned near the player on each generated floor");
    }

    private static void verifiesAndroidDeathPenalty() {
        require(DesktopGame.goldAfterDeath(100)==90,"Death must remove exactly ten percent of gold");
        require(DesktopGame.goldAfterDeath(9)==8,"Death penalty must use integer truncation like Android");
        require(DesktopGame.goldAfterDeath(-5)==0,"Death penalty must never produce negative gold");
    }

    private static void verifiesAndroidHudButtons() {
        int left=DesktopGame.hudButtonLeft(1280);
        require(DesktopGame.hudButtonIndex(1280,left+20,24)==0,"Inventory HUD button hit test failed");
        require(DesktopGame.hudButtonIndex(1280,left+64+20,24)==1,"Talent HUD button hit test failed");
        require(DesktopGame.hudButtonIndex(1280,left+4*64+20,24)==4,"Town portal HUD button hit test failed");
        require(DesktopGame.hudButtonIndex(1280,left+20,60)==-1,"HUD buttons must ignore clicks outside their row");
        require(left+5*64-6<=1280-16,"HUD buttons must stay inside the right screen margin");
        int compactLeft=DesktopGame.hudButtonLeft(800);
        require(compactLeft>=12 && compactLeft+5*64-6<=800-16,
                "HUD button row must remain visible on compact desktop windows");
        require(DesktopGame.hudButtonIndex(800,compactLeft+4*64+20,24)==4,
                "Town HUD button must remain clickable at compact window width");
    }

    private static void verifiesAndroidParityMapExploration() {
        boolean[] explored = new boolean[48 * 48];
        DesktopGame.revealMap(explored, 48, 48, 24, 24);
        require(explored[24 * 48 + 24], "Player tile must be revealed");
        require(explored[24 * 48 + 30], "Tiles within the Android reveal radius must be visible");
        require(!explored[24 * 48 + 31], "Tiles outside the Android reveal radius must remain hidden");
        require(!explored[0], "Distant map corners must remain unexplored");
    }

    private static void verifiesAndroidParitySoundBank() {
        require(DesktopAudio.SOUND_COUNT == 14, "Windows sound bank must expose all Android effect types");
        boolean[] frequencies = new boolean[2401];
        for (int i = 0; i < DesktopAudio.SOUND_COUNT; i++) {
            int frequency = Math.round(DesktopAudio.effectFrequency(i));
            require(!frequencies[frequency], "Sound effects must have distinct frequency profiles");
            frequencies[frequency] = true;
            require(DesktopAudio.effectDuration(i) > 0, "Sound effect duration must be positive");
        }
    }

    private static void verifiesBiomeAmbientProfiles() {
        for (int biome = 0; biome < 4; biome++) {
            float low = DesktopAudio.ambienceFrequency(biome, 0);
            float middle = DesktopAudio.ambienceFrequency(biome, 1);
            float high = DesktopAudio.ambienceFrequency(biome, 2);
            require(low >= 90f && low < middle && middle < high && high <= 300f,
                    "Biome " + biome + " ambience must use an audible, ordered tonal profile");
            for (int other = biome + 1; other < 4; other++) {
                boolean differs = false;
                for (int voice = 0; voice < 3; voice++)
                    if (DesktopAudio.ambienceFrequency(biome, voice)
                            != DesktopAudio.ambienceFrequency(other, voice)) differs = true;
                require(differs, "Biome " + biome + " and " + other
                        + " must not share the same dungeon ambience profile");
            }
        }
        require(DesktopAudio.ambienceFrequency(-1, 0) == DesktopAudio.ambienceFrequency(0, 0),
                "Invalid biome ambience must safely fall back to catacombs");
    }

    private static void verifiesAndroidParityPortalFloorSelection() {
        require(DesktopGame.clampPortalFloor(0, 4, 8) == 1, "Portal selection must not go below floor 1");
        require(DesktopGame.clampPortalFloor(99, 4, 8) == 8, "Portal selection must not exceed the highest unlocked floor");
        require(DesktopGame.clampPortalFloor(3, 4, 2) == 3, "Current floor must remain selectable if saved best floor is stale");
    }

    private static void verifiesAndroidParityInventoryActions() {
        DesktopLootSystem loot = new DesktopLootSystem();
        DesktopLootSystem.Item item = loot.makeItem(0, 0, 1, DesktopCharacterSystems.HERO_WARRIOR);
        require(loot.addToBag(item), "New item could not be stored in the backpack");
        int expectedSale = loot.sellValue(item);
        require(loot.sellBagItem(0) == expectedSale, "Selling a backpack item returned the wrong gold value");
        require(loot.bagItem(0) == null, "Sold backpack item was not removed");
        require(loot.addToBag(item), "Item could not be returned to the backpack");
        require(loot.equipBagItem(0), "Backpack item could not be equipped");
        require(loot.equipped(item.slot) == item, "Equipped item did not reach its matching slot");
        require(loot.unequipEquipment(item.slot), "Equipped item could not be returned to the backpack");
        require(loot.equipped(item.slot) == null, "Unequipped slot was not cleared");
    }

    private static void verifiesAndroidParityGenericItemCrafting() {
        DesktopLootSystem loot = new DesktopLootSystem();
        DesktopLootSystem.Item item = loot.makeItem(3, 0, 5, DesktopCharacterSystems.HERO_MAGE);
        int upgrade = loot.upgradeItem(item, 100000);
        require(upgrade > 0 && item.plus == 1, "Selected backpack item could not be upgraded");
        int reforge = loot.reforgeItem(item, 100000, 5, 5);
        require(reforge > 0 && item.affixCount == 3, "Selected backpack item could not be reforged");
        loot.cycleGemTier();
        int gem = loot.socketGem(item, 2, 100000);
        require(gem > 0 && !loot.gemSummary(item).isEmpty(), "Selected backpack item could not receive a gem");
        require(loot.removeGem(item), "Gem could not be removed from a selected backpack item");
    }

    private static void verifiesAndroidParityTalentReset() {
        DesktopCharacterSystems character = new DesktopCharacterSystems();
        character.grantTalentPoints(3);
        require(character.upgradeTalent(0, 4), "Initial talent purchase failed");
        require(character.spentTalentPoints() == 1, "Talent rank was not tracked");
        require(character.resetTalents(2, 99) == -1, "Talent reset must reject insufficient gold");
        require(character.resetTalents(2, 100) == 100, "Talent reset must cost 50 gold per level");
        require(character.spentTalentPoints() == 0 && character.talentPoints() == 3,
                "Talent reset must refund spent points");
    }

    private static void verifiesDesktopCampaignProgression() {
        DesktopProgression progression = new DesktopProgression();
        require(progression.biomeId(1) == 0 && progression.biomeId(5) == 0,
                "Catacomb floor range failed");
        require(progression.biomeId(6) == 1 && progression.biomeId(10) == 1,
                "Black Forest floor range failed");
        require(progression.biomeId(11) == 2 && progression.biomeId(15) == 2,
                "Ice Crypt floor range failed");
        require(progression.biomeId(16) == 3, "Ash Wastes floor range failed");

        int questReward = 0;
        for (int i = 0; i < 15; i++) questReward += progression.onKill(false, false, 1);
        require(questReward == 120 && progression.questId() == DesktopProgression.QUEST_DEPTH,
                "First sequential quest did not complete");
        require(progression.onFloorReached(5, 1) == 120
                        && progression.questId() == DesktopProgression.QUEST_BOSS,
                "Depth quest did not complete");
        require(progression.onKill(true, false, 1) == 120
                        && progression.questId() == DesktopProgression.QUEST_KILLS
                        && progression.questsCompleted() == 3,
                "Boss quest did not return to the first repeating Android quest");

        // The Windows campaign must continue rotating contracts after the first cycle.
        for (int i = 0; i < 15; i++) progression.onKill(false, false, 1);
        require(progression.questId() == DesktopProgression.QUEST_DEPTH
                        && progression.questsCompleted() == 4,
                "Windows quests stopped repeating after the first full cycle");
        for (int i = 0; i < 100; i++) progression.onKill(false, false, 1);
        require(progression.takePendingAchievementGold() == 250,
                "Automatic kill and quest achievement rewards were incorrect");
        require(progression.achievementClaimed(0) && progression.achievementClaimed(7),
                "Completed achievements were not auto-claimed");
        require(progression.claimAchievement(0) == 0,
                "Automatically claimed achievement paid out twice");

        DesktopProgression achievements = new DesktopProgression();
        for (int i = 0; i < 15; i++) achievements.onKill(false, i < 10, 1);
        achievements.onFloorReached(10, 1);
        for (int i = 15; i < 50; i++) achievements.onKill(i < 18, false, 1);
        achievements.onLevelReached(10);
        achievements.onLegendaryFound();
        achievements.onLegendaryFound();
        achievements.onLegendaryFound();
        achievements.onSetPieceEquipped(4);
        require(achievements.takePendingAchievementGold() == 1550,
                "Android achievement targets or rewards did not match");

        DesktopSaveStore store = new DesktopSaveStore();
        progression.save(store);
        store.flush();
        DesktopProgression restored = new DesktopProgression();
        restored.load(store);
        require(restored.questsCompleted() == 4
                        && restored.achievementClaimed(0)
                        && restored.achievementProgress(0) == 50,
                "Campaign progression did not persist");
        restored.reset();
        restored.save(store);
        store.flush();
    }

    private static void verifiesAndroidMeleeKnockback() {
        GameEntities.Enemy hollow = new GameEntities.Enemy();
        hollow.type = EnemyBrain.MELEE;
        hollow.x = 100f;
        hollow.y = 0f;
        DesktopGame.applyKnockback(hollow, 0f, 0f, 140f);
        require(Math.abs(hollow.kx - 140f) < 0.0001f && Math.abs(hollow.ky) < 0.0001f,
                "Normal enemy knockback did not match Android");

        GameEntities.Enemy brute = new GameEntities.Enemy();
        brute.type = EnemyBrain.BRUTE;
        brute.x = 100f;
        DesktopGame.applyKnockback(brute, 0f, 0f, 140f);
        require(Math.abs(brute.kx - 70f) < 0.0001f,
                "Brute knockback resistance did not match Android");

        GameEntities.Enemy boss = new GameEntities.Enemy();
        boss.type = EnemyBrain.BOSS;
        boss.x = 100f;
        DesktopGame.applyKnockback(boss, 0f, 0f, 420f);
        require(Math.abs(boss.kx - 63f) < 0.0001f,
                "Boss knockback resistance did not match Android");
    }

    private static void verifiesAndroidEnemyDetectionAndRangedSpeed() {
        require(DesktopGame.enemyWakeDistance(EnemyBrain.MELEE) == 380f,
                "Normal enemy wake radius must match Android");
        require(DesktopGame.enemyWakeDistance(EnemyBrain.ARCHER) == 380f,
                "Archer wake radius must match Android");
        require(DesktopGame.enemyWakeDistance(EnemyBrain.BOSS) == 520f,
                "Boss wake radius must match Android");
        EnemyBrain.Decision outsideMeleeWake = EnemyBrain.decide(EnemyBrain.MELEE,
                false, 400f, 16f, 14f, 0f, DesktopGame.enemyWakeDistance(EnemyBrain.MELEE), true);
        require(!outsideMeleeWake.wake, "Normal enemy woke outside Android detection radius");
        EnemyBrain.Decision insideBossWake = EnemyBrain.decide(EnemyBrain.BOSS,
                false, 500f, 40f, 14f, 0f, DesktopGame.enemyWakeDistance(EnemyBrain.BOSS), true);
        require(insideBossWake.wake, "Boss did not wake inside Android detection radius");
        require(DesktopGame.enemyProjectileSpeed(EnemyBrain.ARCHER) == 330f,
                "Archer projectile speed must match Android");
    }

    private static void verifiesSharedGameMath() {
        require(GameMath.clampInt(12, 0, 10) == 10, "Shared integer clamp failed");
        require(GameMath.clamp(-2f, 0f, 1f) == 0f, "Shared float clamp failed");
        require(Math.abs(GameMath.distanceSquared(1f, 2f, 4f, 6f) - 25f) < 0.0001f,
                "Shared squared distance failed");
        require(Math.abs(GameMath.approach(2f, 5f, 1f) - 3f) < 0.0001f,
                "Shared approach failed");
    }

    private static void verifiesSharedInputVectorMath() {
        float[] out = new float[2];
        float length = GameMath.normalizeVector(3f, 4f, 1f, out);
        require(Math.abs(length - 1f) < 0.0001f, "Input vector length cap failed");
        require(Math.abs(out[0] - 0.6f) < 0.0001f
                        && Math.abs(out[1] - 0.8f) < 0.0001f,
                "Input vector normalization failed");

        length = GameMath.normalizeVector(0.3f, 0.4f, 1f, out);
        require(Math.abs(length - 0.5f) < 0.0001f
                        && Math.abs(out[0] - 0.3f) < 0.0001f
                        && Math.abs(out[1] - 0.4f) < 0.0001f,
                "Sub-unit input vector was changed");
    }

    private static void verifiesSharedDirectionMath() {
        float[] out = new float[2];
        float length = GameMath.normalizeDirection(3f, 4f, out);
        require(Math.abs(length - 5f) < 0.0001f, "Direction length was incorrect");
        require(Math.abs(out[0] - 0.6f) < 0.0001f
                        && Math.abs(out[1] - 0.8f) < 0.0001f,
                "Direction normalization failed");

        length = GameMath.normalizeDirection(0f, 0f, out);
        require(length == 0f && out[0] == 0f && out[1] == 0f,
                "Zero direction was not handled safely");
    }

    private static void verifiesSharedGameplayEntities() {
        GameEntities.Enemy enemy = new GameEntities.Enemy();
        enemy.hp = 80f;
        enemy.bossPhase = 2;
        require(enemy.hp == 80f && enemy.bossPhase == 2, "Shared enemy state failed");

        GameEntities.Item item = new GameEntities.Item();
        item.setId = 3;
        item.gem[0] = 2;
        require(item.setId == 3 && item.gem[0] == 2, "Shared item state failed");

        GameEntities.PlayerProjectile projectile = new GameEntities.PlayerProjectile();
        projectile.kind = 1;
        projectile.life = 0.75f;
        require(projectile.kind == 1 && projectile.life == 0.75f,
                "Shared projectile state failed");
    }

    private static void verifiesSharedCombatFormulas() {
        require(Math.abs(GameCombat.outgoingDamage(100f, 1.5f, 1f, 2f) - 300f) < 0.0001f,
                "Shared critical damage formula failed");
        require(Math.abs(GameCombat.outgoingDamage(100f, 1f, 0.9f, 1f) - 90f) < 0.0001f
                        && Math.abs(GameCombat.outgoingDamage(100f, 1f, 1.1f, 1f) - 110f) < 0.0001f,
                "Android damage variance boundaries failed");
        require(Math.abs(GameCombat.damageAfterArmor(100f, 60f) - 50f) < 0.0001f,
                "Shared armor mitigation formula failed");
    }

    private static void verifiesSharedEnemyBrain() {
        EnemyBrain.Decision wake = EnemyBrain.decide(
                EnemyBrain.MELEE, false, 100f, 16f, 17f, 0.5f, 380f, true);
        require(wake.wake && wake.forward == 1f && !wake.meleeAttack,
                "Enemy wake and pursuit decision failed");

        EnemyBrain.Decision archer = EnemyBrain.decide(
                EnemyBrain.ARCHER, true, 180f, 14f, 17f, 0f, 380f, true);
        require(archer.forward == -1f && archer.rangedAttack
                        && archer.nextAttackCooldown == 2f,
                "Archer kite and ranged attack decision failed");

        EnemyBrain.Decision boss = EnemyBrain.decide(
                EnemyBrain.BOSS, true, 30f, 40f, 17f, 0f, 520f, true);
        require(boss.meleeAttack && boss.nextAttackCooldown == 0.9f,
                "Boss melee cooldown decision failed");
    }

    private static void verifiesSharedBossBrain() {
        require(BossBrain.phaseForHealth(70f, 100f) == 1, "Boss phase one threshold failed");
        require(BossBrain.phaseForHealth(50f, 100f) == 2, "Boss phase two threshold failed");
        require(BossBrain.phaseForHealth(20f, 100f) == 3, "Boss phase three threshold failed");
        require(BossBrain.volleyCount(1) == 14 && BossBrain.volleyCount(2) == 20
                        && BossBrain.volleyCount(3) == 26,
                "Boss volley count tuning failed");
        require(BossBrain.summonCount(3) == 4 && BossBrain.summonInterval(3) == 6.5f,
                "Boss final phase summon tuning failed");
        require(BossBrain.volleyInterval(1) == 4.5f && BossBrain.volleyInterval(3) == 3f,
                "Boss phase volley cadence failed");
        require(BossBrain.volleySpeed(3) == 270f && BossBrain.volleyDamageScale(3) == 0.58f,
                "Boss final phase projectile tuning failed");
        require(BossBrain.phaseSpeedMultiplier(2) == 1.12f
                        && BossBrain.phaseDamageMultiplier(3) == 1.2f,
                "Boss phase escalation multipliers failed");
    }

    private static void verifiesSharedProjectileMotion() {
        require(Math.abs(ProjectileMotion.nextPosition(10f, 20f, 0.5f) - 20f) < 0.0001f,
                "Projectile movement integration failed");
        require(Math.abs(ProjectileMotion.remainingLife(2f, 0.5f) - 1.5f) < 0.0001f,
                "Projectile lifetime update failed");
        require(ProjectileMotion.expired(0f), "Projectile expiry boundary failed");
        require(ProjectileMotion.overlaps(0f, 0f, 3f, 4f, 5.1f),
                "Projectile overlap test failed");
        require(!ProjectileMotion.overlaps(0f, 0f, 3f, 4f, 5f),
                "Projectile overlap boundary failed");
    }


    private static void verifiesSharedTileCollision() {
        int width = 7;
        int height = 5;
        float tileSize = 10f;
        byte[] tiles = new byte[width * height];
        java.util.Arrays.fill(tiles, (byte) 1);
        tiles[2 * width + 3] = 3;

        require(!TileMapCollision.isSolidAt(tiles, width, height, tileSize, 15f, 15f),
                "Open tile was treated as solid");
        require(TileMapCollision.isSolidAt(tiles, width, height, tileSize, 35f, 25f),
                "Solid tile was not detected");
        require(TileMapCollision.isSolidAt(tiles, width, height, tileSize, -1f, 5f),
                "Out-of-bounds tile was not treated as solid");
        require(!TileMapCollision.hasLineOfSight(
                        tiles, width, height, tileSize, 5f, 25f, 65f, 25f, 24f),
                "Blocked line of sight was not detected");
        require(TileMapCollision.hasLineOfSight(
                        tiles, width, height, tileSize, 5f, 5f, 65f, 5f, 24f),
                "Clear line of sight was rejected");
    }



    private static void verifiesDesktopTownSystem() {
        int width = 48, height = 48;
        float tile = 48f;
        byte[] map = new byte[width * height];
        DesktopTownSystem.generate(map, width, height);
        require(map[24 * width + 24] == 1, "Town portal square must remain walkable");
        require(map[0] == 0 && map[24 * width] == 0, "Town border must remain solid");
        require(DesktopTownSystem.nearbyNpc(
                        DesktopTownSystem.npcX(DesktopTownSystem.SMITH, width, tile),
                        DesktopTownSystem.npcY(DesktopTownSystem.SMITH, height, tile), tile)
                        == DesktopTownSystem.SMITH,
                "Smith proximity was not detected");
        require(DesktopTownSystem.nearbyNpc(
                        DesktopTownSystem.npcX(DesktopTownSystem.SAGE, width, tile),
                        DesktopTownSystem.npcY(DesktopTownSystem.SAGE, height, tile), tile)
                        == DesktopTownSystem.SAGE,
                "Sage proximity was not detected");
        require(DesktopTownSystem.nearPortal(
                        DesktopTownSystem.portalX(width, tile),
                        DesktopTownSystem.portalY(height, tile), tile),
                "Town portal proximity was not detected");
        require(!DesktopTownSystem.nearPortal(0f, 0f, tile),
                "Portal proximity incorrectly matched a distant position");
    }


    private static void verifiesLegendarySetBonuses() {
        DesktopSaveStore store = new DesktopSaveStore();
        String[] previous = new String[DesktopLootSystem.SLOT_COUNT];
        for (int i = 0; i < previous.length; i++) {
            previous[i] = store.getString("desktop-loot-eq-" + i, "");
            store.putString("desktop-loot-eq-" + i, "");
        }

        try {
            // Two-piece bonuses must not accidentally activate the four-piece effects.
            for (int i = 0; i < 2; i++) {
                store.putString("desktop-loot-eq-" + i, encodedSetItem(i, 0));
            }
            DesktopLootSystem loot = new DesktopLootSystem();
            loot.load(store);
            DesktopLootSystem.Stats twoPiece = loot.stats(0, 1, 120f);
            require(Math.abs(twoPiece.damagePercent - 32f) < 0.001f,
                    "Ember Heart two-piece damage bonus failed");
            require(Math.abs(twoPiece.skillPower - 1f) < 0.001f,
                    "Four-piece skill bonus activated with only two pieces");

            // Check every four-piece set against Android's intended effects.
            for (int set = 0; set < 4; set++) {
                for (int i = 0; i < DesktopLootSystem.SLOT_COUNT; i++) {
                    store.putString("desktop-loot-eq-" + i, "");
                }
                for (int i = 0; i < 4; i++) {
                    store.putString("desktop-loot-eq-" + i, encodedSetItem(i, set));
                }
                loot.load(store);
                DesktopLootSystem.Stats stats = loot.stats(0, 1, 120f);
                if (set == 0) {
                    require(Math.abs(stats.skillPower - 1.15f) < 0.001f,
                            "Ember Heart four-piece skill power failed");
                    require(Math.abs(stats.damagePercent - 56f) < 0.001f,
                            "Ember Heart damage bonuses failed");
                } else if (set == 1) {
                    require(Math.abs(stats.armor - 10f) < 0.001f,
                            "Titan Oath four-piece armor failed");
                    require(Math.abs(stats.maxHealth - 220.8f) < 0.01f,
                            "Titan Oath health bonuses failed");
                } else if (set == 2) {
                    require(Math.abs(stats.attackSpeed - 1.10f) < 0.001f,
                            "Windwing four-piece attack speed failed");
                    require(Math.abs(stats.movePercent - 38f) < 0.001f,
                            "Windwing movement bonuses failed");
                } else {
                    require(Math.abs(stats.lifeSteal - 14.5f) < 0.001f,
                            "Soul Thief four-piece life-steal bonus failed");
                }
            }
        } finally {
            for (int i = 0; i < previous.length; i++) {
                store.putString("desktop-loot-eq-" + i, previous[i]);
            }
            store.flush();
        }
    }

    private static void verifiesBruteEnemyParity() {
        require(EnemyBrain.BRUTE == 2, "Android brute enemy type must remain stable");
        EnemyBrain.Decision decision = EnemyBrain.decide(EnemyBrain.BRUTE, true,
                40f, 26f, 14f, 0f, 400f, true);
        require(decision.meleeAttack && !decision.rangedAttack,
                "Brute must use the Android melee attack behavior");
    }

    private static void verifiesBossSpawnStatParity() {
        require(Math.abs(DesktopGame.BOSS_BASE_HP - 750f) < 0.001f,
                "Windows boss base HP must match Android's 750");
        require(Math.abs(DesktopGame.BOSS_RADIUS - 40f) < 0.001f,
                "Windows boss collision radius must match Android's 40");
    }

    private static void verifiesAndroidExperienceCurve() {
        require(Math.abs(DesktopGame.INITIAL_XP_THRESHOLD - 60f) < 0.0001f,
                "Windows initial XP threshold must match Android's 60");
        require(Math.abs(DesktopGame.nextExperienceThreshold(60f) - 76.8f) < 0.0001f,
                "Windows XP threshold growth must match Android's 1.28 multiplier");
        require(Math.abs(DesktopGame.nextExperienceThreshold(76.8f) - 98.304f) < 0.0001f,
                "Windows XP curve must preserve fractional thresholds");
    }

    private static void verifiesAndroidRangerVolleyTargeting() {
        byte[] map = new byte[12 * 12];
        java.util.Arrays.fill(map, (byte) 1);
        GameEntities.Enemy far = new GameEntities.Enemy();
        far.x = 180f; far.y = 100f;
        GameEntities.Enemy nearest = new GameEntities.Enemy();
        nearest.x = 130f; nearest.y = 100f;
        GameEntities.Enemy dead = new GameEntities.Enemy();
        dead.x = 110f; dead.y = 100f; dead.dead = true;
        java.util.List<GameEntities.Enemy> enemies = new java.util.ArrayList<>();
        enemies.add(far); enemies.add(dead); enemies.add(nearest);
        float[] direction = DesktopCombatTargeting.nearestEnemyDirection(
                100f, 100f, 560f, enemies, map, 12, 12, 30f, new float[]{0f, 1f});
        require(Math.abs(direction[0] - 1f) < 0.0001f
                        && Math.abs(direction[1]) < 0.0001f,
                "Ranger volley must auto-target the nearest living enemy in line of sight");

        nearest.x = 110f; nearest.y = 220f;
        float[] fallback = DesktopCombatTargeting.nearestEnemyDirection(
                100f, 100f, 20f, enemies, map, 12, 12, 30f, new float[]{0f, 1f});
        require(Math.abs(fallback[0]) < 0.0001f
                        && Math.abs(fallback[1] - 1f) < 0.0001f,
                "Ranger volley must retain mouse aim when no enemy is in range");
    }

    private static void verifiesAndroidLootDropParity() {
        DesktopLootSystem loot = new DesktopLootSystem();
        loot.enemyDefeated(100f, 100f, true, false, false, false, 5, 0);
        require(loot.drops().size() == 17,
                "Android boss loot must contain 12 coin drops, 3 healing orbs and 2 items");
        int coins = 0, healing = 0, items = 0, legendary = 0, rareOrBetter = 0;
        for (DesktopLootSystem.Drop drop : loot.drops()) {
            if (drop.kind == 0) {
                coins++;
                require(drop.amount >= 6f && drop.amount <= 14f,
                        "Boss coin amount did not scale with dungeon floor");
            } else if (drop.kind == 1) {
                healing++;
            } else if (drop.kind == 2) {
                items++;
                if (drop.item.rarity == 3) legendary++;
                if (drop.item.rarity >= 2) rareOrBetter++;
            }
        }
        require(coins == 12 && healing == 3 && items == 2,
                "Android boss loot categories did not match");
        require(legendary >= 1 && rareOrBetter == 2,
                "Boss did not guarantee one legendary and one rare-or-better item");
        require(loot.takeLegendaryDropCount() == legendary,
                "Legendary drop tracking did not count generated loot");
    }

    private static void verifiesAndroidReforgeBestFloorParity() {
        require(Math.abs(DesktopLootSystem.reforgeGrowthMultiplier(2, 5) - 1.48f) < 0.001f,
                "Reforge health and armor affixes must scale from the best reached floor");
        require(Math.abs(DesktopLootSystem.reforgeGrowthMultiplier(7, 5) - 1.72f) < 0.001f,
                "Reforge growth must use the current floor when it exceeds best floor");
        require(Math.abs(DesktopLootSystem.reforgeGrowthMultiplier(1, 1) - 1f) < 0.001f,
                "Reforge growth must remain at its base value on floor one");
    }

    private static String encodedSetItem(int slot, int setId) {
        return slot + "|3|0|0|0|0|0|0|0|0|0|0|0|0|Set test|" + setId + "|" + setId;
    }


    private static void verifiesSpecializationAndTalentModifiers() {
        DesktopCharacterSystems character = new DesktopCharacterSystems();
        require(character.chooseHero(1), "Mage class selection failed");
        require(character.chooseSpecialization(0), "Cinder Mage specialization selection failed");
        character.grantTalentPoints(1);
        require(character.upgradeTalent(0, 2), "First offense talent purchase failed");
        float[] mage = character.modifiers();
        require(Math.abs(mage[DesktopCharacterSystems.MOD_DAMAGE] - 24f) < 0.001f,
                "Specialization and Brutality talent damage did not stack");
        require(Math.abs(mage[DesktopCharacterSystems.MOD_SKILL] - 25f) < 0.001f
                        && Math.abs(mage[DesktopCharacterSystems.MOD_CRIT] - 5f) < 0.001f,
                "Mage specialization skill or critical modifiers failed");
        require(!character.upgradeTalent(0, 2),
                "Talent was upgraded without an unspent talent point");

        DesktopLootSystem loot = new DesktopLootSystem();
        DesktopLootSystem.Stats mageStats = loot.stats(1, 2, 120f, mage);
        require(Math.abs(mageStats.damagePercent - 24f) < 0.001f
                        && Math.abs(mageStats.skillPower - 1.25f) < 0.001f
                        && Math.abs(mageStats.crit - 5f) < 0.001f,
                "Specialization modifiers were not applied to combat stats");
        require(character.chooseSpecialization(1), "Stormweaver specialization selection failed");
        require(Math.abs(loot.stats(1, 2, 120f, character.modifiers()).resourceGain - 40f) < 0.001f,
                "Stormweaver resource regeneration modifier failed");

        require(character.chooseHero(2), "Ranger class selection failed");
        require(character.chooseSpecialization(2), "Beastbond specialization selection failed");
        float[] ranger = character.modifiers();
        require(Math.abs(ranger[DesktopCharacterSystems.MOD_COMPANION] - 60f) < 0.001f
                        && Math.abs(ranger[DesktopCharacterSystems.MOD_XP] - 10f) < 0.001f,
                "Beastbond companion or experience modifiers failed");
    }


    private static void verifiesHeroSpriteAtlas() throws Exception {
        try (java.io.InputStream in = DesktopActorRenderer.class.getResourceAsStream("/sprites/hero_knight.png")) {
            if (in == null) throw new AssertionError("Shared hero sprite atlas is missing from desktop resources");
            BufferedImage atlas = ImageIO.read(in);
            if (atlas == null || atlas.getWidth() != 128 || atlas.getHeight() != 128) {
                throw new AssertionError("Hero sprite atlas must be a 4x4 sheet of 32px frames");
            }
            if ((atlas.getRGB(0, 0) >>> 24) != 0) {
                throw new AssertionError("Hero sprite atlas background must remain transparent");
            }
        }
    }

    private static void verifiesEnemySpriteAtlas() throws Exception {
        try (java.io.InputStream in = DesktopActorRenderer.class.getResourceAsStream("/sprites/enemy_atlas.png")) {
            if (in == null) throw new AssertionError("Shared enemy sprite atlas is missing from desktop resources");
            BufferedImage atlas = ImageIO.read(in);
            if (atlas == null || atlas.getWidth() != 128 || atlas.getHeight() != 128) {
                throw new AssertionError("Enemy sprite atlas must be a 4x4 sheet of 32px frames");
            }
            if ((atlas.getRGB(0, 0) >>> 24) != 0) {
                throw new AssertionError("Enemy sprite atlas background must remain transparent");
            }
            for (int row = 0; row < 4; row++) {
                boolean visible = false;
                for (int y = row * 32; y < (row + 1) * 32; y++) {
                    for (int x = 0; x < 128; x++) visible |= (atlas.getRGB(x, y) >>> 24) != 0;
                }
                if (!visible) throw new AssertionError("Enemy sprite row " + row + " is empty");
            }
        }
    }

    private static void verifiesAndroidStyleActorRendering() {
        BufferedImage frame = new BufferedImage(640, 480, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = frame.createGraphics();
        try {
            for (int hero = 0; hero < 3; hero++) {
                DesktopActorRenderer.drawHero(g, 100 + hero * 100, 120, hero,
                        1f, 0f, 2.4f, true, 0.6f, false, false, false);
            }
            DesktopActorRenderer.drawNpc(g, 0, 100, 280, 1f);
            DesktopActorRenderer.drawNpc(g, 1, 200, 280, 1f);
            DesktopActorRenderer.drawNpc(g, 2, 300, 280, 1f);
            DesktopActorRenderer.drawNpc(g, 3, 400, 280, 1f);
            for (int type : new int[]{EnemyBrain.MELEE, EnemyBrain.ARCHER,
                    EnemyBrain.BRUTE, EnemyBrain.BOSS}) {
                GameEntities.Enemy enemy = new GameEntities.Enemy();
                enemy.type = type; enemy.x = 100 + type * 100; enemy.y = 390;
                enemy.r = type == EnemyBrain.BOSS ? 40f : (type == EnemyBrain.BRUTE ? 26f : 16f);
                enemy.hp = 75f; enemy.maxHp = 100f; enemy.fx = 1f; enemy.fy = 0f;
                enemy.aggro = true; enemy.elite = type == EnemyBrain.BRUTE;
                enemy.eliteAffix = 1; enemy.bossPhase = 2; enemy.bossWarn = 0.5f;
                DesktopActorRenderer.drawEnemy(g, enemy, 2.4f, 0f, 0f);
            }
        } finally {
            g.dispose();
        }
        int painted = 0;
        for (int y = 0; y < frame.getHeight(); y++)
            for (int x = 0; x < frame.getWidth(); x++)
                if ((frame.getRGB(x, y) >>> 24) != 0) painted++;
        require(painted > 12000, "Android-style hero, enemy and NPC renderer produced too few pixels");
    }

    private static void verifiesWindowsVfxAndLighting() {
        BufferedImage frame = new BufferedImage(640, 480, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = frame.createGraphics();
        try {
            GameEntities.Enemy boss = new GameEntities.Enemy();
            boss.type = EnemyBrain.BOSS;
            boss.x = 340f; boss.y = 230f; boss.r = 40f;
            boss.hp = 500f; boss.maxHp = 750f; boss.bossPhase = 2; boss.aggro = true;
            java.util.List<GameEntities.Enemy> enemies = new java.util.ArrayList<>();
            enemies.add(boss);

            GameEntities.PlayerProjectile friendly = new GameEntities.PlayerProjectile();
            friendly.x = 270f; friendly.y = 230f; friendly.vx = 260f; friendly.vy = 0f;
            friendly.kind = 0;
            java.util.List<GameEntities.PlayerProjectile> playerShots = new java.util.ArrayList<>();
            playerShots.add(friendly);

            GameEntities.Projectile hostile = new GameEntities.Projectile();
            hostile.x = 390f; hostile.y = 250f; hostile.vx = -220f; hostile.vy = 30f;
            java.util.List<GameEntities.Projectile> enemyShots = new java.util.ArrayList<>();
            enemyShots.add(hostile);

            DesktopLootSystem.Drop legendary = new DesktopLootSystem.Drop();
            legendary.kind = 2; legendary.x = 180f; legendary.y = 180f;
            legendary.item = new DesktopLootSystem.Item(); legendary.item.rarity = 3;
            java.util.List<DesktopLootSystem.Drop> drops = new java.util.ArrayList<>();
            drops.add(legendary);

            DesktopVfxRenderer.drawWorld(g, 640, 480, 0f, 0f, 3.2f, true, 5,
                    300f, 260f, enemies, playerShots, enemyShots, drops);
            BufferedImage laterFrame = new BufferedImage(640, 480, BufferedImage.TYPE_INT_ARGB);
            Graphics2D later = laterFrame.createGraphics();
            try {
                DesktopVfxRenderer.drawWorld(later, 640, 480, 0f, 0f, 3.8f, true, 5,
                        300f, 260f, enemies, playerShots, enemyShots, drops);
            } finally {
                later.dispose();
            }
            boolean flameChanged = false;
            for (int y = 245; y < 285 && !flameChanged; y++) {
                for (int x = 245; x < 285; x++) {
                    if (frame.getRGB(x, y) != laterFrame.getRGB(x, y)) {
                        flameChanged = true;
                        break;
                    }
                }
            }
            require(flameChanged, "Emberfall torch flame did not animate between frames");
        } finally {
            g.dispose();
        }
        int painted = 0;
        for (int y = 0; y < frame.getHeight(); y++)
            for (int x = 0; x < frame.getWidth(); x++)
                if ((frame.getRGB(x, y) >>> 24) != 0) painted++;
        require(painted > 5000,
                "Windows VFX renderer did not paint enough lighting, glows, motes and projectile effects");
    }

    private static void verifiesBiomeWeatherAnimates() {
        BufferedImage[] frames = new BufferedImage[4];
        int[] floors = {3, 8, 13, 18};
        for (int biome = 0; biome < frames.length; biome++) {
            frames[biome] = new BufferedImage(360, 220, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = frames[biome].createGraphics();
            try { DesktopVfxRenderer.drawBiomeWeather(g, 360, 220, 1.0f, floors[biome]); }
            finally { g.dispose(); }
        }
        BufferedImage forestLater = new BufferedImage(360, 220, BufferedImage.TYPE_INT_ARGB);
        Graphics2D later = forestLater.createGraphics();
        try { DesktopVfxRenderer.drawBiomeWeather(later, 360, 220, 5.0f, floors[1]); }
        finally { later.dispose(); }
        boolean animated = false;
        for (int y = 0; y < 220; y++) for (int x = 0; x < 360; x++)
            if (frames[1].getRGB(x, y) != forestLater.getRGB(x, y)) animated = true;
        require(animated, "Biome fog and particles should move over time");
        for (int a = 0; a < frames.length; a++) for (int b = a + 1; b < frames.length; b++) {
            boolean differs = false;
            for (int y = 0; y < 220 && !differs; y++)
                for (int x = 0; x < 360; x++)
                    if (frames[a].getRGB(x, y) != frames[b].getRGB(x, y)) { differs = true; break; }
            require(differs, "Biome weather profiles " + a + " and " + b + " must look different");
        }
    }

    private static void verifiesBiomeFloorPropsDiffer() {
        DesktopGraphics graphics = new DesktopGraphics();
        BufferedImage[] images = new BufferedImage[4];
        for (int biome = 0; biome < 4; biome++) {
            images[biome] = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = images[biome].createGraphics();
            try {
                int visible = 0;
                for (int ty = 0; ty < 32 && visible <= 20; ty++) {
                    for (int tx = 0; tx < 32 && visible <= 20; tx++) {
                        graphics.drawBiomeFloorProps(g, tx, ty, 0, 0, 48, biome, 1.2f);
                        visible = 0;
                        for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++)
                            if ((images[biome].getRGB(x, y) >>> 24) != 0) visible++;
                    }
                }
                require(visible > 20, "Biome-specific floor prop was not rendered");
            } finally { g.dispose(); }
        }
        boolean differs = false;
        for (int y = 0; y < 48 && !differs; y++)
            for (int x = 0; x < 48; x++)
                if (images[0].getRGB(x, y) != images[2].getRGB(x, y)) { differs = true; break; }
        require(differs, "Catacomb and frozen floor props should have different materials");
    }

    private static void verifiesBiomeFloorPropsAnimate() {
        DesktopGraphics graphics = new DesktopGraphics();
        boolean animatedIce = false;
        for (int ty = 0; ty < 32 && !animatedIce; ty++) {
            for (int tx = 0; tx < 32 && !animatedIce; tx++) {
                BufferedImage early = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
                BufferedImage late = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
                Graphics2D a = early.createGraphics(), b = late.createGraphics();
                try {
                    graphics.drawBiomeFloorProps(a, tx, ty, 0, 0, 48, 2, 0.4f);
                    graphics.drawBiomeFloorProps(b, tx, ty, 0, 0, 48, 2, 2.8f);
                } finally { a.dispose(); b.dispose(); }
                for (int y = 0; y < 48 && !animatedIce; y++)
                    for (int x = 0; x < 48; x++)
                        if (early.getRGB(x, y) != late.getRGB(x, y)) { animatedIce = true; break; }
            }
        }
        require(animatedIce, "Frozen crystal glints should animate over time");
    }

    private static void verifiesDungeonPortalIsVisible() {
        BufferedImage image = new BufferedImage(120, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try { DesktopGame.drawDungeonPortal(g, 26.5f * 48f - 60f, 24.5f * 48f - 60f, 1.25f); }
        finally { g.dispose(); }
        int visible = 0;
        for (int y = 0; y < 120; y++) for (int x = 0; x < 120; x++)
            if ((image.getRGB(x, y) >>> 24) != 0) visible++;
        require(visible > 250, "Dungeon exit portal did not render a visible animated frame");
    }

    private static void verifiesDungeonArchitectureRelief() {
        DesktopGraphics graphics = new DesktopGraphics();
        BufferedImage image = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            graphics.drawDungeonArchitecture(g, 17, 22, 0, 0, 48, 0);
        } finally { g.dispose(); }
        int visible = 0;
        for (int y = 0; y < 48; y++) for (int x = 0; x < 48; x++)
            if ((image.getRGB(x, y) >>> 24) != 0) visible++;
        require(visible > 80, "Dungeon wall architecture did not render visible relief");
        BufferedImage ice = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        Graphics2D ig = ice.createGraphics();
        try { graphics.drawDungeonArchitecture(ig, 17, 22, 0, 0, 48, 2); }
        finally { ig.dispose(); }
        boolean paletteChanged = false;
        for (int y = 0; y < 48 && !paletteChanged; y++)
            for (int x = 0; x < 48; x++)
                if (image.getRGB(x, y) != ice.getRGB(x, y)) { paletteChanged = true; break; }
        require(paletteChanged, "Dungeon wall relief did not use biome-specific materials");
    }

    private static void verifiesBiomePalettesDiffer() {
        DesktopGraphics graphics = new DesktopGraphics();
        BufferedImage[] frames = new BufferedImage[4];
        byte[] map = new byte[3 * 3];
        java.util.Arrays.fill(map, (byte) 1);
        for (int biome = 0; biome < 4; biome++) {
            frames[biome] = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = frames[biome].createGraphics();
            try {
                graphics.drawTile(g, (byte) 1, false, 1, 1, map, 3, 3, 0, 0, 48, biome);
            } finally { g.dispose(); }
        }
        int first = frames[0].getRGB(24, 24);
        for (int biome = 1; biome < 4; biome++)
            require(frames[biome].getRGB(24, 24) != first,
                    "Dungeon biome " + biome + " reused the catacomb floor palette");
        require(frames[1].getRGB(24, 24) != frames[2].getRGB(24, 24)
                        && frames[2].getRGB(24, 24) != frames[3].getRGB(24, 24),
                "Forest, ice and ash palettes are not visually distinct");
    }

    private static void verifiesDungeonTorchesAnimate() {
        BufferedImage first = new BufferedImage(640, 480, BufferedImage.TYPE_INT_ARGB);
        BufferedImage second = new BufferedImage(640, 480, BufferedImage.TYPE_INT_ARGB);
        java.util.List<GameEntities.Enemy> enemies = new java.util.ArrayList<>();
        java.util.List<GameEntities.PlayerProjectile> friendly = new java.util.ArrayList<>();
        java.util.List<GameEntities.Projectile> hostile = new java.util.ArrayList<>();
        java.util.List<DesktopLootSystem.Drop> drops = new java.util.ArrayList<>();
        Graphics2D a = first.createGraphics(), b = second.createGraphics();
        try {
            DesktopVfxRenderer.drawWorld(a, 640, 480, 600f, 600f, 0.1f, false, 1,
                    900f, 860f, enemies, friendly, hostile, drops);
            DesktopVfxRenderer.drawWorld(b, 640, 480, 600f, 600f, 0.8f, false, 1,
                    900f, 860f, enemies, friendly, hostile, drops);
        } finally { a.dispose(); b.dispose(); }
        boolean changed = false;
        for (int y = 270; y < 360 && !changed; y++)
            for (int x = 270; x < 360; x++)
                if (first.getRGB(x, y) != second.getRGB(x, y)) { changed = true; break; }
        require(changed, "Dungeon brazier flame did not animate between frames");
    }

    private static void verifiesWindowsDamageFeedback() {
        float offsetX = DesktopHitFeedback.cameraOffset(0.18f, 0.25f, 0);
        float offsetY = DesktopHitFeedback.cameraOffset(0.18f, 0.25f, 1);
        require(Math.abs(offsetX) <= 8.001f && Math.abs(offsetY) <= 8.001f,
                "Windows camera shake exceeded its bounded amplitude");
        require(DesktopHitFeedback.cameraOffset(0f, 0.25f, 0) == 0f,
                "Windows camera shake continued after its timer expired");
        BufferedImage frame = new BufferedImage(80, 60, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = frame.createGraphics();
        try {
            DesktopHitFeedback.drawHurtFlash(graphics, 80, 60, 0.18f);
        } finally {
            graphics.dispose();
        }
        int center = frame.getRGB(40, 30);
        require((center >>> 24) > 0 && ((center >> 16) & 0xFF) > ((center >> 8) & 0xFF),
                "Windows damage flash did not render a visible red overlay");
        BufferedImage clear = new BufferedImage(80, 60, BufferedImage.TYPE_INT_ARGB);
        Graphics2D clearGraphics = clear.createGraphics();
        try {
            DesktopHitFeedback.drawHurtFlash(clearGraphics, 80, 60, 0f);
        } finally {
            clearGraphics.dispose();
        }
        require(clear.getRGB(40, 30) == 0,
                "Windows damage overlay remained visible after its timer expired");
    }

    private static void verifiesWindowsFloatingCombatText() {
        DesktopFloatingTextSystem texts = new DesktopFloatingTextSystem();
        texts.add(80f, 60f, "125", 0xFFFFD36A, 19f);
        require(texts.size() == 1, "Floating damage label was not queued");
        BufferedImage frame = new BufferedImage(180, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = frame.createGraphics();
        try {
            texts.draw(graphics, 0f, 0f);
        } finally {
            graphics.dispose();
        }
        int painted = 0;
        for (int y = 0; y < frame.getHeight(); y++)
            for (int x = 0; x < frame.getWidth(); x++)
                if ((frame.getRGB(x, y) >>> 24) != 0) painted++;
        require(painted > 8, "Floating damage label was not visibly rendered");
        texts.update(0.25f);
        require(texts.size() == 1, "Floating damage label expired too early");
        texts.update(1f);
        require(texts.size() == 0, "Expired floating damage label was not removed");
        for (int i = 0; i < 100; i++) texts.add(i, i, "1", 0xFFFFFFFF, 12f);
        require(texts.size() <= 72, "Floating damage labels exceeded their memory bound");
    }

    private static void verifiesAndroidParityResumeVitals() {
        Canvas canvas = new Canvas();
        DesktopInput input = new DesktopInput();
        input.attach(canvas);
        DesktopSaveStore saves = new DesktopSaveStore();
        saves.putBoolean("desktop-campaign-started", true);
        saves.putInt("desktop-campaign-floor", 8);
        saves.putInt("desktop-campaign-level", 3);
        saves.putInt("desktop-campaign-gold", 245);
        saves.putFloat("desktop-campaign-hp", 13f);
        saves.putFloat("desktop-campaign-resource", 76f);

        DesktopGame game = new DesktopGame(input, saves);
        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        game.update(1f / 60f);

        require(game.isPlaying(), "Continue must resume the saved Windows campaign");
        require(Math.abs(game.currentHealth() - game.maximumHealth()) < 0.0001f,
                "Resumed Windows campaign must restore full health like Android");
        require(Math.abs(game.currentResource()) < 0.0001f,
                "Resumed Windows campaign must reset resource like Android");
        require(saves.getInt("desktop-campaign-floor", -1) == 8,
                "Restoring Android-parity vitals must preserve the saved floor");
        require(saves.getInt("desktop-campaign-level", -1) == 3,
                "Restoring Android-parity vitals must preserve the saved level");
        require(saves.getInt("desktop-campaign-gold", -1) == 245,
                "Restoring Android-parity vitals must preserve saved gold");
    }

    private static void verifiesDesktopGameLaunchAndRender() {
        Canvas canvas = new Canvas();
        DesktopInput input = new DesktopInput();
        input.attach(canvas);
        DesktopSaveStore saves = new DesktopSaveStore();
        saves.putBoolean("desktop-campaign-started", false);
        DesktopGame game = new DesktopGame(input, saves);
        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        game.update(1f / 60f);
        require(game.isSelectingHero(), "Fresh Windows campaign must open hero selection before gameplay");
        BufferedImage selection = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
        Graphics2D selectionGraphics = selection.createGraphics();
        try { game.render(selectionGraphics, selection.getWidth(), selection.getHeight()); }
        finally { selectionGraphics.dispose(); }
        int visible = 0;
        for (int y = 0; y < selection.getHeight(); y++) for (int x = 0; x < selection.getWidth(); x++)
            if ((selection.getRGB(x, y) >>> 24) != 0) visible++;
        require(visible > 960 * 540 / 2, "Windows hero selection screen did not render");

        input.keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        game.update(1f / 60f);
        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_2, '2'));
        game.update(1f / 60f);
        require(game.isPlaying(), "Choosing a Windows hero did not start the campaign");
        require(game.selectedHeroClass() == 1, "Windows hero selection did not preserve the chosen mage class");
        require(DesktopGame.initialCampaignResource() == 0f,
                "Fresh Windows campaigns must start with Android's empty resource bar");
        require(Math.abs(game.experienceThreshold() - 60f) < 0.0001f,
                "Fresh Windows campaign must start with Android's 60 XP threshold");
        BufferedImage frame = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = frame.createGraphics();
        try { game.render(graphics, frame.getWidth(), frame.getHeight()); }
        finally { graphics.dispose(); }
    }

    private static void verifiesDesktopInventoryPanelRenders() {
        Canvas canvas = new Canvas();
        DesktopInput input = new DesktopInput();
        input.attach(canvas);
        DesktopSaveStore saves = new DesktopSaveStore();
        saves.putBoolean("desktop-campaign-started", false);
        DesktopGame game = new DesktopGame(input, saves);
        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        game.update(1f / 60f);
        input.keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_ENTER, (char) 10));
        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_1, '1'));
        game.update(1f / 60f);
        input.keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_1, '1'));
        input.keyPressed(new KeyEvent(canvas, KeyEvent.KEY_PRESSED,
                System.currentTimeMillis(), 0, KeyEvent.VK_I, 'I'));
        game.update(1f / 60f);
        BufferedImage frame = new BufferedImage(960, 540, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = frame.createGraphics();
        try { game.render(graphics, frame.getWidth(), frame.getHeight()); }
        finally { graphics.dispose(); }
        input.keyReleased(new KeyEvent(canvas, KeyEvent.KEY_RELEASED,
                System.currentTimeMillis(), 0, KeyEvent.VK_I, 'I'));
    }

    private static void verifiesDesktopCombatParticles() {
        DesktopParticleSystem particles = new DesktopParticleSystem();
        java.util.Random random = new java.util.Random(7L);
        particles.burst(80f, 60f, 0xFFFFAA44, 24, 150f, 4f, random);
        require(particles.size() == 24, "Combat particle burst did not create its particles");
        BufferedImage image = new BufferedImage(160, 120, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = image.createGraphics();
        particles.draw(graphics, 0f, 0f);
        graphics.dispose();
        int painted = 0;
        for (int y = 0; y < image.getHeight(); y++)
            for (int x = 0; x < image.getWidth(); x++)
                if ((image.getRGB(x, y) >>> 24) != 0) painted++;
        require(painted > 24, "Combat particles were not visibly rendered");
        particles.update(1f);
        require(particles.size() == 0, "Expired combat particles were not removed");
    }

    private static void verifiesDistinctBiomeDungeonLayouts() {
        int width = 48, height = 48;
        byte[][] maps = new byte[4][width * height];
        for (int biome = 0; biome < maps.length; biome++) {
            DesktopBiomeMapGenerator.generate(maps[biome], width, height, biome);
            require(maps[biome][24 * width + 24] != 0,
                    "Biome " + biome + " blocked the central spawn/portal hub");
            boolean[] visited = new boolean[width * height];
            int[] queue = new int[width * height];
            int head = 0, tail = 0, start = 24 * width + 24;
            visited[start] = true; queue[tail++] = start;
            while (head < tail) {
                int at = queue[head++], x = at % width, y = at / width;
                int[] next = {x > 0 ? at - 1 : -1, x + 1 < width ? at + 1 : -1,
                        y > 0 ? at - width : -1, y + 1 < height ? at + width : -1};
                for (int n : next) if (n >= 0 && !visited[n] && maps[biome][n] != 0) {
                    visited[n] = true; queue[tail++] = n;
                }
            }
            int walkable = 0;
            for (byte tile : maps[biome]) if (tile != 0) walkable++;
            require(tail == walkable, "Biome " + biome + " contains disconnected walkable rooms");
        }
        for (int a = 0; a < maps.length; a++) for (int b = a + 1; b < maps.length; b++) {
            int differences = 0;
            for (int i = 0; i < maps[a].length; i++) if (maps[a][i] != maps[b][i]) differences++;
            require(differences > 80, "Biome layouts " + a + " and " + b + " are too similar");
        }
    }

    private static void verifiesBiomeTopologyProfiles() {
        int width = 48, height = 48;
        long[] pairDifferences = new long[6];
        int pair = 0;
        for (int a = 0; a < 4; a++) {
            for (int b = a + 1; b < 4; b++) pairDifferences[pair++] = 0L;
        }
        for (long seedIndex = 0; seedIndex < 24; seedIndex++) {
            long seed = 0xA5EEDL + seedIndex * 104729L;
            byte[][] maps = new byte[4][width * height];
            for (int biome = 0; biome < 4; biome++) {
                BiomeMapGenerator.generate(maps[biome], width, height, biome, seed);
                int[][] rooms = BiomeMapGenerator.rooms(width, height, biome, seed);
                verifiesAllSeededRoomsAreConnected(maps[biome], width, height, rooms,
                        "biome topology " + biome + " seed " + seedIndex);
            }
            pair = 0;
            for (int a = 0; a < 4; a++) {
                for (int b = a + 1; b < 4; b++) {
                    int differences = 0;
                    for (int i = 0; i < maps[a].length; i++)
                        if (maps[a][i] != maps[b][i]) differences++;
                    pairDifferences[pair++] += differences;
                }
            }
        }
        for (int i = 0; i < pairDifferences.length; i++) {
            require(pairDifferences[i] > 24L * 80L,
                    "Biome topology profiles " + i + " did not produce sufficiently distinct maps");
        }
    }

    private static void verifiesRandomizedDungeonSeeds() {
        int width = 48, height = 48;
        byte[] first = new byte[width * height], second = new byte[width * height];
        long seedA = 123456789L, seedB = 987654321L;
        BiomeMapGenerator.generate(first, width, height, 0, seedA);
        BiomeMapGenerator.generate(second, width, height, 0, seedB);
        int differences = 0;
        for (int i = 0; i < first.length; i++) if (first[i] != second[i]) differences++;
        require(differences > 100, "Different floor seeds must create visibly different dungeon maps");

        byte[] repeat = new byte[width * height];
        BiomeMapGenerator.generate(repeat, width, height, 0, seedA);
        require(java.util.Arrays.equals(first, repeat),
                "The same floor seed must reproduce an identical layout across platforms");

        int[][] rooms = BiomeMapGenerator.rooms(width, height, 0, seedA);
        require(rooms.length == 5, "Seeded dungeon must expose all five rooms");
        for (int[] room : rooms) {
            int cx = room[0] + room[2] / 2, cy = room[1] + room[3] / 2;
            require(first[cy * width + cx] != 0,
                    "Seeded room coordinates must match walkable areas in the generated map");
        }
        verifiesAllSeededRoomsAreConnected(first, width, height, rooms, "seed A");

        int[][] secondRooms = BiomeMapGenerator.rooms(width, height, 0, seedB);
        verifiesAllSeededRoomsAreConnected(second, width, height, secondRooms, "seed B");

        for (int biome = 0; biome < 4; biome++) {
            for (long seed = 0; seed < 12; seed++) {
                byte[] sample = new byte[width * height];
                BiomeMapGenerator.generate(sample, width, height, biome, seed * 7919L + 31L);
                int[][] sampleRooms = BiomeMapGenerator.rooms(width, height, biome, seed * 7919L + 31L);
                verifiesAllSeededRoomsAreConnected(sample, width, height, sampleRooms,
                        "biome " + biome + " seed " + seed);
            }
        }
    }

    private static void verifiesOrganicDungeonChambers() {
        int width = 48, height = 48;
        for (int biome = 0; biome < 4; biome++) {
            int clippedCorners = 0;
            for (long seed = 0; seed < 24; seed++) {
                long floorSeed = seed * 3571L + 19L;
                byte[] map = new byte[width * height];
                BiomeMapGenerator.generate(map, width, height, biome, floorSeed);
                int[][] rooms = BiomeMapGenerator.rooms(width, height, biome, floorSeed);
                for (int[] room : rooms) {
                    int cx = room[0] + room[2] / 2, cy = room[1] + room[3] / 2;
                    require(map[cy * width + cx] != 0,
                            "Biome-specific chamber shape blocked its room center");
                    int[][] corners = {
                            {room[0], room[1]},
                            {room[0] + room[2] - 1, room[1]},
                            {room[0], room[1] + room[3] - 1},
                            {room[0] + room[2] - 1, room[1] + room[3] - 1}
                    };
                    for (int[] corner : corners)
                        if (map[corner[1] * width + corner[0]] == 0) clippedCorners++;
                }
                verifiesAllSeededRoomsAreConnected(map, width, height, rooms,
                        "organic biome " + biome + " seed " + seed);
            }
            require(clippedCorners > 0,
                    "Biome " + biome + " should generate organically clipped chambers");
        }
    }

    private static void verifiesAllSeededRoomsAreConnected(byte[] map, int width, int height,
                                                             int[][] rooms, String label) {
        boolean[] visited = new boolean[width * height];
        int[] queue = new int[width * height];
        int head = 0, tail = 0;
        int start = (height / 2) * width + width / 2;
        require(map[start] != 0, label + " blocked the central spawn hub");
        visited[start] = true;
        queue[tail++] = start;
        while (head < tail) {
            int at = queue[head++], x = at % width, y = at / width;
            int left = x > 0 ? at - 1 : -1;
            int right = x + 1 < width ? at + 1 : -1;
            int up = y > 0 ? at - width : -1;
            int down = y + 1 < height ? at + width : -1;
            int[] next = {left, right, up, down};
            for (int n : next) {
                if (n >= 0 && !visited[n] && map[n] != 0) {
                    visited[n] = true;
                    queue[tail++] = n;
                }
            }
        }
        for (int i = 0; i < rooms.length; i++) {
            int[] room = rooms[i];
            int cx = room[0] + room[2] / 2, cy = room[1] + room[3] / 2;
            require(visited[cy * width + cx],
                    label + " has an unreachable chamber " + i);
        }
        int walkable = 0;
        for (byte tile : map) if (tile != 0) walkable++;
        require(tail == walkable, label + " contains disconnected walkable floor sections");
    }

    private static void verifiesSharedGeneratorScalesForAndroid() {
        int width = 60, height = 60;
        for (int biome = 0; biome < 4; biome++) {
            byte[] map = new byte[width * height];
            BiomeMapGenerator.generate(map, width, height, biome);
            require(map[30 * width + 30] != 0,
                    "Scaled biome " + biome + " blocked the Android spawn hub");
            int[][] rooms = BiomeMapGenerator.rooms(width, height, biome);
            require(rooms.length == 5, "Scaled biome " + biome + " did not expose five chambers");
            boolean[] visited = new boolean[map.length];
            int[] queue = new int[map.length];
            int head = 0, tail = 0;
            int start = 30 * width + 30;
            visited[start] = true;
            queue[tail++] = start;
            while (head < tail) {
                int at = queue[head++], x = at % width, y = at / width;
                int[] next = {x > 0 ? at - 1 : -1, x + 1 < width ? at + 1 : -1,
                        y > 0 ? at - width : -1, y + 1 < height ? at + width : -1};
                for (int n : next) if (n >= 0 && !visited[n] && map[n] != 0) {
                    visited[n] = true;
                    queue[tail++] = n;
                }
            }
            int walkable = 0;
            for (byte tile : map) if (tile != 0) walkable++;
            require(tail == walkable, "Scaled Android biome " + biome + " has disconnected floor tiles");
        }
    }

    private static void verifiesDesktopDungeonPathfinding() {
        byte[] map = new byte[12 * 12];
        java.util.Arrays.fill(map, (byte) 1);
        for (int y = 1; y < 11; y++) map[y * 12 + 5] = 0;
        java.util.List<java.awt.Point> route = DesktopPathfinder.findPath(
                map, 12, 12, 48f, 2.5f * 48f, 5.5f * 48f, 8.5f * 48f, 5.5f * 48f);
        require(!route.isEmpty(), "Right-click navigation failed to find a route around a wall");
        java.awt.Point last = route.get(route.size() - 1);
        require(last.x == 8 && last.y == 5, "Right-click route did not end at the requested floor tile");
        for (java.awt.Point step : route)
            require(map[step.y * 12 + step.x] != 0, "Right-click route crossed a solid wall tile");
    }


    private static void verifiesProceduralCharacterForge() {
        CharacterForge.Appearance first = CharacterForge.generate(123456789L,
                CharacterForge.WARRIOR, CharacterForge.LEGENDARY);
        CharacterForge.Appearance repeat = CharacterForge.generate(123456789L,
                CharacterForge.WARRIOR, CharacterForge.LEGENDARY);
        require(first.signature() == repeat.signature(),
                "The same character seed must produce the same appearance");
        require(first.glowLevel == 2 && first.ornamentLevel >= 7,
                "Legendary characters must receive high-tier visual features");
        require(first.shoulderWidth >= 1.02f,
                "Warrior silhouettes must retain broad shoulders");

        boolean[] signatures = new boolean[128];
        int distinct = 0;
        for (int i = 0; i < signatures.length; i++) {
            long signature = CharacterForge.generate(i * 7919L,
                    i % CharacterForge.ARCHETYPES, i % 4).signature();
            int slot = (int) Math.floorMod(signature, signatures.length);
            if (!signatures[slot]) { signatures[slot] = true; distinct++; }
        }
        require(distinct >= 70,
                "Procedural character seeds must produce a broad range of designs");

        for (int archetype = 0; archetype < CharacterForge.ARCHETYPES; archetype++) {
            for (int rarity = CharacterForge.COMMON; rarity <= CharacterForge.LEGENDARY; rarity++) {
                CharacterForge.Appearance appearance =
                        CharacterForge.generate(archetype * 100L + rarity, archetype, rarity);
                require(appearance.archetype == archetype && appearance.rarity == rarity,
                        "Generated character lost its requested archetype or rarity");
                require(appearance.height >= .91f && appearance.height <= 1.10f,
                        "Generated body proportions must stay within safe render bounds");
                require(appearance.hairStyle >= CharacterForge.HAIR_SHORT
                                && appearance.hairStyle <= CharacterForge.HAIR_HELMET,
                        "Generated hair or headgear style is outside the supported range");
                require(appearance.glowLevel == (rarity >= CharacterForge.EPIC
                                ? rarity == CharacterForge.LEGENDARY ? 2 : 1 : 0),
                        "Rarity glow does not match the requested tier");
            }
        }
    }


    private static void verifiesEquipmentAppearanceSeed() {
        long base = 0x415348454E123456L;
        int[] emptyKeys = new int[6], emptyRarities = new int[6];
        int[] equippedKeys = {0x12345678, 0, 0, 0, 0, 0};
        int[] equippedRarities = {CharacterForge.LEGENDARY, 0, 0, 0, 0, 0};
        long empty = CharacterForge.equipmentSeed(base, emptyKeys, emptyRarities);
        long equipped = CharacterForge.equipmentSeed(base, equippedKeys, equippedRarities);
        long repeated = CharacterForge.equipmentSeed(base, equippedKeys, equippedRarities);
        require(empty == base, "Empty equipment must preserve the original appearance seed");
        require(equipped != empty, "Equipping an item must change the appearance seed");
        require(equipped == repeated, "The same equipment must generate a stable appearance seed");
        int[] changedItem = {0x12345679, 0, 0, 0, 0, 0};
        require(CharacterForge.equipmentSeed(base, changedItem, equippedRarities) != equipped,
                "Changing the equipped item must change the appearance seed");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void verifiesPortableSaveCodec() {
        java.util.Map<String, String> original = new java.util.LinkedHashMap<String, String>();
        original.put("hero", "2");
        original.put("floor", "17");
        original.put("item.0", "weapon|legendary|name with spaces");
        original.put("quest", "лес\nи лёд");
        String encoded = com.ashencrusade.core.PortableSaveCodec.encode(original);
        java.util.Map<String, String> decoded = com.ashencrusade.core.PortableSaveCodec.decode(encoded);
        require(original.equals(decoded), "Portable save values did not round-trip");
        require(encoded.equals(com.ashencrusade.core.PortableSaveCodec.encode(decoded)),
                "Portable save encoding is not deterministic");

        boolean checksumRejected = false;
        try {
            int firstEntry = encoded.indexOf('\n') + 1;
            char replacement = encoded.charAt(firstEntry) == '0' ? '1' : '0';
            String corrupted = encoded.substring(0, firstEntry) + replacement + encoded.substring(firstEntry + 1);
            com.ashencrusade.core.PortableSaveCodec.decode(corrupted);
        } catch (IllegalArgumentException expected) {
            checksumRejected = true;
        }
        require(checksumRejected, "Portable save accepted data with a broken checksum");

        boolean unsupportedRejected = false;
        try {
            com.ashencrusade.core.PortableSaveCodec.decode("ASHEN-CRUSADE-SAVE\\t99\\nCRC32\\t00000000");
        } catch (IllegalArgumentException expected) {
            unsupportedRejected = true;
        }
        require(unsupportedRejected, "Portable save accepted an unsupported version");
    }

}
