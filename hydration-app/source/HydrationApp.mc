import Toybox.Application;
import Toybox.Lang;
import Toybox.WatchUi;

//! Hydration logger for Garmin Instinct 3 Solar.
//! Runs as a widget: a glance in the glance loop, a full screen view when opened.
(:glance)
class HydrationApp extends Application.AppBase {

    function initialize() {
        AppBase.initialize();
    }

    function onStart(state as Dictionary?) as Void {
    }

    function onStop(state as Dictionary?) as Void {
    }

    // Only called in the full app, never in the glance, so non-glance classes are fine here.
    (:typecheck(disableGlanceCheck))
    function getInitialView() as [Views] or [Views, InputDelegates] {
        var view = new HydrationView();
        return [view, new HydrationDelegate(view)];
    }

    function getGlanceView() as [GlanceView] or [GlanceView, GlanceViewDelegate] or Null {
        return [new HydrationGlanceView()];
    }
}
