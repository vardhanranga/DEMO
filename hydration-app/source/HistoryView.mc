import Toybox.Graphics;
import Toybox.Lang;
import Toybox.WatchUi;

//! Bar chart of the last 7 days with a dotted goal line.
class HistoryView extends WatchUi.View {

    const DAY_LETTERS = ["S", "M", "T", "W", "T", "F", "S"];

    function initialize() {
        View.initialize();
    }

    function onUpdate(dc as Dc) as Void {
        var w = dc.getWidth();
        var h = dc.getHeight();
        var cx = w / 2;

        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_BLACK);
        dc.clear();

        var days = HydroLog.lastDays(7);
        var goal = Hydro.goalMl();

        var maxValue = goal;
        var sum = 0;
        var metCount = 0;
        for (var i = 0; i < days.size(); i++) {
            var total = (days[i] as Array<Number>)[1];
            sum += total;
            if (total >= goal) {
                metCount++;
            }
            if (total > maxValue) {
                maxValue = total;
            }
        }

        // Title, and goal-met count in the sub-screen.
        var sub = HydroUi.subscreen();
        if (sub != null) {
            HydroUi.drawSubscreen(dc, sub, metCount * 100 / 7, metCount.format("%d") + "/7");
            dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
            dc.drawText(sub.x / 2 + 8, sub.y + sub.height / 2, Graphics.FONT_XTINY, "LAST 7 DAYS", HydroUi.CENTER);
        } else {
            dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
            dc.drawText(cx, h * 17 / 100, Graphics.FONT_XTINY, "LAST 7 DAYS", HydroUi.CENTER);
            dc.drawText(cx, h * 28 / 100, Graphics.FONT_XTINY, "Goal met " + metCount.format("%d") + "/7", HydroUi.CENTER);
        }

        // Bars.
        var left = w * 18 / 100;
        var chartW = w * 64 / 100;
        var baseY = h * 75 / 100;
        var chartH = h * 36 / 100;
        var slot = chartW / 7;
        var barW = slot * 6 / 10;

        for (var j = 0; j < days.size(); j++) {
            var day = days[j] as Array<Number>;
            var x = left + j * slot + (slot - barW) / 2;
            var barH = day[1] * chartH / maxValue;
            if (day[1] > 0 && barH < 1) {
                barH = 1;
            }
            if (barH > 0) {
                dc.fillRectangle(x, baseY - barH, barW, barH);
            }
            var dow = day[0];
            var letter = (dow >= 1 && dow <= 7) ? DAY_LETTERS[dow - 1] : "?";
            dc.drawText(x + barW / 2, baseY + 9, Graphics.FONT_XTINY, letter, HydroUi.CENTER);
        }
        dc.drawLine(left, baseY, left + chartW, baseY);

        // Dotted goal line.
        var goalY = baseY - goal * chartH / maxValue;
        for (var dx = left; dx < left + chartW; dx += 4) {
            dc.drawLine(dx, goalY, dx + 2, goalY);
        }

        // 7-day average.
        var avg = sum / 7;
        dc.drawText(cx, h * 91 / 100, Graphics.FONT_XTINY, "avg " + Hydro.formatAmount(avg) + " " + Hydro.unitLabel(), HydroUi.CENTER);
    }
}
