package com.ashencrusade.desktop;

import com.ashencrusade.core.BossBrain;
import com.ashencrusade.core.BiomeMapGenerator;
import com.ashencrusade.core.EnemyBrain;
import com.ashencrusade.core.GameCombat;
import com.ashencrusade.core.GameEntities;
import com.ashencrusade.core.GameMath;
import com.ashencrusade.core.ProjectileMotion;
import com.ashencrusade.core.TileMapCollision;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Arc2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * Playable Java2D desktop front end. Gameplay decisions and math are shared
 * with the Android build through the core module.
 */
public final class DesktopGame implements DesktopGameLoop.Game {
    private static final int MAP_W = 48, MAP_H = 48;
    private static final float TILE = 48f, PLAYER_R = 14f;
    private static final float[] CLASS_HP = {130f, 90f, 100f};
    private static final float[] CLASS_DAMAGE = {10f, 12f, 9f};
    private static final float[] CLASS_SPEED = {200f, 192f, 215f};
    static final float BOSS_BASE_HP = 750f, BOSS_RADIUS = 40f;
    private static final byte FLOOR = 1, WALL = 0, ROCK = 3;

    private final DesktopGraphics graphics = new DesktopGraphics();
    private final DesktopInput input;
    private final DesktopSaveStore saves;
    private final Random random = new Random();
    private final byte[] map = new byte[MAP_W * MAP_H];
    private final boolean[] seen = new boolean[MAP_W * MAP_H];
    private int[][] dungeonRooms = new int[0][4];
    private float stairsX = -1000f, stairsY = -1000f, townChannel;
    private boolean bossFloor, stairsActive, floorClearAnnounced;
    private final List<GameEntities.Enemy> enemies = new ArrayList<>();
    private final DesktopParticleSystem particles = new DesktopParticleSystem();
    private final DesktopFloatingTextSystem floatingTexts = new DesktopFloatingTextSystem();
    private final List<Point> movePath = new ArrayList<>();
    private int movePathIndex;
    private int heldMouseTargetX = -1, heldMouseTargetY = -1;
    private int lastMoveMouseX = Integer.MIN_VALUE, lastMoveMouseY = Integer.MIN_VALUE;
    private DesktopAudio audio;
    private final List<GameEntities.PlayerProjectile> playerShots = new ArrayList<>();
    private final List<GameEntities.Projectile> enemyShots = new ArrayList<>();

    private int width = 1280, height = 720;
    private int state; // 0 title, 1 playing, 2 game over, 3 paused, 4 hero selection
    private int previousClassKey;
    private int floor = 1, level = 1, kills, potions = 3, gold;
    private long characterAppearanceSeed;
    private float xp, nextXp = INITIAL_XP_THRESHOLD, deathTimer;
    static final float INITIAL_XP_THRESHOLD = 60f;
    private final DesktopProgression progression = new DesktopProgression();
    private final DesktopCharacterSystems character = new DesktopCharacterSystems();
    private final DesktopLootSystem loot = new DesktopLootSystem();
    private final DesktopCompanionSystem companion = new DesktopCompanionSystem();
    private int previousCompanionKey, previousSpecializationChoice, previousHeroChoice;
    private boolean previousK;
    private int previousEquipKey, selectedGearSlot, bagPage, previousBagPageKey, selectedBagSlot = -1;
    private boolean previousDeleteItem, previousUnequipItem, previousEquipSelected;
    private int selectedPortalFloor = 1;
    private boolean previousPortalLeft, previousPortalRight, previousPortalConfirm;
    private boolean previousU, previousR, previousJ, previousM, previousZ, previousX, previousV, previousB;
    private int characterPanel;
    private boolean inTown;
    private int townNpcPanel = -1;
    private int storyPage;
    private boolean previousInteract, previousSpecialization, previousHero;
    private float playerX = MAP_W * TILE * 0.5f, playerY = MAP_H * TILE * 0.5f;
    private float hp = 120f, maxHp = 120f, resource = 100f, maxResource = 100f;
    private float attackCooldown, skillCooldown, dashCooldown, healCooldown;
    private float dashTime, dashDx, dashDy, dashSpeed, dashDamageMultiplier;
    private int dashCount;
    private float invulnerable, hitFlash, hurtFlash, shakeTimer, waveBanner = 2.5f, elapsed;
    private boolean previousMouse, previousRightMouse, previousQ, previousE, previousP, previousRSkill, previousEnter, previousEscape, previousC, previousInventory, previousTalent, previousMute, previousTownPortal, previousNewGame;
    private float aimX = 1f, aimY, heroFacingX = 1f, heroFacingY, attackAnimTimer;
    private boolean heroWalking;
    private String banner = "ПЕПЕЛЬНЫЕ КАТАКОМБЫ";

    public DesktopGame(DesktopInput input, DesktopSaveStore saves) {
        this.input = input;
        this.saves = saves;
        characterAppearanceSeed = saves.getLong("desktop-character-appearance-seed", 0L);
        if (characterAppearanceSeed == 0L) characterAppearanceSeed = random.nextLong();
        progression.load(saves);
        character.load(saves);
        loot.load(saves);
        companion.load(saves);
        generateMap();
        spawnWave();
    }

    public boolean isPlaying() { return state == 1; }
    boolean isSelectingHero() { return state == 4; }
    int selectedHeroClass() { return character.heroClass(); }
    float experienceThreshold() { return nextXp; }
    float currentHealth() { return hp; }
    float maximumHealth() { return maxHp; }
    float currentResource() { return resource; }
    void setAudio(DesktopAudio audio) {
        this.audio = audio;
        if (audio != null) { audio.setTown(inTown); audio.setBiome(progression.biomeId(floor)); audio.setMuted(saves.getBoolean("desktop-audio-muted", false)); }
    }
    void closeAudio() { if (audio != null) audio.close(); }

    @Override public void update(float dt) {
        elapsed += dt;
        if (audio != null) { audio.setTown(inTown); audio.setBiome(progression.biomeId(floor)); }
        particles.update(dt);
        floatingTexts.update(dt);
        if (state == 2) deathTimer += dt;
        width = Math.max(1, inputWidth());
        height = Math.max(1, inputHeight());

        boolean mouse = input.isMouseDown(1);
        boolean rightMouse = input.isMouseDown(3);
        boolean q = input.isKeyDown(java.awt.event.KeyEvent.VK_Q);
        boolean e = input.isKeyDown(java.awt.event.KeyEvent.VK_E);
        boolean p = input.isKeyDown(java.awt.event.KeyEvent.VK_P);
        boolean rSkill = input.isKeyDown(java.awt.event.KeyEvent.VK_R);
        boolean enter = input.isKeyDown(java.awt.event.KeyEvent.VK_ENTER);
        boolean escape = input.isKeyDown(java.awt.event.KeyEvent.VK_ESCAPE);
        boolean claim = input.isKeyDown(java.awt.event.KeyEvent.VK_C);
        boolean inventoryKey = input.isKeyDown(java.awt.event.KeyEvent.VK_I);
        boolean talentKey = input.isKeyDown(java.awt.event.KeyEvent.VK_T);
        boolean companionKey = input.isKeyDown(java.awt.event.KeyEvent.VK_K);
        boolean interact = input.isKeyDown(java.awt.event.KeyEvent.VK_F);
        boolean specializationKey = input.isKeyDown(java.awt.event.KeyEvent.VK_S);
        boolean heroKey = input.isKeyDown(java.awt.event.KeyEvent.VK_H);
        boolean muteKey = input.isKeyDown(java.awt.event.KeyEvent.VK_F10);
        boolean townPortalKey = input.isKeyDown(java.awt.event.KeyEvent.VK_G);
        if (muteKey && !previousMute) toggleAudio();
        previousMute = muteKey;
        boolean portalLeft = input.isKeyDown(java.awt.event.KeyEvent.VK_LEFT) || input.isKeyDown(java.awt.event.KeyEvent.VK_A);
        boolean portalRight = input.isKeyDown(java.awt.event.KeyEvent.VK_RIGHT) || input.isKeyDown(java.awt.event.KeyEvent.VK_D);

        boolean hudAction = state == 1 && characterPanel == 0 && mouse && !previousMouse
                && handleHudClick(input.mouseX(), input.mouseY());
        boolean newGameKey = input.isKeyDown(java.awt.event.KeyEvent.VK_N);
        if (state == 0) {
            if (newGameKey && !previousNewGame) {
                state = 4;
            } else if (enter && !previousEnter) {
                if (saves.getBoolean("desktop-campaign-started", false)) startGame(true, -1);
                else state = 4;
            } else if (mouse && !previousMouse) {
                int centerY = height / 2;
                if (saves.getBoolean("desktop-campaign-started", false)) {
                    if (input.mouseY() >= centerY + 18 && input.mouseY() <= centerY + 62)
                        startGame(true, -1);
                    else if (input.mouseY() >= centerY + 70 && input.mouseY() <= centerY + 114)
                        state = 4;
                } else {
                    state = 4;
                }
            }
        } else if (state == 4) {
            int classKey = input.isKeyDown(java.awt.event.KeyEvent.VK_1) ? 1
                    : (input.isKeyDown(java.awt.event.KeyEvent.VK_2) ? 2
                    : (input.isKeyDown(java.awt.event.KeyEvent.VK_3) ? 3 : 0));
            if (classKey != 0 && classKey != previousClassKey) startGame(false, classKey - 1);
            else if (mouse && !previousMouse) {
                int selected = heroCardAt(input.mouseX(), input.mouseY());
                if (selected >= 0) startGame(false, selected);
            } else if (escape && !previousEscape) {
                state = 0;
            }
            previousClassKey = classKey;
        } else if (state == 2) {
            if (deathTimer >= 1.2f && ((enter && !previousEnter) || (mouse && !previousMouse))) returnToTownAfterDeath();
        } else if (escape && !previousEscape) {
            if (characterPanel != 0) { characterPanel = 0; townNpcPanel = -1; }
            else state = state == 1 ? 3 : (state == 3 ? 1 : state);
        } else if (state == 3) {
            if (mouse && !previousMouse) handlePauseClick(input.mouseX(), input.mouseY());
        } else if (state == 1) {
            if (inventoryKey && !previousInventory) {
                if (characterPanel == 1) { characterPanel = 0; townNpcPanel = -1; selectedBagSlot = -1; }
                else { characterPanel = 1; }
            }
            if (talentKey && !previousTalent) characterPanel = characterPanel == 2 ? 0 : 2;
            if (companionKey && !previousK) characterPanel = characterPanel == 3 ? 0 : 3;
            if (specializationKey && !previousSpecialization && inTown)
                characterPanel = characterPanel == 5 ? 0 : 5;
            if (heroKey && !previousHero && inTown)
                characterPanel = characterPanel == 6 ? 0 : 6;
            if (characterPanel == 0) {
                if (rightMouse) {
                    int mouseX = input.mouseX(), mouseY = input.mouseY();
                    if (shouldRefreshMoveTarget(previousRightMouse, mouseX, mouseY,
                            lastMoveMouseX, lastMoveMouseY)) updateMoveTargetFromHeldMouse();
                } else {
                    heldMouseTargetX = -1; heldMouseTargetY = -1;
                    lastMoveMouseX = Integer.MIN_VALUE; lastMoveMouseY = Integer.MIN_VALUE;
                    movePath.clear(); movePathIndex = 0;
                }
                updatePlaying(dt, mouse && !hudAction, q && !previousQ, e && !previousE,
                    rSkill && !previousRSkill, p && !previousP, interact && !previousInteract,
                    townPortalKey && !previousTownPortal);
            } else if (characterPanel == 4) {
                if (interact && !previousInteract) storyPage = (storyPage + 1) % 4;
            } else if (characterPanel == 5) {
                updateSpecializationHotkeys();
                if (mouse && !previousMouse) handleCharacterPanelClick(input.mouseX(), input.mouseY());
            } else if (characterPanel == 6) {
                updateHeroHotkeys();
                if (mouse && !previousMouse) handleCharacterPanelClick(input.mouseX(), input.mouseY());
            } else if (characterPanel == 8) {
                updatePortalSelection(portalLeft, portalRight, enter);
                if (mouse && !previousMouse) handleCharacterPanelClick(input.mouseX(), input.mouseY());
            } else if (mouse && !previousMouse) handleCharacterPanelClick(input.mouseX(), input.mouseY());
            if (claim && !previousC) characterPanel = characterPanel == 7 ? 0 : 7;
            if (characterPanel == 1) { updateEquipmentHotkeys(); updateSmithJewelerHotkeys(); }
            if (characterPanel == 3) updateCompanionPanelHotkeys();
        }

        previousNewGame = newGameKey;
        previousMouse = mouse;
        previousRightMouse = rightMouse;
        previousQ = q;
        previousE = e;
        previousP = p;
        previousRSkill = rSkill;
        previousEnter = enter;
        previousEscape = escape;
        previousC = claim;
        previousInventory = inventoryKey;
        previousTalent = talentKey;
        previousK = companionKey;
        previousInteract = interact;
        previousSpecialization = specializationKey;
        previousHero = heroKey;
        previousPortalLeft = portalLeft;
        previousPortalRight = portalRight;
        previousPortalConfirm = enter;
        previousTownPortal = townPortalKey;
    }

    // DesktopGameLoop deliberately keeps the callback small; actual dimensions are
    // updated by render and used on the next simulation tick.
    private int inputWidth() { return width; }
    private int inputHeight() { return height; }

    static float initialCampaignResource() { return 0f; }

    private void startGame(boolean resume, int selectedHero) {
        if (resume) {
            floor = Math.max(1, saves.getInt("desktop-campaign-floor", 1));
            level = Math.max(1, saves.getInt("desktop-campaign-level", 1));
            xp = Math.max(0f, saves.getFloat("desktop-campaign-xp", 0f));
            nextXp = Math.max(INITIAL_XP_THRESHOLD,
                    saves.getFloat("desktop-campaign-next-xp", INITIAL_XP_THRESHOLD));
            kills = Math.max(0, saves.getInt("desktop-campaign-kills", 0));
            gold = Math.max(0, saves.getInt("desktop-campaign-gold", 0));
            potions = Math.max(0, saves.getInt("desktop-campaign-potions", 3));
            maxHp = 120f + (level - 1) * 12f;
            hp = Math.min(maxHp, Math.max(1f, saves.getFloat("desktop-campaign-hp", maxHp)));
            resource = Math.max(0f, Math.min(maxResource, saves.getFloat("desktop-campaign-resource", maxResource)));
            progression.load(saves);
            character.load(saves);
            loot.load(saves);
            companion.load(saves);
        } else {
            characterAppearanceSeed = random.nextLong();
            floor = 1; level = 1; xp = 0; nextXp = INITIAL_XP_THRESHOLD; kills = 0; potions = 3; gold = 0;
            maxHp = 120; hp = maxHp; resource = initialCampaignResource();
            progression.reset();
            character.reset();
            character.chooseHero(Math.max(0, Math.min(DesktopCharacterSystems.HERO_COUNT - 1, selectedHero)));
            loot.reset();
            companion.reset();
        }
        recalculateGearStats();
        // Android restores a resumed campaign at full health with an empty resource bar.
        if (resume) { hp = maxHp; resource = 0f; }
        if (audio != null) audio.play(DesktopAudio.LEVEL);
        attackCooldown = skillCooldown = dashCooldown = healCooldown = dashTime = 0f;
        playerX = MAP_W * TILE * 0.5f; playerY = MAP_H * TILE * 0.5f;
        playerShots.clear(); enemyShots.clear(); enemies.clear();
        generateTown();
        state = 1;
        characterPanel = 0;
        banner = "EMBERFALL — ГОРОД-УБЕЖИЩЕ";
        waveBanner = 2.5f;
        saveCampaign();
    }

    private void generateMap() {
        long floorSeed = random.nextLong();
        BiomeMapGenerator.generate(map, MAP_W, MAP_H, progression.biomeId(floor), floorSeed);
        java.util.Arrays.fill(seen, false);
        townChannel = 0f;
        dungeonRooms = BiomeMapGenerator.rooms(MAP_W, MAP_H, progression.biomeId(floor), floorSeed);
        int[] first = dungeonRooms[0], last = dungeonRooms[dungeonRooms.length - 1];
        playerX = (first[0] + first[2] * 0.5f) * TILE;
        playerY = (first[1] + first[3] * 0.5f) * TILE;
        companion.place(playerX, playerY);
        stairsX = (last[0] + 1 + random.nextInt(Math.max(1, last[2] - 2)) + 0.5f) * TILE;
        stairsY = (last[1] + 1 + random.nextInt(Math.max(1, last[3] - 2)) + 0.5f) * TILE;
        // Every exit is guarded. The portal unlocks only after its guardian is defeated.
        bossFloor = true;
        stairsActive = false;
        floorClearAnnounced = false;
    }

    private void carveRoom(int left, int top, int right, int bottom) {
        for (int y = top; y <= bottom; y++)
            for (int x = left; x <= right; x++) map[y * MAP_W + x] = FLOOR;
    }

    private void carveCorridor(int x1, int y1, int x2, int y2) {
        int dx = Integer.compare(x2, x1), dy = Integer.compare(y2, y1);
        int x = x1, y = y1;
        while (true) {
            for (int oy = 0; oy < 2; oy++) for (int ox = 0; ox < 2; ox++)
                if (x + ox > 0 && x + ox < MAP_W - 1 && y + oy > 0 && y + oy < MAP_H - 1)
                    map[(y + oy) * MAP_W + x + ox] = FLOOR;
            if (x == x2 && y == y2) break;
            if (x != x2) x += dx;
            else if (y != y2) y += dy;
        }
    }

    private void addPillar(int x, int y) {
        map[y * MAP_W + x] = WALL;
        map[y * MAP_W + x + 1] = WALL;
        map[(y + 1) * MAP_W + x] = WALL;
        map[(y + 1) * MAP_W + x + 1] = WALL;
    }

    static int roomEnemyCount(int floor,int randomRoll) {
        return Math.min(8, 3 + Math.max(1,floor) / 3 + Math.max(0,Math.min(2,randomRoll)));
    }

    static int roomEnemyType(int biome,int floor,float roll) {
        if (biome == 0) {
            if (floor >= 3 && roll < 0.18f) return EnemyBrain.BRUTE;
            if (floor >= 2 && roll < 0.45f) return EnemyBrain.ARCHER;
        } else if (biome == 1) {
            if (roll < 0.24f) return EnemyBrain.ARCHER;
            if (roll < 0.43f) return EnemyBrain.BRUTE;
        } else if (biome == 2) {
            if (roll < 0.32f) return EnemyBrain.BRUTE;
            if (roll < 0.52f) return EnemyBrain.ARCHER;
        } else {
            if (roll < 0.38f) return EnemyBrain.BRUTE;
            if (roll < 0.68f) return EnemyBrain.ARCHER;
        }
        return EnemyBrain.MELEE;
    }

    private void spawnEnemyInRoom(int type,int[] room) {
        int rx=Math.max(1,room[2]-2), ry=Math.max(1,room[3]-2);
        float x=(room[0]+1+random.nextInt(rx))*TILE+TILE*0.5f;
        float y=(room[1]+1+random.nextInt(ry))*TILE+TILE*0.5f;
        spawnEnemyAt(type,false,x,y);
    }

    private float[] findBossSpawn(int[] room) {
        float minPortalDistance = BOSS_RADIUS + 24f;
        float minDistanceSq = minPortalDistance * minPortalDistance;
        float bestX = Float.NaN, bestY = Float.NaN;
        float bestDistanceSq = Float.POSITIVE_INFINITY;
        float fallbackX = Float.NaN, fallbackY = Float.NaN;
        float fallbackDistanceSq = -1f;
        for (int ty = room[1] + 1; ty < room[1] + room[3] - 1; ty++) {
            for (int tx = room[0] + 1; tx < room[0] + room[2] - 1; tx++) {
                float x = (tx + 0.5f) * TILE;
                float y = (ty + 0.5f) * TILE;
                if (isBlocked(x, y, BOSS_RADIUS)) continue;
                float dx = x - stairsX, dy = y - stairsY;
                float distanceSq = dx * dx + dy * dy;
                if (distanceSq > fallbackDistanceSq) {
                    fallbackDistanceSq = distanceSq;
                    fallbackX = x;
                    fallbackY = y;
                }
                if (distanceSq >= minDistanceSq && distanceSq < bestDistanceSq) {
                    bestDistanceSq = distanceSq;
                    bestX = x;
                    bestY = y;
                }
            }
        }
        if (!Float.isNaN(bestX)) return new float[]{bestX, bestY};
        if (!Float.isNaN(fallbackX)) return new float[]{fallbackX, fallbackY};
        return new float[]{stairsX, stairsY};
    }

    private void spawnWave() {
        enemies.clear();
        loot.clearFloorDrops();
        int biome=progression.biomeId(floor);
        float scale=1f+(floor-1)*0.25f;
        for(int roomIndex=1;roomIndex<dungeonRooms.length;roomIndex++) {
            int[] room=dungeonRooms[roomIndex];
            boolean lastRoom=roomIndex==dungeonRooms.length-1;
            if(lastRoom && bossFloor) {
                if(audio!=null)audio.play(DesktopAudio.BOSS);
                float[] bossSpawn=findBossSpawn(room);
                spawnEnemyAt(EnemyBrain.BOSS,true,bossSpawn[0],bossSpawn[1]);
                for(int i=0;i<4;i++)spawnEnemyInRoom(EnemyBrain.MELEE,room);
                continue;
            }
            int count=roomEnemyCount(floor,random.nextInt(3));
            for(int i=0;i<count;i++)spawnEnemyInRoom(roomEnemyType(biome,floor,random.nextFloat()),room);
            for(int i=0;i<2;i++) {
                float x=(room[0]+1+random.nextInt(Math.max(1,room[2]-2)))*TILE+TILE*0.5f;
                float y=(room[1]+1+random.nextInt(Math.max(1,room[3]-2)))*TILE+TILE*0.5f;
                loot.dropGold(x,y,(4+random.nextInt(5))*scale);
            }
        }
        if (dungeonRooms.length > 2) {
            int[] treasureRoom = dungeonRooms[2];
            float chestX = (treasureRoom[0] + treasureRoom[2] * 0.5f) * TILE;
            float chestY = (treasureRoom[1] + treasureRoom[3] * 0.5f) * TILE;
            loot.dropTreasureChest(chestX, chestY, floor, character.heroClass());
        }
        loot.dropHealthOrb(playerX+90f,playerY);
        banner=bossFloor?"БОСС: СТРАЖ ПЕПЛА":"ВОЛНА ВРАГОВ";
        waveBanner=2.2f;
    }

    private void spawnEnemy(int type, boolean boss) {
        float x, y;
        int tries = 0;
        do {
            x = (2 + random.nextInt(MAP_W - 4) + 0.5f) * TILE;
            y = (2 + random.nextInt(MAP_H - 4) + 0.5f) * TILE;
            tries++;
        } while (tries < 100 && (isBlocked(x, y, 18f)
                || GameMath.distanceSquared(x, y, playerX, playerY) < 420f * 420f));
        spawnEnemyAt(type, boss, x, y);
    }

    private void spawnEnemyAt(int type, boolean boss, float x, float y) {
        GameEntities.Enemy enemy = new GameEntities.Enemy();
        enemy.type = type; enemy.x = x; enemy.y = y;
        enemy.r = boss ? BOSS_RADIUS : (type == EnemyBrain.BRUTE ? 26f
                : (type == EnemyBrain.ARCHER ? 14f : 16f));
        enemy.maxHp = enemy.hp = (boss ? BOSS_BASE_HP : (type == EnemyBrain.BRUTE ? 150f
                : (type == EnemyBrain.ARCHER ? 28f : 40f))) * (1f + (floor - 1) * 0.25f);
        enemy.speed = boss ? 85f : (type == EnemyBrain.BRUTE ? 68f
                : (type == EnemyBrain.ARCHER ? 95f : 105f));
        enemy.dmg = (boss ? 32f : (type == EnemyBrain.BRUTE ? 22f
                : (type == EnemyBrain.ARCHER ? 11f : 9f))) * (1f + (floor - 1) * 0.25f);
        enemy.xp = boss ? 250f : (type == EnemyBrain.BRUTE ? 35f
                : (type == EnemyBrain.ARCHER ? 16f : 12f));
        enemy.atkCd = 0.8f + random.nextFloat();
        if (!boss && floor >= 3 && random.nextFloat() < 0.10f) {
            enemy.elite = true;
            enemy.eliteAffix = random.nextInt(3);
            if (enemy.eliteAffix == 0) { enemy.maxHp *= 1.75f; enemy.dmg *= 1.12f; }
            else if (enemy.eliteAffix == 1) { enemy.speed *= 1.38f; enemy.dmg *= 1.18f; }
            else { enemy.maxHp *= 1.30f; enemy.dmg *= 1.45f; }
            enemy.hp = enemy.maxHp;
        }
        enemies.add(enemy);
    }

    private void updatePlaying(float dt, boolean fire, boolean skill, boolean dash, boolean healSkill, boolean potion, boolean interact, boolean townPortal) {
        attackCooldown = Math.max(0f, attackCooldown - dt);
        skillCooldown = Math.max(0f, skillCooldown - dt);
        dashCooldown = Math.max(0f, dashCooldown - dt);
        healCooldown = Math.max(0f, healCooldown - dt);
        invulnerable = Math.max(0f, invulnerable - dt);
        hitFlash = Math.max(0f, hitFlash - dt);
        hurtFlash = Math.max(0f, hurtFlash - dt);
        shakeTimer = Math.max(0f, shakeTimer - dt);
        waveBanner = Math.max(0f, waveBanner - dt);
        attackAnimTimer = Math.max(0f, attackAnimTimer - dt);
        if (townPortal && inTown) { banner = "ТЫ УЖЕ В ГОРОДЕ"; waveBanner = 1.2f; }
        else if (townPortal && townChannel <= 0f) {
            townChannel = 2.5f; banner = "ОТКРЫВАЕТСЯ ПОРТАЛ В ГОРОД"; waveBanner = 1.5f;
            if (audio != null) audio.play(DesktopAudio.POTION);
        }
        if (townChannel > 0f) {
            townChannel = Math.max(0f, townChannel - dt);
            if (townChannel <= 0f) {
                generateTown(); banner = "ВОЗВРАЩЕНИЕ В EMBERFALL"; waveBanner = 2f;
                if (audio != null) audio.play(DesktopAudio.STAIRS);
                saveCampaign(); return;
            }
        }

        float dx = (down(java.awt.event.KeyEvent.VK_D, java.awt.event.KeyEvent.VK_RIGHT) ? 1f : 0f)
                - (down(java.awt.event.KeyEvent.VK_A, java.awt.event.KeyEvent.VK_LEFT) ? 1f : 0f);
        float dy = (down(java.awt.event.KeyEvent.VK_S, java.awt.event.KeyEvent.VK_DOWN) ? 1f : 0f)
                - (down(java.awt.event.KeyEvent.VK_W, java.awt.event.KeyEvent.VK_UP) ? 1f : 0f);
        float[] direction = new float[2];
        float moveLength = GameMath.normalizeVector(dx, dy, 1f, direction);
        if (moveLength > 0f) {
            movePath.clear();
            movePathIndex = 0;
        } else {
            while (movePathIndex < movePath.size()) {
                Point step = movePath.get(movePathIndex);
                float tx = (step.x + 0.5f) * TILE, ty = (step.y + 0.5f) * TILE;
                float toX = tx - playerX, toY = ty - playerY;
                if (toX * toX + toY * toY <= 10f * 10f) { movePathIndex++; continue; }
                GameMath.normalizeDirection(toX, toY, direction);
                moveLength = 1f;
                break;
            }
            if (movePathIndex >= movePath.size()) { movePath.clear(); movePathIndex = 0; }
        }
        heroWalking = moveLength > 0f && dashTime <= 0f;
        if (dash && dashCooldown <= 0f) activateClassDash();
        if (dashTime > 0f) updateClassDash(dt);
        else if (moveLength > 0f) {
            DesktopLootSystem.Stats moveStats = currentStats();
            float moveBonus = 1f + moveStats.movePercent / 100f;
            movePlayer(direction[0] * CLASS_SPEED[character.heroClass()] * moveBonus * dt,
                    direction[1] * CLASS_SPEED[character.heroClass()] * moveBonus * dt);
        }

        if (!inTown) markSeen();
        if (!inTown && stairsActive && nearStairs()) { nextFloor(); return; }
        if (!inTown && interact && nearDungeonPortal()) {
            if (audio != null) audio.play(DesktopAudio.STAIRS);
            generateTown();
            banner = "ВОЗВРАЩЕНИЕ В EMBERFALL";
            waveBanner = 2.0f;
            return;
        }
        if (inTown) {
            float[] townAim = aimDirection();
            heroFacingX = aimX = townAim[0]; heroFacingY = aimY = townAim[1];
            updateTown(interact);
            updateCompanion(dt);
            return;
        }

        DesktopLootSystem.Stats resourceStats = currentStats();
        if (character.heroClass() != DesktopCharacterSystems.HERO_WARRIOR) {
            float regen = character.heroClass() == DesktopCharacterSystems.HERO_MAGE ? 9f : 7f;
            resource = Math.min(maxResource, resource + regen * (1f + resourceStats.resourceGain / 100f) * dt);
        }

        float[] aim = aimDirection();
        aimX = aim[0]; aimY = aim[1];
        heroFacingX = aimX; heroFacingY = aimY;
        if (fire && attackCooldown <= 0f) {
            attackAnimTimer = 0.22f;
            if (audio != null) audio.play(character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR
                    ? DesktopAudio.SWING : DesktopAudio.SHOOT);
            DesktopLootSystem.Stats attackStats = currentStats();
            if (character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR) {
                float baseDamage = playerBaseDamage(attackStats);
                for (GameEntities.Enemy enemy : enemies) {
                    if (enemy.dead) continue;
                    float dxToEnemy = enemy.x - playerX, dyToEnemy = enemy.y - playerY;
                    float distance = (float) Math.sqrt(dxToEnemy * dxToEnemy + dyToEnemy * dyToEnemy) + 0.001f;
                    if (distance < 118f + enemy.r) {
                        float facingDot = (dxToEnemy * aimX + dyToEnemy * aimY) / distance;
                        if (distance < enemy.r + 34f || facingDot > 0.3f) {
                            damageEnemy(enemy, baseDamage, true, 140f);
                        }
                    }
                }
                attackCooldown = 0.42f / Math.max(0.25f, attackStats.attackSpeed);
                banner = "УДАР ВОИНА";
                waveBanner = 0.35f;
            } else {
                GameEntities.PlayerProjectile shot = new GameEntities.PlayerProjectile();
                shot.x = playerX + aimX * 18f; shot.y = playerY + aimY * 18f;
                boolean mage = character.heroClass() == DesktopCharacterSystems.HERO_MAGE;
                shot.vx = aimX * (mage ? 560f : 700f);
                shot.vy = aimY * (mage ? 560f : 700f);
                shot.mult = 1f; shot.life = 1.25f; shot.kind = mage ? 0 : 1;
                playerShots.add(shot);
                attackCooldown = (mage ? 0.5f : 0.38f) / Math.max(0.25f, attackStats.attackSpeed);
            }
        }
        if (skill && skillCooldown <= 0f && resource >= 30f) useClassSkillOne();

        if (skill && skillCooldown <= 0f && resource < 30f) {
            banner = "НЕДОСТАТОЧНО РЕСУРСА — НУЖНО 30";
            waveBanner = 1.1f;
        }
        if (healSkill && healCooldown <= 0f && hp < maxHp) {
            DesktopLootSystem.Stats healStats = currentStats();
            float heal = maxHp * 0.45f;
            hp = Math.min(maxHp, hp + heal);
            if (audio != null) audio.play(DesktopAudio.POTION);
            healCooldown = 10f * Math.max(0.4f, 1f - healStats.cooldownReduction / 100f);
            banner = "ВОССТАНОВЛЕНИЕ: +" + (int) heal;
            waveBanner = 1.2f;
        }
        if (potion && potions > 0 && hp < maxHp) {
            potions--;
            if (audio != null) audio.play(DesktopAudio.POTION);
            hp = Math.min(maxHp, hp + maxHp * 0.38f);
        }

        updateEnemies(dt);
        updateCompanion(dt);
        updateShots(dt);
        updateLoot(dt);
        if (hp <= 0f) {
            if (audio != null) audio.play(DesktopAudio.DEATH);
            hp = 0f; deathTimer = 0f;
            state = 2;
            saves.putInt("desktop-best-floor", Math.max(floor, saves.getInt("desktop-best-floor", 1)));
            saveCampaign();
        }
        boolean alive = false;
        for (GameEntities.Enemy enemy : enemies) if (!enemy.dead) { alive = true; break; }
        if (!alive && !floorClearAnnounced) {
            floorClearAnnounced = true;
            banner = stairsActive ? "ЛЕСТНИЦА ОТКРЫТА — СПУСКАЙСЯ НИЖЕ" : "ПОБЕДИ БОССА, ЧТОБЫ ОТКРЫТЬ ЛЕСТНИЦУ";
            waveBanner = 2.2f;
        }
    }


    private void useClassSkillOne() {
        DesktopLootSystem.Stats stats = currentStats();
        resource -= 30f;
        if (audio != null) audio.play(character.heroClass() == DesktopCharacterSystems.HERO_RANGER
                ? DesktopAudio.SHOOT : DesktopAudio.CLEAVE);
        skillCooldown = 3f * Math.max(0.4f, 1f - stats.cooldownReduction / 100f);
        if (character.heroClass() == DesktopCharacterSystems.HERO_RANGER) {
            float[] aim = DesktopCombatTargeting.nearestEnemyDirection(playerX, playerY, 560f,
                    enemies, map, MAP_W, MAP_H, TILE, aimDirection());
            double base = Math.atan2(aim[1], aim[0]);
            for (int i = -3; i <= 3; i++) {
                double angle = base + i * 0.17;
                GameEntities.PlayerProjectile shot = new GameEntities.PlayerProjectile();
                shot.x = playerX + (float) Math.cos(angle) * 18f;
                shot.y = playerY + (float) Math.sin(angle) * 18f;
                shot.vx = (float) Math.cos(angle) * 720f;
                shot.vy = (float) Math.sin(angle) * 720f;
                shot.mult = 1.25f * stats.skillPower;
                shot.life = 1.1f;
                shot.kind = 1;
                playerShots.add(shot);
            }
            banner = "ЗАЛП СТРЕЛ";
        } else {
            float radius = character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR ? 175f : 195f;
            float multiplier = (character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR ? 2.3f : 2.1f)
                    * stats.skillPower;
            float baseDamage = playerBaseDamage(stats);
            for (GameEntities.Enemy enemy : enemies) {
                if (!enemy.dead && GameMath.distanceSquared(playerX, playerY, enemy.x, enemy.y)
                        < (radius + enemy.r) * (radius + enemy.r)) {
                    damageEnemy(enemy, baseDamage * multiplier, false, 420f);
                }
            }
            banner = character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR
                    ? "РАССЕКАЮЩИЙ УДАР" : "ВОЛНА ЭНЕРГИИ";
        }
        waveBanner = 1.1f;
    }

    private void activateClassDash() {
        if (audio != null) audio.play(DesktopAudio.DASH);
        DesktopLootSystem.Stats stats = currentStats();
        float[] aim = aimDirection();
        dashDx = aim[0]; dashDy = aim[1];
        dashCount++;
        if (character.heroClass() == DesktopCharacterSystems.HERO_MAGE) {
            movePlayer(dashDx * 230f, dashDy * 230f);
            invulnerable = Math.max(invulnerable, 0.3f);
            dashCooldown = 4f * Math.max(0.4f, 1f - stats.cooldownReduction / 100f);
            banner = "МИГ ТУМАНА";
            waveBanner = 0.8f;
        } else {
            boolean warrior = character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR;
            dashTime = warrior ? 0.20f : 0.25f;
            dashSpeed = warrior ? 1300f : 950f;
            dashDamageMultiplier = warrior ? 1.6f : 0f;
            dashCooldown = (warrior ? 4f : 3.5f)
                    * Math.max(0.4f, 1f - stats.cooldownReduction / 100f);
            banner = warrior ? "РЫВОК БЕРСЕРКА" : "СКОЛЬЖЕНИЕ ЛОВЧЕГО";
            waveBanner = 0.8f;
        }
    }

    private void updateClassDash(float dt) {
        dashTime = Math.max(0f, dashTime - dt);
        movePlayer(dashDx * dashSpeed * dt, dashDy * dashSpeed * dt);
        if (dashDamageMultiplier <= 0f) return;
        DesktopLootSystem.Stats stats = currentStats();
        float damage = playerBaseDamage(stats) * dashDamageMultiplier;
        for (GameEntities.Enemy enemy : enemies) {
            if (enemy.dead || enemy.dashId == dashCount) continue;
            float radius = enemy.r + PLAYER_R + 12f;
            if (GameMath.distanceSquared(playerX, playerY, enemy.x, enemy.y) < radius * radius) {
                enemy.dashId = dashCount;
                damageEnemy(enemy, damage);
            }
        }
    }

    private void updateCompanion(float dt) {
        float damageMultiplier = 1f;
        List<DesktopCompanionSystem.Hit> hits = companion.update(dt, playerX, playerY, enemies,
                playerBaseDamage(currentStats()), 1f + currentStats().companionDamage / 100f, maxHp, hp, playerShots,
                (x, y, radius) -> isBlocked(x, y, radius));
        for (DesktopCompanionSystem.Hit hit : hits) damageEnemy(hit.enemy, hit.damage);
        float healing = companion.heal(dt, hp, maxHp);
        if (healing > 0f) hp = Math.min(maxHp, hp + healing);
    }



    private void updateHeroHotkeys() {
        int key = 0;
        for (int i = 0; i < DesktopCharacterSystems.HERO_COUNT; i++) {
            if (input.isKeyDown(java.awt.event.KeyEvent.VK_1 + i)) { key = i + 1; break; }
        }
        if (key != 0 && key != previousHeroChoice) {
            int selected = key - 1;
            if (character.chooseHero(selected)) {
                recalculateGearStats();
                banner = "КЛАСС: " + DesktopCharacterSystems.HERO_NAMES[selected];
                waveBanner = 1.8f;
                saveCampaign();
                characterPanel = 0;
            }
        }
        previousHeroChoice = key;
    }

    private void updateSpecializationHotkeys() {
        int key = 0;
        for (int i = 0; i < DesktopCharacterSystems.SPEC_COUNT; i++) {
            if (input.isKeyDown(java.awt.event.KeyEvent.VK_1 + i)) { key = i + 1; break; }
        }
        if (key != 0 && key != previousSpecializationChoice) {
            int selected = key - 1;
            if (character.chooseSpecialization(selected)) {
                recalculateGearStats();
                banner = "СПЕЦИАЛИЗАЦИЯ: "
                        + DesktopCharacterSystems.SPECIALIZATIONS[character.heroClass()][selected];
                waveBanner = 1.8f;
                saveCampaign();
            }
        }
        previousSpecializationChoice = key;
    }

    private void updateCompanionPanelHotkeys() {
        int key = 0;
        for (int i = 0; i < 5; i++) if (input.isKeyDown(java.awt.event.KeyEvent.VK_1 + i)) { key = i + 1; break; }
        if (key != 0 && key != previousCompanionKey) {
            if (key <= 3) {
                if (companion.hire(key - 1, level, gold)) {
                    gold -= companion.hireCost(level);
                    banner = "СПУТНИК НАНЯТ: " + DesktopCompanionSystem.NAMES[key - 1];
                    saveCampaign();
                } else banner = "НЕДОСТАТОЧНО ЗОЛОТА ИЛИ СПУТНИК УЖЕ НАНЯТ";
            } else if (key == 4) {
                int cost = companion.trainCost();
                if (companion.train(gold)) { gold -= cost; banner = "СПУТНИК ОБУЧЕН: РАНГ " + companion.rank(); saveCampaign(); }
                else banner = "НЕТ СПУТНИКА, ЗОЛОТА ИЛИ ДОСТИГНУТ РАНГ 5";
            } else {
                companion.dismiss(); banner = "СПУТНИК ОТПУЩЕН"; saveCampaign();
            }
            waveBanner = 1.8f;
        }
        previousCompanionKey = key;
    }

    private void drawCompanionPanel(Graphics2D g) {
        int panelW=Math.min(760,width-48),panelH=Math.min(430,height-64);
        int x=(width-panelW)/2,y=(height-panelH)/2;
        g.setColor(new Color(8,10,16,242));g.fillRoundRect(x,y,panelW,panelH,18,18);
        g.setColor(new Color(205,160,95));g.drawRoundRect(x,y,panelW,panelH,18,18);
        g.setFont(new Font("Dialog",Font.BOLD,22));g.setColor(new Color(255,220,160));
        g.drawString("СПУТНИКИ КАПИТАНА ДРОССА",x+24,y+36);
        g.setFont(new Font("Dialog",Font.PLAIN,13));g.setColor(new Color(185,198,218));
        g.drawString("Выбери роль отряда. Нанять можно только одного спутника.",x+24,y+60);
        boolean hired=companion.hired();
        String current=hired?DesktopCompanionSystem.NAMES[companion.type()]+"  •  РАНГ "+companion.rank()+"/5":"СПУТНИК НЕ НАНЯТ";
        g.setColor(new Color(26,31,43));g.fillRoundRect(x+24,y+76,panelW-48,42,10,10);
        g.setColor(hired?new Color(130,205,150):new Color(135,155,185));g.drawRoundRect(x+24,y+76,panelW-48,42,10,10);
        g.setFont(new Font("Dialog",Font.BOLD,15));g.drawString("СЕЙЧАС С ВАМИ: "+current,x+40,y+102);
        String[] names={"БАСТИОН","СЛЕДОПЫТ","ЦЕЛИТЕЛЬ"};
        String[] roles={"Защита и ближний бой","Дальний бой и разведка","Поддержка и лечение"};
        Color[] colors={new Color(190,145,95),new Color(105,165,220),new Color(105,195,145)};
        int gap=12,cardW=(panelW-48-2*gap)/3,cardY=y+136;
        for(int i=0;i<3;i++){
            int cx=x+24+i*(cardW+gap);
            boolean selected=hired&&companion.type()==i;
            g.setColor(new Color(20,25,36));g.fillRoundRect(cx,cardY,cardW,112,12,12);
            g.setColor(selected?new Color(245,205,125):colors[i]);g.setStroke(new BasicStroke(selected?2.5f:1.2f));
            g.drawRoundRect(cx,cardY,cardW,112,12,12);
            float portraitX=cx+cardW/2f,portraitY=cardY+43;
            g.setColor(new Color(colors[i].getRed(),colors[i].getGreen(),colors[i].getBlue(),32));
            g.fillOval(Math.round(portraitX-34),cardY+3,68,76);
            DesktopActorRenderer.drawCompanion(g,portraitX,portraitY,i,elapsed,1f,0f);
            g.setColor(colors[i]);g.setStroke(new BasicStroke(1.2f));
            g.drawOval(Math.round(portraitX-29),cardY+8,58,66);
            g.setFont(new Font("Dialog",Font.BOLD,13));g.setColor(Color.WHITE);
            int nw=g.getFontMetrics().stringWidth(names[i]);g.drawString(names[i],cx+(cardW-nw)/2,cardY+66);
            g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(190,200,215));
            int rw=g.getFontMetrics().stringWidth(roles[i]);g.drawString(roles[i],cx+(cardW-rw)/2,cardY+84);
            g.setFont(new Font("Dialog",Font.BOLD,11));g.setColor(new Color(235,195,115));
            String action=selected?"НАНЯТ":(hired?"ЗАНЯТО":"НАНЯТЬ");
            int aw=g.getFontMetrics().stringWidth(action);g.drawString(action,cx+(cardW-aw)/2,cardY+101);
        }
        int actionY=y+270;
        drawActionButton(g,"ОБУЧИТЬ  •  "+companion.trainCost()+" ЗОЛ.",x+24,actionY,Math.min(260,panelW/2-36),38);
        drawActionButton(g,"ОТПУСТИТЬ СПУТНИКА",x+panelW-284,actionY,260,38);
        g.setFont(new Font("Dialog",Font.PLAIN,12));g.setColor(new Color(175,185,202));
        g.drawString("Ранг "+(hired?companion.rank():0)+"/5  •  Цена найма: "+companion.hireCost(level)+" золота",x+24,actionY+62);
        g.drawString("Клавиши 1–3 — нанять  •  4 — обучение  •  5 — отпустить  •  K — закрыть",x+24,y+panelH-20);
    }

    private void updateEquipmentHotkeys() {
        int pageKey = input.isKeyDown(java.awt.event.KeyEvent.VK_PAGE_UP) ? -1
                : (input.isKeyDown(java.awt.event.KeyEvent.VK_PAGE_DOWN) ? 1 : 0);
        if (pageKey != 0 && pageKey != previousBagPageKey) {
            bagPage = (bagPage + (pageKey < 0 ? 3 : 1)) % 4;
            selectedBagSlot = -1;
            banner = "СТРАНИЦА РЮКЗАКА: " + (bagPage + 1) + "/4";
            waveBanner = 1f;
        }
        previousBagPageKey = pageKey;
        int key = 0;
        for (int i = 0; i < 6; i++) if (input.isKeyDown(java.awt.event.KeyEvent.VK_1 + i)) { key = i + 1; break; }
        if (key != 0 && key != previousEquipKey) {
            selectedBagSlot = bagPage * 6 + key - 1;
            DesktopLootSystem.Item chosen = loot.bagItem(selectedBagSlot);
            if (chosen != null) selectedGearSlot = chosen.slot;
            if (loot.equipBagItem(selectedBagSlot)) { recalculateGearStats(); saveCampaign(); }
        }
        previousEquipKey = key;
        boolean delete = input.isKeyDown(java.awt.event.KeyEvent.VK_DELETE);
        boolean unequip = input.isKeyDown(java.awt.event.KeyEvent.VK_BACK_SPACE);
        boolean equipSelected = input.isKeyDown(java.awt.event.KeyEvent.VK_ENTER);
        if (delete && !previousDeleteItem && selectedBagSlot >= 0) {
            int value = loot.sellBagItem(selectedBagSlot);
            if (value >= 0) { gold += value; selectedBagSlot = -1; banner = "ПРЕДМЕТ ПРОДАН: +" + value + " ЗОЛОТА"; saveCampaign(); }
            else banner = "СНАЧАЛА ВЫБЕРИ ПРЕДМЕТ В РЮКЗАКЕ";
            waveBanner = 1.4f;
        }
        if (unequip && !previousUnequipItem) {
            if (loot.unequipEquipment(selectedGearSlot)) { recalculateGearStats(); banner = "ПРЕДМЕТ СНЯТ"; saveCampaign(); }
            else banner = "НЕ УДАЛОСЬ СНЯТЬ: РЮКЗАК ПУСТОЙ ИЛИ СЛОТ ПУСТ";
            waveBanner = 1.4f;
        }
        if (equipSelected && !previousEquipSelected && selectedBagSlot >= 0) {
            if (loot.equipBagItem(selectedBagSlot)) { recalculateGearStats(); saveCampaign(); }
        }
        previousDeleteItem = delete; previousUnequipItem = unequip; previousEquipSelected = equipSelected;
    }

    private DesktopLootSystem.Item selectedInventoryItem() {
        return selectedBagSlot >= 0 ? loot.bagItem(selectedBagSlot) : loot.equipped(selectedGearSlot);
    }

    private void updateSmithJewelerHotkeys() {
        for (int i = 0; i < 6; i++) if (input.isKeyDown(java.awt.event.KeyEvent.VK_F1 + i)) { selectedGearSlot = i; selectedBagSlot = -1; }
        boolean u=input.isKeyDown(java.awt.event.KeyEvent.VK_U), r=input.isKeyDown(java.awt.event.KeyEvent.VK_R);
        boolean j=input.isKeyDown(java.awt.event.KeyEvent.VK_J), m=input.isKeyDown(java.awt.event.KeyEvent.VK_M);
        boolean z=input.isKeyDown(java.awt.event.KeyEvent.VK_Z), x=input.isKeyDown(java.awt.event.KeyEvent.VK_X);
        boolean v=input.isKeyDown(java.awt.event.KeyEvent.VK_V), b=input.isKeyDown(java.awt.event.KeyEvent.VK_B);
        DesktopLootSystem.Item item = selectedInventoryItem();
        if (townNpcPanel == 0 && u && !previousU) {
            int cost=loot.upgradeItem(item,gold);
            if(cost>=0){gold-=cost;recalculateGearStats();banner="КУЗНЕЦ: ПРЕДМЕТ УЛУЧШЕН";saveCampaign();}
            else banner="КУЗНЕЦ: НЕТ ПРЕДМЕТА, ЗОЛОТА ИЛИ ДОСТИГНУТ +5";
            waveBanner=1.6f;
        }
        if (townNpcPanel == 0 && r && !previousR) {
            int cost=loot.reforgeItem(item,gold,floor,saves.getInt("desktop-best-floor",1));
            if(cost>=0){gold-=cost;recalculateGearStats();banner="КУЗНЕЦ: СВОЙСТВА ПЕРЕКОВАНЫ";saveCampaign();}
            else banner="КУЗНЕЦ: НЕТ ПОДХОДЯЩЕГО ПРЕДМЕТА ИЛИ ЗОЛОТА";
            waveBanner=1.6f;
        }
        if (townNpcPanel == 1 && j && !previousJ) { loot.cycleGemTier(); banner="ЮВЕЛИР: "+loot.selectedGemTierName(); waveBanner=1.2f; }
        int gemType=z&&!previousZ?0:(x&&!previousX?1:(v&&!previousV?2:(b&&!previousB?3:-1)));
        if(townNpcPanel == 1 && gemType>=0){
            int cost=loot.socketGem(item,gemType,gold);
            if(cost>=0){gold-=cost;recalculateGearStats();banner="ЮВЕЛИР: САМОЦВЕТ УСТАНОВЛЕН";saveCampaign();}
            else banner="ЮВЕЛИР: НЕТ СЛОТА ИЛИ ЗОЛОТА";
            waveBanner=1.6f;
        }
        if(townNpcPanel == 1 && m&&!previousM){
            if(loot.removeGem(item)){recalculateGearStats();banner="ЮВЕЛИР: САМОЦВЕТ СНЯТ";saveCampaign();}
            else banner="ЮВЕЛИР: В ЭТОМ ПРЕДМЕТЕ НЕТ САМОЦВЕТОВ";
            waveBanner=1.5f;
        }
        previousU=u;previousR=r;previousJ=j;previousM=m;previousZ=z;previousX=x;previousV=v;previousB=b;
    }

    private DesktopLootSystem.Stats currentStats() {
        return loot.stats(character.heroClass(), level, CLASS_HP[character.heroClass()], character.modifiers());
    }

    static float nextExperienceThreshold(float current) { return current * 1.28f; }

    private float playerBaseDamage(DesktopLootSystem.Stats stats) {
        return (CLASS_DAMAGE[character.heroClass()] + (level - 1) * 2.2f + stats.damage)
                * (1f + stats.damagePercent / 100f);
    }

    private void recalculateGearStats() {
        DesktopLootSystem.Stats stats = currentStats();
        float oldMax = maxHp;
        maxHp = stats.maxHealth;
        hp = Math.min(maxHp, hp + Math.max(0f, maxHp - oldMax));
        progression.onSetPieceEquipped(loot.bestEquippedSetCount());
        gold += progression.takePendingAchievementGold();
    }

    private void updateLoot(float dt) {
        DesktopLootSystem.Stats pickupStats = currentStats();
        int pickedGold = loot.update(dt, playerX, playerY, 1f + pickupStats.goldFind / 100f);
        gold += pickedGold;
        gold += loot.takePendingGold();
        if (pickedGold > 0 && audio != null) audio.play(DesktopAudio.COIN);
        int healing = loot.takeHealingCount();
        if (healing > 0) hp = Math.min(maxHp, hp + maxHp * .20f * healing);
        String message = loot.takeMessage();
        if (!message.isEmpty()) {
            banner = message; waveBanner = 1.8f;
            if (audio != null) audio.play(DesktopAudio.ITEM);
        }
    }

    private boolean down(int a, int b) { return input.isKeyDown(a) || input.isKeyDown(b); }

    private float[] aimDirection() {
        float worldX = input.mouseX() + playerX - width * 0.5f;
        float worldY = input.mouseY() + playerY - height * 0.5f;
        float[] out = new float[2];
        GameMath.normalizeDirection(worldX - playerX, worldY - playerY, out);
        if (out[0] == 0f && out[1] == 0f) { out[0] = aimX; out[1] = aimY; }
        return out;
    }

    static boolean shouldRefreshMoveTarget(boolean wasHeld, int mouseX, int mouseY,
                                           int previousMouseX, int previousMouseY) {
        int dx = mouseX - previousMouseX, dy = mouseY - previousMouseY;
        return !wasHeld || dx * dx + dy * dy >= 64;
    }

    private void updateMoveTargetFromHeldMouse() {
        int screenX = input.mouseX(), screenY = input.mouseY();
        lastMoveMouseX = screenX;
        lastMoveMouseY = screenY;
        // Convert the pointer to world coordinates only when it moves deliberately.
        // A stationary cursor must remain a fixed destination while the camera follows the hero.
        float cameraX = playerX - width * 0.5f + DesktopHitFeedback.cameraOffset(shakeTimer, elapsed, 0);
        float cameraY = playerY - height * 0.5f + DesktopHitFeedback.cameraOffset(shakeTimer, elapsed, 1);
        float worldX = screenX + cameraX, worldY = screenY + cameraY;
        int targetX = Math.max(0, Math.min(MAP_W - 1, (int) (worldX / TILE)));
        int targetY = Math.max(0, Math.min(MAP_H - 1, (int) (worldY / TILE)));
        if (targetX == heldMouseTargetX && targetY == heldMouseTargetY) return;
        heldMouseTargetX = targetX; heldMouseTargetY = targetY;
        movePath.clear();
        movePath.addAll(DesktopPathfinder.findPath(map, MAP_W, MAP_H, TILE,
                playerX, playerY, (targetX + 0.5f) * TILE, (targetY + 0.5f) * TILE));
        movePathIndex = 0;
    }

    private void movePlayer(float dx, float dy) {
        float nx = playerX + dx;
        if (!isBlocked(nx, playerY, PLAYER_R)) playerX = nx;
        float ny = playerY + dy;
        if (!isBlocked(playerX, ny, PLAYER_R)) playerY = ny;
    }

    private boolean isBlocked(float x, float y, float radius) {
        return TileMapCollision.isSolidAt(map, MAP_W, MAP_H, TILE, x - radius, y - radius)
                || TileMapCollision.isSolidAt(map, MAP_W, MAP_H, TILE, x + radius, y - radius)
                || TileMapCollision.isSolidAt(map, MAP_W, MAP_H, TILE, x - radius, y + radius)
                || TileMapCollision.isSolidAt(map, MAP_W, MAP_H, TILE, x + radius, y + radius);
    }

    static float enemyWakeDistance(int enemyType) {
        return enemyType == EnemyBrain.BOSS ? 520f : 380f;
    }

    static float enemyProjectileSpeed(int enemyType) {
        return enemyType == EnemyBrain.ARCHER ? 330f : 260f;
    }

    private void updateEnemies(float dt) {
        List<GameEntities.Enemy> summoned = new ArrayList<>();
        for (GameEntities.Enemy enemy : enemies) {
            if (enemy.dead) continue;
            enemy.hitFlash = Math.max(0f, enemy.hitFlash - dt);
            enemy.atkCd -= dt;
            float dx = playerX - enemy.x, dy = playerY - enemy.y;
            float distance = (float) Math.sqrt(dx * dx + dy * dy);
            float wakeDistance = enemyWakeDistance(enemy.type);
            boolean needsSight = (!enemy.aggro && distance < wakeDistance)
                    || (enemy.type == EnemyBrain.ARCHER && enemy.atkCd <= 0f && distance < 520f);
            boolean sight = needsSight && TileMapCollision.hasLineOfSight(map, MAP_W, MAP_H, TILE,
                    enemy.x, enemy.y, playerX, playerY, 24f);
            EnemyBrain.Decision decision = EnemyBrain.decide(enemy.type, enemy.aggro, distance,
                    enemy.r, PLAYER_R, enemy.atkCd, wakeDistance, sight);
            if (decision.wake) enemy.aggro = true;
            float mx = 0f, my = 0f;
            float[] dir = new float[2];
            GameMath.normalizeDirection(dx, dy, dir);
            enemy.fx = dir[0]; enemy.fy = dir[1];
            if (decision.forward != 0f || decision.strafe != 0f) {
                mx = dir[0] * decision.forward - dir[1] * decision.strafe;
                my = dir[1] * decision.forward + dir[0] * decision.strafe;
            }
            float enemySpeed = enemy.speed;
            if (enemy.type == EnemyBrain.BOSS && enemy.hp < enemy.maxHp * 0.5f) enemySpeed *= 1.3f;
            float nx = enemy.x + (mx * enemySpeed + enemy.kx) * dt;
            float ny = enemy.y + (my * enemySpeed + enemy.ky) * dt;
            if (!isBlocked(nx, enemy.y, enemy.r * 0.65f)) enemy.x = nx;
            if (!isBlocked(enemy.x, ny, enemy.r * 0.65f)) enemy.y = ny;
            float knockbackDamping = Math.min(1f, 9f * dt);
            enemy.kx -= enemy.kx * knockbackDamping;
            enemy.ky -= enemy.ky * knockbackDamping;
            if (decision.meleeAttack) {
                enemy.atkCd = decision.nextAttackCooldown;
                hurtPlayer(enemy.dmg);
            } else if (decision.rangedAttack) {
                enemy.atkCd = decision.nextAttackCooldown;
                GameEntities.Projectile shot = new GameEntities.Projectile();
                GameMath.normalizeDirection(dx, dy, dir);
                shot.x = enemy.x; shot.y = enemy.y;
                float projectileSpeed = enemyProjectileSpeed(enemy.type);
                shot.vx = dir[0] * projectileSpeed; shot.vy = dir[1] * projectileSpeed;
                shot.dmg = enemy.dmg; shot.life = 2.5f;
                enemyShots.add(shot);
            }
            if (enemy.type == EnemyBrain.BOSS) {
                updateBossEnemy(enemy, dt, summoned);
            }
        }
        // Add summoned enemies after iteration to avoid concurrent modification.
        enemies.addAll(summoned);
    }

    /** Mirrors Android GameView.bossLogic: phase escalation, warned radial volleys and undead summons. */
    private void updateBossEnemy(GameEntities.Enemy boss, float dt, List<GameEntities.Enemy> summoned) {
        boss.t1 += dt;
        boss.t2 += dt;
        int phase = BossBrain.phaseForHealth(boss.hp, boss.maxHp);
        if (phase > boss.bossPhase) {
            boss.bossPhase = phase;
            banner = phase == 2 ? "СТРАЖ ПЕПЛА: ЯРОСТЬ" : "СТРАЖ ПЕПЛА: ПОСЛЕДНЯЯ ФАЗА";
            waveBanner = 2.2f;
            boss.speed *= BossBrain.phaseSpeedMultiplier(phase);
            boss.dmg *= BossBrain.phaseDamageMultiplier(phase);
        }

        if (boss.bossWarn > 0f) {
            boss.bossWarn -= dt;
            if (boss.bossWarn <= 0f) {
                int count = BossBrain.volleyCount(boss.bossPhase);
                float offset = random.nextFloat() * (float) (Math.PI * 2.0);
                for (int i = 0; i < count; i++) {
                    double angle = offset + i * Math.PI * 2.0 / count;
                    GameEntities.Projectile shot = new GameEntities.Projectile();
                    shot.x = boss.x; shot.y = boss.y;
                    shot.vx = (float) Math.cos(angle) * BossBrain.volleySpeed(boss.bossPhase);
                    shot.vy = (float) Math.sin(angle) * BossBrain.volleySpeed(boss.bossPhase);
                    shot.dmg = boss.dmg * BossBrain.volleyDamageScale(boss.bossPhase);
                    shot.life = 3f;
                    enemyShots.add(shot);
                }
                banner = "ВОЛНА СТРАЖА!";
                waveBanner = 0.7f;
            }
        } else if (boss.t1 >= BossBrain.volleyInterval(boss.bossPhase)) {
            boss.t1 = 0f;
            boss.bossWarn = 0.75f;
            banner = "СТРАЖ ГОТОВИТ ВОЛНУ — УКЛОНИТЕСЬ";
            waveBanner = 0.9f;
        }

        if (boss.t2 >= BossBrain.summonInterval(boss.bossPhase)) {
            boss.t2 = 0f;
            float scale = 1f + (floor - 1) * 0.25f;
            int count = BossBrain.summonCount(boss.bossPhase);
            for (int i = 0; i < count; i++) {
                GameEntities.Enemy minion = new GameEntities.Enemy();
                minion.type = EnemyBrain.MELEE;
                minion.hp = minion.maxHp = 40f * scale;
                minion.speed = 110f;
                minion.dmg = 9f * scale;
                minion.r = 16f;
                minion.xp = 6f;
                minion.aggro = true;
                float x = boss.x + (random.nextFloat() - 0.5f) * 140f;
                float y = boss.y + (random.nextFloat() - 0.5f) * 140f;
                if (isBlocked(x, y, minion.r * 0.65f)) { x = boss.x; y = boss.y; }
                minion.x = x; minion.y = y; minion.atkCd = 1f;
                summoned.add(minion);
            }
            banner = "СТРАЖ ПРИЗЫВАЕТ НЕЖИТЬ";
            waveBanner = 1.5f;
        }
    }

    private void updateShots(float dt) {
        Iterator<GameEntities.PlayerProjectile> playerIterator = playerShots.iterator();
        while (playerIterator.hasNext()) {
            GameEntities.PlayerProjectile shot = playerIterator.next();
            shot.x = ProjectileMotion.nextPosition(shot.x, shot.vx, dt);
            shot.y = ProjectileMotion.nextPosition(shot.y, shot.vy, dt);
            shot.life = ProjectileMotion.remainingLife(shot.life, dt);
            if (shot.life <= 0f || TileMapCollision.isSolidAt(map, MAP_W, MAP_H, TILE, shot.x, shot.y)) {
                playerIterator.remove(); continue;
            }
            boolean hit = false;
            for (GameEntities.Enemy enemy : enemies) {
                if (!enemy.dead && ProjectileMotion.overlaps(shot.x, shot.y, enemy.x, enemy.y, enemy.r + 5f)) {
                    if (shot.comp) damageEnemy(enemy, (20f + level * 3f) * shot.mult);
                    else {
                        DesktopLootSystem.Stats gear = currentStats();
                        damageEnemy(enemy, playerBaseDamage(gear) * shot.mult, true);
                    }
                    hit = true; break;
                }
            }
            if (hit) playerIterator.remove();
        }

        Iterator<GameEntities.Projectile> enemyIterator = enemyShots.iterator();
        while (enemyIterator.hasNext()) {
            GameEntities.Projectile shot = enemyIterator.next();
            shot.x = ProjectileMotion.nextPosition(shot.x, shot.vx, dt);
            shot.y = ProjectileMotion.nextPosition(shot.y, shot.vy, dt);
            shot.life = ProjectileMotion.remainingLife(shot.life, dt);
            if (shot.life <= 0f || TileMapCollision.isSolidAt(map, MAP_W, MAP_H, TILE, shot.x, shot.y)) {
                enemyIterator.remove(); continue;
            }
            if (ProjectileMotion.overlaps(shot.x, shot.y, playerX, playerY, PLAYER_R + 5f)) {
                hurtPlayer(shot.dmg); enemyIterator.remove();
            }
        }
    }

    private void damageEnemy(GameEntities.Enemy enemy, float damage) {
        damageEnemy(enemy, damage, false, 0f);
    }

    private void damageEnemy(GameEntities.Enemy enemy, float damage, boolean generateResource) {
        damageEnemy(enemy, damage, generateResource, 0f);
    }

    private void damageEnemy(GameEntities.Enemy enemy, float damage, boolean generateResource, float knockback) {
        if (enemy.dead) return;
        enemy.aggro = true;
        enemy.hitFlash = 0.1f;
        if (knockback > 0f) applyKnockback(enemy, playerX, playerY, knockback);
        DesktopLootSystem.Stats combatStats = currentStats();
        float criticalMultiplier = random.nextFloat() < Math.max(0f, Math.min(0.75f, (5f + combatStats.crit) / 100f)) ? 2f : 1f;
        float dealt = GameCombat.outgoingDamage(damage, 1f, 0.9f + random.nextFloat() * 0.2f, criticalMultiplier);
        enemy.hp -= dealt;
        if (audio != null) audio.play(DesktopAudio.HIT);
        floatingTexts.add(enemy.x, enemy.y - enemy.r - 8f, String.valueOf(Math.round(dealt)),
                criticalMultiplier > 1f ? 0xFFFFD36A : 0xFFF3E7D2,
                criticalMultiplier > 1f ? 19f : 15f);
        particles.burst(enemy.x, enemy.y, enemy.type == EnemyBrain.ARCHER ? 0xFF72B86A : 0xFFB64A42,
                4, 125f, 3f, random);
        if (combatStats.lifeSteal > 0f) hp = Math.min(maxHp, hp + dealt * combatStats.lifeSteal / 100f);
        if (generateResource && character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR) {
            resource = Math.min(maxResource, resource + 7f * (1f + combatStats.resourceGain / 100f));
        }
        if (enemy.hp <= 0f) {
            if (enemy.type == EnemyBrain.BOSS) {
                stairsActive = true;
                banner = "БОСС ПОВЕРЖЕН — ЛЕСТНИЦА ОТКРЫТА"; waveBanner = 2.4f;
                if (audio != null) audio.play(DesktopAudio.BOSS);
            }
            enemy.dead = true;
            particles.burst(enemy.x, enemy.y, 0xFFD4C8AD, 16, 205f, 4f, random);
            if (enemy.type == EnemyBrain.BOSS || enemy.elite)
                particles.burst(enemy.x, enemy.y, 0xFFFFB45C, 10, 175f, 3.5f, random);
            kills++;
            if (character.heroClass() == DesktopCharacterSystems.HERO_WARRIOR) {
                resource = Math.min(maxResource, resource + 4f * (1f + currentStats().resourceGain / 100f));
            }
            loot.enemyDefeated(enemy.x, enemy.y, enemy.type == EnemyBrain.BOSS, enemy.elite,
                    enemy.type == EnemyBrain.ARCHER, enemy.type == EnemyBrain.BRUTE,
                    floor, character.heroClass());
            int legendaryDrops = loot.takeLegendaryDropCount();
            for (int i = 0; i < legendaryDrops; i++) progression.onLegendaryFound();
            gold += progression.takePendingAchievementGold();
            int reward = progression.onKill(enemy.type == EnemyBrain.BOSS, enemy.elite, level);
            gold += reward + progression.takePendingAchievementGold()
                    + (enemy.type == EnemyBrain.BOSS ? 75 : (enemy.elite ? 18 : 3 + random.nextInt(5)));
            xp += enemy.xp * (1f + currentStats().xpGain / 100f);
            while (xp >= nextXp) {
                xp -= nextXp; level++; nextXp = nextExperienceThreshold(nextXp);
                if (audio != null) audio.play(DesktopAudio.LEVEL);
                recalculateGearStats(); hp = maxHp;
                progression.onLevelReached(level);
                gold += progression.takePendingAchievementGold();
                character.grantTalentPoints(1);
            }
            saveCampaign();
        }
    }

    static void applyKnockback(GameEntities.Enemy enemy, float sourceX, float sourceY, float amount) {
        float[] direction = new float[2];
        GameMath.normalizeDirection(enemy.x - sourceX, enemy.y - sourceY, direction);
        float scale = enemy.type == EnemyBrain.BOSS ? 0.15f
                : (enemy.type == EnemyBrain.BRUTE ? 0.5f : 1f);
        enemy.kx += direction[0] * amount * scale;
        enemy.ky += direction[1] * amount * scale;
    }

    private void hurtPlayer(float damage) {
        if (invulnerable > 0f || state != 1) return;
        float received = GameCombat.damageAfterArmor(damage, 12f + level * 1.5f + currentStats().armor);
        if (audio != null) audio.play(DesktopAudio.HURT);
        hp -= received;
        floatingTexts.add(playerX, playerY - 38f, "-" + Math.round(received), 0xFFFF6262, 17f);
        invulnerable = 0.55f;
        hitFlash = 0.18f;
        hurtFlash = 0.18f;
        shakeTimer = 0.18f;
        particles.burst(playerX, playerY, 0xFFB52D35, 6, 135f, 3f, random);
    }

    @Override public void render(Graphics2D g, int w, int h) {
        width = Math.max(1, w); height = Math.max(1, h);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(10, 12, 17)); g.fillRect(0, 0, width, height);
        if (state == 0) {
            boolean hasSave = saves.getBoolean("desktop-campaign-started", false);
            drawTitle(g, "ASHEN CRUSADE", hasSave
                    ? "ENTER — продолжить   |   N — новый герой"
                    : "ENTER — выбрать героя");
            return;
        }
        if (state == 4) { drawHeroSelection(g); return; }
        if (state == 2) { drawDeathScreen(g); return; }
        drawWorld(g);
        DesktopHitFeedback.drawHurtFlash(g, width, height, hurtFlash);
        drawHud(g);
        if (characterPanel == 3) drawCompanionPanel(g);
        else if (characterPanel == 4) drawStoryPanel(g);
        else if (characterPanel != 0) drawCharacterPanel(g);
        if (state == 3) drawPauseMenu(g);
    }

    private void drawTitle(Graphics2D g, String title, String subtitle) {
        drawTitleAtmosphere(g);
        int mid=height/2;
        g.setColor(new Color(8,10,16,185));
        g.fillRoundRect(width/2-Math.min(250,width/2-20),mid-224,
                Math.min(500,width-40),Math.min(390,height-40),24,24);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(190,145,85,125));
        g.drawRoundRect(width/2-Math.min(250,width/2-20),mid-224,
                Math.min(500,width-40),Math.min(390,height-40),24,24);
        centered(g,"ASHEN CRUSADE",mid-177,34,new Color(238,195,120));
        centered(g,"ПЕПЕЛФОЛЛ ЖДЁТ СВОЕГО ЗАЩИТНИКА",mid-151,10,new Color(160,174,195));
        float glow=0.5f+0.5f*(float)Math.sin(elapsed*2.1f);
        g.setColor(new Color(205,145,75,35+(int)(glow*28)));
        g.fillOval(width/2-64,mid-135,128,128);
        g.setColor(new Color(205,160,95,115));
        g.setStroke(new BasicStroke(1.4f));
        g.drawOval(width/2-52,mid-123,104,104);
        DesktopActorRenderer.drawHero(g,width/2,mid-72,0,0,1,elapsed,false,-1f,false,false,false);
        centered(g,subtitle,mid-5,13,new Color(218,222,230));
        boolean hasSave=saves.getBoolean("desktop-campaign-started",false);
        if(hasSave){
            drawTitleButton(g,"ПРОДОЛЖИТЬ",mid+42,new Color(112,137,92));
            drawTitleButton(g,"НОВАЯ ИГРА",mid+94,new Color(145,105,66));
        }else drawTitleButton(g,"ВЫБРАТЬ ГЕРОЯ",mid+56,new Color(145,105,66));
        centered(g,"WASD / ПКМ — движение   ЛКМ — атака   ESC — пауза",
                mid+148,12,new Color(190,195,205));
        centered(g,"Лучший этаж: "+saves.getInt("desktop-best-floor",1),
                mid+178,12,new Color(160,170,185));
        if(audio!=null){
            String soundStatus=audio.status();
            if(soundStatus.length()>92)soundStatus=soundStatus.substring(0,89)+"...";
            centered(g,soundStatus,mid+210,10,
                    audio.isAvailable()?new Color(130,220,150):new Color(255,150,125));
        }
    }

    private void drawTitleAtmosphere(Graphics2D g) {
        java.awt.Paint oldPaint=g.getPaint();
        g.setPaint(new java.awt.RadialGradientPaint(
                new java.awt.geom.Point2D.Float(width*0.5f,height*0.43f),
                Math.max(width,height)*0.72f,
                new float[]{0f,0.48f,1f},
                new Color[]{new Color(64,39,30),new Color(25,20,25),new Color(5,7,12)}));
        g.fillRect(0,0,width,height);
        g.setPaint(oldPaint);
        for(int i=0;i<42;i++){
            float phase=(i*37.17f)%width;
            float drift=(elapsed*(8f+(i%5)*3f)+i*29f)%(height+40);
            int px=(int)phase,py=height-(int)drift;
            int alpha=35+(int)(35*(0.5+0.5*Math.sin(elapsed*1.7+i)));
            g.setColor(new Color(220,125+(i%3)*25,75,alpha));
            int size=1+(i%3);
            g.fillOval(px,py,size,size);
        }
        g.setColor(new Color(185,105,65,24));
        g.fillOval(width/2-210,height/2-210,420,420);
        g.setColor(new Color(5,7,12,105));
        g.fillRect(0,0,width,Math.max(8,height/12));
        g.fillRect(0,height-Math.max(8,height/12),width,Math.max(8,height/12));
    }

    private void drawTitleButton(Graphics2D g, String label, int centerY, Color accent) {
        int buttonW = Math.min(300, width - 80), buttonH = 38;
        int x = (width - buttonW) / 2, y = centerY - buttonH / 2;
        g.setColor(new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 42));
        g.fillRoundRect(x, y, buttonW, buttonH, 12, 12);
        g.setColor(accent);
        g.drawRoundRect(x, y, buttonW, buttonH, 12, 12);
        g.setFont(new Font("Dialog", Font.BOLD, 15));
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, x + (buttonW - fm.stringWidth(label)) / 2,
                y + (buttonH + fm.getAscent() - fm.getDescent()) / 2);
    }

    private int heroCardAt(int mouseX, int mouseY) {
        int gap = 18;
        int cardW = Math.min(250, (width - 100 - gap * 2) / 3);
        int cardH = Math.min(270, height - 190);
        int totalW = cardW * 3 + gap * 2;
        int left = (width - totalW) / 2;
        int top = (height - cardH) / 2 + 12;
        if (mouseY < top || mouseY > top + cardH) return -1;
        for (int i = 0; i < DesktopCharacterSystems.HERO_COUNT; i++) {
            int x = left + i * (cardW + gap);
            if (mouseX >= x && mouseX <= x + cardW) return i;
        }
        return -1;
    }

    private void drawHeroSelection(Graphics2D g) {
        g.setColor(new Color(8, 10, 16)); g.fillRect(0, 0, width, height);
        centered(g, "ВЫБЕРИ ГЕРОЯ", height / 2 - 170, 32, new Color(225, 180, 105));
        centered(g, "Кликни по карточке или нажми 1, 2, 3", height / 2 - 135, 16,
                new Color(205, 210, 220));
        String[] descriptions = {
                "Ближний бой • высокая стойкость",
                "Магия • мощные дальние атаки",
                "Ловкость • быстрые атаки издали"
        };
        Color[] accents = {new Color(204, 151, 77), new Color(104, 158, 220), new Color(119, 181, 120)};
        int gap = 18;
        int cardW = Math.min(250, (width - 100 - gap * 2) / 3);
        int cardH = Math.min(270, height - 190);
        int totalW = cardW * 3 + gap * 2;
        int left = (width - totalW) / 2;
        int top = (height - cardH) / 2 + 12;
        for (int i = 0; i < DesktopCharacterSystems.HERO_COUNT; i++) {
            int x = left + i * (cardW + gap);
            g.setColor(new Color(20, 24, 34));
            g.fillRoundRect(x, top, cardW, cardH, 18, 18);
            g.setColor(accents[i]);
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(x, top, cardW, cardH, 18, 18);
            g.setFont(new Font("Dialog", Font.BOLD, 23));
            String name = DesktopCharacterSystems.HERO_NAMES[i];
            FontMetrics fm = g.getFontMetrics();
            g.drawString(name, x + (cardW - fm.stringWidth(name)) / 2, top + 55);
            g.setFont(new Font("Dialog", Font.PLAIN, 12));
            fm = g.getFontMetrics();
            String number = "КЛАСС " + (i + 1);
            g.drawString(number, x + (cardW - fm.stringWidth(number)) / 2, top + 78);
            Graphics2D heroPreview=(Graphics2D)g.create();
            heroPreview.translate(x+cardW/2.0,top+128);
            heroPreview.scale(1.45,1.45);
            DesktopActorRenderer.drawHero(heroPreview,0,0,i,0,1,elapsed,false,-1f,false,false,false);
            heroPreview.dispose();
            g.setFont(new Font("Dialog", Font.PLAIN, 12));
            drawCenteredWrapped(g, descriptions[i], x + cardW / 2, top + 190, cardW - 24, 16);
            g.setFont(new Font("Dialog", Font.BOLD, 14));
            String choose = "ВЫБРАТЬ";
            fm = g.getFontMetrics();
            g.drawString(choose, x + (cardW - fm.stringWidth(choose)) / 2, top + cardH - 32);
        }
        centered(g, "ESC — назад", height - 28, 13, new Color(160, 170, 185));
    }

    private void drawCenteredWrapped(Graphics2D g, String text, int centerX, int y, int maxWidth, int lineHeight) {
        String[] words = text.split(" ");
        String line = "";
        int lineY = y;
        for (String word : words) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (g.getFontMetrics().stringWidth(candidate) > maxWidth && !line.isEmpty()) {
                FontMetrics fm = g.getFontMetrics();
                g.setColor(new Color(205, 210, 220));
                g.drawString(line, centerX - fm.stringWidth(line) / 2, lineY);
                line = word;
                lineY += lineHeight;
            } else line = candidate;
        }
        if (!line.isEmpty()) {
            FontMetrics fm = g.getFontMetrics();
            g.setColor(new Color(205, 210, 220));
            g.drawString(line, centerX - fm.stringWidth(line) / 2, lineY);
        }
    }

    private void drawWorld(Graphics2D g) {
        float cameraX = playerX - width * 0.5f
                + DesktopHitFeedback.cameraOffset(shakeTimer, elapsed, 0);
        float cameraY = playerY - height * 0.5f
                + DesktopHitFeedback.cameraOffset(shakeTimer, elapsed, 1);
        int minX = Math.max(0, (int) (cameraX / TILE) - 1);
        int minY = Math.max(0, (int) (cameraY / TILE) - 1);
        int maxX = Math.min(MAP_W - 1, (int) ((cameraX + width) / TILE) + 1);
        int maxY = Math.min(MAP_H - 1, (int) ((cameraY + height) / TILE) + 1);
        for (int y = minY; y <= maxY; y++) for (int x = minX; x <= maxX; x++) {
            int sx = Math.round(x * TILE - cameraX), sy = Math.round(y * TILE - cameraY);
            byte tile = map[y * MAP_W + x];
            graphics.drawTile(g, tile, inTown, x, y, map, MAP_W, MAP_H, sx, sy, (int) TILE,
                    inTown ? 0 : progression.biomeId(floor));
            if (!inTown && tile == WALL && y + 1 < MAP_H && map[(y + 1) * MAP_W + x] != WALL)
                graphics.drawDungeonArchitecture(g, x, y, sx, sy, (int) TILE, progression.biomeId(floor));
            if (!inTown && tile != WALL) {
                graphics.drawDungeonDetail(g, x, y, sx, sy, (int) TILE);
                graphics.drawBiomeFloorProps(g, x, y, sx, sy, (int) TILE, progression.biomeId(floor), elapsed);
            }
        }
        if (inTown) drawTown(g, cameraX, cameraY);
        else { drawDungeonPortal(g, cameraX, cameraY, elapsed); drawDungeonStairs(g, cameraX, cameraY, elapsed); }
        for (DesktopLootSystem.Drop drop : loot.drops()) {
            drawWorldLootDrop(g, drop, cameraX, cameraY, elapsed);
        }
        for (GameEntities.Enemy enemy : enemies) if (!enemy.dead)
            DesktopActorRenderer.drawEnemy(g, enemy, elapsed, cameraX, cameraY);
        if (companion.hired()) {
            float cx = companion.x() - cameraX, cy = companion.y() - cameraY;
            DesktopActorRenderer.drawCompanion(g, cx, cy, companion.type(), elapsed, aimX, aimY);
        }
        float px = playerX - cameraX, py = playerY - cameraY;
        float attackProgress = attackAnimTimer > 0f ? 1f - attackAnimTimer / 0.22f : -1f;
        int[] gearVisualKeys = new int[DesktopLootSystem.SLOT_COUNT];
        int[] gearRarities = new int[DesktopLootSystem.SLOT_COUNT];
        for (int slot = 0; slot < gearVisualKeys.length; slot++) {
            DesktopLootSystem.Item item = loot.equipped(slot);
            if (item != null) {
                int nameKey = item.name == null ? 0 : item.name.hashCode();
                gearVisualKeys[slot] = nameKey ^ (item.setId * 0x45D9F3B)
                        ^ (item.plus * 0x119DE1F3) ^ (item.sockets * 0x3449)
                        ^ (item.gems[0] * 0x27D4EB2D) ^ (item.gems[1] * 0x165667B1);
                if (gearVisualKeys[slot] == 0) gearVisualKeys[slot] = slot + 1;
                gearRarities[slot] = item.rarity;
            }
        }
        DesktopActorRenderer.drawHero(g, px, py, character.heroClass(), heroFacingX, heroFacingY,
                elapsed, heroWalking, attackProgress, dashTime > 0f, hitFlash > 0f, invulnerable > 0f,
                characterAppearanceSeed, gearVisualKeys, gearRarities);
        particles.draw(g, cameraX, cameraY);
        DesktopVfxRenderer.drawWorld(g, width, height, cameraX, cameraY, elapsed, inTown, floor,
                playerX, playerY, enemies, playerShots, enemyShots, loot.drops());
        floatingTexts.draw(g, cameraX, cameraY);
    }

    /** Draws recognizable ground loot instead of indistinguishable colored dots. */
    private void drawWorldLootDrop(Graphics2D g, DesktopLootSystem.Drop drop,
                                   float cameraX, float cameraY, float time) {
        float bob = (float) Math.sin(time * 4.2f + drop.x * 0.031f + drop.y * 0.017f) * 2.2f;
        float sx = drop.x - cameraX, sy = drop.y - cameraY + bob;
        if (drop.kind == 3) {
            g.setColor(new Color(88, 48, 24));
            g.fill(new RoundRectangle2D.Float(sx-11, sy-8, 22, 16, 4, 4));
            g.setColor(new Color(205, 151, 54));
            g.fillRect((int)(sx-12), (int)(sy-5), 24, 4);
            g.fillRect((int)(sx-2), (int)(sy-7), 4, 14);
            g.setColor(new Color(255, 221, 125, 180));
            g.draw(new Ellipse2D.Float(sx-15, sy-12, 30, 24));
            return;
        }
        if (drop.kind == 0) {
            g.setColor(new Color(245, 190, 45, 42));
            g.fill(new Ellipse2D.Float(sx-15, sy-15, 30, 30));
            g.setColor(new Color(116, 72, 22));
            g.fill(new Ellipse2D.Float(sx-7, sy-7, 14, 14));
            g.setColor(new Color(255, 207, 66));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Float(sx-7, sy-7, 14, 14));
            g.drawLine(Math.round(sx-3), Math.round(sy), Math.round(sx+3), Math.round(sy));
            g.drawLine(Math.round(sx), Math.round(sy-3), Math.round(sx), Math.round(sy+3));
            return;
        }
        if (drop.kind == 1) {
            g.setColor(new Color(70, 220, 125, 45));
            g.fill(new Ellipse2D.Float(sx-16, sy-16, 32, 32));
            g.setColor(new Color(24, 91, 56));
            g.fill(new Ellipse2D.Float(sx-8, sy-8, 16, 16));
            g.setColor(new Color(105, 245, 150));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Float(sx-8, sy-8, 16, 16));
            g.fillRoundRect(Math.round(sx-2), Math.round(sy-6), 4, 12, 2, 2);
            g.fillRoundRect(Math.round(sx-6), Math.round(sy-2), 12, 4, 2, 2);
            return;
        }
        int rarity = drop.item == null ? 0 : Math.max(0, Math.min(4, drop.item.rarity));
        Color[] rarityColors = {
                new Color(205, 205, 205), new Color(95, 205, 125),
                new Color(95, 155, 255), new Color(190, 115, 245),
                new Color(255, 177, 75)
        };
        Color glow = rarityColors[rarity];
        g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 38));
        g.fill(new Ellipse2D.Float(sx-22, sy-22, 44, 44));
        g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 95));
        g.setStroke(new BasicStroke(2f));
        g.draw(new Ellipse2D.Float(sx-14, sy-14, 28, 28));
        g.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 65));
        g.drawLine(Math.round(sx), Math.round(sy-25), Math.round(sx), Math.round(sy-15));
        drawItemIcon(g, drop.item, Math.round(sx), Math.round(sy), 11);
        if (drop.item != null) {
            g.setFont(new Font("Dialog", Font.BOLD, 10));
            g.setColor(glow);
            String name = drop.item.name == null ? "" : drop.item.name;
            int labelWidth = g.getFontMetrics().stringWidth(name);
            g.drawString(name, sx-labelWidth/2f, sy-19);
        }
    }

    private void drawDungeonStairs(Graphics2D g,float cameraX,float cameraY,float time) {
        if (stairsX < 0 || stairsY < 0) return;
        float x=stairsX-cameraX,y=stairsY-cameraY;
        float pulse=1f+0.08f*(float)Math.sin(time*4.2f);
        Color glow=stairsActive?new Color(72,185,255,190):new Color(210,80,62,170);
        Graphics2D p=(Graphics2D)g.create();
        try {
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            p.setColor(new Color(glow.getRed(),glow.getGreen(),glow.getBlue(),38));
            p.fill(new Ellipse2D.Float(x-34*pulse,y-22*pulse,68*pulse,44*pulse));
            p.setStroke(new BasicStroke(4f));p.setColor(glow);
            p.draw(new Ellipse2D.Float(x-18*pulse,y-24*pulse,36*pulse,48*pulse));
            p.setStroke(new BasicStroke(2f));p.drawLine((int)(x-10),(int)y,(int)(x+10),(int)y);
            p.drawLine((int)x,(int)(y-10),(int)x,(int)(y+10));
        } finally { p.dispose(); }
    }

    private static final float DUNGEON_PORTAL_X = 26.5f * TILE;
    private static final float DUNGEON_PORTAL_Y = 24.5f * TILE;

    private boolean nearDungeonPortal() {
        return GameMath.distanceSquared(playerX, playerY, DUNGEON_PORTAL_X, DUNGEON_PORTAL_Y) < 68f * 68f;
    }

    private boolean nearStairs() { return GameMath.distanceSquared(playerX, playerY, stairsX, stairsY) < 40f * 40f; }

    static float townPortalChannelSeconds() { return 2.5f; }
    static boolean isBossFloor(int floor) { return floor > 0 && floor % 5 == 0; }
    static boolean stairsAvailable(int floor, boolean bossDefeated) { return !isBossFloor(floor) || bossDefeated; }

    private void nextFloor() {
        if (!stairsActive || inTown) return;
        floor++;
        gold += progression.onFloorReached(floor, level) + progression.takePendingAchievementGold();
        saves.putInt("desktop-best-floor", Math.max(floor, saves.getInt("desktop-best-floor", 1)));
        if (audio != null) audio.play(DesktopAudio.STAIRS);
        generateMap(); spawnWave(); markSeen();
        hp = Math.min(maxHp, hp + maxHp * 0.30f);
        banner = progression.biomeName(floor) + " — ЭТАЖ " + floor; waveBanner = 2.2f;
        saveCampaign();
    }

    static void drawDungeonPortal(Graphics2D g, float cameraX, float cameraY, float time) {
        float x = DUNGEON_PORTAL_X - cameraX, y = DUNGEON_PORTAL_Y - cameraY;
        float pulse = 1f + 0.09f * (float) Math.sin(time * 3.2f);
        Graphics2D p = (Graphics2D) g.create();
        try {
            p.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            p.setColor(new Color(42, 105, 190, 48));
            p.fill(new Ellipse2D.Float(x - 38 * pulse, y - 25 * pulse, 76 * pulse, 50 * pulse));
            p.setColor(new Color(45, 130, 235, 65));
            p.fill(new Ellipse2D.Float(x - 24 * pulse, y - 34 * pulse, 48 * pulse, 68 * pulse));
            p.setStroke(new BasicStroke(5f));
            p.setColor(new Color(76, 158, 255, 220));
            p.draw(new Ellipse2D.Float(x - 20 * pulse, y - 30 * pulse, 40 * pulse, 60 * pulse));
            p.setStroke(new BasicStroke(2f));
            p.setColor(new Color(198, 231, 255, 230));
            p.draw(new Ellipse2D.Float(x - 13 * pulse, y - 23 * pulse, 26 * pulse, 46 * pulse));
            for (int i = 0; i < 6; i++) {
                double angle = time * 0.8 + i * Math.PI / 3.0;
                int sx = Math.round(x + (float) Math.cos(angle) * 29f);
                int sy = Math.round(y + (float) Math.sin(angle) * 37f);
                p.setColor(new Color(155, 215, 255, 210));
                p.fillOval(sx - 3, sy - 3, 6, 6);
            }
            p.setFont(new Font("Dialog", Font.BOLD, 12));
            p.setColor(new Color(224, 240, 255));
            p.drawString("ВЫХОД · F", x - 30, y - 43);
        } finally { p.dispose(); }
    }

    private void drawMiniMap(Graphics2D g) {
        int tile = 3, mapSize = MAP_W * tile, x0 = 24, y0 = 84;
        Graphics2D m = (Graphics2D) g.create();
        try {
            m.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            m.setColor(new Color(5, 8, 13, 205));
            m.fillRoundRect(x0 - 8, y0 - 8, mapSize + 16, mapSize + 34, 12, 12);
            m.setColor(new Color(178, 153, 111, 190));
            m.drawRoundRect(x0 - 8, y0 - 8, mapSize + 16, mapSize + 34, 12, 12);
            for (int y = 0; y < MAP_H; y++) for (int x = 0; x < MAP_W; x++) {
                int tileIndex = y * MAP_W + x;
                if (!inTown && !seen[tileIndex]) continue;
                byte type = map[tileIndex];
                if (type == WALL) m.setColor(inTown ? new Color(65, 75, 82) : new Color(52, 48, 61));
                else if (type == ROCK) m.setColor(new Color(110, 91, 73));
                else m.setColor(inTown ? new Color(116, 105, 83) : new Color(105, 100, 91));
                m.fillRect(x0 + x * tile, y0 + y * tile, tile, tile);
            }
            if (!inTown) {
                int stairTileX = Math.max(0, Math.min(MAP_W - 1, (int) (stairsX / TILE)));
                int stairTileY = Math.max(0, Math.min(MAP_H - 1, (int) (stairsY / TILE)));
                if (stairsX >= 0 && seen[stairTileY * MAP_W + stairTileX]) {
                    m.setColor(stairsActive ? new Color(90,190,255) : new Color(220,90,70));
                    m.fillOval(x0 + Math.round(stairsX / TILE * tile) - 3,
                            y0 + Math.round(stairsY / TILE * tile) - 3, 7, 7);
                }
                int portalTileX = Math.max(0, Math.min(MAP_W - 1, (int) (DUNGEON_PORTAL_X / TILE)));
                int portalTileY = Math.max(0, Math.min(MAP_H - 1, (int) (DUNGEON_PORTAL_Y / TILE)));
                if (seen[portalTileY * MAP_W + portalTileX]) {
                    m.setColor(new Color(95, 190, 255));
                    m.fillOval(x0 + Math.round(DUNGEON_PORTAL_X / TILE * tile) - 3,
                            y0 + Math.round(DUNGEON_PORTAL_Y / TILE * tile) - 3, 7, 7);
                }
                for (GameEntities.Enemy enemy : enemies) if (!enemy.dead) {
                    int enemyTileX = Math.max(0, Math.min(MAP_W - 1, (int) (enemy.x / TILE)));
                    int enemyTileY = Math.max(0, Math.min(MAP_H - 1, (int) (enemy.y / TILE)));
                    if (!seen[enemyTileY * MAP_W + enemyTileX]) continue;
                    m.setColor(enemy.elite || enemy.type == EnemyBrain.BOSS
                            ? new Color(255, 166, 72) : new Color(224, 75, 65));
                    int markerSize = enemy.elite || enemy.type == EnemyBrain.BOSS ? 5 : 3;
                    int markerX = x0 + Math.round(enemy.x / TILE * tile);
                    int markerY = y0 + Math.round(enemy.y / TILE * tile);
                    m.fillOval(markerX - markerSize / 2, markerY - markerSize / 2,
                            markerSize, markerSize);
                }
            } else {
                m.setColor(new Color(100, 190, 255));
                m.fillOval(x0 + mapSize / 2 - 3, y0 + mapSize / 2 - 3, 7, 7);
            }
            m.setColor(Color.WHITE);
            int px = x0 + Math.round(playerX / TILE * tile), py = y0 + Math.round(playerY / TILE * tile);
            m.fillOval(px - 3, py - 3, 7, 7);
            m.setFont(new Font("Dialog", Font.BOLD, 11));
            m.drawString(inTown ? "EMBERFALL" : "КАРТА · ЭТАЖ " + floor, x0, y0 + mapSize + 18);
        } finally { m.dispose(); }
    }

    static int goldAfterDeath(int gold) { return Math.max(0, (int) (Math.max(0,gold) * 0.9f)); }

    static int hudButtonLeft(int width) { return Math.max(12, width - (5 * 58 + 4 * 6) - 16); }
    static int hudButtonIndex(int width,float mx,float my) {
        int left=hudButtonLeft(width);
        if(my<16 || my>48) return -1;
        for(int i=0;i<5;i++) if(mx>=left+i*64 && mx<=left+i*64+58) return i;
        return -1;
    }

    private void toggleAudio() {
        if(audio!=null) {
            audio.setMuted(!audio.isMuted());
            saves.putBoolean("desktop-audio-muted",audio.isMuted());saves.flush();
            if(!audio.isMuted())audio.play(DesktopAudio.CLICK);
        } else {
            boolean muted=saves.getBoolean("desktop-audio-muted",false);
            saves.putBoolean("desktop-audio-muted",!muted);saves.flush();
        }
    }

    private void startTownPortal() {
        if(inTown){banner="ТЫ УЖЕ В ГОРОДЕ";waveBanner=1.2f;return;}
        if(townChannel<=0f){townChannel=townPortalChannelSeconds();banner="ОТКРЫВАЕТСЯ ПОРТАЛ В ГОРОД";waveBanner=1.5f;
            if(audio!=null)audio.play(DesktopAudio.POTION);}
    }

    private boolean handleHudClick(float mx,float my) {
        int index=hudButtonIndex(width,mx,my);
        if(index<0)return false;
        switch(index){
            case 0: characterPanel=1;townNpcPanel=-1;selectedBagSlot=-1;break;
            case 1: characterPanel=2;break;
            case 2: characterPanel=7;break;
            case 3: toggleAudio();break;
            case 4: startTownPortal();break;
            default:return false;
        }
        return true;
    }

    private void handlePauseClick(float mx,float my) {
        int left=width/2-126, top=height/2-10;
        if(hitRect(mx,my,left,top,252,34)){state=1;return;}
        if(hitRect(mx,my,left,top+44,252,34)){toggleAudio();return;}
        if(hitRect(mx,my,left,top+88,252,34)){
            if(!inTown){generateTown();state=1;banner="ВОЗВРАЩЕНИЕ В EMBERFALL";saveCampaign();}
            else state=1;
            return;
        }
        if(hitRect(mx,my,left,top+132,252,34)){state=0;characterPanel=0;}
    }

    private void returnToTownAfterDeath() {
        gold=goldAfterDeath(gold);
        hp=maxHp;resource=0f;townChannel=0f;
        generateTown();state=1;characterPanel=0;deathTimer=0f;
        banner="ВОЗВРАЩЕНИЕ В ГОРОД — ПОТЕРЯНО 10% ЗОЛОТА";waveBanner=2.2f;
        saveCampaign();
    }

    private void drawDeathScreen(Graphics2D g) {
        java.awt.Composite original=g.getComposite();
        float pulse=(float)(Math.sin(elapsed*2.6f)*0.5f+0.5f);
        g.setColor(new Color(8,5,9));g.fillRect(0,0,width,height);
        g.setColor(new Color(105,20,28,48+(int)(pulse*28)));
        g.fillOval(width/2-300,height/2-220,600,440);
        int panelW=Math.min(560,width-32),panelH=250;
        int x=(width-panelW)/2,y=(height-panelH)/2;
        g.setColor(new Color(13,9,15,238));g.fillRoundRect(x,y,panelW,panelH,22,22);
        g.setStroke(new BasicStroke(2f));g.setColor(new Color(145,48,48,210));
        g.drawRoundRect(x,y,panelW,panelH,22,22);
        g.setColor(new Color(220,65,65,30));g.fillOval(width/2-30,y+22,60,60);
        g.setColor(new Color(220,90,80,210));g.setStroke(new BasicStroke(3f));
        g.drawOval(width/2-23,y+29,46,46);
        g.drawLine(width/2-13,y+42,width/2+13,y+64);
        g.drawLine(width/2+13,y+42,width/2-13,y+64);
        centered(g,"ТЫ ПАЛ",height/2-40,38,new Color(225,88,78));
        centered(g,"Этаж "+floor+"   •   Уровень "+level+"   •   Убийств "+kills,
                height/2-8,13,new Color(220,215,215));
        centered(g,"Золото: "+gold,height/2+12,12,new Color(205,185,170));
        if(deathTimer>1.2f){
            drawActionButton(g,"В ГОРОД  —  ПОТЕРЯ 10% ЗОЛОТА",width/2-170,height/2+38,340,42);
            g.setFont(new Font("Dialog",Font.BOLD,11));
            g.setColor(new Color(235,150+(int)(pulse*55),135));
            String hint="ENTER ИЛИ КЛИК — ВЕРНУТЬСЯ В ПЕПЕЛФОЛЛ";
            g.drawString(hint,(width-g.getFontMetrics().stringWidth(hint))/2,y+panelH-14);
        } else {
            centered(g,"ВОССТАНОВЛЕНИЕ...",height/2+68,12,new Color(165,145,145));
        }
        g.setComposite(original);
    }

    private void drawPauseMenu(Graphics2D g) {
        java.awt.Composite original=g.getComposite();
        g.setColor(new Color(3,5,10,205));g.fillRect(0,0,width,height);
        int panelW=Math.min(390,width-36),panelH=286;
        int panelX=(width-panelW)/2,panelY=(height-panelH)/2;
        g.setColor(new Color(10,14,23,245));g.fillRoundRect(panelX,panelY,panelW,panelH,20,20);
        g.setStroke(new BasicStroke(2f));g.setColor(new Color(190,145,85,220));
        g.drawRoundRect(panelX,panelY,panelW,panelH,20,20);
        g.setColor(new Color(255,215,150,28));
        g.fillRoundRect(panelX+12,panelY+12,panelW-24,48,12,12);
        centered(g,"ПАУЗА",height/2-80,30,new Color(255,230,185));
        centered(g,"Путешествие приостановлено",height/2-53,12,new Color(175,188,207));
        int left=width/2-126,top=height/2-10;
        drawActionButton(g,"ПРОДОЛЖИТЬ",left,top,252,34);
        drawActionButton(g,audio!=null&&audio.isMuted()?"ВКЛЮЧИТЬ ЗВУК":"ВЫКЛЮЧИТЬ ЗВУК",left,top+44,252,34);
        drawActionButton(g,"ВЕРНУТЬСЯ В ГОРОД",left,top+88,252,34);
        drawActionButton(g,"В ГЛАВНОЕ МЕНЮ",left,top+132,252,34);
        g.setFont(new Font("Dialog",Font.PLAIN,10));g.setColor(new Color(150,162,181));
        String hint="ESC — продолжить";
        g.drawString(hint,(width-g.getFontMetrics().stringWidth(hint))/2,panelY+panelH-13);
        g.setComposite(original);
    }

    private void drawHudIcon(Graphics2D g,int id,int cx,int cy,Color color) {
        Graphics2D p=(Graphics2D)g.create();
        try{
            p.setColor(color);p.setStroke(new BasicStroke(2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            switch(id){
                case 0:
                    p.drawRoundRect(cx-7,cy-5,14,12,4,4);p.drawArc(cx-4,cy-10,8,9,0,180);
                    p.drawLine(cx-3,cy+1,cx+3,cy+1);break;
                case 1:
                    int[] sx={cx,cx+3,cx+8,cx+4,cx+5,cx,cx-5,cx-4,cx-8,cx-3};
                    int[] sy={cy-9,cy-3,cy-2,cy+1,cy+7,cy+4,cy+7,cy+1,cy-2,cy-3};
                    p.fillPolygon(sx,sy,sx.length);break;
                case 2:
                    p.drawRoundRect(cx-6,cy-8,12,14,3,3);p.drawArc(cx-10,cy-5,8,9,270,180);
                    p.drawArc(cx+2,cy-5,8,9,90,180);p.drawLine(cx-4,cy+7,cx+4,cy+7);break;
                case 3:
                    p.fillPolygon(new int[]{cx-8,cx-3,cx+2,cx+2,cx-3,cx-8},
                            new int[]{cy-3,cy-3,cy-8,cy+8,cy+3,cy+3},6);
                    if(audio!=null&&audio.isMuted()){p.setColor(new Color(255,90,90));p.drawLine(cx+3,cy-6,cx+9,cy+6);}
                    else {p.drawArc(cx-1,cy-7,12,14,-55,110);p.drawArc(cx-4,cy-10,18,20,-55,110);}break;
                default:
                    p.drawOval(cx-8,cy-9,16,18);p.drawArc(cx-5,cy-6,10,12,35,270);
                    p.fillOval(cx-2,cy-2,4,4);break;
            }
        }finally{p.dispose();}
    }

    private void drawItemIcon(Graphics2D g,DesktopLootSystem.Item item,int cx,int cy,int size) {
        int x=cx-size,y=cy-size,diameter=size*2;
        Color rarity=item==null?new Color(90,96,108):new Color[]{
                new Color(135,142,154),new Color(90,190,115),new Color(85,150,230),
                new Color(175,105,225),new Color(235,170,75)
        }[Math.max(0,Math.min(4,item.rarity))];
        g.setColor(new Color(12,15,22,230));g.fillRoundRect(x,y,diameter,diameter,5,5);
        g.setColor(rarity);g.drawRoundRect(x,y,diameter,diameter,5,5);
        if(item==null)return;
        Graphics2D p=(Graphics2D)g.create();
        try{
            p.setColor(rarity);p.setStroke(new BasicStroke(1.8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            switch(item.slot){
                case 0:p.drawLine(cx-5,cy+5,cx+5,cy-5);p.drawLine(cx-5,cy-1,cx-1,cy+5);break;
                case 1:p.drawArc(cx-6,cy-6,12,12,180,180);p.drawLine(cx-6,cy, cx+6,cy);break;
                case 2:p.drawPolygon(new int[]{cx-6,cx-3,cx,cx+3,cx+6,cx+5,cx-5},
                        new int[]{cy-5,cy-6,cy-3,cy-6,cy-5,cy+6,cy+6},7);break;
                case 3:p.drawLine(cx-4,cy-6,cx-4,cy+2);p.drawLine(cx-4,cy+2,cx+5,cy+5);p.drawLine(cx+5,cy+5,cx+5,cy+6);break;
                case 4:p.drawOval(cx-5,cy-5,10,10);p.fillOval(cx-2,cy-7,4,4);break;
                default:p.drawLine(cx-5,cy-6,cx,cy+1);p.drawLine(cx+5,cy-6,cx,cy+1);p.drawPolygon(new int[]{cx, cx+5, cx, cx-5},new int[]{cy,cy+3,cy+7,cy+3},4);break;
            }
        }finally{p.dispose();}
    }

    private void drawHudButton(Graphics2D g,String label,int iconId,int x,int y,int w,int h,boolean active) {
        g.setColor(active?new Color(64,48,32,235):new Color(18,22,31,220));g.fillRoundRect(x,y,w,h,8,8);
        Color iconColor=active?new Color(245,205,135):new Color(185,195,210);
        g.setColor(active?new Color(235,190,115):new Color(120,130,148));g.drawRoundRect(x,y,w,h,8,8);
        drawHudIcon(g,iconId,x+13,y+h/2,iconColor);
        g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(Color.WHITE);
        g.drawString(label,x+25,y+19);
    }

    private void drawOrb(Graphics2D g,int cx,int cy,int radius,float value,Color color,String label) {
        int x=cx-radius,y=cy-radius,diameter=radius*2;
        g.setColor(new Color(8,10,16,220));g.fillOval(x,y,diameter,diameter);
        float ratio=Math.max(0f,Math.min(1f,value));
        g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),210));
        g.fill(new Arc2D.Float(x+3,y+3,diameter-6,diameter-6,90,-360f*ratio,Arc2D.PIE));
        g.setStroke(new BasicStroke(2f));g.setColor(color);g.drawOval(x,y,diameter,diameter);
        g.setFont(new Font("Dialog",Font.BOLD,11));g.setColor(Color.WHITE);
        int tw=g.getFontMetrics().stringWidth(label);g.drawString(label,cx-tw/2,cy+4);
    }

    private void drawHud(Graphics2D g) {
        int cls=Math.max(0,Math.min(2,character.heroClass()));
        int spec=Math.max(0,Math.min(2,character.specialization()));
        Color biomeColor=new Color[]{new Color(189,169,216),new Color(143,203,145),
                new Color(157,217,255),new Color(255,160,120)}[progression.biomeId(floor)];

        g.setColor(new Color(7,10,17,220));g.fillRoundRect(14,14,244,58,12,12);
        g.setColor(new Color(178,153,111,190));g.drawRoundRect(14,14,244,58,12,12);
        g.setFont(new Font("Dialog",Font.BOLD,16));g.setColor(new Color(255,210,74));
        g.drawString(DesktopCharacterSystems.HERO_NAMES[cls]+"  ·  УР. "+level,26,36);
        g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(184,200,232));
        g.drawString(DesktopCharacterSystems.SPECIALIZATIONS[cls][spec],26,55);

        int infoX=width-258;
        g.setColor(new Color(7,10,17,218));g.fillRoundRect(infoX,56,244,70,12,12);
        g.setColor(new Color(biomeColor.getRed(),biomeColor.getGreen(),biomeColor.getBlue(),170));
        g.drawRoundRect(infoX,56,244,70,12,12);
        centeredAt(g,inTown?"EMBERFALL":"ЭТАЖ "+floor,infoX+122,78,15,Color.WHITE);
        centeredAt(g,inTown?"ГОРОД":progression.biomeName(floor),infoX+122,96,11,biomeColor);
        g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(new Color(232,185,35));
        g.drawString("ЗОЛОТО "+gold,infoX+14,115);
        g.setColor(new Color(205,215,228));g.drawString("УБИЙСТВА "+kills,infoX+130,115);

        int buttonLeft=hudButtonLeft(width);
        String[] hudLabels={"СУМКА","ТАЛАНТЫ","ДОСТИЖ.","ЗВУК","ГОРОД"};
        for(int i=0;i<hudLabels.length;i++) drawHudButton(g,hudLabels[i],i,
                buttonLeft+i*64,16,58,32,
                i==0&&characterPanel==1 || i==1&&characterPanel==2 || i==2&&characterPanel==7);

        drawMiniMap(g);
        if(!inTown) {
            int qx=18,qy=276,qw=244,qh=66;
            g.setColor(new Color(7,10,17,210));g.fillRoundRect(qx,qy,qw,qh,10,10);
            g.setColor(new Color(178,153,111,150));g.drawRoundRect(qx,qy,qw,qh,10,10);
            g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(new Color(255,210,74));
            g.drawString("ЗАДАНИЕ",qx+10,qy+17);
            g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(232,224,208));
            String quest=progression.questName();
            if(g.getFontMetrics().stringWidth(quest)>qw-20)quest=quest.substring(0,Math.min(quest.length(),29))+"…";
            g.drawString(quest,qx+10,qy+34);
            g.setColor(new Color(184,200,232));
            g.drawString(progression.questProgress()+"/"+progression.questTarget()
                    +"   Выполнено: "+progression.questsCompleted(),qx+10,qy+51);
        } else {
            g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(220,205,175));
            g.drawString("ОРСК · ВЕЙЛА · ДРОСС · ЭЛОУЭН",18,276);
        }

        int skillY=height-112, skillX=width-250;
        drawSkillKey(g,"Q","НАВЫК",skillX,skillY,skillCooldown,new Color(175,105,225));
        drawSkillKey(g,"E","РЫВОК",skillX+62,skillY,dashCooldown,new Color(85,150,230));
        drawSkillKey(g,"R","ЛЕЧЕНИЕ",skillX+124,skillY,healCooldown,new Color(85,190,115));
        drawSkillKey(g,"P","ЗЕЛЬЕ",skillX+186,skillY,potions<=0?1f:0f,new Color(220,175,75));

        drawOrb(g,width/2-72,height-62,31,hp/Math.max(1f,maxHp),new Color(235,82,82),
                "HP "+(int)hp+"/"+(int)maxHp);
        drawOrb(g,width/2+72,height-62,31,resource/Math.max(1f,maxResource),new Color(85,150,240),
                "RS "+(int)resource);
        g.setColor(new Color(12,14,22,220));g.fillRect(0,height-7,width,7);
        g.setColor(new Color(145,95,215));
        g.fillRect(0,height-6,(int)(width*Math.max(0f,Math.min(1f,xp/(float)Math.max(1,nextXp)))),5);

        if(townChannel>0f) {
            int barW=210,bx=width/2-barW/2,by=height-142;
            g.setColor(new Color(15,20,30,220));g.fillRoundRect(bx,by,barW,15,8,8);
            g.setColor(new Color(95,165,255));
            g.fillRoundRect(bx,by,(int)(barW*(1f-townChannel/townPortalChannelSeconds())),15,8,8);
            centered(g,"ОТКРЫТИЕ ПОРТАЛА",by-7,12,new Color(175,210,255));
        }
        if(audio!=null) {
            g.setFont(new Font("Dialog",Font.BOLD,10));
            g.setColor(audio.isAvailable()?new Color(130,220,150):new Color(255,150,125));
            String sound=audio.isAvailable()?(audio.isMuted()?"ЗВУК: ВЫКЛ":"ЗВУК: ВКЛ"):"ЗВУК НЕДОСТУПЕН";
            g.drawString(sound,18,height-18);
            if(!audio.isAvailable()) {
                g.setFont(new Font("Dialog",Font.PLAIN,9));
                String diagnostic=audio.status();
                if(diagnostic.length()>82)diagnostic=diagnostic.substring(0,79)+"...";
                g.drawString(diagnostic,18,height-34);
            }
        }
        if(waveBanner>0f) {
            g.setFont(new Font("Dialog",Font.BOLD,22));centered(g,banner,54,22,new Color(245,200,125));
        }
    }

    private void drawSkillKey(Graphics2D g,String key,String label,int x,int y,float cooldown,Color color) {
        g.setColor(new Color(5,8,14,220));g.fillRoundRect(x,y,56,62,11,11);
        g.setColor(new Color(color.getRed(),color.getGreen(),color.getBlue(),190));g.drawRoundRect(x,y,56,62,11,11);
        g.setFont(new Font("Dialog",Font.BOLD,19));g.setColor(cooldown>0f?new Color(135,140,150):Color.WHITE);
        int kw=g.getFontMetrics().stringWidth(key);g.drawString(key,x+(56-kw)/2,y+25);
        g.setFont(new Font("Dialog",Font.PLAIN,8));g.setColor(new Color(205,210,220));
        int lw=g.getFontMetrics().stringWidth(label);g.drawString(label,x+(56-lw)/2,y+43);
        if(cooldown>0f) {
            g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(new Color(255,205,145));
            String cd=String.format(java.util.Locale.ROOT,"%.1f",cooldown);
            int cw=g.getFontMetrics().stringWidth(cd);g.drawString(cd,x+(56-cw)/2,y+56);
        }
    }

    private void centeredAt(Graphics2D g,String value,int centerX,int baseline,int size,Color color) {
        g.setFont(new Font("Dialog",Font.BOLD,size));g.setColor(color);
        g.drawString(value,centerX-g.getFontMetrics().stringWidth(value)/2,baseline);
    }

    private void saveCampaign() {
        saves.putBoolean("desktop-campaign-started", true);
        saves.putLong("desktop-character-appearance-seed", characterAppearanceSeed);
        saves.putBoolean("desktop-campaign-in-town", inTown);
        saves.putInt("desktop-campaign-floor", floor);
        saves.putInt("desktop-campaign-level", level);
        saves.putFloat("desktop-campaign-xp", xp);
        saves.putFloat("desktop-campaign-next-xp", nextXp);
        saves.putInt("desktop-campaign-kills", kills);
        saves.putInt("desktop-campaign-gold", gold);
        saves.putInt("desktop-campaign-potions", potions);
        saves.putFloat("desktop-campaign-hp", hp);
        saves.putFloat("desktop-campaign-resource", resource);
        progression.save(saves);
        character.save(saves);
        loot.save(saves);
        companion.save(saves);
        saves.flush();
    }

    private void claimAchievements() {
        int total = 0;
        for (int i = 0; i < DesktopProgression.ACHIEVEMENT_COUNT; i++) {
            total += progression.claimAchievement(i);
        }
        if (total > 0) {
            gold += total;
            banner = "НАГРАДЫ ДОСТИЖЕНИЙ: +" + total + " ЗОЛОТА";
            waveBanner = 2.4f;
            saveCampaign();
        } else {
            banner = "ПОКА НЕТ ГОТОВЫХ ДОСТИЖЕНИЙ";
            waveBanner = 1.2f;
        }
    }

    private static boolean hitRect(float mx,float my,int x,int y,int w,int h) {
        return mx>=x && mx<=x+w && my>=y && my<=y+h;
    }

    private void performUpgradeSelectedItem() {
        int cost=loot.upgradeItem(selectedInventoryItem(),gold);
        if(cost>=0){gold-=cost;recalculateGearStats();banner="КУЗНЕЦ: ПРЕДМЕТ УЛУЧШЕН";saveCampaign();}
        else banner="КУЗНЕЦ: НЕТ ПРЕДМЕТА, ЗОЛОТА ИЛИ ДОСТИГНУТ +5";
        waveBanner=1.6f;
    }

    private void performReforgeSelectedItem() {
        int cost=loot.reforgeItem(selectedInventoryItem(),gold,floor,saves.getInt("desktop-best-floor",1));
        if(cost>=0){gold-=cost;recalculateGearStats();banner="КУЗНЕЦ: СВОЙСТВА ПЕРЕКОВАНЫ";saveCampaign();}
        else banner="КУЗНЕЦ: НЕТ ПОДХОДЯЩЕГО ПРЕДМЕТА ИЛИ ЗОЛОТА";
        waveBanner=1.6f;
    }

    private void performSocketSelectedGem(int type) {
        int cost=loot.socketGem(selectedInventoryItem(),type,gold);
        if(cost>=0){gold-=cost;recalculateGearStats();banner="ЮВЕЛИР: САМОЦВЕТ УСТАНОВЛЕН";saveCampaign();}
        else banner="ЮВЕЛИР: НЕТ СЛОТА ИЛИ ЗОЛОТА";
        waveBanner=1.6f;
    }

    private void performRemoveSelectedGem() {
        if(loot.removeGem(selectedInventoryItem())){recalculateGearStats();banner="ЮВЕЛИР: САМОЦВЕТ СНЯТ";saveCampaign();}
        else banner="ЮВЕЛИР: В ЭТОМ ПРЕДМЕТЕ НЕТ САМОЦВЕТОВ";
        waveBanner=1.5f;
    }

    private void performEquipSelectedItem() {
        DesktopLootSystem.Item item=selectedBagSlot>=0?loot.bagItem(selectedBagSlot):null;
        if(item!=null && loot.equipBagItem(selectedBagSlot)){selectedGearSlot=item.slot;selectedBagSlot=-1;recalculateGearStats();saveCampaign();}
        else banner="ВЫБЕРИ ПРЕДМЕТ В РЮКЗАКЕ";
    }

    private void performSellSelectedItem() {
        if(selectedBagSlot<0){banner="ПРОДАВАТЬ МОЖНО ТОЛЬКО ПРЕДМЕТЫ ИЗ РЮКЗАКА";return;}
        int value=loot.sellBagItem(selectedBagSlot);
        if(value>=0){gold+=value;selectedBagSlot=-1;banner="ПРЕДМЕТ ПРОДАН: +"+value+" ЗОЛОТА";saveCampaign();}
        else banner="ПРЕДМЕТ НЕ НАЙДЕН";
        waveBanner=1.4f;
    }

    private void performUnequipSelectedItem() {
        if(selectedBagSlot>=0){banner="ВЫБЕРИ СЛОТ ЭКИПИРОВКИ, А НЕ ПРЕДМЕТ РЮКЗАКА";return;}
        if(loot.unequipEquipment(selectedGearSlot)){recalculateGearStats();banner="ПРЕДМЕТ СНЯТ";saveCampaign();}
        else banner="НЕ УДАЛОСЬ СНЯТЬ: РЮКЗАК ПУСТОЙ ИЛИ СЛОТ ПУСТ";
        waveBanner=1.4f;
    }

    private void drawActionButton(Graphics2D g,String label,int x,int y,int w,int h) {
        g.setColor(new Color(36,43,56));g.fillRoundRect(x,y,w,h,8,8);
        g.setColor(new Color(178,153,111));g.drawRoundRect(x,y,w,h,8,8);
        g.setFont(new Font("Dialog",Font.BOLD,12));g.setColor(Color.WHITE);
        int tx=x+(w-g.getFontMetrics().stringWidth(label))/2;
        g.drawString(label,tx,y+h/2+4);
    }

    private void drawInventoryPanel(Graphics2D g,int x,int y,int panelW,int panelH) {
        DesktopLootSystem.Item selected = selectedInventoryItem();
        int equipmentX = x + 24, bagX = x + 214, gridY = y + 112;
        int detailX = x + panelW - 382, detailY = y + 78, detailW = 354;
        int cellW = 78, cellH = 72, gap = 9;

        g.setFont(new Font("Dialog",Font.BOLD,12));
        g.setColor(new Color(205,170,112));
        g.drawString("ЭКИПИРОВКА",equipmentX, y+91);
        g.drawString("СУМКА  •  СТРАНИЦА "+(bagPage+1)+" / 4",bagX, y+91);

        for(int i=0;i<DesktopCharacterSystems.EQUIPMENT_SLOTS;i++) {
            int sx=equipmentX+(i%2)*(cellW+gap), sy=gridY+(i/2)*(cellH+gap);
            drawInventorySlotCard(g,sx,sy,cellW,cellH,loot.equipped(i),
                    selectedBagSlot<0&&selectedGearSlot==i,"СЛОТ "+(i+1),i);
        }
        for(int i=0;i<6;i++) {
            int sx=bagX+(i%3)*(cellW+gap), sy=gridY+(i/3)*(cellH+gap);
            DesktopLootSystem.Item item=loot.bagItem(bagPage*6+i);
            drawInventorySlotCard(g,sx,sy,cellW,cellH,item,selectedBagSlot==bagPage*6+i,
                    item==null?"ПУСТО":"",-1);
        }

        drawActionButton(g,"◀",bagX,gridY+2*(cellH+gap)+4,34,27);
        drawActionButton(g,"▶",bagX+3*(cellW+gap)-34,gridY+2*(cellH+gap)+4,34,27);
        g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(165,175,190));
        String pageHint="PgUp / PgDn";
        g.drawString(pageHint,bagX+92,gridY+2*(cellH+gap)+22);

        g.setColor(new Color(178,153,111,190));
        g.drawRoundRect(detailX-12,detailY-18,detailW+22,panelH-112,12,12);
        g.setColor(new Color(210,215,225));
        g.setFont(new Font("Dialog",Font.BOLD,12));
        g.drawString("ПРЕДМЕТ И ХАРАКТЕРИСТИКИ",detailX,detailY-2);
        drawItemDetail(g,selected,detailX,detailY+12,detailW);

        int actionY=y+panelH-98;
        if(townNpcPanel==0) {
            drawActionButton(g,"УЛУЧШИТЬ",detailX,actionY,166,30);
            drawActionButton(g,"ПЕРЕКОВАТЬ",detailX+178,actionY,166,30);
        } else if(townNpcPanel==1) {
            drawActionButton(g,loot.selectedGemTierName(),detailX,actionY,166,30);
            drawActionButton(g,"СНЯТЬ КАМЕНЬ",detailX+178,actionY,166,30);
            String[] gems={"РУБИН","ИЗУМРУД","САПФИР","ТОПАЗ"};
            Color[] gemColors={new Color(220,75,78),new Color(85,190,112),new Color(90,145,235),new Color(220,180,70)};
            for(int i=0;i<4;i++) {
                int gx=detailX+i*86, gy=actionY+36;
                drawActionButton(g,gems[i],gx,gy,80,27);
                int cx=gx+10, cy=gy+13;
                java.awt.Polygon gemIcon=new java.awt.Polygon(
                        new int[]{cx,cx+6,cx+8,cx+4,cx-2},
                        new int[]{cy-7,cy-5,cy+1,cy+8,cy+1},5);
                g.setColor(gemColors[i]);g.fillPolygon(gemIcon);
                g.setColor(new Color(255,255,255,155));g.drawLine(cx,cy-5,cx+3,cy-3);
            }
        } else {
            drawActionButton(g,"НАДЕТЬ",detailX,actionY,166,30);
            drawActionButton(g,"ПРОДАТЬ",detailX+178,actionY,166,30);
            drawActionButton(g,"СНЯТЬ ЭКИПИРОВКУ",detailX,actionY+36,344,27);
        }

        g.setFont(new Font("Dialog",Font.BOLD,13));g.setColor(new Color(232,185,35));
        g.drawString("ЗОЛОТО: "+gold,equipmentX,y+panelH-34);
        g.setFont(new Font("Dialog",Font.PLAIN,12));g.setColor(new Color(205,215,228));
        DesktopLootSystem.Stats stats=currentStats();
        g.drawString("Урон "+Math.round(playerBaseDamage(stats))+"   Броня "+Math.round(stats.armor)+"   Здоровье "+Math.round(maxHp),
                equipmentX+125,y+panelH-34);
        g.setFont(new Font("Dialog",Font.PLAIN,10));g.setColor(new Color(145,155,172));
        g.drawString("Клик — выбрать предмет  •  ENTER — надеть  •  DELETE — продать  •  BACKSPACE — снять",
                equipmentX,y+panelH-14);
    }

    private void drawInventorySlotCard(Graphics2D g,int x,int y,int w,int h,
                                       DesktopLootSystem.Item item,boolean selected,String emptyLabel,int equipmentSlot) {
        Color rarity=item==null?new Color(75,82,96):new Color[]{
                new Color(135,142,154),new Color(90,190,115),new Color(85,150,230),
                new Color(175,105,225),new Color(235,170,75)
        }[Math.max(0,Math.min(4,item.rarity))];
        g.setColor(new Color(5,8,14,225));g.fillRoundRect(x+2,y+3,w,h,10,10);
        g.setColor(new Color(24,27,38,238));g.fillRoundRect(x,y,w,h,10,10);
        g.setColor(new Color(rarity.getRed(),rarity.getGreen(),rarity.getBlue(),item==null?100:75));
        g.fillRoundRect(x+3,y+3,w-6,h-6,8,8);
        g.setStroke(new BasicStroke(selected?3f:1.5f));
        g.setColor(selected?new Color(255,224,145):rarity);
        g.drawRoundRect(x,y,w,h,10,10);
        if(item!=null) drawItemIcon(g,item,x+w/2,y+29,15);
        else if(equipmentSlot>=0) drawEquipmentSlotIcon(g,x+w/2,y+29,equipmentSlot,17);
        else drawItemIcon(g,null,x+w/2,y+29,15);
        g.setFont(new Font("Dialog",Font.BOLD,9));
        g.setColor(item==null?new Color(112,118,132):new Color(225,226,232));
        String label=item==null?emptyLabel:item.name;
        if(label.length()>13)label=label.substring(0,12)+"…";
        int tw=g.getFontMetrics().stringWidth(label);
        g.drawString(label,x+(w-tw)/2,y+h-8);
        if(item!=null&&item.plus>0) {
            g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(new Color(255,225,155));
            g.drawString("+"+item.plus,x+w-23,y+13);
        }
        if(item!=null&&item.sockets>0) {
            for(int k=0;k<Math.min(2,item.sockets);k++) {
                int gem=item.gems[k];
                Color gemColor=gem>0?new Color[]{new Color(225,75,75),new Color(90,195,115),
                        new Color(90,145,235),new Color(220,185,75)}[Math.max(0,Math.min(3,(gem-1)/3))]
                        :new Color(100,105,118);
                g.setColor(gemColor);g.fillOval(x+7+k*12,y+7,7,7);
            }
        }
    }

    private void drawEquipmentSlotIcon(Graphics2D g,int cx,int cy,int slot,int size) {
        Graphics2D p=(Graphics2D)g.create();
        try {
            p.setColor(new Color(112,122,142,190));
            p.setStroke(new BasicStroke(2f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
            switch(slot) {
                case 0:
                    p.drawLine(cx-size/2,cy+size/2,cx+size/2,cy-size/2);
                    p.drawLine(cx-size/2,cy-size/3,cx-size/4,cy+size/2);
                    p.drawLine(cx-size/2,cy-size/3,cx-size/3,cy-size/2);
                    break;
                case 1:
                    p.drawArc(cx-size/2,cy-size/2,size,size,0,180);
                    p.drawLine(cx-size/2,cy,cx+size/2,cy);
                    p.drawLine(cx-size/2,cy,cx-size/2,cy+size/3);
                    p.drawLine(cx+size/2,cy,cx+size/2,cy+size/3);
                    break;
                case 2:
                    p.drawPolygon(new int[]{cx-size/2,cx-size/4,cx,cx+size/4,cx+size/2,cx+size/3,cx-size/3},
                            new int[]{cy-size/3,cy-size/2,cy-size/3,cy-size/2,cy-size/3,cy+size/2,cy+size/2},7);
                    break;
                case 3:
                    p.drawLine(cx-size/3,cy-size/2,cx-size/3,cy+size/4);
                    p.drawLine(cx-size/3,cy+size/4,cx+size/2,cy+size/3);
                    p.drawLine(cx+size/2,cy+size/3,cx+size/2,cy+size/2);
                    p.drawLine(cx+size/2,cy+size/2,cx-size/3,cy+size/2);
                    break;
                case 4:
                    p.drawOval(cx-size/3,cy-size/3,size*2/3,size*2/3);
                    p.drawOval(cx-size/6,cy-size/6,size/3,size/3);
                    break;
                default:
                    p.drawArc(cx-size/3,cy-size/2,size*2/3,size/2,180,180);
                    p.drawLine(cx,cy-size/4,cx,cy+size/4);
                    p.drawPolygon(new int[]{cx,cx+size/3,cx,cx-size/3},
                            new int[]{cy+size/4,cy+size/2,cy+size*2/3,cy+size/2},4);
                    break;
            }
        } finally { p.dispose(); }
    }

    private void drawItemDetail(Graphics2D g,DesktopLootSystem.Item item,int x,int y,int width) {
        g.setFont(new Font("Dialog",Font.BOLD,15));g.setColor(new Color(235,205,145));
        if(item==null){g.drawString("ВЫБЕРИ ПРЕДМЕТ",x,y+24);return;}
        String name=item.name.length()>27?item.name.substring(0,24)+"...":item.name;
        g.drawString(name,x,y+20);
        drawItemIcon(g,item,x+width-16,y+16,12);
        g.setFont(new Font("Dialog",Font.PLAIN,12));g.setColor(new Color(210,215,225));
        g.drawString(item.rarityName()+"  |  +"+item.plus+"  |  Цена продажи: "+loot.sellValue(item),x,y+42);
        String primary;
        switch(item.slot) {
            case 0: primary="Урон"; break;
            case 4: primary="Шанс крит. удара"; break;
            case 5: primary="Здоровье"; break;
            default: primary="Броня"; break;
        }
        g.drawString(primary+": +"+Math.round(item.value)+"  |  Слоты камней: "+item.sockets,x,y+62);
        String[] affixNames={"Урон","Скорость передвижения","Здоровье","Броня","Похищение жизни"};
        int line=0;
        for(int i=0;i<item.affixCount&&i<3;i++){
            String suffix=(item.affixType[i]==0||item.affixType[i]==1||item.affixType[i]==4)?"%":"";
            String affix=affixNames[Math.max(0,Math.min(4,item.affixType[i]))]+" +"+Math.round(item.affixValue[i])+suffix;
            g.setColor(new Color(143,176,255));
            g.drawString(affix,x,y+84+line*19);line++;
        }
        if(item.uniqueEffect>=0) {
            String[] unique={"Уникально: +12% к урону","Уникально: +18% к здоровью",
                    "Уникально: +8% к скорости","Уникально: +2.5% к похищению жизни"};
            g.setColor(new Color(255,180,92));
            g.drawString(unique[Math.max(0,Math.min(3,item.uniqueEffect))],x,y+84+line*19);line++;
        }
        if(item.setId>=0&&item.setId<4) {
            String[] sets={"Сердце углей","Клятва титана","Ветрокрыл","Похититель душ"};
            int count=0;
            for(int i=0;i<DesktopCharacterSystems.EQUIPMENT_SLOTS;i++){
                DesktopLootSystem.Item worn=loot.equipped(i);
                if(worn!=null&&worn.setId==item.setId)count++;
            }
            g.setColor(new Color(255,211,106));
            String set="Комплект "+sets[item.setId]+" — надето "+count+"/4";
            if(set.length()>43)set=set.substring(0,40)+"...";
            g.drawString(set,x,y+84+line*19);line++;
            g.setFont(new Font("Dialog",Font.PLAIN,10));g.setColor(new Color(190,170,130));
            g.drawString("Бонусы комплекта: 2 и 4 предмета",x,y+84+line*17);line++;
        }
        if(item.sockets>0){
            String gems=loot.gemSummary(item);
            if(gems.length()>36)gems=gems.substring(0,33)+"...";
            g.setColor(new Color(160,205,235));
            g.drawString("Самоцветы: "+gems,x,y+84+line*19);
        }
    }

    private void handleCharacterPanelClick(float mx, float my) {
        if(characterPanel==4){
            int sw=Math.min(700,width-32),sh=Math.min(350,height-32);
            int sx=(width-sw)/2,sy=(height-sh)/2;
            if(hitRect(mx,my,sx+sw-52,sy+12,40,30)){characterPanel=0;townNpcPanel=-1;return;}
            if(hitRect(mx,my,sx+sw-250,sy+sh-58,104,34)){storyPage=Math.max(0,storyPage-1);return;}
            if(hitRect(mx,my,sx+sw-136,sy+sh-58,110,34)){
                if(storyPage<3)storyPage++;else{characterPanel=0;townNpcPanel=-1;}
                return;
            }
            return;
        }
        int panelW = characterPanelWidth(), panelH = characterPanelHeight();
        int x = (width - panelW) / 2, y = (height - panelH) / 2;
        if (hitRect(mx,my,x+panelW-52,y+10,40,30)) { characterPanel=0; townNpcPanel=-1; return; }
        if (characterPanel == 8) {
            if (mx < x + panelW / 2f) selectedPortalFloor = clampPortalFloor(selectedPortalFloor - 1, floor, saves.getInt("desktop-best-floor", 1));
            else selectedPortalFloor = clampPortalFloor(selectedPortalFloor + 1, floor, saves.getInt("desktop-best-floor", 1));
            return;
        }
        if(characterPanel==3){
            int panelW2=Math.min(760,width-48),panelH2=Math.min(430,height-64);
            int px=(width-panelW2)/2,py=(height-panelH2)/2;
            int gap=12,cardW=(panelW2-48-2*gap)/3,cardY=py+136;
            for(int i=0;i<3;i++)if(hitRect(mx,my,px+24+i*(cardW+gap),cardY,cardW,112)){
                if(companion.hire(i,level,gold)){gold-=companion.hireCost(level);banner="СПУТНИК НАНЯТ: "+DesktopCompanionSystem.NAMES[i];saveCampaign();}
                else banner="НЕДОСТАТОЧНО ЗОЛОТА ИЛИ СПУТНИК УЖЕ НАНЯТ";
                waveBanner=1.6f;return;
            }
            if(hitRect(mx,my,px+24,py+270,Math.min(260,panelW2/2-36),38)){
                int cost=companion.trainCost();
                if(companion.train(gold)){gold-=cost;banner="СПУТНИК ОБУЧЕН: РАНГ "+companion.rank();saveCampaign();}
                else banner="НЕТ СПУТНИКА, ЗОЛОТА ИЛИ ДОСТИГНУТ РАНГ 5";
                waveBanner=1.6f;return;
            }
            if(hitRect(mx,my,px+panelW2-284,py+270,260,38)){
                companion.dismiss();banner="СПУТНИК ОТПУЩЕН";waveBanner=1.4f;saveCampaign();return;
            }
            return;
        }
        if (characterPanel == 6) {
            for (int i = 0; i < DesktopCharacterSystems.HERO_COUNT; i++) {
                int top = y + 100 + i * 70;
                if (my >= top && my <= top + 54 && character.chooseHero(i)) {
                    recalculateGearStats(); characterPanel = 0;
                    banner = "КЛАСС: " + DesktopCharacterSystems.HERO_NAMES[i]; saveCampaign(); return;
                }
            }
            return;
        }
        if (characterPanel == 5) {
            for (int i = 0; i < DesktopCharacterSystems.SPEC_COUNT; i++) {
                int top = y + 104 + i * 70;
                if (my >= top && my <= top + 58 && inTown && character.chooseSpecialization(i)) {
                    recalculateGearStats(); saveCampaign(); banner = "СПЕЦИАЛИЗАЦИЯ: " + DesktopCharacterSystems.SPECIALIZATIONS[character.heroClass()][i]; return;
                }
            }
            return;
        }
        if (characterPanel == 1) {
            int equipmentX=x+24, bagX=x+214, gridY=y+112, cellW=78, cellH=72, gap=9;
            for (int i=0;i<DesktopCharacterSystems.EQUIPMENT_SLOTS;i++) {
                int sx=equipmentX+(i%2)*(cellW+gap), sy=gridY+(i/2)*(cellH+gap);
                if(hitRect(mx,my,sx,sy,cellW,cellH)){selectedGearSlot=i;selectedBagSlot=-1;return;}
            }
            for (int i=0;i<6;i++) {
                int sx=bagX+(i%3)*(cellW+gap), sy=gridY+(i/3)*(cellH+gap);
                if(hitRect(mx,my,sx,sy,cellW,cellH)){selectedBagSlot=bagPage*6+i;return;}
            }
            if(hitRect(mx,my,bagX,gridY+2*(cellH+gap)+4,34,27)){
                bagPage=(bagPage+3)%4;selectedBagSlot=-1;return;
            }
            if(hitRect(mx,my,bagX+3*(cellW+gap)-34,gridY+2*(cellH+gap)+4,34,27)){
                bagPage=(bagPage+1)%4;selectedBagSlot=-1;return;
            }
            int detailX=x+panelW-382, actionY=y+panelH-98;
            if(townNpcPanel==0) {
                if(hitRect(mx,my,detailX,actionY,166,30)){performUpgradeSelectedItem();return;}
                if(hitRect(mx,my,detailX+178,actionY,166,30)){performReforgeSelectedItem();return;}
            } else if(townNpcPanel==1) {
                if(hitRect(mx,my,detailX,actionY,166,30)){loot.cycleGemTier();banner="ЮВЕЛИР: "+loot.selectedGemTierName();waveBanner=1.2f;return;}
                if(hitRect(mx,my,detailX+178,actionY,166,30)){performRemoveSelectedGem();return;}
                for(int i=0;i<4;i++)if(hitRect(mx,my,detailX+i*86,actionY+36,80,27)){performSocketSelectedGem(i);return;}
            } else {
                if(hitRect(mx,my,detailX,actionY,166,30)){performEquipSelectedItem();return;}
                if(hitRect(mx,my,detailX+178,actionY,166,30)){performSellSelectedItem();return;}
                if(hitRect(mx,my,detailX,actionY+36,344,27)){performUnequipSelectedItem();return;}
            }
            return;
        }
        if (characterPanel != 2) return;
        if (mx >= x + panelW - 164 && mx <= x + panelW - 24 && my >= y + 48 && my <= y + 80) {
            int cost = character.resetTalents(level, gold);
            if (cost > 0) { gold -= cost; recalculateGearStats(); saveCampaign(); banner = "ТАЛАНТЫ СБРОШЕНЫ"; }
            else banner = cost == 0 ? "НЕТ ИЗУЧЕННЫХ ТАЛАНТОВ" : "НЕДОСТАТОЧНО ЗОЛОТА ДЛЯ СБРОСА";
            waveBanner = 1.6f; return;
        }
        for (int i = 0; i < DesktopCharacterSystems.TALENT_COUNT; i++) {
            int col = i / 4, row = i % 4;
            int left = x + 20 + col * (panelW / 3);
            int top = y + 88 + row * 42;
            if (mx >= left && mx <= left + panelW / 3 - 8 && my >= top && my <= top + 34) {
                if (character.upgradeTalent(i, level)) {
                    banner = "ТАЛАНТ УЛУЧШЕН: " + DesktopCharacterSystems.TALENT_NAMES[i];
                    waveBanner = 1.8f; saveCampaign();
                } else {
                    banner = "НЕДОСТАТОЧНО ОЧКОВ ИЛИ НЕ ОТКРЫТ РАНГ";
                    waveBanner = 1.4f;
                }
                return;
            }
        }
    }

    private int characterPanelWidth() {
        int preferred = characterPanel == 1 ? 940 : 820;
        return Math.max(360, Math.min(preferred, width - 32));
    }

    private int characterPanelHeight() {
        int preferred = characterPanel == 1 ? 640 : 560;
        return Math.max(300, Math.min(preferred, height - 40));
    }

    private void drawChoiceCard(Graphics2D g,int x,int y,int w,int h,String title,String description,
                                 boolean selected,Color accent,int number) {
        g.setColor(new Color(19,24,35));g.fillRoundRect(x,y,w,h,10,10);
        g.setColor(selected?new Color(245,205,125):accent);
        g.setStroke(new BasicStroke(selected?2.5f:1.2f));g.drawRoundRect(x,y,w,h,10,10);
        g.setColor(accent);g.fillOval(x+12,y+12,28,28);
        g.setFont(new Font("Dialog",Font.BOLD,13));g.setColor(new Color(14,18,26));
        String n=Integer.toString(number);int nw=g.getFontMetrics().stringWidth(n);
        g.drawString(n,x+26-nw/2,y+31);
        g.setFont(new Font("Dialog",Font.BOLD,14));g.setColor(Color.WHITE);
        g.drawString(title,x+52,y+23);
        g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(185,198,218));
        g.drawString(description,x+52,y+41);
        if(selected){
            g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(new Color(255,220,145));
            g.drawString("ВЫБРАНО",x+w-90,y+22);
        }
    }

    private void drawCharacterPanel(Graphics2D g) {
        int panelW = characterPanelWidth(), panelH = characterPanelHeight();
        int x = (width - panelW) / 2, y = (height - panelH) / 2;
        Shape oldClip=g.getClip();
        g.setClip(new RoundRectangle2D.Float(x,y,panelW,panelH,18,18));
        graphics.drawPanel(g,x,y,panelW,panelH);
        g.setColor(new Color(8,10,16,150));g.fillRect(x,y,panelW,panelH);
        g.setClip(oldClip);
        g.setColor(new Color(205, 160, 95)); g.drawRoundRect(x, y, panelW, panelH, 18, 18);
        drawActionButton(g,"X",x+panelW-52,y+10,40,30);
        g.setFont(new Font("Dialog", Font.BOLD, 22)); g.setColor(Color.WHITE);
        String panelTitle = characterPanel == 1
                ? (townNpcPanel == 0 ? "ОРСК — КУЗНЕЦ" : (townNpcPanel == 1 ? "ВЕЙЛА — ЮВЕЛИР" : "ИНВЕНТАРЬ И СНАРЯЖЕНИЕ"))
                : (characterPanel == 5 ? "СПЕЦИАЛИЗАЦИЯ" : (characterPanel == 6 ? "ВЫБОР КЛАССА"
                : (characterPanel == 7 ? "ДОСТИЖЕНИЯ" : (characterPanel == 8 ? "ПОРТАЛ — ВЫБОР ЭТАЖА" : "ДРЕВО ТАЛАНТОВ"))));
        g.drawString(panelTitle, x + 24, y + 38);
        g.setFont(new Font("Dialog", Font.PLAIN, 15)); g.setColor(new Color(210, 215, 225));
        if (characterPanel == 1) {
            drawInventoryPanel(g, x, y, panelW, panelH);
        } else if (characterPanel == 6) {
            g.setFont(new Font("Dialog",Font.PLAIN,13));g.setColor(new Color(185,198,218));
            g.drawString("Выбери героя кампании. Текущий класс отмечен золотой рамкой.",x+24,y+72);
            String[] classes={"ВОИН","МАГ","ЛОВЧИЙ"};
            String[] details={"Ближний бой • ярость за попадания","Магия • восстановление энергии","Скорость • поддержка спутников"};
            Color[] accents={new Color(210,145,95),new Color(145,125,225),new Color(105,185,155)};
            for(int i=0;i<3;i++){
                int top=y+100+i*70;boolean active=character.heroClass()==i;
                drawChoiceCard(g,x+24,top,panelW-48,54,classes[i],details[i],active,accents[i],i+1);
            }
            g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(160,172,192));
            g.drawString("1–3 — выбрать | H — закрыть (смена доступна в Emberfall)",x+24,y+panelH-28);
        } else if (characterPanel == 5) {
            g.setFont(new Font("Dialog",Font.PLAIN,13));g.setColor(new Color(185,198,218));
            g.drawString("Специализация меняет стиль боя. Смена доступна только в городе.",x+24,y+72);
            String[] descriptions=specializationDescriptions(character.heroClass());
            for(int i=0;i<DesktopCharacterSystems.SPEC_COUNT;i++){
                int top=y+104+i*70;boolean active=character.specialization()==i;
                drawChoiceCard(g,x+24,top,panelW-48,58,
                        DesktopCharacterSystems.SPECIALIZATIONS[character.heroClass()][i],
                        descriptions[i],active,new Color(145,170,215),i+1);
            }
            g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(160,172,192));
            g.drawString("1–3 — выбрать | S — закрыть (смена доступна в Emberfall)",x+24,y+panelH-28);
        } else if (characterPanel == 8) {
            int highest = Math.max(floor, saves.getInt("desktop-best-floor", 1));
            g.drawString("Выбери любой открытый этаж подземелья.", x + 24, y + 84);
            g.setFont(new Font("Dialog", Font.BOLD, 38));
            centered(g, "ЭТАЖ " + selectedPortalFloor, y + 172, 38, new Color(225, 180, 105));
            g.setFont(new Font("Dialog", Font.PLAIN, 16));
            centered(g, "Доступно: 1 — " + highest, y + 210, 16, new Color(210, 215, 225));
            centered(g, "← / → или A / D — выбрать   ENTER — войти   ESC — назад", y + panelH - 34, 14, Color.WHITE);
        } else if (characterPanel == 7) {
            g.setFont(new Font("Dialog",Font.PLAIN,12));g.setColor(new Color(185,198,218));
            g.drawString("Испытания кампании • награды начисляются автоматически",x+24,y+72);
            int count=DesktopProgression.ACHIEVEMENT_COUNT;
            int rowH=Math.max(26,Math.min(38,(panelH-126)/Math.max(1,count)));
            for(int i=0;i<count;i++){
                int top=y+88+i*rowH;
                boolean done=progression.achievementClaimed(i);
                int target=Math.max(1,progression.achievementTarget(i));
                float ratio=Math.max(0f,Math.min(1f,progression.achievementProgress(i)/(float)target));
                g.setColor(new Color(20,25,36));g.fillRoundRect(x+24,top,panelW-48,rowH-4,8,8);
                g.setColor(done?new Color(110,185,130):new Color(95,125,170));g.drawRoundRect(x+24,top,panelW-48,rowH-4,8,8);
                g.setFont(new Font("Dialog",Font.BOLD,11));g.setColor(done?new Color(150,220,160):Color.WHITE);
                g.drawString(progression.achievementName(i),x+36,top+14);
                String status=done?"ВЫПОЛНЕНО":" "+progression.achievementProgress(i)+"/"+target;
                g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(new Color(235,195,120));
                String reward=status+"   +"+progression.achievementReward(i)+" зол.";
                int rw=g.getFontMetrics().stringWidth(reward);g.drawString(reward,x+panelW-36-rw,top+14);
                g.setColor(new Color(8,12,18));g.fillRoundRect(x+36,top+rowH-11,panelW-72,4,4,4);
                g.setColor(done?new Color(115,195,135):new Color(105,155,220));
                g.fillRoundRect(x+36,top+rowH-11,(int)((panelW-72)*ratio),4,4,4);
            }
        } else {
            g.setFont(new Font("Dialog",Font.PLAIN,12));g.setColor(new Color(185,198,218));
            g.drawString("Очки талантов: "+character.talentPoints()+"   •   1 очко за уровень",x+24,y+72);
            drawActionButton(g,"СБРОС  •  "+(50*level)+" ЗОЛ.",x+panelW-210,y+48,184,32);
            String[] branchNames=DesktopCharacterSystems.TALENT_BRANCHES;
            Color[] branchColors={new Color(205,150,95),new Color(125,170,225),new Color(155,135,210)};
            for(int i=0;i<DesktopCharacterSystems.TALENT_COUNT;i++){
                int col=i/4,row=i%4;
                int left=x+20+col*(panelW/3),top=y+88+row*42,w=panelW/3-8;
                int rank=character.talentRank(i);
                g.setColor(new Color(19,24,35));g.fillRoundRect(left,top,w,34,8,8);
                g.setColor(branchColors[Math.min(2,col)]);g.drawRoundRect(left,top,w,34,8,8);
                g.setColor(branchColors[Math.min(2,col)]);g.fillOval(left+8,top+10,13,13);
                g.setFont(new Font("Dialog",Font.BOLD,10));g.setColor(Color.WHITE);
                String name=DesktopCharacterSystems.TALENT_NAMES[i];
                if(name.length()>22)name=name.substring(0,20)+"…";
                g.drawString(name,left+28,top+14);
                g.setFont(new Font("Dialog",Font.BOLD,9));g.setColor(new Color(235,205,145));
                g.drawString(rank+"/3",left+w-28,top+14);
                for(int pip=0;pip<3;pip++){
                    g.setColor(pip<rank?branchColors[Math.min(2,col)]:new Color(70,78,94));
                    g.fillRoundRect(left+28+pip*10,top+22,7,4,2,2);
                }
            }
            g.setFont(new Font("Dialog",Font.PLAIN,10));g.setColor(new Color(160,172,192));
            g.drawString("Клик по узлу — улучшить • Клик по «Сброс» — вернуть очки • T — закрыть",x+24,y+panelH-28);
        }
    }


    /** Builds Emberfall as a safe hub with four service NPCs and a dungeon portal. */
    private void generateTown() {
        DesktopTownSystem.generate(map, MAP_W, MAP_H);
        java.util.Arrays.fill(seen, true);
        townChannel = 0f; stairsActive = false; bossFloor = false;
        stairsX = stairsY = -1000f; dungeonRooms = new int[0][4];
        inTown = true;
        movePath.clear(); movePathIndex = 0;
        townNpcPanel = -1;
        characterPanel = 0;
        playerX = DesktopTownSystem.spawnX(MAP_W, TILE);
        playerY = DesktopTownSystem.spawnY(MAP_H, TILE);
        companion.place(playerX, playerY);
        enemies.clear();
        playerShots.clear();
        enemyShots.clear();
        hp = maxHp;
        saveCampaign();
    }

    static int clampPortalFloor(int selected, int currentFloor, int bestFloor) {
        int highest = Math.max(1, Math.max(currentFloor, bestFloor));
        return Math.max(1, Math.min(highest, selected));
    }

    private void updatePortalSelection(boolean left, boolean right, boolean confirm) {
        int highest = Math.max(floor, saves.getInt("desktop-best-floor", 1));
        if (left && !previousPortalLeft) selectedPortalFloor = clampPortalFloor(selectedPortalFloor - 1, floor, highest);
        if (right && !previousPortalRight) selectedPortalFloor = clampPortalFloor(selectedPortalFloor + 1, floor, highest);
        if (confirm && !previousPortalConfirm) enterSelectedFloor();
    }

    private void enterSelectedFloor() {
        floor = clampPortalFloor(selectedPortalFloor, floor, saves.getInt("desktop-best-floor", 1));
        inTown = false; characterPanel = 0; townNpcPanel = -1;
        movePath.clear(); movePathIndex = 0;
        playerX = MAP_W * TILE * 0.5f; playerY = MAP_H * TILE * 0.5f;
        generateMap(); markSeen(); spawnWave();
        banner = "ПОДЗЕМЕЛЬЕ — ЭТАЖ " + floor; waveBanner = 2.2f;
        saveCampaign();
    }

    static void revealMap(boolean[] explored, int width, int height, int centerX, int centerY) {
        if (explored == null || width <= 0 || height <= 0 || explored.length < width * height) return;
        for (int y = centerY - 6; y <= centerY + 6; y++) for (int x = centerX - 6; x <= centerX + 6; x++) {
            if (x < 0 || y < 0 || x >= width || y >= height) continue;
            int dx = x - centerX, dy = y - centerY;
            if (dx * dx + dy * dy <= 38) explored[y * width + x] = true;
        }
    }

    private void markSeen() {
        revealMap(seen, MAP_W, MAP_H, (int) (playerX / TILE), (int) (playerY / TILE));
    }

    private void updateTown(boolean interact) {
        if (!interact) return;
        int npc = DesktopTownSystem.nearbyNpc(playerX, playerY, TILE);
        if (npc >= 0) {
            townNpcPanel = npc;
            switch (npc) {
                case DesktopTownSystem.SMITH:
                case DesktopTownSystem.JEWELER:
                    characterPanel = 1;
                    break;
                case DesktopTownSystem.MERCENARY_CAPTAIN:
                    characterPanel = 3;
                    break;
                case DesktopTownSystem.SAGE:
                    storyPage = 0;
                    characterPanel = 4;
                    break;
                default:
                    characterPanel = 0;
            }
            banner = DesktopTownSystem.NPC_NAMES[npc];
            waveBanner = 1.5f;
            return;
        }
        if (DesktopTownSystem.nearPortal(playerX, playerY, TILE)) {
            selectedPortalFloor = clampPortalFloor(floor, floor, saves.getInt("desktop-best-floor", 1));
            characterPanel = 8; banner = "ВЫБОР ЭТАЖА"; waveBanner = 1.2f;
        }
    }

    private void drawTown(Graphics2D g, float cameraX, float cameraY) {
        java.awt.Composite originalComposite=g.getComposite();
        java.awt.Stroke originalStroke=g.getStroke();
        float portalX=DesktopTownSystem.portalX(MAP_W,TILE)-cameraX;
        float portalY=DesktopTownSystem.portalY(MAP_H,TILE)-cameraY;
        float pulse=(float)(Math.sin(elapsed*3.2f)*0.5f+0.5f);
        g.setColor(new Color(55,105,185,55+(int)(pulse*35)));
        g.fill(new Ellipse2D.Float(portalX-48-pulse*4,portalY-48-pulse*4,96+pulse*8,96+pulse*8));
        g.setStroke(new BasicStroke(2.2f));
        for(int ring=0;ring<3;ring++){
            float radius=40-ring*10;
            int alpha=150-ring*28;
            g.setColor(new Color(100+ring*30,165+ring*20,245,alpha));
            int start=(int)(elapsed*(ring%2==0?55:-42)+ring*95);
            g.drawArc(Math.round(portalX-radius),Math.round(portalY-radius),
                    Math.round(radius*2),Math.round(radius*2),start,235);
            g.drawArc(Math.round(portalX-radius),Math.round(portalY-radius),
                    Math.round(radius*2),Math.round(radius*2),start+180,95);
        }
        g.setColor(new Color(220,238,255,190));
        g.fill(new Ellipse2D.Float(portalX-5,portalY-5,10,10));
        g.setFont(new Font("Dialog",Font.BOLD,12));
        g.setColor(new Color(170,215,255));
        String portalLabel="ПОРТАЛ В ПОДЗЕМЕЛЬЕ";
        g.drawString(portalLabel,portalX-g.getFontMetrics().stringWidth(portalLabel)/2f,portalY-57);

        String[] roles={"Кузнец • улучшение снаряжения","Ювелир • камни и свойства",
                "Наёмники • спутник отряда","Мудрец • история мира"};
        Color[] accents={new Color(220,165,105),new Color(170,145,225),
                new Color(120,185,225),new Color(135,195,155)};
        for(int i=0;i<DesktopTownSystem.NPC_COUNT;i++){
            float nx=DesktopTownSystem.npcX(i,MAP_W,TILE)-cameraX;
            float ny=DesktopTownSystem.npcY(i,MAP_H,TILE)-cameraY;
            float bob=(float)Math.sin(elapsed*2+i)*1.5f;
            g.setColor(new Color(accents[i].getRed(),accents[i].getGreen(),accents[i].getBlue(),35));
            g.fill(new Ellipse2D.Float(nx-28,ny-22+bob,56,44));
            DesktopActorRenderer.drawNpc(g,i,nx,ny,elapsed);
            int markerY=Math.round(ny-59+bob);
            java.awt.Polygon marker=new java.awt.Polygon(new int[]{Math.round(nx),Math.round(nx+6),Math.round(nx),Math.round(nx-6)},
                    new int[]{markerY-8,markerY,markerY+8,markerY},4);
            g.setColor(new Color(255,205,70,210));
            g.fillPolygon(marker);
            g.setColor(new Color(255,245,190,220));
            g.drawPolygon(marker);
            float dx=playerX-(nx+cameraX),dy=playerY-(ny+cameraY);
            float distance=(float)Math.sqrt(dx*dx+dy*dy);
            if(distance<260){
                float alpha=Math.max(0,Math.min(1,(260-distance)/100f));
                g.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER,alpha));
                g.setFont(new Font("Dialog",Font.BOLD,12));
                g.setColor(new Color(255,225,155));
                String name=DesktopTownSystem.SHORT_NAMES[i];
                g.drawString(name,nx-g.getFontMetrics().stringWidth(name)/2f,ny+35);
                g.setFont(new Font("Dialog",Font.PLAIN,10));
                g.setColor(new Color(210,218,230));
                g.drawString(roles[i],nx-g.getFontMetrics().stringWidth(roles[i])/2f,ny+49);
                g.setComposite(originalComposite);
            }
        }
        g.setStroke(originalStroke);
        g.setComposite(originalComposite);
    }


    private String[] specializationDescriptions(int hero) {
        switch (hero) {
            case DesktopCharacterSystems.HERO_WARRIOR:
                return new String[]{"+18% урон, +15% скорость атаки, +5% крит",
                        "+50% броня, +25% здоровье, +2% похищение жизни",
                        "+30% сокращение перезарядки, +25% сила навыков"};
            case DesktopCharacterSystems.HERO_MAGE:
                return new String[]{"+20% урон, +25% сила навыков, +5% крит",
                        "+20% скорость атаки, +15% сокращение перезарядки",
                        "+30% здоровье, +3% похищение жизни, +30% броня"};
            default:
                return new String[]{"+12% крит, +15% урон, +10% сила навыков",
                        "+25% скорость атаки, +12% скорость движения",
                        "+60% урон спутника, +8% урон, +10% опыт"};
        }
    }

    private void drawStoryPanel(Graphics2D g) {
        int panelW=Math.min(700,width-32),panelH=Math.min(350,height-32);
        int x=(width-panelW)/2,y=(height-panelH)/2;
        String[] titles={"ЗОВ ИЗ ГЛУБИН","СТРАЖ ПЕПЛА","ПУТЬ ГЕРОЯ","ИСТОЧНИК ПОРЧИ"};
        String[] story={
                "Пепелфолл стоит на краю гибели. Из глубин под городом доносится зов. Старые печати слабеют, а ночами у городских стен собираются твари из подземелий.",
                "Страж Пепла охраняет проходы между древними землями. Каждый пятый этаж ведёт к нему. Победа над стражем открывает дорогу к следующей области.",
                "Собирай снаряжение, укрепляйся и не доверяй тишине. Враги становятся сильнее с каждым этажом. Кузнец усилит броню, ювелир поможет раскрыть силу самоцветов, а спутник поддержит в бою.",
                "Найди источник порчи. Когда будешь готов — портал откроет путь вниз. Возвращайся в Пепелфолл, чтобы подготовиться к следующему спуску."
        };
        java.awt.Composite original=g.getComposite();
        g.setColor(new Color(3,5,10,205));g.fillRect(0,0,width,height);
        g.setColor(new Color(8,11,19,247));g.fillRoundRect(x,y,panelW,panelH,20,20);
        g.setColor(new Color(205,160,95,225));g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(x,y,panelW,panelH,20,20);
        g.setColor(new Color(255,215,150,22));g.fillRoundRect(x+12,y+12,panelW-24,56,12,12);
        drawActionButton(g,"X",x+panelW-52,y+12,40,30);
        g.setFont(new Font("Dialog",Font.BOLD,22));g.setColor(new Color(255,225,175));
        g.drawString("МУДРЕЦ ЭЛОУЭН",x+26,y+43);
        g.setFont(new Font("Dialog",Font.PLAIN,11));g.setColor(new Color(160,177,200));
        g.drawString("ХРАНИТЕЛЬ ПАМЯТИ ПЕПЕЛФОЛЛА",x+27,y+61);
        int portraitX=x+panelW-112,portraitY=y+160;
        g.setColor(new Color(90,125,155,35));g.fillOval(portraitX-48,portraitY-65,96,96);
        DesktopActorRenderer.drawNpc(g,3,portraitX,portraitY,elapsed);
        g.setFont(new Font("Dialog",Font.BOLD,16));g.setColor(new Color(235,195,125));
        g.drawString(titles[storyPage],x+28,y+112);
        g.setFont(new Font("Dialog",Font.PLAIN,14));g.setColor(new Color(218,224,235));
        drawCenteredWrapped(g,story[storyPage],x+(panelW-150)/2,y+151,panelW-190,22);
        int dotsY=y+panelH-77,dotStart=x+panelW/2-36;
        for(int i=0;i<4;i++){
            g.setColor(i==storyPage?new Color(245,200,120):new Color(75,86,105));
            g.fillOval(dotStart+i*24,dotsY,10,10);
        }
        g.setFont(new Font("Dialog",Font.PLAIN,10));g.setColor(new Color(155,168,190));
        String count="СТРАНИЦА "+(storyPage+1)+" / 4";
        g.drawString(count,x+28,y+panelH-49);
        drawActionButton(g,"НАЗАД",x+panelW-250,y+panelH-58,104,34);
        drawActionButton(g,storyPage==3?"ЗАКРЫТЬ":"ДАЛЕЕ",x+panelW-136,y+panelH-58,110,34);
        g.setFont(new Font("Dialog",Font.PLAIN,10));g.setColor(new Color(150,162,181));
        g.drawString("F / ENTER — далее   •   ESC — закрыть",x+28,y+panelH-18);
        g.setComposite(original);
    }

    private void centered(Graphics2D g, String text, int y, int size, Color color) {
        g.setFont(new Font("Dialog", Font.BOLD, size));
        int x = (width - g.getFontMetrics().stringWidth(text)) / 2;
        g.setColor(color); g.drawString(text, x, y);
    }
}
