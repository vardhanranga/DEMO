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

        // Time goal: W3 easy run, run 3 / walk 1 for 10 min. Run 10-190s, walk 190-250, run 250-430,
        // walk 430-490, run 490-670 is cut short at 610s (10 min after the first run began).
        IntervalEngine g = new IntervalEngine(10_000, 180_000, 60_000, 600_000, 0);
        g.start(0);
        eq("goal: run starts", IntervalEngine.EV_RUN, g.tick(10_000));
        eq("goal: walk", IntervalEngine.EV_WALK, g.tick(190_000));
        eq("goal: walk is not the last phase", false, g.endsThisPhase(200_000));
        eq("goal: last run", IntervalEngine.EV_RUN, g.tick(490_000));
        eq("goal: countdown shows time to goal", "0:10", IntervalEngine.countdown(g.remainingMs(600_000)));
        eq("goal: ends this phase", true, g.endsThisPhase(600_000));
        eq("goal: pip before finish", IntervalEngine.EV_PIP, g.tick(607_000));
        eq("goal: done at 10:00", IntervalEngine.EV_DONE, g.tick(610_000));
        eq("goal: finished", true, g.isFinished());
        eq("goal: idle after", IntervalEngine.IDLE, g.phase());

        // A pause pushes the goal back.
        IntervalEngine gp = new IntervalEngine(10_000, 180_000, 60_000, 600_000, 0);
        gp.start(0);
        gp.tick(10_000);
        gp.pause(100_000);
        gp.resume(160_000);
        eq("goal+pause: not done at old end", IntervalEngine.EV_WALK, gp.tick(250_000));
        eq("goal+pause: remaining", 360_000L, gp.goalRemainingMs(310_000)); // 240s active by 310s
        eq("goal+pause: done 60s later", IntervalEngine.EV_DONE, gp.tick(670_000));

        // Fuel every 45 min on run 8 / walk 1. Active 2700s lands exactly on a run start
        // (clock 2710s), so the fuel cue waits 2.5s to stay clear of the run chime.
        IntervalEngine f = new IntervalEngine(10_000, 480_000, 60_000, 0, 2_700_000);
        f.start(0);
        f.tick(10_000);
        eq("fuel: switch first", IntervalEngine.EV_RUN, f.tick(2_710_000));
        eq("fuel: round 6", 6, f.round());
        eq("fuel: held after switch", IntervalEngine.EV_NONE, f.tick(2_711_000));
        eq("fuel: fires", IntervalEngine.EV_FUEL, f.tick(2_712_600));
        eq("fuel: shown", true, f.fuelRecent(2_750_000));
        eq("fuel: once", IntervalEngine.EV_NONE, f.tick(2_713_000));
        eq("fuel: hidden after a minute", false, f.fuelRecent(2_780_000));
        // 90 min (active 5400s, clock 5410s) is again a run start on a 9-min cycle: held 2.5s again.
        eq("fuel: 90 min is a switch too", IntervalEngine.EV_RUN, f.tick(5_410_000));
        eq("fuel: second", IntervalEngine.EV_FUEL, f.tick(5_412_600));

        // Not within 4s of a switch: active 2700s is 2s before a walk (run 2:00 / walk 1:00 cycle).
        IntervalEngine f2 = new IntervalEngine(10_000, 120_000, 60_000, 0, 118_000);
        f2.start(0);
        f2.tick(10_000);
        eq("fuel near switch: pips win", IntervalEngine.EV_PIP, f2.tick(128_000));
        eq("fuel near switch: held", IntervalEngine.EV_PIP, f2.tick(129_000));
        eq("fuel near switch: walk", IntervalEngine.EV_WALK, f2.tick(130_000));
        eq("fuel near switch: after walk chime", IntervalEngine.EV_FUEL, f2.tick(132_600));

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
