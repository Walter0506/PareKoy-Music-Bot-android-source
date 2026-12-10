package com.parekoy.android;

import com.parekoy.bot.AppUpdate;
import com.parekoy.bot.MiniHttp;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.*;

public class UpdateDownloadTest {
    @Rule public TemporaryFolder folder = new TemporaryFolder();

    @Test public void followsRedirectAndCanCancelBeforeStarting() throws Exception {
        MiniHttp server = new MiniHttp();
        byte[] payload = {1, 2, 3};
        server.context("/release", x -> {
            x.addHeader("Location", "/apk");
            x.send(302, null, new byte[0]);
        });
        server.context("/apk", x -> x.send(200, "application/octet-stream", payload));
        server.start();
        try {
            AppUpdate.Info i = new AppUpdate.Info();
            i.apkUrl = "http://127.0.0.1:" + server.port() + "/release";
            File out = new File(folder.getRoot(), "update.apk");
            AppUpdater.downloadTo(i, out, () -> true, (p, m) -> fail("download was cancelled"));
            assertFalse(out.exists());
            AppUpdater.downloadTo(i, out, () -> false, (p, m) -> {});
            assertArrayEquals(payload, Files.readAllBytes(out.toPath()));
        } finally { server.stop(); }
    }
}
