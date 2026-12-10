#!/usr/bin/env python3
"""1.9.2: fails (exit code 1) when the app has user-visible English that a language file can't change.

Two checks, over app/src/main/java and the bot's log lines in core:
 1. every text the code builds for a screen, a dialog, a toast, a notification, an accessibility
    label or the Log screen is a line of en.txt (the list translators get), so a language file
    can translate it;
 2. no text goes straight into an Android call that shows it (setText, setTitle, setMessage,
    Toast.makeText, setContentTitle, setContentDescription...) without passing through the
    language lookup: Lang.ui / Lang.fmt / Lang.str, the Ui helpers, or Ui.Dialog (which translates).
Run from the project root: python3 i18n/scan_hardcoded.py   (HardcodedStrings192Test runs it.)
"""
import os
import re
import sys
import glob

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import app_scan as A          # noqa: E402
import extract_192 as X       # noqa: E402

# Android calls that show their text as it is
DIRECT = {'setText', 'setTitle', 'setMessage', 'setHint', 'setPositiveButton', 'setNegativeButton',
          'setNeutralButton', 'makeText', 'setContentDescription', 'setContentTitle', 'setContentText',
          'setTicker', 'setSubText', 'addAction', 'setItems', 'setError', 'setTooltipText',
          'setBigContentTitle', 'bigText', 'setSummaryText', 'setStateDescription',
          'announceForAccessibility', 'setButton', 'setSingleChoiceItems', 'setMultiChoiceItems',
          'setPaneTitle', 'setHintText', 'setRoleDescription', 'setLabel'}


def statement(toks, j):
    """Tokens of the statement the chain at token j is in (back to its ';' or '{')."""
    i, braces = j, 0
    while i > 0:
        t = toks[i - 1][1]
        if t == '}':
            braces += 1
        elif t == '{':
            if braces == 0:
                break
            braces -= 1
        elif t == ';' and braces == 0:
            break
        i -= 1
    return [x[1] for x in toks[i:j]]


def translated_receiver(src, toks, j):
    st = statement(toks, j)
    s = ' '.join(st)
    if 'Ui . Dialog' in s or 'Ui . ' in s:
        return True
    # d.setMessage("...") where d was declared as a Ui.Dialog
    if st:
        name = st[0]
        if re.match(r'[A-Za-z_]\w*$', name) and re.search(r'\bUi\.Dialog\s+' + re.escape(name) + r'\b', src):
            return True
    return False


def main():
    if os.environ.get('PAREKOY_SCAN_APP'):      # the test's own copy, with a planted mistake
        A.APP = os.environ['PAREKOY_SCAN_APP']
    have = set(X.existing())
    bad = []
    for l, f, n in X.collect():
        if l not in have:
            bad.append('%s:%s: not in the language file (en.txt): %s' % (f, n, l))
    for f in sorted(glob.glob(os.path.join(A.APP, '*.java'))):
        src, toks, rows = A.scan_file(f)
        for r in rows:
            if r['call'] not in DIRECT:
                continue
            t = A.template_of(r['ops'])
            if not A.user_text(t) or not re.search(r'[A-Za-z]{2,}', t):
                continue
            if translated_receiver(src, toks, r['start']):
                continue
            bad.append('%s:%s: shown without the language lookup (%s): %s'
                       % (os.path.basename(f), r['line'], r['call'], t.replace('\n', ' ')[:100]))
    for b in bad:
        print(b)
    print('%d hard-coded user-visible strings' % len(bad))
    return 1 if bad else 0


if __name__ == '__main__':
    sys.exit(main())
