# 1.3 test helper: serves /tmp/<name>.mp3 on 127.0.0.1:8126 (with Range).
# /stall/<name>.mp3?r=N : the first Range request (the player, not the bot's type check) for each r sends a quarter of the file, then hangs
# (socket open, no bytes) for 120 s, like a stream that dies partway. Later requests are served normally.
import os, sys, time, threading
from http.server import ThreadingHTTPServer, BaseHTTPRequestHandler
from urllib.parse import urlparse, parse_qs
seen = set(); lock = threading.Lock()
class H(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def log_message(self, f, *a):
        sys.stderr.write('%.1f %s %s\n' % (time.time(), self.path, self.headers.get('Range')))
    def do_GET(self):
        u = urlparse(self.path); stall = u.path.startswith('/stall/')
        name = os.path.basename(u.path); fn = '/tmp/' + name
        if not os.path.isfile(fn): self.send_error(404); return
        data = open(fn, 'rb').read(); n = len(data); start = 0
        rg = self.headers.get('Range')
        if rg and rg.startswith('bytes='):
            try: start = int(rg[6:].split('-')[0] or 0)
            except ValueError: start = 0
        key = parse_qs(u.query).get('r', [''])[0]
        first = False
        if stall and rg:
            # n=K: the first K Range requests hang (K=2 also hangs ffmpeg's own reconnect)
            k = int(parse_qs(u.query).get('n', ['1'])[0])
            with lock:
                c = sum(1 for x in seen if x[0] == key)
                if c < k: seen.add((key, c)); first = True
        self.send_response(206 if start else 200)
        self.send_header('Content-Type', 'audio/mpeg'); self.send_header('Accept-Ranges', 'bytes')
        self.send_header('Content-Length', str(n - start))
        if start: self.send_header('Content-Range', 'bytes %d-%d/%d' % (start, n - 1, n))
        self.end_headers()
        try:
            if first:
                self.wfile.write(data[start:max(start, n // 4)]); self.wfile.flush()
                sys.stderr.write('%.1f STALL now (sent %d bytes)\n' % (time.time(), max(0, n // 4 - start)))
                time.sleep(120); return
            self.wfile.write(data[start:])
        except Exception as e:
            sys.stderr.write('%.1f closed: %s\n' % (time.time(), e))
ThreadingHTTPServer(('127.0.0.1', 8126), H).serve_forever()
