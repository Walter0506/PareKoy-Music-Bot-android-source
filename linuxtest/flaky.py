#!/usr/bin/env python3
"""0.10 test server on 127.0.0.1:8097.
/flaky.mp3  : request 2 gets a 404, every other request gets /tmp/tones/t2.mp3 (request 1 is the
              lookup when it is queued, request 2 the crossfade opening it: it fails once, then works)
/gone.mp3   : request 1 (the lookup when queued) gets t2.mp3, every later request a 404
/live       : an endless 128 kbps stream (t3.mp3 looped at real-time speed, no length)
"""
import http.server, socketserver, sys, time

count = {}
T2 = open('/tmp/tones/t2.mp3', 'rb').read()
T3 = open('/tmp/tones/t3.mp3', 'rb').read()

class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        sys.stderr.write('FLAKY ' + (a[0] % a[1:]) + '\n'); sys.stderr.flush()
    def do_GET(self):
        n = count[self.path] = count.get(self.path, 0) + 1
        sys.stderr.write(f'FLAKY {self.path} request {n}\n'); sys.stderr.flush()
        if self.path.startswith('/flaky'):
            if n == 2:
                self.send_response(404); self.end_headers(); return
            self.send_response(200); self.send_header('Content-Type', 'audio/mpeg')
            self.send_header('Content-Length', str(len(T2))); self.end_headers()
            try: self.wfile.write(T2)
            except Exception: pass
            return
        if self.path.startswith('/gone'):
            if n > 1:
                self.send_response(404); self.end_headers(); return
            self.send_response(200); self.send_header('Content-Type', 'audio/mpeg')
            self.send_header('Content-Length', str(len(T2))); self.end_headers()
            try: self.wfile.write(T2)
            except Exception: pass
            return
        if self.path.startswith('/live'):
            self.send_response(200); self.send_header('Content-Type', 'audio/mpeg'); self.end_headers()
            rate = 16000; start = time.time(); sent = 0
            try:
                while True:
                    for i in range(0, len(T3), 4000):
                        self.wfile.write(T3[i:i + 4000]); sent += 4000
                        ahead = sent / rate - (time.time() - start)
                        if ahead > 2: time.sleep(ahead - 2)
            except Exception:
                return
        self.send_response(404); self.end_headers()

class S(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True
    allow_reuse_address = True

S(('127.0.0.1', 8097), H).serve_forever()
