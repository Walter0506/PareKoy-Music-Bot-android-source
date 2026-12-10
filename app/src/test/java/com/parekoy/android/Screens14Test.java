package com.parekoy.android;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.parekoy.bot.Ahangify;
import com.parekoy.bot.AppUpdate;
import com.parekoy.bot.ProxyBridge;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** 1.4 screens: Proxy, Ahangify account, the MOTD box, and the update check's version compare. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class Screens14Test {

    @Test
    public void proxySavesAndReloads() {
        ProxyActivity a = Robolectric.buildActivity(ProxyActivity.class).setup().get();
        a.on.setChecked(true);
        a.socks.setChecked(true);
        a.host.setText("10.0.0.5");
        a.port.setText("1080");
        a.user.setText("me");
        a.pass.setText("pw");
        a.save.performClick();
        ProxyBridge.Settings s = ProxyStore.load(a);
        assertTrue(s.on);
        assertEquals("socks5", s.type);
        assertEquals("10.0.0.5", s.host);
        assertEquals(1080, s.port);
        assertEquals("me", s.user);
        assertEquals("pw", s.pass);
        assertTrue(ProxyBridge.settings().usable());
        ProxyActivity b = Robolectric.buildActivity(ProxyActivity.class).setup().get();
        assertTrue(b.on.isChecked());
        assertTrue(b.socks.isChecked());
        assertEquals("1080", b.port.getText().toString());
        ProxyStore.save(b, new ProxyBridge.Settings(false, "http", "", 0, "", ""));
        assertFalse(ProxyBridge.settings().usable());
    }

    @Test
    public void proxyOnWithoutHostIsRefused() {
        ProxyActivity a = Robolectric.buildActivity(ProxyActivity.class).setup().get();
        a.on.setChecked(true);
        a.host.setText("");
        a.port.setText("");
        a.save.performClick();
        assertFalse(a.isFinishing());
        assertFalse(ProxyStore.load(a).on);
    }

    @Test
    public void ahangifyScreenShowsSignedOut() {
        Ahangify.setAccount(new Ahangify.Account());
        AhangifyActivity a = Robolectric.buildActivity(AhangifyActivity.class).setup().get();
        assertTrue(a.status.getText().toString().startsWith("Not signed in"));
        assertFalse(a.signOut.isEnabled());
        assertTrue(a.signIn.isEnabled());
    }

    @Test
    public void ahangifyAccountSurvivesRestart() {
        Context c = ApplicationProvider.getApplicationContext();
        AhangifyStore.apply(c);
        Ahangify.Account acc = new Ahangify.Account();
        acc.user = "elle";
        acc.pass = "secret";
        acc.name = "elle";
        acc.cookies.put("remember_web_x", "abc");
        Ahangify.saver.accept(acc);
        Ahangify.setAccount(null);
        AhangifyStore.apply(c);
        assertTrue(Ahangify.signedIn());
        assertEquals("elle", Ahangify.account().user);
        assertEquals("abc", Ahangify.account().cookies.get("remember_web_x"));
        AhangifyActivity a = Robolectric.buildActivity(AhangifyActivity.class).setup().get();
        assertEquals("Signed in to Ahangify as elle.", a.status.getText().toString());
        assertTrue(a.signOut.isEnabled());
    }

    @Test
    public void motdIsSavedWithTheServer() throws Exception {
        ServerProfile p = new ServerProfile();
        p.name = "Test";
        p.motd = "Enjoy the music!";
        JSONObject o = p.toJson();
        assertEquals("Enjoy the music!", ServerProfile.fromJson(o).motd);
        assertEquals("Enjoy the music!", p.toConfig().motd);
        o.remove("motd");   // a server saved before 1.4
        assertEquals("", ServerProfile.fromJson(o).motd);
    }

    @Test
    public void updateVersionCompare() {
        assertTrue(AppUpdate.compareVersions("1.10", "1.9") > 0);
        assertTrue(AppUpdate.compareVersions("1.4.1", "1.4") > 0);
        assertEquals(0, AppUpdate.compareVersions("1.4", "1.4"));
        AppUpdate.Info i = new AppUpdate.Info();
        i.version = "1.5";
        assertTrue(AppUpdate.newer(i, "1.4", 140));
        i.versionCode = 140;
        assertFalse(AppUpdate.newer(i, "1.4", 140));
    }
}
