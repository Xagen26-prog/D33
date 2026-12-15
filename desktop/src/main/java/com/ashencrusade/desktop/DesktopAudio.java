package com.ashencrusade.desktop;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

/** Small procedural PCM audio output adapter for desktop builds. */
public final class DesktopAudio implements AutoCloseable {
    private static final int SAMPLE_RATE = 22050;
    private volatile boolean running;
    private volatile boolean muted;
    private SourceDataLine line;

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
        return true;
    }

    /** Plays a short synthesized tone; frequency and duration are supplied by gameplay events. */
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

    public void setMuted(boolean value) { muted = value; }
    public boolean isMuted() { return muted; }

    @Override public synchronized void close() {
        running = false;
        if (line != null) {
            line.stop();
            line.flush();
            line.close();
            line = null;
        }
    }
}
