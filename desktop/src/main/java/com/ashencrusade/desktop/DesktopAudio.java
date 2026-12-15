package com.ashencrusade.desktop;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.BooleanControl;
import javax.sound.sampled.FloatControl;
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
    private volatile float toneFrequency = 440f, toneVolume;
    private volatile int toneSamplesRemaining;
    private volatile double tonePhase;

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
                    configureOutput(candidate);
                    candidate.start();
                    line = candidate;
                    sampleRate = rate;
                    running = true;
                    status = "Звук включён: " + (i < 0 ? "системный микшер" : mixers[i].getName());
                    audioThread = new Thread(this::streamAmbience, "ashen-desktop-audio");
                    audioThread.setDaemon(true);
                    audioThread.start();
                    tone(523.25f, 220, 0.55f);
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
                    double texture = filteredNoise * (safeHub ? 0.10 : 0.19);
                    double pulse = safeHub ? 0.78 + 0.05 * Math.sin(phaseA * 0.25)
                            : 0.72 + 0.12 * Math.sin(phaseA * 0.13);
                    double effect = 0.0;
                    int toneLeft = toneSamplesRemaining;
                    if (toneLeft > 0) {
                        tonePhase += 2.0 * Math.PI * toneFrequency / rate;
                        double envelope = Math.min(1.0, toneLeft / Math.max(1.0, rate * 0.035));
                        effect = Math.sin(tonePhase) * toneVolume * envelope * 0.42;
                        toneSamplesRemaining = toneLeft - 1;
                    }
                    double mixed = (drone + texture) * pulse * 0.34 + effect;
                    short sample = (short) Math.max(Short.MIN_VALUE,
                            Math.min(Short.MAX_VALUE, (int) ((muted ? 0 : mixed) * 32767)));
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

    /** Queues a short effect for mixing on the audio thread; gameplay never blocks on audio I/O. */
    public void tone(float frequencyHz, int durationMs, float volume) {
        if (muted || !isAvailable() || durationMs <= 0) return;
        toneFrequency = Math.max(45f, Math.min(2400f, frequencyHz));
        toneVolume = Math.max(0f, Math.min(1f, volume));
        tonePhase = 0.0;
        toneSamplesRemaining = Math.max(1, sampleRate * durationMs / 1000);
    }

    private static void configureOutput(SourceDataLine output) {
        try {
            if (output.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) output.getControl(FloatControl.Type.MASTER_GAIN);
                if (gain.getMinimum() <= 0f && gain.getMaximum() >= 0f) gain.setValue(0f);
            }
        } catch (IllegalArgumentException ignored) { }
        try {
            if (output.isControlSupported(FloatControl.Type.VOLUME)) {
                FloatControl volume = (FloatControl) output.getControl(FloatControl.Type.VOLUME);
                volume.setValue(Math.min(volume.getMaximum(), Math.max(volume.getMinimum(), 0.8f)));
            }
        } catch (IllegalArgumentException ignored) { }
        try {
            if (output.isControlSupported(BooleanControl.Type.MUTE)) {
                ((BooleanControl) output.getControl(BooleanControl.Type.MUTE)).setValue(false);
            }
        } catch (IllegalArgumentException ignored) { }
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
