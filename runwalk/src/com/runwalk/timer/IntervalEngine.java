package com.runwalk.timer;

import java.util.Locale;

/**
 * Run/walk interval timing with no Android dependencies, so it can be tested on a plain JVM.
 * All times are milliseconds on a monotonic clock (SystemClock.elapsedRealtime on Android).
 */
public final class IntervalEngine {
    public static final int IDLE = 0, READY = 1, RUN = 2, WALK = 3;
    public static final int EV_NONE = 0, EV_PIP = 1, EV_RUN = 2, EV_WALK = 3;

    private final long readyMs, runMs, walkMs;
    private int phase = IDLE;
    private int round;              // number of run intervals started
    private long phaseEnd;          // when the current phase ends (valid while not paused)
    private boolean paused;
    private long pausedRemaining;   // time left in the phase at the moment of pausing
    private long pauseStart;
    private long activeStart = -1;  // when the first run began; -1 until then
    private long pausedTotal;       // paused time after activeStart, excluded from the total
    private int lastPip;            // last countdown second we beeped for

    public IntervalEngine(long readyMs, long runMs, long walkMs) {
        this.readyMs = readyMs;
        this.runMs = runMs;
        this.walkMs = walkMs;
    }

    public void start(long now) {
        phase = READY;
        round = 0;
        paused = false;
        activeStart = -1;
        pausedTotal = 0;
        phaseEnd = now + readyMs;
        lastPip = 4;
    }

    /** Moves the clock to {@code now}; returns the cue to play, if any. Call several times a second. */
    public int tick(long now) {
        if (phase == IDLE || paused) return EV_NONE;
        if (now >= phaseEnd) {
            // Normally one step; loops only if the clock jumped past whole phases.
            while (now >= phaseEnd) {
                long end = phaseEnd;
                if (phase == RUN) {
                    phase = WALK;
                    phaseEnd = end + walkMs;
                } else {
                    if (activeStart < 0) activeStart = end;
                    phase = RUN;
                    round++;
                    phaseEnd = end + runMs;
                }
            }
            lastPip = 4;
            return phase == RUN ? EV_RUN : EV_WALK;
        }
        int secondsLeft = (int) ((phaseEnd - now + 999) / 1000);
        if (secondsLeft <= 3 && secondsLeft < lastPip) {
            lastPip = secondsLeft;
            return EV_PIP;
        }
        return EV_NONE;
    }

    public void pause(long now) {
        if (phase == IDLE || paused) return;
        paused = true;
        pausedRemaining = Math.max(0, phaseEnd - now);
        pauseStart = now;
    }

    public void resume(long now) {
        if (phase == IDLE || !paused) return;
        paused = false;
        phaseEnd = now + pausedRemaining;
        if (activeStart >= 0) pausedTotal += now - pauseStart;
    }

    public void stop() {
        phase = IDLE;
        paused = false;
    }

    public int phase() { return phase; }
    public int round() { return round; }
    public boolean isPaused() { return paused; }
    public long runMs() { return runMs; }
    public long walkMs() { return walkMs; }

    public long remainingMs(long now) {
        if (phase == IDLE) return 0;
        return paused ? pausedRemaining : Math.max(0, phaseEnd - now);
    }

    /** Time since the first run started, not counting pauses. */
    public long activeMs(long now) {
        if (activeStart < 0) return 0;
        long end = paused ? pauseStart : now;
        return Math.max(0, end - activeStart - pausedTotal);
    }

    /** Elapsed-time format, rounded down: 0:59, 12:05, 1:02:03. */
    public static String clock(long ms) {
        return format(Math.max(0, ms) / 1000);
    }

    /** Countdown format, rounded up so 0:00 shows only at the very end. */
    public static String countdown(long ms) {
        return format((Math.max(0, ms) + 999) / 1000);
    }

    private static String format(long seconds) {
        long h = seconds / 3600, m = (seconds / 60) % 60, s = seconds % 60;
        return h > 0 ? String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                     : String.format(Locale.US, "%d:%02d", m, s);
    }
}
