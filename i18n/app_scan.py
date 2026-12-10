#!/usr/bin/env python3
"""1.9: finds the English text on the app's screens that is still written in the Java code.

For each string-literal chain in app/src/main/java, works out the call it is an argument of
(setText, makeText, setTitle, a Ui helper...). scan() returns them with token positions, so
convert_app.py can replace them with resources. Run alone: prints the calls and counts.
"""
import os, re, sys, glob, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import extract_core as E

ROOT = E.ROOT
APP = os.path.join(ROOT, 'app/src/main/java/com/parekoy/android')

# calls whose String arguments are shown to people
UI_CALLS = {
    'setText', 'setTitle', 'setMessage', 'setHint', 'setPositiveButton', 'setNegativeButton', 'setNeutralButton',
    'makeText', 'setContentDescription', 'setContentTitle', 'setContentText', 'setTicker', 'setSubText',
    'addAction', 'setItems', 'setError', 'append', 'setSummary', 'setLabel', 'setTooltipText', 'setBigContentTitle',
    'bigText', 'setSummaryText', 'add', 'toast', 'say', 'status', 'setStatus', 'showError', 'confirm', 'ask',
    'button', 'label', 'title', 'header', 'note', 'section', 'row', 'hint', 'field', 'check', 'radio', 'choice',
    'small', 'big', 'heading', 'text', 'info', 'warn', 'alert', 'dialog', 'message', 'setButton', 'btn', 'addRow',
    'switchRow', 'spinner', 'menuItem', 'addButton', 'addLabel', 'addCheck', 'addHeader', 'addNote', 'addField',
    'setStatusText', 'showMsg', 'show', 'notifyUser', 'tv', 'line', 'pair', 'kv', 'item', 'opt', 'option',
    'createChooser', 'putExtra', 'setStateDescription', 'announceForAccessibility', 'setNegative', 'setPositive',
}
# never: keys, files, logs, intents, regexes, comparisons
NOT_CALLS = {'log', 'appLog', 'addLog', 'd', 'e', 'w', 'i', 'v', 'println', 'equals', 'equalsIgnoreCase', 'startsWith',
             'endsWith', 'contains', 'getString', 'putString', 'getInt', 'putInt', 'getBoolean', 'putBoolean', 'getLong',
             'putLong', 'getSharedPreferences', 'File', 'compile', 'matches', 'replace', 'replaceAll', 'split', 'indexOf',
             'parse', 'setAction', 'Intent', 'setType', 'getStringExtra', 'opt', 'optString', 'has', 'getJSONObject',
             'getJSONArray', 'remove', 'get', 'setRequestProperty', 'format', 'createNotificationChannel', 'NotificationChannel',
             'loadLibrary', 'getIdentifier', 'getColumnIndex', 'query', 'exec', 'ProcessBuilder', 'forName', 'getMethod',
             'URL', 'Uri', 'fromParts', 'setDataAndType', 'getExternalFilesDir', 'getSystemService', 'Pattern', 'valueOf',
             'newWakeLock', 'acquire', 'createWifiLock', 'setClassName', 'ComponentName', 'putExtraString', 'fileLog',
             'logLine', 'note_', 'crumb', 'SessionLog', 'write', 'writeLine', 'trace', 'dbg', 'debug', 'tag'}

def enclosing_call(toks, j):
    """name of the call whose argument list contains token j (None at top level)."""
    depth = 0
    k = j - 1
    while k >= 0:
        t = toks[k][1]
        if t in (')', ']', '}'):
            depth += 1
        elif t in ('(', '[', '{'):
            if depth == 0:
                if t == '(' and k > 0 and toks[k - 1][0] == 'id':
                    return toks[k - 1][1]
                if t == '{':
                    return '{'
                return t
            depth -= 1
        elif depth == 0 and t == ';':
            return None
        k -= 1
    return None

def scan_file(path):
    """-> list of dicts: start, end (token span), ops (list of (kind, text)), call, line, template"""
    src = open(path, encoding='utf-8').read()
    toks = E.tokens(src)
    # token -> char offset, for replacing
    out = []
    used = set()
    for i, (k, t, ln) in enumerate(toks):
        if k != 'str' or i in used:
            continue
        j = i
        depth = 0
        while j > 0:
            pt = toks[j - 1][1]
            if pt in (')', ']'):
                depth += 1
            elif pt in ('(', '['):
                if depth == 0: break
                depth -= 1
            elif depth == 0 and (pt in E.STOP or pt in ('{', '}', ';')):
                break
            j -= 1
        ops, cur, depth, e = [], [], 0, j
        while e < len(toks):
            t2 = toks[e][1]
            if depth == 0 and (t2 in E.STOP and t2 not in ('(', '[')):
                break
            if t2 in ('(', '['):
                depth += 1
            elif t2 in (')', ']'):
                if depth == 0: break
                depth -= 1
            if depth == 0 and t2 == '+':
                ops.append(cur); cur = []
            else:
                cur.append(e)
            e += 1
        ops.append(cur)
        if any(not o for o in ops):
            continue
        # a ternary or cast ahead of the chain belongs to it only if it starts at j
        operands = []
        for o in ops:
            if len(o) == 1 and toks[o[0]][0] == 'str':
                operands.append(('lit', E.unescape(toks[o[0]][1]), o))
                used.add(o[0])
            else:
                operands.append(('expr', None, o))
        call = enclosing_call(toks, j)
        prev = toks[j - 1][1] if j > 0 else ''
        out.append(dict(start=j, end=e, ops=operands, call=call, prev=prev, line=ln, toks=toks))
    return src, toks, out

def template_of(operands):
    parts, n = [], 0
    for kind, val, _ in operands:
        if kind == 'lit':
            parts.append(val)
        else:
            if parts and re.fullmatch(r'\{\d+\}', parts[-1] or ''):
                continue
            parts.append('{%d}' % n); n += 1
    return ''.join(parts)

def user_text(tpl):
    core = re.sub(r'\{\d+\}', ' ', tpl)
    if not re.search(r'[A-Za-z]{2,}', core):
        return False
    if re.search(r'(https?:|://|^[a-z_.]+$|^[A-Z_]+$|\\[sdw]|\.(json|txt|log|apk|zip|so|db)$|^[a-z]+/[a-z*+.-]+$|^#[0-9a-fA-F]{3,8}$|^android\.|^com\.|^--?[a-z])', tpl.strip()):
        return False
    if re.fullmatch(r'[A-Za-z]+', tpl.strip()) and not re.fullmatch(r'[A-Z][a-z]+', tpl.strip()):
        return False
    return True

if __name__ == '__main__':
    calls = collections.Counter()
    ex = {}
    for f in sorted(glob.glob(os.path.join(APP, '*.java'))):
        src, toks, rows = scan_file(f)
        for r in rows:
            tpl = template_of(r['ops'])
            if not user_text(tpl):
                continue
            calls[r['call']] += 1
            ex.setdefault(r['call'], []).append(os.path.basename(f) + ':' + str(r['line']) + ' ' + repr(tpl[:70]))
    for c, n in calls.most_common():
        print(n, repr(c), '|', ex[c][0])
