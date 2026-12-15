package com.ashencrusade.desktop;

import com.ashencrusade.core.GameEntities;
import com.ashencrusade.core.GameMath;
import java.util.ArrayList;
import java.util.List;

/** Companion hiring, training, follow movement, attacks and healing. */
public final class DesktopCompanionSystem {
    public static final String[] NAMES = {"Бастион", "Следопыт", "Целитель"};
    public static final String[] ROLES = {"Рыцарь-защитник", "Лучник", "Лекарь"};
    private static final float[] DAMAGE_FACTOR = {.55f,.45f,.30f};
    private int type=-1, rank;
    private float x,y,attackCooldown=.5f,healCooldown=3f,faceX=1f,faceY;
    public static final class Hit { public final GameEntities.Enemy enemy; public final float damage; Hit(GameEntities.Enemy e,float d){enemy=e;damage=d;} }
    public interface Collision { boolean blocked(float x,float y,float radius); }

    public int type(){return type;}
    public int rank(){return rank;}
    public boolean hired(){return type>=0;}
    public int hireCost(int level){return 150+50*level;}
    public int trainCost(){return 200*(rank+1);}
    public boolean hire(int newType,int level,int gold){
        if(newType<0||newType>=NAMES.length||newType==type||gold<hireCost(level))return false;
        type=newType;rank=0;attackCooldown=.5f;healCooldown=3f;return true;
    }
    public boolean train(int gold){if(type<0||rank>=5||gold<trainCost())return false;rank++;return true;}
    public void place(float px,float py){x=px-30f;y=py;}
    public void dismiss(){type=-1;rank=0;}
    public void reset(){dismiss();x=0;y=0;}
    public void save(DesktopSaveStore store){store.putInt("desktop-companion-type",type);store.putInt("desktop-companion-rank",rank);}
    public void load(DesktopSaveStore store){type=Math.max(-1,Math.min(2,store.getInt("desktop-companion-type",-1)));rank=type<0?0:Math.max(0,Math.min(5,store.getInt("desktop-companion-rank",0)));}

    public List<Hit> update(float dt,float px,float py,List<GameEntities.Enemy> enemies,float baseDamage,
                             float damageMultiplier,float maxHp,float hp,List<GameEntities.PlayerProjectile> shots,
                             Collision collision) {
        List<Hit> hits=new ArrayList<>();
        if(type<0)return hits;
        attackCooldown=Math.max(0,attackCooldown-dt);
        float dx=px-x,dy=py-y,playerDistance=(float)Math.sqrt(dx*dx+dy*dy);
        if(playerDistance>700f){x=px-30f;y=py;playerDistance=30f;}
        float range=type==0?280f:(type==1?480f:420f);
        GameEntities.Enemy target=null;float best=range*range;
        for(GameEntities.Enemy enemy:enemies)if(!enemy.dead){
            float d2=GameMath.distanceSquared(x,y,enemy.x,enemy.y);
            if(d2<best&&GameMath.distanceSquared(px,py,enemy.x,enemy.y)<560f*560f){best=d2;target=enemy;}
        }
        float goalX=px-faceX*60f-faceY*40f,goalY=py-faceY*60f+faceX*40f;
        boolean chase=target!=null&&type==0;
        if(chase){goalX=target.x;goalY=target.y;}
        float[] dir=new float[2];float distance=GameMath.normalizeDirection(goalX-x,goalY-y,dir);
        float stop=chase?target.r+28f:26f;
        if(distance>stop){
            float step=230f*dt;float nx=x+dir[0]*step,ny=y+dir[1]*step;
            if(!collision.blocked(nx,y,12f))x=nx;
            if(!collision.blocked(x,ny,12f))y=ny;
            faceX=dir[0];faceY=dir[1];
        }
        if(target!=null){
            float tx=target.x-x,ty=target.y-y;float[] aim=new float[2];float targetDistance=GameMath.normalizeDirection(tx,ty,aim);
            faceX=aim[0];faceY=aim[1];
            if(attackCooldown<=0f){
                float factor=DAMAGE_FACTOR[type]*(1f+.2f*rank)*damageMultiplier;
                if(type==0){
                    if(targetDistance<target.r+48f){hits.add(new Hit(target,baseDamage*factor));attackCooldown=.9f;}
                }else{
                    GameEntities.PlayerProjectile shot=new GameEntities.PlayerProjectile();
                    shot.x=x;shot.y=y-6f;shot.vx=faceX*640f;shot.vy=faceY*640f;
                    shot.mult=factor;shot.kind=type==1?1:0;shot.comp=true;shot.life=1.1f;
                    shots.add(shot);attackCooldown=type==1?1f:1.4f;
                }
            }
        }
        return hits;
    }
    public float heal(float dt,float hp,float maxHp){
        if(type!=2)return 0f;
        healCooldown=Math.max(0f,healCooldown-dt);
        if(healCooldown>0f||hp>=maxHp)return 0f;
        healCooldown=3.5f;return maxHp*(.03f+.005f*rank);
    }
    public float x(){return x;} public float y(){return y;}
    public float facingX(){return faceX;} public float facingY(){return faceY;}
}
