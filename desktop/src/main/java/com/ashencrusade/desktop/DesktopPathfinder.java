package com.ashencrusade.desktop;

import java.awt.Point;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/** Four-way A* navigation over the same solid-tile grid used by collision. */
final class DesktopPathfinder {
    private DesktopPathfinder() { }

    private static final class Node implements Comparable<Node> {
        final int cell;
        final float score;
        Node(int cell, float score) { this.cell = cell; this.score = score; }
        @Override public int compareTo(Node other) { return Float.compare(score, other.score); }
    }

    static List<Point> findPath(byte[] map, int width, int height, float tile,
                                float startX, float startY, float targetX, float targetY) {
        if (map == null || map.length < width * height || width <= 0 || height <= 0 || tile <= 0f)
            return Collections.emptyList();
        int sx = clamp((int)(startX / tile), 0, width - 1);
        int sy = clamp((int)(startY / tile), 0, height - 1);
        int tx = clamp((int)(targetX / tile), 0, width - 1);
        int ty = clamp((int)(targetY / tile), 0, height - 1);
        if (map[sy * width + sx] == 0) return Collections.emptyList();
        int goal = nearestWalkable(map, width, height, tx, ty);
        if (goal < 0) return Collections.emptyList();
        int start = sy * width + sx;
        if (start == goal) return Collections.emptyList();

        int count = width * height;
        float[] cost = new float[count];
        java.util.Arrays.fill(cost, Float.POSITIVE_INFINITY);
        int[] parent = new int[count];
        java.util.Arrays.fill(parent, -1);
        boolean[] closed = new boolean[count];
        PriorityQueue<Node> open = new PriorityQueue<>();
        cost[start] = 0f;
        open.add(new Node(start, heuristic(sx, sy, goal % width, goal / width)));
        final int[] ox = {1, -1, 0, 0}, oy = {0, 0, 1, -1};
        while (!open.isEmpty()) {
            Node node = open.poll();
            int cell = node.cell;
            if (closed[cell]) continue;
            if (cell == goal) break;
            closed[cell] = true;
            int x = cell % width, y = cell / width;
            for (int i = 0; i < 4; i++) {
                int nx = x + ox[i], ny = y + oy[i];
                if (nx < 0 || ny < 0 || nx >= width || ny >= height) continue;
                int next = ny * width + nx;
                if (closed[next] || map[next] == 0) continue;
                float candidate = cost[cell] + 1f;
                if (candidate < cost[next]) {
                    cost[next] = candidate;
                    parent[next] = cell;
                    open.add(new Node(next, candidate + heuristic(nx, ny, goal % width, goal / width)));
                }
            }
        }
        if (parent[goal] < 0) return Collections.emptyList();
        ArrayList<Point> reversed = new ArrayList<>();
        for (int cell = goal; cell != start; cell = parent[cell]) {
            if (cell < 0) return Collections.emptyList();
            reversed.add(new Point(cell % width, cell / width));
        }
        Collections.reverse(reversed);
        return reversed;
    }

    private static int nearestWalkable(byte[] map, int width, int height, int x, int y) {
        if (map[y * width + x] != 0) return y * width + x;
        for (int radius = 1; radius <= 4; radius++) {
            for (int oy = -radius; oy <= radius; oy++) for (int ox = -radius; ox <= radius; ox++) {
                if (Math.abs(ox) != radius && Math.abs(oy) != radius) continue;
                int nx = x + ox, ny = y + oy;
                if (nx >= 0 && ny >= 0 && nx < width && ny < height && map[ny * width + nx] != 0)
                    return ny * width + nx;
            }
        }
        return -1;
    }

    private static float heuristic(int x, int y, int tx, int ty) {
        return Math.abs(tx - x) + Math.abs(ty - y);
    }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }
}
