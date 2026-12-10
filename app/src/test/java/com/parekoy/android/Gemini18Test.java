package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

/** 1.8: More options, Gemini API key. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Gemini18Test {

    private static void texts(View v, List<String> out) {
        if (v instanceof TextView) out.add(((TextView) v).getText().toString());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) texts(((ViewGroup) v).getChildAt(i), out);
    }

    @Test
    public void keyIsHiddenSavedAndRemoved() {
        GeminiKeyActivity a = Robolectric.buildActivity(GeminiKeyActivity.class).setup().get();
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, a.key.getInputType() & InputType.TYPE_MASK_VARIATION);
        a.show.setChecked(true);
        assertEquals(InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD, a.key.getInputType() & InputType.TYPE_MASK_VARIATION);
        a.show.setChecked(false);
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, a.key.getInputType() & InputType.TYPE_MASK_VARIATION);
        assertNotNull(a.voice);
        assertTrue(a.voice.getText().toString().contains("Puck"));
        GeminiKeyStore.saveVoice(a, "Kore");
        GeminiKeyActivity voiceRestored = Robolectric.buildActivity(GeminiKeyActivity.class).setup().get();
        assertEquals("Kore", GeminiKeyStore.voice(voiceRestored));
        a.key.setText("AIzaTEST-key-123");
        a.save.performClick();
        assertEquals("AIzaTEST-key-123", GeminiKeyStore.load(a));
        GeminiKeyActivity b = Robolectric.buildActivity(GeminiKeyActivity.class).setup().get();
        assertEquals("AIzaTEST-key-123", b.key.getText().toString());
        b.remove.performClick();
        assertEquals("", GeminiKeyStore.load(b));
    }

    @Test
    public void screenTellsWhereToGetAKeyAndSaysNothingSecret() {
        GeminiKeyActivity a = Robolectric.buildActivity(GeminiKeyActivity.class).setup().get();
        List<String> t = new ArrayList<>();
        texts(a.getWindow().getDecorView(), t);
        String all = String.join("\n", t);
        assertTrue(all.contains("aistudio.google.com"));
        assertTrue(all.contains("free key works but has limits"));
        assertTrue(all.contains("Iran"));
        String low = all.toLowerCase();
        assertFalse(low.contains("talk-through") || low.contains("talk through") || low.contains("premium"));
    }
}
