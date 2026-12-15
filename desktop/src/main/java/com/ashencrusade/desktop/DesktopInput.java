package com.ashencrusade.desktop;

import java.awt.Canvas;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/** Pollable keyboard and mouse state for the desktop game loop. */
public final class DesktopInput implements KeyListener, MouseListener, MouseMotionListener, FocusListener {
    private final ConcurrentHashMap<Integer, Boolean> keys = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, Boolean> buttons = new ConcurrentHashMap<>();
    private final AtomicInteger mouseX = new AtomicInteger();
    private final AtomicInteger mouseY = new AtomicInteger();

    public void attach(Canvas canvas) {
        canvas.addKeyListener(this);
        canvas.addMouseListener(this);
        canvas.addMouseMotionListener(this);
        canvas.addFocusListener(this);
        canvas.setFocusable(true);
    }

    public boolean isKeyDown(int keyCode) { return Boolean.TRUE.equals(keys.get(keyCode)); }
    public boolean isMouseDown(int button) { return Boolean.TRUE.equals(buttons.get(button)); }
    public int mouseX() { return mouseX.get(); }
    public int mouseY() { return mouseY.get(); }

    @Override public void keyPressed(KeyEvent e) { keys.put(e.getKeyCode(), true); }
    @Override public void keyReleased(KeyEvent e) { keys.put(e.getKeyCode(), false); }
    @Override public void keyTyped(KeyEvent e) { }
    @Override public void focusGained(FocusEvent e) { }
    @Override public void focusLost(FocusEvent e) { clear(); }

    /** Clears held controls when the window loses focus, preventing stuck movement/attacks. */
    public void clear() {
        keys.clear();
        buttons.clear();
    }
    @Override public void mousePressed(MouseEvent e) { buttons.put(e.getButton(), true); updateMouse(e); }
    @Override public void mouseReleased(MouseEvent e) { buttons.put(e.getButton(), false); updateMouse(e); }
    @Override public void mouseEntered(MouseEvent e) { updateMouse(e); }
    @Override public void mouseExited(MouseEvent e) { updateMouse(e); }
    @Override public void mouseClicked(MouseEvent e) { }
    @Override public void mouseDragged(MouseEvent e) { updateMouse(e); }
    @Override public void mouseMoved(MouseEvent e) { updateMouse(e); }

    private void updateMouse(MouseEvent e) {
        mouseX.set(e.getX());
        mouseY.set(e.getY());
    }
}
