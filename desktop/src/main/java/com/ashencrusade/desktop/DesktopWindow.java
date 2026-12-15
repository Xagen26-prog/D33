package com.ashencrusade.desktop;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Canvas;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;

/** Window and lifecycle host for the Java2D desktop port. */
public final class DesktopWindow implements AutoCloseable {
    private final JFrame frame;
    private final Canvas canvas;
    private final DesktopInput input;
    private final DesktopGameLoop loop;
    private final DesktopGameLoop.Game game;

    public DesktopWindow(String title, DesktopGameLoop.Game game, DesktopInput input) {
        if (game == null) throw new IllegalArgumentException("game callback is required");
        if (input == null) throw new IllegalArgumentException("shared game input is required");
        frame = new JFrame(title);
        canvas = new Canvas();
        this.input = bindInput(canvas, input);
        this.game = game;
        loop = new DesktopGameLoop(canvas, game);

        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.add(canvas);
        frame.setMinimumSize(new Dimension(960, 540));
        frame.pack();
        frame.setLocationRelativeTo(null);
        frame.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { close(); }
            @Override public void windowOpened(WindowEvent e) { canvas.requestFocusInWindow(); }
            @Override public void windowActivated(WindowEvent e) { canvas.requestFocusInWindow(); }
        });
    }

    static DesktopInput bindInput(Canvas canvas, DesktopInput input) {
        if (canvas == null || input == null) throw new IllegalArgumentException("canvas and shared input are required");
        input.attach(canvas);
        return input;
    }

    public DesktopInput input() { return input; }
    public Canvas canvas() { return canvas; }

    public void show() {
        runOnUiThread(() -> {
            frame.setVisible(true);
            canvas.requestFocusInWindow();
            loop.start();
        });
    }

    private void runOnUiThread(Runnable action) {
        if (SwingUtilities.isEventDispatchThread()) action.run();
        else SwingUtilities.invokeLater(action);
    }

    @Override public void close() {
        loop.close();
        if (loop != null && game instanceof DesktopGame) ((DesktopGame) game).closeAudio();
        runOnUiThread(frame::dispose);
    }
}
