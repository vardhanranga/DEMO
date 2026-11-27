package com.runwalk.timer;

/** Sanity checks on the plan copied from ClickUp. Run by build.sh before packaging. */
public class PlanTest {
    public static void main(String[] args) {
        int failures = 0;
        String prev = "";
        for (Plan.Session s : Plan.SESSIONS) {
            String why = null;
            if (s.date.compareTo(prev) <= 0) why = "dates must be unique and in order";
            else if (s.walkMin != 1 || s.runMin < 3 || s.runMin > 8) why = "unexpected run/walk " + s.runMin + "/" + s.walkMin;
            else if (s.title.contains("Easy run") && s.goalMin != Integer.parseInt(s.title.replaceAll(".*Easy run (\\d+) min.*", "$1"))) why = "easy-run goal does not match title";
            else if (s.title.contains(" km") && s.goalMin != 0) why = "distance runs have no time goal";
            else if (s.fuel != (s.note.contains("minute 45") || s.note.contains("every ~45 min"))) why = "fuel flag does not match the note";
            if (why != null) {
                failures++;
                System.out.println("FAIL " + s.date + " " + s.title + ": " + why);
            }
            prev = s.date;
        }
        Plan.Session first = Plan.SESSIONS[0], last = Plan.SESSIONS[Plan.SESSIONS.length - 1];
        if (Plan.SESSIONS.length != 38) { failures++; System.out.println("FAIL expected 38 sessions, got " + Plan.SESSIONS.length); }
        if (!first.date.equals("2026-12-01") || !first.title.equals("W3 · Easy run 30 min")) { failures++; System.out.println("FAIL first session " + first.date + " " + first.title); }
        if (!last.date.equals("2027-02-21") || !last.title.startsWith("Race day")) { failures++; System.out.println("FAIL last session " + last.date + " " + last.title); }
        if (failures > 0) System.exit(1);
        System.out.println("Plan: " + Plan.SESSIONS.length + " sessions, " + first.date + " to " + last.date + ", all checks passed");
    }
}
