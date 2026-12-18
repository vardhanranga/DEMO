import Toybox.Graphics;
import Toybox.Lang;
import Toybox.Timer;
import Toybox.WatchUi;

//! Drawing helpers shared by the main and history screens.
module HydroUi {

    const CENTER = Graphics.TEXT_JUSTIFY_CENTER | Graphics.TEXT_JUSTIFY_VCENTER;

    //! The Instinct's round sub-screen, or null on watches without one.
    function subscreen() as Graphics.BoundingBox or Null {
        if (WatchUi has :getSubscreen) {
            return WatchUi.getSubscreen();
        }
        return null;
    }

    //! Draws a progress ring and a short label inside the sub-screen.
    function drawSubscreen(dc as Dc, sub as Graphics.BoundingBox, pct as Number, label as String) as Void {
        var cx = sub.x + sub.width / 2;
        var cy = sub.y + sub.height / 2;
        var r = (sub.width < sub.height ? sub.width : sub.height) / 2 - 5;

        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
        dc.setPenWidth(1);
        dc.drawCircle(cx, cy, r);
        if (pct > 0) {
            dc.setPenWidth(5);
            if (pct >= 100) {
                dc.drawCircle(cx, cy, r);
            } else {
                var end = 90 - 360 * pct / 100;
                if (end < 0) {
                    end += 360;
                }
                dc.drawArc(cx, cy, r, Graphics.ARC_CLOCKWISE, 90, end);
            }
            dc.setPenWidth(1);
        }
        dc.drawText(cx, cy, Graphics.FONT_XTINY, label, CENTER);
    }
}

//! Main screen: today's total, goal, progress bar and the current drink size.
class HydrationView extends WatchUi.View {

    private var _flash as String or Null;
    private var _timer as Timer.Timer or Null;

    function initialize() {
        View.initialize();
        _flash = null;
        _timer = null;
    }

    function onShow() as Void {
        HydroLog.rollover();
    }

    function onHide() as Void {
        var timer = _timer;
        if (timer != null) {
            timer.stop();
        }
        _flash = null;
    }

    //! Shows a short message in place of the drink size for 1.5 seconds.
    function flash(message as String) as Void {
        _flash = message;
        var timer = _timer;
        if (timer == null) {
            timer = new Timer.Timer();
            _timer = timer;
        }
        timer.stop();
        timer.start(method(:clearFlash), 1500, false);
        WatchUi.requestUpdate();
    }

    function clearFlash() as Void {
        _flash = null;
        WatchUi.requestUpdate();
    }

    function onUpdate(dc as Dc) as Void {
        HydroLog.rollover();

        var w = dc.getWidth();
        var h = dc.getHeight();
        var cx = w / 2;

        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_BLACK);
        dc.clear();

        var total = Hydro.todayTotal();
        var goal = Hydro.goalMl();
        var pct = Hydro.percent(total, goal);
        var unit = Hydro.unitLabel();

        // Title (left of the sub-screen on Instinct) and percentage.
        var sub = HydroUi.subscreen();
        if (sub != null) {
            HydroUi.drawSubscreen(dc, sub, pct, pct.format("%d") + "%");
            dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
            dc.drawText(sub.x / 2 + 8, sub.y + sub.height / 2, Graphics.FONT_XTINY, "HYDRATION", HydroUi.CENTER);
        } else {
            dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
            dc.drawText(cx, h * 17 / 100, Graphics.FONT_XTINY, "HYDRATION", HydroUi.CENTER);
            dc.drawText(cx, h * 28 / 100, Graphics.FONT_XTINY, pct.format("%d") + "%", HydroUi.CENTER);
        }

        // Today's total and the goal.
        dc.drawText(cx, h * 48 / 100, Graphics.FONT_NUMBER_MEDIUM, Hydro.formatAmount(total), HydroUi.CENTER);
        dc.drawText(cx, h * 63 / 100, Graphics.FONT_XTINY, "of " + Hydro.formatAmount(goal) + " " + unit, HydroUi.CENTER);

        // Progress bar.
        var barX = w * 20 / 100;
        var barW = w * 60 / 100;
        var barY = h * 70 / 100;
        var barH = 8;
        dc.drawRectangle(barX, barY, barW, barH);
        var fillW = (barW - 4) * (pct > 100 ? 100 : pct) / 100;
        if (fillW > 0) {
            dc.fillRectangle(barX + 2, barY + 2, fillW, barH - 4);
        }

        // Drink size (UP/DOWN to change), or a short confirmation message.
        var lineY = h * 84 / 100;
        var message = _flash;
        if (message != null) {
            dc.drawText(cx, lineY, Graphics.FONT_SMALL, message, HydroUi.CENTER);
        } else {
            var serving = "+" + Hydro.formatAmount(HydroLog.servingMl()) + " " + unit;
            dc.drawText(cx, lineY, Graphics.FONT_SMALL, serving, HydroUi.CENTER);
            // Small up/down arrows hint that UP/DOWN change the size.
            var ax = cx - dc.getTextWidthInPixels(serving, Graphics.FONT_SMALL) / 2 - 9;
            dc.fillPolygon([[ax, lineY - 8], [ax - 4, lineY - 3], [ax + 4, lineY - 3]]);
            dc.fillPolygon([[ax, lineY + 8], [ax - 4, lineY + 3], [ax + 4, lineY + 3]]);
        }
    }
}
