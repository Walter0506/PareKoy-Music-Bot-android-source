package com.parekoy.android;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.parekoy.bot.ParekoyBot;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 0.21: Python's ListenModePanelDialog ("Premium Feature"): Listen Mode through the phone's speaker,
 * Mic Talk-Through, and Show Full Server. Listening and talking go on after the screen closes, like Python.
 */
public class ListenActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    // per server, kept while the app runs
    static final Map<String, ListenSpeaker> speakers = new HashMap<>();
    static final Map<String, MicReader> mics = new HashMap<>();

    static synchronized boolean anyMic() {
        return !mics.isEmpty();
    }

    BotManager manager;
    Spinner server;
    List<String[]> servers;
    TextView status, micStatus, empty;
    Button toggle, micToggle, showServer;
    EqualizerActivity.Slider volume, gain;
    View controls;
    private static final int REQ_MIC = 21;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(Lang.ui("Premium Feature"));
        manager = BotManager.get(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 4), pad, pad);
        scroll.addView(root);

        root.addView(Ui.heading(this, "Premium Feature \u2014 Listen Mode & Mic Talk-Through.", 18));
        empty = Ui.text(this, "No server is running. Start a server on the main screen first.");
        root.addView(empty);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        controls = box;
        root.addView(box);

        TextView sl = Ui.text(this, "Server:");
        sl.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(sl);
        server = new Spinner(this);
        server.setContentDescription(Lang.ui("Server"));
        server.setMinimumHeight(Ui.dp(this, 48));
        box.addView(server, Ui.wide(this, 2));
        server.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { refresh(); }
            @Override public void onNothingSelected(AdapterView<?> p) { refresh(); }
        });

        box.addView(Ui.text(this, "Speaker (Output): this phone's speaker or headphones."));
        volume = new EqualizerActivity.Slider(this, "Speaker", 1, 100, 1, v -> (int) v + "%", v -> {
            ParekoyBot bot = bot();
            if (bot != null) bot.premium.setListenVolume((int) v);
        }, "Speaker volume");
        box.addView(volume.row);
        box.addView(Ui.text(this, "Microphone (Talk): this phone's microphone."));
        gain = new EqualizerActivity.Slider(this, "Mic", 0, 500, 10, v -> (int) v + "%", v -> {
            ParekoyBot bot = bot();
            if (bot != null) bot.premium.setMicGain((int) v);
        }, "Microphone gain");
        box.addView(gain.row);

        status = Ui.text(this, "Status: Off (not listening)");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(status);
        micStatus = Ui.text(this, "Mic: Off (not talking)");
        micStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(micStatus);
        box.addView(Ui.text(this, "This only opens a SEPARATE listening speaker for you \u2014 it never touches "
                + "the mic/input used for music streaming, so the stream to the channel is never interrupted."));
        box.addView(Ui.text(this, "Mic Talk-Through sends your real microphone into the channel by mixing it into "
                + "the SAME output the music uses \u2014 the stream keeps playing, it does not get paused or replaced."));

        toggle = Ui.button(this, "Start Listening", null, v -> toggleListen());
        box.addView(toggle, Ui.wide(this, 12));
        micToggle = Ui.button(this, "Start Talking", null, v -> toggleMic());
        box.addView(micToggle, Ui.wide(this, 4));
        showServer = Ui.button(this, "Show Full Server", null, v -> {
            String id = serverId();
            if (id == null) { warn("No bot", "Select a running server first."); return; }
            startActivity(new Intent(this, ServerViewActivity.class).putExtra("id", id));
        });
        box.addView(showServer, Ui.wide(this, 4));
        root.addView(Ui.button(this, getString(R.string.close), null, v -> finish()), Ui.wide(this, 16));
        Ui.polish(root);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadServers();
    }

    void loadServers() {
        String keep = serverId();
        servers = manager.connectedBots();
        String[] titles = new String[servers.size()];
        int sel = 0;
        for (int i = 0; i < titles.length; i++) {
            titles[i] = servers.get(i)[1];
            if (servers.get(i)[0].equals(keep)) sel = i;
        }
        ArrayAdapter<String> a = new ArrayAdapter<>(this, R.layout.big_spinner_item, titles);
        a.setDropDownViewResource(R.layout.big_spinner_dropdown_item);
        server.setAdapter(a);
        if (titles.length > 0) server.setSelection(sel);
        empty.setVisibility(titles.length == 0 ? View.VISIBLE : View.GONE);
        controls.setVisibility(titles.length == 0 ? View.GONE : View.VISIBLE);
        refresh();
    }

    String serverId() {
        if (servers == null || server == null) return null;
        int i = server.getSelectedItemPosition();
        return i >= 0 && i < servers.size() ? servers.get(i)[0] : null;
    }

    ParekoyBot bot() {
        String id = serverId();
        return id == null ? null : manager.botFor(id);
    }

    void refresh() {
        ParekoyBot bot = bot();
        boolean listening = bot != null && bot.premium.listenOn();
        boolean talking;
        synchronized (ListenActivity.class) { talking = bot != null && mics.containsKey(serverId()); }
        status.setText(Lang.ui(listening ? "Status: Listening (stream unaffected)" : "Status: Off (not listening)"));
        toggle.setText(Lang.ui(listening ? "Stop Listening" : "Start Listening"));
        micStatus.setText(Lang.ui(talking ? "Mic: Talking (stream unaffected)" : "Mic: Off (not talking)"));
        micToggle.setText(Lang.ui(talking ? "Stop Talking" : "Start Talking"));
        if (bot != null) {
            volume.show(bot.premium.listenVolume());
            gain.show(bot.premium.micGain());
        }
    }

    void toggleListen() {
        String id = serverId();
        ParekoyBot bot = bot();
        if (bot == null) { warn("No bot", "Select a running server first."); return; }
        if (!bot.premium.listenOn()) {
            ListenSpeaker sp = new ListenSpeaker();
            String err = bot.premium.setListen(true, sp);
            if (err != null) { warn("Error", "Failed to enable listen mode:\n" + err); return; }
            synchronized (ListenActivity.class) { ListenSpeaker old = speakers.put(id, sp); if (old != null) old.close(); }
        } else {
            bot.premium.setListen(false, null);
            synchronized (ListenActivity.class) { ListenSpeaker old = speakers.remove(id); if (old != null) old.close(); }
        }
        refresh();
    }

    void toggleMic() {
        String id = serverId();
        ParekoyBot bot = bot();
        if (bot == null) { warn("No bot", "Select a running server first."); return; }
        MicReader cur;
        synchronized (ListenActivity.class) { cur = mics.get(id); }
        if (cur != null) {
            stopMic(this, id, bot);
            refresh();
            return;
        }
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        startMic(id, bot);
    }

    private void startMic(String id, ParekoyBot bot) {
        // the service has to say it uses the microphone before recording, or Android silences it in the background
        BotService.setMic(this, true);
        MicReader r = new MicReader(manager, id, bot);
        Context app = getApplicationContext();
        java.lang.ref.WeakReference<ListenActivity> screen = new java.lang.ref.WeakReference<>(this);
        android.os.Handler main = new android.os.Handler(android.os.Looper.getMainLooper());
        String err = r.start(why -> main.post(() -> {
            // The recorder may fail before startMic returns, or after a replacement took over.
            synchronized (ListenActivity.class) { if (mics.get(id) != r) return; }
            stopMic(app, id, bot);
            BotManager.get(app).appLog(why);
            ListenActivity activity = screen.get();
            if (activity != null && !activity.isFinishing() && !activity.isDestroyed()) activity.refresh();
        }));
        if (err != null) {
            if (!anyMic()) BotService.setMic(this, false);
            warn("Error", "Failed to start mic talk-through:\n" + err);
            return;
        }
        synchronized (ListenActivity.class) { mics.put(id, r); }
        bot.premium.setMic(true);
        refresh();
    }

    static void stopMic(Context c, String id, ParekoyBot bot) {
        MicReader r;
        synchronized (ListenActivity.class) { r = mics.remove(id); }
        if (r != null) r.stop();
        if (bot != null) bot.premium.setMic(false);
        if (!anyMic()) BotService.setMic(c, false);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code != REQ_MIC) return;
        if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            ParekoyBot bot = bot();
            if (bot != null) startMic(serverId(), bot);
        } else {
            warn("Microphone", "Mic Talk-Through needs the microphone permission.");
        }
    }

    void warn(String title, String msg) {
        new Ui.Dialog(this).setTitle(title).setMessage(msg).setPositiveButton(R.string.ok, null).show();
    }
}
