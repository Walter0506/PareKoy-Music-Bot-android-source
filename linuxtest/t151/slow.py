# serves /tmp/tone/<name>.mp3 at RATE x real time after a 3 s head start (like a slow YouTube stream)
import http.server, socketserver, time, sys, os
RATE = float(os.environ.get('RATE', '0.9'))
STALLAT = float(os.environ.get('STALLAT', '0'))  # seconds of audio, then nothing more (connection kept open)
SEEN = {}
class H(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        SEEN[self.path] = SEEN.get(self.path, 0) + 1
        p = '/tmp/tone/' + os.path.basename(self.path.split('?')[0])
        if not os.path.exists(p): self.send_error(404); return
        data = open(p, 'rb').read()
        self.send_response(200); self.send_header('Content-Type', 'audio/mpeg')
        self.send_header('Content-Length', str(len(data))); self.end_headers()
        bps = 192000 / 8 * RATE; sent = int(192000 / 8 * 3); t0 = time.time()
        try:
            if STALLAT and SEEN[self.path] > 2:  # a reconnect gets nothing at all
                time.sleep(120); return
            self.wfile.write(data[:sent])
            while sent < len(data):
                want = int(192000 / 8 * 3 + bps * (time.time() - t0))
                if STALLAT and want > 192000 / 8 * STALLAT:
                    time.sleep(120); break
                if want > sent:
                    self.wfile.write(data[sent:want]); sent = want
                time.sleep(0.02)
        except Exception: pass
    def log_message(self, *a): pass
class S(socketserver.ThreadingMixIn, http.server.HTTPServer): daemon_threads = True
S(('127.0.0.1', int(sys.argv[1])), H).serve_forever()
