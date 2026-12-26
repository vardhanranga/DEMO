import Toybox.Lang;
import Toybox.WatchUi;

module HydrationMenu {

    function undoLabel() as String {
        var last = HydroLog.lastEntry();
        if (last == 0) {
            return "Nothing to undo";
        }
        return "-" + Hydro.formatAmount(last) + " " + Hydro.unitLabel();
    }

    function goalLabel() as String {
        return Hydro.formatAmount(Hydro.goalMl()) + " " + Hydro.unitLabel();
    }

    function unitsLabel() as String {
        return Hydro.useOz() ? "Ounces (oz)" : "Millilitres (ml)";
    }

    function reminderLabel() as String {
        return Hydro.remindersOn() ? "Hourly, 8am-10pm" : "Off";
    }

    function build() as WatchUi.Menu2 {
        var menu = new WatchUi.Menu2({:title => "Hydration"});
        menu.addItem(new WatchUi.MenuItem("Undo last", undoLabel(), :undo, null));
        menu.addItem(new WatchUi.MenuItem("Daily goal", goalLabel(), :goal, null));
        menu.addItem(new WatchUi.MenuItem("Units", unitsLabel(), :units, null));
        menu.addItem(new WatchUi.MenuItem("Reminder", reminderLabel(), :reminder, null));
        menu.addItem(new WatchUi.MenuItem("History", "Last 7 days", :history, null));
        menu.addItem(new WatchUi.MenuItem("Reset today", null, :reset, null));
        return menu;
    }

    function buildGoalMenu() as WatchUi.Menu2 {
        var menu = new WatchUi.Menu2({:title => "Daily goal"});
        var options = HydroLog.goalOptionsMl();
        var current = Hydro.goalMl();
        var focus = 0;
        var bestDiff = -1;
        for (var i = 0; i < options.size(); i++) {
            var ml = options[i];
            menu.addItem(new WatchUi.MenuItem(Hydro.formatAmount(ml) + " " + Hydro.unitLabel(), null, ml, null));
            var diff = ml > current ? ml - current : current - ml;
            if (bestDiff < 0 || diff < bestDiff) {
                bestDiff = diff;
                focus = i;
            }
        }
        menu.setFocus(focus);
        return menu;
    }
}

class HydrationMenuDelegate extends WatchUi.Menu2InputDelegate {

    private var _menu as WatchUi.Menu2;
    private var _view as HydrationView;

    function initialize(menu as WatchUi.Menu2, view as HydrationView) {
        Menu2InputDelegate.initialize();
        _menu = menu;
        _view = view;
    }

    function onSelect(item as WatchUi.MenuItem) as Void {
        var id = item.getId();
        if (id == :undo) {
            var removed = HydroLog.undo();
            WatchUi.popView(WatchUi.SLIDE_DOWN);
            if (removed > 0) {
                _view.flash("Undid " + Hydro.formatAmount(removed));
            } else {
                _view.flash("Nothing to undo");
            }
        } else if (id == :goal) {
            WatchUi.pushView(HydrationMenu.buildGoalMenu(), new GoalMenuDelegate(self), WatchUi.SLIDE_LEFT);
        } else if (id == :units) {
            HydroLog.setOz(!Hydro.useOz());
            refresh();
        } else if (id == :reminder) {
            HydroLog.setReminders(!Hydro.remindersOn());
            refresh();
        } else if (id == :history) {
            WatchUi.pushView(new HistoryView(), new WatchUi.BehaviorDelegate(), WatchUi.SLIDE_LEFT);
        } else if (id == :reset) {
            WatchUi.pushView(new WatchUi.Confirmation("Reset today's total?"), new ResetConfirmDelegate(self), WatchUi.SLIDE_IMMEDIATE);
        }
    }

    //! Updates the sub-labels after a setting or the log changed.
    function refresh() as Void {
        setSubLabel(:undo, HydrationMenu.undoLabel());
        setSubLabel(:goal, HydrationMenu.goalLabel());
        setSubLabel(:units, HydrationMenu.unitsLabel());
        setSubLabel(:reminder, HydrationMenu.reminderLabel());
    }

    private function setSubLabel(id as Symbol, text as String) as Void {
        var index = _menu.findItemById(id);
        if (index < 0) {
            return;
        }
        var item = _menu.getItem(index);
        if (item != null) {
            item.setSubLabel(text);
            _menu.updateItem(item, index);
        }
    }
}

class GoalMenuDelegate extends WatchUi.Menu2InputDelegate {

    private var _parent as HydrationMenuDelegate;

    function initialize(parent as HydrationMenuDelegate) {
        Menu2InputDelegate.initialize();
        _parent = parent;
    }

    function onSelect(item as WatchUi.MenuItem) as Void {
        var ml = item.getId();
        if (ml instanceof Number) {
            HydroLog.setGoal(ml);
        }
        _parent.refresh();
        WatchUi.popView(WatchUi.SLIDE_RIGHT);
    }
}

class ResetConfirmDelegate extends WatchUi.ConfirmationDelegate {

    private var _parent as HydrationMenuDelegate;

    function initialize(parent as HydrationMenuDelegate) {
        ConfirmationDelegate.initialize();
        _parent = parent;
    }

    function onResponse(response as WatchUi.Confirm) as Boolean {
        if (response == WatchUi.CONFIRM_YES) {
            HydroLog.resetToday();
            _parent.refresh();
        }
        return true;
    }
}
