package com.parekoy.android;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import com.parekoy.bot.ParekoyBot;
import com.parekoy.bot.Premium;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 0.21: Python's Full Server View: the server's channels and users, updated as people come and go, with
 * the context menu (follow, move, kick, jail, voice, PM), Upload File..., Broadcast Message..., the PM box
 * with its history, and "Announce user activity" (read out by TalkBack here, NVDA in Python).
 */
public class ServerViewActivity extends Activity implements Premium.Watcher {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    private static final int REQ_FILE = 31;
    String serverId;
    ParekoyBot bot;
    ListView list;
    ArrayAdapter<Premium.Node> adapter;
    final List<Premium.Node> nodes = new ArrayList<>();
    TextView history;
    EditText to, message;
    final Handler ui = new Handler(Looper.getMainLooper());
    private boolean refreshQueued;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        serverId = getIntent().getStringExtra("id");
        bot = serverId == null ? null : BotManager.get(this).botFor(serverId);
        if (bot == null) { Ui.toast(this, "Server not found or not running.", Toast.LENGTH_SHORT).show(); finish(); return; }
        setTitle(Lang.ui("Full Server View"));
        installAnnouncer(getApplicationContext());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 12);
        root.setPadding(pad, Ui.dp(this, 4), pad, pad);

        TextView head = Ui.heading(this, "Channels and Users (real-time \u2014 automatically updates on login/logout/talking):", 16);
        head.setLayoutParams(Ui.wide(this, 4));
        root.addView(head);
        list = new ListView(this);
        adapter = new ArrayAdapter<Premium.Node>(this, android.R.layout.simple_list_item_1, nodes) {
            @Override public View getView(int pos, View v, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, v, parent);
                Premium.Node n = getItem(pos);
                t.setPadding(Ui.dp(ServerViewActivity.this, 8 + 16 * n.depth), t.getPaddingTop(), t.getPaddingRight(), t.getPaddingBottom());
                t.setText(n.label);
                t.setContentDescription(Lang.ui((n.channel ? "Channel, " : "") + n.label));
                return t;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> openMenu(nodes.get(pos)));
        list.setOnItemLongClickListener((p, v, pos, id) -> { openMenu(nodes.get(pos)); return true; });
        root.addView(list, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout row1 = row(root);
        row1.addView(Ui.button(this, "Refresh", null, v -> refresh()), weight());
        row1.addView(Ui.button(this, "Upload File...", null, v -> pickFile()), weight());
        LinearLayout row2 = row(root);
        row2.addView(Ui.button(this, "Broadcast Message...", null, v -> broadcast()), weight());
        row2.addView(Ui.button(this, "Release...", "Release from jail", v -> releaseDialog()), weight());

        CheckBox ann = new CheckBox(this);
        ann.setChecked(Extras.announce(this, serverId));
        bot.premium.announceEvents = ann.isChecked();
        Ui.onOff(ann, "Announce user activity to my screen reader (TalkBack)",
                (c, on) -> { Extras.setAnnounce(this, serverId, on); bot.premium.announceEvents = on; });
        root.addView(ann, Ui.wide(this, 2));

        history = new TextView(this);
        history.setTextSize(14);
        history.setMaxLines(4);
        history.setVerticalScrollBarEnabled(true);
        history.setMovementMethod(new android.text.method.ScrollingMovementMethod());
        history.setContentDescription(null);
        root.addView(history, Ui.wide(this, 4));
        // 1.5: visible labels above both boxes (they stay while typing), read with the box by TalkBack
        to = (EditText) Ui.field(this, root, "To", "Username or nickname. Leave blank to message the bot's current channel.",
                "", InputType.TYPE_CLASS_TEXT);
        TextView ml = Ui.label(this, "Message");
        root.addView(ml);
        LinearLayout row3 = row(root);
        message = new EditText(this);
        message.setId(View.generateViewId());
        message.setSingleLine(true);
        Ui.styleField(message);
        ml.setLabelFor(message.getId());
        message.setOnEditorActionListener((v, a, e) -> { sendPm(); return true; });
        row3.addView(message, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 3f));
        row3.addView(Ui.button(this, "Send", "Send message", v -> sendPm()), weight());
        Ui.polish(root);
        setContentView(root);

        List<String> h = bot.premium.pmHistory();
        history.setText(android.text.TextUtils.join("\n", h));
        bot.premium.addWatcher(this);
        refresh();
    }

    @Override
    protected void onDestroy() {
        if (bot != null) bot.premium.removeWatcher(this);
        super.onDestroy();
    }

    private LinearLayout row(LinearLayout root) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        root.addView(r, Ui.wide(this, 2));
        return r;
    }

    private static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
    }

    /** Python's _announce goes to NVDA; here it is a TalkBack announcement. */
    static void installAnnouncer(Context app) {
        if (Premium.announcer != null) return;
        Handler h = new Handler(Looper.getMainLooper());
        Premium.announcer = text -> h.post(() -> {
            AccessibilityManager am = (AccessibilityManager) app.getSystemService(ACCESSIBILITY_SERVICE);
            if (am == null || !am.isEnabled()) return;
            AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_ANNOUNCEMENT);
            e.getText().add(text);
            e.setPackageName(app.getPackageName());
            e.setClassName(ServerViewActivity.class.getName());
            am.sendAccessibilityEvent(e);
        });
    }

    // ------------------------------------------------------------------ the tree

    @Override public void serverChanged() {
        ui.post(() -> {
            if (refreshQueued) return;
            refreshQueued = true;
            ui.postDelayed(() -> { refreshQueued = false; refresh(); }, 300);
        });
    }

    @Override public void pm(String line) {
        ui.post(() -> {
            history.append(history.length() == 0 ? line : "\n" + line);
            history.announceForAccessibility(line);
        });
    }

    private boolean refreshInFlight, refreshAgain;

    /** 1.9.22: one look at the server at a time, and only the newest answer is shown. Before, every
     *  trigger started another thread and a slower, older answer could land last and put a stale list
     *  on screen (with TalkBack reading the old order again). */
    void refresh() {
        if (isFinishing() || isDestroyed()) return;
        synchronized (this) {
            if (refreshInFlight) { refreshAgain = true; return; }
            refreshInFlight = true;
        }
        new Thread(() -> {
            List<Premium.Node> t = bot.premium.tree();
            ui.post(() -> {
                boolean again;
                synchronized (ServerViewActivity.this) { refreshInFlight = false; again = refreshAgain; refreshAgain = false; }
                if (!isFinishing() && !isDestroyed() && !same(t)) {
                    nodes.clear();
                    nodes.addAll(t);
                    adapter.notifyDataSetChanged();
                }
                if (again) refresh();
            });
        }, "server-view").start();
    }

    private boolean same(List<Premium.Node> t) {
        if (t.size() != nodes.size()) return false;
        for (int i = 0; i < t.size(); i++)
            if (!t.get(i).label.equals(nodes.get(i).label) || t.get(i).id != nodes.get(i).id) return false;
        return true;
    }

    void openMenu(Premium.Node n) {
        if (n.channel) {
            new Ui.Dialog(this).setTitle(n.name)
                    .setItems(new String[]{"Join This Channel"}, (d, w) -> join(n))
                    .setNegativeButton(Lang.ui("Cancel"), null).show();
            return;
        }
        boolean following = bot.premium.isFollowing(n.id);
        boolean off = bot.premium.voiceUnsubscribed(n.id);
        String[] items = {
                following ? "Stop Following" : "Follow This User",
                "Move to Another Channel...",
                "Kick From Channel",
                "Kick From Server",
                "Jail...",
                "Release...",
                off ? "Subscribe Voice (Hear Them Again)" : "Unsubscribe Voice (Don't Hear Them)",
                "Use for Private Message"};
        new Ui.Dialog(this).setTitle(Lang.ui("\u2014 " + n.name + " \u2014"))
                .setItems(items, (d, w) -> {
                    switch (w) {
                        case 0: bot.premium.toggleFollow(n.id, this::result); break;
                        case 1: moveDialog(n); break;
                        case 2: confirm("Kick " + n.name + " from their channel?", () -> bot.premium.kickFromChannel(n.id, this::result)); break;
                        case 3: confirm("Kick " + n.name + " from the WHOLE SERVER?", () -> bot.premium.kickFromServer(n.id, this::result)); break;
                        case 4: jailDialog(n); break;
                        case 5: releaseDialog(); break;
                        case 6: bot.premium.toggleVoice(n.id, this::result); break;
                        default: to.setText(n.name); message.requestFocus(); break;
                    }
                })
                .setNegativeButton(Lang.ui("Cancel"), null).show();
    }

    /** Results come from the bot's thread. */
    void result(boolean ok, String msg) {
        ui.post(() -> {
            if (msg != null && !msg.isEmpty() && !"ok".equals(msg)) {
                if (ok) Ui.toast(this, msg, Toast.LENGTH_LONG).show();
                else info("Error", msg);
            }
            refresh();
        });
    }

    void join(Premium.Node n) {
        new Thread(() -> {
            boolean pw = bot.premium.channelHasPassword(n.id);
            ui.post(() -> {
                if (!pw) { bot.premium.join(n.id, "", this::result); return; }
                EditText e = field("Channel password", true);
                new Ui.Dialog(this).setTitle(Lang.fmt("Join {0}", n.name)).setMessage("This channel has a password:")
                        .setView(Ui.dialogField(this, "Channel password", e))
                        .setPositiveButton(R.string.ok, (d, w) -> bot.premium.join(n.id, e.getText().toString(), this::result))
                        .setNegativeButton(Lang.ui("Cancel"), null).show();
            });
        }).start();
    }

    void moveDialog(Premium.Node n) {
        new Thread(() -> {
            List<String[]> ch = bot.premium.channelPaths();
            String[] names = new String[ch.size()];
            for (int i = 0; i < names.length; i++) names[i] = ch.get(i)[1];
            ui.post(() -> new Ui.Dialog(this).setTitle(Lang.fmt("Move {0} to:", n.name))
                    .setItems(names, (d, w) -> bot.premium.move(n.id, Integer.parseInt(ch.get(w)[0]), this::result))
                    .setNegativeButton(Lang.ui("Cancel"), null).show());
        }).start();
    }

    void jailDialog(Premium.Node n) {
        LinearLayout box = box();
        box.addView(Ui.text(this, "Send " + n.name + " to jail for how many minutes? (e.g. type 20 for 20 minutes)"));
        EditText min = field("Minutes", false);
        min.setInputType(InputType.TYPE_CLASS_NUMBER);
        labelled(box, "Minutes", min);
        box.addView(Ui.text(this, "Reason/message to send them (optional \u2014 they will see this in the PM):"));
        EditText reason = field("Reason", false);
        labelled(box, "Reason", reason);
        new Ui.Dialog(this).setTitle(Lang.fmt("Jail {0}", n.name)).setView(box)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    int m;
                    try { m = Integer.parseInt(min.getText().toString().trim()); } catch (Exception e) { m = 0; }
                    if (m <= 0) { info("Jail", "Please type a number of minutes greater than 0."); return; }
                    bot.premium.jail(n.id, m, reason.getText().toString(), this::result);
                })
                .setNegativeButton(Lang.ui("Cancel"), null).show();
    }

    void releaseDialog() {
        new Thread(() -> {
            List<String[]> j = bot.premium.jailed();
            ui.post(() -> {
                if (j.isEmpty()) { info("Release", "Nobody is in jail right now."); return; }
                String[] names = new String[j.size()];
                boolean[] checked = new boolean[j.size()];
                for (int i = 0; i < names.length; i++) names[i] = j.get(i)[1];
                new Ui.Dialog(this).setTitle(Lang.ui("Release from Jail"))
                        .setMultiChoiceItems(names, checked, (d, w, on) -> checked[w] = on)
                        .setPositiveButton("Release", (d, w) -> {
                            for (int i = 0; i < checked.length; i++) if (checked[i]) bot.premium.release(j.get(i)[0], this::result);
                        })
                        .setNeutralButton("Edit Jail Sentence...", (d, w) -> {
                            int one = -1, count = 0;
                            for (int i = 0; i < checked.length; i++) if (checked[i]) { one = i; count++; }
                            if (count != 1) { info("Edit Jail Sentence", "Check exactly one person to edit (uncheck the others first)."); return; }
                            editDialog(j.get(one));
                        })
                        .setNegativeButton(Lang.ui("Cancel"), null).show();
            });
        }).start();
    }

    void editDialog(String[] entry) {
        LinearLayout box = box();
        box.addView(Ui.text(this, entry[1] + "\nWhat would you like to do?"));
        EditText min = field("Minutes to add or take away", false);
        min.setInputType(InputType.TYPE_CLASS_NUMBER);
        labelled(box, "Minutes to add or take away", min);
        box.addView(Ui.text(this, "Reason (required \u2014 sent to them as a PM, and logged):"));
        EditText reason = field("Reason", false);
        labelled(box, "Reason", reason);
        AlertDialog d = new Ui.Dialog(this).setTitle(Lang.ui("Edit Jail Sentence")).setView(box)
                .setPositiveButton("Increase Jail Time", null)
                .setNeutralButton("Decrease Jail Time", null)
                .setNegativeButton(Lang.ui("Cancel"), null).create();
        d.setOnShowListener(x -> {
            View.OnClickListener go = v -> {
                int m;
                try { m = Integer.parseInt(min.getText().toString().trim()); } catch (Exception e) { m = 0; }
                String r = reason.getText().toString().trim();
                if (m <= 0) { Ui.toast(this, "Type the number of minutes.", Toast.LENGTH_SHORT).show(); return; }
                if (r.isEmpty()) { Ui.toast(this, "A reason is required.", Toast.LENGTH_SHORT).show(); return; }
                boolean up = v == d.getButton(AlertDialog.BUTTON_POSITIVE);
                bot.premium.editJail(entry[0], up ? m : -m, r, this::result);
                d.dismiss();
            };
            d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(go);
            d.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(go);
        });
        d.show();
    }

    void broadcast() {
        EditText e = field("Broadcast message", false);
        new Ui.Dialog(this).setTitle(Lang.ui("Broadcast Message")).setMessage("Message to send to the whole server:")
                .setView(Ui.dialogField(this, "Broadcast message", e))
                .setPositiveButton("Send", (d, w) -> {
                    String t = e.getText().toString().trim();
                    if (!t.isEmpty()) bot.premium.broadcast(t, (ok, msg) -> result(ok, ok ? "Broadcast sent." : msg));
                })
                .setNegativeButton(Lang.ui("Cancel"), null).show();
    }

    void sendPm() {
        String t = message.getText().toString().trim();
        if (t.isEmpty()) { Ui.toast(this, "Type a message first.", Toast.LENGTH_SHORT).show(); return; }
        String target = to.getText().toString();
        bot.premium.sendPm(target, t, (ok, msg) -> ui.post(() -> {
            if (!ok) { info("Error", msg); return; }
            message.setText("");
            if (target.trim().isEmpty()) Ui.toast(this, "Sent to the bot's channel.", Toast.LENGTH_SHORT).show();
        }));
    }

    // ------------------------------------------------------------------ Upload File...

    void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        try { startActivityForResult(i, REQ_FILE); }
        catch (Exception e) { info("Upload File", "No file picker is available on this phone."); }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FILE || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Ui.toast(this, "Uploading...", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            try {
                String name = displayName(uri);
                File dir = new File(getCacheDir(), "upload");
                dir.mkdirs();
                File f = new File(dir, name);
                try (InputStream in = getContentResolver().openInputStream(uri); FileOutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                }
                bot.premium.upload(f, (ok, msg) -> { result(ok, msg); if (f.exists()) f.delete(); });
            } catch (Exception e) {
                result(false, "Could not read that file: " + e.getMessage());
            }
        }).start();
    }

    private String displayName(Uri uri) {
        String name = null;
        try (Cursor c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Exception ignored) { }
        if (name == null || name.trim().isEmpty()) name = "upload.bin";
        return name.replace('/', '_').replace('\\', '_');
    }

    // ------------------------------------------------------------------ small helpers

    private LinearLayout box() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = Ui.dp(this, 20);
        box.setPadding(p, Ui.dp(this, 8), p, 0);
        return box;
    }

    /** 1.5: a text box with a visible, bordered look; its label goes above it (labelled, dialogField). */
    private EditText field(String desc, boolean password) {
        EditText e = new EditText(this);
        e.setId(View.generateViewId());
        e.setSingleLine(true);
        if (password) e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        Ui.styleField(e);
        return e;
    }

    /** 1.5: label above the box, tied to it for TalkBack. */
    private void labelled(LinearLayout box, String label, EditText e) {
        TextView l = Ui.label(this, label);
        box.addView(l);
        box.addView(e, Ui.wide(this, 4));
        l.setLabelFor(e.getId());
    }

    void confirm(String q, Runnable yes) {
        new Ui.Dialog(this).setMessage(q).setPositiveButton(Lang.ui("Yes"), (d, w) -> yes.run())
                .setNegativeButton(Lang.ui("No"), null).show();
    }

    void info(String title, String msg) {
        new Ui.Dialog(this).setTitle(title).setMessage(msg).setPositiveButton(R.string.ok, null).show();
    }
}
