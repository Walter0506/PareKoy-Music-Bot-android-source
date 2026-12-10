#!/usr/bin/env python3
"""0.14 stand-in for the free Gemini address the ai command uses, for the cases the real one can't be
made to give on demand. The question (the path) picks the answer:
  long...    a 1,300-character answer with lines and one 600-character line (checks Python's reply_long)
  empty...   {"response": ""}
  err500...  HTTP 500
  slow...    answers after 25 seconds (longer than the 20 second timeout)
  notjson... an HTML page
  anything else: {"response": "You asked: <question>"}
Each request is logged with its time, to count the tries.
usage: aimock.py <port> <logfile>
"""
import json, sys, time, urllib.parse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(sys.argv[1]); LOG = sys.argv[2]
LONG = ("Line one of a long answer about OPM.\n" + ("OPM means Original Pilipino Music. " * 17).strip() + "\n"
        + "\n".join(f"Point {i}: Ben&Ben, Eraserheads and Moira Dela Torre are well known." for i in range(1, 11)))


class H(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def send(self, code, body, ctype="application/json"):
        b = body.encode("utf-8")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def do_GET(self):
        q = urllib.parse.unquote(self.path[1:])
        with open(LOG, "a") as f:
            f.write(f"{time.strftime('%H:%M:%S')} {self.headers.get('User-Agent')} {self.path}\n")
        if q.startswith("long"):
            return self.send(200, json.dumps({"response": LONG}))
        if q.startswith("empty"):
            return self.send(200, json.dumps({"response": "  "}))
        if q.startswith("err500"):
            return self.send(500, "oops", "text/plain")
        if q.startswith("slow"):
            time.sleep(25)
            return self.send(200, json.dumps({"response": "too late"}))
        if q.startswith("notjson"):
            return self.send(200, "<html>hello</html>", "text/html")
        return self.send(200, json.dumps({"response": "You asked: " + q}))


ThreadingHTTPServer(("127.0.0.1", PORT), H).serve_forever()
