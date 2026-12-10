package com.parekoy.android;

import androidx.test.core.app.ApplicationProvider;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Writes en.txt and template.txt of this version when -Dparekoy.exportLang is set (for the release files). */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ExportLang193Test {
    @Test public void export() throws Exception {
        String to = System.getenv("PAREKOY_EXPORT_LANG");
        if (to == null) return;
        android.content.Context c = ApplicationProvider.getApplicationContext();
        com.parekoy.bot.I18n.writeTemplate(new java.io.File(to), "1.9.3", Lang.englishStrings(c));
    }
}
