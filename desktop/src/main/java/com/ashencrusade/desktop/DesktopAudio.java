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
    public static final int SWING=0, HIT=1, HURT=2, COIN=3, ITEM=4, LEVEL=5, CLEAVE=6,
            DASH=7, POTION=8, BOSS=9, DEATH=10, STAIRS=11, CLICK=12, SHOOT=13, SOUND_COUNT=14;
    private volatile boolean running, muted, town;
    private volatile int dungeonBiome;
    private volatile String status = "Звук ещё не запущен";
    private volatile int sampleRate = 22050;
    private SourceDataLine line;
    private Thread audioThread;
    private final Object writeLock = new Object();
    private volatile float toneFrequency = 440f, toneVolume;
    private volatile int toneSamplesRemaining;
    private volatile double tonePhase;
    private volatile int toneWaveform;
    private static final int MUSIC_STEP = (int) (22050 * 0.27f);
    private static final int[] MUSIC_BASS = {45, 41, 43, 40};
    private static final int[][] MUSIC_CHORD = {{57, 60, 64}, {53, 57, 60}, {55, 59, 62}, {52, 55, 59}};
    private static final int[] MUSIC_ARP = {0, 1, 2, 1, 0, 2, 1, 2};
    private int musicStep = 31, musicStepPos = MUSIC_STEP;
    private float musicArpFreq = 220f, musicBassFreq = 55f;
    private double musicArpPhase, musicBassPhase;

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
                    play(LEVEL);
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
                int biome = dungeonBiome;
                int rate = sampleRate;
                float frequencyA = safeHub ? 73.4f : ambienceFrequency(biome, 0);
                float frequencyB = safeHub ? 110.0f : ambienceFrequency(biome, 1);
                float frequencyC = safeHub ? 146.8f : ambienceFrequency(biome, 2);
                for (int i = 0; i < frames; i++) {
                    phaseA += 2.0 * Math.PI * frequencyA / rate;
                    phaseB += 2.0 * Math.PI * frequencyB / rate;
                    phaseC += 2.0 * Math.PI * frequencyC / rate;
                    float raw = noise.nextFloat() * 2f - 1f;
                    float noiseFilter = safeHub ? 0.018f : biome == 1 ? 0.012f : biome == 2 ? 0.0035f : 0.007f;
                    filteredNoise += (raw - filteredNoise) * noiseFilter;
                    double drone = Math.sin(phaseA) * 0.30 + Math.sin(phaseB) * 0.22
                            + Math.sin(phaseC) * 0.12;
                    double texture = filteredNoise * (safeHub ? 0.10 : biome == 1 ? 0.12 : 0.08);
                    double pulse = safeHub ? 0.80 + 0.06 * Math.sin(phaseA * 0.25)
                            : 0.76 + 0.10 * Math.sin(phaseA * (biome == 2 ? 0.08 : 0.13));
                    double effect = 0.0;
                    int toneLeft = toneSamplesRemaining;
                    if (toneLeft > 0) {
                        tonePhase += 2.0 * Math.PI * toneFrequency / rate;
                        double envelope = Math.min(1.0, toneLeft / Math.max(1.0, rate * 0.035));
                        double wave = Math.sin(tonePhase);
                        if (toneWaveform == 1) wave = (2.0 / Math.PI) * Math.asin(wave);
                        else if (toneWaveform == 2) wave = wave >= 0 ? 1.0 : -1.0;
                        else if (toneWaveform == 3) wave = wave * 0.72 + Math.sin(tonePhase * 2.0) * 0.28;
                        effect = wave * toneVolume * envelope * 0.42;
                        toneSamplesRemaining = toneLeft - 1;
                    }
                    double score = musicSample();
                    double mixed = (drone + texture) * pulse * (safeHub ? 0.38 : 0.46)
                            + effect + score;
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
    public void setBiome(int biome) { dungeonBiome = Math.max(0, Math.min(3, biome)); }

    static float ambienceFrequency(int biome, int voice) {
        int safeBiome = Math.max(0, Math.min(3, biome));
        float[][] profiles = {
                {110.0f, 164.8f, 220.0f},
                {130.8f, 196.0f, 261.6f},
                {146.8f, 220.0f, 293.7f},
                {98.0f, 146.8f, 196.0f}
        };
        return profiles[safeBiome][Math.max(0, Math.min(2, voice))];
    }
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
        toneWaveform = 0;
        toneSamplesRemaining = Math.max(1, sampleRate * durationMs / 1000);
    }

    /** Android-equivalent named procedural sound effects. */
    public void play(int effect) {
        if (effect < 0 || effect >= SOUND_COUNT) return;
        tone(effectFrequency(effect), effectDuration(effect), effectVolume(effect), effectWaveform(effect));
    }

    private void tone(float frequencyHz, int durationMs, float volume, int waveform) {
        if (muted || !isAvailable() || durationMs <= 0) return;
        toneFrequency = Math.max(45f, Math.min(2400f, frequencyHz));
        toneVolume = Math.max(0f, Math.min(1f, volume));
        tonePhase = 0.0;
        toneWaveform = waveform;
        toneSamplesRemaining = Math.max(1, sampleRate * durationMs / 1000);
    }

    static float effectFrequency(int effect) {
        switch (effect) {
            case SWING: return 185f; case HIT: return 125f; case HURT: return 82f;
            case COIN: return 990f; case ITEM: return 740f; case LEVEL: return 523f;
            case CLEAVE: return 155f; case DASH: return 310f; case POTION: return 440f;
            case BOSS: return 58f; case DEATH: return 72f; case STAIRS: return 330f;
            case CLICK: return 880f; case SHOOT: return 620f; default: return 440f;
        }
    }

    static int effectDuration(int effect) {
        switch (effect) {
            case SWING: return 90; case HIT: return 65; case HURT: return 150; case COIN: return 110;
            case ITEM: return 145; case LEVEL: return 260; case CLEAVE: return 180; case DASH: return 95;
            case POTION: return 180; case BOSS: return 420; case DEATH: return 480; case STAIRS: return 240;
            case CLICK: return 35; case SHOOT: return 75; default: return 100;
        }
    }

    static float effectVolume(int effect) {
        switch (effect) {
            case HURT: case BOSS: case DEATH: return 0.42f;
            case LEVEL: case ITEM: case STAIRS: return 0.32f;
            case CLICK: return 0.16f;
            default: return 0.26f;
        }
    }

    static int effectWaveform(int effect) {
        switch (effect) {
            case HIT: case HURT: case BOSS: case DEATH: return 2;
            case COIN: case ITEM: case LEVEL: case CLICK: return 3;
            case SWING: case CLEAVE: case DASH: case SHOOT: return 1;
            default: return 0;
        }
    }


    private static float midiFrequency(int note) {
        return (float) (440.0 * Math.pow(2.0, (note - 69) / 12.0));
    }

    /** Quiet looping dark-fantasy score, synthesized alongside ambience and effects. */
    private float musicSample() {
        if (musicStepPos >= MUSIC_STEP) {
            musicStepPos = 0;
            musicStep = (musicStep + 1) % 32;
            int bar = musicStep / 8, noteInBar = musicStep % 8;
            musicArpFreq = midiFrequency(MUSIC_CHORD[bar][MUSIC_ARP[noteInBar]] + 12
                    + ((noteInBar % 4 == 3) ? 12 : 0));
            musicBassFreq = midiFrequency(MUSIC_BASS[bar]);
        }
        int noteInBar = musicStep % 8;
        float elapsedSeconds = musicStepPos / (float) sampleRate;
        musicArpPhase += musicArpFreq / sampleRate;
        if (musicArpPhase >= 1.0) musicArpPhase -= 1.0;
        float triangle = (float) (2.0 * Math.abs(2.0 * musicArpPhase - 1.0) - 1.0);
        float envelope = Math.min(1f, elapsedSeconds * 150f) * (float) Math.exp(-elapsedSeconds * 4.5);
        float sample = triangle * envelope * 0.075f;
        musicBassPhase += musicBassFreq / sampleRate;
        if (musicBassPhase >= 1.0) musicBassPhase -= 1.0;
        int barPosition = noteInBar * MUSIC_STEP + musicStepPos;
        float bassEnvelope = Math.min(1f, barPosition / 2500f)
                * Math.min(1f, (8 * MUSIC_STEP - barPosition) / 2500f);
        sample += (float) Math.sin(2.0 * Math.PI * musicBassPhase) * 0.085f * bassEnvelope;
        if (noteInBar % 4 == 0 && elapsedSeconds < 0.2f) {
            sample += (float) (Math.sin(2.0 * Math.PI * 70 * elapsedSeconds)
                    * Math.exp(-elapsedSeconds * 22) * 0.10);
        }
        musicStepPos++;
        return sample;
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
