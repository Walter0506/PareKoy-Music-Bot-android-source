package com.parekoy.android;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 2.20.0: sends queued feedback to the Apps Script web app.
 *
 * The body is a form post (application/x-www-form-urlencoded), which Apps Script hands to the
 * script as e.parameter - no JSON parsing on either side. The script answers "ok" when it has
 * taken the item (it has already written it to the Sheet by then) and anything else is a failure.
 *
 * Every call here is on a background thread: the caller uses a Thread, never the UI thread.
 */
final class FeedbackSender {

    private FeedbackSender() { }

    private static final int CONNECT_MS = 15000;
    /** What a post came back with. The screen turns these into words; nothing here is shown. */
    static final int OK = 0, NO_URL = 1, NO_SECRET = 2, HTTP_ERROR = 3, REFUSED = 4, FAILED = 5;
    private static final int READ_MS = 20000;

    /** Posts one item. Returns null when the script took it, else a short reason for the log. */
    static int post(String url, FeedbackStore.Item item, String token) {
        if (url == null || url.trim().isEmpty()) return NO_URL;
        HttpURLConnection c = null;
        try {
            StringBuilder body = new StringBuilder();
            add(body, "action", "feedback");
            add(body, "id", item.id);
            add(body, "idtoken", token == null ? "" : token);
            add(body, "email", item.email);
            add(body, "kind", item.kind);
            add(body, "app", item.app);
            add(body, "android", item.android);
            add(body, "phone", item.phone);
            add(body, "lang", item.lang);
            add(body, "text", item.text);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);

            c = (HttpURLConnection) new URL(url.trim()).openConnection();
            c.setConnectTimeout(CONNECT_MS);
            c.setReadTimeout(READ_MS);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            c.setRequestProperty("Content-Length", Integer.toString(bytes.length));
            c.setInstanceFollowRedirects(true);
            try (OutputStream o = c.getOutputStream()) { o.write(bytes); }

            int code = c.getResponseCode();
            String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) return HTTP_ERROR;
            if (!answer.trim().startsWith("ok")) return REFUSED;
            return OK;
        } catch (Exception e) {
            return FAILED;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static void add(StringBuilder b, String k, String v) {
        if (b.length() > 0) b.append('&');
        try {
            b.append(URLEncoder.encode(k, StandardCharsets.UTF_8.name())).append('=').append(URLEncoder.encode(v == null ? "" : v, StandardCharsets.UTF_8.name()));
        } catch (Exception ignored) { }
    }

    private static String short_(String s) {
        if (s == null) return "";
        String t = s.trim().replace('\n', ' ');
        return t.length() > 120 ? t.substring(0, 120) : t;
    }

    private static String read(InputStream in) {
        if (in == null) return "";
        StringBuilder b = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) b.append(line).append('\n');
        } catch (Exception ignored) { }
        return b.toString();
    }

    /** Sends everything waiting, oldest first. Stops at the first failure. Returns how many went. */
    static int flush(Context c) {
        String url = FeedbackConfig.scriptUrl();
        if (url.trim().isEmpty()) return 0;
        String token = GoogleSignIn.token(c);
        if (token.isEmpty()) return 0;
        List<FeedbackStore.Item> all = FeedbackStore.list(FeedbackStore.file(c.getFilesDir()));
        int sent = 0;
        for (FeedbackStore.Item i : all) {
            if (i.email == null || i.email.isEmpty()) continue;
            int err = post(url, i, token);
            if (err != OK) break;
            FeedbackStore.remove(FeedbackStore.file(c.getFilesDir()), i.id);
            sent++;
        }
        return sent;
    }

    /**
     * 2.20.0: pushes the co-developer list to the script, authorised by the admin code made on
     * this phone. The script checks it against its ADMIN_SECRET property and refuses otherwise.
     */
    static int postCoders(String url, String secret, String emails) {
        if (url == null || url.trim().isEmpty()) return NO_URL;
        if (secret == null || secret.trim().isEmpty()) return NO_SECRET;
        HttpURLConnection c = null;
        try {
            StringBuilder body = new StringBuilder();
            add(body, "action", "coders");
            add(body, "secret", secret);
            add(body, "list", emails);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c = (HttpURLConnection) new URL(url.trim()).openConnection();
            c.setConnectTimeout(CONNECT_MS);
            c.setReadTimeout(READ_MS);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            c.setRequestProperty("Content-Length", Integer.toString(bytes.length));
            try (OutputStream o = c.getOutputStream()) { o.write(bytes); }
            int code = c.getResponseCode();
            String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) return HTTP_ERROR;
            if (!answer.trim().startsWith("ok")) return REFUSED;
            return OK;
        } catch (Exception e) {
            return FAILED;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /**
     * 2.20.6: the feedback that has already been sent, read back from the Sheet by the script.
     * Read only: the app never deletes or answers anything here. Returns the JSON text, or null
     * when the script refused, with err[0] holding the reason code.
     */
    static String postList(String url, String secret, int[] err) {
        err[0] = OK;
        if (url == null || url.trim().isEmpty()) { err[0] = NO_URL; return null; }
        if (secret == null || secret.trim().isEmpty()) { err[0] = NO_SECRET; return null; }
        HttpURLConnection c = null;
        try {
            StringBuilder body = new StringBuilder();
            add(body, "action", "list");
            add(body, "secret", secret);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c = (HttpURLConnection) new URL(url.trim()).openConnection();
            c.setConnectTimeout(CONNECT_MS);
            c.setReadTimeout(READ_MS);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            c.setRequestProperty("Content-Length", Integer.toString(bytes.length));
            try (OutputStream o = c.getOutputStream()) { o.write(bytes); }
            int code = c.getResponseCode();
            String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) { err[0] = HTTP_ERROR; return null; }
            String t = answer.trim();
            if (!t.startsWith("[")) { err[0] = REFUSED; return null; }
            return t;
        } catch (Exception e) {
            err[0] = FAILED;
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** 2.20.9: the current notice, or "" when there is none. No secret: it is a broadcast. */
    static String getNotice(String url) {
        if (url == null || url.trim().isEmpty()) return "";
        HttpURLConnection c = null;
        try {
            StringBuilder body = new StringBuilder();
            add(body, "action", "notice");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c = (HttpURLConnection) new URL(url.trim()).openConnection();
            c.setConnectTimeout(CONNECT_MS);
            c.setReadTimeout(READ_MS);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            c.setRequestProperty("Content-Length", Integer.toString(bytes.length));
            try (OutputStream o = c.getOutputStream()) { o.write(bytes); }
            if (c.getResponseCode() != 200) return "";
            return read(c.getInputStream()).trim();
        } catch (Exception e) {
            return "";
        } finally {
            if (c != null) c.disconnect();
        }
    }

    /** 2.20.9: publishes a notice for every signed-in user. Admin code only. */
    static int announce(String url, String secret, String text) {
        if (url == null || url.trim().isEmpty()) return NO_URL;
        if (secret == null || secret.trim().isEmpty()) return NO_SECRET;
        HttpURLConnection c = null;
        try {
            StringBuilder body = new StringBuilder();
            add(body, "action", "announce");
            add(body, "secret", secret);
            add(body, "text", text);
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            c = (HttpURLConnection) new URL(url.trim()).openConnection();
            c.setConnectTimeout(CONNECT_MS);
            c.setReadTimeout(READ_MS);
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8");
            c.setRequestProperty("Content-Length", Integer.toString(bytes.length));
            try (OutputStream o = c.getOutputStream()) { o.write(bytes); }
            int code = c.getResponseCode();
            String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code != 200) return HTTP_ERROR;
            if (!answer.trim().startsWith("ok")) return REFUSED;
            return OK;
        } catch (Exception e) {
            return FAILED;
        } finally {
            if (c != null) c.disconnect();
        }
    }
}
