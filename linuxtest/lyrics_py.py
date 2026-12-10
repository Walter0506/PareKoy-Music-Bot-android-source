# Runs Python 3.3's own lyrics code (the methods are taken straight out of yt_streamer.pyw with
# ast, not retyped) for a list of queries, and saves what each source returned, so the Android
# version can be compared with it word for word.
import ast, json, os, re, sys, time, urllib.parse, urllib.request, textwrap

SRC = "/home/sprite/android/py33ref/yt_streamer.pyw"
NAMES = {"_parse_artist_title", "_fetch_lyrics_from_api", "_fetch_from_genius",
         "_fetch_from_musixmatch", "_fetch_from_lyricsovh"}

src = open(SRC, encoding="utf-8").read()
tree = ast.parse(src)
lines = src.splitlines()
funcs = {}
for node in ast.walk(tree):
    if isinstance(node, ast.FunctionDef) and node.name in NAMES and node.name not in funcs:
        funcs[node.name] = textwrap.dedent("\n".join(lines[node.lineno - 1:node.end_lineno]))
assert set(funcs) == NAMES, set(funcs)

class Bot:
    def __init__(self):
        self.logs = []
    def log(self, m):
        self.logs.append(m)
        print("   LOG:", m)

ns = {"re": re, "json": json, "time": time, "urllib": urllib}
MOCK = os.environ.get("LYMOCK")  # only the three site addresses change, for the stand-in test
for name, code in funcs.items():
    if MOCK:
        code = (code.replace("https://genius.com", MOCK).replace("https://www.musixmatch.com", MOCK)
                    .replace("https://api.lyrics.ovh", MOCK))
    exec(code, ns)
    setattr(Bot, name, ns[name])

if __name__ == "__main__":
    out_dir = sys.argv[1]
    os.makedirs(out_dir, exist_ok=True)
    for i, q in enumerate(sys.argv[2:]):
        b = Bot()
        artist, title = b._parse_artist_title(q)
        print(f"== {q!r} -> artist={artist!r} title={title!r}")
        found = b._fetch_lyrics_from_api(artist, title)
        rec = {"query": q, "artist": artist, "title": title,
               "found": [[n, t] for n, t in found], "logs": b.logs}
        print("   sources:", [n for n, _ in found], [len(t) for _, t in found])
        with open(os.path.join(out_dir, f"py_{i:02d}.json"), "w", encoding="utf-8") as f:
            json.dump(rec, f, ensure_ascii=False, indent=1)
