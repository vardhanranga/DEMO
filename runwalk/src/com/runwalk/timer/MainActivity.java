package com.runwalk.timer;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ClipDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The one screen. Idle: today's session from the training plan (or a free run), run/walk
 * lengths and Start. During a workout: the current interval in big type, elapsed time, round.
 */
public class MainActivity extends Activity {
    static final int BG_IDLE = 0xFF101418;
    static final int BG_READY = 0xFFB26A00;
    static final int BG_RUN = 0xFF17803A;   // green while running
    static final int BG_WALK = 0xFFC62828;  // red while walking
    static final int BG_PAUSED = 0xFF4A5560;

    private static final long STEP_MS = 30_000, MIN_MS = 30_000, MAX_MS = 30 * 60_000;
    private static final String NOTIFY_PERMISSION = "android.permission.POST_NOTIFICATIONS";
    private static final String FREE_NOTE = "Easy, talk-test pace. Start slower than feels natural and finish "
            + "a little quicker. Distance matters, not speed.";
    private static final long HOLD_TO_UNLOCK_MS = 1200;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US);

    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private long runMs, walkMs;
    /** 0 = free run, otherwise Plan.SESSIONS[selected - 1]. */
    private int selected;

    private View root;
    private TextView subtitle, sessionTitle, sessionWhen, prevButton, nextButton;
    private TextView phase, clock, info, next, runValue, walkValue, note, startButton, pauseButton;
    private TextView elapsedLabel, elapsedValue, roundValue, unlockBar;
    private ClipDrawable unlockFill;
    private ValueAnimator unlockAnim;
    private LinearLayout sessionCard, settings, stats, activeButtons;
    private int shownColor;
    private boolean overLockScreen;

    private final Runnable refresher = new Runnable() {
        @Override public void run() {
            refresh();
            handler.postDelayed(this, 200);
        }
    };

    @Override protected void onCreate(Bundle state) {
        setTheme(android.R.style.Theme_DeviceDefault_NoActionBar);
        super.onCreate(state);
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        prefs = getSharedPreferences("runwalk", MODE_PRIVATE);
        setContentView(buildUi());
        String today = LocalDate.now().toString();
        int picked = prefs.getInt("picked", -1);
        boolean pickedToday = today.equals(prefs.getString("pickedOn", ""));
        select(pickedToday && picked >= 0 && picked <= Plan.SESSIONS.length ? picked : upcomingSession(), false);
        askForNotificationsOnce();
    }

    @Override protected void onResume() {
        super.onResume();
        handler.removeCallbacks(refresher);
        handler.post(refresher);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(refresher);
        super.onPause();
    }

    private void askForNotificationsOnce() {
        if (Build.VERSION.SDK_INT < 33) return;
        if (checkSelfPermission(NOTIFY_PERMISSION) == PackageManager.PERMISSION_GRANTED) return;
        if (prefs.getBoolean("askedNotify", false)) return;
        prefs.edit().putBoolean("askedNotify", true).apply();
        requestPermissions(new String[] {NOTIFY_PERMISSION}, 1);
    }

    // ---- plan ------------------------------------------------------------------------------

    /** Today's session, else the next one; free run once the plan is over. */
    private static int upcomingSession() {
        String today = LocalDate.now().toString();
        for (int i = 0; i < Plan.SESSIONS.length; i++) {
            if (Plan.SESSIONS[i].date.compareTo(today) >= 0) return i + 1;
        }
        return 0;
    }

    private Plan.Session session() {
        return selected == 0 ? null : Plan.SESSIONS[selected - 1];
    }

    private void select(int index, boolean byUser) {
        selected = Math.max(0, Math.min(Plan.SESSIONS.length, index));
        Plan.Session s = session();
        if (s == null) {
            runMs = prefs.getLong("runMs", 120_000);
            walkMs = prefs.getLong("walkMs", 60_000);
        } else {
            runMs = s.runMin * 60_000L;
            walkMs = s.walkMin * 60_000L;
        }
        if (byUser) {
            prefs.edit().putInt("picked", selected).putString("pickedOn", LocalDate.now().toString()).apply();
        }
        sessionTitle.setText(s == null ? "Free run" : s.title);
        sessionWhen.setText(whenLine());
        note.setText(s == null ? FREE_NOTE : s.note);
        prevButton.setAlpha(selected > 0 ? 1f : 0.3f);
        prevButton.setEnabled(selected > 0);
        nextButton.setAlpha(selected < Plan.SESSIONS.length ? 1f : 0.3f);
        nextButton.setEnabled(selected < Plan.SESSIONS.length);
        refresh();
    }

    private String whenLine() {
        Plan.Session s = session();
        String ratio = ratio(runMs, walkMs);
        if (s == null) return ratio + " · no time limit";
        LocalDate d = LocalDate.parse(s.date), today = LocalDate.now();
        String day = d.equals(today) ? "Today" : d.equals(today.plusDays(1)) ? "Tomorrow"
                : d.equals(today.minusDays(1)) ? "Yesterday" : d.format(DAY);
        return day + " · " + ratio + (s.tag.isEmpty() ? "" : " · " + s.tag);
    }

    /** "W3 · Long run 6 km" -> "6 km"; "Race day · 21.1 km" -> "21.1 km". */
    private static String distance(String title) {
        int km = title.lastIndexOf(" km");
        return km < 0 ? title : title.substring(title.lastIndexOf(' ', km - 1) + 1);
    }

    private static String ratio(long run, long walk) {
        return "run " + minutes(run) + " / walk " + minutes(walk);
    }

    private static String minutes(long ms) {
        return ms % 60_000 == 0 ? Long.toString(ms / 60_000) : IntervalEngine.clock(ms);
    }

    // ---- actions -------------------------------------------------------------------------

    private void startWorkout() {
        Plan.Session s = session();
        Intent i = new Intent(this, TimerService.class)
                .setAction(TimerService.ACTION_START)
                .putExtra(TimerService.EXTRA_RUN_MS, runMs)
                .putExtra(TimerService.EXTRA_WALK_MS, walkMs)
                .putExtra(TimerService.EXTRA_GOAL_MS, s == null ? 0 : s.goalMin * 60_000L)
                .putExtra(TimerService.EXTRA_FUEL_MS, s != null && s.fuel ? Plan.FUEL_EVERY_MS : 0)
                .putExtra(TimerService.EXTRA_TITLE, s == null ? "Free run" : s.title);
        startForegroundService(i);
    }

    private void send(String action) {
        startService(new Intent(this, TimerService.class).setAction(action));
    }

    private void confirmStop() {
        new AlertDialog.Builder(this)
                .setTitle("End workout?")
                .setMessage("The timer stops and the beeps end.")
                .setPositiveButton("End", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int which) {
                        send(TimerService.ACTION_STOP);
                    }
                })
                .setNegativeButton("Keep going", null)
                .show();
    }

    /** Steppers: a change to a plan session lasts for this workout; free-run values are kept. */
    private void adjust(boolean run, int direction) {
        long v = (run ? runMs : walkMs) + direction * STEP_MS;
        v = Math.max(MIN_MS, Math.min(MAX_MS, v));
        if (run) runMs = v; else walkMs = v;
        if (selected == 0) prefs.edit().putLong("runMs", runMs).putLong("walkMs", walkMs).apply();
        sessionWhen.setText(whenLine());
        refresh();
    }

    // ---- screen state ----------------------------------------------------------------------

    private void refresh() {
        IntervalEngine e = TimerService.engine;
        long now = SystemClock.elapsedRealtime();
        boolean active = e != null;
        show(sessionCard, !active);
        show(subtitle, active);
        show(settings, !active);
        show(startButton, !active);
        show(next, !active);
        show(stats, active);
        show(activeButtons, active && !TimerService.locked);
        show(unlockBar, active && TimerService.locked);
        setLockScreenVisible(active);

        if (!active) {
            Plan.Session s = session();
            setText(phase, "READY");
            setText(clock, IntervalEngine.clock(runMs));
            String goal;
            if (s == null) {
                goal = "No time limit · tap End when you're done";
            } else if (s.goalMin > 0) {
                goal = "Stops by itself at " + IntervalEngine.clock(s.goalMin * 60_000L);
            } else {
                goal = distance(s.title) + " · tap End when you're done";
            }
            if (s != null && s.fuel) goal += "\nFuel reminder every 45 min";
            setText(info, goal);
            if (TimerService.lastTotalMs > 0) {
                setText(next, (TimerService.lastCompleted ? "Done ✓ " : "Last: ") + TimerService.lastTitle
                        + " · " + IntervalEngine.clock(TimerService.lastTotalMs) + " · " + TimerService.lastRounds + " rounds");
            } else {
                setText(next, "10 s countdown, then run");
            }
            setText(runValue, IntervalEngine.clock(runMs));
            setText(walkValue, IntervalEngine.clock(walkMs));
            setColor(BG_IDLE);
            return;
        }

        int p = e.phase();
        boolean paused = e.isPaused();
        String name = p == IntervalEngine.RUN ? "RUN" : p == IntervalEngine.WALK ? "WALK" : "GET READY";
        setText(subtitle, TimerService.title + "  ·  " + ratio(e.runMs(), e.walkMs()));
        setText(phase, paused ? name + " · PAUSED" : name);
        setText(clock, IntervalEngine.countdown(e.remainingMs(now)));
        String line;
        if (p == IntervalEngine.READY) line = "Put your phone away";
        else if (e.fuelRecent(now)) line = "Fuel up: water + banana or gel";
        else if (e.endsThisPhase(now)) line = "Last one · finishing at " + IntervalEngine.clock(e.goalMs());
        else if (p == IntervalEngine.RUN) line = "Next: walk " + IntervalEngine.clock(e.walkMs());
        else line = "Next: run " + IntervalEngine.clock(e.runMs());
        setText(info, line);
        setText(elapsedLabel, e.goalMs() > 0 ? "ELAPSED / " + IntervalEngine.clock(e.goalMs()) : "ELAPSED");
        setText(elapsedValue, IntervalEngine.clock(e.activeMs(now)));
        setText(roundValue, Integer.toString(e.round()));
        setText(pauseButton, paused ? "RESUME" : "PAUSE");
        setColor(paused ? BG_PAUSED : p == IntervalEngine.RUN ? BG_RUN : p == IntervalEngine.WALK ? BG_WALK : BG_READY);
    }

    /** During a workout, waking the phone shows the timer without unlocking. */
    private void setLockScreenVisible(boolean visible) {
        if (visible == overLockScreen) return;
        overLockScreen = visible;
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(visible);
        } else if (visible) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        }
    }

    private void setColor(int color) {
        if (color == shownColor) return;
        shownColor = color;
        root.setBackgroundColor(color);
        getWindow().setStatusBarColor(color);
        getWindow().setNavigationBarColor(color);
    }

    private static void setText(TextView v, String s) {
        if (!s.contentEquals(v.getText())) v.setText(s);
    }

    private static void show(View v, boolean visible) {
        int vis = visible ? View.VISIBLE : View.GONE;
        if (v.getVisibility() != vis) v.setVisibility(vis);
    }

    // ---- layout, built in code -----------------------------------------------------------------

    private View buildUi() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(24), dp(24), dp(24), dp(24));

        TextView title = label("RUN · WALK", 15, Typeface.BOLD);
        title.setLetterSpacing(0.25f);
        title.setAlpha(0.85f);
        col.addView(title);
        subtitle = label("", 15, Typeface.NORMAL);
        subtitle.setAlpha(0.75f);
        col.addView(subtitle, wrap(dp(4)));
        sessionCard = sessionPicker();
        col.addView(sessionCard, fullWidth(dp(14)));

        col.addView(new View(this), weight());

        phase = label("", 38, Typeface.BOLD);
        phase.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        phase.setLetterSpacing(0.08f);
        col.addView(phase);
        clock = label("", 96, Typeface.NORMAL);
        // Fixed dp (not sp) so a large system font size can't push the digits onto two lines.
        clock.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 96);
        clock.setSingleLine(true);
        clock.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        clock.setFontFeatureSettings("tnum");
        col.addView(clock);
        info = label("", 18, Typeface.NORMAL);
        info.setLineSpacing(0, 1.1f);
        col.addView(info, wrap(dp(4)));
        next = label("", 15, Typeface.NORMAL);
        next.setAlpha(0.75f);
        col.addView(next, wrap(dp(8)));

        col.addView(new View(this), weight());

        // During a workout: elapsed time (excluding pauses) and the current round, side by side.
        stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        elapsedLabel = new TextView(this);
        elapsedValue = new TextView(this);
        roundValue = new TextView(this);
        stats.addView(statTile(elapsedLabel, "ELAPSED", elapsedValue), halfWidth(true));
        stats.addView(statTile(new TextView(this), "ROUND", roundValue), halfWidth(false));
        col.addView(stats, fullWidth(0));

        settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.addView(stepper("Run", true), fullWidth(0));
        settings.addView(stepper("Walk", false), fullWidth(dp(10)));
        col.addView(settings, fullWidth(0));

        note = label("", 14, Typeface.NORMAL);
        note.setAlpha(0.65f);
        note.setLineSpacing(0, 1.15f);
        col.addView(note, fullWidth(dp(18)));

        startButton = button("START", 0xFF2ECC71, 0xFF08210F);
        startButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                startWorkout();
            }
        });
        col.addView(startButton, fullWidth(dp(18)));

        activeButtons = new LinearLayout(this);
        activeButtons.setOrientation(LinearLayout.HORIZONTAL);
        pauseButton = button("PAUSE", 0x33FFFFFF, 0xFFFFFFFF);
        pauseButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                IntervalEngine e = TimerService.engine;
                if (e != null) send(e.isPaused() ? TimerService.ACTION_RESUME : TimerService.ACTION_PAUSE);
            }
        });
        TextView stop = button("END", 0xFFFFFFFF, 0xFF101418);
        stop.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                confirmStop();
            }
        });
        // Pause | lock | End: the lock sits in the middle so the row stays symmetric.
        ImageView lock = new ImageView(this);
        lock.setImageDrawable(new LockIcon(dp(24), 0xFFFFFFFF));
        lock.setScaleType(ImageView.ScaleType.CENTER);
        lock.setContentDescription("Lock controls");
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(0x33FFFFFF);
        lock.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), circle, null));
        lock.setClickable(true);
        lock.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                setLocked(true);
            }
        });
        activeButtons.setGravity(Gravity.CENTER_VERTICAL);
        activeButtons.addView(pauseButton, new LinearLayout.LayoutParams(0, dp(64), 1));
        LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(dp(64), dp(64));
        mid.leftMargin = dp(10);
        mid.rightMargin = dp(10);
        activeButtons.addView(lock, mid);
        activeButtons.addView(stop, new LinearLayout.LayoutParams(0, dp(64), 1));
        col.addView(activeButtons, fullWidth(dp(18)));

        unlockBar = unlockBar();
        col.addView(unlockBar, fullWidth(dp(18)));

        // Scrolls only when the screen is too short (small phones, big fonts).
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(col, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        root = scroll;
        return scroll;
    }

    // ---- controls lock ----------------------------------------------------------------------

    private void setLocked(boolean lock) {
        if (TimerService.engine == null) return;
        TimerService.locked = lock; // the screen follows at once; the service updates the notification
        send(lock ? TimerService.ACTION_LOCK : TimerService.ACTION_UNLOCK);
        if (unlockAnim != null) unlockAnim.cancel();
        unlockFill.setLevel(0);
        refresh();
    }

    /** Full-width "hold to unlock" bar that fills while pressed; a tap or brush does nothing. */
    private TextView unlockBar() {
        TextView bar = label("HOLD TO UNLOCK", 18, Typeface.BOLD);
        bar.setLetterSpacing(0.12f);
        bar.setMinHeight(dp(64));
        bar.setCompoundDrawablesRelativeWithIntrinsicBounds(new LockIcon(dp(20), 0xFFFFFFFF), null, null, null);
        bar.setCompoundDrawablePadding(dp(10));
        bar.setPadding(dp(20), 0, dp(20), 0);
        unlockFill = new ClipDrawable(rounded(0x66FFFFFF, dp(32)), Gravity.START, ClipDrawable.HORIZONTAL);
        bar.setBackground(new LayerDrawable(new Drawable[] {rounded(0x26FFFFFF, dp(32)), unlockFill}));
        bar.setContentDescription("Controls locked. Touch and hold to unlock.");
        bar.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent ev) {
                switch (ev.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        animateFill(10_000, HOLD_TO_UNLOCK_MS * (10_000 - unlockFill.getLevel()) / 10_000, true);
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        animateFill(0, 200, false);
                        return true;
                    default:
                        return true;
                }
            }
        });
        return bar;
    }

    private void animateFill(int target, long durationMs, final boolean unlockWhenFull) {
        if (unlockAnim != null) unlockAnim.cancel();
        unlockAnim = ValueAnimator.ofInt(unlockFill.getLevel(), target);
        unlockAnim.setDuration(Math.max(1, durationMs));
        unlockAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                unlockFill.setLevel((Integer) a.getAnimatedValue());
            }
        });
        unlockAnim.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override public void onAnimationCancel(Animator a) {
                cancelled = true;
            }

            @Override public void onAnimationEnd(Animator a) {
                if (unlockWhenFull && !cancelled) {
                    unlockBar.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    setLocked(false);
                }
            }
        });
        unlockAnim.start();
    }

    /** ‹  session title / when · ratio  › — same row shape as the steppers. */
    private LinearLayout sessionPicker() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(6), dp(6), dp(6));
        row.setBackground(rounded(0x1AFFFFFF, dp(18)));

        prevButton = button("‹", 0x26FFFFFF, 0xFFFFFFFF);
        nextButton = button("›", 0x26FFFFFF, 0xFFFFFFFF);
        prevButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                select(selected - 1, true);
            }
        });
        nextButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                select(selected + 1, true);
            }
        });

        LinearLayout middle = new LinearLayout(this);
        middle.setOrientation(LinearLayout.VERTICAL);
        middle.setGravity(Gravity.CENTER);
        sessionTitle = label("", 18, Typeface.BOLD);
        sessionWhen = label("", 14, Typeface.NORMAL);
        sessionWhen.setAlpha(0.75f);
        middle.addView(sessionTitle);
        middle.addView(sessionWhen, wrap(dp(2)));

        row.addView(prevButton, new LinearLayout.LayoutParams(dp(52), dp(52)));
        LinearLayout.LayoutParams mid = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        mid.leftMargin = dp(6);
        mid.rightMargin = dp(6);
        row.addView(middle, mid);
        row.addView(nextButton, new LinearLayout.LayoutParams(dp(52), dp(52)));
        return row;
    }

    private View statTile(TextView label, String name, TextView value) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(dp(8), dp(12), dp(8), dp(14));
        tile.setBackground(rounded(0x26FFFFFF, dp(18)));
        label.setText(name);
        label.setTextColor(0xFFFFFFFF);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setLetterSpacing(0.18f);
        label.setAlpha(0.75f);
        tile.addView(label);
        value.setTextColor(0xFFFFFFFF);
        value.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 34);
        value.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        value.setFontFeatureSettings("tnum");
        value.setSingleLine(true);
        value.setGravity(Gravity.CENTER);
        tile.addView(value, wrap(dp(2)));
        return tile;
    }

    private View stepper(String name, final boolean run) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(6), dp(6), dp(6));
        row.setBackground(rounded(0x1AFFFFFF, dp(18)));

        TextView n = label(name, 20, Typeface.NORMAL);
        n.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        row.addView(n, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView minus = button("−", 0x26FFFFFF, 0xFFFFFFFF);
        TextView value = label("", 22, Typeface.BOLD);
        value.setFontFeatureSettings("tnum");
        TextView plus = button("+", 0x26FFFFFF, 0xFFFFFFFF);
        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                adjust(run, -1);
            }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                adjust(run, +1);
            }
        });
        row.addView(minus, new LinearLayout.LayoutParams(dp(52), dp(52)));
        row.addView(value, new LinearLayout.LayoutParams(dp(84), LinearLayout.LayoutParams.WRAP_CONTENT));
        row.addView(plus, new LinearLayout.LayoutParams(dp(52), dp(52)));
        if (run) runValue = value; else walkValue = value;
        return row;
    }

    private TextView label(String text, int sp, int style) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(Typeface.DEFAULT, style);
        t.setGravity(Gravity.CENTER);
        return t;
    }

    private TextView button(String text, int fill, int textColor) {
        TextView b = label(text, 22, Typeface.BOLD);
        b.setTextColor(textColor);
        b.setLetterSpacing(0.08f);
        b.setMinHeight(dp(64));
        b.setClickable(true);
        b.setFocusable(true);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), rounded(fill, dp(32)), null));
        return b;
    }

    private static GradientDrawable rounded(int color, int radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        return g;
    }

    private LinearLayout.LayoutParams wrap(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        return lp;
    }

    private LinearLayout.LayoutParams fullWidth(int topMargin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = topMargin;
        return lp;
    }

    /** One of two equal columns with an even gap between them. */
    private LinearLayout.LayoutParams halfWidth(boolean left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        if (left) lp.rightMargin = dp(6); else lp.leftMargin = dp(6);
        return lp;
    }

    private static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(1, 0, 1);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
