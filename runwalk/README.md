# Run Walk

A tiny Android interval timer for run/walk training, for example **W2 long run: 5 km, run 2 min / walk 1 min**.
It beeps and buzzes at every switch (no voice), so you never have to look at a clock.

- **Knows the half-marathon plan** (ClickUp list "Half Marathon Training (Feb 21)", weeks 3–14 + race day,
  copied into `src/com/runwalk/timer/Plan.java`). It opens on today's session (or the next one) with the right
  run/walk ratio; ‹ › pick another session, or "Free run" for your own settings.
  - Easy runs stop by themselves at the planned time (e.g. 30:00) with the finish chime.
  - Long runs and race day run until you tap **End** (distance-based; the app has no GPS).
  - Fuel reminder chime every 45 min on the long runs whose notes call for it, and on race day.
  - Speed sessions and the 5K time trial are not included: they're Nike Run Club guided runs.
- Run/walk can still be changed in 30-second steps (kept for free runs; for a plan session it applies to that workout).
- 10-second "get ready" countdown, then it repeats run → walk until you tap **End**.
- Screen turns **green while running** and **red while walking**, with a big countdown plus
  **elapsed time** (pauses not counted) and the current round.
- Three short pips in the last 3 seconds of every interval, then a rising chime + two long buzzes (run)
  or a falling chime + three short buzzes (walk).
- **Controls lock** (padlock between Pause and End): hides Pause/End on screen and in the notification;
  press and hold the bar for about a second to unlock. It switches off by itself when the workout ends.
- Keeps working with the screen off and the phone in your pocket (foreground service + wake lock).
  Pause / End from the notification too.
- Music keeps playing; it just dips while a cue plays. Cues use the **media volume**.

Install: copy `dist/RunWalk.apk` to the phone, open it, and allow "install unknown apps" when asked.
Android 8.0 or newer.

## Build

`./build.sh` builds `dist/RunWalk.apk` with only a JDK (17+), python3, curl and zip; no Android SDK.
It downloads the Android 14 framework jar, `dx` and `apksig` from Maven Central, runs the timing tests,
compiles, dexes, compiles the manifest and resources to binary XML + `resources.arsc` (`tools/res.py`) and signs with `keys/runwalk.p12`
(created on first build, not committed). An update installs over the old app only if it is signed with the same key.

The launcher icon (green/red run-walk ring around a runner) is drawn by `tools/make_icon.py` (needs Pillow);
its PNGs in `res/drawable-xxxhdpi/` are committed, so normal builds don't need it.
