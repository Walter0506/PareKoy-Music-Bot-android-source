package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.AlertDialog;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 0.7: the exit question on Back (Yes, No, Minimize) the way a TalkBack user meets it, and the
 * Bot admins box on the server form. Runs on the computer (Robolectric), not a phone.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ExitAndAdminsTest {

    private Context ctx;
    private final AtomicInteger exited = new AtomicInteger();

    @Before
    public void setUp() throws Exception {
        ctx = ApplicationProvider.getApplicationContext();
        java.nio.file.Path ext = java.nio.file.Files.createTempDirectory("sdcard");
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(ext);
        ServerProfile gokbu = new ServerProfile();
        gokbu.name = "Gokbu";
        gokbu.host = "gokbu.example.net";
        gokbu.tcpPort = 1666;
        gokbu.udpPort = 1666;
        ServerStore.put(ctx, gokbu);
        ctx.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit().putBoolean("asked_storage", true).apply();
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        MainActivity.exitProcess = exited::incrementAndGet; // never kill the test JVM
    }

    private MainActivity open() {
        ActivityController<MainActivity> c = Robolectric.buildActivity(MainActivity.class).setup();
        ShadowLooper.idleMainLooper();
        return c.get();
    }

    private static void buttons(View v, List<Button> out) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof Button) out.add((Button) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) buttons(g.getChildAt(i), out);
        }
    }

    private static List<Button> dialogButtons(AlertDialog d) {
        List<Button> out = new ArrayList<>();
        buttons(d.getWindow().getDecorView(), out);
        return out;
    }

    private static String title(AlertDialog d) {
        TextView t = d.getWindow().getDecorView().findViewById(android.R.id.title);
        if (t == null) t = d.findViewById(d.getContext().getResources().getIdentifier("alertTitle", "id", "android"));
        return t == null ? null : t.getText().toString();
    }

    private static String accessibilityTitle(AlertDialog d) {
        try {
            Field f = android.view.WindowManager.LayoutParams.class.getDeclaredField("accessibilityTitle");
            f.setAccessible(true);
            return String.valueOf(f.get(d.getWindow().getAttributes()));
        } catch (Exception e) {
            return "unreadable: " + e;
        }
    }

    @Test
    public void backAsksTheExitQuestion() {
        MainActivity a = open();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        AlertDialog d = a.exitDialog;
        assertNotNull(d);
        assertTrue(d.isShowing());
        assertEquals("Are you sure you want to exit Parekoy Music Bot?", title(d));
        // TalkBack announces the window title when the dialog opens
        //    (PhoneWindow.setTitle puts it in the window's accessibilityTitle)
        assertEquals("Are you sure you want to exit Parekoy Music Bot?", accessibilityTitle(d));
        List<Button> b = dialogButtons(d);
        List<String> names = new ArrayList<>();
        for (Button x : b) names.add(x.getText().toString());
        System.out.println("Exit question: " + title(d) + " buttons " + names);
        assertEquals(java.util.Arrays.asList("Yes", "No", "Minimize"), names);
        float density = ctx.getResources().getDisplayMetrics().density;
        for (Button x : b) {
            assertTrue(x.isFocusable());
            assertTrue(x.isClickable());
            assertTrue(x.getMinimumHeight() >= 48 * density);
        }
        assertFalse(a.isFinishing());
        // A second Back while it's open doesn't stack a second question
        AlertDialog first = a.exitDialog;
        a.showExitDialog();
        assertTrue(first == a.exitDialog);
    }

    @Test
    public void noClosesTheQuestion() {
        MainActivity a = open();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        a.exitDialog.findViewById(R.id.exit_no).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(a.exitDialog.isShowing());
        assertFalse(a.isFinishing());
        assertEquals(0, a.minimized);
        assertEquals(0, exited.get());
        // Back again asks again
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertTrue(a.exitDialog.isShowing());
        // Back on the question itself (cancel) is the same as No
        a.exitDialog.cancel();
        ShadowLooper.idleMainLooper();
        assertFalse(a.isFinishing());
    }

    @Test
    public void minimizeSendsTheAppToTheBackground() {
        MainActivity a = open();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        a.exitDialog.findViewById(R.id.exit_minimize).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(a.exitDialog.isShowing());
        assertEquals(1, a.minimized);
        assertFalse(a.isFinishing());
        assertEquals(0, exited.get());
        // nothing was told to stop
        assertEquals(null, Shadows.shadowOf((Application) ctx).getNextStoppedService());
    }

    @Test
    public void yesStopsEverythingAndCloses() throws Exception {
        MainActivity a = open();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        a.exitDialog.findViewById(R.id.exit_yes).performClick();
        // exitAll runs on its own thread, then the screen closes on the main thread
        long end = System.currentTimeMillis() + 5000;
        while (exited.get() == 0 && System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper(500, TimeUnit.MILLISECONDS);
            Thread.sleep(20);
        }
        assertTrue(a.isFinishing());
        assertEquals(1, exited.get());
        Intent stopped = Shadows.shadowOf((Application) ctx).getNextStoppedService();
        assertNotNull("foreground service told to stop", stopped);
        assertEquals(BotService.class.getName(), stopped.getComponent().getClassName());
        boolean logged = false;
        for (String line : BotManager.get(ctx).logLines(BotManager.APP)) if (line.contains("Exit: everything stopped")) logged = true;
        assertTrue(logged);
    }

    @Test
    public void exitQuestionPassesAccessibilityChecks() {
        MainActivity a = open();
        a.onBackPressed();
        ShadowLooper.idleMainLooper();
        View root = a.exitDialog.getWindow().getDecorView();
        root.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(1920, View.MeasureSpec.AT_MOST));
        root.layout(0, 0, root.getMeasuredWidth(), root.getMeasuredHeight());
        List<String> problems = MainScreenTest.atfProblems(root);
        System.out.println("ATF exit question: " + problems.size() + " problems");
        for (String p : problems) System.out.println("  ATF " + p);
        assertTrue(problems.toString(), problems.isEmpty());
    }

    @Test
    public void botAdminsBoxIsSavedAndKeepsTheStatus() {
        ServerProfile p = ServerStore.load(ctx).get(0);
        Intent i = new Intent(ctx, ServerEditActivity.class).putExtra(ServerEditActivity.EXTRA_ID, p.id);
        ActivityController<ServerEditActivity> c = Robolectric.buildActivity(ServerEditActivity.class, i).setup();
        ServerEditActivity e = c.get();
        EditText admins = null;
        List<View> all = new ArrayList<>();
        collect(e.getWindow().getDecorView(), all);
        for (View v : all) {
            if (v instanceof EditText && "Bot admins".equals(Ui.labelOf(v))) admins = (EditText) v; // 1.5: its visible label
        }
        if (admins == null) for (View v : all) {
            if (v instanceof EditText && "Only they can use st, lock, unlock and rs".equals(String.valueOf(((EditText) v).getHint()))) admins = (EditText) v;
        }
        assertNotNull("Bot admins box", admins);
        System.out.println("Bot admins box: label=" + Ui.labelOf(admins) + " hint=" + admins.getHint());
        admins.setText(" elle, Tester ");
        // the bot saved a status with st while this form was open
        ServerProfile stored = ServerStore.get(ctx, p.id);
        stored.status = "Chill vibes";
        ServerStore.put(ctx, stored);
        boolean saved = false;
        for (View v : all) {
            if (v instanceof Button && "Save".contentEquals(((Button) v).getText())) { v.performClick(); saved = true; }
        }
        assertTrue(saved);
        ServerProfile after = ServerStore.get(ctx, p.id);
        assertEquals("elle, Tester", after.admins);
        assertEquals("Chill vibes", after.status);
        assertEquals(java.util.Arrays.asList("elle", "Tester"), after.toConfig().admins);
        assertEquals("Chill vibes", after.toConfig().status);
        // servers saved by 0.6 have no admins and no status
        ServerProfile old = new ServerProfile();
        assertEquals("", old.admins);
        assertEquals("", old.toConfig().status);
        assertTrue(old.toConfig().admins.isEmpty());
    }

    /** 0.8: v saves the volume into the server while the bot runs. An Edit form opened before
     *  that must not put the old volume back; a volume typed into the box still wins. */
    @Test
    public void volumeFromVIsKeptByTheEditForm() {
        ServerProfile p = ServerStore.load(ctx).get(0);
        int before = p.volume;
        for (int round = 0; round < 2; round++) {
            Intent i = new Intent(ctx, ServerEditActivity.class).putExtra(ServerEditActivity.EXTRA_ID, p.id);
            ServerEditActivity e = Robolectric.buildActivity(ServerEditActivity.class, i).setup().get();
            List<View> all = new ArrayList<>();
            collect(e.getWindow().getDecorView(), all);
            EditText vol = null;
            for (View v : all) {
                if (v instanceof EditText && "Volume".equals(Ui.labelOf(v))) vol = (EditText) v; // 1.5: its visible label
            }
            assertNotNull("Volume box", vol);
            System.out.println("Volume box: label=" + Ui.labelOf(vol) + " text=" + vol.getText());
            // the bot got "v 25" while the form was open (BotManager's volume event)
            ServerProfile stored = ServerStore.get(ctx, p.id);
            stored.volume = 25;
            ServerStore.put(ctx, stored);
            if (round == 1) vol.setText("70"); // second time the user types a volume
            for (View v : all) if (v instanceof Button && "Save".contentEquals(((Button) v).getText())) v.performClick();
            ServerProfile after = ServerStore.get(ctx, p.id);
            System.out.println("round " + round + ": opened at " + (round == 0 ? before : 25) + ", saved " + after.volume);
            assertEquals(round == 0 ? 25 : 70, after.volume);
            assertEquals(round == 0 ? 25 : 70, after.toConfig().volume);
        }
    }

    /** 0.9: xf is saved with the server. A server saved by 0.8 (no crossfade in its JSON) starts at
     *  Python's 10 seconds, and saving the Edit form keeps a crossfade xf set while it was open. */
    @Test
    public void crossfadeFromXfIsKeptAndOldServersStartAtTen() throws Exception {
        ServerProfile p = ServerStore.load(ctx).get(0);
        org.json.JSONObject old = p.toJson();
        old.remove("crossfade");
        assertEquals(10.0, ServerProfile.fromJson(old).crossfade, 0.0);
        assertEquals(10.0, ServerProfile.fromJson(old).toConfig().crossfade, 0.0);
        Intent i = new Intent(ctx, ServerEditActivity.class).putExtra(ServerEditActivity.EXTRA_ID, p.id);
        ServerEditActivity e = Robolectric.buildActivity(ServerEditActivity.class, i).setup().get();
        List<View> all = new ArrayList<>();
        collect(e.getWindow().getDecorView(), all);
        ServerProfile stored = ServerStore.get(ctx, p.id);
        stored.crossfade = 4.5;   // the bot got "xf 4.5" while the form was open
        ServerStore.put(ctx, stored);
        for (View v : all) if (v instanceof Button && "Save".contentEquals(((Button) v).getText())) v.performClick();
        ServerProfile after = ServerStore.get(ctx, p.id);
        System.out.println("crossfade after Save: " + after.crossfade);
        assertEquals(4.5, after.crossfade, 0.0);
        assertEquals(4.5, after.toConfig().crossfade, 0.0);
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }
}
