package com.parekoy.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.parekoy.bot.ParekoyBot;
import com.parekoy.bot.Premium;

import java.util.List;

/**
 * Python's MergeServerDialog ("Premium Feature - Merge Server (Bridge)"): a two-way voice bridge
 * between two running servers. 0.21 wrote it; 0.22 opens it from More options and copies Python's
 * texts, messages and per-bridge volume and mute.
 */
public class MergeActivity extends Activity {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    static final String DASH = "\u2014";
    static final String TITLE = "Premium Feature \u2014 Merge Server (Bridge)";
    static final String INTRO = "Merge Server \u2014 bridge Server A and Server B so they share a two-way "
            + "voice connection, as if it were a single conversation.";
    // Python's note without the virtual cable part: on a phone the bot mixes the other side in itself
    static final String NOTE = "Both servers must be CONNECTED (Running) before they can be bridged. "
            + "Only one bridge is allowed per server at a time.";
    static final String TAG = " [already bridged]";

    BotManager manager;
    Spinner serverA, serverB;
    List<String[]> servers;
    TextView status, volLabel, empty;
    EqualizerActivity.Slider volume;
    CheckBox mute, muteA, muteB;
    View controls;
    /** For the tests: the last message box. */
    AlertDialog lastDialog;
    private boolean quiet;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(Lang.ui(TITLE));
        manager = BotManager.get(this);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 4), pad, pad);
        scroll.addView(root);
        root.addView(Ui.text(this, INTRO));
        empty = Ui.text(this, "You need TWO CONNECTED (Running) servers before using Merge Server. "
                + "Connect both first, then try again.");
        root.addView(empty);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        controls = box;
        root.addView(box);
        AdapterView.OnItemSelectedListener sel = new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { if (!quiet) refresh(); }
            @Override public void onNothingSelected(AdapterView<?> p) { if (!quiet) refresh(); }
        };
        serverA = spinner(box, "Server A:", "Server A", sel);
        serverB = spinner(box, "Server B:", "Server B", sel);

        status = Ui.text(this, "Status: Not bridged.");
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(status, Ui.wide(this, 8));
        volLabel = Ui.text(this, Lang.fmt("Bridge Volume is {0}%:", Premium.BRIDGE_DEFAULT_VOLUME));
        volLabel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(volLabel, Ui.wide(this, 8));
        volume = new EqualizerActivity.Slider(this, "Bridge", 1, 100, 1, v -> (int) v + "%",
                v -> onVolume((int) v), "Bridge volume");
        box.addView(volume.row);
        box.addView(Ui.text(this, NOTE), Ui.wide(this, 8));
        box.addView(Ui.button(this, "Start Bridge", null, v -> start()), Ui.wide(this, 12));
        box.addView(Ui.button(this, "Stop Bridge", null, v -> stop()), Ui.wide(this, 4));
        mute = new CheckBox(this);
        // 1.5: "Mute Bridge: On" / "Off" in words
        Ui.onOff(mute, "Mute Bridge", (c, on) -> { if (!quiet) onMute(); });
        mute.setContentDescription(Lang.ui("Mute Bridge \u2014 silence audio between the two bridged bots"));
        box.addView(mute, Ui.wide(this, 4));
        // 2.5: one direction each, so he can stop one side being heard on the other and leave the
        // other side playing. The spoken description carries the direction; the visible label is
        // his own wording.
        muteA = new CheckBox(this);
        Ui.onOff(muteA, "Mute Server A", (c, on) -> { if (!quiet) onMuteSide(true); });
        muteA.setContentDescription(Lang.ui("Mute Server A \u2014 the people on Server A are no longer heard on Server B"));
        box.addView(muteA, Ui.wide(this, 4));
        muteB = new CheckBox(this);
        Ui.onOff(muteB, "Mute Server B", (c, on) -> { if (!quiet) onMuteSide(false); });
        muteB.setContentDescription(Lang.ui("Mute Server B \u2014 the people on Server B are no longer heard on Server A"));
        box.addView(muteB, Ui.wide(this, 4));
        root.addView(Ui.button(this, getString(R.string.close), null, v -> finish()), Ui.wide(this, 16));
        Ui.polish(root);
        setContentView(scroll);
        if (b == null) lastDialog = box("Note", NOTE);   // Python shows its note as the dialog opens
    }

    private Spinner spinner(LinearLayout box, String label, String desc, AdapterView.OnItemSelectedListener l) {
        TextView t = Ui.text(this, label);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        box.addView(t);
        Spinner s = new Spinner(this);
        s.setContentDescription(Lang.ui(desc));
        s.setMinimumHeight(Ui.dp(this, 48));
        s.setOnItemSelectedListener(l);
        box.addView(s, Ui.wide(this, 2));
        return s;
    }

    @Override
    protected void onResume() {
        super.onResume();
        reloadChoices();
        refresh();
    }

    /** Python _running_server_choices + _reload_choices: running servers, " [already bridged]" on bridged ones,
     *  and the same servers stay selected. */
    void reloadChoices() {
        String a = id(serverA), b = id(serverB);
        servers = manager.connectedBots();
        String[] titles = new String[servers.size()];
        int ia = 0, ib = titles.length > 1 ? 1 : 0;
        for (int i = 0; i < titles.length; i++) {
            String sid = servers.get(i)[0];
            ParekoyBot bot = manager.botFor(sid);
            titles[i] = servers.get(i)[1] + (bot != null && bot.premium.bridged() ? " " + Lang.ui(TAG.trim()) : "");
            if (sid.equals(a)) ia = i;
            if (sid.equals(b)) ib = i;
        }
        quiet = true;
        for (Spinner s : new Spinner[]{serverA, serverB}) {
            ArrayAdapter<String> ad = new ArrayAdapter<>(this, R.layout.big_spinner_item, titles);
            ad.setDropDownViewResource(R.layout.big_spinner_dropdown_item);
            s.setAdapter(ad);
        }
        if (titles.length > 0) { serverA.setSelection(ia); serverB.setSelection(ib); }
        quiet = false;
        empty.setVisibility(titles.length == 0 ? View.VISIBLE : View.GONE);
        controls.setVisibility(titles.length == 0 ? View.GONE : View.VISIBLE);
    }

    String id(Spinner s) {
        if (servers == null || s == null) return null;
        int i = s.getSelectedItemPosition();
        return i >= 0 && i < servers.size() ? servers.get(i)[0] : null;
    }

    ParekoyBot bot(Spinner s) {
        String id = id(s);
        return id == null ? null : manager.botFor(id);
    }

    /** Python _refresh_status. */
    void refresh() {
        ParekoyBot a = bot(serverA);
        int v;
        quiet = true;
        if (a != null && a.premium.bridged()) {
            boolean muted = a.premium.bridgeMuted();
            boolean aMuted = a.premium.bridgeOutMuted();
            ParekoyBot partner = a.premium.bridgePartner();
            boolean bMuted = partner != null && partner.premium.bridgeOutMuted();
            String with = a.premium.bridgePartnerName();
            if (muted) status.setText(Lang.fmt("Status: BRIDGED with '{0}'. (Muted)", with));
            else if (aMuted && bMuted) status.setText(Lang.fmt("Status: BRIDGED with '{0}'. (Server A and B muted)", with));
            else if (aMuted) status.setText(Lang.fmt("Status: BRIDGED with '{0}'. (Server A muted)", with));
            else if (bMuted) status.setText(Lang.fmt("Status: BRIDGED with '{0}'. (Server B muted)", with));
            else status.setText(Lang.fmt("Status: BRIDGED with '{0}'.", with));
            v = a.premium.bridgeVolume();
            mute.setEnabled(true);
            mute.setChecked(muted);
            muteA.setEnabled(true);
            muteA.setChecked(aMuted);
            muteB.setEnabled(true);
            muteB.setChecked(bMuted);
        } else {
            status.setText(Lang.ui("Status: Not bridged."));
            v = Premium.BRIDGE_DEFAULT_VOLUME;
            mute.setChecked(false);
            mute.setEnabled(false);
            muteA.setChecked(false);
            muteA.setEnabled(false);
            muteB.setChecked(false);
            muteB.setEnabled(false);
        }
        quiet = false;
        volLabel.setText(Lang.fmt("Bridge Volume is {0}%:", v));
        volume.show(v);
    }

    void onVolume(int v) {
        volLabel.setText(Lang.fmt("Bridge Volume is {0}%:", v));
        ParekoyBot a = bot(serverA);
        if (a != null && a.premium.bridged()) a.premium.setBridgeVolume(v);
    }

    void onMute() {
        ParekoyBot a = bot(serverA);
        if (a == null || !a.premium.bridged()) {
            lastDialog = box("No active bridge", "Select a bridged server first.");
            refresh();
            return;
        }
        String err = a.premium.toggleBridgeMute();
        if (err != null) lastDialog = box("Mute Bridge", err);
        refresh();
    }

    /** 2.5: mute one direction. Server A is the one in the Server A picker, whose people go out on
     *  the other server; Server B is its partner. The bridge stays up and the volume is untouched. */
    void onMuteSide(boolean serverASide) {
        ParekoyBot a = bot(serverA);
        if (a == null || !a.premium.bridged()) {
            lastDialog = box("No active bridge", "Select a bridged server first.");
            refresh();
            return;
        }
        Premium target = serverASide ? a.premium
                : (a.premium.bridgePartner() == null ? null : a.premium.bridgePartner().premium);
        if (target == null) { refresh(); return; }
        boolean want = serverASide ? muteA.isChecked() : muteB.isChecked();
        String err = target.setBridgeOutMuted(want);
        if (err != null) lastDialog = box(serverASide ? "Mute Server A" : "Mute Server B", err);
        refresh();
    }

    void start() {
        reloadChoices();
        ParekoyBot a = bot(serverA), b = bot(serverB);
        if (a == null || b == null) {
            lastDialog = box("Missing selection", "Select two running servers (Server A and Server B).");
            return;
        }
        String err = Premium.startBridge(a, b);
        if (err == null) {
            reloadChoices();
            refresh();
            lastDialog = box("Merge Server", Premium.bridgedMessage(a, b));
        } else {
            lastDialog = box("Bridge Error", err);
        }
    }

    void stop() {
        ParekoyBot a = bot(serverA);
        if (a == null) { lastDialog = box("Missing selection", "Select a server first."); return; }
        String err = a.premium.stopBridge();
        reloadChoices();
        refresh();
        if (err != null) lastDialog = box("Bridge", err);
    }

    AlertDialog box(String title, String msg) {
        return new Ui.Dialog(this).setTitle(title).setMessage(msg).setPositiveButton(R.string.ok, null).show();
    }
}
