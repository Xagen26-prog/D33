package com.ashencrusade.desktop;

import com.ashencrusade.core.GameEntities;
import com.ashencrusade.core.GameMath;
import com.ashencrusade.core.TileMapCollision;

import java.util.List;

/** Target selection shared by desktop skills that auto-target on Android. */
final class DesktopCombatTargeting {
    private DesktopCombatTargeting() { }

    static float[] nearestEnemyDirection(float x, float y, float range,
                                         List<GameEntities.Enemy> enemies,
                                         byte[] map, int mapWidth, int mapHeight,
                                         float tileSize, float[] fallback) {
        GameEntities.Enemy nearest = null;
        float nearestDistance = range * range;
        for (GameEntities.Enemy enemy : enemies) {
            if (enemy.dead) continue;
            float distance = GameMath.distanceSquared(x, y, enemy.x, enemy.y);
            if (distance >= nearestDistance) continue;
            if (!TileMapCollision.hasLineOfSight(map, mapWidth, mapHeight, tileSize,
                    x, y, enemy.x, enemy.y, 20f)) continue;
            nearest = enemy;
            nearestDistance = distance;
        }
        float[] direction = new float[2];
        if (nearest == null) {
            direction[0] = fallback[0];
            direction[1] = fallback[1];
            return direction;
        }
        GameMath.normalizeDirection(nearest.x - x, nearest.y - y, direction);
        return direction;
    }
}
