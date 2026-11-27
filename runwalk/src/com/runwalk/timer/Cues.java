package com.runwalk.timer;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;

/**
 * The "ringer": beeps and a vibration at each switch, no voice. Sound uses the media
 * volume and briefly ducks any music that is playing, like navigation prompts do.
 */
final class Cues {
    private static final int RATE = 44100;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final Vibrator vibrator;
    private final AudioAttributes soundAttrs;
    private final AudioAttributes vibrationAttrs;
    private final AudioFocusRequest focus;

    private final Runnable dropFocus = new Runnable() {
        @Override public void run() {
            audio.abandonAudioFocusRequest(focus);
        }
    };

    Cues(Context context) {
        audio = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        soundAttrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        // Alarm usage so the buzz still comes through with the screen off.
        vibrationAttrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        focus = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(soundAttrs)
                .build();
    }

    /** Single beep when the 10-second countdown starts. */
    void ready() {
        play(new double[] {880}, new int[] {150}, 0);
    }

    /** Countdown tick in the last three seconds of each interval. */
    void pip() {
        play(new double[] {1047}, new int[] {110}, 0);
    }

    /** Rising three-note chime and two long buzzes. */
    void run() {
        play(new double[] {784, 988, 1319}, new int[] {160, 160, 480}, 40);
        vibrate(new long[] {0, 600, 200, 600});
    }

    /** Falling three-note chime and three short buzzes. */
    void walk() {
        play(new double[] {1319, 988, 784}, new int[] {160, 160, 480}, 40);
        vibrate(new long[] {0, 200, 150, 200, 150, 200});
    }

    /** Fuel reminder: quick high-low-high-low and four taps, clearly unlike the switch chimes. */
    void fuel() {
        play(new double[] {1568, 1175, 1568, 1175}, new int[] {110, 110, 110, 110}, 50);
        vibrate(new long[] {0, 120, 100, 120, 100, 120, 100, 120});
    }

    /** Four-note finish chime and one long buzz. */
    void done() {
        play(new double[] {784, 988, 1175, 1568}, new int[] {140, 140, 140, 520}, 30);
        vibrate(new long[] {0, 900});
    }

    /** Plays a sequence of tones. */
    private void play(double[] freqs, int[] durationsMs, int gapMs) {
        int gap = RATE * gapMs / 1000;
        int total = 0;
        for (int d : durationsMs) total += RATE * d / 1000 + gap;
        short[] pcm = new short[total];
        int attack = RATE / 200; // 5 ms fade-in avoids clicks
        int pos = 0;
        for (int i = 0; i < freqs.length; i++) {
            int n = RATE * durationsMs[i] / 1000;
            int fade = Math.min(n / 2, RATE * 40 / 1000);
            double w = 2 * Math.PI * freqs[i] / RATE;
            for (int k = 0; k < n; k++) {
                double env = Math.min(1.0, k / (double) attack) * Math.min(1.0, (n - k) / (double) fade);
                double s = 0.8 * Math.sin(w * k) + 0.15 * Math.sin(2 * w * k);
                pcm[pos + k] = (short) (s * env * 32000);
            }
            pos += n + gap;
        }
        int ms = total * 1000 / RATE;
        holdFocus(ms + 300);
        try {
            final AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(soundAttrs)
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(total * 2)
                    .build();
            track.write(pcm, 0, total);
            track.play();
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    try {
                        track.stop();
                    } catch (RuntimeException ignored) {
                    }
                    track.release();
                }
            }, ms + 500);
        } catch (RuntimeException e) {
            // Audio device busy or unavailable: the vibration still fires.
        }
    }

    private void holdFocus(long ms) {
        try {
            audio.requestAudioFocus(focus);
        } catch (RuntimeException ignored) {
        }
        handler.removeCallbacks(dropFocus);
        handler.postDelayed(dropFocus, ms);
    }

    private void vibrate(long[] pattern) {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1), vibrationAttrs);
        } catch (RuntimeException ignored) {
        }
    }
}
