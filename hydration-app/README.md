# Hydration — water logger for Garmin Instinct 3 Solar

A small Connect IQ widget for logging the water you drink. It lives in the glance
loop, so it is one button press away from the watch face, and it uses the
Instinct's round sub-screen as a progress ring.

![Main screen and history](mockup.png)

*(Mockup: the real fonts on the watch look a little different.)*

## Using it

**Glance loop:** scroll UP/DOWN from the watch face to the *Hydration* glance. It
shows today's percentage, `total / goal` and a progress bar. Press **GPS** to open it.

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
- **History**: bar chart of the last 7 days with a dotted goal line, your
  7-day average, and how many days you met your goal (in the sub-screen).
- **Reset today**: sets today's total back to 0, after asking you to confirm.

Drink sizes: 100, 150, 200, 250, 330, 500, 750, 1000 ml
(4, 6, 8, 12, 16, 20, 24, 32 oz). The total resets at midnight, and earlier days go into history.

Data is stored on the watch only. Connect IQ apps cannot write to Garmin
Connect's own hydration log.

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

### Other watch sizes

The manifest lists `instinct3solar45mm`. If your Instinct 3 is a different
size or edition, run **Monkey C: Edit Products** in VS Code and tick your
model (download it in the SDK Manager first). The layout adapts to screen size
and works on watches without a sub-screen too.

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

To update, copy a newly built `.prg` over the old one. To remove the app, delete it
from `GARMIN/APPS` (or from the watch's Connect IQ app list).

## Project layout

```
manifest.xml                 app id, type (widget), target devices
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
