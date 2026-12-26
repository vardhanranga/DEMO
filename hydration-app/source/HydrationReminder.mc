import Toybox.Background;
import Toybox.Lang;
import Toybox.Notifications;
import Toybox.System;

//! Background service: wakes every hour and, if a reminder is due, posts a
//! notification. The watch vibrates for it according to its alert settings.
(:background)
class HydrationReminder extends System.ServiceDelegate {

    function initialize() {
        ServiceDelegate.initialize();
    }

    function onTemporalEvent() as Void {
        if (Hydro.shouldRemind()) {
            var unit = Hydro.unitLabel();
            var body = Hydro.formatAmount(Hydro.todayTotal()) + " / "
                + Hydro.formatAmount(Hydro.goalMl()) + " " + unit + " today";
            if (Toybox has :Notifications) {
                Notifications.showNotification("Hydration", "Time for a drink", {
                    :body => body,
                    :actions => [
                        { :label => "Log drink", :data => Hydro.ACTION_LOG }
                    ] as Array<Notifications.Action>,
                    :dismissPrevious => true
                });
            } else {
                Background.requestApplicationWake("Time for a drink");
            }
        }
        Background.exit(null);
    }
}
