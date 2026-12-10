package com.parekoy.android;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

import com.parekoy.bot.Premium;

/** 0.21: Listen Mode's own speaker (Python's separate output device): the phone's media output. */
final class ListenSpeaker implements Premium.PcmSink {
    private AudioTrack track;
    private int ch, rate;

    @Override
    public synchronized void pcm(byte[] le16, int channels, int sampleRate, float gain) {
        if (track == null || ch != channels || rate != sampleRate) open(channels, sampleRate);
        if (track == null) return;
        int n = le16.length / 2;
        short[] s = new short[n];
        for (int i = 0; i < n; i++) {
            int v = (short) ((le16[2 * i] & 0xff) | (le16[2 * i + 1] << 8));
            v = Math.round(v * gain);
            s[i] = (short) Math.max(-32768, Math.min(32767, v));
        }
        // never block the pump: if the speaker is behind, this block is dropped
        track.write(s, 0, n, AudioTrack.WRITE_NON_BLOCKING);
    }

    private void open(int channels, int sampleRate) {
        close();
        int mask = channels == 1 ? AudioFormat.CHANNEL_OUT_MONO : AudioFormat.CHANNEL_OUT_STEREO;
        int min = AudioTrack.getMinBufferSize(sampleRate, mask, AudioFormat.ENCODING_PCM_16BIT);
        int size = Math.max(min, sampleRate * channels * 2 / 5);   // about 200 ms
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(sampleRate)
                            .setChannelMask(mask).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(size)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
            ch = channels;
            rate = sampleRate;
        } catch (Throwable e) {
            track = null;
        }
    }

    synchronized void close() {
        if (track != null) {
            try { track.pause(); track.flush(); track.release(); } catch (Throwable ignored) { }
            track = null;
        }
    }
}
