# Hydration — water logger for Garmin Instinct 3 Solar

A small Connect IQ app for logging the water you drink. It shows up in the
glance list, so it is one button press away from the watch face, and it uses the
Instinct's round sub-screen as a progress ring.

It compiles cleanly with Garmin's Connect IQ SDK 9.3.1 at the strictest
type-check level. It works on every model that shares the `instinct3solar45mm`
device ID: Instinct 3 Solar and Solar Tactical, 45mm and 50mm.

![Main screen and history](mockup.png)

*(Mockup drawn with the watch's screen shape and font sizes. The real screen may differ slightly.)*

## Using it

**Glance:** scroll UP/DOWN from the watch face to the *Hydration* glance. It
shows today's percentage, `total / goal` and a progress bar. Press **GPS** to open
the app. You can also open it from the app list (GPS button from the watch face).

**Main screen**

| Button | Action |
|---|---|
| **GPS** (top right) | Log a drink of the size shown at the bottom (e.g. `+250 ml`) |
| **UP** | Bigger drink size |
| **DOWN** | Smaller drink size |
| **Hold UP** (MENU) | Menu |
| **SET / BACK** (bottom right) | Exit |

The watch vibrates when a drink is logged, and gives a longer vibration when you reach your goal.

**Menu (hold UP)**

- **Undo last**: removes the most recent drink.
- **Daily goal**: 1500–5000 ml (or 48–160 oz).
- **Units**: millilitres or ounces.
- **Reminder**: hourly drink reminder on or off (on by default).
- **History**: bar chart of the last 7 days with a dotted goal line, your
  7-day average, and how many days you met your goal (in the sub-screen).
- **Reset today**: sets today's total back to 0, after asking you to confirm.

Drink sizes: 100, 150, 200, 250, 330, 500, 750, 1000 ml
(4, 6, 8, 12, 16, 20, 24, 32 oz). The total resets at midnight, and earlier days go into history.

**Hourly reminder**

Once you have opened the app at least once, it checks every hour in the
background, even when the app is closed. You get a *Time for a drink*
notification showing today's total, with a **Log drink** button that adds your
current drink size. The reminder is skipped:

- before 8:00 and from 22:00,
- once you've reached your daily goal,
- if you logged a drink in the last 30 minutes.

The watch vibrates for it the way it does for any notification, so vibration
must be on for notifications in the watch's settings. Do Not Disturb and
sleep mode silence it. The hours count from when you first opened the app, not
from the top of the hour.

Data is stored on the watch only. Connect IQ apps cannot write to Garmin
Connect's own hydration log.

## Quick install (no SDK needed)

A ready-built copy is in [`dist/Hydration.prg`](dist/Hydration.prg). Download it,
then follow [Installing it on the watch](#installing-it-on-the-watch-sideloading) below.

It was built with Garmin's SDK 9.3.1, using a device definition written from
Garmin's published Instinct 3 Solar specs, because the official device file
needs a Garmin login to download. If the watch shows an error icon instead of
opening the app, build it yourself with the steps below. That uses Garmin's
official device file.

## Building it

You need to do this once on your computer (Windows, macOS or Linux).

1. **Install the SDK.** Download the *Connect IQ SDK Manager* from
   <https://developer.garmin.com/connect-iq/sdk/>, sign in with your Garmin
   account, download the latest SDK, and under *Devices* download
   **Instinct 3 Solar 45mm** (and any other model you want to build for).
2. **Install VS Code** and the **Monkey C** extension (by Garmin).
3. In VS Code, open the command palette (Ctrl/Cmd+Shift+P) and run
   **Monkey C: Generate a Developer Key**. This key signs your builds.
4. Open this `hydration-app` folder in VS Code.
5. Run **Monkey C: Build for Device**, pick `instinct3solar45mm`, and choose an
   output folder. You get `hydration-app.prg`.

Command line alternative (with the SDK's `bin` folder on your PATH):

```sh
monkeyc -d instinct3solar45mm -f monkey.jungle -o bin/Hydration.prg -y /path/to/developer_key.der
```

To try it in the simulator first, run **Monkey C: Run** in VS Code (or
`connectiq` and then `monkeydo bin/Hydration.prg instinct3solar45mm`).

### Other watches

The manifest lists `instinct3solar45mm`. In the SDK Manager, that one device
covers the Instinct 3 Solar and Solar Tactical in both 45mm and 50mm. To
build for another watch (an Instinct 3 AMOLED or Instinct 2, say), download it
in the SDK Manager, run **Monkey C: Edit Products** in VS Code and tick it. The
layout is computed from the screen size and fonts, and it also works on watches
without a sub-screen.

The app type is `watch-app` with a glance. That is how current SDKs put an app
in the glance list. The old `widget` type only builds with the 4.x SDK on
newer watches.

## Installing it on the watch (sideloading)

1. Plug the watch into your computer with its USB cable.
2. Open the watch's storage:
   - **Windows:** it shows up in File Explorer.
   - **macOS:** use [OpenMTP](https://openmtp.ganeshrvel.com/) or Android File
     Transfer, since Garmin watches connect over MTP.
3. Copy `Hydration.prg` into the **`GARMIN/APPS`** folder.
4. Eject the watch and unplug it. It installs the app within a few seconds.
5. From the watch face, scroll through the glances. If *Hydration* isn't
   there, scroll to the end of the glance list, choose **Edit** and add it.
   It is also in the app list (press **GPS** from the watch face).

To update, copy a newly built `.prg` over the old one. To remove the app, delete it
from `GARMIN/APPS` (or from the watch's Connect IQ app list).

## Project layout

```
manifest.xml                 app id, type (watch-app with glance), target devices
monkey.jungle                build file
resources/                   app name and launcher icon
source/
  HydrationApp.mc            entry point: main view + glance
  Hydro.mc                   read-only storage helpers (also used by the glance)
  HydroLog.mc                logging, undo, daily rollover, history, settings
  HydrationGlanceView.mc     glance loop row
  HydrationView.mc           main screen + sub-screen ring
  HydrationDelegate.mc       button handling
  HydrationMenu.mc           menu, goal picker, reset confirmation
  HistoryView.mc             7-day bar chart
```
