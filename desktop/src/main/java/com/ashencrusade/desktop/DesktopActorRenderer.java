package com.ashencrusade.desktop;

import com.ashencrusade.core.EnemyBrain;
import com.ashencrusade.core.GameEntities;
import com.ashencrusade.core.CharacterForge;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

/**
 * Animated Java2D actor renderer matching the hand-drawn Android Renderer style.
 * All actors are vector-rendered at runtime; no Android or AWT assets are shared.
 */
final class DesktopActorRenderer {
    private static final Color OUTLINE = new Color(28, 22, 27);
    private static final BufferedImage HERO_ATLAS = loadHeroAtlas();
    private static final BufferedImage ENEMY_ATLAS = loadEnemyAtlas();
    private DesktopActorRenderer() { }

    private static BufferedImage loadEnemyAtlas() {
        try (java.io.InputStream in = DesktopActorRenderer.class.getResourceAsStream("/sprites/enemy_atlas.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static BufferedImage loadHeroAtlas() {
        try (java.io.InputStream in = DesktopActorRenderer.class.getResourceAsStream("/sprites/hero_knight.png")) {
            return in == null ? null : ImageIO.read(in);
        } catch (Exception ignored) {
            return null;
        }
    }

    static void drawHero(Graphics2D g, float x, float y, int heroClass,
                         float fx, float fy, float time, boolean walking,
                         float attack, boolean dashing, boolean hurt, boolean invulnerable) {
        drawHero(g, x, y, heroClass, fx, fy, time, walking, attack, dashing, hurt, invulnerable,
                0x415348454E0000L);
    }

    static void drawHero(Graphics2D g, float x, float y, int heroClass,
                         float fx, float fy, float time, boolean walking,
                         float attack, boolean dashing, boolean hurt, boolean invulnerable,
                         long appearanceSeed) {
        drawHero(g, x, y, heroClass, fx, fy, time, walking, attack, dashing, hurt, invulnerable,
                appearanceSeed, null, null);
    }

    static void drawHero(Graphics2D g, float x, float y, int heroClass,
                         float fx, float fy, float time, boolean walking,
                         float attack, boolean dashing, boolean hurt, boolean invulnerable,
                         long appearanceSeed, int[] equipmentVisualKeys, int[] equipmentRarities) {
        float bob = (float)Math.sin(time * 14f) * (walking ? 2f : .6f);
        float step = walking ? (float)Math.sin(time * 14f) : 0f;
        float angle = (float)Math.atan2(fy, fx);
        CharacterForge.Appearance forge = CharacterForge.generate(
                CharacterForge.equipmentSeed(appearanceSeed ^ (heroClass * 0x9E3779B97F4A7C15L),
                        equipmentVisualKeys, equipmentRarities), heroClass, CharacterForge.RARE);
        Color cloak = heroClass == 0 ? new Color(138,28,28) : heroClass == 1
                ? new Color(42,58,138) : new Color(47,90,42);
        Color body = new Color(forge.primaryColor);
        Color dark = new Color(forge.secondaryColor);
        shadow(g,x,y+14,24);
        // Separate animated boots make the walk cycle readable at small scale.
        float stride = walking ? step * 2.2f : 0f;
        float leftX = x - 10 + stride, rightX = x + 3 - stride;
        float leftY = y + 2 + step * 3, rightY = y + 2 - step * 3;
        Color boot = heroClass==0?new Color(58,63,76):heroClass==1?new Color(42,32,48):new Color(74,53,36);
        g.setColor(boot);
        round(g,leftX,leftY,7,14,3); round(g,rightX,rightY,7,14,3);
        g.setColor(new Color(18,15,20,150));
        g.drawLine(Math.round(leftX+1),Math.round(leftY+13),Math.round(leftX+6),Math.round(leftY+13));
        g.drawLine(Math.round(rightX+1),Math.round(rightY+13),Math.round(rightX+6),Math.round(rightY+13));
        g.setColor(new Color(255,255,255,85));
        g.fill(new Rectangle2D.Float(leftX+1,leftY+2,2,7));
        g.fill(new Rectangle2D.Float(rightX+1,rightY+2,2,7));
        g.setColor(new Color(216,176,112,150));
        g.fill(new Ellipse2D.Float(leftX+2+fx*1.5f,leftY+10+fy*1.5f,3,2));
        g.fill(new Ellipse2D.Float(rightX+2+fx*1.5f,rightY+10+fy*1.5f,3,2));
        float qx=-fy,qy=fx,flutter=(float)Math.sin(time*9f)*(walking?4f:1.5f);
        Path2D.Float cape=new Path2D.Float();
        if(heroClass==1){cape.moveTo(x-14,y-6+bob);cape.lineTo(x+14,y-6+bob);cape.lineTo(x+22+flutter*.5f,y+16);cape.lineTo(x-22-flutter*.5f,y+16);}
        else {cape.moveTo(x+qx*13,y-8+qy*13+bob);cape.lineTo(x-qx*13,y-8-qy*13+bob);cape.lineTo(x-fx*34+qx*flutter,y+8-fy*34+qy*flutter);}
        cape.closePath();g.setColor(cloak);g.fill(cape);
        g.setColor(new Color(0,0,0,65));g.setStroke(new BasicStroke(1.5f));g.draw(cape);
        // Opposing arm swing and elbow joints make the walk cycle feel articulated.
        float armSwing=walking?step*4.2f:0f;
        float armY=y-10f+bob;
        float lEx=x-15f-fx*1.5f-armSwing*.55f, rEx=x+15f+fx*1.5f+armSwing*.55f;
        float lEy=y-2f+bob+step*1.2f, rEy=y-2f+bob-step*1.2f;
        float lHx=x-17f-fx*3f-armSwing, rHx=x+17f+fx*3f+armSwing;
        float lHy=y+1f+bob-fy*3f+step*1.5f, rHy=y+1f+bob+fy*3f-step*1.5f;
        g.setColor(new Color(36,30,32));g.setStroke(new BasicStroke(8f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawLine(Math.round(x-11),Math.round(armY),Math.round(lEx),Math.round(lEy));
        g.drawLine(Math.round(lEx),Math.round(lEy),Math.round(lHx),Math.round(lHy));
        g.drawLine(Math.round(x+11),Math.round(armY),Math.round(rEx),Math.round(rEy));
        g.drawLine(Math.round(rEx),Math.round(rEy),Math.round(rHx),Math.round(rHy));
        g.setColor(body);g.setStroke(new BasicStroke(5f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.drawLine(Math.round(x-11),Math.round(armY),Math.round(lEx),Math.round(lEy));
        g.drawLine(Math.round(lEx),Math.round(lEy),Math.round(lHx),Math.round(lHy));
        g.drawLine(Math.round(x+11),Math.round(armY),Math.round(rEx),Math.round(rEy));
        g.drawLine(Math.round(rEx),Math.round(rEy),Math.round(rHx),Math.round(rHy));
        g.fill(new Ellipse2D.Float(lEx-2.7f,lEy-2.7f,5.4f,5.4f));
        g.fill(new Ellipse2D.Float(rEx-2.7f,rEy-2.7f,5.4f,5.4f));
        g.setColor(new Color(224,180,140));
        g.fill(new Ellipse2D.Float(lHx-3.2f,lHy-3.2f,6.4f,6.4f));
        g.fill(new Ellipse2D.Float(rHx-3.2f,rHy-3.2f,6.4f,6.4f));
        g.setColor(body);g.fill(new Ellipse2D.Float(x-16,y-22+bob,32,32));
        g.setColor(dark);g.fill(new ArcShape(x-16,y-6+bob,32,16,0,180).shape());
        g.setColor(dark);g.setStroke(new BasicStroke(2.5f));g.draw(new Ellipse2D.Float(x-16,y-22+bob,32,32));
        g.setColor(new Color(42,28,20));g.setStroke(new BasicStroke(3));g.drawLine(Math.round(x-12),Math.round(y+2+bob),Math.round(x+12),Math.round(y+2+bob));
        g.setColor(new Color(216,176,80));g.fill(new Rectangle2D.Float(x-2.5f,y-.5f+bob,5,5));
        g.setColor(new Color(255,255,255,65));g.fill(new Ellipse2D.Float(x-11,y-18+bob,10,10));
        if(heroClass==0){g.setColor(new Color(168,180,204));g.fill(new Ellipse2D.Float(x-21,y-17+bob,12,12));g.fill(new Ellipse2D.Float(x+9,y-17+bob,12,12));}
        else if(heroClass==2){g.setColor(new Color(74,53,36));g.setStroke(new BasicStroke(3));g.drawLine(Math.round(x-12),Math.round(y-16+bob),Math.round(x+10),Math.round(y+2+bob));}
        float hx=x+fx*3,hy=y-24+bob+fy*2;
        float headRadius=9f*forge.headScale;
        int skin=forge.skinTone>1.04f?0xFFECC49B:(forge.skinTone<.94f?0xFFB87955:0xFFE0B48C);
        g.setColor(new Color(skin));g.fill(new Ellipse2D.Float(hx-headRadius,hy-headRadius,headRadius*2,headRadius*2));
        // Face and hair are generated from the same deterministic recipe as Android.
        float eyeY=hy-1f+fy*1.2f;
        g.setColor(new Color(forge.eyeColor));g.fill(new Ellipse2D.Float(hx-4.2f+fx,eyeY-1.1f,2.3f,2.3f));
        g.fill(new Ellipse2D.Float(hx+1.9f+fx,eyeY-1.1f,2.3f,2.3f));
        g.setColor(new Color(36,26,24));
        g.drawLine(Math.round(hx-5f),Math.round(eyeY-2f),Math.round(hx-2f),Math.round(eyeY-2.4f));
        g.drawLine(Math.round(hx+2f),Math.round(eyeY-2.4f),Math.round(hx+5f),Math.round(eyeY-2f));
        g.drawLine(Math.round(hx-2f),Math.round(hy+5f),Math.round(hx+2f),Math.round(hy+5f));
        Color hairColor=new Color(forge.hairColor);
        if(forge.hairStyle==CharacterForge.HAIR_LONG){
            g.setColor(hairColor);g.fill(new Ellipse2D.Float(hx-10,hy-12,20,12));
            g.fill(new Rectangle2D.Float(hx-10,hy-5,4,15));g.fill(new Rectangle2D.Float(hx+6,hy-5,4,15));
        }else if(forge.hairStyle==CharacterForge.HAIR_MOHAWK){
            g.setColor(hairColor);Path2D.Float crest=new Path2D.Float();crest.moveTo(hx-3,hy-7);crest.lineTo(hx,hy-16);crest.lineTo(hx+3,hy-7);crest.closePath();g.fill(crest);
        }else if(forge.hairStyle==CharacterForge.HAIR_SHORT){
            g.setColor(hairColor);g.fill(new ArcShape(hx-9,hy-12,18,12,180,180).shape());
        }
        if(heroClass==0){g.setColor(new Color(107,119,143));g.fill(new ArcShape(hx-10,hy-10,20,20,180,180).shape());g.setColor(new Color(168,180,204));g.fill(new Rectangle2D.Float(hx-10,hy-2,20,3));g.setColor(new Color(192,48,48));Path2D.Float plume=new Path2D.Float();plume.moveTo(hx-2,hy-10);plume.quadTo(hx-4-flutter*.3f,hy-20,hx-11-flutter,hy-14);plume.lineTo(hx-1,hy-8);plume.closePath();g.fill(plume);}
        else if(heroClass==1){g.setColor(new Color(34,48,110));Path2D.Float hat=new Path2D.Float();hat.moveTo(hx-13,hy-3);hat.lineTo(hx+13,hy-3);hat.lineTo(hx+3+flutter*.4f,hy-30);hat.closePath();g.fill(hat);g.setColor(new Color(255,210,74));g.fill(new Ellipse2D.Float(hx,hy-15,4,4));}
        else {g.setColor(new Color(47,90,42));g.fill(new ArcShape(hx-12,hy-12,24,22,180,180).shape());g.setColor(new Color(232,216,160));g.fill(new Rectangle2D.Float(hx+4,hy-19,3,10));}
        if (equipmentVisualKeys == null || equipmentVisualKeys.length == 0 || equipmentVisualKeys[0] == 0) {
            drawWeapon(g,x,y-6+bob,heroClass,angle,attack,time);
        }
        drawForgeDetails(g,x,y,fx,fy,bob,time,forge,equipmentVisualKeys,equipmentRarities);
        if(hurt){g.setColor(new Color(255,0,0,80));g.fill(new Ellipse2D.Float(x-18,y-22+bob,36,36));}
        if(dashing){g.setColor(new Color(176,196,255,90));g.fill(new Ellipse2D.Float(x-23,y-20,32,32));}
        if(invulnerable){g.setColor(new Color(112,184,255,170));g.setStroke(new BasicStroke(2));g.draw(new Ellipse2D.Float(x-25,y-29,50,50));}
    }


    /** Applies the shared CharacterForge recipe as layered cosmetic details. */
    private static void drawForgeDetails(Graphics2D g, float x, float y, float fx, float fy,
                                         float bob, float time, CharacterForge.Appearance a,
                                         int[] equipmentKeys, int[] equipmentRarities) {
        float shoulder = 15f * a.shoulderWidth;
        Color primary = new Color(a.primaryColor);
        Color secondary = new Color(a.secondaryColor);
        Color metal = new Color(a.metalColor);
        Color accent = new Color(a.accentColor);
        float hx = x + fx * 3f, hy = y - 24f + bob + fy * 2f;

        // Armor trim and shoulder plates are drawn over the base class silhouette.
        g.setColor(primary);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawArc(Math.round(x - 13), Math.round(y - 17 + bob), 26, 25, 205, 130);
        g.setColor(secondary);
        g.drawLine(Math.round(x - 9), Math.round(y - 12 + bob),
                Math.round(x + 9), Math.round(y - 12 + bob));
        for (int side : new int[]{-1, 1}) {
            float sx = x + side * shoulder;
            float sy = y - 12f + bob;
            g.setColor(primary);
            g.fill(new Ellipse2D.Float(sx - 6f, sy - 5f, 12f, 10f));
            g.setColor(metal);
            g.setStroke(new BasicStroke(1.5f));
            g.draw(new Ellipse2D.Float(sx - 6f, sy - 5f, 12f, 10f));
            g.setColor(accent);
            g.fill(new Ellipse2D.Float(sx - 1.5f, sy - 1.5f, 3f, 3f));
        }

        // Chest emblem, generated color accents and a small material highlight.
        g.setColor(metal);
        g.fill(new Ellipse2D.Float(x - 3.2f, y - 13.5f + bob, 6.4f, 6.4f));
        g.setColor(accent);
        g.fill(new Ellipse2D.Float(x - 1.6f, y - 11.9f + bob, 3.2f, 3.2f));
        g.setColor(new Color(255, 255, 255, 85));
        g.drawLine(Math.round(x - 7), Math.round(y - 18 + bob),
                Math.round(x - 3), Math.round(y - 15 + bob));

        // Procedural headgear/hair silhouette; helmets override the class hat.
        if (a.hairStyle == CharacterForge.HAIR_HELMET) {
            g.setColor(metal);
            g.fill(new ArcShape(hx - 11, hy - 11, 22, 21, 180, 180).shape());
            g.setColor(primary);
            g.fill(new Rectangle2D.Float(hx - 10, hy - 2 + bob, 20, 4));
            g.setColor(accent);
            g.fill(new Rectangle2D.Float(hx - 1.5f, hy - 11 + bob, 3, 10));
        } else if (a.hairStyle == CharacterForge.HAIR_HOOD) {
            g.setColor(primary);
            g.fill(new ArcShape(hx - 12, hy - 13, 24, 24, 180, 180).shape());
            g.setColor(secondary);
            g.drawArc(Math.round(hx - 10), Math.round(hy - 11), 20, 20, 180, 180);
        } else {
            g.setColor(new Color(a.hairColor));
            if (a.hairStyle == CharacterForge.HAIR_LONG) {
                g.fill(new Ellipse2D.Float(hx - 10, hy - 12, 20, 12));
                g.fill(new Rectangle2D.Float(hx - 10, hy - 5, 4, 15));
                g.fill(new Rectangle2D.Float(hx + 6, hy - 5, 4, 15));
            } else if (a.hairStyle == CharacterForge.HAIR_MOHAWK) {
                g.fill(new Rectangle2D.Float(hx - 2, hy - 17, 4, 9));
            } else {
                g.fill(new ArcShape(hx - 10, hy - 12, 20, 14, 180, 180).shape());
            }
        }

        if (a.capeStyle > 1) {
            g.setColor(new Color(a.primaryColor));
            g.setStroke(new BasicStroke(2f));
            g.drawLine(Math.round(x - fx * 13f), Math.round(y - 7 + bob),
                    Math.round(x - fx * 29f - fy * 4f), Math.round(y + 12 - fy * 25f));
        }
        if (a.ornamentLevel >= 4) {
            float pulse = 1f + (float)Math.sin(time * 4f) * .18f;
            g.setColor(new Color(a.accentColor));
            g.fill(new Ellipse2D.Float(x - 2f * pulse, y - 25f + bob - 2f * pulse,
                    4f * pulse, 4f * pulse));
        }
        drawEquippedDetails(g, x, y, fx, fy, bob, equipmentKeys, equipmentRarities);
    }

    /** Slot-specific gear silhouettes, mirrored by the Android renderer. */
    private static void drawEquippedDetails(Graphics2D g, float x, float y, float fx, float fy,
                                            float bob, int[] keys, int[] rarities) {
        if (keys == null) return;
        for (int slot = 0; slot < Math.min(6, keys.length); slot++) {
            int key = keys[slot];
            if (key == 0) continue;
            Color color = new Color(key & 0x00FFFFFF);
            int rarity = rarities != null && slot < rarities.length ? rarities[slot] : 0;
            Color trim = rarity >= CharacterForge.LEGENDARY ? new Color(255,214,107)
                    : rarity >= CharacterForge.EPIC ? new Color(184,140,255) : new Color(183,199,216);
            g.setColor(color);
            if (slot == 0) { // individual weapon silhouette: sword, axe, staff or bow
                float wx=x+fx*18f, wy=y-6f+bob+fy*18f;
                Graphics2D weapon=(Graphics2D)g.create();
                weapon.translate(wx,wy); weapon.rotate(Math.atan2(fy,fx));
                int style=Math.floorMod(key,4);
                weapon.setColor(new Color(36,29,27)); weapon.setStroke(new BasicStroke(6f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                if(style==0){
                    weapon.drawLine(-7,0,24,0);
                    weapon.setColor(new Color(215,220,229)); weapon.setStroke(new BasicStroke(3f)); weapon.drawLine(1,0,24,0);
                    weapon.setColor(color); weapon.setStroke(new BasicStroke(3f)); weapon.drawLine(0,-6,0,6);
                } else if(style==1){
                    weapon.drawLine(-7,0,16,0);
                    Path2D.Float head=new Path2D.Float(); head.moveTo(12,-2); head.lineTo(17,-11); head.lineTo(26,-8);
                    head.lineTo(22,0); head.lineTo(26,8); head.lineTo(17,11); head.lineTo(12,2); head.closePath();
                    weapon.setColor(color); weapon.fill(head); weapon.setColor(trim); weapon.setStroke(new BasicStroke(1.5f)); weapon.draw(head);
                } else if(style==2){
                    weapon.drawLine(-8,0,26,0); weapon.setColor(color); weapon.setStroke(new BasicStroke(3f)); weapon.drawLine(-8,0,26,0);
                    weapon.setColor(trim); weapon.fill(new Ellipse2D.Float(20,-5,10,10));
                    weapon.setColor(color); weapon.setStroke(new BasicStroke(1.5f)); weapon.draw(new Ellipse2D.Float(20,-5,10,10));
                } else {
                    weapon.setColor(color); weapon.setStroke(new BasicStroke(3f)); weapon.drawArc(4,-12,21,24,-90,180);
                    weapon.setColor(trim); weapon.setStroke(new BasicStroke(1.2f)); weapon.drawLine(4,-12,4,12);
                }
                weapon.dispose();
            } else if (slot == 1) { // full helmet with brow, cheek guards and a key-shaped crest
                float hx=x+fx*3f, hy=y-24f+bob+fy*2f;
                g.fill(new java.awt.geom.Arc2D.Float(hx-11f,hy-12f,22f,20f,0f,180f,java.awt.geom.Arc2D.PIE));
                g.fill(new java.awt.geom.RoundRectangle2D.Float(hx-10f,hy-3f,20f,12f,6f,6f));
                g.setColor(trim); g.setStroke(new BasicStroke(1.6f));
                g.draw(new java.awt.geom.RoundRectangle2D.Float(hx-10f,hy-3f,20f,12f,6f,6f));
                g.drawLine(Math.round(hx-8f),Math.round(hy+1f),Math.round(hx+8f),Math.round(hy+1f));
                g.drawLine(Math.round(hx-8f),Math.round(hy+3f),Math.round(hx-6f),Math.round(hy+8f));
                g.drawLine(Math.round(hx+8f),Math.round(hy+3f),Math.round(hx+6f),Math.round(hy+8f));
                int helmStyle=Math.floorMod(key,3);
                if(helmStyle==0){g.drawLine(Math.round(hx),Math.round(hy-11f),Math.round(hx),Math.round(hy-19f));g.drawLine(Math.round(hx-4f),Math.round(hy-16f),Math.round(hx+4f),Math.round(hy-16f));}
                else if(helmStyle==1){g.fill(new Ellipse2D.Float(hx-3f,hy-18f,6f,11f));}
                else{g.drawLine(Math.round(hx-7f),Math.round(hy-10f),Math.round(hx),Math.round(hy-16f));g.drawLine(Math.round(hx),Math.round(hy-16f),Math.round(hx+7f),Math.round(hy-10f));}
            } else if (slot == 2) { // shaped cuirass, shoulder plates and visible gauntlets
                Path2D.Float plate=new Path2D.Float();
                plate.moveTo(x-10f,y-17f+bob); plate.lineTo(x-5f,y-19f+bob);
                plate.lineTo(x+5f,y-19f+bob); plate.lineTo(x+10f,y-17f+bob);
                plate.lineTo(x+8f,y-3f+bob); plate.lineTo(x,y+1f+bob);
                plate.lineTo(x-8f,y-3f+bob); plate.closePath();
                g.fill(plate); g.setColor(trim); g.setStroke(new BasicStroke(1.5f)); g.draw(plate);
                g.drawLine(Math.round(x),Math.round(y-16f+bob),Math.round(x),Math.round(y-2f+bob));
                g.drawLine(Math.round(x-7f),Math.round(y-10f+bob),Math.round(x+7f),Math.round(y-10f+bob));
                for(int side:new int[]{-1,1}){
                    float gx=x+side*15f, gy=y-1f+bob;
                    g.fill(new java.awt.geom.RoundRectangle2D.Float(gx-3.5f,gy-4f,7f,8f,4f,4f));
                    g.setColor(trim); g.draw(new java.awt.geom.RoundRectangle2D.Float(gx-3.5f,gy-4f,7f,8f,4f,4f));
                    g.drawLine(Math.round(gx-2f),Math.round(gy+1f),Math.round(gx+2f),Math.round(gy+1f));
                    float sx=x+side*11f, sy=y-15f+bob;
                    g.draw(new Ellipse2D.Float(sx-4.5f,sy-4.5f,9f,9f));
                }
            } else if (slot == 3) { // shaped greaves and boots
                for(int side:new int[]{-1,1}){
                    float bx=x+side*7f;
                    Path2D.Float boot=new Path2D.Float();
                    boot.moveTo(bx-4f,y+2f); boot.lineTo(bx+4f,y+2f);
                    boot.lineTo(bx+4f,y+11f); boot.lineTo(bx+7f,y+13f);
                    boot.lineTo(bx-5f,y+13f); boot.lineTo(bx-4f,y+9f); boot.closePath();
                    g.fill(boot); g.setColor(trim); g.setStroke(new BasicStroke(1.3f)); g.draw(boot);
                    g.drawLine(Math.round(bx-3f),Math.round(y+5f),Math.round(bx+3f),Math.round(y+5f));
                }
            } else if (slot == 4) { // ring glint
                g.setColor(trim); g.setStroke(new BasicStroke(2f));
                g.draw(new Ellipse2D.Float(x+fx*15f-fy*3f-3f,y-1f+fy*15f-3f,6f,6f));
            } else { // amulet
                g.fill(new Ellipse2D.Float(x+fx*2f-3.2f,y-6f+bob-3.2f,6.4f,6.4f));
                g.setColor(trim); g.setStroke(new BasicStroke(1.5f));
                g.draw(new Ellipse2D.Float(x+fx*2f-3.2f,y-6f+bob-3.2f,6.4f,6.4f));
            }
        }
    }

    private static void drawWeapon(Graphics2D g,float x,float cy,int cl,float angle,float attack,float time){
        if(cl==0){float swing=attack>=0?attack:0;float a=angle+(attack>=0?(-1.1f+2.2f*swing):.55f);
            float bx=x+(float)Math.cos(a)*15,by=cy+(float)Math.sin(a)*15,ex=x+(float)Math.cos(a)*58,ey=cy+(float)Math.sin(a)*58;
            g.setColor(new Color(74,46,24));g.setStroke(new BasicStroke(6));g.drawLine((int)(x+Math.cos(a)*6),(int)(cy+Math.sin(a)*6),(int)bx,(int)by);
            g.setColor(new Color(216,176,80));g.setStroke(new BasicStroke(4));g.drawLine((int)(bx-Math.sin(a)*6),(int)(by+Math.cos(a)*6),(int)(bx+Math.sin(a)*6),(int)(by-Math.cos(a)*6));
            g.setColor(new Color(138,148,166));g.setStroke(new BasicStroke(6));g.drawLine((int)bx,(int)by,(int)ex,(int)ey);
            g.setColor(new Color(239,244,251));g.setStroke(new BasicStroke(2));g.drawLine((int)bx,(int)by,(int)ex,(int)ey);
            if(attack>=0){g.setColor(new Color(191,216,255,130));g.setStroke(new BasicStroke(8));g.drawArc((int)x-66,(int)cy-66,132,132,(int)Math.toDegrees(angle)-63,(int)(126*attack));}
        }else if(cl==1){float a=angle+.45f,bx=x+(float)Math.cos(a)*10,by=cy+(float)Math.sin(a)*10,tx=x+(float)Math.cos(a)*46,ty=cy+(float)Math.sin(a)*46;
            g.setColor(new Color(107,74,43));g.setStroke(new BasicStroke(4));g.drawLine((int)bx,(int)by,(int)tx,(int)ty);
            float r=attack>=0?9:6+(float)Math.sin(time*5);
            g.setColor(new Color(88,200,255,90));g.fill(new Ellipse2D.Float(tx-r-6,ty-r-6,(r+6)*2,(r+6)*2));
            g.setColor(new Color(88,200,255));g.fill(new Ellipse2D.Float(tx-r,ty-r,r*2,r*2));
            g.setColor(new Color(232,250,255));g.fill(new Ellipse2D.Float(tx-2,ty-2,4,4));
        }else{float bx=x+(float)Math.cos(angle)*24,by=cy+(float)Math.sin(angle)*24;
            g.setColor(new Color(122,82,48));g.setStroke(new BasicStroke(4));g.draw(new Ellipse2D.Float(bx-18,by-18,36,36));
            g.setColor(new Color(232,224,208));g.setStroke(new BasicStroke(1.5f));g.drawLine((int)(bx-13),(int)(by-5),(int)(bx+13),(int)(by+5));
        }
    }

    static void drawEnemy(Graphics2D g, GameEntities.Enemy e, float time, float sx, float sy){
        float x=e.x-sx,y=e.y-sy,r=e.r,bob=(float)Math.sin(time*8+x)*1.5f;
        float step=e.aggro?(float)Math.sin(time*10+x):0;
        shadow(g,x,y+r*.7f,r*1.4f);
        if(e.elite){Color elite=e.eliteAffix==0?new Color(143,184,255):e.eliteAffix==1?new Color(255,212,90):new Color(183,138,255);
            g.setColor(elite);g.setStroke(new BasicStroke(3));g.draw(new Ellipse2D.Float(x-r-5,y-r*.35f-r-5,(r+5)*2,(r+5)*2));
            Path2D.Float crest=new Path2D.Float();crest.moveTo(x,y-r*2.45f);crest.lineTo(x-8,y-r*1.75f);crest.lineTo(x+8,y-r*1.75f);crest.closePath();g.fill(crest);}
        if(e.type==EnemyBrain.BOSS){Color boss=e.bossPhase==3?new Color(255,101,79):e.bossPhase==2?new Color(255,179,77):new Color(183,138,255);
            g.setColor(boss);g.setStroke(new BasicStroke(3.5f));float pulse=(float)Math.sin(time*5)*2;g.draw(new Ellipse2D.Float(x-r-8-pulse,y-r*.2f-r-8-pulse,(r+8+pulse)*2,(r+8+pulse)*2));
            if(e.bossWarn>0){g.setColor(new Color(255,90,74));g.setStroke(new BasicStroke(2.5f));float wr=r+22+(0.75f-e.bossWarn)*28;g.draw(new Ellipse2D.Float(x-wr,y-wr,wr*2,wr*2));}}
        if (ENEMY_ATLAS != null) {
            int row = Math.max(0, Math.min(3, e.type));
            int frame = e.aggro ? (((int)(time * 7f + e.x * 0.03f)) & 3) : 0;
            int spriteBob = (int)(Math.sin(time * 8 + x) * 1.5f);
            int size = Math.max(24, Math.round(r * 3.1f));
            g.drawImage(ENEMY_ATLAS, Math.round(x - size / 2f), Math.round(y - r * 2.15f + spriteBob),
                    Math.round(x + size / 2f), Math.round(y + r * 0.85f + spriteBob),
                    frame * 32, row * 32, frame * 32 + 32, row * 32 + 32, null);
            if (e.type != EnemyBrain.BOSS && e.hp < e.maxHp) {
                float w = r * 2.2f;
                g.setColor(new Color(0,0,0,170));
                g.fill(new Rectangle2D.Float(x-w/2-1,y-r*2.3f-1,w+2,6));
                g.setColor(new Color(204,34,34));
                g.fill(new Rectangle2D.Float(x-w/2,y-r*2.3f,w*Math.max(0,Math.min(1,e.hp/e.maxHp)),4));
            }
            return;
        }
        Color body=e.type==EnemyBrain.ARCHER?new Color(60,90,60):e.type==EnemyBrain.BRUTE?new Color(122,59,46):e.type==EnemyBrain.BOSS?new Color(78,36,104):new Color(201,194,168);
        Color dark=e.type==EnemyBrain.ARCHER?new Color(36,56,42):e.type==EnemyBrain.BRUTE?new Color(78,34,24):e.type==EnemyBrain.BOSS?new Color(46,20,64):new Color(140,134,112);
        if(e.hitFlash>0){body=Color.WHITE;dark=new Color(220,220,220);}
        if(e.type==EnemyBrain.ARCHER){
            g.setColor(new Color(26,30,26));round(g,x-6,y+r*.2f+step*2,5,r*.7f,2);round(g,x+1,y+r*.2f-step*2,5,r*.7f,2);
            Path2D.Float hood=new Path2D.Float();hood.moveTo(x,y-r*2+bob);hood.lineTo(x+r*1.1f,y+r*.6f);hood.lineTo(x-r*1.1f,y+r*.6f);hood.closePath();g.setColor(body);g.fill(hood);
            g.setColor(dark);Path2D.Float shade=new Path2D.Float();shade.moveTo(x,y-r*2+bob);shade.lineTo(x+r*1.1f,y+r*.6f);shade.lineTo(x+r*.2f,y+r*.6f);shade.closePath();g.fill(shade);
            g.setColor(new Color(16,20,15));g.fill(new Ellipse2D.Float(x-r*.6f,y-r*1.25f+bob,r*1.2f,r*1.2f));
            g.setColor(new Color(255,224,74));g.fill(new Ellipse2D.Float(x-4,y-r*1.25f+bob,3,3));g.fill(new Ellipse2D.Float(x+1,y-r*1.25f+bob,3,3));
            g.setColor(new Color(107,74,43));g.setStroke(new BasicStroke(3));g.draw(new Ellipse2D.Float(x+e.fx*r-11,y+e.fy*r-11,22,22));
        }else{
            g.setColor(dark);round(g,x-r*.6f,y+r*.1f+step*2,r*.45f,r*.75f,2);round(g,x+r*.15f,y+r*.1f-step*2,r*.45f,r*.75f,2);
            g.setColor(body);g.fill(new Ellipse2D.Float(x-r,y-r*1.5f+bob,r*2,r*2));
            g.setColor(dark);g.fill(new ArcShape(x-r,y-r*.5f+bob,r*2,r,0,180).shape());
            g.setColor(new Color(119,0,0,100));g.setStroke(new BasicStroke(2));g.draw(new Ellipse2D.Float(x-r,y-r*1.5f+bob,r*2,r*2));
            if(e.type==EnemyBrain.MELEE){g.setColor(new Color(0,0,0,100));g.setStroke(new BasicStroke(1.5f));for(int k=0;k<3;k++){int ry=(int)(y-r*.15f+k*r*.28f+bob);g.drawLine((int)(x-r*.55f),ry,(int)(x+r*.55f),ry);}}
            float ex=x+e.fx*r*.35f,ey=y-r*.75f+bob+e.fy*r*.2f;
            g.setColor(e.type==EnemyBrain.BOSS?new Color(255,179,71):new Color(20,14,14));g.fill(new Ellipse2D.Float(ex-r*.49f,ey-r*.19f,r*.38f,r*.38f));g.fill(new Ellipse2D.Float(ex+r*.11f,ey-r*.19f,r*.38f,r*.38f));
            if(e.aggro){g.setColor(e.type==EnemyBrain.BOSS?new Color(255,240,176):new Color(255,74,42));g.fill(new Ellipse2D.Float(ex-r*.38f,ey-r*.08f,r*.16f,r*.16f));g.fill(new Ellipse2D.Float(ex+r*.22f,ey-r*.08f,r*.16f,r*.16f));}
            if(e.type==EnemyBrain.BRUTE){g.setColor(new Color(216,208,184));Path2D.Float horns=new Path2D.Float();horns.moveTo(x-r*.8f,y-r*1.1f+bob);horns.lineTo(x-r*.4f,y-r*2+bob);horns.lineTo(x-r*.2f,y-r*1.3f+bob);horns.closePath();horns.moveTo(x+r*.8f,y-r*1.1f+bob);horns.lineTo(x+r*.4f,y-r*2+bob);horns.lineTo(x+r*.2f,y-r*1.3f+bob);horns.closePath();g.fill(horns);
                g.setColor(new Color(74,70,80));g.fill(new Ellipse2D.Float(x-r*1.27f,y-r*1.22f+bob,r*.64f,r*.64f));g.fill(new Ellipse2D.Float(x+r*.63f,y-r*1.22f+bob,r*.64f,r*.64f));}
            if(e.type==EnemyBrain.BOSS){for(int k=-2;k<=2;k++){float bx=x+k*r*.32f,fl=(float)Math.sin(time*9+k)*r*.08f;g.setColor(new Color(255,138,42));Path2D.Float flame=new Path2D.Float();flame.moveTo(bx-r*.15f,y-r*1.35f+bob);flame.lineTo(bx,y-r*(k==0?2.35f:2.05f)+bob+fl);flame.lineTo(bx+r*.15f,y-r*1.35f+bob);flame.closePath();g.fill(flame);}}
            g.setColor(e.type==EnemyBrain.BOSS?new Color(255,138,42):new Color(138,138,138));g.setStroke(new BasicStroke(e.type==EnemyBrain.BOSS?7:4));g.drawLine((int)(x+e.fx*r*.7f),(int)(y-r*.4f+e.fy*r*.7f),(int)(x+e.fx*r*1.7f),(int)(y-r*.4f+e.fy*r*1.7f));
        }
        if(e.type!=EnemyBrain.BOSS&&e.hp<e.maxHp){float w=r*2.2f;g.setColor(new Color(0,0,0,170));g.fill(new Rectangle2D.Float(x-w/2-1,y-r*2.3f-1,w+2,6));g.setColor(new Color(204,34,34));g.fill(new Rectangle2D.Float(x-w/2,y-r*2.3f,w*Math.max(0,Math.min(1,e.hp/e.maxHp)),4));}
    }

    static void drawNpc(Graphics2D g,int id,float x,float y,float time){
        Color[] bodies={new Color(122,82,52),new Color(65,105,145),new Color(115,70,55),new Color(90,75,125)};
        Color[] trims={new Color(220,170,75),new Color(110,210,230),new Color(190,150,90),new Color(190,170,220)};
        shadow(g,x,y+14,22);float bob=(float)Math.sin(time*2.2f+id)*1.2f;
        g.setColor(new Color(42,36,48));round(g,x-9,y+2,7,14,3);round(g,x+2,y+2,7,14,3);
        Path2D.Float robe=new Path2D.Float();robe.moveTo(x-12,y-12+bob);robe.lineTo(x+12,y-12+bob);robe.lineTo(x+16,y+12);robe.lineTo(x-16,y+12);robe.closePath();
        g.setColor(bodies[id]);g.fill(robe);g.setColor(new Color(0,0,0,55));g.setStroke(new BasicStroke(1.4f));g.draw(robe);
        g.setColor(trims[id]);g.fill(new Rectangle2D.Float(x-13,y-1+bob,26,4));
        g.setColor(new Color(224,180,140));g.fill(new Ellipse2D.Float(x-9,y-31+bob,18,18));
        g.setColor(new Color(40,28,24));g.fill(new ArcShape(x-10,y-32+bob,20,13,180,180).shape());
        if(id==0){g.setColor(new Color(115,125,145));g.fill(new ArcShape(x-11,y-34+bob,22,20,180,180).shape());g.setColor(new Color(176,40,40));g.fill(new Rectangle2D.Float(x-2,y-39+bob,4,9));}
        else if(id==1){g.setColor(new Color(80,125,175));g.fill(new ArcShape(x-11,y-35+bob,22,16,180,180).shape());g.setColor(new Color(100,220,255));g.fill(new Ellipse2D.Float(x+12,y-7,8,8));}
        else if(id==2){g.setColor(new Color(70,50,35));g.fill(new ArcShape(x-11,y-34+bob,22,16,180,180).shape());g.setColor(new Color(180,180,190));g.setStroke(new BasicStroke(3));g.drawLine((int)(x+14),(int)(y+6),(int)(x+14),(int)(y-44));}
        else {g.setColor(new Color(72,47,105));Path2D.Float hat=new Path2D.Float();hat.moveTo(x-13,y-29+bob);hat.lineTo(x+13,y-29+bob);hat.lineTo(x+2,y-55+bob);hat.closePath();g.fill(hat);}
    }

    static void drawCompanion(Graphics2D g,float x,float y,int type,float time,float fx,float fy){
        int heroClass=type==0?0:type==1?1:2;
        drawHero(g,x,y,heroClass,fx,fy,time,false,-1,false,false,false);
        g.setColor(new Color(170,210,255,150));g.setStroke(new BasicStroke(1.5f));g.draw(new Ellipse2D.Float(x-15,y-16,30,30));
    }

    private static void shadow(Graphics2D g,float x,float y,float radius){
        g.setColor(new Color(0,0,0,70));g.fill(new Ellipse2D.Float(x-radius,y-radius*.36f,radius*2,radius*.72f));
    }
    private static void round(Graphics2D g,float x,float y,float w,float h,float arc){g.fill(new java.awt.geom.RoundRectangle2D.Float(x,y,w,h,arc,arc));}
    private static final class ArcShape {
        private final java.awt.geom.Arc2D.Float arc;
        ArcShape(float x,float y,float w,float h,int start,int extent){arc=new java.awt.geom.Arc2D.Float(x,y,w,h,start,extent,java.awt.geom.Arc2D.PIE);}
        java.awt.Shape shape(){return arc;}
    }
}
