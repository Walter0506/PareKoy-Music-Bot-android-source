# Python 3.3's _ask_gemini, copied line for line (only self.reply/self.log are replaced by print),
# to see what the PC bot really does with the same question.
import ast, json, os, ssl, sys, time, textwrap, urllib.parse, urllib.request

# Python 3.3's own reply_long, taken out of yt_streamer.pyw with ast
_src = open("/home/sprite/android/py33ref/yt_streamer.pyw", encoding="utf-8").read()
_lines = _src.splitlines()
_node = next(n for n in ast.walk(ast.parse(_src)) if isinstance(n, ast.FunctionDef) and n.name == "reply_long")
_ns = {"time": time}
exec(textwrap.dedent("\n".join(_lines[_node.lineno - 1:_node.end_lineno])), _ns)
class _B:
    def reply(self, uid, cid, mtype, text):
        print("REPLY:", text)
_B.reply_long = _ns["reply_long"]

T = {"ai_thinking": "\U0001F914 Thinking...", "ai_response": "\U0001F916 {answer}",
     "ai_no_answer": "I couldn't find an answer.", "ai_error": "AI error: {err}"}

def ask(question):
    t0 = time.time()
    try:
        print("REPLY:", T['ai_thinking'])
        encoded_q = urllib.parse.quote(question, safe='')
        url = os.environ.get("AIURL", "https://gemini-3-flash-api-sujan.vercel.app/") + encoded_q
        ctx = ssl.create_default_context()
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
        answer = None
        for attempt in range(3):
            try:
                with urllib.request.urlopen(req, context=ctx, timeout=20) as r:
                    data = json.loads(r.read().decode('utf-8'))
                answer = data.get("response", "").strip()
                break
            except Exception as retry_err:
                print(f"  attempt {attempt + 1} failed after {time.time() - t0:.1f} s: {retry_err!r}")
                if attempt < 2:
                    time.sleep(2)
                else:
                    raise retry_err
        if not answer:
            answer = T['ai_no_answer']
        reply_text = T['ai_response'].format(answer=answer)
        if len(reply_text) > 480:
            _B().reply_long(0, 0, 0, reply_text)
        else:
            print("REPLY:", reply_text)
    except Exception as ex:
        print("LOG: Gemini AI error:", ex)
        print("REPLY:", T['ai_error'].format(err=str(ex)))
    print(f"total {time.time() - t0:.1f} s")

if __name__ == "__main__":
    ask(" ".join(sys.argv[1:]))
