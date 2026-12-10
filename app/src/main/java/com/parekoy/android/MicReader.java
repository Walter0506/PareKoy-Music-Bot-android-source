package com.parekoy.android;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;

import com.parekoy.bot.ParekoyBot;
import com.parekoy.bot.Player;

/** 0.21: Mic Talk-Through: records the phone's microphone and hands each block to the bot. */
final class MicReader {
    interface Stopped { void stopped(String why); }

    private final BotManager manager;
    private final String serverId;
    private final ParekoyBot bot;
    private volatile boolean run;

    MicReader(BotManager manager, String serverId, ParekoyBot bot) {
        this.manager = manager;
        this.serverId = serverId;
        this.bot = bot;
    }

    /** Returns null, or why the microphone can't be opened. */
    @SuppressWarnings("MissingPermission")
    String start(Stopped onStop) {
        // 1.8: never open the microphone without the permission
        if (android.os.Build.VERSION.SDK_INT >= 23 && manager.context().checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return "The microphone isn't allowed for Parekoy.";
        int rate = Player.SAMPLE_RATE;
        int min = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
        if (min <= 0) return "No microphone devices found.";
        AudioRecord opened = null;
        try {
            opened = new AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, rate / 5 * 2));
            if (opened.getState() != AudioRecord.STATE_INITIALIZED) throw new IllegalStateException("AudioRecord was not initialized");
            opened.startRecording();
            if (opened.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) throw new IllegalStateException("Recording did not start");
        } catch (RuntimeException e) {
            if (opened != null) try { opened.release(); } catch (RuntimeException ignored) { }
            return "The microphone could not be opened: " + e.getMessage();
        }
        final AudioRecord rec = opened;
        run = true;
        Thread thread = new Thread(() -> {
            short[] buf = new short[rate / 50];      // 20 ms
            String why = null;
            try {
                while (run) {
                    if (manager.botFor(serverId) != bot || !bot.isRunning()) { why = "The server stopped."; break; }
                    int n = rec.read(buf, 0, buf.length);
                    if (n < 0) { why = "The microphone stopped (error " + n + ")."; break; }
                    if (run && n > 0) bot.premium.micPcm(buf, n, 1);
                }
            } catch (RuntimeException e) {
                why = "The microphone stopped: " + e.getMessage();
            } finally {
                try { rec.stop(); } catch (RuntimeException ignored) { }
                try { rec.release(); } catch (RuntimeException ignored) { }
            }
            if (why != null && onStop != null) onStop.stopped(why);
        }, "parekoy-mic");
        thread.setDaemon(true);
        thread.start();
        return null;
    }

    void stop() {
        run = false;
    }
}
