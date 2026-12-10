#!/usr/bin/env python3
"""1.4 test: an HTTP CONNECT proxy and a SOCKS5 proxy, both with a login (user/pass),
that log every host they carry, so the test shows what really went through them.
usage: testproxy.py http|socks5 PORT USER PASS LOGFILE"""
import socket, threading, sys, base64, struct, time

kind, port, USER, PASS, LOG = sys.argv[1], int(sys.argv[2]), sys.argv[3], sys.argv[4], sys.argv[5]
lock = threading.Lock()


def log(m):
    with lock:
        with open(LOG, "a") as f:
            f.write("%.3f %s\n" % (time.time(), m))


def pipe(a, b):
    def cp(x, y):
        try:
            while True:
                d = x.recv(65536)
                if not d:
                    break
                y.sendall(d)
        except Exception:
            pass
        try:
            y.shutdown(socket.SHUT_WR)
        except Exception:
            pass
    t = threading.Thread(target=cp, args=(a, b), daemon=True)
    t.start()
    cp(b, a)
    t.join(5)
    a.close(); b.close()


def rd(c, n):
    b = b""
    while len(b) < n:
        d = c.recv(n - len(b))
        if not d:
            raise IOError("eof")
        b += d
    return b


def http(c):
    h = b""
    while b"\r\n\r\n" not in h:
        d = c.recv(1)
        if not d:
            return
        h += d
    lines = h.decode("latin1").split("\r\n")
    m, target = lines[0].split(" ")[:2]
    auth = [l for l in lines if l.lower().startswith("proxy-authorization:")]
    want = "Basic " + base64.b64encode(("%s:%s" % (USER, PASS)).encode()).decode()
    if not auth or auth[0].split(":", 1)[1].strip() != want:
        log("HTTP 407 %s %s" % (m, target))
        c.sendall(b"HTTP/1.1 407 Proxy Authentication Required\r\nProxy-Authenticate: Basic\r\nContent-Length: 0\r\n\r\n")
        c.close(); return
    if m != "CONNECT":
        c.sendall(b"HTTP/1.1 405 x\r\n\r\n"); c.close(); return
    host, p = target.rsplit(":", 1)
    log("HTTP CONNECT %s" % target)
    u = socket.create_connection((host, int(p)), 15)
    u.settimeout(None)
    c.sendall(b"HTTP/1.1 200 OK\r\n\r\n")
    pipe(c, u)


def socks(c):
    ver, n = rd(c, 2)
    methods = rd(c, n)
    if 2 not in methods:
        log("SOCKS no login offered")
        c.sendall(b"\x05\xff"); c.close(); return
    c.sendall(b"\x05\x02")
    rd(c, 1); ul = rd(c, 1)[0]; u = rd(c, ul).decode(); pl = rd(c, 1)[0]; pw = rd(c, pl).decode()
    if (u, pw) != (USER, PASS):
        log("SOCKS bad login")
        c.sendall(b"\x01\x01"); c.close(); return
    c.sendall(b"\x01\x00")
    v, cmd, _, at = rd(c, 4)
    if at == 3:
        host = rd(c, rd(c, 1)[0]).decode()
    elif at == 1:
        host = socket.inet_ntoa(rd(c, 4))
    else:
        host = socket.inet_ntop(socket.AF_INET6, rd(c, 16))
    p = struct.unpack(">H", rd(c, 2))[0]
    log("SOCKS CONNECT %s:%d" % (host, p))
    try:
        up = socket.create_connection((host, p), 15)
        up.settimeout(None)
    except Exception:
        c.sendall(b"\x05\x04\x00\x01\0\0\0\0\0\0"); c.close(); return
    c.sendall(b"\x05\x00\x00\x01\0\0\0\0\0\0")
    pipe(c, up)


s = socket.socket()
s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
s.bind(("127.0.0.1", port))
s.listen(64)
while True:
    c, _ = s.accept()
    threading.Thread(target=(http if kind == "http" else socks), args=(c,), daemon=True).start()
