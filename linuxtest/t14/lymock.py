#!/usr/bin/env python3
"""0.14 lyrics stand-in for Genius, Musixmatch and Lyrics.ovh (this test machine gets 403 from
Genius and Musixmatch). The Genius lyrics pages are real Genius pages (2025 copies from the Web
Archive); the search answers and the Musixmatch pages are made up in the layout Python's code reads.
usage: lymock.py <port>
"""
import json, os, sys, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HERE = os.path.join(os.path.dirname(os.path.abspath(__file__)), "lyfix")
PORT = int(sys.argv[1])
BASE = f"http://127.0.0.1:{PORT}"

GENIUS = {  # search text -> page
    "Juan Karlos Buwan": "genius_buwan.html",
    "Queen Bohemian Rhapsody": "genius_queen.html",
    "Eraserheads Ang Huling El Bimbo": "genius_eheads.html",
    "Short Song": "short",
    "No Container": "nocont",
}
MXM = {  # search text -> lyrics page body
    "Queen Bohemian Rhapsody": '<html><span class="lyrics__content__ok">Is this the real life? Is this just fantasy?<br>Caught in a landslide &amp; no escape</span>'
                               '<span class="lyrics__content__ok"> Open your eyes, &quot;look&quot; up to the skies and see &#39;n&#x27; </span></html>',
    "Moira Dela Torre Tagpuan": '<p class="mxm-lyrics__content x">Sa wakas, nandito na <b>ang</b> tagpuan\nNg puso kong naghintay ng matagal sa iyo, mahal ko\u00a0</p>',
    "Short Song": '<span class="lyrics__content">Too short</span>',
    "No Container": '<html>Please verify you are human</html>',
}
OVH = {
    ("Queen", "Bohemian Rhapsody"): "Is this the real life?\r\nIs this just fantasy?\r\n\r\nCaught in a landslide, no escape from reality",
    ("_", "Leaves"): "  Leaves fall\nfrom the tree  ",
    ("Moira Dela Torre", "Tagpuan"): "Sa wakas, nandito na ang tagpuan",
}


class H(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def send(self, code, body, ctype="text/html; charset=utf-8"):
        b = body.encode("utf-8") if isinstance(body, str) else body
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def do_GET(self):
        u = urllib.parse.urlsplit(self.path)
        path = urllib.parse.unquote(u.path)
        if path == "/api/search/multi":
            q = urllib.parse.parse_qs(u.query).get("q", [""])[0]
            page = GENIUS.get(q)
            hits = [{"result": {"url": f"{BASE}/genius-page/{page}"}}] if page else []
            data = {"response": {"sections": [{"type": "top_hit", "hits": []}, {"type": "song", "hits": hits}]}}
            return self.send(200, json.dumps(data), "application/json")
        if path.startswith("/genius-page/"):
            name = path.split("/")[-1]
            if name == "short":
                return self.send(200, '<div data-lyrics-container="true">la la la</div><div>')
            if name == "nocont":
                return self.send(200, "<html>nothing here</html>")
            return self.send(200, open(os.path.join(HERE, name), "rb").read())
        if path.startswith("/search/"):
            q = path[len("/search/"):]
            if q in MXM:
                slug = urllib.parse.quote(q.replace(" ", "-"))
                return self.send(200, f'<a class="x" href="/lyrics/{slug}">x</a>')
            return self.send(200, "<html>No results</html>")
        if path.startswith("/lyrics/"):
            q = path[len("/lyrics/"):].replace("-", " ")
            return self.send(200, MXM.get(q, ""))
        if path.startswith("/v1/"):
            parts = path[len("/v1/"):].split("/", 1)
            key = (parts[0], parts[1] if len(parts) > 1 else "")
            if key in OVH:
                return self.send(200, json.dumps({"lyrics": OVH[key]}), "application/json")
            return self.send(404, json.dumps({"error": "No lyrics found"}), "application/json")
        self.send(404, "not found")


ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
