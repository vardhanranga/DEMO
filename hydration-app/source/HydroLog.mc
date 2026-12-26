import Toybox.Application;
import Toybox.Background;
import Toybox.Lang;
import Toybox.Time;
import Toybox.Time.Gregorian;

//! Everything that writes to storage. Not loaded in the glance.
module HydroLog {

    const SERVINGS_ML = [100, 150, 200, 250, 330, 500, 750, 1000];
    const SERVINGS_OZ = [4, 6, 8, 12, 16, 20, 24, 32];
    const DEFAULT_SERVING = 3;

    const GOALS_ML = [1500, 2000, 2500, 3000, 3500, 4000, 4500, 5000];
    const GOALS_OZ = [48, 64, 80, 96, 112, 128, 144, 160];

    const MAX_LOG = 50;
    const MAX_HISTORY = 14;

    //! Moves yesterday's (or older) total into history when the date changes.
    function rollover() as Void {
        var today = Hydro.todayKey();
        var day = Hydro.readNumber(Hydro.KEY_DAY, 0);
        if (day == today) {
            return;
        }
        if (day != 0) {
            addHistory(day, Hydro.readNumber(Hydro.KEY_TOTAL, 0));
        }
        Application.Storage.setValue(Hydro.KEY_DAY, today);
        Application.Storage.setValue(Hydro.KEY_TOTAL, 0);
        Application.Storage.setValue(Hydro.KEY_LOG, [] as Array<Application.Storage.ValueType>);
    }

    function getLog() as Array<Application.Storage.ValueType> {
        var value = Application.Storage.getValue(Hydro.KEY_LOG);
        if (value instanceof Array) {
            return value;
        }
        return [] as Array<Application.Storage.ValueType>;
    }

    //! Logs a drink and returns the new total for today.
    function add(ml as Number) as Number {
        rollover();
        var total = Hydro.readNumber(Hydro.KEY_TOTAL, 0) + ml;
        var log = getLog();
        log.add(ml);
        if (log.size() > MAX_LOG) {
            log = log.slice(log.size() - MAX_LOG, null);
        }
        Application.Storage.setValue(Hydro.KEY_TOTAL, total);
        Application.Storage.setValue(Hydro.KEY_LOG, log);
        Application.Storage.setValue(Hydro.KEY_LAST, Time.now().value());
        return total;
    }

    //! The most recent drink today in ml, or 0.
    function lastEntry() as Number {
        rollover();
        var log = getLog();
        if (log.size() == 0) {
            return 0;
        }
        var last = log[log.size() - 1];
        if (last instanceof Number) {
            return last;
        }
        return 0;
    }

    //! Removes the most recent drink. Returns the ml removed, or 0 if none.
    function undo() as Number {
        var last = lastEntry();
        if (last == 0) {
            return 0;
        }
        var log = getLog();
        log = log.slice(0, log.size() - 1);
        var total = Hydro.readNumber(Hydro.KEY_TOTAL, 0) - last;
        if (total < 0) {
            total = 0;
        }
        Application.Storage.setValue(Hydro.KEY_TOTAL, total);
        Application.Storage.setValue(Hydro.KEY_LOG, log);
        return last;
    }

    function resetToday() as Void {
        rollover();
        Application.Storage.setValue(Hydro.KEY_TOTAL, 0);
        Application.Storage.setValue(Hydro.KEY_LOG, [] as Array<Application.Storage.ValueType>);
    }

    // ---- History -----------------------------------------------------------

    function getHistory() as Array<Application.Storage.ValueType> {
        var value = Application.Storage.getValue(Hydro.KEY_HISTORY);
        if (value instanceof Array) {
            return value;
        }
        return [] as Array<Application.Storage.ValueType>;
    }

    function addHistory(day as Number, total as Number) as Void {
        var hist = getHistory();
        hist.add([day, total] as Array<Application.Storage.ValueType>);
        if (hist.size() > MAX_HISTORY) {
            hist = hist.slice(hist.size() - MAX_HISTORY, null);
        }
        Application.Storage.setValue(Hydro.KEY_HISTORY, hist);
    }

    function totalFor(day as Number, hist as Array<Application.Storage.ValueType>) as Number {
        for (var i = hist.size() - 1; i >= 0; i--) {
            var entry = hist[i];
            if (entry instanceof Array && entry.size() >= 2) {
                var key = entry[0];
                if (key instanceof Number && key == day) {
                    var total = entry[1];
                    if (total instanceof Number) {
                        return total;
                    }
                    return 0;
                }
            }
        }
        return 0;
    }

    //! The last n days, oldest first, each as [dayOfWeek (1 = Sunday), ml].
    function lastDays(n as Number) as Array {
        rollover();
        var hist = getHistory();
        var today = Hydro.todayKey();
        // Use noon so stepping back whole days is never thrown off by DST.
        var noon = Time.today().value() + 12 * 3600;
        var result = [];
        for (var i = n - 1; i >= 0; i--) {
            var moment = new Time.Moment(noon - i * 86400);
            var info = Gregorian.info(moment, Time.FORMAT_SHORT);
            var key = Hydro.dayKey(moment);
            var total = (key == today) ? Hydro.todayTotal() : totalFor(key, hist);
            result.add([info.day_of_week as Number, total]);
        }
        return result;
    }

    // ---- Serving size ------------------------------------------------------

    function servingIndex() as Number {
        var i = Hydro.readNumber(Hydro.KEY_SERVING, DEFAULT_SERVING);
        if (i < 0 || i >= SERVINGS_ML.size()) {
            return DEFAULT_SERVING;
        }
        return i;
    }

    //! Moves to a bigger (+1) or smaller (-1) serving, stopping at the ends.
    function stepServing(delta as Number) as Void {
        var i = servingIndex() + delta;
        if (i < 0) {
            i = 0;
        }
        if (i >= SERVINGS_ML.size()) {
            i = SERVINGS_ML.size() - 1;
        }
        Application.Storage.setValue(Hydro.KEY_SERVING, i);
    }

    function servingMl() as Number {
        var i = servingIndex();
        if (Hydro.useOz()) {
            return ozToMl(SERVINGS_OZ[i]);
        }
        return SERVINGS_ML[i];
    }

    // ---- Settings ----------------------------------------------------------

    function ozToMl(oz as Number) as Number {
        return (oz * Hydro.ML_PER_OZ + 0.5).toNumber();
    }

    //! Goal choices in ml, picked to be round numbers in the current unit.
    function goalOptionsMl() as Array<Number> {
        var options = [] as Array<Number>;
        for (var i = 0; i < GOALS_ML.size(); i++) {
            options.add(Hydro.useOz() ? ozToMl(GOALS_OZ[i]) : GOALS_ML[i]);
        }
        return options;
    }

    function setGoal(ml as Number) as Void {
        Application.Storage.setValue(Hydro.KEY_GOAL, ml);
    }

    function setOz(oz as Boolean) as Void {
        Application.Storage.setValue(Hydro.KEY_OZ, oz);
    }

    // ---- Hourly reminder ---------------------------------------------------

    function setReminders(on as Boolean) as Void {
        Application.Storage.setValue(Hydro.KEY_REMIND, on);
        syncReminder();
    }

    //! Starts or stops the hourly background check to match the setting.
    //! Leaves a running schedule alone, so opening the app doesn't reset it.
    function syncReminder() as Void {
        if (!(Toybox has :Background)) {
            return;
        }
        if (Hydro.remindersOn()) {
            if (Background.getTemporalEventRegisteredTime() == null) {
                Background.registerForTemporalEvent(new Time.Duration(Hydro.REMIND_INTERVAL));
            }
        } else {
            Background.deleteTemporalEvent();
        }
    }
}
