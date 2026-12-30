package com.parekoy.android;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 2.20.5: the user's own Google Drive, in the app's private folder (the drive.appdata scope).
 *
 * Nothing here touches Walter's account: every call carries the signed-in user's own access token,
 * and appDataFolder is a folder only this app can see, inside that user's Drive.
 *
 * Only three calls are needed: find the one backup file, download it, and write it (create the
 * first time, update after that).
 */
final class DriveApi {

    private DriveApi() { }

    static final String SCOPE = "https://www.googleapis.com/auth/drive.appdata";
    static final String NAME = "parekoy-backup.json";

    private static final int CONNECT_MS = 15000;
    private static final int READ_MS = 30000;

    /** What went wrong, in words the screen can show. */
    static final class Err extends Exception {
        final int res;
        Err(int res, String why) { super(why); this.res = res; }
    }

    /** The file's id, or null when this account has no backup yet. */
    static String find(String token) throws Err {
        String q;
        try {
            q = "name=" + URLEncoder.encode("'" + NAME + "'", StandardCharsets.UTF_8.name()) + "+and+trashed=false";
        } catch (Exception e) {
            throw new Err(R.string.drive_failed, e.toString());
        }
        String url = "https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&fields=files(id,name,modifiedTime,size)&q=" + q;
        String body = get(url, token);
        try {
            org.json.JSONObject o = new org.json.JSONObject(body);
            org.json.JSONArray a = o.optJSONArray("files");
            if (a == null || a.length() == 0) return null;
            return a.getJSONObject(0).optString("id", null);
        } catch (Exception e) {
            throw new Err(R.string.drive_failed, "");
        }
    }

    /** The backup's text. */
    static String download(String token, String id) throws Err {
        return get("https://www.googleapis.com/drive/v3/files/" + id + "?alt=media", token);
    }

    /** Writes the backup and returns the file's id. */
    static String save(String token, String json, String id) throws Err {
        if (id == null || id.isEmpty()) return create(token, json);
        return update(token, json, id);
    }

    private static String create(String token, String json) throws Err {
        String boundary = Long.toHexString(System.nanoTime()) + Long.toHexString(System.currentTimeMillis());
        String meta;
        try {
            org.json.JSONObject m = new org.json.JSONObject();
            m.put("name", NAME);
            m.put("parents", new org.json.JSONArray().put("appDataFolder"));
            meta = m.toString();
        } catch (Exception e) {
            throw new Err(R.string.drive_failed, "");
        }
        StringBuilder b = new StringBuilder();
        b.append("--").append(boundary).append("\r\n");
        b.append("Content-Type: application/json\r\n\r\n");
        b.append(meta).append("\r\n");
        b.append("--").append(boundary).append("\r\n");
        b.append("Content-Type: application/json\r\n\r\n");
        b.append(json).append("\r\n");
        b.append("--").append(boundary).append("--");
        String url = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id";
        String answer = send("POST", url, token, b.toString(), "multipart/related;boundary=" + boundary);
        try {
            return new org.json.JSONObject(answer).optString("id", null);
        } catch (Exception e) {
            throw new Err(R.string.drive_failed, "");
        }
    }

    private static String update(String token, String json, String id) throws Err {
        String url = "https://www.googleapis.com/upload/drive/v3/files/" + id + "?uploadType=media&fields=id";
        send("PATCH", url, token, json, "application/json");
        return id;
    }

    private static String get(String url, String token) throws Err {
        return send("GET", url, token, null, null);
    }

    private static String send(String method, String url, String token, String body, String type) throws Err {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(CONNECT_MS);
            c.setReadTimeout(READ_MS);
            c.setRequestMethod(method);
            c.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                c.setDoOutput(true);
                if (type != null) c.setRequestProperty("Content-Type", type);
                c.setRequestProperty("Content-Length", Integer.toString(bytes.length));
                try (OutputStream o = c.getOutputStream()) { o.write(bytes); }
            }
            int code = c.getResponseCode();
            String answer = read(code >= 400 ? c.getErrorStream() : c.getInputStream());
            if (code == 401 || code == 403) throw new Err(R.string.drive_not_allowed, String.valueOf(code));
            if (code >= 400) throw new Err(R.string.drive_failed, String.valueOf(code));
            return answer;
        } catch (Err e) {
            throw e;
        } catch (Exception e) {
            throw new Err(R.string.drive_no_connection, e.getClass().getSimpleName());
        } finally {
            if (c != null) c.disconnect();
        }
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
}
