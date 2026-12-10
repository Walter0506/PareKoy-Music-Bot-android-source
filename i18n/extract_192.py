#!/usr/bin/env python3
"""1.9.2: finds every English line the app's screens, dialogs, toasts, notifications and the
Log screen can show that the language file doesn't list yet, and adds it to en.txt (the msg.*
lines). Run from the project root:  python3 i18n/extract_192.py [--write]

What it reads:
  - app/*.java: every string the code builds for a screen (any call but the technical ones in
    TECH: file names, prefs keys, intents, regexes, ...)
  - app/*.java and core/*.java: the lines written to the Log screen (log, appLog, addLog, pf.log)
Lines are split at \n (the app translates line by line), and each is checked by user_text().
"""
import glob
import os
import re
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_scan as A  # noqa: E402

ROOT = A.ROOT
EN = os.path.join(ROOT, 'core/src/main/resources/com/parekoy/bot/i18n/en.txt')
CORE = os.path.join(ROOT, 'core/src/main/java/com/parekoy/bot')
LOG_CALLS = {'log', 'appLog', 'addLog', 'warn', 'note'}
# calls whose strings are never shown: keys, files, intents, parsing, exceptions, debugging
TECH = {
    'equals', 'equalsIgnoreCase', 'startsWith', 'endsWith', 'contains', 'indexOf', 'lastIndexOf',
    'replace', 'replaceAll', 'replaceFirst', 'split', 'matches', 'compile', 'get', 'getString',
    'getLong', 'getInt', 'getBoolean', 'getFloat', 'put', 'putString', 'putLong', 'putInt',
    'putBoolean', 'putFloat', 'remove', 'has', 'opt', 'optString', 'optInt', 'optLong',
    'optBoolean', 'optJSONArray', 'optJSONObject', 'getJSONObject', 'getJSONArray', 'File',
    'Thread', 'SimpleDateFormat', 'IOException', 'RuntimeException', 'IllegalStateException',
    'IllegalArgumentException', 'Exception', 'Error', 'forName', 'getBytes', 'newWakeLock',
    'createWifiLock', 'getHeaderField', 'setRequestProperty', 'addRequestProperty', 'setProperty',
    'getProperty', 'exec', 'ProcessBuilder', 'command', 'add', 'addAll', 'Intent', 'setAction',
    'putExtra', 'getStringExtra', 'getBooleanExtra', 'getIntExtra', 'hasExtra', 'parse', 'Uri',
    'getSharedPreferences', 'getInstance', 'getSystemService', 'NotificationChannel', 'MediaSession',
    'newPlainText', 'd', 'e', 'w', 'i', 'v', 'println', 'print', 'printf', 'format', 'URL',
    'openConnection', 'setRequestMethod', 'getIdentifier', 'loadLibrary', 'getenv', 'environment',
    'toString', 'append', 'StringBuilder', 'valueOf', 'trim', 'toLowerCase', 'toUpperCase',
    'charAt', 'substring', 'length', 'isEmpty', 'containsKey', 'getOrDefault', 'putIfAbsent',
    'MessageDigest', 'getInstance', 'Locale', 'forLanguageTag', 'ComponentName', 'setClassName',
    'getColumnIndex', 'query', 'delete', 'mkdirs', 'exists', 'createTempFile', 'write', 'writeLine',
    'readLine', 'key', 'pref', 'prefs', 'edit', 'channel', 'tag', 'acquire', 'release',
    'setPackage', 'addCategory', 'resolveActivity', 'createChooser', 'ZipEntry', 'getEntry',
    'getResourceAsStream', 'getAsset', 'open', 'fromFile', 'getUriForFile', 'checkSelfPermission',
    'requestPermissions', 'el', 'attr', 'select', 'selectFirst', 'tt', 'ttCall', 'cmd', 'arg',
    'flag', 'option', 'setDataAndType', 'setType', 'putExtras', 'fmt', 'str', 'logLine',
    # 1.9.2: 'ui' is no longer here: a Lang.ui("...") line must be in en.txt too
}
# a Lang.fmt / f.fmt template is taken as it is (its {n} are its own)
FMT_CALLS = {'fmt'}


def existing():
    with open(EN, encoding='utf-8') as f:
        return [l.rstrip('\n') for l in f]


def clean(t):
    t = t.strip(' ')
    return t


JUNK = re.compile(r'^([0-9a-f]{32,}|#.*|=+ .*|[a-z0-9_.-]+|.*\b[a-z]+=\{\d+\}.*|[a-z0-9]+:\{\d+\}|Parekoy \?)$')
# lines the scanner can't see as one piece (a ternary inside the chain)
EXTRA = ['Channel, {0}']


def lines_of(tpl):
    out = []
    for part in tpl.split('\n'):
        p = clean(part)
        if not p:
            continue
        if not A.user_text(p) or '\x00' in p:
            continue
        # a part that is only placeholders and punctuation, or too technical to translate
        if not re.search(r'[A-Za-z]{2,}', re.sub(r'\{\d+\}', '', p)):
            continue
        p = renumber(p)
        if JUNK.match(p):
            continue
        out.append(p)
    return out


def renumber(p):
    """Placeholders numbered from {0} in order, as I18n's templates expect."""
    seen = {}

    def r(m):
        k = m.group(0)
        if k not in seen:
            seen[k] = '{%d}' % len(seen)
        return seen[k]
    # when the part was cut from a longer template its numbers may start at {3}
    nums = [int(x) for x in re.findall(r'\{(\d+)\}', p)]
    if nums and nums == sorted(nums) and nums[0] != 0:
        return re.sub(r'\{\d+\}', r, p)
    if nums and len(set(nums)) == len(nums) and sorted(nums) != list(range(len(nums))):
        return re.sub(r'\{\d+\}', r, p)
    return p


def fmt_template(row):
    """A Lang.fmt("...{0}...") literal, kept as written."""
    ops = row['ops']
    if ops and all(o[0] == 'lit' for o in ops):   # "..." + "..." split over lines
        return ''.join(o[1] for o in ops)
    return None


def collect():
    found = []
    for f in sorted(glob.glob(os.path.join(A.APP, '*.java'))):
        _, _, rows = A.scan_file(f)
        for r in rows:
            if r['call'] in FMT_CALLS:
                t = fmt_template(r)
                if t:
                    found += [(x, os.path.basename(f), r['line']) for x in t.split('\n') if ' ' in x.strip()]
                continue
            if r['call'] in TECH:
                continue
            for l in lines_of(A.template_of(r['ops'])):
                found.append((l, os.path.basename(f), r['line']))
    for f in sorted(glob.glob(os.path.join(CORE, '*.java'))):
        _, _, rows = A.scan_file(f)
        for r in rows:
            if r['call'] in FMT_CALLS:
                t = fmt_template(r)
                if t:
                    found += [(x, os.path.basename(f), r['line']) for x in t.split('\n') if ' ' in x.strip()]
                continue
            if r['call'] not in LOG_CALLS:
                continue
            for l in lines_of(A.template_of(r['ops'])):
                found.append((l, os.path.basename(f), r['line']))
    found += [(x, 'extra', 0) for x in EXTRA]
    return found


def main():
    have = set(existing())
    new, seen = [], set()
    for l, f, n in collect():
        if l in have or l in seen:
            continue
        seen.add(l)
        new.append((l, f, n))
    for l, f, n in new:
        print('%s:%s\t%s' % (f, n, l))
    print(len(new), 'new lines', file=sys.stderr)
    if '--write' in sys.argv:
        with open(EN, 'a', encoding='utf-8') as out:
            for l, _, _ in new:
                out.write(l.replace('\\', '\\\\') + '\n')


if __name__ == '__main__':
    main()
