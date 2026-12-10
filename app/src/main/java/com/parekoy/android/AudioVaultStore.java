package com.parekoy.android;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import com.parekoy.bot.AudioVault;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * 1.9.5: the AudioVault sign-in, saved in the app's private settings (kept through app updates):
 * the email, and the site's cookies encrypted with a key that stays inside the phone's Android
 * Keystore (AES-GCM). The password is never saved. If a phone's keystore doesn't work, the
 * cookies are kept in the private settings only. Never logged.
 */
final class AudioVaultStore {
    private AudioVaultStore() { }

    private static final String ALIAS = "parekoy_audiovault";

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("parekoy_audiovault", Context.MODE_PRIVATE);
    }

    static void apply(Context c) {
        final Context app = c.getApplicationContext();
        try {
            SharedPreferences p = prefs(app);
            AudioVault.Account a = new AudioVault.Account();
            a.email = p.getString("email", "");
            AudioVault.cookiesFromText(a, decrypt(p.getString("enc", ""), p.getString("plain", "")));
            AudioVault.setAccount(a);
        } catch (Throwable ignored) { }
        AudioVault.saver = AudioVaultStore::save0;
        appContext = app;
    }

    private static volatile Context appContext;

    private static void save0(AudioVault.Account acc) {
        Context c = appContext;
        if (c == null) return;
        SharedPreferences.Editor ed = prefs(c).edit().remove("enc").remove("plain");
        if (acc == null || !acc.signedIn()) { ed.remove("email").apply(); return; }
        ed.putString("email", acc.email);
        String text = AudioVault.cookiesToText(acc);
        try {
            Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
            ci.init(Cipher.ENCRYPT_MODE, secret());
            byte[] iv = ci.getIV();
            byte[] ct = ci.doFinal(text.getBytes(StandardCharsets.UTF_8));
            byte[] all = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, all, 0, iv.length);
            System.arraycopy(ct, 0, all, iv.length, ct.length);
            ed.putString("enc", Base64.encodeToString(all, Base64.NO_WRAP));
        } catch (Throwable e) {
            ed.putString("plain", text);
        }
        ed.apply();
    }

    private static String decrypt(String enc, String plain) {
        if (enc != null && !enc.isEmpty()) {
            try {
                byte[] all = Base64.decode(enc, Base64.NO_WRAP);
                Cipher ci = Cipher.getInstance("AES/GCM/NoPadding");
                ci.init(Cipher.DECRYPT_MODE, secret(), new GCMParameterSpec(128, all, 0, 12));
                return new String(ci.doFinal(all, 12, all.length - 12), StandardCharsets.UTF_8);
            } catch (Throwable e) {
                return "";
            }
        }
        return plain == null ? "" : plain;
    }

    private static SecretKey secret() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        KeyStore.Entry e = ks.getEntry(ALIAS, null);
        if (e instanceof KeyStore.SecretKeyEntry) return ((KeyStore.SecretKeyEntry) e).getSecretKey();
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build());
        return g.generateKey();
    }
}
