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
    private final Random random = new Random();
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
        public float damage, armor, crit, movePercent, lifeSteal, maxHealth;
    }

    public void reset() { drops.clear(); for(int i=0;i<SLOT_COUNT;i++) equipment[i]=null; for(int i=0;i<BAG_SIZE;i++) bag[i]=null; lastMessage=""; }

    public void enemyDefeated(float x, float y, boolean boss, boolean elite, int floor, int heroClass) {
        int coins = boss ? 8 : (elite ? 6 : 1 + random.nextInt(3));
        for (int i=0;i<coins;i++) addDrop(0,x,y, boss ? 18+random.nextInt(18) : (elite ? 8+random.nextInt(9) : 3+random.nextInt(5)),null);
        if (elite && random.nextFloat()<.35f) addDrop(2,x,y,0,makeItem(1,1,floor,heroClass));
        if (boss) {
            addDrop(1,x,y,0,null);
            addDrop(1,x,y,0,null);
            addDrop(2,x,y,0,makeItem(3,1,floor,heroClass));
            addDrop(2,x,y,0,makeItem(2,1,floor,heroClass));
        } else {
            addDrop(1,x,y,0,null);
            float chance = .08f + Math.min(.12f, floor*.003f) + (elite?.15f:0f);
            if(random.nextFloat()<chance) addDrop(2,x,y,0,makeItem(0,0,floor,heroClass));
        }
    }

    private void addDrop(int kind,float x,float y,float amount,Item item) {
        Drop d=new Drop(); d.kind=kind; d.x=x+(random.nextFloat()-.5f)*40f; d.y=y+(random.nextFloat()-.5f)*40f;
        d.amount=amount; d.item=item; drops.add(d);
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
            float magnet=d.kind==2?40f:110f;
            if(dist<magnet && dist>0.001f) { float step=Math.min(1f,420f*dt/dist); d.x+=dx*step; d.y+=dy*step; }
            if(dist<30f) {
                if(d.kind==0) goldEarned+=(int)(d.amount*goldMultiplier);
                else if(d.kind==1) goldEarned-=1; // healing orb is reported separately by consumeHealing
                else pickup(d.item);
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
    private int pendingGold;
    public int takePendingGold(){int v=pendingGold;pendingGold=0;return v;}
    public int consumeHealing(float maxHp){return 0;} // healing drops are handled by consumeHealingDrops
    public int consumeHealingDrops(float maxHp) {
        int count=0; for(int i=drops.size()-1;i>=0;i--) if(drops.get(i).kind==1){drops.remove(i);count++;}
        return count;
    }
    public int sellValue(Item it){return (int)(it.value*4f*(1+it.rarity)+it.affixCount*6);}
    public String takeMessage(){String m=lastMessage;lastMessage="";return m;}
    public List<Drop> drops(){return drops;}
    public Item equipped(int slot){return equipment[slot];}
    public Item bagItem(int slot){return bag[slot];}
    public boolean equipBagItem(int bagSlot){if(bagSlot<0||bagSlot>=BAG_SIZE||bag[bagSlot]==null)return false; Item it=bag[bagSlot]; Item old=equipment[it.slot]; equipment[it.slot]=it; bag[bagSlot]=old; lastMessage="Экипировка обновлена: "+it.name; return true;}

    public Stats stats(int heroClass,int level,float baseHp) {
        Stats s=new Stats(); s.damage=0;s.armor=0;s.crit=0;s.movePercent=0;s.lifeSteal=0;s.maxHealth=baseHp+(level-1)*14f;
        int[] sets=new int[4];
        for(Item it:equipment) if(it!=null) {
            if(it.setId>=0&&it.setId<4)sets[it.setId]++;
            switch(it.slot){case 0:s.damage+=it.value;break;case 4:s.crit+=it.value;break;case 5:s.maxHealth+=it.value;break;default:s.armor+=it.value;}
            for(int a=0;a<it.affixCount;a++)switch(it.affixType[a]){case 0:s.damage+=it.affixValue[a];break;case 1:s.movePercent+=it.affixValue[a];break;case 2:s.maxHealth+=it.affixValue[a];break;case 3:s.armor+=it.affixValue[a];break;default:s.lifeSteal+=it.affixValue[a];}
            if(it.uniqueEffect==0)s.damage*=1.12f; else if(it.uniqueEffect==1)s.maxHealth*=1.18f; else if(it.uniqueEffect==2)s.movePercent+=8f; else if(it.uniqueEffect==3)s.lifeSteal+=2.5f;
        }
        if(sets[0]>=2)s.damage+=8f;if(sets[1]>=2)s.maxHealth*=1.12f;if(sets[2]>=2)s.movePercent+=6f;if(sets[3]>=2)s.lifeSteal+=1.5f;
        if(sets[1]>=4)s.armor+=10f;if(sets[3]>=4)s.lifeSteal+=3f;
        return s;
    }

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
