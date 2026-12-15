package com.ashencrusade.desktop;

import java.awt.Color;
import java.awt.Graphics2D;

/** Small screen-space feedback effects shared by the Windows renderer. */
final class DesktopHitFeedback {
    private static final float DURATION = 0.18f;

    private DesktopHitFeedback() { }

    static float cameraOffset(float remaining, float time, int axis) {
        if (remaining <= 0f) return 0f;
        float strength = Math.min(1f, remaining / DURATION);
        float phase = time * 78f + (axis == 0 ? 0f : 1.7f);
        return (float) Math.sin(phase) * 8f * strength;
    }

    static void drawHurtFlash(Graphics2D graphics, int width, int height, float remaining) {
        if (remaining <= 0f || width <= 0 || height <= 0) return;
        float strength = Math.min(1f, remaining / DURATION);
        int alpha = Math.min(100, Math.round(100f * strength));
        Color previous = graphics.getColor();
        graphics.setColor(new Color(205, 24, 35, alpha));
        graphics.fillRect(0, 0, width, height);
        graphics.setColor(previous);
    }
}
