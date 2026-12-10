import http.server, json, socketserver, sys, time, threading

conns = {'n': 0}
DATA = open('/tmp/t03/tone.mp3', 'rb').read()

class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        sys.stderr.write('MOCK ' + (a[0] % a[1:]) + '\n')
    def do_GET(self):
        if self.path.startswith('/json/'):
            body = json.dumps([
                {'name': 'Mock Dropping FM', 'url': 'http://127.0.0.1:18777/stream', 'url_resolved': 'http://127.0.0.1:18777/stream',
                 'countrycode': 'PH', 'tags': 'fm', 'votes': 10, 'lastcheckok': 1},
                {'name': 'Mock Dead FM', 'url': 'http://127.0.0.1:18777/dead', 'url_resolved': 'http://127.0.0.1:18777/dead',
                 'countrycode': 'PH', 'tags': 'fm', 'votes': 5, 'lastcheckok': 1},
            ]).encode()
            self.send_response(200); self.send_header('Content-Type', 'application/json'); self.end_headers(); self.wfile.write(body); return
        if self.path.startswith('/stream'):
            if time.time() < conns.get('down_until', 0):
                sys.stderr.write('MOCK refusing (station down)\n')
                self.send_response(503); self.end_headers(); return
            conns['n'] += 1
            n = conns['n']
            self.send_response(200); self.send_header('Content-Type', 'audio/mpeg'); self.send_header('icy-name', 'Mock'); self.end_headers()
            # the checker's connection (Icy-MetaData: 0, VLC agent) gets a little; ffmpeg's get 12 s then a drop
            secs = 2 if self.headers.get('Icy-MetaData') == '0' else 12
            rate = 16000  # 128 kbps
            start = time.time(); sent = 0
            try:
                while time.time() - start < secs:
                    chunk = DATA[sent % len(DATA): sent % len(DATA) + 4000]
                    self.wfile.write(chunk); sent += len(chunk)
                    time.sleep(max(0, sent / rate - (time.time() - start) - 1.0))
            except Exception:
                pass
            if n == 3: conns['down_until'] = time.time() + 8
            sys.stderr.write('MOCK stream conn %d dropped after %.1f s\n' % (n, time.time() - start))
            return
        self.send_response(404); self.end_headers()

class S(socketserver.ThreadingMixIn, http.server.HTTPServer):
    daemon_threads = True

S(('127.0.0.1', 18777), H).serve_forever()
