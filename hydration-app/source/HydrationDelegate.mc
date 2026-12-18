import Toybox.Attention;
import Toybox.Lang;
import Toybox.System;
import Toybox.WatchUi;

//! Buttons on the main screen.
//!   GPS (START)  log a drink of the current size
//!   UP / DOWN    bigger / smaller drink size
//!   Hold UP      menu
//!   BACK         exit
class HydrationDelegate extends WatchUi.BehaviorDelegate {

    private var _view as HydrationView;

    function initialize(view as HydrationView) {
        BehaviorDelegate.initialize();
        _view = view;
    }

    function onSelect() as Boolean {
        var goal = Hydro.goalMl();
        var before = Hydro.todayTotal();
        var ml = HydroLog.servingMl();
        var after = HydroLog.add(ml);

        if (before < goal && after >= goal) {
            vibrate([new Attention.VibeProfile(100, 300), new Attention.VibeProfile(0, 150), new Attention.VibeProfile(100, 300)]);
            _view.flash("GOAL MET!");
        } else {
            vibrate([new Attention.VibeProfile(50, 120)]);
            _view.flash("Added " + Hydro.formatAmount(ml));
        }
        return true;
    }

    function onPreviousPage() as Boolean {
        HydroLog.stepServing(1);
        WatchUi.requestUpdate();
        return true;
    }

    function onNextPage() as Boolean {
        HydroLog.stepServing(-1);
        WatchUi.requestUpdate();
        return true;
    }

    function onMenu() as Boolean {
        var menu = HydrationMenu.build();
        WatchUi.pushView(menu, new HydrationMenuDelegate(menu, _view), WatchUi.SLIDE_UP);
        return true;
    }

    private function vibrate(pattern as Array<Attention.VibeProfile>) as Void {
        if ((Attention has :vibrate) && System.getDeviceSettings().vibrateOn) {
            Attention.vibrate(pattern);
        }
    }
}
