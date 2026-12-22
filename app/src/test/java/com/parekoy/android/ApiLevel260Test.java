package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 2.6: Parekoy runs on Android 7 (minSdk 24). java.nio.file only came with Android 8 and calling
 * it there closes the app, which is why core's Compat class exists; Matcher.replaceAll with a
 * lambda only came with Android 14 (API 34) and made every entity decode throw NoSuchMethodError
 * on everything older. This fails if either comes back into the app's own code.
 */
public class ApiLevel260Test {

    static File root() {
        File d = new File(System.getProperty("user.dir")).getAbsoluteFile();
        while (d != null && !new File(d, "i18n/scan_hardcoded.py").isFile()) d = d.getParentFile();
        if (d == null) throw new AssertionError("the tree root was not found (i18n/scan_hardcoded.py)");
        return d;
    }

    static List<File> sourcesIn(File dir) {
        List<File> out = new ArrayList<>();
        File[] fs = dir.listFiles();
        if (fs == null) return out;
        for (File f : fs) {
            if (f.isDirectory()) out.addAll(sourcesIn(f));
            else if (f.getName().endsWith(".java")) out.add(f);
        }
        return out;
    }

    static List<File> appSources() {
        File r = root();
        List<File> files = new ArrayList<>();
        files.addAll(sourcesIn(new File(r, "core/src/main/java")));
        files.addAll(sourcesIn(new File(r, "app/src/main/java")));
        return files;
    }

    static String text(File f) throws Exception {
        return new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    /** Lines that use one of the forbidden calls, as "file:line: text". Comments are skipped. */
    static List<String> offenders(List<File> files, String[] forbidden) throws Exception {
        List<String> out = new ArrayList<>();
        for (File f : files) {
            List<String> lines = Arrays.asList(text(f).split("\n", -1));
            for (int i = 0; i < lines.size(); i++) {
                String trimmed = lines.get(i).trim();
                if (trimmed.startsWith("*") || trimmed.startsWith("//")) continue;
                for (String bad : forbidden) {
                    if (lines.get(i).contains(bad)) out.add(f.getName() + ":" + (i + 1) + ": " + trimmed);
                }
            }
        }
        return out;
    }

    /** Lines that hand a lambda to replaceAll, which only exists from Android 14 (API 34). */
    static List<String> lambdaReplaceAll(List<File> files) throws Exception {
        List<String> out = new ArrayList<>();
        for (File f : files) {
            for (String line : text(f).split("\n", -1)) {
                if (line.contains(".replaceAll(") && line.contains("->")) out.add(f.getName() + ": " + line.trim());
            }
        }
        return out;
    }

    static final String[] NOT_ON_ANDROID_7 = {"java.nio.file.Files", "java.nio.file.Paths", ".toPath()"};

    @Test
    public void noJavaNioFileInTheApp() throws Exception {
        List<File> files = appSources();
        assertTrue("no main sources found", files.size() > 50);
        List<String> bad = offenders(files, NOT_ON_ANDROID_7);
        assertEquals("java.nio.file is not on Android 7; use Compat.readAllBytes or Storage.readAllBytes: " + bad,
                0, bad.size());
    }

    @Test
    public void noLambdaReplaceAll() throws Exception {
        List<String> bad = lambdaReplaceAll(appSources());
        assertEquals("Matcher.replaceAll(Function) is only on Android 14; use appendReplacement: " + bad,
                0, bad.size());
    }

    @Test
    public void theScanCatchesAPlantedMistake() throws Exception {
        File dir = java.nio.file.Files.createTempDirectory("apilevel").toFile();
        File f = new File(dir, "Planted.java");
        try (FileOutputStream o = new FileOutputStream(f)) {
            o.write(("package com.parekoy.android;\nclass Planted {\n"
                    + "  byte[] a(java.io.File f) throws Exception {\n"
                    + "    return java.nio.file.Files.readAllBytes(f.toPath());\n"
                    + "  }\n"
                    + "  String b(java.util.regex.Matcher m) { return m.replaceAll(r -> r.group(1)); }\n"
                    + "  // java.nio.file.Files in a comment is fine\n"
                    + "}\n").getBytes(StandardCharsets.UTF_8));
        }
        List<File> one = Arrays.asList(f);
        List<String> bad = offenders(one, NOT_ON_ANDROID_7);
        assertEquals("the java.nio.file scan should catch both uses on one line, and nothing in the comment: " + bad,
                2, bad.size());
        assertTrue("the planted file was not named", bad.get(0).startsWith("Planted.java:4:"));
        assertEquals("the lambda scan missed a planted mistake: " + lambdaReplaceAll(one), 1, lambdaReplaceAll(one).size());
    }
}
