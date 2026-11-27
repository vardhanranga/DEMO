package com.runwalk.timer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;

/**
 * Keeps the intervals running with the screen off: a foreground service holding a
 * partial wake lock, ticking five times a second and firing the cues.
 */
public class TimerService extends Service {
    static final String ACTION_START = "com.runwalk.timer.START";
    static final String ACTION_PAUSE = "com.runwalk.timer.PAUSE";
    static final String ACTION_RESUME = "com.runwalk.timer.RESUME";
    static final String ACTION_STOP = "com.runwalk.timer.STOP";
    static final String ACTION_LOCK = "com.runwalk.timer.LOCK";
    static final String ACTION_UNLOCK = "com.runwalk.timer.UNLOCK";
    static final String EXTRA_RUN_MS = "runMs";
    static final String EXTRA_WALK_MS = "walkMs";
    static final String EXTRA_GOAL_MS = "goalMs";
    static final String EXTRA_FUEL_MS = "fuelMs";
    static final String EXTRA_TITLE = "title";
    static final long READY_MS = 10_000;

    private static final long TICK_MS = 200;
    private static final String CHANNEL = "workout";
    private static final int NOTIFICATION_ID = 1;
    private static final int SUMMARY_ID = 2;

    /** The workout in progress, or null. Read by the screen; main thread only. */
    static IntervalEngine engine;
    static String title = "";
    static long lastTotalMs;
    static int lastRounds;
    static String lastTitle = "";
    static boolean lastCompleted;   // ended by reaching its time goal
    /** Controls locked: no pause/end from the screen or the notification until unlocked. */
    static boolean locked;
    private static Icon smallIcon;

    private Handler handler;
    private PowerManager.WakeLock wakeLock;
    private NotificationManager notifications;
    private Cues cues;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            tick();
            if (engine != null) handler.postDelayed(this, TICK_MS); // not after an auto-finish
        }
    };

    @Override public IBinder onBind(Intent intent) {
        return null;
    }

    @Override public void onCreate() {
        super.onCreate();
        handler = new Handler(Looper.getMainLooper());
        notifications = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel channel = new NotificationChannel(
                CHANNEL, "Workout timer", NotificationManager.IMPORTANCE_LOW);
        channel.setShowBadge(false);
        channel.setSound(null, null);
        channel.enableVibration(false);
        notifications.createNotificationChannel(channel);
        PowerManager power = (PowerManager) getSystemService(POWER_SERVICE);
        wakeLock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RunWalk:intervals");
        wakeLock.setReferenceCounted(false);
        cues = new Cues(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        long now = SystemClock.elapsedRealtime();
        if (ACTION_START.equals(action)) {
            long run = intent.getLongExtra(EXTRA_RUN_MS, 120_000);
            long walk = intent.getLongExtra(EXTRA_WALK_MS, 60_000);
            long goal = intent.getLongExtra(EXTRA_GOAL_MS, 0);
            long fuel = intent.getLongExtra(EXTRA_FUEL_MS, 0);
            String t = intent.getStringExtra(EXTRA_TITLE);
            title = t != null ? t : "";
            locked = false;
            notifications.cancel(SUMMARY_ID);
            engine = new IntervalEngine(READY_MS, run, walk, goal, fuel);
            engine.start(now);
            Notification n = buildNotification();
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, n);
            }
            wakeLock.acquire(6 * 60 * 60 * 1000L);
            handler.removeCallbacks(ticker);
            handler.post(ticker);
            cues.ready();
        } else if (engine == null) {
            stopSelf(); // A stale notification button after the workout ended.
        } else if (ACTION_LOCK.equals(action) || ACTION_UNLOCK.equals(action)) {
            locked = ACTION_LOCK.equals(action);
            updateNotification();
        } else if (locked) {
            updateNotification(); // A pause/end from an older notification: ignore, refresh it.
        } else if (ACTION_PAUSE.equals(action)) {
            engine.pause(now);
            updateNotification();
        } else if (ACTION_RESUME.equals(action)) {
            engine.resume(now);
            updateNotification();
        } else if (ACTION_STOP.equals(action)) {
            finishWorkout(false);
        }
        return START_NOT_STICKY;
    }

    private void tick() {
        IntervalEngine e = engine;
        if (e == null) return;
        switch (e.tick(SystemClock.elapsedRealtime())) {
            case IntervalEngine.EV_PIP:
                cues.pip();
                break;
            case IntervalEngine.EV_RUN:
                cues.run();
                updateNotification();
                break;
            case IntervalEngine.EV_WALK:
                cues.walk();
                updateNotification();
                break;
            case IntervalEngine.EV_FUEL:
                cues.fuel();
                break;
            case IntervalEngine.EV_DONE:
                finishWorkout(true);
                break;
            default:
                break;
        }
    }

    private void finishWorkout(boolean completed) {
        long now = SystemClock.elapsedRealtime();
        lastTotalMs = completed ? engine.goalMs() : engine.activeMs(now);
        lastRounds = engine.round();
        lastTitle = title;
        lastCompleted = completed;
        locked = false;
        engine.stop();
        engine = null;
        handler.removeCallbacks(ticker);
        cues.done();
        stopForeground(STOP_FOREGROUND_REMOVE);
        if (completed) postSummary();
        stopSelf();
    }

    /** "Done" card left in the shade after a timed run ends by itself in your pocket. */
    private void postSummary() {
        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(smallIcon())
                .setContentTitle("Done" + (lastTitle.isEmpty() ? "" : " · " + lastTitle))
                .setContentText(IntervalEngine.clock(lastTotalMs) + " · " + lastRounds + " rounds")
                .setAutoCancel(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(MainActivity.BG_RUN)
                .setContentIntent(PendingIntent.getActivity(this, 0, open,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT))
                .build();
        try {
            notifications.notify(SUMMARY_ID, n);
        } catch (RuntimeException ignored) {
        }
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(ticker);
        engine = null;
        if (wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    private void updateNotification() {
        if (engine == null) return;
        try {
            notifications.notify(NOTIFICATION_ID, buildNotification());
        } catch (RuntimeException ignored) {
        }
    }

    private Notification buildNotification() {
        IntervalEngine e = engine;
        long now = SystemClock.elapsedRealtime();
        int phase = e.phase();
        boolean paused = e.isPaused();
        String name = phase == IntervalEngine.RUN ? "Run" : phase == IntervalEngine.WALK ? "Walk" : "Get ready";
        String heading = phase == IntervalEngine.READY ? name : name + " · round " + e.round();
        String text;
        if (paused) {
            text = "Paused · " + IntervalEngine.countdown(e.remainingMs(now)) + " left";
        } else if (e.endsThisPhase(now)) {
            text = "Last one: finishes at " + IntervalEngine.clock(e.goalMs());
        } else if (phase == IntervalEngine.RUN) {
            text = "Next: walk " + IntervalEngine.clock(e.walkMs());
        } else {
            text = "Next: run " + IntervalEngine.clock(e.runMs());
        }
        if (locked) text += " · locked";
        int color = paused ? MainActivity.BG_PAUSED
                : phase == IntervalEngine.RUN ? MainActivity.BG_RUN
                : phase == IntervalEngine.WALK ? MainActivity.BG_WALK : MainActivity.BG_READY;

        Intent open = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Notification.Builder b = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(smallIcon())
                .setContentTitle(heading)
                .setContentText(text)
                .setSubText(title.isEmpty() ? null : title)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setColor(color)
                .setColorized(true)
                .setContentIntent(PendingIntent.getActivity(this, 0, open,
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        if (!locked) {
            b.addAction(paused ? action("Resume", ACTION_RESUME, 2) : action("Pause", ACTION_PAUSE, 1))
                    .addAction(action("End", ACTION_STOP, 3));
        }
        if (paused) {
            b.setShowWhen(false);
        } else {
            // The shade counts down by itself, so the notification only changes at each switch.
            b.setShowWhen(true)
                    .setUsesChronometer(true)
                    .setChronometerCountDown(true)
                    .setWhen(System.currentTimeMillis() + e.remainingMs(now));
        }
        if (Build.VERSION.SDK_INT >= 31) {
            b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        }
        return b.build();
    }

    private Notification.Action action(String label, String command, int requestCode) {
        Intent i = new Intent(this, TimerService.class).setAction(command);
        PendingIntent pi = PendingIntent.getService(this, requestCode, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(smallIcon(), label, pi).build();
    }

    /** A small white stopwatch, drawn in code so the app needs no image resources. */
    private static Icon smallIcon() {
        if (smallIcon == null) {
            Bitmap bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(bmp);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Color.WHITE);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(10);
            c.drawCircle(48, 56, 32, p);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(9);
            c.drawLine(48, 56, 48, 36, p);
            p.setStyle(Paint.Style.FILL);
            c.drawRect(40, 6, 56, 18, p);
            smallIcon = Icon.createWithBitmap(bmp);
        }
        return smallIcon;
    }
}
