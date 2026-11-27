# Run Walk

A tiny Android interval timer for run/walk training, for example **W2 long run: 5 km, run 2 min / walk 1 min**.
It beeps, buzzes and says "Run" or "Walk" at every switch, so you never have to look at a clock.

- Defaults to **run 2:00 / walk 1:00**; change either in 30-second steps (settings are remembered).
- 10-second "get ready" countdown, then it repeats run → walk until you tap **End**.
- Screen turns **green while running** and **red while walking**, with a big countdown plus
  **elapsed time** (pauses not counted) and the current round.
- Three short pips in the last 3 seconds of every interval, then a rising chime (run) or falling chime (walk),
  a vibration pattern, and a spoken cue ("Run. Round 4" / "Walk").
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
