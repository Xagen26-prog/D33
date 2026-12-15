package com.ashencrusade;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import java.util.Random;

/**
 * Procedural sound: every effect and the looping dark-ambient music are synthesized in code,
 * so the game needs no audio files. A single streaming AudioTrack is fed by a small mixer thread.
 */
public class SoundEngine {

    public static final int SWING = 0, HIT = 1, HURT = 2, COIN = 3, ITEM = 4, LEVEL = 5, CLEAVE = 6,
            DASH = 7, POTION = 8, BOSS = 9, DEATH = 10, STAIRS = 11, CLICK = 12, SHOOT = 13;

    private static final int COUNT = 14;
    private static final int RATE = 22050;
    private static final int STEP = (int) (RATE * 0.27f);

    private static final int[] BASS = {45, 41, 43, 40};
    private static final int[][] CHORD = {{57, 60, 64}, {53, 57, 60}, {55, 59, 62}, {52, 55, 59}};
    private static final int[] ARP = {0, 1, 2, 1, 0, 2, 1, 2};

    private final short[][] bank = new short[COUNT][];
    private final long[] last = new long[COUNT];
    private final int[] vId = new int[12];
    private final int[] vPos = new int[12];

    private AudioTrack track;
    private Thread thread;
    private volatile boolean running;
    private volatile boolean paused;
    private volatile boolean muted;

    // music state
    private int step = 31;
    private int stepPos = STEP;
    private float arpFreq = 220f, bassFreq = 55f;
    private double arpPh, bassPh;

    public SoundEngine() {
        for (int i = 0; i < vId.length; i++) vId[i] = -1;
        try {
            build();
        } catch (Throwable ignored) {
        }
    }

    public void start() {
        if (running) return;
        try {
            int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(Math.max(min, 4096) * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
        } catch (Throwable t) {
            track = null;
            return;
        }
        running = true;
        thread = new Thread(new Runnable() {
            @Override
            public void run() {
                loop();
            }
        }, "audio");
        thread.start();
    }

    public void release() {
        running = false;
        try {
            if (thread != null) thread.join(500);
        } catch (InterruptedException ignored) {
        }
        try {
            if (track != null) {
                track.stop();
                track.release();
            }
        } catch (Throwable ignored) {
        }
        track = null;
    }

    public void setPaused(boolean p) {
        paused = p;
    }

    public void setMuted(boolean m) {
        muted = m;
    }

    public boolean isMuted() {
        return muted;
    }

    public void play(int id) {
        if (muted || !running || id < 0 || id >= COUNT || bank[id] == null) return;
        long now = System.currentTimeMillis();
        if (now - last[id] < 45) return;
        last[id] = now;
        synchronized (vId) {
            int slot = -1;
            for (int i = 0; i < vId.length; i++) {
                if (vId[i] < 0) {
                    slot = i;
                    break;
                }
            }
            if (slot < 0) slot = 0;
            vId[slot] = id;
            vPos[slot] = 0;
        }
    }

    // ---------- mixer ----------
    private void loop() {
        short[] buf = new short[512];
        while (running) {
            if (paused || muted) {
                try {
                    Thread.sleep(40);
                } catch (InterruptedException ignored) {
                }
                continue;
            }
            synchronized (vId) {
                for (int n = 0; n < buf.length; n++) {
                    float s = music();
                    for (int v = 0; v < vId.length; v++) {
                        int id = vId[v];
                        if (id >= 0) {
                            short[] d = bank[id];
                            s += d[vPos[v]] / 32768f;
                            vPos[v]++;
                            if (vPos[v] >= d.length) vId[v] = -1;
                        }
                    }
                    if (s > 1f) s = 1f;
                    if (s < -1f) s = -1f;
                    buf[n] = (short) (s * 32000f);
                }
            }
            try {
                track.write(buf, 0, buf.length);
            } catch (Throwable t) {
                running = false;
            }
        }
    }

    private static float midi(int note) {
        return (float) (440.0 * Math.pow(2.0, (note - 69) / 12.0));
    }

    private float music() {
        if (stepPos >= STEP) {
            stepPos = 0;
            step = (step + 1) % 32;
            int bar = step / 8, k = step % 8;
            int note = CHORD[bar][ARP[k]] + 12 + ((k % 4 == 3) ? 12 : 0);
            arpFreq = midi(note);
            bassFreq = midi(BASS[bar]);
        }
        int k = step % 8;
        float t = stepPos / (float) RATE;
        arpPh += arpFreq / RATE;
        if (arpPh >= 1) arpPh -= 1;
        float tri = (float) (2 * Math.abs(2 * arpPh - 1) - 1);
        float env = Math.min(1f, t * 150f) * (float) Math.exp(-t * 4.5);
        float s = tri * env * 0.10f;

        bassPh += bassFreq / RATE;
        if (bassPh >= 1) bassPh -= 1;
        int barPos = k * STEP + stepPos;
        float benv = Math.min(1f, barPos / 2500f) * Math.min(1f, (8 * STEP - barPos) / 2500f);
        s += (float) Math.sin(2 * Math.PI * bassPh) * 0.11f * benv;

        if (k % 4 == 0 && t < 0.2f) {
            s += (float) (Math.sin(2 * Math.PI * 70 * t) * Math.exp(-t * 22) * 0.16);
        }
        stepPos++;
        return s;
    }

    // ---------- effect synthesis ----------
    private void build() {
        bank[SWING] = gen(900, 300, 0.10f, 0, 0.9f, 0.30f, 1.5f);
        bank[HIT] = gen(180, 60, 0.12f, 1, 0.4f, 0.45f, 2f);
        bank[HURT] = gen(260, 90, 0.20f, 1, 0.2f, 0.45f, 1.5f);
        bank[COIN] = concat(gen(1100, 1100, 0.05f, 0, 0, 0.30f, 1f), gen(1650, 1650, 0.09f, 0, 0, 0.30f, 1.5f));
        bank[ITEM] = concat(gen(600, 900, 0.08f, 0, 0, 0.35f, 1f), gen(900, 1300, 0.14f, 0, 0, 0.35f, 1.5f));
        bank[LEVEL] = concat(gen(523, 523, 0.10f, 0, 0, 0.40f, 1f), gen(659, 659, 0.10f, 0, 0, 0.40f, 1f),
                gen(784, 784, 0.10f, 0, 0, 0.40f, 1f), gen(1047, 1047, 0.30f, 0, 0, 0.40f, 1.5f));
        bank[CLEAVE] = gen(400, 80, 0.30f, 2, 0.6f, 0.45f, 1.2f);
        bank[DASH] = gen(300, 1200, 0.15f, 0, 0.7f, 0.30f, 1f);
        bank[POTION] = gen(300, 700, 0.25f, 0, 0.1f, 0.35f, 1f);
        bank[BOSS] = gen(90, 50, 0.60f, 2, 0.2f, 0.50f, 1f);
        bank[DEATH] = gen(400, 40, 0.90f, 2, 0.3f, 0.50f, 1f);
        bank[STAIRS] = gen(200, 800, 0.50f, 0, 0.2f, 0.35f, 1f);
        bank[CLICK] = gen(700, 700, 0.04f, 0, 0, 0.25f, 1f);
        bank[SHOOT] = gen(1200, 500, 0.10f, 0, 0.5f, 0.25f, 2f);
    }

    private short[] gen(float f0, float f1, float dur, int wave, float noise, float vol, float decay) {
        int n = (int) (dur * RATE);
        short[] s = new short[n];
        double ph = 0;
        Random r = new Random(n * 7L + (long) f0);
        for (int i = 0; i < n; i++) {
            float t = i / (float) n;
            float f = f0 + (f1 - f0) * t;
            ph += f / RATE;
            double fr = ph - Math.floor(ph);
            double w;
            if (wave == 0) w = Math.sin(2 * Math.PI * ph);
            else if (wave == 1) w = fr < 0.5 ? 1 : -1;
            else w = 2 * fr - 1;
            float env = (float) Math.pow(1 - t, decay) * Math.min(1f, i / 40f);
            float v = (float) (w * (1 - noise) + (r.nextFloat() * 2 - 1) * noise);
            s[i] = (short) (v * env * vol * 32767f);
        }
        return s;
    }

    private short[] concat(short[]... parts) {
        int total = 0;
        for (short[] p : parts) total += p.length;
        short[] out = new short[total];
        int pos = 0;
        for (short[] p : parts) {
            System.arraycopy(p, 0, out, pos, p.length);
            pos += p.length;
        }
        return out;
    }
}
