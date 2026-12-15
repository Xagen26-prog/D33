package com.ashencrusade.desktop;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;
import java.util.Random;

/** Procedural desktop ambience with separate dungeon and safe-hub sound beds. */
public final class DesktopAudio implements AutoCloseable {
    private static final int SAMPLE_RATE = 22050;
    private volatile boolean running;
    private volatile boolean muted;
    private volatile boolean town;
    private SourceDataLine line;
    private Thread audioThread;

    public synchronized boolean start() {
        if (running) return true;
        try {
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            line = AudioSystem.getSourceDataLine(format);
            line.open(format, 4096);
            line.start();
        } catch (Exception unavailable) {
            line = null;
            return false;
        }
        running = true;
        audioThread = new Thread(this::streamAmbience, "ashen-desktop-audio");
        audioThread.setDaemon(true);
        audioThread.start();
        return true;
    }

    private void streamAmbience() {
        final int frames = 1024;
        byte[] pcm = new byte[frames * 2];
        Random noise = new Random(0xA5EEDL);
        double phaseA = 0, phaseB = 0, phaseC = 0;
        float filteredNoise = 0f;
        while (running) {
            SourceDataLine output = line;
            if (output == null) break;
            boolean safeHub = town;
            for (int i = 0; i < frames; i++) {
                double fA = safeHub ? 73.4 : 46.2;
                double fB = safeHub ? 110.0 : 61.7;
                double fC = safeHub ? 146.8 : 92.5;
                phaseA += 2.0 * Math.PI * fA / SAMPLE_RATE;
                phaseB += 2.0 * Math.PI * fB / SAMPLE_RATE;
                phaseC += 2.0 * Math.PI * fC / SAMPLE_RATE;
                float raw = (noise.nextFloat() * 2f - 1f);
                filteredNoise += (raw - filteredNoise) * (safeHub ? 0.018f : 0.006f);
                double drone = Math.sin(phaseA) * 0.34 + Math.sin(phaseB) * 0.18
                        + Math.sin(phaseC) * 0.08;
                double texture = filteredNoise * (safeHub ? 0.055 : 0.12);
                double pulse = safeHub ? 0.78 + 0.05 * Math.sin(phaseA * 0.25)
                        : 0.72 + 0.12 * Math.sin(phaseA * 0.13);
                double sampleValue = muted ? 0 : (drone + texture) * pulse * 0.12;
                short sample = (short) Math.max(Short.MIN_VALUE,
                        Math.min(Short.MAX_VALUE, (int) (sampleValue * 32767)));
                pcm[i * 2] = (byte) (sample & 0xff);
                pcm[i * 2 + 1] = (byte) ((sample >>> 8) & 0xff);
            }
            output.write(pcm, 0, pcm.length);
        }
    }

    public void setTown(boolean value) { town = value; }
    public boolean isAvailable() { return line != null; }
    public void setMuted(boolean value) { muted = value; }
    public boolean isMuted() { return muted; }

    /** Plays a short synthesized UI or combat cue without blocking the game loop. */
    public void tone(float frequencyHz, int durationMs, float volume) {
        SourceDataLine output = line;
        if (muted || output == null || !running) return;
        int samples = Math.max(1, SAMPLE_RATE * durationMs / 1000);
        byte[] pcm = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            float envelope = 1f - (float) i / samples;
            short sample = (short) (Math.sin(2.0 * Math.PI * frequencyHz * i / SAMPLE_RATE)
                    * 9000f * Math.max(0f, Math.min(1f, volume)) * envelope);
            pcm[i * 2] = (byte) (sample & 0xff);
            pcm[i * 2 + 1] = (byte) ((sample >>> 8) & 0xff);
        }
        output.write(pcm, 0, pcm.length);
    }

    @Override public synchronized void close() {
        running = false;
        if (line != null) {
            line.stop();
            line.flush();
            line.close();
            line = null;
        }
        if (audioThread != null) {
            audioThread.interrupt();
            audioThread = null;
        }
    }
}
