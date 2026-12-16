package com.ashencrusade;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.util.Log;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import com.ashencrusade.core.GameMath;
import com.ashencrusade.core.GameCombat;
import com.ashencrusade.core.EnemyBrain;
import com.ashencrusade.core.BossBrain;
import com.ashencrusade.core.ProjectileMotion;
import com.ashencrusade.core.GameEntities;
import com.ashencrusade.core.TileMapCollision;
import com.ashencrusade.core.BiomeMapGenerator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Random;

/**
 * Ashen Crusade - 2D top-down hack'n'slash ARPG. Stage 2:
 * three classes, inventory and gear, generated dungeon floors, procedural sound, saves.
 * All art is drawn procedurally, all names are original.
 */
public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    // ---------- constants ----------
    static final int STATE_TITLE = 0, STATE_PLAY = 1, STATE_DEAD = 2, STATE_INV = 3, STATE_CLASS = 4, STATE_MENU = 5, STATE_TALENT = 6, STATE_ACHIEVEMENTS = 7;
    static final int N = 60;                 // dungeon size in tiles
    static final float TS = 64f;             // tile size
    static final float WORLD = N * TS;
    static final float PR = 17f;             // player radius
    static final float ATK_ANIM = 0.18f;

    static final int T_HOLLOW = 0, T_ARCHER = 1, T_BRUTE = 2, T_BOSS = 3;

    static final String[] CLASS_NAME = {"Crusader", "Pyromancer", "Ranger"};
    static final String[] CLASS_DESC1 = {"Heavy melee fighter", "Ranged spell caster", "Fast bow marksman"};
    static final String[] CLASS_DESC2 = {"Skills: Cleave, Rush", "Skills: Nova, Blink", "Skills: Volley, Roll"};
    static final String[] RES_NAME = {"FURY", "MANA", "FOCUS"};
    static final String[] ATK_NAME = {"SLASH", "BOLT", "SHOT"};
    static final String[] SK1_NAME = {"CLEAVE", "NOVA", "VOLLEY"};
    static final String[] SK2_NAME = {"RUSH", "BLINK", "ROLL"};
    static final float[] CLASS_HP = {130, 90, 100};
    static final float[] CLASS_DMG = {10, 12, 9};
    static final float[] CLASS_SPD = {200, 192, 215};
    static final int[] RES_TOP = {0xFFFFC040, 0xFF70B8FF, 0xFF9AE070};
    static final int[] RES_BOT = {0xFFC06A10, 0xFF2858C0, 0xFF3C8A28};

    static final int[] RARITY_COL = {0xFFDDDDDD, 0xFF6A8DFF, 0xFFFFE04A, 0xFFFF8A2A};
    static final String[] RARITY_NAME = {"Common", "Magic", "Rare", "Legendary"};
    static final String[] PREFIX = {"Ember", "Gloom", "Ashen", "Vile", "Iron", "Hollow", "Dusk", "Crypt", "Storm", "Pale"};
    static final String[] SLOT_NAME = {"Weapon", "Helm", "Chest", "Boots", "Ring", "Amulet"};
    static final String[] SLOT_GLYPH = {"W", "H", "C", "B", "R", "A"};
    static final String[][] WEAPON_NOUN = {
            {"Blade", "Cleaver", "Saber", "Hammer"},
            {"Staff", "Wand", "Scepter", "Rod"},
            {"Bow", "Longbow", "Crossbow", "Recurve"}};
    static final String[][] SLOT_NOUN = {
            null,
            {"Helm", "Hood", "Crown", "Circlet"},
            {"Plate", "Hauberk", "Mail", "Cuirass"},
            {"Boots", "Greaves", "Treads"},
            {"Band", "Signet", "Loop"},
            {"Amulet", "Charm", "Talisman"}};
    static final float[] SLOT_BASE = {6f, 4f, 8f, 3f, 2.5f, 15f};
    static final float[] SLOT_SCALE = {0.14f, 0.14f, 0.14f, 0.14f, 0.05f, 0.14f};

    // ---------- shared platform-neutral entity models ----------
    static class Item extends GameEntities.Item { }

    static class Enemy extends GameEntities.Enemy { }

    static class Proj extends GameEntities.Projectile { }

    static class PProj extends GameEntities.PlayerProjectile { }

    static class Loot extends GameEntities.Loot {
        // Keep the Android renderer-facing subtype for existing inventory APIs.
        Item item;
    }

    static class FText extends GameEntities.FloatingText { }

    static class Part extends GameEntities.Particle { }

    // ---------- core ----------
    final Context ctx;
    final SharedPreferences prefs;
    final SoundEngine snd = new SoundEngine();
    Thread thread;
    volatile boolean running;
    final SurfaceHolder holder;
    final Random rnd = new Random();
    final float d;
    int W, H;
    int state = STATE_TITLE;
    float stateT, time;
    boolean hasSave;

    final float[] tmp = new float[2];
    final float[] moveInput = new float[2];
    final float[] direction = new float[2];

    // dungeon
    byte[] tiles = new byte[N * N];
    boolean[] seen = new boolean[N * N];
    final ArrayList<int[]> rooms = new ArrayList<>();
    float stairsX, stairsY;
    boolean stairsActive, bossFloor;
    int floor = 1, bestFloor = 1;
    int questId, questProgress, questCompletions;
    final int[] achievementProgress = new int[8];
    final boolean[] achievementClaimed = new boolean[8];
    int storyPage;

    // player
    int cls;
    long appearanceSeed;
    float px, py, faceX = 1, faceY = 0;
    float hp, maxHp, res, maxRes = 100;
    int level, gold, kills;
    float xp, xpNext, dmgTotal, armor, critBonus, moveMul, lifesteal;
    final Item[] equip = new Item[6];
    final Item[] bag = new Item[12];
    float atkCd, atkAnim, s1Cd, s2Cd, s3Cd, hurtFlash, dashT, dashDx, dashDy, shake, invT;
    float dashSpeed, dashMult;
    int dashCount;
    boolean moving;

    // stage 3 state
    Renderer renderer;
    boolean inTown;
    float townChannel;
    int spec;
    final int[] talent = new int[12];
    float atkSpeed = 1, cdrMul = 1, skillPower = 1, resGain = 1, goldMul = 1, xpMul = 1, compDmgMul = 1;
    int compType = -1, compRank;
    float compX, compY, compCd, compHealCd, compFx = 1, compFy, compSwing;
    boolean compMoving;
    final float[][] npcPos = new float[4][2];
    final int[][] buildings = {{10, 9, 5, 4, 0}, {45, 9, 5, 4, 1}, {10, 42, 5, 4, 2}, {45, 42, 5, 4, 3}};
    final ArrayList<float[]> lamps = new ArrayList<>();
    float portalX, portalY;
    boolean portalArmed = true;
    int lastNpc = -1;
    int invMode, menuType, selFloor = 1, gemTier = 0;

    // inventory ui
    int selType, selIdx;
    String invMsg = "";
    float invMsgT;

    // entities
    final ArrayList<Enemy> enemies = new ArrayList<>();
    final ArrayList<Proj> projs = new ArrayList<>();
    final ArrayList<PProj> pprojs = new ArrayList<>();
    final ArrayList<Loot> loots = new ArrayList<>();
    final ArrayList<FText> texts = new ArrayList<>();
    final ArrayList<Part> parts = new ArrayList<>();

    String bannerText = "";
    float bannerT;

    // input
    int joyId = -1, atkId = -1;
    float joyCx, joyCy, joyDx, joyDy;
    volatile boolean atkHeld, want1, want2, want3;
    boolean updateErrorLogged, renderErrorLogged;

    final Comparator<Enemy> byY = new Comparator<Enemy>() {
        @Override
        public int compare(Enemy a, Enemy b) {
            return Float.compare(a.y, b.y);
        }
    };
    final Comparator<int[]> byX = new Comparator<int[]>() {
        @Override
        public int compare(int[] a, int[] b) {
            return a[0] - b[0];
        }
    };

    public GameView(Context c) {
        super(c);
        ctx = c;
        d = c.getResources().getDisplayMetrics().density;
        prefs = c.getSharedPreferences("ashen_crusade", Context.MODE_PRIVATE);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
        Gfx.init();
        renderer = new Renderer(this, d);
        hasSave = prefs.contains("cls");
        snd.setMuted(prefs.getBoolean("mute", false));
        cls = 0;
        resetGame(0);
        genTown();
        snd.start();
    }

    // ---------- lifecycle ----------
    public void onHostPause() {
        snd.setPaused(true);
        if (state == STATE_PLAY || state == STATE_INV) saveGame();
    }

    public void onHostResume() {
        snd.setPaused(false);
    }

    public void onHostDestroy() {
        snd.release();
    }

    @Override
    public void surfaceCreated(SurfaceHolder h) {
        running = true;
        thread = new Thread(this, "game");
        thread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder h, int format, int w, int hh) {
        W = w;
        H = hh;
        if (renderer != null) renderer.onSize(W, H);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder h) {
        running = false;
        try {
            if (thread != null) thread.join(1000);
        } catch (InterruptedException ignored) {
        }
    }

    @Override
    public void run() {
        long last = System.nanoTime();
        while (running) {
            long now = System.nanoTime();
            float dt = (now - last) / 1e9f;
            last = now;
            if (dt > 0.05f) dt = 0.05f;
            try {
                update(dt);
            } catch (RuntimeException | LinkageError error) {
                if (!updateErrorLogged) {
                    updateErrorLogged = true;
                    Log.e("AshenCrusade", "Game update failed; keeping activity alive", error);
                }
                state = STATE_CLASS;
                stateT = 1f;
            }
            Canvas c = null;
            try {
                c = lock();
                if (c != null && W > 0) {
                    try {
                        renderer.render(c);
                    } catch (RuntimeException | LinkageError error) {
                        if (!renderErrorLogged) {
                            renderErrorLogged = true;
                            Log.e("AshenCrusade", "Game rendering failed; keeping activity alive", error);
                        }
                        c.drawColor(Color.rgb(16, 13, 22));
                        Paint diagnostic = new Paint(Paint.ANTI_ALIAS_FLAG);
                        diagnostic.setColor(Color.WHITE);
                        diagnostic.setTextSize(18f * d);
                        c.drawText("Ashen Crusade - rendering error", 20f * d, 40f * d, diagnostic);
                        diagnostic.setTextSize(12f * d);
                        c.drawText("Open Android logcat: AshenCrusade", 20f * d, 64f * d, diagnostic);
                    }
                }
            } catch (RuntimeException | LinkageError error) {
                if (!renderErrorLogged) {
                    renderErrorLogged = true;
                    Log.e("AshenCrusade", "Surface drawing failed", error);
                }
            } finally {
                if (c != null) {
                    try { holder.unlockCanvasAndPost(c); }
                    catch (RuntimeException ignored) { }
                }
            }
            long el = (System.nanoTime() - now) / 1000000L;
            if (el < 16) {
                try {
                    Thread.sleep(16 - el);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    // ---------- game setup ----------
    void resetGame(int c) {
        cls = c;
        appearanceSeed = rnd.nextLong();
        level = 1;
        xp = 0;
        xpNext = 60;
        gold = 0;
        kills = 0;
        floor = 1;
        questId = questProgress = questCompletions = 0;
        for (int i = 0; i < achievementProgress.length; i++) { achievementProgress[i] = 0; achievementClaimed[i] = false; }
        bestFloor = 1;
        for (int i = 0; i < equip.length; i++) equip[i] = null;
        for (int i = 0; i < bag.length; i++) bag[i] = null;
        spec = 0;
        for (int i = 0; i < talent.length; i++) talent[i] = 0;
        compType = -1;
        compRank = 0;
        maxHp = 0;
        hp = 0;
        recalc();
        hp = maxHp;
        res = 0;
        clearTransient();
    }

    void clearTransient() {
        faceX = 1;
        faceY = 0;
        atkCd = atkAnim = s1Cd = s2Cd = s3Cd = hurtFlash = dashT = shake = invT = 0;
        enemies.clear();
        projs.clear();
        pprojs.clear();
        loots.clear();
        texts.clear();
        parts.clear();
        bannerT = 0;
        selType = 0;
        joyId = -1;
        atkId = -1;
        joyDx = joyDy = 0;
        atkHeld = false;
    }

    void recalc() {
        float[] mod = new float[Defs.MODS];
        for (int k = 0; k < Defs.MODS; k++) mod[k] = Defs.SPEC_MOD[cls][spec][k];
        for (int i = 0; i < 12; i++) if (talent[i] > 0) mod[Defs.T_MOD[i]] += Defs.T_VAL[i] * talent[i];
        float dmgPct = mod[Defs.M_DMG], spd = mod[Defs.M_MOVE], hpB = 0, arm = 0;
        float ls = mod[Defs.M_LS], crit = mod[Defs.M_CRIT], wd = 0;
        int[] setCount = new int[4];
        for (int i = 0; i < equip.length; i++) {
            Item it = equip[i];
            if (it == null) continue;
            if (it.setId >= 0 && it.setId < setCount.length) setCount[it.setId]++;
            switch (it.slot) {
                case 0: wd += it.val; break;
                case 1:
                case 2:
                case 3: arm += it.val; break;
                case 4: crit += it.val; break;
                default: hpB += it.val; break;
            }
            for (int a = 0; a < it.nAff; a++) {
                switch (it.affT[a]) {
                    case 0: dmgPct += it.affV[a]; break;
                    case 1: spd += it.affV[a]; break;
                    case 2: hpB += it.affV[a]; break;
                    case 3: arm += it.affV[a]; break;
                    default: ls += it.affV[a]; break;
                }
            }
            if (it.uniqueEffect >= 0) {
                switch (it.uniqueEffect) {
                    case 0: dmgPct += 12f; break;
                    case 1: hpB += CLASS_HP[cls] * 0.18f; break;
                    case 2: spd += 8f; break;
                    case 3: ls += 2.5f; break;
                    default: break;
                }
            }
            for (int g = 0; g < it.sockets && g < 2; g++) {
                int code = it.gem[g];
                if (code <= 0) continue;
                int type = (code - 1) / 3, tier = (code - 1) % 3;
                float v = Defs.GEM_VAL[type][tier];
                switch (type) {
                    case 0: dmgPct += v; break;
                    case 1: crit += v; break;
                    case 2: hpB += v; break;
                    default: arm += v; break;
                }
            }
        }
        // Legendary set bonuses: 2 pieces unlock a minor bonus, 4 pieces a major one.
        if (setCount[0] >= 2) dmgPct += 8f;
        if (setCount[0] >= 4) mod[Defs.M_SKILL] += 15f;
        if (setCount[1] >= 2) hpB += CLASS_HP[cls] * 0.12f;
        if (setCount[1] >= 4) arm += 10f;
        if (setCount[2] >= 2) spd += 6f;
        if (setCount[2] >= 4) mod[Defs.M_ASPD] += 10f;
        if (setCount[3] >= 2) ls += 1.5f;
        if (setCount[3] >= 4) ls += 3f;
        dmgTotal = (CLASS_DMG[cls] + (level - 1) * 2.2f + wd) * (1f + dmgPct / 100f);
        armor = arm * (1f + mod[Defs.M_ARM] / 100f);
        critBonus = crit;
        moveMul = 1f + spd / 100f;
        lifesteal = ls;
        atkSpeed = 1f + mod[Defs.M_ASPD] / 100f;
        cdrMul = Math.max(0.4f, 1f - mod[Defs.M_CDR] / 100f);
        skillPower = 1f + mod[Defs.M_SKILL] / 100f;
        resGain = 1f + mod[Defs.M_RES] / 100f;
        goldMul = 1f + mod[Defs.M_GOLD] / 100f;
        xpMul = 1f + mod[Defs.M_XP] / 100f;
        compDmgMul = 1f + mod[Defs.M_COMP] / 100f;
        float nm = (CLASS_HP[cls] + (level - 1) * 14f + hpB) * (1f + mod[Defs.M_HP] / 100f);
        if (nm > maxHp) hp = Math.min(nm, hp + (nm - maxHp));
        maxHp = nm;
        if (hp > maxHp) hp = maxHp;
    }

    // ---------- save / load ----------
    String itemToStr(Item it) {
        StringBuilder b = new StringBuilder();
        b.append(it.slot).append('|').append(it.rarity).append('|').append(it.val).append('|').append(it.nAff);
        for (int i = 0; i < 3; i++) b.append('|').append(it.affT[i]).append('|').append(it.affV[i]);
        b.append('|').append(it.plus).append('|').append(it.sockets).append('|').append(it.gem[0]).append('|').append(it.gem[1]);
        b.append('|').append(it.name).append('|').append(it.uniqueEffect).append('|').append(it.setId);
        return b.toString();
    }

    Item strToItem(String s) {
        if (s == null || s.length() == 0) return null;
        try {
            String[] p = s.split("\\|");
            Item it = new Item();
            it.slot = Integer.parseInt(p[0]);
            it.rarity = Integer.parseInt(p[1]);
            it.val = Float.parseFloat(p[2]);
            it.nAff = Integer.parseInt(p[3]);
            for (int i = 0; i < 3; i++) {
                it.affT[i] = Integer.parseInt(p[4 + i * 2]);
                it.affV[i] = Float.parseFloat(p[5 + i * 2]);
            }
            if (p.length >= 15) {
                it.plus = Integer.parseInt(p[10]);
                it.sockets = Integer.parseInt(p[11]);
                it.gem[0] = Integer.parseInt(p[12]);
                it.gem[1] = Integer.parseInt(p[13]);
                it.name = p[14];
                if (p.length >= 16) it.uniqueEffect = Integer.parseInt(p[15]);
                if (p.length >= 17) it.setId = Integer.parseInt(p[16]);
            } else {
                it.name = p[10];
            }
            if (it.rarity == 3 && it.uniqueEffect < 0) it.uniqueEffect = Math.floorMod(it.name.hashCode(), 4);
            if (it.rarity == 3 && it.setId < 0) it.setId = it.uniqueEffect;
            return it;
        } catch (Exception e) {
            return null;
        }
    }

    public void saveGame() {
        try {
            SharedPreferences.Editor ed = prefs.edit();
            ed.putInt("cls", cls);
            ed.putLong("appearanceSeed", appearanceSeed);
            ed.putInt("level", level);
            ed.putFloat("xp", xp);
            ed.putFloat("xpNext", xpNext);
            ed.putInt("gold", gold);
            ed.putInt("floor", floor);
            ed.putInt("best", bestFloor);
            ed.putInt("kills", kills);
            ed.putInt("questId", questId);
            ed.putInt("questProgress", questProgress);
            ed.putInt("questCompletions", questCompletions);
            for (int i = 0; i < achievementProgress.length; i++) { ed.putInt("achProgress" + i, achievementProgress[i]); ed.putBoolean("achClaimed" + i, achievementClaimed[i]); }
            ed.putInt("spec", spec);
            ed.putInt("ct", compType);
            ed.putInt("cr", compRank);
            ed.putBoolean("mute", snd.isMuted());
            for (int i = 0; i < talent.length; i++) ed.putInt("tal" + i, talent[i]);
            for (int i = 0; i < equip.length; i++) ed.putString("eq" + i, equip[i] == null ? "" : itemToStr(equip[i]));
            for (int i = 0; i < bag.length; i++) ed.putString("bag" + i, bag[i] == null ? "" : itemToStr(bag[i]));
            ed.apply();
            hasSave = true;
        } catch (Exception ignored) {
        }
    }

    boolean loadGame() {
        try {
            if (!prefs.contains("cls")) return false;
            resetGame(clampI(prefs.getInt("cls", 0), 0, 2));
            appearanceSeed = prefs.getLong("appearanceSeed", appearanceSeed);
            level = Math.max(1, prefs.getInt("level", 1));
            xp = prefs.getFloat("xp", 0);
            xpNext = prefs.getFloat("xpNext", 60);
            gold = prefs.getInt("gold", 0);
            floor = Math.max(1, prefs.getInt("floor", 1));
            bestFloor = Math.max(floor, prefs.getInt("best", 1));
            kills = prefs.getInt("kills", 0);
            questId = clampI(prefs.getInt("questId", 0), 0, 2);
            questProgress = Math.max(0, prefs.getInt("questProgress", 0));
            questCompletions = Math.max(0, prefs.getInt("questCompletions", 0));
            for (int i = 0; i < achievementProgress.length; i++) { achievementProgress[i] = Math.max(0, prefs.getInt("achProgress" + i, 0)); achievementClaimed[i] = prefs.getBoolean("achClaimed" + i, false); }
            spec = clampI(prefs.getInt("spec", 0), 0, 2);
            compType = clampI(prefs.getInt("ct", -1), -1, 2);
            compRank = clampI(prefs.getInt("cr", 0), 0, 5);
            for (int i = 0; i < talent.length; i++) talent[i] = clampI(prefs.getInt("tal" + i, 0), 0, Defs.T_MAX);
            for (int i = 0; i < equip.length; i++) equip[i] = strToItem(prefs.getString("eq" + i, ""));
            for (int i = 0; i < bag.length; i++) bag[i] = strToItem(prefs.getString("bag" + i, ""));
            maxHp = 0;
            hp = 0;
            recalc();
            hp = maxHp;
            updateAchievement(0, kills);
            updateAchievement(3, bestFloor);
            updateAchievement(4, level);
            updateAchievement(7, questCompletions);
            updateSetAchievement();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    static int clampI(int v, int lo, int hi) {
        return GameMath.clampInt(v, lo, hi);
    }

    // ---------- dungeon generation ----------
    void genFloor() {
        clearTransient();
        inTown = false;
        townChannel = 0;
        tiles = new byte[N * N];
        seen = new boolean[N * N];
        rooms.clear();
        long floorSeed = rnd.nextLong();
        BiomeMapGenerator.generate(tiles, N, N, biomeId(), floorSeed);
        int[][] generatedRooms = BiomeMapGenerator.rooms(N, N, biomeId(), floorSeed);
        for (int[] room : generatedRooms) rooms.add(room);


        int[] first = rooms.get(0);
        px = (first[0] + first[2] / 2f) * TS;
        py = (first[1] + first[3] / 2f) * TS;
        int[] last = rooms.get(rooms.size() - 1);
        stairsX = (last[0] + 1 + rnd.nextInt(Math.max(1, last[2] - 2)) + 0.5f) * TS;
        stairsY = (last[1] + 1 + rnd.nextInt(Math.max(1, last[3] - 2)) + 0.5f) * TS;
        // Every floor exit is guarded by a boss, not only milestone floors.
        bossFloor = true;
        stairsActive = false;

        float s = 1 + (floor - 1) * 0.25f;
        for (int i = 1; i < rooms.size(); i++) {
            int[] r = rooms.get(i);
            boolean lastRoom = i == rooms.size() - 1;
            if (lastRoom && bossFloor) {
                float[] bossSpawn = findBossSpawn(r);
                spawnEnemyAt(T_BOSS, s, bossSpawn[0], bossSpawn[1]);
                for (int k = 0; k < 4; k++) spawnInRoom(T_HOLLOW, s, r);
                continue;
            }
            int cnt = Math.min(8, 3 + floor / 3 + rnd.nextInt(3));
            for (int k = 0; k < cnt; k++) {
                float q = rnd.nextFloat();
                int type = T_HOLLOW;
                int zone = biomeId();
                if (zone == 0) {
                    if (floor >= 3 && q < 0.18f) type = T_BRUTE;
                    else if (floor >= 2 && q < 0.45f) type = T_ARCHER;
                } else if (zone == 1) {
                    if (q < 0.24f) type = T_ARCHER;
                    else if (q < 0.43f) type = T_BRUTE;
                } else if (zone == 2) {
                    if (q < 0.32f) type = T_BRUTE;
                    else if (q < 0.52f) type = T_ARCHER;
                } else {
                    if (q < 0.38f) type = T_BRUTE;
                    else if (q < 0.68f) type = T_ARCHER;
                }
                spawnInRoom(type, s, r);
            }
            for (int k = 0; k < 2; k++) {
                dropLoot(0, (r[0] + 1 + rnd.nextInt(r[2] - 2)) * TS + TS / 2, (r[1] + 1 + rnd.nextInt(r[3] - 2)) * TS + TS / 2,
                        (4 + rnd.nextInt(5)) * s, null);
            }
        }
        // The central chamber is a guaranteed treasure room on every floor.
        if (rooms.size() > 2) {
            int[] treasureRoom = rooms.get(2);
            float chestX = (treasureRoom[0] + treasureRoom[2] * 0.5f) * TS;
            float chestY = (treasureRoom[1] + treasureRoom[3] * 0.5f) * TS;
            dropLoot(3, chestX, chestY, 0, null);
        }
        // starting breather: a health orb next to the entrance
        dropLoot(1, px + 90, py, 0, null);

        placeCompanion();
        bannerText = biomeName() + " - " + (bossFloor ? "ЭТАЖ " + floor + ": ПЕПЕЛЬНЫЙ СТРАЖ" : "ЭТАЖ " + floor);
        bannerT = 2.6f;
    }

    void carve(int cx, int cy) {
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int x = cx + dx, y = cy + dy;
                if (x >= 1 && y >= 1 && x < N - 1 && y < N - 1) tiles[y * N + x] = 1;
            }
        }
    }

    void spawnInRoom(int type, float s, int[] r) {
        float x = (r[0] + 1 + rnd.nextInt(Math.max(1, r[2] - 2))) * TS + TS / 2;
        float y = (r[1] + 1 + rnd.nextInt(Math.max(1, r[3] - 2))) * TS + TS / 2;
        spawnEnemyAt(type, s, x, y);
    }

    float[] findBossSpawn(int[] room) {
        float minPortalDistance = 64f;
        float minDistanceSq = minPortalDistance * minPortalDistance;
        float bestX = Float.NaN, bestY = Float.NaN;
        float bestDistanceSq = Float.POSITIVE_INFINITY;
        float fallbackX = Float.NaN, fallbackY = Float.NaN;
        float fallbackDistanceSq = -1f;
        for (int ty = room[1] + 1; ty < room[1] + room[3] - 1; ty++) {
            for (int tx = room[0] + 1; tx < room[0] + room[2] - 1; tx++) {
                float x = (tx + 0.5f) * TS;
                float y = (ty + 0.5f) * TS;
                if (blocked(x, y, 40f)) continue;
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

    void spawnEnemyAt(int type, float s, float x, float y) {
        Enemy e = new Enemy();
        e.type = type;
        e.x = x;
        e.y = y;
        switch (type) {
            case T_ARCHER:
                e.hp = 28 * s; e.speed = 95; e.dmg = 11 * s; e.r = 14; e.xp = 16;
                break;
            case T_BRUTE:
                e.hp = 150 * s; e.speed = 68; e.dmg = 22 * s; e.r = 26; e.xp = 35;
                break;
            case T_BOSS:
                e.hp = 750 * s; e.speed = 85; e.dmg = 32 * s; e.r = 40; e.xp = 250;
                break;
            default:
                e.hp = 40 * s; e.speed = 105; e.dmg = 9 * s; e.r = 16; e.xp = 12;
                break;
        }
        if (type != T_BOSS && floor >= 3 && rnd.nextFloat() < 0.10f) {
            e.elite = true;
            e.eliteAffix = rnd.nextInt(3);
            if (e.eliteAffix == 0) { e.hp *= 1.75f; e.dmg *= 1.12f; }
            else if (e.eliteAffix == 1) { e.speed *= 1.38f; e.dmg *= 1.18f; }
            else { e.hp *= 1.30f; e.dmg *= 1.45f; }
        }
        e.maxHp = e.hp;
        e.atkCd = 0.5f + rnd.nextFloat();
        enemies.add(e);
    }

    boolean solidAt(float x, float y) {
        return TileMapCollision.isSolidAt(tiles, N, N, TS, x, y);
    }

    boolean blocked(float x, float y, float r) {
        return solidAt(x - r, y - r) || solidAt(x + r, y - r) || solidAt(x - r, y + r) || solidAt(x + r, y + r);
    }

    void tryMove(float[] p, float dx, float dy, float r) {
        int steps = (int) Math.ceil(Math.max(Math.abs(dx), Math.abs(dy)) / 14f);
        if (steps < 1) steps = 1;
        float sx = dx / steps, sy = dy / steps;
        for (int i = 0; i < steps; i++) {
            if (!blocked(p[0] + sx, p[1], r)) p[0] += sx;
            if (!blocked(p[0], p[1] + sy, r)) p[1] += sy;
        }
    }

    boolean lineOfSight(float x1, float y1, float x2, float y2) {
        return TileMapCollision.hasLineOfSight(tiles, N, N, TS, x1, y1, x2, y2, 24f);
    }

    // ---------- input ----------
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        int idx = e.getActionIndex();
        switch (a) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                touchDown(e.getPointerId(idx), e.getX(idx), e.getY(idx));
                break;
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    if (e.getPointerId(i) == joyId) updateJoy(e.getX(i), e.getY(i));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int id = e.getPointerId(idx);
                if (id == joyId) {
                    joyId = -1;
                    joyDx = joyDy = 0;
                }
                if (id == atkId) {
                    atkId = -1;
                    atkHeld = false;
                }
                break;
            }
            case MotionEvent.ACTION_CANCEL:
                joyId = -1;
                atkId = -1;
                joyDx = joyDy = 0;
                atkHeld = false;
                break;
            default:
                break;
        }
        return true;
    }

    float atkX() { return W - 100 * d; }
    float atkY() { return H - 100 * d; }
    float atkR() { return 52 * d; }
    float s1X() { return W - 205 * d; }
    float s1Y() { return H - 70 * d; }
    float s2X() { return W - 185 * d; }
    float s2Y() { return H - 160 * d; }
    float s3X() { return W - 100 * d; }
    float s3Y() { return H - 200 * d; }
    float sR() { return 34 * d; }

    // HUD buttons
    float bagL() { return W - 86 * d; }
    float bagT() { return 70 * d; }
    float sndT() { return 110 * d; }

    boolean inCircle(float x, float y, float cx, float cy, float r) {
        float dx = x - cx, dy = y - cy;
        return GameMath.distanceSquared(x, y, cx, cy) <= r * r;
    }

    boolean hit(float x, float y, float l, float t, float w, float h) {
        return x >= l && x <= l + w && y >= t && y <= t + h;
    }

    // title layout
    float titleBtnY(int i) { return H * 0.60f + i * 54 * d; }
    float cardW() { return Math.min(190 * d, (W - 60 * d) / 3f); }
    float cardCx(int i) { return W / 2f + (i - 1) * (cardW() + 14 * d); }
    float cardT() { return H * 0.5f - 105 * d; }
    float cardH() { return 200 * d; }

    void touchDown(int id, float x, float y) {
        if (state == STATE_TITLE) {
            if (stateT < 0.3f) return;
            float bw = 230 * d, bh = 44 * d;
            int row = 0;
            if (hasSave) {
                if (hit(x, y, W / 2f - bw / 2, titleBtnY(0) - bh / 2, bw, bh)) {
                    snd.play(SoundEngine.CLICK);
                    if (loadGame()) {
                        genTown();
                        state = STATE_PLAY;
                        stateT = 0;
                    }
                    return;
                }
                row = 1;
            }
            if (hit(x, y, W / 2f - bw / 2, titleBtnY(row) - bh / 2 + (hasSave ? 10 * d : 0), bw, bh)) {
                snd.play(SoundEngine.CLICK);
                state = STATE_CLASS;
                stateT = 0;
            }
            return;
        }
        if (state == STATE_CLASS) {
            if (stateT < 0.25f) return;
            for (int i = 0; i < 3; i++) {
                if (hit(x, y, cardCx(i) - cardW() / 2, cardT(), cardW(), cardH())) {
                    try {
                        snd.play(SoundEngine.LEVEL);
                        resetGame(i);
                        genTown();
                        saveGame();
                        state = STATE_PLAY;
                        stateT = 0;
                    } catch (RuntimeException | LinkageError error) {
                        Log.e("AshenCrusade", "Starting campaign for class " + i + " failed", error);
                        state = STATE_CLASS;
                        stateT = 1f;
                    }
                    return;
                }
            }
            return;
        }
        if (state == STATE_DEAD) {
            if (stateT > 1.2f) {
                gold = (int) (gold * 0.9f);
                hp = maxHp;
                res = 0;
                genTown();
                saveGame();
                state = STATE_PLAY;
                stateT = 0;
            }
            return;
        }
        if (state == STATE_INV) {
            invTap(x, y);
            return;
        }
        if (state == STATE_MENU) {
            menuTap(x, y);
            return;
        }
        if (state == STATE_TALENT) { talentTap(x, y); return; }
        if (state == STATE_ACHIEVEMENTS) {
            if (hit(x, y, mpL() + mpW() - 48 * d, mpT() + 6 * d, 42 * d, 32 * d) || hit(x, y, mpL(), mpT(), mpW(), mpH())) closeUi();
            return;
        }
        for (int i = 0; i < 5; i++) {
            if (hit(x, y, hbL(i), hbT(), hbW(), hbH())) {
                hudButton(i);
                return;
            }
        }
        if (inCircle(x, y, atkX(), atkY(), atkR() * 1.25f)) {
            atkId = id;
            atkHeld = true;
        } else if (inCircle(x, y, s1X(), s1Y(), sR() * 1.3f)) {
            want1 = true;
        } else if (inCircle(x, y, s2X(), s2Y(), sR() * 1.3f)) {
            want2 = true;
        } else if (inCircle(x, y, s3X(), s3Y(), sR() * 1.3f)) {
            want3 = true;
        } else if (x < W * 0.55f && joyId == -1) {
            joyId = id;
            joyCx = x;
            joyCy = y;
            joyDx = joyDy = 0;
        }
    }

    void updateJoy(float x, float y) {
        float dx = x - joyCx, dy = y - joyCy;
        float max = 55 * d;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len > max) {
            joyCx += dx / len * (len - max);
            joyCy += dy / len * (len - max);
            dx = x - joyCx;
            dy = y - joyCy;
        }
        joyDx = dx / max;
        joyDy = dy / max;
    }

    // ---------- inventory logic ----------
    float ipW() { return Math.min(W - 16 * d, 700 * d); }
    float ipH() { return Math.min(H - 12 * d, 330 * d); }
    float ipL() { return (W - ipW()) / 2f; }
    float ipT() { return (H - ipH()) / 2f; }
    float eqX(int i) { return ipL() + 14 * d + (i % 2) * 64 * d; }
    float eqY(int i) { return ipT() + 48 * d + (i / 2) * 64 * d; }
    float bgX(int i) { return ipL() + 160 * d + (i % 4) * 64 * d; }
    float bgY(int i) { return ipT() + 48 * d + (i / 4) * 64 * d; }
    float dtX() { return ipL() + 430 * d; }
    float dtW() { return ipL() + ipW() - 14 * d - dtX(); }
    float dtY() { return ipT() + 44 * d; }
    float dtH() { return ipH() - 58 * d; }
    float cellS() { return 58 * d; }

    float[] smithRect(int k) {
        float bw = (dtW() - 8 * d) / 2f, by = dtY() + dtH() - 38 * d;
        if (k == 0) return new float[]{dtX(), by, bw, 36 * d};
        return new float[]{dtX() + bw + 8 * d, by, bw, 36 * d};
    }

    float[] jewelRect(int k) {
        float bottom = dtY() + dtH();
        if (k == 0) return new float[]{dtX(), bottom - 112 * d, dtW(), 30 * d};
        if (k == 5) return new float[]{dtX(), bottom - 34 * d, dtW(), 30 * d};
        float gw = (dtW() - 12 * d) / 4f;
        return new float[]{dtX() + (k - 1) * (gw + 4 * d), bottom - 76 * d, gw, 36 * d};
    }

    boolean hitR(float x, float y, float[] r) {
        return hit(x, y, r[0], r[1], r[2], r[3]);
    }

    Item selItem() {
        if (selType == 1) return equip[selIdx];
        if (selType == 2) return bag[selIdx];
        return null;
    }

    int sellValue(Item it) {
        return (int) (it.val * 4f * (1 + it.rarity) + it.nAff * 6);
    }

    String itemName(Item it) {
        return it.plus > 0 ? it.name + " +" + it.plus : it.name;
    }

    static final String[] ACH_NAME = {"Истребитель", "Охотник на элиту", "Падение Стражей", "Покоритель глубин", "Опытный герой", "Коллекционер реликтов", "Собиратель комплекта", "Выполняющий поручения"};
    static final String[] ACH_DESC = {"Победить 50 врагов", "Победить 10 элитных врагов", "Победить 3 боссов", "Достичь 10 этажа", "Достичь 10 уровня", "Найти 3 легендарных предмета", "Надеть 4 части одного комплекта", "Завершить 3 задания"};
    static final int[] ACH_TARGET = {50, 10, 3, 10, 10, 3, 4, 3};
    static final int[] ACH_REWARD = {100, 150, 250, 200, 150, 250, 300, 150};

    void updateAchievement(int id, int value) {
        if (id < 0 || id >= achievementProgress.length) return;
        achievementProgress[id] = Math.max(achievementProgress[id], Math.min(ACH_TARGET[id], value));
        if (!achievementClaimed[id] && achievementProgress[id] >= ACH_TARGET[id]) {
            achievementClaimed[id] = true;
            gold += ACH_REWARD[id];
            bannerText = "ДОСТИЖЕНИЕ: " + ACH_NAME[id] + "  +" + ACH_REWARD[id] + " ЗОЛОТА";
            bannerT = 3f;
            snd.play(SoundEngine.LEVEL);
            saveGame();
        }
    }

    void updateSetAchievement() {
        int[] counts = new int[4];
        for (Item it : equip) if (it != null && it.setId >= 0 && it.setId < counts.length) counts[it.setId]++;
        int best = 0;
        for (int count : counts) best = Math.max(best, count);
        updateAchievement(6, best);
    }

    void say(String m) {
        invMsg = m;
        invMsgT = 2.2f;
    }

    void invTap(float x, float y) {
        if (hit(x, y, ipL() + ipW() - 48 * d, ipT() + 6 * d, 42 * d, 32 * d)) {
            snd.play(SoundEngine.CLICK);
            state = STATE_PLAY;
            saveGame();
            return;
        }
        for (int i = 0; i < 6; i++) {
            if (hit(x, y, eqX(i), eqY(i), cellS(), cellS())) {
                selType = 1;
                selIdx = i;
                snd.play(SoundEngine.CLICK);
                return;
            }
        }
        for (int i = 0; i < 12; i++) {
            if (hit(x, y, bgX(i), bgY(i), cellS(), cellS())) {
                selType = 2;
                selIdx = i;
                snd.play(SoundEngine.CLICK);
                return;
            }
        }
        Item it = selItem();
        if (it == null) return;
        if (invMode == 0) {
            float bw = (dtW() - 8 * d) / 2f, by = dtY() + dtH() - 38 * d;
            if (hit(x, y, dtX(), by, bw, 36 * d)) {
                if (selType == 2) equipFromBag(selIdx);
                else unequip(selIdx);
            } else if (selType == 2 && hit(x, y, dtX() + bw + 8 * d, by, bw, 36 * d)) {
                gold += sellValue(it);
                bag[selIdx] = null;
                selType = 0;
                snd.play(SoundEngine.COIN);
                saveGame();
            }
        } else if (invMode == 1) {
            if (hitR(x, y, smithRect(0))) upgradeItem(it);
            else if (hitR(x, y, smithRect(1))) reforgeItem(it);
        } else {
            if (hitR(x, y, jewelRect(0))) {
                gemTier = (gemTier + 1) % 3;
                snd.play(SoundEngine.CLICK);
                return;
            }
            for (int k = 1; k <= 4; k++) {
                if (hitR(x, y, jewelRect(k))) {
                    socketGem(it, k - 1);
                    return;
                }
            }
            if (hitR(x, y, jewelRect(5))) removeGem(it);
        }
    }

    void equipFromBag(int i) {
        Item it = bag[i];
        if (it == null) return;
        Item cur = equip[it.slot];
        equip[it.slot] = it;
        bag[i] = cur;
        recalc();
        updateSetAchievement();
        selType = 1;
        selIdx = it.slot;
        snd.play(SoundEngine.ITEM);
        saveGame();
    }

    void unequip(int slot) {
        int f = -1;
        for (int i = 0; i < bag.length; i++) {
            if (bag[i] == null) {
                f = i;
                break;
            }
        }
        if (f < 0) {
            say("Backpack is full");
            return;
        }
        bag[f] = equip[slot];
        equip[slot] = null;
        recalc();
        selType = 2;
        selIdx = f;
        snd.play(SoundEngine.CLICK);
        saveGame();
    }

    // ---------- update ----------
    void update(float dt) {
        stateT += dt;
        time += dt;
        if (invMsgT > 0) invMsgT -= dt;
        updateEffects(dt);
        if (state != STATE_PLAY) return;

        atkCd -= dt;
        atkAnim -= dt;
        s1Cd -= dt;
        s2Cd -= dt;
        s3Cd -= dt;
        hurtFlash -= dt;
        shake -= dt;
        bannerT -= dt;
        invT -= dt;
        if (cls != 0) res = Math.min(maxRes, res + (cls == 1 ? 9f : 7f) * resGain * dt);
        if (townChannel > 0) {
            townChannel -= dt;
            if (townChannel <= 0) {
                townChannel = 0;
                goToTown();
                return;
            }
        }

        float ml = GameMath.normalizeVector(joyDx, joyDy, 1f, moveInput);
        float mx = moveInput[0], my = moveInput[1];
        moving = ml > 0.12f;
        if (moving && atkAnim <= 0) {
            faceX = mx / ml;
            faceY = my / ml;
        }

        tmp[0] = px;
        tmp[1] = py;
        if (dashT > 0) {
            dashT -= dt;
            tryMove(tmp, dashDx * dashSpeed * dt, dashDy * dashSpeed * dt, PR);
            px = tmp[0];
            py = tmp[1];
            addPart(px, py, 0xFFB0C4FF, 2, 40, 4);
            if (dashMult > 0) {
                for (int i = 0; i < enemies.size(); i++) {
                    Enemy e = enemies.get(i);
                    if (e.dead || e.dashId == dashCount) continue;
                    float dx = e.x - px, dy = e.y - py;
                    if (GameMath.distanceSquared(e.x, e.y, px, py) < (e.r + PR + 12) * (e.r + PR + 12)) {
                        e.dashId = dashCount;
                        hitEnemy(e, dashMult, 300f, false);
                    }
                }
            }
        } else if (moving) {
            float sp = CLASS_SPD[cls] * moveMul;
            tryMove(tmp, mx * sp * dt, my * sp * dt, PR);
            px = tmp[0];
            py = tmp[1];
        }

        if (!inTown) markSeen();

        if (want1) {
            want1 = false;
            skill1();
        }
        if (want2) {
            want2 = false;
            skill2(mx, my, ml);
        }
        if (want3) {
            want3 = false;
            drinkPotion();
        }
        if (atkHeld && atkCd <= 0 && dashT <= 0) attack();

        if (inTown) updateTown();
        updateCompanion(dt);
        updateEnemies(dt);
        updateProjectiles(dt);
        updatePlayerProjectiles(dt);
        updateLoot(dt);

        if (stairsActive) {
            float dx = px - stairsX, dy = py - stairsY;
            if (GameMath.distanceSquared(px, py, stairsX, stairsY) < 40 * 40) nextFloor();
        }
        for (int i = enemies.size() - 1; i >= 0; i--) if (enemies.get(i).dead) enemies.remove(i);
    }

    void markSeen() {
        int cx = (int) (px / TS), cy = (int) (py / TS);
        for (int y = cy - 6; y <= cy + 6; y++) {
            for (int x = cx - 6; x <= cx + 6; x++) {
                if (x < 0 || y < 0 || x >= N || y >= N) continue;
                float dx = x - cx, dy = y - cy;
                if (GameMath.distanceSquared(x, y, cx, cy) <= 38) seen[y * N + x] = true;
            }
        }
    }

    void nextFloor() {
        floor++;
        questOnFloor(floor);
        if (floor > bestFloor) bestFloor = floor;
        updateAchievement(3, bestFloor);
        hp = Math.min(maxHp, hp + maxHp * 0.3f);
        snd.play(SoundEngine.STAIRS);
        genFloor();
        saveGame();
    }

    int biomeId() { return BiomeMapGenerator.biomeForFloor(floor); }

    String biomeName() {
        switch (biomeId()) {
            case 1: return "Чёрный лес";
            case 2: return "Ледяные склепы";
            case 3: return "Пепельные пустоши";
            default: return "Забытые катакомбы";
        }
    }

    String questTitle() {
        if (questId == 0) return "Истребление: победите 15 врагов";
        if (questId == 1) return "Исследование: достигните 5 этажа";
        return "Охота: победите босса";
    }

    int questTarget() { return questId == 0 ? 15 : (questId == 1 ? 5 : 1); }

    void questOnKill(boolean boss) {
        if (questId == 0) questProgress++;
        else if (questId == 2 && boss) questProgress = 1;
        if (questProgress >= questTarget()) completeQuest();
    }

    void questOnFloor(int reachedFloor) {
        if (questId == 1) {
            questProgress = Math.max(questProgress, reachedFloor);
            if (questProgress >= questTarget()) completeQuest();
        }
    }

    void completeQuest() {
        int reward = 100 + level * 20;
        gold += reward;
        questCompletions++;
        updateAchievement(7, questCompletions);
        addText(px, py - 56, "Задание выполнено! +" + reward + " золота", 0xFFFFD24A, 17);
        snd.play(SoundEngine.LEVEL);
        questId = (questId + 1) % 3;
        questProgress = 0;
        saveGame();
    }

    void updateEffects(float dt) {
        for (int i = parts.size() - 1; i >= 0; i--) {
            Part p = parts.get(i);
            p.life -= dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vx *= 0.94f;
            p.vy *= 0.94f;
            if (p.life <= 0) parts.remove(i);
        }
        for (int i = texts.size() - 1; i >= 0; i--) {
            FText t = texts.get(i);
            t.t -= dt;
            t.y -= 38 * dt;
            if (t.t <= 0) texts.remove(i);
        }
    }

    // ---------- combat ----------
    void faceNearest(float range) {
        Enemy t = nearest(range);
        if (t != null) {
            float dx = t.x - px, dy = t.y - py;
            GameMath.normalizeDirection(dx, dy, direction);
            faceX = direction[0];
            faceY = direction[1];
        }
    }

    void attack() {
        if (cls == 0) {
            faceNearest(260);
            atkCd = 0.42f / atkSpeed;
            atkAnim = ATK_ANIM;
            snd.play(SoundEngine.SWING);
            boolean hitAny = false;
            for (int i = 0; i < enemies.size(); i++) {
                Enemy e = enemies.get(i);
                if (e.dead) continue;
                float dx = e.x - px, dy = e.y - py;
                float dist = (float) Math.sqrt(dx * dx + dy * dy) + 0.001f;
                if (dist < 118 + e.r) {
                    float dot = (dx * faceX + dy * faceY) / dist;
                    if (dist < e.r + 34 || dot > 0.3f) {
                        hitEnemy(e, 1f, 140f, true);
                        hitAny = true;
                    }
                }
            }
            if (hitAny) shake = Math.max(shake, 0.06f);
        } else {
            faceNearest(560);
            atkCd = (cls == 1 ? 0.5f : 0.38f) / atkSpeed;
            atkAnim = ATK_ANIM;
            snd.play(SoundEngine.SHOOT);
            fireProjectile(faceX, faceY, 1f, cls == 1 ? 0 : 1, cls == 1 ? 560f : 700f);
        }
    }

    void fireProjectile(float dx, float dy, float mult, int kind, float speed) {
        PProj p = new PProj();
        p.x = px + dx * 18;
        p.y = py + dy * 18 - 4;
        p.vx = dx * speed;
        p.vy = dy * speed;
        p.mult = mult;
        p.kind = kind;
        p.life = 1.1f;
        pprojs.add(p);
    }

    void skill1() {
        if (res < 30 || s1Cd > 0) return;
        res -= 30;
        s1Cd = 3f * cdrMul;
        atkAnim = ATK_ANIM;
        if (cls == 2) {
            faceNearest(560);
            snd.play(SoundEngine.SHOOT);
            float base = (float) Math.atan2(faceY, faceX);
            for (int i = -3; i <= 3; i++) {
                float a = base + i * 0.17f;
                fireProjectile((float) Math.cos(a), (float) Math.sin(a), 1.25f * skillPower, 1, 720f);
            }
            return;
        }
        float radius = cls == 0 ? 175f : 195f;
        float mult = (cls == 0 ? 2.3f : 2.1f) * skillPower;
        shake = 0.22f;
        snd.play(SoundEngine.CLEAVE);
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            float dx = e.x - px, dy = e.y - py;
            if (GameMath.distanceSquared(e.x, e.y, px, py) < (radius + e.r) * (radius + e.r)) hitEnemy(e, mult, 420f, false);
        }
        int col = cls == 0 ? 0xFFFFB347 : 0xFF70B8FF;
        for (int i = 0; i < 36; i++) {
            float a = (float) (i * Math.PI * 2 / 36);
            Part p = addPart(px, py, col, 1, 5, 5);
            p.vx = (float) Math.cos(a) * 420;
            p.vy = (float) Math.sin(a) * 420;
            p.life = p.max = 0.4f;
        }
    }

    void skill2(float mx, float my, float ml) {
        if (s2Cd > 0 || dashT > 0) return;
        float dx = faceX, dy = faceY;
        if (ml > 0.12f) {
            dx = mx / ml;
            dy = my / ml;
        }
        faceX = dx;
        faceY = dy;
        snd.play(SoundEngine.DASH);
        if (cls == 1) {
            s2Cd = 4f * cdrMul;
            invT = 0.3f;
            tmp[0] = px;
            tmp[1] = py;
            for (int i = 0; i < 16; i++) addPart(px, py, 0xFF70B8FF, 1, 120, 4);
            tryMove(tmp, dx * 230f, dy * 230f, PR);
            px = tmp[0];
            py = tmp[1];
            for (int i = 0; i < 16; i++) addPart(px, py, 0xFF70B8FF, 1, 120, 4);
            return;
        }
        dashDx = dx;
        dashDy = dy;
        dashCount++;
        if (cls == 0) {
            s2Cd = 4f * cdrMul;
            dashT = 0.2f;
            dashSpeed = 1300f;
            dashMult = 1.6f;
        } else {
            s2Cd = 3.5f * cdrMul;
            dashT = 0.25f;
            dashSpeed = 950f;
            dashMult = 0f;
        }
    }

    void drinkPotion() {
        if (s3Cd > 0 || hp >= maxHp) return;
        s3Cd = 10f * cdrMul;
        float heal = maxHp * 0.45f;
        hp = Math.min(maxHp, hp + heal);
        snd.play(SoundEngine.POTION);
        addText(px, py - 30, "+" + (int) heal, 0xFF6BE06B, 18);
        for (int i = 0; i < 18; i++) addPart(px, py, 0xFF6BE06B, 1, 80, 4);
    }

    Enemy nearest(float range) {
        Enemy best = null;
        float bd = range * range;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            float dx = e.x - px, dy = e.y - py;
            float dd = GameMath.distanceSquared(e.x, e.y, px, py);
            if (dd < bd && lineOfSight(px, py, e.x, e.y)) {
                bd = dd;
                best = e;
            }
        }
        return best;
    }

    void hitEnemy(Enemy e, float mult, float kb, boolean genRes) {
        boolean crit = rnd.nextFloat() < (5 + critBonus) / 100f;
        float dmg = GameCombat.outgoingDamage(dmgTotal, mult,
                0.9f + rnd.nextFloat() * 0.2f, crit ? 2f : 1f);
        e.hp -= dmg;
        e.hitFlash = 0.1f;
        e.aggro = true;
        if (lifesteal > 0) hp = Math.min(maxHp, hp + dmg * lifesteal / 100f);
        float dx = e.x - px, dy = e.y - py;
        GameMath.normalizeDirection(dx, dy, direction);
        float k = e.type == T_BOSS ? kb * 0.15f : (e.type == T_BRUTE ? kb * 0.5f : kb);
        e.kx += direction[0] * k;
        e.ky += direction[1] * k;
        if (genRes && cls == 0) res = Math.min(maxRes, res + 7 * resGain);
        snd.play(SoundEngine.HIT);
        addText(e.x, e.y - e.r - 8, String.valueOf((int) dmg), crit ? 0xFFFFE04A : 0xFFFFFFFF, crit ? 22 : 15);
        int blood = e.type == T_ARCHER ? 0xFF5BA05B : 0xFFB02020;
        for (int i = 0; i < (crit ? 8 : 4); i++) addPart(e.x, e.y, blood, 1, 150, 3);
        if (e.hp <= 0 && !e.dead) killEnemy(e);
    }

    void killEnemy(Enemy e) {
        e.dead = true;
        kills++;
        updateAchievement(0, kills);
        if (e.elite) updateAchievement(1, achievementProgress[1] + 1);
        if (e.type == T_BOSS) updateAchievement(2, achievementProgress[2] + 1);
        questOnKill(e.type == T_BOSS);
        if (cls == 0) res = Math.min(maxRes, res + 4 * resGain);
        gainXp(e.xp);
        for (int i = 0; i < 14; i++) addPart(e.x, e.y, 0xFFC9C2A8, 1, 200, 4);
        float s = 1 + (floor - 1) * 0.25f;
        boolean boss = e.type == T_BOSS;
        int coins = boss ? 12 : (rnd.nextFloat() < 0.7f ? 1 : 0);
        for (int i = 0; i < coins; i++) dropLoot(0, e.x, e.y, (3 + rnd.nextInt(5)) * s, null);
        if (e.elite) {
            dropLoot(0, e.x, e.y, (18 + rnd.nextInt(18)) * s, null);
            if (rnd.nextFloat() < 0.35f) dropLoot(2, e.x, e.y, 0, makeItem(1, 1));
        }
        int orbs = boss ? 3 : (rnd.nextFloat() < 0.14f ? 1 : 0);
        for (int i = 0; i < orbs; i++) dropLoot(1, e.x, e.y, 0, null);
        if (boss) {
            dropLoot(2, e.x, e.y, 0, makeItem(3, 1));
            dropLoot(2, e.x, e.y, 0, makeItem(2, 1));
            stairsActive = true;
            bannerText = "THE WAY DOWN OPENS";
            bannerT = 3f;
            shake = 0.5f;
        } else {
            float chance = e.type == T_BRUTE ? 0.35f : (e.type == T_ARCHER ? 0.12f : 0.10f);
            if (rnd.nextFloat() < chance) dropLoot(2, e.x, e.y, 0, makeItem(0, 0));
        }
    }

    void gainXp(float amount) {
        xp += amount * xpMul;
        boolean up = false;
        while (xp >= xpNext) {
            xp -= xpNext;
            level++;
            updateAchievement(4, level);
            xpNext *= 1.28f;
            up = true;
        }
        if (up) {
            recalc();
            hp = maxHp;
            snd.play(SoundEngine.LEVEL);
            addText(px, py - 50, "LEVEL UP!", 0xFFFFD24A, 26);
            bannerText = "LEVEL " + level;
            bannerT = 1.6f;
            for (int i = 0; i < 30; i++) addPart(px, py, 0xFFFFD24A, 1, 220, 4);
            saveGame();
        }
    }

    // ---------- loot ----------
    void dropLoot(int kind, float x, float y, float amount, Item item) {
        Loot l = new Loot();
        l.kind = kind;
        l.x = x + (rnd.nextFloat() - 0.5f) * 40;
        l.y = y + (rnd.nextFloat() - 0.5f) * 40;
        if (solidAt(l.x, l.y)) {
            l.x = x;
            l.y = y;
        }
        l.amount = amount;
        l.item = item;
        if (kind == 2 && item != null && item.rarity == 3) updateAchievement(5, achievementProgress[5] + 1);
        l.bob = rnd.nextFloat() * 6;
        loots.add(l);
    }

    Item makeItem(int minRarity, int bonusRolls) {
        Item it = new Item();
        it.slot = rnd.nextInt(6);
        float r = rnd.nextFloat();
        int rar = r < 0.58f ? 0 : (r < 0.87f ? 1 : (r < 0.98f ? 2 : 3));
        for (int i = 0; i < bonusRolls; i++) if (rar < 3 && rnd.nextFloat() < 0.5f) rar++;
        it.rarity = Math.max(rar, minRarity);
        float fs = 1f + SLOT_SCALE[it.slot] * Math.max(0, floor - 1);
        it.val = SLOT_BASE[it.slot] * (1f + 0.55f * it.rarity) * fs * (0.85f + rnd.nextFloat() * 0.3f);
        it.nAff = it.rarity;
        boolean[] used = new boolean[5];
        for (int a = 0; a < it.nAff; a++) {
            int t;
            do {
                t = rnd.nextInt(5);
            } while (used[t]);
            used[t] = true;
            it.affT[a] = t;
            float g = 1f + 0.12f * Math.max(0, floor - 1);
            switch (t) {
                case 0: it.affV[a] = (4 + rnd.nextFloat() * 6) * (1f + 0.04f * Math.max(0, floor - 1)); break;
                case 1: it.affV[a] = 3 + rnd.nextFloat() * 4; break;
                case 2: it.affV[a] = (10 + rnd.nextFloat() * 15) * g; break;
                case 3: it.affV[a] = (3 + rnd.nextFloat() * 5) * g; break;
                default: it.affV[a] = 1 + rnd.nextFloat() * 2; break;
            }
        }
        String[] nouns = it.slot == 0 ? WEAPON_NOUN[cls] : SLOT_NOUN[it.slot];
        String nm = PREFIX[rnd.nextInt(PREFIX.length)] + " " + nouns[rnd.nextInt(nouns.length)];
        if (it.rarity == 3) {
            it.uniqueEffect = rnd.nextInt(4);
            it.setId = it.uniqueEffect;
            String[] relics = {", Сердце углей", ", Клятва титана", ", Ветрокрыл", ", Похититель душ"};
            nm += relics[it.uniqueEffect];
        }
        it.name = nm;
        it.sockets = it.rarity == 3 ? 2 : (it.rarity == 2 ? (rnd.nextFloat() < 0.3f ? 2 : 1)
                : (it.rarity == 1 && rnd.nextFloat() < 0.3f ? 1 : 0));
        return it;
    }

    String setLine(Item it) {
        if (it == null || it.setId < 0 || it.setId > 3) return "";
        String[] names = {"Сердце углей", "Клятва титана", "Ветрокрыл", "Похититель душ"};
        int count = 0;
        for (Item worn : equip) if (worn != null && worn.setId == it.setId) count++;
        return "Комплект " + names[it.setId] + " — надето " + count + "/4 (2 и 4 части дают бонусы)";
    }

    String uniqueLine(Item it) {
        switch (it.uniqueEffect) {
            case 0: return "Уникально: +12% к урону";
            case 1: return "Уникально: +18% к здоровью";
            case 2: return "Уникально: +8% к скорости";
            case 3: return "Уникально: +2.5% к похищению жизни";
            default: return "";
        }
    }

    String primaryLine(Item it) {
        int v = (int) it.val;
        switch (it.slot) {
            case 0: return "+" + v + " Damage";
            case 4: return "+" + v + "% Crit Chance";
            case 5: return "+" + v + " Health";
            default: return "+" + v + " Armor";
        }
    }

    String affixLine(Item it, int a) {
        int v = (int) it.affV[a];
        switch (it.affT[a]) {
            case 0: return "+" + v + "% Damage";
            case 1: return "+" + v + "% Move Speed";
            case 2: return "+" + v + " Health";
            case 3: return "+" + v + " Armor";
            default: return "+" + v + "% Life Steal";
        }
    }

    void pickItem(Item it) {
        if (equip[it.slot] == null) {
            equip[it.slot] = it;
            recalc();
            addText(px, py - 40, "Equipped " + it.name, RARITY_COL[it.rarity], 16);
            snd.play(SoundEngine.ITEM);
            saveGame();
            return;
        }
        for (int i = 0; i < bag.length; i++) {
            if (bag[i] == null) {
                bag[i] = it;
                addText(px, py - 40, it.name, RARITY_COL[it.rarity], 16);
                snd.play(SoundEngine.ITEM);
                saveGame();
                return;
            }
        }
        int g = sellValue(it);
        gold += g;
        addText(px, py - 40, "Bag full: sold " + it.name + " +" + g + "g", 0xFF999999, 14);
    }

    void updateLoot(float dt) {
        for (int i = loots.size() - 1; i >= 0; i--) {
            Loot l = loots.get(i);
            float dx = px - l.x, dy = py - l.y;
            float dist = GameMath.normalizeDirection(dx, dy, direction);
            float magnet = l.kind == 2 ? 40 : 110;
            if (dist < magnet) {
                float sp = 420 * dt;
                l.x += direction[0] * sp;
                l.y += direction[1] * sp;
            }
            if (dist < 30) {
                if (l.kind == 0) {
                    gold += (int) (l.amount * goldMul);
                    snd.play(SoundEngine.COIN);
                } else if (l.kind == 1) {
                    float heal = maxHp * 0.2f;
                    hp = Math.min(maxHp, hp + heal);
                    snd.play(SoundEngine.POTION);
                    addText(px, py - 30, "+" + (int) heal, 0xFFFF5555, 16);
                } else if (l.kind == 3) {
                    float scale = 1f + (floor - 1) * 0.25f;
                    dropLoot(0, l.x, l.y, (25 + rnd.nextInt(26)) * scale, null);
                    dropLoot(2, l.x, l.y, 0, makeItem(1, 1));
                    bannerText = "СОКРОВИЩНИЦА ОТКРЫТА!";
                    bannerT = 2.2f;
                    snd.play(SoundEngine.ITEM);
                } else {
                    pickItem(l.item);
                }
                loots.remove(i);
            }
        }
    }

    void hurt(float dmg) {
        if (dashT > 0 || invT > 0 || state != STATE_PLAY) return;
        dmg = GameCombat.damageAfterArmor(dmg, armor);
        hp -= dmg;
        hurtFlash = 0.25f;
        townChannel = 0;
        shake = Math.max(shake, 0.12f);
        snd.play(SoundEngine.HURT);
        addText(px, py - 36, "-" + (int) dmg, 0xFFFF4444, 18);
        for (int i = 0; i < 5; i++) addPart(px, py, 0xFFB02020, 1, 120, 3);
        if (hp <= 0) {
            hp = 0;
            state = STATE_DEAD;
            stateT = 0;
            atkHeld = false;
            snd.play(SoundEngine.DEATH);
            saveGame();
        }
    }

    // ---------- enemies ----------
    void updateEnemies(float dt) {
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            e.hitFlash -= dt;
            e.atkCd -= dt;
            float dx = px - e.x, dy = py - e.y;
            float dist = GameMath.normalizeDirection(dx, dy, direction);
            float nx = direction[0], ny = direction[1];

            float wake = e.type == T_BOSS ? 520f : 380f;
            boolean needsSight = (!e.aggro && dist < wake)
                    || (e.type == T_ARCHER && e.atkCd <= 0 && dist < 520f);
            boolean visible = needsSight && lineOfSight(e.x, e.y, px, py);
            EnemyBrain.Decision brain = EnemyBrain.decide(
                    e.type == T_ARCHER ? EnemyBrain.ARCHER
                            : (e.type == T_BOSS ? EnemyBrain.BOSS : EnemyBrain.MELEE),
                    e.aggro, dist, e.r, PR, e.atkCd, wake, visible);
            if (brain.wake) e.aggro = true;
            float mvx = 0, mvy = 0;
            float spd = e.speed;
            if (e.aggro) {
                e.fx = nx;
                e.fy = ny;
                if (e.type == T_BOSS && e.hp < e.maxHp * 0.5f) spd *= 1.3f;
                mvx = nx * brain.forward - ny * brain.strafe;
                mvy = ny * brain.forward + nx * brain.strafe;
                if (brain.rangedAttack) {
                    e.atkCd = brain.nextAttackCooldown;
                    shoot(e.x, e.y, nx, ny, 330, e.dmg);
                }
                if (brain.meleeAttack) {
                    e.atkCd = brain.nextAttackCooldown;
                    hurt(e.dmg);
                }
                if (e.type == T_BOSS) bossLogic(e, dt);
            }

            tmp[0] = e.x;
            tmp[1] = e.y;
            tryMove(tmp, (mvx * spd + e.kx) * dt, (mvy * spd + e.ky) * dt, e.r);
            e.x = tmp[0];
            e.y = tmp[1];
            float damp = Math.min(1f, 9f * dt);
            e.kx -= e.kx * damp;
            e.ky -= e.ky * damp;

            for (int j = i + 1; j < enemies.size(); j++) {
                Enemy o = enemies.get(j);
                if (o.dead) continue;
                float ox = o.x - e.x, oy = o.y - e.y;
                float min = (e.r + o.r) * 0.9f;
                float dd = ox * ox + oy * oy;
                if (dd < min * min && dd > 0.01f) {
                    float l = (float) Math.sqrt(dd);
                    float push = (min - l) * 0.5f;
                    tmp[0] = e.x;
                    tmp[1] = e.y;
                    tryMove(tmp, -ox / l * push, -oy / l * push, e.r);
                    e.x = tmp[0];
                    e.y = tmp[1];
                    tmp[0] = o.x;
                    tmp[1] = o.y;
                    tryMove(tmp, ox / l * push, oy / l * push, o.r);
                    o.x = tmp[0];
                    o.y = tmp[1];
                }
            }
        }
    }

    void bossLogic(Enemy e, float dt) {
        e.t1 += dt;
        e.t2 += dt;
        int phase = BossBrain.phaseForHealth(e.hp, e.maxHp);
        if (phase > e.bossPhase) {
            e.bossPhase = phase;
            bannerText = phase == 2 ? "СТРАЖ ПЕПЛА: ЯРОСТЬ" : "СТРАЖ ПЕПЛА: ПОСЛЕДНЯЯ ФАЗА";
            bannerT = 2.2f;
            shake = Math.max(shake, 0.35f);
            snd.play(SoundEngine.BOSS);
            e.speed *= BossBrain.phaseSpeedMultiplier(phase);
            e.dmg *= BossBrain.phaseDamageMultiplier(phase);
        }
        if (e.bossWarn > 0) {
            e.bossWarn -= dt;
            if (e.bossWarn <= 0) {
                shake = Math.max(shake, 0.25f);
                snd.play(SoundEngine.BOSS);
                int cnt = BossBrain.volleyCount(e.bossPhase);
                float off = rnd.nextFloat() * 6.28f;
                for (int k = 0; k < cnt; k++) {
                    float a = off + k * 6.2832f / cnt;
                    shoot(e.x, e.y, (float) Math.cos(a), (float) Math.sin(a),
                            BossBrain.volleySpeed(e.bossPhase), e.dmg * BossBrain.volleyDamageScale(e.bossPhase));
                }
            }
        } else if (e.t1 >= BossBrain.volleyInterval(e.bossPhase)) {
            e.t1 = 0;
            e.bossWarn = 0.75f;
            bannerText = "СТРАЖ ГОТОВИТ ВОЛНУ — УКЛОНИТЕСЬ";
            bannerT = 0.9f;
        }
        float summonInterval = BossBrain.summonInterval(e.bossPhase);
        if (e.t2 >= summonInterval) {
            e.t2 = 0;
            float s = 1 + (floor - 1) * 0.25f;
            int summons = BossBrain.summonCount(e.bossPhase);
            for (int k = 0; k < summons; k++) {
                Enemy m = new Enemy();
                m.type = T_HOLLOW;
                m.hp = m.maxHp = 40 * s;
                m.speed = 110;
                m.dmg = 9 * s;
                m.r = 16;
                m.xp = 6;
                m.aggro = true;
                float ax = e.x + (rnd.nextFloat() - 0.5f) * 140;
                float ay = e.y + (rnd.nextFloat() - 0.5f) * 140;
                if (solidAt(ax, ay)) { ax = e.x; ay = e.y; }
                m.x = ax; m.y = ay; m.atkCd = 1f;
                enemies.add(m);
            }
            bannerText = "СТРАЖ ПРИЗЫВАЕТ НЕЖИТЬ";
            bannerT = 1.5f;
        }
    }

    void shoot(float x, float y, float dx, float dy, float speed, float dmg) {
        Proj p = new Proj();
        p.x = x;
        p.y = y;
        p.vx = dx * speed;
        p.vy = dy * speed;
        p.dmg = dmg;
        p.life = 3f;
        projs.add(p);
    }

    void updateProjectiles(float dt) {
        for (int i = projs.size() - 1; i >= 0; i--) {
            Proj p = projs.get(i);
            p.x = ProjectileMotion.nextPosition(p.x, p.vx, dt);
            p.y = ProjectileMotion.nextPosition(p.y, p.vy, dt);
            p.life = ProjectileMotion.remainingLife(p.life, dt);
            if (ProjectileMotion.overlaps(px, py, p.x, p.y, PR + 7)) {
                hurt(p.dmg);
                projs.remove(i);
            } else if (ProjectileMotion.expired(p.life) || solidAt(p.x, p.y)) {
                projs.remove(i);
            }
        }
    }

    void updatePlayerProjectiles(float dt) {
        for (int i = pprojs.size() - 1; i >= 0; i--) {
            PProj p = pprojs.get(i);
            p.x = ProjectileMotion.nextPosition(p.x, p.vx, dt);
            p.y = ProjectileMotion.nextPosition(p.y, p.vy, dt);
            p.life = ProjectileMotion.remainingLife(p.life, dt);
            boolean gone = ProjectileMotion.expired(p.life) || solidAt(p.x, p.y);
            if (!gone) {
                for (int k = 0; k < enemies.size(); k++) {
                    Enemy e = enemies.get(k);
                    if (e.dead) continue;
                    if (ProjectileMotion.overlaps(e.x, e.y, p.x, p.y, e.r + 8)) {
                        if (p.comp) compHit(e, dmgTotal * p.mult);
                        else hitEnemy(e, p.mult, p.kind == 0 ? 160f : 90f, false);
                        if (p.kind == 0) {
                            for (int q = 0; q < 6; q++) addPart(p.x, p.y, 0xFF70B8FF, 1, 120, 3);
                        }
                        gone = true;
                        break;
                    }
                }
            }
            if (gone) pprojs.remove(i);
        }
    }

    Part addPart(float x, float y, int color, int count, float speed, float size) {
        Part last = null;
        for (int i = 0; i < count; i++) {
            Part p = new Part();
            p.x = x;
            p.y = y;
            float a = rnd.nextFloat() * 6.2832f;
            float s = rnd.nextFloat() * speed;
            p.vx = (float) Math.cos(a) * s;
            p.vy = (float) Math.sin(a) * s;
            p.life = p.max = 0.3f + rnd.nextFloat() * 0.4f;
            p.size = size * (0.6f + rnd.nextFloat() * 0.8f);
            p.color = color;
            parts.add(p);
            last = p;
        }
        return last;
    }

    void addText(float x, float y, String s, int color, float size) {
        FText t = new FText();
        t.s = s;
        t.x = x;
        t.y = y;
        t.t = 1f;
        t.color = color;
        t.size = size;
        texts.add(t);
    }

    static float clamp(float v, float lo, float hi) {
        return GameMath.clamp(v, lo, hi);
    }

    static float camClamp(float v, float view) {
        if (view >= WORLD) return (WORLD - view) / 2f;
        return clamp(v, 0, WORLD - view);
    }


    // =====================================================================
    // Stage 3: canvas, town, companions, talents, smith, jeweler, menus
    // =====================================================================
    Canvas lock() {
        try {
            if (Build.VERSION.SDK_INT >= 26) return holder.lockHardwareCanvas();
        } catch (Throwable ignored) {
        }
        return holder.lockCanvas();
    }

    // ---------- hud button row (top right) ----------
    float hbW() { return 58 * d; }
    float hbH() { return 30 * d; }
    float hbT() { return 70 * d; }
    float hbL(int i) { return W - 14 * d - (i + 1) * hbW() - i * 6 * d; }

    void openUi(int st) {
        snd.play(SoundEngine.CLICK);
        state = st;
        stateT = 0;
        selType = 0;
        invMsg = "";
        invMsgT = 0;
        atkHeld = false;
        joyId = -1;
        atkId = -1;
        joyDx = joyDy = 0;
    }

    void closeUi() {
        snd.play(SoundEngine.CLICK);
        state = STATE_PLAY;
        saveGame();
    }

    void hudButton(int i) {
        if (i == 4) { openUi(STATE_ACHIEVEMENTS); return; }
        switch (i) {
            case 0:
                invMode = 0;
                openUi(STATE_INV);
                break;
            case 1:
                openUi(STATE_TALENT);
                break;
            case 2:
                startTownPortal();
                break;
            default:
                snd.setMuted(!snd.isMuted());
                snd.play(SoundEngine.CLICK);
                saveGame();
                break;
        }
    }

    // ---------- town ----------
    void genTown() {
        clearTransient();
        inTown = true;
        townChannel = 0;
        tiles = new byte[N * N];
        seen = new boolean[N * N];
        java.util.Arrays.fill(seen, true);
        for (int y = 8; y <= 51; y++) for (int x = 6; x <= 53; x++) tiles[y * N + x] = 1;
        for (int i = 0; i < buildings.length; i++) {
            int[] b = buildings[i];
            for (int y = b[1]; y < b[1] + b[3]; y++) for (int x = b[0]; x < b[0] + b[2]; x++) tiles[y * N + x] = 3;
        }
        rooms.clear();
        stairsActive = false;
        stairsX = -1000;
        stairsY = -1000;
        bossFloor = false;
        portalX = 30 * TS;
        portalY = 30 * TS;
        npcPos[0][0] = 12.5f * TS;
        npcPos[0][1] = 14.3f * TS;
        npcPos[1][0] = 47.5f * TS;
        npcPos[1][1] = 14.3f * TS;
        npcPos[2][0] = 12.5f * TS;
        npcPos[2][1] = 46.5f * TS;
        npcPos[3][0] = 47.5f * TS;
        npcPos[3][1] = 46.5f * TS;
        lamps.clear();
        float[][] lp = {{24, 18}, {36, 18}, {24, 42}, {36, 42}, {9, 30}, {51, 30}, {30, 12}, {30, 48}, {18, 30}, {42, 30}};
        for (int i = 0; i < lp.length; i++) lamps.add(new float[]{lp[i][0] * TS + TS / 2, lp[i][1] * TS + TS / 2});
        px = 30 * TS;
        py = 33.5f * TS;
        hp = maxHp;
        res = 0;
        lastNpc = -1;
        portalArmed = false;
        placeCompanion();
        bannerText = "EMBERFALL";
        bannerT = 2.5f;
    }

    void goToTown() {
        snd.play(SoundEngine.STAIRS);
        genTown();
        saveGame();
    }

    void startTownPortal() {
        if (inTown) {
            addText(px, py - 40, "You are already in town", 0xFFCCCCCC, 14);
            return;
        }
        if (townChannel > 0) return;
        townChannel = 2.5f;
        addText(px, py - 40, "Opening portal...", 0xFF8FB8FF, 16);
        snd.play(SoundEngine.POTION);
    }

    void updateTown() {
        int near = -1;
        for (int i = 0; i < 4; i++) {
            float dx = px - npcPos[i][0], dy = py - npcPos[i][1];
            if (GameMath.distanceSquared(px, py, npcPos[i][0], npcPos[i][1]) < 80f * 80f) near = i;
        }
        if (near >= 0) {
            if (near != lastNpc) {
                lastNpc = near;
                openNpc(near);
                return;
            }
        } else {
            boolean far = true;
            for (int i = 0; i < 4; i++) {
                float dx = px - npcPos[i][0], dy = py - npcPos[i][1];
                if (GameMath.distanceSquared(px, py, npcPos[i][0], npcPos[i][1]) < 130f * 130f) far = false;
            }
            if (far) lastNpc = -1;
        }
        float dx = px - portalX, dy = py - portalY;
        float dd = GameMath.distanceSquared(px, py, portalX, portalY);
        if (dd < 52f * 52f) {
            if (portalArmed) {
                portalArmed = false;
                selFloor = Math.min(Math.max(1, floor), bestFloor);
                menuType = 4;
                openUi(STATE_MENU);
            }
        } else if (dd > 110f * 110f) {
            portalArmed = true;
        }
    }

    void openNpc(int i) {
        switch (i) {
            case 0:
                invMode = 1;
                openUi(STATE_INV);
                break;
            case 1:
                invMode = 2;
                openUi(STATE_INV);
                break;
            case 2:
                menuType = 3;
                openUi(STATE_MENU);
                break;
            default:
                menuType = 5;
                storyPage = 0;
                openUi(STATE_MENU);
                break;
        }
    }

    String storySpeaker() { return "Мудрец Элоуэн"; }

    String storyLine() {
        switch (storyPage) {
            case 0: return "Пепелфолл стоит на краю гибели. Из глубин под городом доносится зов.";
            case 1: return "Страж Пепла охраняет проходы между древними землями. Каждый пятый этаж ведёт к нему.";
            case 2: return "Собирай снаряжение, укрепляйся и не доверяй тишине. Враги становятся сильнее с каждым этажом.";
            default: return "Найди источник порчи. Когда будешь готов — портал откроет путь вниз.";
        }
    }

    // ---------- companions ----------
    void placeCompanion() {
        compX = px - 40;
        compY = py + 30;
        if (solidAt(compX, compY)) {
            compX = px;
            compY = py;
        }
        compCd = 0.5f;
        compHealCd = 3f;
    }

    void compHit(Enemy e, float dmg) {
        dmg *= 0.9f + rnd.nextFloat() * 0.2f;
        e.hp -= dmg;
        e.hitFlash = 0.1f;
        e.aggro = true;
        addText(e.x, e.y - e.r - 8, String.valueOf((int) dmg), 0xFF9ADFFF, 13);
        for (int i = 0; i < 3; i++) addPart(e.x, e.y, 0xFFB02020, 1, 120, 3);
        snd.play(SoundEngine.HIT);
        if (e.hp <= 0 && !e.dead) killEnemy(e);
    }

    void updateCompanion(float dt) {
        if (compType < 0) return;
        compCd -= dt;
        compHealCd -= dt;
        compSwing -= dt;
        float dxp = px - compX, dyp = py - compY;
        if (dxp * dxp + dyp * dyp > 700f * 700f) {
            compX = px - 30;
            compY = py;
        }
        float range = compType == 0 ? 280f : (compType == 1 ? 480f : 420f);
        Enemy t = null;
        float bd = range * range;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            float dx = e.x - compX, dy = e.y - compY;
            float dd = GameMath.distanceSquared(e.x, e.y, compX, compY);
            float qx = e.x - px, qy = e.y - py;
            if (dd < bd && GameMath.distanceSquared(e.x, e.y, px, py) < 560f * 560f && lineOfSight(compX, compY, e.x, e.y)) {
                bd = dd;
                t = e;
            }
        }
        float goalX = px - faceX * 60 - faceY * 40, goalY = py - faceY * 60 + faceX * 40;
        boolean chase = false;
        if (t != null && compType == 0) {
            goalX = t.x;
            goalY = t.y;
            chase = true;
        }
        float gx = goalX - compX, gy = goalY - compY;
        float gd = GameMath.normalizeDirection(gx, gy, direction);
        float nx = direction[0], ny = direction[1];
        float stop = chase ? t.r + 28 : 26;
        compMoving = gd > stop;
        if (compMoving) {
            tmp[0] = compX;
            tmp[1] = compY;
            tryMove(tmp, nx * 230f * dt, ny * 230f * dt, 14);
            compX = tmp[0];
            compY = tmp[1];
            compFx = nx;
            compFy = ny;
        }
        if (t != null) {
            float ax = t.x - compX, ay = t.y - compY;
            float al = GameMath.normalizeDirection(ax, ay, direction);
            compFx = direction[0];
            compFy = direction[1];
            if (compCd <= 0) {
                float factor = Defs.COMP_DMG[compType] * (1f + 0.2f * compRank) * compDmgMul;
                if (compType == 0) {
                    if (al < t.r + 48) {
                        compHit(t, dmgTotal * factor);
                        compCd = 0.9f;
                        compSwing = 0.2f;
                    }
                } else {
                    compCd = compType == 1 ? 1.0f : 1.4f;
                    compSwing = 0.15f;
                    PProj p = new PProj();
                    p.x = compX;
                    p.y = compY - 6;
                    p.vx = compFx * 640f;
                    p.vy = compFy * 640f;
                    p.mult = factor;
                    p.kind = compType == 1 ? 1 : 0;
                    p.comp = true;
                    p.life = 1.1f;
                    pprojs.add(p);
                }
            }
        }
        if (compType == 2 && compHealCd <= 0 && hp < maxHp) {
            compHealCd = 3.5f;
            float heal = maxHp * (0.03f + 0.005f * compRank);
            hp = Math.min(maxHp, hp + heal);
            addText(px, py - 30, "+" + (int) heal, 0xFF6BE06B, 15);
            for (int i = 0; i < 8; i++) addPart(px, py, 0xFF6BE06B, 1, 70, 3);
        }
    }

    int hireCost() { return 150 + 50 * level; }
    int trainCost() { return 200 * (compRank + 1); }

    void hireComp(int i) {
        if (compType == i) {
            say("Already with you");
            return;
        }
        int c = hireCost();
        if (gold < c) {
            say("Not enough gold");
            return;
        }
        gold -= c;
        compType = i;
        compRank = 0;
        placeCompanion();
        snd.play(SoundEngine.LEVEL);
        saveGame();
    }

    void trainComp() {
        if (compType < 0) {
            say("Hire a companion first");
            return;
        }
        if (compRank >= 5) {
            say("Training is at maximum");
            return;
        }
        int c = trainCost();
        if (gold < c) {
            say("Not enough gold");
            return;
        }
        gold -= c;
        compRank++;
        snd.play(SoundEngine.ITEM);
        saveGame();
    }

    // ---------- talents and specializations ----------
    int spent() {
        int s = 0;
        for (int i = 0; i < talent.length; i++) s += talent[i];
        return s;
    }

    int freePoints() { return Math.max(0, level - 1 - spent()); }

    boolean talentUnlocked(int i) { return spent() >= (i % 4) * 2; }

    void addTalent(int i) {
        if (talent[i] >= Defs.T_MAX) {
            say("Talent is at maximum rank");
            return;
        }
        if (!talentUnlocked(i)) {
            say("Spend " + ((i % 4) * 2) + " points in the tree first");
            return;
        }
        if (freePoints() <= 0) {
            say("No talent points. Gain a level");
            return;
        }
        talent[i]++;
        recalc();
        snd.play(SoundEngine.ITEM);
        saveGame();
    }

    int resetCost() { return 50 * level; }

    void resetTalents() {
        if (spent() == 0) return;
        int c = resetCost();
        if (gold < c) {
            say("Reset costs " + c + " gold");
            return;
        }
        gold -= c;
        for (int i = 0; i < talent.length; i++) talent[i] = 0;
        recalc();
        snd.play(SoundEngine.POTION);
        saveGame();
    }

    void setSpec(int s) {
        if (s == spec) return;
        if (!inTown) {
            say("You can change specialization only in town");
            return;
        }
        spec = s;
        recalc();
        snd.play(SoundEngine.LEVEL);
        saveGame();
    }

    float[] talentRect(int k) {
        float l = ipL(), t = ipT(), w = ipW();
        float cw = (w - 28 * d - 16 * d) / 3f;
        if (k == 0) return new float[]{l + w - 48 * d, t + 6 * d, 42 * d, 32 * d};
        if (k == 1) return new float[]{l + w - 156 * d, t + 6 * d, 100 * d, 32 * d};
        if (k <= 4) {
            int i = k - 2;
            return new float[]{l + 14 * d + i * (cw + 8 * d), t + 42 * d, cw, 76 * d};
        }
        int id = k - 5;
        int col = id / 4, row = id % 4;
        return new float[]{l + 14 * d + col * (cw + 8 * d), t + 128 * d + row * 46 * d, cw, 42 * d};
    }

    void talentTap(float x, float y) {
        if (hitR(x, y, talentRect(0))) {
            closeUi();
            return;
        }
        if (hitR(x, y, talentRect(1))) {
            resetTalents();
            return;
        }
        for (int i = 0; i < 3; i++) {
            if (hitR(x, y, talentRect(2 + i))) {
                setSpec(i);
                return;
            }
        }
        for (int i = 0; i < 12; i++) {
            if (hitR(x, y, talentRect(5 + i))) {
                addTalent(i);
                return;
            }
        }
    }

    // ---------- smith and jeweler ----------
    int upgradeCost(Item it) { return 60 * (it.plus + 1) * (1 + it.rarity); }
    int reforgeCost(Item it) { return 120 * (1 + it.rarity); }

    void upgradeItem(Item it) {
        if (it.plus >= 5) {
            say("Already at maximum +5");
            return;
        }
        int c = upgradeCost(it);
        if (gold < c) {
            say("Not enough gold");
            return;
        }
        gold -= c;
        it.plus++;
        it.val *= 1.10f;
        recalc();
        snd.play(SoundEngine.ITEM);
        saveGame();
    }

    void rollAffixes(Item it) {
        boolean[] used = new boolean[5];
        float g = 1f + 0.12f * Math.max(0, Math.max(floor, bestFloor) - 1);
        for (int a = 0; a < it.nAff; a++) {
            int t;
            do {
                t = rnd.nextInt(5);
            } while (used[t]);
            used[t] = true;
            it.affT[a] = t;
            switch (t) {
                case 0: it.affV[a] = (4 + rnd.nextFloat() * 6) * (1f + 0.04f * Math.max(0, floor - 1)); break;
                case 1: it.affV[a] = 3 + rnd.nextFloat() * 4; break;
                case 2: it.affV[a] = (10 + rnd.nextFloat() * 15) * g; break;
                case 3: it.affV[a] = (3 + rnd.nextFloat() * 5) * g; break;
                default: it.affV[a] = 1 + rnd.nextFloat() * 2; break;
            }
        }
    }

    void reforgeItem(Item it) {
        if (it.nAff == 0) {
            say("This item has nothing to reforge");
            return;
        }
        int c = reforgeCost(it);
        if (gold < c) {
            say("Not enough gold");
            return;
        }
        gold -= c;
        rollAffixes(it);
        recalc();
        snd.play(SoundEngine.ITEM);
        saveGame();
    }

    void socketGem(Item it, int type) {
        int slot = -1;
        for (int i = 0; i < it.sockets && i < 2; i++) {
            if (it.gem[i] == 0) {
                slot = i;
                break;
            }
        }
        if (slot < 0) {
            say(it.sockets == 0 ? "This item has no sockets" : "All sockets are full");
            return;
        }
        int c = Defs.GEM_COST[gemTier];
        if (gold < c) {
            say("Not enough gold");
            return;
        }
        gold -= c;
        it.gem[slot] = type * 3 + gemTier + 1;
        recalc();
        snd.play(SoundEngine.LEVEL);
        saveGame();
    }

    void removeGem(Item it) {
        for (int i = Math.min(it.sockets, 2) - 1; i >= 0; i--) {
            if (it.gem[i] != 0) {
                it.gem[i] = 0;
                recalc();
                snd.play(SoundEngine.CLICK);
                saveGame();
                return;
            }
        }
        say("No gems to remove");
    }

    // ---------- portal and mercenary menus ----------
    float mpW() { return Math.min(W - 16 * d, 600 * d); }
    float mpH() { return Math.min(H - 12 * d, 290 * d); }
    float mpL() { return (W - mpW()) / 2f; }
    float mpT() { return (H - mpH()) / 2f; }

    float[] menuClose() {
        return new float[]{mpL() + mpW() - 48 * d, mpT() + 6 * d, 42 * d, 32 * d};
    }

    float[] portalRect(int k) {
        float cx = mpL() + mpW() / 2f, cy = mpT() + mpH() / 2f, b = mpT() + mpH();
        switch (k) {
            case 0: return new float[]{cx - 170 * d, cy - 26 * d, 64 * d, 52 * d};
            case 1: return new float[]{cx + 106 * d, cy - 26 * d, 64 * d, 52 * d};
            case 2: return new float[]{cx - 40 * d, cy + 36 * d, 80 * d, 30 * d};
            case 3: return new float[]{cx - 150 * d, b - 58 * d, 140 * d, 42 * d};
            default: return new float[]{cx + 10 * d, b - 58 * d, 140 * d, 42 * d};
        }
    }

    float[] mercRect(int k) {
        float cw = (mpW() - 28 * d - 16 * d) / 3f;
        if (k < 3) return new float[]{mpL() + 14 * d + k * (cw + 8 * d), mpT() + 44 * d, cw, 150 * d};
        float b = mpT() + mpH();
        if (k == 3) return new float[]{mpL() + 14 * d, b - 52 * d, 210 * d, 40 * d};
        return new float[]{mpL() + 232 * d, b - 52 * d, 130 * d, 40 * d};
    }

    void menuTap(float x, float y) {
        if (hitR(x, y, menuClose())) {
            closeUi();
            return;
        }
        if (menuType == 5) {
            if (storyPage < 3) {
                storyPage++;
                snd.play(SoundEngine.CLICK);
            } else {
                closeUi();
            }
            return;
        }
        if (menuType == 4) {
            if (hitR(x, y, portalRect(0))) {
                selFloor = Math.max(1, selFloor - 1);
                snd.play(SoundEngine.CLICK);
            } else if (hitR(x, y, portalRect(1))) {
                selFloor = Math.min(bestFloor, selFloor + 1);
                snd.play(SoundEngine.CLICK);
            } else if (hitR(x, y, portalRect(2))) {
                selFloor = bestFloor;
                snd.play(SoundEngine.CLICK);
            } else if (hitR(x, y, portalRect(3))) {
                floor = selFloor;
                genFloor();
                saveGame();
                snd.play(SoundEngine.STAIRS);
                state = STATE_PLAY;
            } else if (hitR(x, y, portalRect(4))) {
                closeUi();
            }
        } else if (menuType == 3) {
            for (int i = 0; i < 3; i++) {
                if (hitR(x, y, mercRect(i))) {
                    hireComp(i);
                    return;
                }
            }
            if (hitR(x, y, mercRect(3))) trainComp();
            else if (hitR(x, y, mercRect(4))) {
                if (compType >= 0) {
                    compType = -1;
                    compRank = 0;
                    snd.play(SoundEngine.CLICK);
                    saveGame();
                }
            }
        }
    }
}
