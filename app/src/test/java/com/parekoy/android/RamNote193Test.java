package com.parekoy.android;

import static org.junit.Assert.*;

import android.app.AlertDialog;
import android.content.Context;
import android.widget.Button;
import android.widget.TextView;
import androidx.test.core.app.ApplicationProvider;
import java.lang.reflect.Field;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

/** 1.9.3: the memory note on phones with 4 GB or less, once per app version, read by TalkBack. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RamNote193Test {
    Context ctx;
    float gb; boolean lean;

    @Before public void setUp() throws Exception {
        ctx = ApplicationProvider.getApplicationContext();
        org.robolectric.shadows.ShadowEnvironment.setExternalStorageDirectory(java.nio.file.Files.createTempDirectory("sd"));
        ctx.getSharedPreferences("MainActivity", Context.MODE_PRIVATE).edit().clear().putBoolean("asked_storage", true).commit();
        Field f = BotManager.class.getDeclaredField("instance");
        f.setAccessible(true);
        f.set(null, null);
        gb = LowRam.boxGb; lean = LowRam.lean;
    }

    @After public void tearDown() { LowRam.boxGb = gb; LowRam.lean = lean; }

    private MainActivity open() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).setup().get();
        ShadowLooper.idleMainLooper();
        return a;
    }

    @Test public void threeGbPhoneGetsTheNoteOncePerVersion() {
        LowRam.boxGb = 3f; LowRam.lean = true;
        MainActivity a = open();
        AlertDialog d = a.ramDialog;
        assertNotNull(d);
        assertTrue(d.isShowing());
        String msg = ((TextView) d.findViewById(android.R.id.message)).getText().toString();
        assertTrue(msg, msg.startsWith("You have a 3 GB RAM phone. Run up to 5 bots at the same time."));
        assertTrue(msg, msg.contains("uses less memory"));
        Button ok = d.getButton(AlertDialog.BUTTON_POSITIVE);
        assertEquals(ctx.getString(R.string.ok), ok.getText().toString());
        assertTrue(d.findViewById(android.R.id.message).isFocusable() || d.findViewById(android.R.id.message).isImportantForAccessibility());
        ok.performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(d.isShowing());
        // the next start of the same version: no note
        MainActivity b = open();
        assertNull(b.ramDialog);
    }

    @Test public void fourGbPhoneWithFullSound() {
        LowRam.boxGb = 4f; LowRam.lean = false;
        String msg = ((TextView) open().ramDialog.findViewById(android.R.id.message)).getText().toString();
        assertTrue(msg, msg.startsWith("You have a 4 GB RAM phone. Run up to 4 bots at the same time."));
        assertFalse(msg, msg.contains("uses less memory"));
    }

    @Test public void biggerPhonesGetNoNote() {
        LowRam.boxGb = 6f; LowRam.lean = false;
        assertNull(open().ramDialog);
        LowRam.boxGb = 0f;   // not known
        assertNull(open().ramDialog);
    }
}
