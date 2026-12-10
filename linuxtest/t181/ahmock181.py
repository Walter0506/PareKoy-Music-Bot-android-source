#!/usr/bin/env python3
"""1.8.1 test (on top of the 1.7 one): what the tester hit with a real account, plus the site's
app-version header:
  - every /app-api request needs X-JS-APP-VERSION equal to the site's (2.10.15 here, so the bot has to
    read it from /appAssets/js/app.js after a 418, like when Ahangify updates); else 418.
  - /app-api/tracks/details needs a signed-in account (401 otherwise), as on ahangify.com.
  - "مرتضی پاشایی - بغض" uses the REAL search results; the public /app-api/tracks/{id} gives an old url
    for the first copy, its signed-in details give the right one; GET /file with the old url is 404 and
    POST /file on a song that already has a file is 404 too: exactly 1.7's "answered 404 when asked to
    prepare it". The other copies have no file (to test the fallback).
  - "dead song": copy 1 has no file, copy 2 is a number id that turns into copy 1, copy 3 has no file.
1.7 test: a local stand-in for ahangify.com that follows the real site's flow as read from
ahangify.com's own app.js (Nov 2026):
  - /app-api/search answers with the REAL search results ahangify.com gave for
    "Ahmad Saeedi Vabastat Shodam" (real_search.json), plus a few made-up songs for other cases.
  - GET /app-api/tracks/{id}/file needs ?url=<the track's url> (the site always sends it);
    without it this stand-in answers 404, which is how 1.6.1 got "isn't on Ahangify any more".
  - number ids (type _audio) aren't tracks: /app-api/tracks/<number> is 404; POST /app-api/audios/{id}
    starts preparing, GET /app-api/audios/{id} gives {"audio": track} after two polls.
  - a track with no url yet: POST /app-api/tracks/{id}/file, then tracks/details?ids[]= until url.
  - file_status -1: no file. market.ir_only: /file answers 403.
Song files are local test tones on /cloud/."""
import http.server, json, sys, urllib.parse, secrets, os

PORT = int(sys.argv[1]); DIR = sys.argv[2]
valid = set(); polls = {}; log = []
APPV = "2.10.15"
BOGHZ = json.load(open(os.path.join(DIR, "real_search_boghz.json")))
REAL = json.load(open(os.path.join(DIR, "real_search.json")))
TR = {}
for t in REAL:
    TR[t["id"]] = dict(t)
# what the real details say for the first result (checked on ahangify.com): url + file_status 1
TR["59db2eda9187b03b455f8167"].update(url="tracks/59db2eda9187b03b455f8167/0/kA5owFwDmpMuyOSF.mp3", file_status=1, duration=25)
TR["59db2f0f9187b03b455f8bf9"].update(url="tracks/59db2f0f9187b03b455f8bf9/0/remix.mp3", file_status=1, duration=25)
EXTRA = [
    # copy 1 has no file at all, copy 2 is a number id that has to be prepared
    {"id": "70000000000000000000a001", "title": "Pariya", "performer": "Googoosh", "duration": 25, "searchable": True, "file_status": -1, "url": None},
    {"id": "55500123", "title": "Pariya", "performer": "Googoosh", "duration": 25, "type": "_audio"},
    # not saved yet: POST /file, then details until it has a url
    {"id": "70000000000000000000a002", "title": "Gole Yakh", "performer": "Kourosh Yaghmaei", "duration": 25, "searchable": True, "file_status": 0, "url": None},
    # only for Iran
    {"id": "70000000000000000000a003", "title": "Iran Only Song", "performer": "Test", "duration": 25, "searchable": True, "file_status": 1,
     "url": "tracks/70000000000000000000a003/0/ir.mp3", "market": {"ir_only": True, "links": []}},
]
for t in EXTRA:
    TR[t["id"]] = dict(t)
PREPARED = {"55500123": "70000000000000000000b123"}   # what /audios turns the number id into
TR["70000000000000000000b123"] = {"id": "70000000000000000000b123", "title": "Pariya", "performer": "Googoosh", "duration": 25,
                                "file_status": 1, "url": "tracks/70000000000000000000b123/0/p.mp3"}
TONE = {"59db2eda9187b03b455f8167": "t440.mp3", "59db2f0f9187b03b455f8bf9": "t550.mp3", "70000000000000000000b123": "t660.mp3",
        "70000000000000000000a002": "t330.mp3", "70000000000000000000a003": "t770.mp3"}
SEARCH_IDS = [t["id"] for t in REAL]
for t in BOGHZ:
    TR[t["id"]] = dict(t, file_status=-1, url=None)
B1 = "59db3d5250bf643dcbc4b03f"
TR[B1].update(url="tracks/%s/0/UFi19qYNPnd0mWpv.mp3" % B1, file_status=1, duration=25, public_url="tracks/%s/0/old.mp3" % B1)
TONE[B1] = "t440.mp3"
BOGHZ_IDS = [t["id"] for t in BOGHZ]
# the numeric copies of Boghz turn into songs that have no file
for t in BOGHZ:
    if t["id"].isdigit():
        PREPARED[t["id"]] = "7000000000000000000c" + t["id"][-4:].rjust(4, "0")
        TR[PREPARED[t["id"]]] = {"id": PREPARED[t["id"]], "title": t["title"], "performer": t["performer"], "duration": t["duration"], "file_status": -1, "url": None}
DEAD = [
    {"id": "70000000000000000000d001", "title": "Dead Song", "performer": "Test", "duration": 25, "searchable": True, "file_status": -1, "url": None},
    {"id": "66600001", "title": "Dead Song", "performer": "Test", "duration": 25, "type": "_audio"},
    {"id": "70000000000000000000d003", "title": "Dead Song", "performer": "Test", "duration": 25, "searchable": True, "file_status": -1, "url": None},
]
for t in DEAD:
    TR[t["id"]] = dict(t)
PREPARED["66600001"] = "70000000000000000000d001"


def public(t):
    return {k: v for k, v in t.items() if k in ("id", "title", "performer", "duration", "searchable", "type", "image")}


def public_track(t):
    d = {k: v for k, v in t.items() if k != "public_url" and k != "pending"}
    if "public_url" in t:
        d["url"] = t["public_url"]
    return d


class H(http.server.BaseHTTPRequestHandler):
    def log_message(self, *a):
        sys.stderr.write("%s %s\n" % (self.command, self.path)); sys.stderr.flush()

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
        if self.command != "HEAD":
            self.wfile.write(b)

    def unauth(self):
        return self.send(401, '{"message":"Unauthenticated."}')

    def oldversion(self):
        if self.path.startswith("/app-api/") and self.headers.get("X-JS-APP-VERSION") != APPV:
            self.send(418, json.dumps({"message": "app updated", "version": APPV}))
            return True
        return False

    def do_GET(self):
        u = urllib.parse.urlparse(self.path); q = urllib.parse.parse_qs(u.query)
        p = u.path.strip("/").split("/")
        if u.path == "/":
            return self.send(200, '<html><script src="/appAssets/js/app.js?id=abc123"></script></html>', "text/html")
        if u.path == "/appAssets/js/app.js":
            return self.send(200, 'var i=n("vDqi");window.axios=r.a,window.axios.defaults.headers.common["X-JS-APP-VERSION"]="%s",window.$get=1' % APPV, "application/javascript")
        if self.oldversion():
            return
        if u.path.startswith("/cloud/"):
            f = os.path.join(DIR, os.path.basename(u.path))
            if not os.path.exists(f):
                return self.send(404, "no", "text/plain")
            return self.send(200, open(f, "rb").read(), "audio/mpeg")
        if u.path == "/login":
            return self.send(200, '<form method="POST"><input type="hidden" name="_token" value="TOK123"></form>', "text/html",
                             [("Set-Cookie", "ahangify_session=s%s; path=/" % secrets.token_hex(4))])
        if u.path == "/app-api/profile":
            if not self.signed():
                return self.unauth()
            return self.send(200, json.dumps({"user": {"username": "tester", "email": "t@example.com"}}))
        if u.path == "/app-api/search":
            words = (q.get("value") or [""])[0].lower()
            if "saeedi" in words or "vabastat" in words or "وابستت" in words:
                res = [public(TR[i]) for i in SEARCH_IDS]
            elif "بغض" in words or "boghz" in words:
                res = [public(TR[i]) for i in BOGHZ_IDS]
            elif "dead" in words:
                res = [public(t) for t in DEAD]
            else:
                res = [public(t) for t in EXTRA if any(w in (t["title"] + " " + t["performer"]).lower() for w in words.split())]
            return self.send(200, json.dumps({"tracks": res, "albums": [], "performers": []}, ensure_ascii=False))
        if u.path == "/app-api/tracks/details":
            if not self.signed():
                return self.unauth()
            ids = q.get("ids[]") or []
            out = []
            for i in ids:
                t = TR.get(i)
                if not t:
                    continue
                polls[i] = polls.get(i, 0) + 1
                if t.get("pending") and polls[i] >= 2:
                    t["url"] = "tracks/%s/0/saved.mp3" % i; t["file_status"] = 1; t.pop("pending")
                out.append({k: v for k, v in t.items() if k not in ("public_url", "pending")})
            return self.send(200, json.dumps(out))
        if len(p) == 3 and p[:2] == ["app-api", "audios"]:
            if not self.signed():
                return self.unauth()
            i = p[2]
            polls["a" + i] = polls.get("a" + i, 0) + 1
            if i in PREPARED and polls["a" + i] >= 2:
                return self.send(200, json.dumps({"audio": TR[PREPARED[i]]}))
            if i in PREPARED:
                return self.send(200, json.dumps({"status": 0}))
            return self.send(404, '{"message":"Not found"}')
        if len(p) >= 3 and p[:2] == ["app-api", "tracks"]:
            t = TR.get(p[2])
            if not t or p[2].isdigit():
                return self.send(404, '{"message":"Not found"}')
            if len(p) == 4 and p[3] == "file":
                if not self.signed():
                    return self.unauth()
                url = (q.get("url") or [""])[0]
                if not url or url != t.get("url"):
                    return self.send(404, '{"message":"Not found"}')   # what 1.6.1 hit
                if (t.get("market") or {}).get("ir_only"):
                    return self.send(403, '{"message":"Forbidden"}')
                return self.send(200, json.dumps({"file": "http://127.0.0.1:%d/cloud/%s" % (PORT, TONE[t["id"]])}))
            return self.send(200, json.dumps({"track": public_track(t)}))
        self.send(404, "not found", "text/plain")

    def do_POST(self):
        n = int(self.headers.get("Content-Length") or 0)
        body = self.rfile.read(n).decode()
        if self.oldversion():
            return
        f = urllib.parse.parse_qs(body)
        p = urllib.parse.urlparse(self.path).path.strip("/").split("/")
        if self.path == "/login":
            if f.get("_token") != ["TOK123"] or "ahangify_session" not in self.cookies():
                return self.send(419, "Page Expired", "text/html")
            if f.get("username") == ["tester"] and f.get("password") == ["pw123"]:
                tok = secrets.token_hex(8); valid.add(tok)
                return self.send(302, "", headers=[("Location", "http://127.0.0.1:%d/" % PORT),
                                                   ("Set-Cookie", "remember_web_59ba=%s; path=/; max-age=31536000" % tok)])
            return self.send(302, "", headers=[("Location", "http://127.0.0.1:%d/login" % PORT)])
        if len(p) == 3 and p[:2] == ["app-api", "audios"]:
            if not self.signed():
                return self.unauth()
            if p[2] in PREPARED:
                return self.send(200, json.dumps({"status": 0}))
            return self.send(404, '{"message":"Not found"}')
        if len(p) == 4 and p[:2] == ["app-api", "tracks"] and p[3] == "file":
            if not self.signed():
                return self.unauth()
            t = TR.get(p[2])
            if not t:
                return self.send(404, '{"message":"Not found"}')
            if t.get("file_status") == -1:
                return self.send(404, '{"message":"Not found"}')
            if t.get("url"):
                return self.send(404, '{"message":"Not found"}')   # 1.8.1: a song that already has a file (the tester's 404)
            t["pending"] = True
            return self.send(200, json.dumps({"status": "queued"}))
        self.send(404, "")


http.server.ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
