package com.ashencrusade.desktop;

import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferStrategy;
import java.util.concurrent.atomic.AtomicBoolean;

/** Fixed-rate desktop host loop with an AWT double-buffered drawing surface. */
public final class DesktopGameLoop implements Runnable, AutoCloseable {
    public interface Game {
        void update(float deltaSeconds);
        void render(Graphics2D graphics, int width, int height);
    }

    private final Canvas canvas;
    private final Game game;
    private final AtomicBoolean running = new AtomicBoolean();
    private Thread thread;

    public DesktopGameLoop(Canvas canvas, Game game) {
        this.canvas = canvas;
        this.game = game;
        canvas.setIgnoreRepaint(true);
        canvas.setPreferredSize(new Dimension(1280, 720));
    }

    public synchronized void start() {
        if (!running.compareAndSet(false, true)) return;
        thread = new Thread(this, "ashen-desktop-game-loop");
        thread.setDaemon(true);
        thread.start();
    }

    @Override public void run() {
        long previous = System.nanoTime();
        while (running.get()) {
            long frameStart = System.nanoTime();
            float delta = Math.min(0.05f, (frameStart - previous) / 1_000_000_000f);
            previous = frameStart;
            game.update(delta);
            renderFrame();
            long remaining = 16_666_667L - (System.nanoTime() - frameStart);
            if (remaining > 0) {
                try {
                    Thread.sleep(remaining / 1_000_000L, (int) (remaining % 1_000_000L));
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        running.set(false);
    }

    private void renderFrame() {
        BufferStrategy strategy = canvas.getBufferStrategy();
        if (strategy == null) {
            try { canvas.createBufferStrategy(2); } catch (IllegalStateException ignored) { }
            return;
        }
        do {
            do {
                Graphics2D graphics = (Graphics2D) strategy.getDrawGraphics();
                try {
                    game.render(graphics, canvas.getWidth(), canvas.getHeight());
                } finally {
                    graphics.dispose();
                }
            } while (strategy.contentsRestored());
            strategy.show();
        } while (strategy.contentsLost());
    }

    @Override public synchronized void close() {
        running.set(false);
        if (thread != null) {
            thread.interrupt();
            try { thread.join(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            thread = null;
        }
    }
}
