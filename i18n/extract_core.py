#!/usr/bin/env python3
"""1.9: finds the text the bot can send to TeamTalk and turns it into message templates.

Every chain of string concatenation in core/ ("a" + x + "b") becomes the template "a{0}b".
Templates are split into lines, because the bot translates a message line by line.
Writes i18n/core_candidates.tsv (file:line, template) for review; the reviewed list is
i18n/en_bot.txt.
"""
import re, sys, os, glob, json

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, 'core/src/main/java/com/parekoy/bot')

TOK = re.compile(r'''
  (?P<ws>\s+)
 | (?P<lc>//[^\n]*)
 | (?P<bc>/\*.*?\*/)
 | (?P<str>"(?:[^"\\\n]|\\.)*")
 | (?P<chr>'(?:[^'\\\n]|\\.)+')
 | (?P<num>\d[\w.]*)
 | (?P<id>[A-Za-z_$][\w$]*)
 | (?P<op>==|!=|<=|>=|&&|\|\||\+\+|--|\+=|-=|->|::|[{}()\[\];,.?:+\-*/%<>=!&|^~@])
''', re.S | re.X)

def tokens(src):
    out = []
    pos = 0
    line = 1
    while pos < len(src):
        m = TOK.match(src, pos)
        if not m:
            pos += 1
            continue
        k = m.lastgroup
        t = m.group(k)
        if k not in ('ws', 'lc', 'bc'):
            out.append((k, t, line))
        line += t.count('\n')
        pos = m.end()
    return out

def unescape(lit):
    s = lit[1:-1]
    out = []
    i = 0
    while i < len(s):
        c = s[i]
        if c == '\\' and i + 1 < len(s):
            n = s[i + 1]
            if n == 'u':
                j = i + 1
                while j < len(s) and s[j] == 'u': j += 1
                out.append(chr(int(s[j:j + 4], 16)))
                i = j + 4
                continue
            out.append({'n': '\n', 't': '\t', 'r': '\r', '"': '"', "'": "'", '\\': '\\', 'b': '\b', 'f': '\f', '0': '\0'}.get(n, n))
            i += 2
            continue
        out.append(c)
        i += 1
    # Java strings are UTF-16: join surrogate pairs
    return ''.join(out).encode('utf-16', 'surrogatepass').decode('utf-16')

STOP = {',', ';', '(', ')', '{', '}', '?', ':', '==', '!=', '&&', '||', '=', '+=', '->', 'return', '[', ']', '<', '>', '<=', '>='}
OPEN = {'(': ')', '[': ']', '{': '}'}

def chains(toks):
    """Yields (line, operands, context) where operands is a list of str (literal) or None."""
    used = set()
    for i, (k, t, ln) in enumerate(toks):
        if k != 'str' or i in used:
            continue
        # walk back to the start of the additive chain
        j = i
        depth = 0
        while j > 0:
            pk, pt, _ = toks[j - 1]
            if pt in (')', ']'):
                depth += 1
            elif pt in ('(', '['):
                if depth == 0: break
                depth -= 1
            elif depth == 0 and (pt in STOP or pt in ('{', '}', ';')):
                break
            j -= 1
        # walk forward collecting operands at depth 0
        ops = []
        cur = []
        depth = 0
        e = j
        while e < len(toks):
            k2, t2, _ = toks[e]
            if depth == 0 and (t2 in STOP and t2 not in ('(', '[')):
                break
            if t2 in ('(', '['):
                depth += 1
            elif t2 in (')', ']'):
                if depth == 0: break
                depth -= 1
            if depth == 0 and t2 == '+':
                ops.append(cur)
                cur = []
            else:
                cur.append(e)
            e += 1
        ops.append(cur)
        operands = []
        for o in ops:
            if len(o) == 1 and toks[o[0]][0] == 'str':
                operands.append(unescape(toks[o[0]][1]))
                used.add(o[0])
            elif o:
                operands.append(None)
        ctx = ' '.join(t for _, t, _ in toks[max(0, j - 6):j])
        if any(isinstance(x, str) for x in operands):
            yield ln, operands, ctx

def template(operands):
    out = []
    n = 0
    for o in operands:
        if o is None:
            if out and out[-1].startswith('{') and out[-1].endswith('}') and re.fullmatch(r'\{\d+\}', out[-1]):
                continue  # two dynamic parts in a row: one placeholder
            out.append('{%d}' % n)
            n += 1
        else:
            out.append(o)
    return ''.join(out)

LOGCTX = re.compile(r'(\blog\b|\bappLog\b|\baddLog\b|System \. (out|err)|\bLog \. [dweiv]\b|debug|dbg)\s*\($|(\blog|appLog|addLog|dbg|debugLog) \($')

def main():
    rows = []
    for f in sorted(glob.glob(os.path.join(SRC, '*.java'))):
        name = os.path.basename(f)
        toks = tokens(open(f, encoding='utf-8').read())
        for ln, operands, ctx in chains(toks):
            if re.search(r'(\blog|appLog|addLog|dlog|debug|println|printf|Log \. \w) \($', ctx):
                continue
            if re.search(r'\. (get|contains|equals|put|startsWith|compile|setRequestProperty|getProperty|endsWith|replaceAll|'
                         r'getHeaderField|matches|getLong|getInt|getString|getBoolean|equalsIgnoreCase|replace|indexOf|lastIndexOf|containsKey|'
                         r'asList|split|opt|optString|optInt|has|remove|getJSONObject|getJSONArray|addRequestProperty|setProperty|'
                         r'regionMatches|getBytes|forName|getResourceAsStream|header|cookie|param) \($', ctx):
                continue
            if re.search(r'(SuppressWarnings|Pattern \. compile|Locale \. ROOT ,|"User-Agent" ,|"Accept" ,|"GET" ,|"POST" ,) ?\(?$', ctx):
                continue
            tpl = template(operands)
            for line in tpl.split('\n'):
                rows.append((name, ln, ctx, line))
    seen = {}
    for name, ln, ctx, line in rows:
        seen.setdefault(line, []).append('%s:%d' % (name, ln))
    with open(os.path.join(ROOT, 'i18n/core_candidates.tsv'), 'w', encoding='utf-8') as o:
        for line, where in seen.items():
            if not re.search(r'[A-Za-z]{3,}', line):
                continue
            o.write(json.dumps(line, ensure_ascii=False) + '\t' + ','.join(where[:4]) + '\n')
    print(len(rows), len(seen))

if __name__ == '__main__':
    main()
