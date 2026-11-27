package com.runwalk.timer;

import java.util.Locale;

/**
 * Run/walk interval timing with no Android dependencies, so it can be tested on a plain JVM.
 * All times are milliseconds on a monotonic clock (SystemClock.elapsedRealtime on Android).
 *
 * Optional extras: a time goal (the workout ends by itself once that much active time has
 * passed) and a fuel reminder every N minutes of active time.
 */
public final class IntervalEngine {
    public static final int IDLE = 0, READY = 1, RUN = 2, WALK = 3;
    public static final int EV_NONE = 0, EV_PIP = 1, EV_RUN = 2, EV_WALK = 3, EV_FUEL = 4, EV_DONE = 5;

    /** A fuel cue waits until it is clear of the switch cues by this much. */
    private static final long FUEL_CLEAR_BEFORE_MS = 4_000, FUEL_CLEAR_AFTER_MS = 2_500;
    private static final long FUEL_SHOWN_MS = 60_000;

    private final long readyMs, runMs, walkMs, goalMs, fuelEveryMs;
    private int phase = IDLE;
    private int round;              // number of run intervals started
    private long phaseStart;        // when the current phase began
    private long phaseEnd;          // when the current phase ends (valid while not paused)
    private boolean paused;
    private long pausedRemaining;   // time left in the phase at the moment of pausing
    private long pauseStart;
    private long activeStart = -1;  // when the first run began; -1 until then
    private long pausedTotal;       // paused time after activeStart, excluded from the total
    private int lastPip;            // last countdown second we beeped for
    private long nextFuelMs;        // active time at which the next fuel cue is due
    private long lastFuelAt = -1;
    private boolean finished;       // the time goal was reached

    public IntervalEngine(long readyMs, long runMs, long walkMs) {
        this(readyMs, runMs, walkMs, 0, 0);
    }

    /** goalMs and fuelEveryMs: 0 for none. */
    public IntervalEngine(long readyMs, long runMs, long walkMs, long goalMs, long fuelEveryMs) {
        this.readyMs = readyMs;
        this.runMs = runMs;
        this.walkMs = walkMs;
        this.goalMs = goalMs;
        this.fuelEveryMs = fuelEveryMs;
    }

    public void start(long now) {
        phase = READY;
        round = 0;
        paused = false;
        finished = false;
        activeStart = -1;
        pausedTotal = 0;
        phaseStart = now;
        phaseEnd = now + readyMs;
        lastPip = 4;
        nextFuelMs = fuelEveryMs;
        lastFuelAt = -1;
    }

    /** Moves the clock to {@code now}; returns the cue to play, if any. Call several times a second. */
    public int tick(long now) {
        if (phase == IDLE || paused) return EV_NONE;
        if (goalMs > 0 && activeStart >= 0 && now >= goalEnd()) {
            phase = IDLE;
            finished = true;
            return EV_DONE;
        }
        if (now >= phaseEnd) {
            // Normally one step; loops only if the clock jumped past whole phases.
            while (now >= phaseEnd) {
                long end = phaseEnd;
                phaseStart = end;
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
        long boundary = nextBoundary();
        int secondsLeft = (int) ((boundary - now + 999) / 1000);
        if (secondsLeft <= 3 && secondsLeft < lastPip) {
            lastPip = secondsLeft;
            return EV_PIP;
        }
        if (fuelEveryMs > 0 && activeStart >= 0 && activeMs(now) >= nextFuelMs
                && boundary - now > FUEL_CLEAR_BEFORE_MS && now - phaseStart >= FUEL_CLEAR_AFTER_MS) {
            nextFuelMs += fuelEveryMs;
            lastFuelAt = now;
            return EV_FUEL;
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
        phaseStart += now - pauseStart;
        if (activeStart >= 0) pausedTotal += now - pauseStart;
    }

    public void stop() {
        phase = IDLE;
        paused = false;
    }

    public int phase() { return phase; }
    public int round() { return round; }
    public boolean isPaused() { return paused; }
    public boolean isFinished() { return finished; }
    public long runMs() { return runMs; }
    public long walkMs() { return walkMs; }
    public long goalMs() { return goalMs; }

    /** Time to the next cue boundary: the end of this phase, or the goal if that comes first. */
    public long remainingMs(long now) {
        if (phase == IDLE) return 0;
        long phaseLeft = paused ? pausedRemaining : Math.max(0, phaseEnd - now);
        long goalLeft = goalRemainingMs(now);
        return goalLeft >= 0 ? Math.min(phaseLeft, goalLeft) : phaseLeft;
    }

    /** Active time left until the goal, or -1 when there is no goal or the run has not begun. */
    public long goalRemainingMs(long now) {
        if (goalMs <= 0 || activeStart < 0) return -1;
        return Math.max(0, goalMs - activeMs(now));
    }

    /** True when the workout ends (goal reached) before this phase would. */
    public boolean endsThisPhase(long now) {
        long goalLeft = goalRemainingMs(now);
        if (goalLeft < 0) return false;
        long phaseLeft = paused ? pausedRemaining : Math.max(0, phaseEnd - now);
        return goalLeft <= phaseLeft;
    }

    /** True for a minute after a fuel cue, so the screen can say so. */
    public boolean fuelRecent(long now) {
        return lastFuelAt >= 0 && now - lastFuelAt < FUEL_SHOWN_MS;
    }

    /** Time since the first run started, not counting pauses. */
    public long activeMs(long now) {
        if (activeStart < 0) return 0;
        long end = paused ? pauseStart : now;
        return Math.max(0, end - activeStart - pausedTotal);
    }

    private long goalEnd() {
        return activeStart + pausedTotal + goalMs;
    }

    private long nextBoundary() {
        if (goalMs > 0 && activeStart >= 0) return Math.min(phaseEnd, goalEnd());
        return phaseEnd;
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
