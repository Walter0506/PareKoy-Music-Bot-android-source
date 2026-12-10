package com.parekoy.android;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/**
 * One server's log (opened from the server's long-press menu or its Log action), plus the
 * app's own lines such as yt-dlp updates, and where playlists are saved. One line per
 * item so TalkBack can read it line by line, newest at the bottom.
 */
public class LogActivity extends Activity implements BotManager.Listener {

    /** 1.9: screens follow the language picked in More options (else the phone's). */
    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(Lang.wrap(base));
    }

    public static final String EXTRA_SERVER = "server";

    private BotManager manager;
    private String server;
    private ScrollView scroll;
    private LinearLayout lines;
    private TextView folderView;
    private int shown = -1;
    private String lastLine = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        manager = BotManager.get(this);
        server = getIntent().getStringExtra(EXTRA_SERVER);
        setTitle(server == null ? getString(R.string.log) : getString(R.string.log_title, server));

        scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 16);
        root.setPadding(pad, Ui.dp(this, 8), pad, pad);
        scroll.addView(root);

        Button copy = Ui.button(this, getString(R.string.copy_log), null, v -> copy());
        root.addView(copy);
        folderView = Ui.text(this, "");
        root.addView(folderView);
        lines = new LinearLayout(this);
        lines.setOrientation(LinearLayout.VERTICAL);
        lines.setLayoutParams(Ui.wide(this, 12));
        root.addView(lines);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        manager.addListener(this);
        boolean files = Storage.hasAccess(this);
        folderView.setText(Lang.ui(getString(R.string.playlist_folder, files ? "Parekoy/playlist (Internal storage)"
                : Storage.playlistDir(this).getAbsolutePath())));
        refresh();
    }

    @Override
    protected void onPause() {
        manager.removeListener(this);
        super.onPause();
    }

    @Override public void changed() { refresh(); }

    private void refresh() {
        List<String> l = manager.logLines(server);
        String last = l.isEmpty() ? "" : l.get(l.size() - 1);
        if (l.size() == shown && last.equals(lastLine)) return;
        boolean atBottom = shown < 0 || !scroll.canScrollVertically(1);
        shown = l.size();
        lastLine = last;
        lines.removeAllViews();
        if (l.isEmpty()) {
            lines.addView(Ui.text(this, getString(R.string.log_empty)));
        }
        for (String s : l) {
            TextView t = new TextView(this);
            t.setText(Lang.logLine(s));
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            t.setTextIsSelectable(false);
            t.setFocusable(true);
            t.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
            lines.addView(t);
        }
        if (atBottom) scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    private void copy() {
        StringBuilder b = new StringBuilder();
        // 1.9.2: copied in English, so the developer can read a log from any language
        for (String s : manager.logLines(server)) b.append(s).append('\n');
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("Parekoy log", b.toString()));
        Ui.toast(this, R.string.log_copied, Toast.LENGTH_SHORT).show();
    }
}
