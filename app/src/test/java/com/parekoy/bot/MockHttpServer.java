package com.parekoy.bot;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/** Tiny loopback-only HTTP response for tests; no external server dependency. */
final class MockHttpServer {
    private ServerSocket server;
    private Thread thread;
    private volatile boolean stopped;

    void start() throws IOException {
        server = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"));
        thread = new Thread(() -> {
            while (!stopped) {
                try (Socket s = server.accept()) {
                    byte[] body = "<html>unmatched</html>".getBytes(StandardCharsets.UTF_8);
                    String headers = "HTTP/1.1 200 OK\r\nContent-Type: text/html\r\nContent-Length: " + body.length + "\r\nConnection: close\r\n\r\n";
                    s.getOutputStream().write(headers.getBytes(StandardCharsets.US_ASCII));
                    s.getOutputStream().write(body);
                    s.getOutputStream().flush();
                } catch (IOException e) { if (!stopped) throw new RuntimeException(e); }
            }
        }, "adult-video-test-http");
        thread.setDaemon(true);
        thread.start();
    }

    String url() { return "http://127.0.0.1:" + server.getLocalPort(); }

    void stop() {
        stopped = true;
        try { server.close(); } catch (IOException ignored) { }
        try { thread.join(1000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
}
