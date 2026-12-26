import Toybox.Application;
import Toybox.Lang;
import Toybox.System;
import Toybox.Time;
import Toybox.Time.Gregorian;

//! Read-only helpers shared by the full app, the glance and the background
//! reminder. Everything is stored in millilitres; ounces are only a display unit.
(:background :glance)
module Hydro {

    const ML_PER_OZ = 29.5735;
    const DEFAULT_GOAL_ML = 2500;

    const KEY_DAY = "day";          // YYYYMMDD of the day "total" belongs to
    const KEY_TOTAL = "total";      // ml drunk on KEY_DAY
    const KEY_LOG = "log";          // ml of each drink on KEY_DAY (for undo)
    const KEY_HISTORY = "history";  // [[YYYYMMDD, ml], ...] for past days
    const KEY_SERVING = "serving";  // index into the serving size list
    const KEY_GOAL = "goal";        // daily goal in ml
    const KEY_OZ = "oz";            // true to show ounces
    const KEY_REMIND = "remind";    // false to turn the hourly reminder off
    const KEY_LAST = "last";        // time of the last logged drink (epoch seconds)

    // Hourly reminder rules.
    const REMIND_INTERVAL = 3600;   // seconds between checks
    const REMIND_FROM_HOUR = 8;     // first reminder hour (8:00)
    const REMIND_UNTIL_HOUR = 22;   // no reminders from 22:00
    const REMIND_QUIET_SECS = 1800; // skip if a drink was logged in the last 30 min

    const ACTION_LOG = 1;           // "Log drink" button on the reminder

    function readNumber(key as String, fallback as Number) as Number {
        var value = Application.Storage.getValue(key);
        if (value instanceof Number) {
            return value;
        }
        return fallback;
    }

    function dayKey(moment as Time.Moment) as Number {
        var info = Gregorian.info(moment, Time.FORMAT_SHORT);
        return info.year * 10000 + (info.month as Number) * 100 + info.day;
    }

    function todayKey() as Number {
        return dayKey(Time.now());
    }

    //! Today's total; 0 if nothing has been logged yet today.
    function todayTotal() as Number {
        if (readNumber(KEY_DAY, 0) != todayKey()) {
            return 0;
        }
        return readNumber(KEY_TOTAL, 0);
    }

    function goalMl() as Number {
        var goal = readNumber(KEY_GOAL, DEFAULT_GOAL_ML);
        if (goal <= 0) {
            return DEFAULT_GOAL_ML;
        }
        return goal;
    }

    function useOz() as Boolean {
        var value = Application.Storage.getValue(KEY_OZ);
        if (value instanceof Boolean) {
            return value;
        }
        return false;
    }

    function remindersOn() as Boolean {
        var value = Application.Storage.getValue(KEY_REMIND);
        if (value instanceof Boolean) {
            return value;
        }
        return true;
    }

    //! True when the hourly reminder should go off now: reminders on, within
    //! waking hours, goal not reached, and no drink logged in the last 30 minutes.
    function shouldRemind() as Boolean {
        if (!remindersOn()) {
            return false;
        }
        var hour = System.getClockTime().hour;
        if (hour < REMIND_FROM_HOUR || hour >= REMIND_UNTIL_HOUR) {
            return false;
        }
        if (todayTotal() >= goalMl()) {
            return false;
        }
        var last = readNumber(KEY_LAST, 0);
        return Time.now().value() - last >= REMIND_QUIET_SECS;
    }

    function unitLabel() as String {
        return useOz() ? "oz" : "ml";
    }

    //! Formats a millilitre amount in the current display unit (no unit label).
    function formatAmount(ml as Number) as String {
        if (useOz()) {
            return (ml / ML_PER_OZ).format("%.0f");
        }
        return ml.format("%d");
    }

    function percent(total as Number, goal as Number) as Number {
        if (goal <= 0) {
            return 0;
        }
        return total * 100 / goal;
    }
}
