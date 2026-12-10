package com.parekoy.bot;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** For the tests: a very small HTTP/1.1 server (the Android test classpath has no com.sun.net.httpserver). */
public final class MiniHttp {
    public interface Handler { void handle(Exchange x) throws IOException; }

    public static final class Exchange {
        String method;
        URI uri;
        final Map<String, String> reqHeaders = new LinkedHashMap<>();
        byte[] body = new byte[0];
        final List<String[]> respHeaders = new ArrayList<>();
        OutputStream out;
        boolean done;

        String getRequestMethod() { return method; }
        URI getRequestURI() { return uri; }
        String header(String name) { return reqHeaders.get(name.toLowerCase(Locale.ROOT)); }
        public void addHeader(String k, String v) { respHeaders.add(new String[]{k, v}); }

        public void send(int code, String type, byte[] data) throws IOException {
            if (type != null) addHeader("Content-Type", type);
            boolean head = method.equals("HEAD");
            StringBuilder b = new StringBuilder("HTTP/1.1 " + code + " X\r\n");
            for (String[] h : respHeaders) b.append(h[0]).append(": ").append(h[1]).append("\r\n");
            b.append("Content-Length: ").append(data.length).append("\r\nConnection: close\r\n\r\n");
            out.write(b.toString().getBytes(StandardCharsets.ISO_8859_1));
            if (!head) out.write(data);
            out.flush();
            done = true;
        }
    }

    private final ServerSocket ss;
    private final Map<String, Handler> contexts = new LinkedHashMap<>();
    private volatile boolean running = true;

    public MiniHttp() throws IOException { ss = new ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")); }

    public int port() { return ss.getLocalPort(); }

    public void context(String prefix, Handler h) { contexts.put(prefix, h); }

    public void start() {
        Thread t = new Thread(() -> {
            while (running) {
                try {
                    Socket s = ss.accept();
                    new Thread(() -> serve(s), "mini-http-conn").start();
                } catch (IOException e) { if (!running) return; }
            }
        }, "mini-http");
        t.setDaemon(true);
        t.start();
    }

    public void stop() {
        running = false;
        try { ss.close(); } catch (IOException ignored) { }
    }

    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0) {
            if (c == '\n') break;
            if (c != '\r') b.write(c);
        }
        if (c < 0 && b.size() == 0) return null;
        return new String(b.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    private void serve(Socket s) {
        try (Socket sock = s) {
            InputStream in = sock.getInputStream();
            String first = line(in);
            if (first == null) return;
            String[] p = first.split(" ");
            Exchange x = new Exchange();
            x.method = p[0];
            x.uri = URI.create(p[1]);
            String l;
            while ((l = line(in)) != null && !l.isEmpty()) {
                int i = l.indexOf(':');
                if (i > 0) x.reqHeaders.put(l.substring(0, i).trim().toLowerCase(Locale.ROOT), l.substring(i + 1).trim());
            }
            String cl = x.header("Content-Length");
            if (cl != null) {
                int n = Integer.parseInt(cl);
                byte[] b = new byte[n];
                int got = 0;
                while (got < n) { int r = in.read(b, got, n - got); if (r < 0) break; got += r; }
                x.body = b;
            }
            x.out = sock.getOutputStream();
            Handler h = null;
            String best = "";
            for (Map.Entry<String, Handler> e : contexts.entrySet())
                if (x.uri.getPath().startsWith(e.getKey()) && e.getKey().length() > best.length()) { best = e.getKey(); h = e.getValue(); }
            if (h == null) x.send(404, "text/plain", "not found".getBytes());
            else h.handle(x);
            if (!x.done) x.send(500, "text/plain", new byte[0]);
        } catch (IOException ignored) { }
    }
}
