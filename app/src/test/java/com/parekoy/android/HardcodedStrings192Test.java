package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * 1.9.2 (Elle's ask): fails on any user-visible English the language files can't change. It runs
 * i18n/scan_hardcoded.py over the app's code: every text for a screen, dialog, toast,
 * notification, TalkBack label or the Log screen must be a line of en.txt, and none may go
 * straight into setText, setTitle, Toast.makeText and the like without the language lookup.
 * A second test plants such mistakes in a copy of the code and checks the scan catches each one.
 */
public class HardcodedStrings192Test {

    static File root() {
        File d = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (d != null && !new File(d, "i18n/scan_hardcoded.py").isFile()) d = d.getParentFile();
        if (d == null) throw new AssertionError("i18n/scan_hardcoded.py not found");
        return d;
    }

    static String[] run(String appDir) throws Exception {
        ProcessBuilder pb = new ProcessBuilder("python3", "i18n/scan_hardcoded.py").directory(root()).redirectErrorStream(true);
        if (appDir != null) pb.environment().put("PAREKOY_SCAN_APP", appDir);
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new String[]{String.valueOf(p.waitFor()), out};
    }

    @Test
    public void noHardCodedUserVisibleStrings() throws Exception {
        String[] r = run(null);
        assertEquals(r[1], "0", r[0]);
        assertTrue(r[1], r[1].contains("0 hard-coded user-visible strings"));
    }

    @Test
    public void theScanCatchesAPlantedMistake() throws Exception {
        Path copy = Files.createTempDirectory("scan");
        File src = new File(root(), "app/src/main/java/com/parekoy/android");
        for (File f : src.listFiles()) {
            if (f.getName().endsWith(".java")) Files.copy(f.toPath(), copy.resolve(f.getName()), StandardCopyOption.REPLACE_EXISTING);
        }
        try (FileOutputStream o = new FileOutputStream(copy.resolve("Planted.java").toFile())) {
            o.write(("package com.parekoy.android;\nclass Planted {\n"
                    + "  void a(android.widget.TextView tv, android.content.Context c) {\n"
                    + "    tv.setText(\"Hello there, friend\");\n"
                    + "    android.widget.Toast.makeText(c, \"Something broke badly\", 0).show();\n"
                    + "    tv.setContentDescription(\"Play button \" + 3);\n"
                    + "    tv.setText(Lang.ui(\"A line nobody listed\"));\n"
                    + "  }\n}\n").getBytes(StandardCharsets.UTF_8));
        }
        String[] r = run(copy.toString());
        assertEquals(r[1], "1", r[0]);
        String out = r[1];
        assertTrue(out, out.contains("Planted.java:4: shown without the language lookup (setText): Hello there, friend"));
        assertTrue(out, out.contains("Planted.java:5: shown without the language lookup (makeText): Something broke badly"));
        assertTrue(out, out.contains("Planted.java:6: shown without the language lookup (setContentDescription): Play button {0}"));
        assertTrue(out, out.contains("Planted.java:7: not in the language file (en.txt): A line nobody listed"));
        assertTrue(out, out.contains("7 hard-coded user-visible strings"));
    }
}
