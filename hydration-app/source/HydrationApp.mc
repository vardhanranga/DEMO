import Toybox.Application;
import Toybox.Lang;
import Toybox.Notifications;
import Toybox.System;
import Toybox.WatchUi;

//! Hydration logger for Garmin Instinct 3 Solar.
//! A watch app with a glance, plus a background service for the hourly reminder.
//! The app class is loaded in all three modes (app, glance, background).
(:background :glance)
class HydrationApp extends Application.AppBase {

    private var _view as HydrationView or Null;

    function initialize() {
        AppBase.initialize();
        _view = null;
    }

    function onStart(state as Dictionary?) as Void {
    }

    function onStop(state as Dictionary?) as Void {
    }

    // Only called in the full app, never in the glance or background, so other
    // classes are fine here.
    (:typecheck([disableBackgroundCheck, disableGlanceCheck]))
    function getInitialView() as [Views] or [Views, InputDelegates] {
        var view = new HydrationView();
        _view = view;
        HydroLog.syncReminder();
        if (Toybox has :Notifications) {
            // Delivers the reminder's "Log drink" button press, including one
            // that launched the app.
            Notifications.registerForNotificationMessages(method(:onNotification));
        }
        return [view, new HydrationDelegate(view)];
    }

    (:typecheck(disableBackgroundCheck))
    function getGlanceView() as [GlanceView] or [GlanceView, GlanceViewDelegate] or Null {
        return [new HydrationGlanceView()];
    }

    // Only called in the background process.
    (:typecheck(disableGlanceCheck))
    function getServiceDelegate() as [System.ServiceDelegate] {
        return [new HydrationReminder()];
    }

    //! Logs the current drink size when "Log drink" is chosen on a reminder.
    (:typecheck([disableBackgroundCheck, disableGlanceCheck]))
    function onNotification(message as Notifications.NotificationMessage) as Void {
        var action = message.action;
        if (message.type != Notifications.NOTIFICATION_MESSAGE_TYPE_SELECTED) {
            return;
        }
        if (!(action instanceof Number) || action != Hydro.ACTION_LOG) {
            return;
        }
        var ml = HydroLog.servingMl();
        HydroLog.add(ml);
        var view = _view;
        if (view != null) {
            view.flash("Added " + Hydro.formatAmount(ml));
        }
        WatchUi.requestUpdate();
    }
}
