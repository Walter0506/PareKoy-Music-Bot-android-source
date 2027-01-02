package com.parekoy.android;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.parekoy.bot.Blocks;
import com.parekoy.bot.Playlists;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 2.20.13: More options, Schedule - the playlist blocks.
 *
 * Walter's own shape: a block has a start time and an end time, and it is one of two kinds - a
 * playlist link, or a JSON playlist he uploads (which lands in the Parekoy playlist folder like any
 * other playlist). Long press a block for Edit and Delete; both are also plain buttons on the row,
 * because a long press is awkward with a screen reader.
 *
 * The blocks live in Parekoy/schedule.json (Blocks), so the bots read the same file and the times
 * survive the app being closed or restarted.
 */
public class ScheduleActivity extends Activity {

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    static final int RC_FILE = 6113;

    LinearLayout list;
    /** The block being added or edited, while the time pickers run. */
    Blocks.Block editing;
    boolean editingNew;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        setTitle(R.string.schedule_title);
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        root.addView(Ui.text(this, getString(R.string.sched_hint)));

        Button add = Ui.primaryButton(this, getString(R.string.sched_add), v -> pickKind());
        add.setLayoutParams(Ui.wide(this, 12));
        root.addView(add);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list);

        Ui.polish(root);
        setContentView(scroll);
        refresh();
    }

    @Override protected void onResume() {
        super.onResume();
        refresh();   // a playlist may have been made or removed in the meantime
    }

    File scheduleFile() { return Blocks.beside(Storage.playlistDir(this)); }

    void refresh() {
        if (list == null) return;
        List<Blocks.Block> all = Blocks.load(scheduleFile());
        list.removeAllViews();
        if (all.isEmpty()) {
            list.addView(Ui.text(this, getString(R.string.sched_empty)));
            return;
        }
        for (Blocks.Block b : all) list.addView(row(b));
    }

    /** One block: its line, Edit, Delete. A long press on the card does the same as Edit. */
    View row(final Blocks.Block b) {
        LinearLayout card = Ui.card(this);
        TextView line = Ui.text(this, rowText(b));
        line.setOnLongClickListener(v -> { edit(b); return true; });
        card.addView(line);

        CheckBox on = new CheckBox(this);
        on.setChecked(b.on);
        on.setLayoutParams(Ui.wide(this, 8));
        Ui.onOff(on, getString(R.string.sched_on), null);
        on.setOnCheckedChangeListener((cb, checked) -> setOn(b, checked));
        card.addView(on);

        Button edit = Ui.button(this, getString(R.string.sched_edit), null, v -> edit(b));
        edit.setLayoutParams(Ui.wide(this, 8));
        card.addView(edit);

        Button del = Ui.button(this, getString(R.string.sched_delete), null, v -> delete(b));
        del.setLayoutParams(Ui.wide(this, 8));
        card.addView(del);
        return card;
    }

    String rowText(Blocks.Block b) {
        int total = total(b);
        String what;
        if (b.isLink()) what = getString(R.string.sched_what_link, linkName(b.source));
        else what = b.source;
        return getString(b.on ? R.string.sched_row : R.string.sched_row_off,
                b.start(), b.end(), what, Blocks.left(b, total), total);
    }

    int total(Blocks.Block b) {
        if (b.isLink()) {
            String t = b.tracks == null ? "" : b.tracks.trim();
            if (t.isEmpty() || t.equals("[]")) return 0;
            try {
                org.json.JSONArray arr = new org.json.JSONArray(t);
                return arr.length();
            } catch (Throwable e) {
                return 0;
            }
        }
        try {
            return new Playlists(Storage.playlistDir(this)).load(b.source).size();
        } catch (Throwable e) {
            return 0;
        }
    }

    /** What a link block is called on the screen: the list id when the link carries one. */
    static String linkName(String link) {
        String u = link == null ? "" : link;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("[?&]list=([A-Za-z0-9_-]+)").matcher(u);
        if (m.find()) return m.group(1);
        int q = u.indexOf('?');
        if (q >= 0) u = u.substring(0, q);
        u = u.replaceAll("/+$", "");
        int sl = u.lastIndexOf('/');
        return sl >= 0 && sl + 1 < u.length() ? u.substring(sl + 1) : u;
    }

    // ---------------------------------------------------------------- adding

    /** Add: which kind of block first. */
    void pickKind() {
        new Ui.Dialog(this)
                .setTitle(R.string.sched_add_kind)
                .setItems(new CharSequence[]{getString(R.string.sched_kind_link), getString(R.string.sched_kind_file)},
                        (d, which) -> {
                            if (which == 0) askLink(null);
                            else pickFile();
                        })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** A playlist link: the link first, then the two times. */
    void askLink(final Blocks.Block existing) {
        final EditText field = new EditText(this);
        field.setHint(R.string.sched_link_hint);
        field.setContentDescription(getString(R.string.sched_link_label));
        field.setText(existing == null ? "" : existing.source);
        LinearLayout box = Ui.dialogField(this, getString(R.string.sched_link_label), field);
        new Ui.Dialog(this)
                .setTitle(R.string.sched_kind_link)
                .setView(box)
                .setPositiveButton(R.string.sched_next, (d, w) -> {
                    String link = field.getText().toString().trim();
                    if (!link.matches("(?i)^https?://\\S+$")) {
                        Toast.makeText(this, getString(R.string.sched_link_needed), Toast.LENGTH_LONG).show();
                        return;
                    }
                    Blocks.Block b = existing == null ? newBlock() : existing;
                    b.kind = Blocks.KIND_LINK;
                    b.source = link;
                    if (existing != null) b.tracks = "";   // the link changed: fetch it again
                    editing = b;
                    editingNew = existing == null;
                    askStart(b);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /** A JSON playlist file: picked, copied into the playlist folder, then the two times. */
    void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, RC_FILE);
        } catch (Exception e) {
            Toast.makeText(this, getString(R.string.sched_file_failed), Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req != RC_FILE) { super.onActivityResult(req, res, data); return; }
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        String name = copyPlaylist(data.getData());
        if (name == null) {
            Toast.makeText(this, getString(R.string.sched_file_failed), Toast.LENGTH_LONG).show();
            return;
        }
        Blocks.Block b = newBlock();
        b.kind = Blocks.KIND_FILE;
        b.source = name;
        editing = b;
        editingNew = true;
        askStart(b);
    }

    /** Copies the picked file into the playlist folder and returns the name it got, or null. */
    String copyPlaylist(Uri uri) {
        String name = null;
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) name = c.getString(i);
            }
        } catch (Throwable ignored) { }
        if (name == null || name.trim().isEmpty()) name = "scheduled";
        name = name.replaceAll("(?i)\\.json$", "");
        name = Playlists.cleanName(name);
        if (name.isEmpty()) name = "scheduled";
        File dir = Storage.playlistDir(this);
        File out = new File(dir, name + ".json");
        for (int n = 2; out.isFile(); n++) out = new File(dir, name + " " + n + ".json");
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream o = new FileOutputStream(out)) {
            if (in == null) return null;
            byte[] buf = new byte[65536];
            int got;
            while ((got = in.read(buf)) > 0) o.write(buf, 0, got);
        } catch (Throwable e) {
            out.delete();
            return null;
        }
        String saved = out.getName().replaceAll("(?i)\\.json$", "");
        // it has to read as a playlist, or it is not worth scheduling
        try {
            if (new Playlists(dir).load(saved).isEmpty()) { out.delete(); return null; }
        } catch (Throwable e) {
            out.delete();
            return null;
        }
        return saved;
    }

    Blocks.Block newBlock() {
        Blocks.Block b = new Blocks.Block();
        b.id = UUID.randomUUID().toString();
        b.on = true;
        b.startHour = 12;
        b.startMinute = 0;
        b.endHour = 13;
        b.endMinute = 0;
        return b;
    }

    // ---------------------------------------------------------------- times and saving

    void askStart(final Blocks.Block b) {
        new TimePickerDialog(this, (view, hour, minute) -> {
            b.startHour = hour;
            b.startMinute = minute;
            askEnd(b);
        }, b.startHour, b.startMinute, true).show();
    }

    void askEnd(final Blocks.Block b) {
        new TimePickerDialog(this, (view, hour, minute) -> {
            b.endHour = hour;
            b.endMinute = minute;
            if (b.startHour == b.endHour && b.startMinute == b.endMinute) {
                Toast.makeText(this, getString(R.string.sched_times_same), Toast.LENGTH_LONG).show();
                return;
            }
            save(b, editingNew);
        }, b.endHour, b.endMinute, true).show();
    }

    void save(Blocks.Block b, boolean isNew) {
        List<Blocks.Block> all = Blocks.load(scheduleFile());
        if (isNew) {
            all.add(b);
        } else {
            for (int i = 0; i < all.size(); i++) if (all.get(i).id.equals(b.id)) all.set(i, b);
        }
        // 2.20.21: say so when the write failed, instead of claiming it was saved.
        if (!Blocks.save(scheduleFile(), all)) {
            Toast.makeText(this, getString(R.string.sched_save_failed), Toast.LENGTH_LONG).show();
            return;
        }
        editing = null;
        refresh();
        Toast.makeText(this, getString(R.string.sched_saved, b.start(), b.end()), Toast.LENGTH_LONG).show();
    }

    void edit(Blocks.Block b) {
        if (b.isLink()) {
            askLink(b);
            return;
        }
        editing = b;
        editingNew = false;
        askStart(b);   // a file block keeps its playlist; only the times are edited
    }

    void delete(final Blocks.Block b) {
        new Ui.Dialog(this)
                .setTitle(R.string.sched_delete)
                .setMessage(getString(R.string.sched_delete_confirm, b.start(), b.end()))
                .setPositiveButton(R.string.sched_delete, (d, w) -> {
                    List<Blocks.Block> all = Blocks.load(scheduleFile());
                    for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id.equals(b.id)) all.remove(i);
                    if (!Blocks.save(scheduleFile(), all)) {
                        Toast.makeText(this, getString(R.string.sched_save_failed), Toast.LENGTH_LONG).show();
                        return;
                    }
                    refresh();
                    Toast.makeText(this, getString(R.string.sched_deleted, b.start()), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    void setOn(Blocks.Block block, boolean on) {
        List<Blocks.Block> all = Blocks.load(scheduleFile());
        for (Blocks.Block b : all) if (b.id.equals(block.id)) b.on = on;
        if (!Blocks.save(scheduleFile(), all)) {
            Toast.makeText(this, getString(R.string.sched_save_failed), Toast.LENGTH_LONG).show();
            refresh();
            return;
        }
        refresh();
    }
}
