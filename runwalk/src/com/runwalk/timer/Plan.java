package com.runwalk.timer;

/**
 * The run sessions from the ClickUp list "Half Marathon Training (Feb 21)", copied on 2026-11-27
 * (weeks 3-14 and race day). Strength, speed (Nike Run Club guided runs) and the 5K time trial
 * are left out: this app only runs plain run/walk intervals. Edit here if the plan changes.
 */
final class Plan {
    static final class Session {
        final String date;      // yyyy-MM-dd, the day it is planned for
        final String title;
        final int runMin, walkMin;
        final int goalMin;      // easy runs stop by themselves after this; 0 = distance-based
        final boolean fuel;     // fuel reminder every 45 min
        final String tag;       // "easy week", "taper", ... or ""
        final String note;      // the coaching note from the task

        Session(String date, String title, int runMin, int walkMin, int goalMin, boolean fuel, String tag, String note) {
            this.date = date;
            this.title = title;
            this.runMin = runMin;
            this.walkMin = walkMin;
            this.goalMin = goalMin;
            this.fuel = fuel;
            this.tag = tag;
            this.note = note;
        }
    }

    static final long FUEL_EVERY_MS = 45 * 60_000L;

    private static Session s(String date, String title, int run, int walk, int goalMin, boolean fuel, String tag, String note) {
        return new Session(date, title, run, walk, goalMin, fuel, tag, note);
    }

    static final Session[] SESSIONS = {
        s("2026-12-01", "W3 · Easy run 30 min", 3, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-03", "W3 · Easy run 30 min", 3, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-05", "W3 · Easy run 25 min", 3, 1, 25, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-06", "W3 · Long run 6 km", 3, 1, 0, false, "",
                "Run 3 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed."),
        s("2026-12-08", "W4 · Easy run 25 min", 3, 1, 25, false, "easy week",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-10", "W4 · Easy run 25 min", 3, 1, 25, false, "easy week",
                "Easy week — keep it relaxed. Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-12", "W4 · Easy run 20 min", 3, 1, 20, false, "easy week",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-13", "W4 · Long run 5 km", 3, 1, 0, false, "easy week",
                "Run 3 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed."),
        s("2026-12-15", "W5 · Easy run 35 min", 4, 1, 35, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-19", "W5 · Easy run 25 min", 4, 1, 25, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-20", "W5 · Long run 7 km", 4, 1, 0, false, "",
                "Run 4 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed."),
        s("2026-12-22", "W6 · Easy run 35 min", 5, 1, 35, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-26", "W6 · Easy run 25 min", 5, 1, 25, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2026-12-27", "W6 · Long run 8 km", 5, 1, 0, false, "",
                "Run 5 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed."),
        s("2026-12-29", "W7 · Easy run 40 min", 6, 1, 40, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-02", "W7 · Easy run 30 min", 6, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-03", "W7 · Long run 10 km", 6, 1, 0, true, "",
                "Run 6 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed. Carry water; practise eating a banana or gel around minute 45 — whatever you'll use on race day."),
        s("2027-01-05", "W8 · Easy run 30 min", 7, 1, 30, false, "easy week",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-09", "W8 · Easy run 25 min", 7, 1, 25, false, "easy week",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-10", "W8 · Long run 8 km", 7, 1, 0, false, "easy week",
                "Run 7 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed."),
        s("2027-01-12", "W9 · Easy run 40 min", 8, 1, 40, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-16", "W9 · Easy run 30 min", 8, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-17", "W9 · Long run 12 km", 8, 1, 0, true, "",
                "Run 8 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed. Carry water; practise eating a banana or gel around minute 45 — whatever you'll use on race day."),
        s("2027-01-19", "W10 · Easy run 45 min", 8, 1, 45, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-23", "W10 · Easy run 30 min", 8, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-24", "W10 · Long run 14 km", 8, 1, 0, true, "",
                "Run 8 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed. Carry water; practise eating a banana or gel around minute 45 — whatever you'll use on race day."),
        s("2027-01-26", "W11 · Easy run 45 min", 8, 1, 45, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-30", "W11 · Easy run 30 min", 8, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-01-31", "W11 · Long run 16 km", 8, 1, 0, true, "",
                "Run 8 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed. Carry water; practise eating a banana or gel around minute 45 — whatever you'll use on race day."),
        s("2027-02-02", "W12 · Easy run 45 min", 8, 1, 45, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-02-06", "W12 · Easy run 30 min", 8, 1, 30, false, "",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-02-07", "W12 · Long run 18 km", 8, 1, 0, true, "peak",
                "Run 8 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed. Carry water; practise eating a banana or gel around minute 45 — whatever you'll use on race day. This is your peak run. If you've missed sessions or feel beat up, stop at 16 km — that's enough."),
        s("2027-02-09", "W13 · Easy run 35 min", 8, 1, 35, false, "taper",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-02-13", "W13 · Easy run 20 min", 8, 1, 20, false, "taper",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-02-14", "W13 · Long run 10 km", 8, 1, 0, true, "taper",
                "Run 8 min / walk 1 min at easy, talk-test pace. Start slower than feels natural and finish a little quicker. Distance matters, not speed. Carry water; practise eating a banana or gel around minute 45 — whatever you'll use on race day."),
        s("2027-02-16", "W14 · Easy run 25 min", 8, 1, 25, false, "race week",
                "Easy, talk-test pace (4–5/10 effort — you can speak full sentences). Slower is fine."),
        s("2027-02-20", "W14 · Shakeout 15 min", 8, 1, 15, false, "race week",
                "Very easy 15 min. Lay out kit, bib, shoes, fuel. Eat a normal carb-rich dinner, sleep early."),
        s("2027-02-21", "Race day · 21.1 km", 8, 1, 0, true, "race day",
                "Run 8 min / walk 1 min from the start — don't skip early walk breaks even if you feel great. Start slower than goal pace. Drink at aid stations; take fuel every ~45 min. Finish strong."),
    };

    private Plan() {
    }
}
