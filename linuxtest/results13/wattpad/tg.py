import http.server, json, sys, os
OUT = sys.argv[1]
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        n = int(self.headers['Content-Length'])
        body = self.rfile.read(n)
        if '/botGOODTOKEN/sendDocument' not in self.path:
            self.send_response(404); self.end_headers(); self.wfile.write(b'{"ok":false,"error_code":404,"description":"Not Found"}'); return
        open(os.path.join(OUT, 'tg_body.bin'), 'wb').write(body)
        open(os.path.join(OUT, 'tg_ct.txt'), 'w').write(self.headers['Content-Type'])
        self.send_response(200); self.send_header('Content-Type', 'application/json'); self.end_headers()
        self.wfile.write(b'{"ok":true,"result":{"message_id":1}}')
http.server.HTTPServer(('127.0.0.1', 8781), H).serve_forever()
