package com.ashencrusade.desktop;

import com.ashencrusade.core.GameMath;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Android-parity item generation, world drops, pickup, equipment and persistence. */
public final class DesktopLootSystem {
    public static final int SLOT_COUNT = 6, BAG_SIZE = 24;
    private static final float[] SLOT_BASE = {6f, 4f, 8f, 3f, 2.5f, 15f};
    private static final float[] SLOT_SCALE = {.14f, .14f, .14f, .14f, .05f, .14f};
    private static final String[] PREFIX = {"Ember","Gloom","Ashen","Vile","Iron","Hollow","Dusk","Crypt","Storm","Pale"};
    private static final String[][] WEAPONS = {
        {"Blade","Cleaver","Saber","Hammer"}, {"Staff","Wand","Scepter","Rod"},
        {"Bow","Longbow","Crossbow","Recurve"}
    };
    private static final String[][] SLOT_NAMES = {
        null, {"Helm","Hood","Crown","Circlet"}, {"Plate","Hauberk","Mail","Cuirass"},
        {"Boots","Greaves","Treads"}, {"Band","Signet","Loop"}, {"Amulet","Charm","Talisman"}
    };
    private static final String[] SETS = {"Сердце углей","Клятва титана","Ветрокрыл","Похититель душ"};
    private static final float[][] GEM_VALUES = {{3,6,10},{2,4,7},{20,45,90},{8,18,35}};
    private static final int[] GEM_COSTS = {100,400,1500};
    private static final String[] GEM_NAMES = {"Рубин","Изумруд","Сапфир","Топаз"};
    private static final String[] GEM_TIERS = {"Крошечный","Тусклый","Совершенный"};
    private final Random random = new Random();
    private int selectedGemTier;
    private int treasureFloor = 1, treasureHeroClass;
    private int pendingLegendaryDrops;
    private final List<Drop> drops = new ArrayList<>();
    private final Item[] equipment = new Item[SLOT_COUNT];
    private final Item[] bag = new Item[BAG_SIZE];
    private String lastMessage = "";

    public static final class Item {
        public int slot, rarity, affixCount, plus, sockets, uniqueEffect = -1, setId = -1;
        public final int[] affixType = new int[3], gems = new int[2];
        public final float[] affixValue = new float[3];
        public float value;
        public String name = "";
        public String rarityName() { return new String[]{"Обычный","Магический","Редкий","Легендарный"}[Math.max(0,Math.min(3,rarity))]; }
    }
    public static final class Drop {
        public int kind;
        public float x, y, amount;
        public Item item;
    }
    public static final class Stats {
        public float damage, damagePercent, armor, crit, movePercent, lifeSteal, maxHealth;
        public float skillPower = 1f, attackSpeed = 1f;
        public float cooldownReduction, resourceGain, goldFind, xpGain, companionDamage;
    }

    public void reset() { drops.clear(); for(int i=0;i<SLOT_COUNT;i++) equipment[i]=null; for(int i=0;i<BAG_SIZE;i++) bag[i]=null; lastMessage=""; pendingLegendaryDrops=0; }

    /** Mirrors Android GameView.killEnemy drop counts, values and chances. */
    public void enemyDefeated(float x, float y, boolean boss, boolean elite,
                              boolean archer, boolean brute, int floor, int heroClass) {
        float floorScale = 1f + (Math.max(1, floor) - 1) * 0.25f;
        int coinDrops = boss ? 12 : (random.nextFloat() < 0.7f ? 1 : 0);
        for (int i = 0; i < coinDrops; i++) {
            addDrop(0, x, y, (3 + random.nextInt(5)) * floorScale, null);
        }
        if (elite) {
            addDrop(0, x, y, (18 + random.nextInt(18)) * floorScale, null);
            if (random.nextFloat() < 0.35f) {
                addDrop(2, x, y, 0, makeItem(1, 1, floor, heroClass));
            }
        }

        int healingOrbs = boss ? 3 : (random.nextFloat() < 0.14f ? 1 : 0);
        for (int i = 0; i < healingOrbs; i++) addDrop(1, x, y, 0, null);

        if (boss) {
            addDrop(2, x, y, 0, makeItem(3, 1, floor, heroClass));
            addDrop(2, x, y, 0, makeItem(2, 1, floor, heroClass));
        } else {
            float itemChance = brute ? 0.35f : (archer ? 0.12f : 0.10f);
            if (random.nextFloat() < itemChance) {
                addDrop(2, x, y, 0, makeItem(0, 0, floor, heroClass));
            }
        }
    }

    public void clearFloorDrops() { drops.clear(); }
    public void dropGold(float x,float y,float amount) { addDrop(0,x,y,amount,null); }
    public void dropHealthOrb(float x,float y) { addDrop(1,x,y,0,null); }

    /** Places a one-use treasure chest; approaching it opens it and releases rewards. */
    public void dropTreasureChest(float x, float y, int floor, int heroClass) {
        treasureFloor = Math.max(1, floor);
        treasureHeroClass = Math.max(0, Math.min(2, heroClass));
        addDrop(3, x, y, 0, null);
    }

    private void addDrop(int kind,float x,float y,float amount,Item item) {
        Drop d=new Drop(); d.kind=kind; d.x=x+(random.nextFloat()-.5f)*40f; d.y=y+(random.nextFloat()-.5f)*40f;
        d.amount=amount; d.item=item; drops.add(d);
        if (kind == 2 && item != null && item.rarity == 3) pendingLegendaryDrops++;
    }

    public Item makeItem(int minRarity,int bonusRolls,int floor,int heroClass) {
        Item it=new Item(); it.slot=random.nextInt(SLOT_COUNT);
        float r=random.nextFloat(); int rarity=r<.58f?0:(r<.87f?1:(r<.98f?2:3));
        for(int i=0;i<bonusRolls;i++) if(rarity<3 && random.nextFloat()<.5f) rarity++;
        it.rarity=Math.max(rarity,minRarity);
        float depth=Math.max(0,floor-1);
        it.value=SLOT_BASE[it.slot]*(1f+.55f*it.rarity)*(1f+SLOT_SCALE[it.slot]*depth)*(.85f+random.nextFloat()*.3f);
        it.affixCount=it.rarity; boolean[] used=new boolean[5];
        for(int a=0;a<it.affixCount;a++) {
            int type; do { type=random.nextInt(5); } while(used[type]); used[type]=true; it.affixType[a]=type;
            float growth=1f+.12f*depth;
            switch(type) {
                case 0: it.affixValue[a]=(4+random.nextFloat()*6)*(1f+.04f*depth); break;
                case 1: it.affixValue[a]=3+random.nextFloat()*4; break;
                case 2: it.affixValue[a]=(10+random.nextFloat()*15)*growth; break;
                case 3: it.affixValue[a]=(3+random.nextFloat()*5)*growth; break;
                default: it.affixValue[a]=1+random.nextFloat()*2; break;
            }
        }
        int cls=Math.max(0,Math.min(2,heroClass));
        String[] nouns=it.slot==0?WEAPONS[cls]:SLOT_NAMES[it.slot];
        it.name=PREFIX[random.nextInt(PREFIX.length)]+" "+nouns[random.nextInt(nouns.length)];
        if(it.rarity==3) { it.uniqueEffect=random.nextInt(4); it.setId=it.uniqueEffect; it.name+=", "+SETS[it.setId]; }
        it.sockets=it.rarity==3?2:(it.rarity==2?(random.nextFloat()<.3f?2:1):(it.rarity==1&&random.nextFloat()<.3f?1:0));
        return it;
    }

    public int update(float dt,float px,float py,float goldMultiplier) {
        int goldEarned=0;
        for(int i=drops.size()-1;i>=0;i--) {
            Drop d=drops.get(i); float dx=px-d.x,dy=py-d.y;
            float dist=GameMath.normalizeDirection(dx,dy,new float[2]);
            float magnet=(d.kind==2 || d.kind==3)?0f:110f;
            if(dist<magnet && dist>0.001f) { float step=Math.min(1f,420f*dt/dist); d.x+=dx*step; d.y+=dy*step; }
            if(dist<30f) {
                if(d.kind==0) goldEarned+=(int)(d.amount*goldMultiplier);
                else if(d.kind==1) pendingHealing++;
                else if(d.kind==3) {
                    float scale = 1f + (treasureFloor - 1) * 0.25f;
                    addDrop(0, d.x, d.y, (25 + random.nextInt(26)) * scale, null);
                    addDrop(2, d.x, d.y, 0, makeItem(1, 1, treasureFloor, treasureHeroClass));
                    lastMessage = "Сокровищница открыта!";
                } else pickup(d.item);
                drops.remove(i);
            }
        }
        return goldEarned;
    }

    private void pickup(Item item) {
        if(item==null) return;
        if(equipment[item.slot]==null) { equipment[item.slot]=item; lastMessage="Надето: "+item.name; }
        else {
            for(int i=0;i<bag.length;i++) if(bag[i]==null) { bag[i]=item; lastMessage="Получено: "+item.name; return; }
            int sale=sellValue(item); lastMessage="Рюкзак полон: продано за "+sale+" золота"; pendingGold+=sale;
        }
    }
    private int pendingGold, pendingHealing;
    public int takePendingGold(){int v=pendingGold;pendingGold=0;return v;}
    public int takeHealingCount(){int count=pendingHealing;pendingHealing=0;return count;}
    public int sellValue(Item it){return (int)(it.value*4f*(1+it.rarity)+it.affixCount*6);}
    public String takeMessage(){String m=lastMessage;lastMessage="";return m;}
    public List<Drop> drops(){return drops;}
    public int takeLegendaryDropCount(){int count=pendingLegendaryDrops;pendingLegendaryDrops=0;return count;}
    public int bestEquippedSetCount(){int[] counts=new int[4];for(Item it:equipment)if(it!=null&&it.setId>=0&&it.setId<4)counts[it.setId]++;int best=0;for(int count:counts)best=Math.max(best,count);return best;}
    public Item equipped(int slot){return equipment[slot];}
    public Item bagItem(int slot){return bag[slot];}
    public boolean addToBag(Item item) {
        if (item == null) return false;
        for (int i = 0; i < bag.length; i++) if (bag[i] == null) { bag[i] = item; return true; }
        return false;
    }
    public boolean equipBagItem(int bagSlot){if(bagSlot<0||bagSlot>=BAG_SIZE||bag[bagSlot]==null)return false; Item it=bag[bagSlot]; Item old=equipment[it.slot]; equipment[it.slot]=it; bag[bagSlot]=old; lastMessage="Экипировка обновлена: "+it.name; return true;}

    /** Returns equipped gear to the first free backpack slot. */
    public boolean unequipEquipment(int equipmentSlot) {
        if (equipmentSlot < 0 || equipmentSlot >= SLOT_COUNT || equipment[equipmentSlot] == null) return false;
        for (int i = 0; i < bag.length; i++) if (bag[i] == null) {
            bag[i] = equipment[equipmentSlot]; equipment[equipmentSlot] = null; return true;
        }
        lastMessage = "Рюкзак полон"; return false;
    }

    /** Sells a selected backpack item and returns its gold value, or -1 if empty. */
    public int sellBagItem(int bagSlot) {
        if (bagSlot < 0 || bagSlot >= BAG_SIZE || bag[bagSlot] == null) return -1;
        int value = sellValue(bag[bagSlot]); bag[bagSlot] = null; return value;
    }

    public Stats stats(int heroClass,int level,float baseHp) {
        return stats(heroClass, level, baseHp, null);
    }

    /** Combines gear, gems, set bonuses, specialization and talent modifiers. */
    public Stats stats(int heroClass,int level,float baseHp,float[] modifiers) {
        float[] mod = new float[DesktopCharacterSystems.MOD_COUNT];
        if (modifiers != null) System.arraycopy(modifiers, 0, mod, 0,
                Math.min(modifiers.length, mod.length));
        Stats s=new Stats();
        s.damage=0;s.damagePercent=mod[DesktopCharacterSystems.MOD_DAMAGE];
        s.armor=0;s.crit=mod[DesktopCharacterSystems.MOD_CRIT];
        s.movePercent=mod[DesktopCharacterSystems.MOD_MOVE];
        s.lifeSteal=mod[DesktopCharacterSystems.MOD_LIFESTEAL];
        s.maxHealth=baseHp+(level-1)*14f;
        s.skillPower=1f+mod[DesktopCharacterSystems.MOD_SKILL]/100f;
        s.attackSpeed=1f+mod[DesktopCharacterSystems.MOD_ATTACK_SPEED]/100f;
        s.cooldownReduction=mod[DesktopCharacterSystems.MOD_COOLDOWN];
        s.resourceGain=mod[DesktopCharacterSystems.MOD_RESOURCE];
        s.goldFind=mod[DesktopCharacterSystems.MOD_GOLD];
        s.xpGain=mod[DesktopCharacterSystems.MOD_XP];
        s.companionDamage=mod[DesktopCharacterSystems.MOD_COMPANION];
        int[] sets=new int[4];
        for(Item it:equipment) if(it!=null) {
            if(it.setId>=0&&it.setId<4)sets[it.setId]++;
            switch(it.slot){case 0:s.damage+=it.value;break;case 4:s.crit+=it.value;break;case 5:s.maxHealth+=it.value;break;default:s.armor+=it.value;}
            for(int a=0;a<it.affixCount;a++)switch(it.affixType[a]){case 0:s.damagePercent+=it.affixValue[a];break;case 1:s.movePercent+=it.affixValue[a];break;case 2:s.maxHealth+=it.affixValue[a];break;case 3:s.armor+=it.affixValue[a];break;default:s.lifeSteal+=it.affixValue[a];}
            if(it.uniqueEffect==0)s.damagePercent+=12f;
            else if(it.uniqueEffect==1)s.maxHealth+=baseHp*.18f;
            else if(it.uniqueEffect==2)s.movePercent+=8f;
            else if(it.uniqueEffect==3)s.lifeSteal+=2.5f;
        }
        if(sets[0]>=2)s.damagePercent+=8f;
        if(sets[1]>=2)s.maxHealth+=baseHp*.12f;
        if(sets[2]>=2)s.movePercent+=6f;
        if(sets[3]>=2)s.lifeSteal+=1.5f;
        if(sets[0]>=4)s.skillPower+=.15f;
        if(sets[1]>=4)s.armor+=10f;
        if(sets[2]>=4)s.attackSpeed+=.10f;
        if(sets[3]>=4)s.lifeSteal+=3f;
        for(Item it:equipment) if(it!=null) for(int g=0;g<Math.min(2,it.sockets);g++) { int code=it.gems[g]; if(code>0){int type=(code-1)/3,tier=(code-1)%3;float value=GEM_VALUES[type][tier]; if(type==0)s.damagePercent+=value;else if(type==1)s.crit+=value;else if(type==2)s.maxHealth+=value;else s.armor+=value;} }
        s.armor *= 1f + mod[DesktopCharacterSystems.MOD_ARMOR] / 100f;
        s.maxHealth *= 1f + mod[DesktopCharacterSystems.MOD_HEALTH] / 100f;
        return s;
    }

    public int selectedGemTier(){return selectedGemTier;}
    public String selectedGemTierName(){return GEM_TIERS[selectedGemTier];}
    public void cycleGemTier(){selectedGemTier=(selectedGemTier+1)%GEM_TIERS.length;}
    public int upgradeCost(int equipmentSlot){return equipmentSlot<0||equipmentSlot>=SLOT_COUNT?-1:upgradeCost(equipment[equipmentSlot]);}
    public int upgradeCost(Item it){return it==null||it.plus>=5?-1:60*(it.plus+1)*(1+it.rarity);}
    public int upgradeItem(Item it,int availableGold){int cost=upgradeCost(it);if(cost<0||availableGold<cost)return -1;it.plus++;it.value*=1.10f;return cost;}
    public int upgradeEquipment(int equipmentSlot,int availableGold){if(equipmentSlot<0||equipmentSlot>=SLOT_COUNT)return -1;return upgradeItem(equipment[equipmentSlot],availableGold);}
    public int reforgeCost(int equipmentSlot){return equipmentSlot<0||equipmentSlot>=SLOT_COUNT?-1:reforgeCost(equipment[equipmentSlot]);}
    public int reforgeCost(Item it){return it==null||it.affixCount<=0?-1:120*(1+it.rarity);}
    static float reforgeGrowthMultiplier(int floor,int bestFloor){return 1f+.12f*Math.max(0,Math.max(Math.max(floor,1),Math.max(bestFloor,1))-1);}
    public int reforgeItem(Item it,int availableGold,int floor,int bestFloor){
        int cost=reforgeCost(it);if(cost<0||availableGold<cost)return -1;boolean[] used=new boolean[5];float growth=reforgeGrowthMultiplier(floor,bestFloor);
        for(int a=0;a<it.affixCount;a++){int type;do{type=random.nextInt(5);}while(used[type]);used[type]=true;it.affixType[a]=type;
            switch(type){case 0:it.affixValue[a]=(4+random.nextFloat()*6)*(1f+.04f*Math.max(0,floor-1));break;case 1:it.affixValue[a]=3+random.nextFloat()*4;break;case 2:it.affixValue[a]=(10+random.nextFloat()*15)*growth;break;case 3:it.affixValue[a]=(3+random.nextFloat()*5)*growth;break;default:it.affixValue[a]=1+random.nextFloat()*2;}}
        return cost;
    }
    public int reforgeEquipment(int equipmentSlot,int availableGold,int floor,int bestFloor){if(equipmentSlot<0||equipmentSlot>=SLOT_COUNT)return -1;return reforgeItem(equipment[equipmentSlot],availableGold,floor,bestFloor);}
    public int socketGem(Item it,int gemType,int availableGold){
        if(it==null||gemType<0||gemType>=4)return -1;int slot=-1;for(int i=0;i<Math.min(2,it.sockets);i++)if(it.gems[i]==0){slot=i;break;}
        int cost=GEM_COSTS[selectedGemTier];if(slot<0||availableGold<cost)return -1;it.gems[slot]=gemType*3+selectedGemTier+1;return cost;
    }
    public int socketGem(int equipmentSlot,int gemType,int availableGold){if(equipmentSlot<0||equipmentSlot>=SLOT_COUNT)return -1;return socketGem(equipment[equipmentSlot],gemType,availableGold);}
    public boolean removeGem(Item it){if(it==null)return false;for(int i=Math.min(2,it.sockets)-1;i>=0;i--)if(it.gems[i]!=0){it.gems[i]=0;return true;}return false;}
    public boolean removeGem(int equipmentSlot){if(equipmentSlot<0||equipmentSlot>=SLOT_COUNT)return false;return removeGem(equipment[equipmentSlot]);}
    public String gemSummary(Item it){if(it==null)return "";StringBuilder b=new StringBuilder();for(int i=0;i<Math.min(2,it.sockets);i++){if(i>0)b.append(" / ");int code=it.gems[i];b.append(code==0?"Пусто":GEM_TIERS[(code-1)%3]+" "+GEM_NAMES[(code-1)/3]);}return b.toString();}

    public void save(DesktopSaveStore store) {
        for(int i=0;i<SLOT_COUNT;i++)store.putString("desktop-loot-eq-"+i,encode(equipment[i]));
        for(int i=0;i<BAG_SIZE;i++)store.putString("desktop-loot-bag-"+i,encode(bag[i]));
    }
    public void load(DesktopSaveStore store) {
        for(int i=0;i<SLOT_COUNT;i++)equipment[i]=decode(store.getString("desktop-loot-eq-"+i,""));
        for(int i=0;i<BAG_SIZE;i++)bag[i]=decode(store.getString("desktop-loot-bag-"+i,""));
    }
    private String encode(Item it) {
        if(it==null)return ""; StringBuilder b=new StringBuilder();
        b.append(it.slot).append('|').append(it.rarity).append('|').append(it.value).append('|').append(it.affixCount);
        for(int i=0;i<3;i++)b.append('|').append(it.affixType[i]).append('|').append(it.affixValue[i]);
        b.append('|').append(it.plus).append('|').append(it.sockets).append('|').append(it.gems[0]).append('|').append(it.gems[1]).append('|')
         .append(it.name.replace("|","/")).append('|').append(it.uniqueEffect).append('|').append(it.setId);
        return b.toString();
    }
    private Item decode(String raw) {
        if(raw==null||raw.isEmpty())return null;
        try {String[] p=raw.split("\\|");Item it=new Item();it.slot=Integer.parseInt(p[0]);it.rarity=Integer.parseInt(p[1]);it.value=Float.parseFloat(p[2]);it.affixCount=Integer.parseInt(p[3]);
            for(int i=0;i<3;i++){it.affixType[i]=Integer.parseInt(p[4+i*2]);it.affixValue[i]=Float.parseFloat(p[5+i*2]);}
            it.plus=Integer.parseInt(p[10]);it.sockets=Integer.parseInt(p[11]);it.gems[0]=Integer.parseInt(p[12]);it.gems[1]=Integer.parseInt(p[13]);it.name=p[14];it.uniqueEffect=Integer.parseInt(p[15]);it.setId=Integer.parseInt(p[16]);return it;
        }catch(Exception e){return null;}
    }
}
