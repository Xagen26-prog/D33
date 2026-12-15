package com.ashencrusade.desktop;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Windows/Linux desktop entry point for Ashen Crusade. */
public final class DesktopLauncher {
    private DesktopLauncher() { }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // The game uses a custom Java2D surface; native look and feel is optional.
        }
        SwingUtilities.invokeLater(() -> {
            DesktopInput input = new DesktopInput();
            DesktopSaveStore saves = new DesktopSaveStore();
            DesktopGame game = new DesktopGame(input, saves);
            DesktopAudio audio = new DesktopAudio();
            if (!audio.start()) System.err.println("Ashen Crusade audio: " + audio.status());
            game.setAudio(audio);
            DesktopWindow window = new DesktopWindow("Ashen Crusade", game, input);
            window.show();
        });
    }
}
