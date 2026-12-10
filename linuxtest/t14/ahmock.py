#!/usr/bin/env python3
"""1.4 test: a local stand-in for ahangify.com that follows the real site's flow (Laravel login
form with _token, cookies, /app-api/profile, /app-api/search, /app-api/tracks/{id}/file that
answers 401 Unauthenticated without the sign-in). The song files are local test tones.
After EXPIRE_AFTER file requests the sign-in 'runs out', to test signing in again."""
import http.server, json, sys, urllib.parse, secrets

PORT = int(sys.argv[1]); TONES = sys.argv[2]
EXPIRE_AFTER = int(sys.argv[3]) if len(sys.argv) > 3 else 999
valid = set(); files = [0]; logins = [0]
TRACKS = [
    {"id": "60570e9cc47ca608201b7672", "title": "Gole Yakh", "performer": "Kourosh Yaghmaei", "duration": 20, "searchable": True},
    {"id": "60570e9cc47ca608201b7673", "title": "Pariya", "performer": "Googoosh", "duration": 40, "searchable": True},
    {"id": "60570e9cc47ca608201b7674", "title": "Hidden", "performer": "X", "duration": 40, "searchable": False},
]
FILES = {"60570e9cc47ca608201b7672": "tone2.mp3", "60570e9cc47ca608201b7673": "tone3.mp3"}


class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        sys.stderr.write("%s %s\n" % (self.command, self.path))

    def cookies(self):
        c = {}
        for p in (self.headers.get("Cookie") or "").split(";"):
            if "=" in p:
                k, v = p.strip().split("=", 1); c[k] = v
        return c

    def signed(self):
        return self.cookies().get("remember_web_59ba") in valid

    def send(self, code, body, ctype="application/json", headers=()):
        b = body.encode() if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(b)))
        self.send_header("Set-Cookie", "XSRF-TOKEN=%s; path=/" % secrets.token_hex(8))
        for k, v in headers:
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(b)

    def do_GET(self):
        u = urllib.parse.urlparse(self.path); q = urllib.parse.parse_qs(u.query)
        if u.path == "/login":
            err = "These credentials do not match our records." if self.cookies().get("lasterr") == "1" else ""
            return self.send(200, '<form method="POST"><input type="hidden" name="_token" value="TOK123">'
                             '<span class="invalid-feedback">%s</span></form>' % err, "text/html",
                             [("Set-Cookie", "ahangify_session=s%s; path=/" % secrets.token_hex(4)), ("Set-Cookie", "lasterr=0; path=/")])
        if u.path == "/logout":
            valid.discard(self.cookies().get("remember_web_59ba"))
            return self.send(302, "", headers=[("Location", "/")])
        if u.path == "/app-api/profile":
            if not self.signed():
                return self.send(401, '{"message":"Unauthenticated."}')
            return self.send(200, json.dumps({"user": {"username": "elle", "email": "elle@example.com"}}))
        if u.path == "/app-api/search":
            words = (q.get("value") or [""])[0].lower()
            res = [t for t in TRACKS if words in (t["title"] + " " + t["performer"]).lower() or words == "all"]
            return self.send(200, json.dumps({"tracks": res, "albums": [], "performers": []}))
        parts = u.path.strip("/").split("/")
        if len(parts) >= 3 and parts[:2] == ["app-api", "tracks"]:
            tid = parts[2]
            t = [x for x in TRACKS if x["id"] == tid]
            if not t:
                return self.send(404, '{"message":"Not found"}')
            if len(parts) == 4 and parts[3] == "file":
                if not self.signed():
                    return self.send(401, '{"message":"Unauthenticated."}')
                files[0] += 1
                if files[0] % EXPIRE_AFTER == 0:
                    valid.clear()   # the sign-in runs out
                    return self.send(401, '{"message":"Unauthenticated."}')
                return self.send(200, json.dumps({"file": TONES + FILES[tid]}))
            return self.send(200, json.dumps({"track": t[0]}))
        self.send(404, "not found", "text/plain")

    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0)
        f = urllib.parse.parse_qs(self.rfile.read(n).decode())
        if self.path == "/login":
            if f.get("_token") != ["TOK123"] or "ahangify_session" not in self.cookies():
                return self.send(419, "Page Expired", "text/html")
            if f.get("username") == ["elle"] and f.get("password") == ["pw123"]:
                logins[0] += 1
                tok = secrets.token_hex(8); valid.add(tok)
                sys.stderr.write("LOGIN ok #%d\n" % logins[0])
                return self.send(302, "", headers=[("Location", "http://127.0.0.1:%d/" % PORT),
                                                   ("Set-Cookie", "remember_web_59ba=%s; path=/; max-age=31536000" % tok)])
            sys.stderr.write("LOGIN bad\n")
            return self.send(302, "", headers=[("Location", "http://127.0.0.1:%d/login" % PORT), ("Set-Cookie", "lasterr=1; path=/")])
        self.send(404, "")


http.server.ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
