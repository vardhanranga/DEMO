import Toybox.Graphics;
import Toybox.Lang;
import Toybox.WatchUi;

//! The row shown in the glance loop: "HYDRATION 48%", "1200 / 2500 ml" and a bar.
(:glance)
class HydrationGlanceView extends WatchUi.GlanceView {

    function initialize() {
        GlanceView.initialize();
    }

    function onUpdate(dc as Dc) as Void {
        var total = Hydro.todayTotal();
        var goal = Hydro.goalMl();
        var pct = Hydro.percent(total, goal);
        var w = dc.getWidth();
        var h = dc.getHeight();

        var titleFont = Graphics.FONT_XTINY;
        var valueFont = Graphics.FONT_TINY;
        var titleH = dc.getFontHeight(titleFont);
        var valueH = dc.getFontHeight(valueFont);
        var barH = 4;
        var gap = 2;

        var y = (h - (titleH + valueH + gap + barH)) / 2;
        if (y < 0) {
            y = 0;
        }

        dc.setColor(Graphics.COLOR_WHITE, Graphics.COLOR_TRANSPARENT);
        dc.drawText(0, y, titleFont, "HYDRATION " + pct.format("%d") + "%", Graphics.TEXT_JUSTIFY_LEFT);
        y += titleH;

        var value = Hydro.formatAmount(total) + " / " + Hydro.formatAmount(goal) + " " + Hydro.unitLabel();
        dc.drawText(0, y, valueFont, value, Graphics.TEXT_JUSTIFY_LEFT);
        y += valueH + gap;

        if (y + barH <= h) {
            var barW = w * 9 / 10;
            dc.drawRectangle(0, y, barW, barH);
            var fill = barW * (pct > 100 ? 100 : pct) / 100;
            if (fill > 0) {
                dc.fillRectangle(0, y, fill, barH);
            }
        }
    }
}
