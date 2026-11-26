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
import android.speech.tts.TextToSpeech;

import java.util.Locale;

/**
 * The "ringer": beeps, a vibration and a spoken word at each switch. Sound uses the media
 * volume and ducks any music that is playing, like navigation prompts do.
 */
final class Cues implements TextToSpeech.OnInitListener {
    private static final int RATE = 44100;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final Vibrator vibrator;
    private final AudioAttributes soundAttrs;
    private final AudioAttributes vibrationAttrs;
    private final AudioFocusRequest focus;
    private TextToSpeech tts;
    private boolean ttsReady;

    private final Runnable dropFocus = new Runnable() {
        @Override public void run() {
            audio.abandonAudioFocusRequest(focus);
        }
    };

    private final Runnable shutdownTts = new Runnable() {
        @Override public void run() {
            ttsReady = false;
            if (tts != null) {
                tts.shutdown();
                tts = null;
            }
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
        try {
            tts = new TextToSpeech(context.getApplicationContext(), this);
        } catch (RuntimeException e) {
            tts = null; // No speech engine: beeps and vibration still work.
        }
    }

    @Override public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS || tts == null) return;
        try {
            tts.setAudioAttributes(soundAttrs);
            if (tts.setLanguage(Locale.getDefault()) < 0) tts.setLanguage(Locale.US);
            ttsReady = true;
        } catch (RuntimeException e) {
            ttsReady = false;
        }
    }

    void ready() {
        int ms = play(new double[] {880}, new int[] {150}, 0);
        say("Get ready", ms + 100);
    }

    /** Countdown tick in the last three seconds of each interval. */
    void pip() {
        play(new double[] {1047}, new int[] {110}, 0);
    }

    void run(int round) {
        int ms = play(new double[] {784, 988, 1319}, new int[] {160, 160, 480}, 40);
        vibrate(new long[] {0, 600, 200, 600});
        say(round <= 1 ? "Run" : "Run. Round " + round, ms + 100);
    }

    void walk() {
        int ms = play(new double[] {1319, 988, 784}, new int[] {160, 160, 480}, 40);
        vibrate(new long[] {0, 200, 150, 200, 150, 200});
        say("Walk", ms + 100);
    }

    void done() {
        int ms = play(new double[] {784, 988, 1175, 1568}, new int[] {140, 140, 140, 520}, 30);
        vibrate(new long[] {0, 900});
        say("Workout complete. Nice job.", ms + 100);
    }

    /** Frees the speech engine once any queued words have been spoken. */
    void release() {
        handler.removeCallbacks(shutdownTts);
        handler.postDelayed(shutdownTts, 6000);
    }

    /** Plays a sequence of tones and returns its length in milliseconds. */
    private int play(double[] freqs, int[] durationsMs, int gapMs) {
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
        holdFocus(ms + 2500);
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
            // Audio device busy or unavailable: the vibration and speech still fire.
        }
        return ms;
    }

    private void holdFocus(long ms) {
        try {
            audio.requestAudioFocus(focus);
        } catch (RuntimeException ignored) {
        }
        handler.removeCallbacks(dropFocus);
        handler.postDelayed(dropFocus, ms);
    }

    private void say(final String text, long delayMs) {
        if (!ttsReady) return;
        handler.postDelayed(new Runnable() {
            @Override public void run() {
                if (tts == null || !ttsReady) return;
                try {
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cue");
                } catch (RuntimeException ignored) {
                }
            }
        }, delayMs);
    }

    private void vibrate(long[] pattern) {
        if (vibrator == null || !vibrator.hasVibrator()) return;
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1), vibrationAttrs);
        } catch (RuntimeException ignored) {
        }
    }
}
