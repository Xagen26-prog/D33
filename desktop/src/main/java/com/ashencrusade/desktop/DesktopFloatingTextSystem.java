package com.ashencrusade.desktop;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Bounded world-space combat labels with a short upward drift and fade. */
final class DesktopFloatingTextSystem {
    private static final int MAX_LABELS = 72;
    private static final float LIFETIME = 1f;
    private final List<Label> labels = new ArrayList<>();

    void add(float x, float y, String value, int argb, float size) {
        if (labels.size() >= MAX_LABELS) labels.remove(0);
        labels.add(new Label(x, y, value, argb, Math.max(10f, Math.min(24f, size))));
    }

    void update(float dt) {
        Iterator<Label> iterator = labels.iterator();
        while (iterator.hasNext()) {
            Label label = iterator.next();
            label.life -= dt;
            label.y -= 38f * dt;
            if (label.life <= 0f) iterator.remove();
        }
    }

    void draw(Graphics2D g, float cameraX, float cameraY) {
        Object oldHint = g.getRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING);
        Font oldFont = g.getFont();
        Color oldColor = g.getColor();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        for (Label label : labels) {
            float fade = Math.min(1f, label.life * 2.5f);
            int alpha = Math.max(0, Math.min(255, Math.round(255f * fade)));
            int x = Math.round(label.x - cameraX), y = Math.round(label.y - cameraY);
            g.setFont(new Font("Dialog", Font.BOLD, Math.round(label.size)));
            g.setColor(new Color(0, 0, 0, alpha));
            g.drawString(label.value, x + 1, y + 2);
            g.setColor(new Color((label.argb >> 16) & 255, (label.argb >> 8) & 255,
                    label.argb & 255, alpha));
            g.drawString(label.value, x, y);
        }
        g.setFont(oldFont);
        g.setColor(oldColor);
        if (oldHint != null) g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, oldHint);
    }

    int size() { return labels.size(); }

    private static final class Label {
        final float x;
        float y;
        final String value;
        final int argb;
        final float size;
        float life = LIFETIME;
        Label(float x, float y, String value, int argb, float size) {
            this.x = x; this.y = y; this.value = value; this.argb = argb; this.size = size;
        }
    }
}
