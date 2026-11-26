import com.runwalk.timer.IntervalEngine;

/** Plain-JVM checks for the interval timing. Run by build.sh before packaging. */
public class IntervalEngineTest {
    static int failures;

    static void eq(String what, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            failures++;
            System.out.println("FAIL " + what + ": expected " + expected + " but was " + actual);
        }
    }

    public static void main(String[] args) {
        IntervalEngine e = new IntervalEngine(10_000, 120_000, 60_000);
        e.start(0);
        eq("ready phase", IntervalEngine.READY, e.phase());
        eq("no cue at start", IntervalEngine.EV_NONE, e.tick(0));
        eq("no cue at 6.9s", IntervalEngine.EV_NONE, e.tick(6_900));
        eq("pip at 3s left", IntervalEngine.EV_PIP, e.tick(7_000));
        eq("pip only once per second", IntervalEngine.EV_NONE, e.tick(7_500));
        eq("pip at 2s left", IntervalEngine.EV_PIP, e.tick(8_000));
        eq("pip at 1s left", IntervalEngine.EV_PIP, e.tick(9_000));
        eq("run starts at 10s", IntervalEngine.EV_RUN, e.tick(10_000));
        eq("round 1", 1, e.round());
        eq("2:00 left", "2:00", IntervalEngine.countdown(e.remainingMs(10_000)));
        eq("1:59 left after 1s", "1:59", IntervalEngine.countdown(e.remainingMs(11_000)));
        eq("total starts at run", 0L, e.activeMs(10_000));

        eq("pip before walk", IntervalEngine.EV_PIP, e.tick(127_000));
        eq("walk at 2:00", IntervalEngine.EV_WALK, e.tick(130_050));
        eq("walk keeps exact schedule", 60_000L, e.remainingMs(130_000));
        eq("run again after 1:00", IntervalEngine.EV_RUN, e.tick(190_000));
        eq("round 2", 2, e.round());
        eq("total 3:00", "3:00", IntervalEngine.clock(e.activeMs(190_000)));

        // Pause in the middle of round 2's run for five minutes.
        e.pause(200_000);
        eq("paused", true, e.isPaused());
        eq("no cues while paused", IntervalEngine.EV_NONE, e.tick(400_000));
        eq("remaining frozen", 110_000L, e.remainingMs(450_000));
        eq("total frozen", 190_000L, e.activeMs(450_000));
        e.resume(500_000);
        eq("remaining after resume", 110_000L, e.remainingMs(500_000));
        eq("pause not counted", 190_000L, e.activeMs(500_000));
        eq("walk after resumed run", IntervalEngine.EV_WALK, e.tick(610_000));

        // Clock jumps ahead: walk ends 670s, then run 670-790, walk 790-850, run 850-970.
        eq("catch-up lands on run", IntervalEngine.EV_RUN, e.tick(900_000));
        eq("catch-up counts rounds", 4, e.round());

        // Pausing during the ready countdown must not shift the total.
        IntervalEngine r = new IntervalEngine(10_000, 120_000, 60_000);
        r.start(0);
        r.pause(5_000);
        r.resume(65_000);
        eq("ready resumes", IntervalEngine.EV_RUN, r.tick(70_000));
        eq("total after ready pause", 1_000L, r.activeMs(71_000));

        eq("format hours", "1:02:03", IntervalEngine.clock(3_723_000));
        eq("countdown rounds up", "0:01", IntervalEngine.countdown(1));
        eq("countdown zero", "0:00", IntervalEngine.countdown(0));

        if (failures > 0) {
            System.out.println(failures + " check(s) failed");
            System.exit(1);
        }
        System.out.println("IntervalEngine: all checks passed");
    }
}
