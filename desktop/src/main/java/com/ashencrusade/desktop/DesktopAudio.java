package com.ashencrusade.desktop;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.SourceDataLine;
import java.util.Random;

/** Procedural desktop ambience with mixer fallback and explicit device diagnostics. */
public final class DesktopAudio implements AutoCloseable {
    private volatile boolean running, muted, town;
    private volatile String status = "Звук ещё не запущен";
    private volatile int sampleRate = 22050;
    private SourceDataLine line;
    private Thread audioThread;
    private final Object writeLock = new Object();

    public synchronized boolean start() {
        if (running && line != null && line.isOpen()) return true;
        closeLine();
        StringBuilder failures = new StringBuilder();
        Mixer.Info[] mixers = AudioSystem.getMixerInfo();
        for (int rate : new int[]{22050, 44100}) {
            AudioFormat format = new AudioFormat(rate, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
            for (int i = -1; i < mixers.length; i++) {
                SourceDataLine candidate = null;
                try {
                    candidate = i < 0 ? (SourceDataLine) AudioSystem.getLine(info)
                            : (SourceDataLine) AudioSystem.getMixer(mixers[i]).getLine(info);
                    candidate.open(format, 8192);
                    candidate.start();
                    line = candidate;
                    sampleRate = rate;
                    running = true;
                    status = "Звук включён";
                    audioThread = new Thread(this::streamAmbience, "ashen-desktop-audio");
                    audioThread.setDaemon(true);
                    audioThread.start();
                    return true;
                } catch (Exception unavailable) {
                    if (candidate != null) try { candidate.close(); } catch (Exception ignored) { }
                    if (failures.length() < 500) {
                        if (failures.length() > 0) failures.append("; ");
                        failures.append(i < 0 ? "default" : mixers[i].getName())
                                .append(": ").append(unavailable.getClass().getSimpleName());
                    }
                }
            }
        }
        running = false;
        line = null;
        status = "Звук недоступен: " + (failures.length() == 0 ? "нет аудиоустройства" : failures);
        return false;
    }

    private void streamAmbience() {
        final int frames = 1024;
        byte[] pcm = new byte[frames * 2];
        Random noise = new Random(0xA5EEDL);
        double phaseA = 0, phaseB = 0, phaseC = 0;
        float filteredNoise = 0f;
        try {
            while (running) {
                SourceDataLine output = line;
                if (output == null || !output.isOpen()) break;
                boolean safeHub = town;
                int rate = sampleRate;
                for (int i = 0; i < frames; i++) {
                    phaseA += 2.0 * Math.PI * (safeHub ? 73.4 : 46.2) / rate;
                    phaseB += 2.0 * Math.PI * (safeHub ? 110.0 : 61.7) / rate;
                    phaseC += 2.0 * Math.PI * (safeHub ? 146.8 : 92.5) / rate;
                    float raw = noise.nextFloat() * 2f - 1f;
                    filteredNoise += (raw - filteredNoise) * (safeHub ? 0.018f : 0.006f);
                    double drone = Math.sin(phaseA) * 0.34 + Math.sin(phaseB) * 0.18
                            + Math.sin(phaseC) * 0.08;
                    double texture = filteredNoise * (safeHub ? 0.055 : 0.12);
                    double pulse = safeHub ? 0.78 + 0.05 * Math.sin(phaseA * 0.25)
                            : 0.72 + 0.12 * Math.sin(phaseA * 0.13);
                    short sample = (short) Math.max(Short.MIN_VALUE,
                            Math.min(Short.MAX_VALUE, (int) ((muted ? 0 : (drone + texture) * pulse * 0.22) * 32767)));
                    pcm[i * 2] = (byte) (sample & 0xff);
                    pcm[i * 2 + 1] = (byte) ((sample >>> 8) & 0xff);
                }
                synchronized (writeLock) {
                    if (running && output == line) output.write(pcm, 0, pcm.length);
                }
            }
        } catch (Exception failure) {
            if (running) {
                status = "Ошибка воспроизведения: " + failure.getClass().getSimpleName();
                running = false;
            }
        }
    }

    public void setTown(boolean value) { town = value; }
    public boolean isAvailable() { return running && line != null && line.isOpen(); }
    public String status() { return status; }
    public void setMuted(boolean value) { muted = value; }
    public boolean isMuted() { return muted; }

    public void tone(float frequencyHz, int durationMs, float volume) {
        SourceDataLine output = line;
        if (muted || output == null || !running || !output.isOpen()) return;
        int rate = sampleRate, samples = Math.max(1, rate * durationMs / 1000);
        byte[] pcm = new byte[samples * 2];
        for (int i = 0; i < samples; i++) {
            float envelope = 1f - (float) i / samples;
            short sample = (short) (Math.sin(2.0 * Math.PI * frequencyHz * i / rate)
                    * 9000f * Math.max(0f, Math.min(1f, volume)) * envelope);
            pcm[i * 2] = (byte) (sample & 0xff);
            pcm[i * 2 + 1] = (byte) ((sample >>> 8) & 0xff);
        }
        synchronized (writeLock) {
            if (output == line && running) output.write(pcm, 0, pcm.length);
        }
    }

    private void closeLine() {
        running = false;
        if (line != null) {
            try { line.stop(); } catch (Exception ignored) { }
            try { line.flush(); } catch (Exception ignored) { }
            try { line.close(); } catch (Exception ignored) { }
            line = null;
        }
        if (audioThread != null) { audioThread.interrupt(); audioThread = null; }
    }

    @Override public synchronized void close() {
        closeLine();
        status = "Звук выключен";
    }
}
