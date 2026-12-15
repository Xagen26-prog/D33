package com.ashencrusade.desktop;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** Lightweight screen-space-independent combat particles shared by all desktop scenes. */
final class DesktopParticleSystem {
    private static final int MAX_PARTICLES = 420;
    private final List<Particle> particles = new ArrayList<>();

    private static final class Particle {
        float x, y, vx, vy, life, maxLife, size;
        int color;
        Particle(float x, float y, float vx, float vy, float life, float size, int color) {
            this.x=x; this.y=y; this.vx=vx; this.vy=vy;
            this.life=this.maxLife=life; this.size=size; this.color=color;
        }
    }

    void burst(float x, float y, int color, int count, float speed, float size, Random random) {
        int amount = Math.min(Math.max(0, count), MAX_PARTICLES - particles.size());
        for (int i=0;i<amount;i++) {
            float angle=random.nextFloat()*(float)(Math.PI*2);
            float velocity=speed*(0.25f+random.nextFloat()*0.75f);
            float life=0.28f+random.nextFloat()*0.42f;
            float radius=size*(0.65f+random.nextFloat()*0.7f);
            particles.add(new Particle(x,y,(float)Math.cos(angle)*velocity,
                    (float)Math.sin(angle)*velocity,life,radius,color));
        }
    }

    void update(float dt) {
        Iterator<Particle> iterator=particles.iterator();
        while(iterator.hasNext()) {
            Particle p=iterator.next();
            p.life-=dt;
            p.x+=p.vx*dt; p.y+=p.vy*dt;
            float drag=(float)Math.pow(0.94,dt*60f);
            p.vx*=drag; p.vy*=drag;
            p.vy-=8f*dt;
            if(p.life<=0f) iterator.remove();
        }
    }

    void draw(Graphics2D g,float cameraX,float cameraY) {
        for(Particle p:particles) {
            float alpha=Math.max(0f,Math.min(1f,p.life/p.maxLife));
            int a=Math.round(230f*alpha);
            g.setColor(new Color((p.color>>>16)&255,(p.color>>>8)&255,p.color&255,a));
            float radius=p.size*(0.55f+0.45f*alpha);
            g.fill(new Ellipse2D.Float(p.x-cameraX-radius,p.y-cameraY-radius,radius*2f,radius*2f));
        }
    }

    int size() { return particles.size(); }
}
