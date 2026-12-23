#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Our texts inside Android's own parts live in patches, where Weblate can't reach them. This keeps a readable copy.

texts.py out REPO   writes texts/<part>/res/values/strings.xml with every text we added (called by export.py)
texts.py in REPO    brings translations from the repository back into the source tree (run it BEFORE every export)
"""
import glob, os, re, subprocess, sys
import xml.etree.ElementTree as ET
from xml.sax.saxutils import escape
C = os.path.expanduser('~/crdroid/'); DEV = C + 'device/kyocera/kyf42/'
PARTS = {   # name: project, its res folder
    'android': ('frameworks/base', 'core/res/res'), 'systemui': ('frameworks/base', 'packages/SystemUI/res'), 'package-installer': ('frameworks/base', 'packages/PackageInstaller/res'),
    'settings': ('packages/apps/Settings', 'res'), 'settings-search': ('packages/apps/SettingsIntelligence', 'res'), 'dialer': ('packages/apps/Dialer', 'java/com/android'), 'launcher3': ('packages/apps/Launcher3', 'res'),
    'setup-wizard': ('packages/apps/SetupWizard', 'res'), 'permissions': ('packages/apps/PermissionController', 'res'), 'crdroid-settings': ('packages/apps/crDroidSettings', 'res')}
MINE = 'pony_translated.xml'
git = lambda d, *a: subprocess.run(['git', '-C', d, *a], capture_output=True, text=True).stdout
def strings(xml):   # name: raw line(s) as written, so escapes stay as they are
    return {m[1]: m[0] for m in re.finditer(r'<string\s+name="([^"]+)"(?![^>]*translatable="false")[^>]*>.*?</string>', xml, re.S)}
def ours(project, res):
    """Every text of this part whose name upstream doesn't have."""
    d = C + project; o = {}
    for f in sorted(glob.glob(f'{d}/{res}/**/values/*.xml', recursive=True) + glob.glob(f'{d}/{res}/values/*.xml')):
        r = os.path.relpath(f, d); s = strings(open(f, encoding='utf8').read())
        if not s or not git(d, 'status', '--porcelain', '--', r): continue
        old = strings(git(d, 'show', 'HEAD:' + r))
        for n, x in s.items():
            if n not in old: o[n] = (x, os.path.dirname(os.path.dirname(f)))
    return o
def out(repo):
    n = 0
    for part, (p, res) in PARTS.items():
        o = ours(p, res)
        if not o: continue
        base = f'{repo}/texts/{part}/res'; os.makedirs(base + '/values', exist_ok=True); n += len(o)
        open(base + '/values/strings.xml', 'w', encoding='utf8').write('<?xml version="1.0" encoding="utf-8"?>\n<!-- Texts PonyDroidOS adds to this part of Android. A copy for translators, the code itself is in patches/. -->\n<resources>\n' + ''.join(f'    {x}\n' for x, _ in o.values()) + '</resources>\n')
        langs = {}
        for where in {w for _, w in o.values()}:
            for f in glob.glob(f'{where}/values-*/{MINE}'): langs.setdefault(f.split('/')[-2], {}).update(strings(open(f, encoding='utf8').read()))
        for l, t in langs.items():
            os.makedirs(f'{base}/{l}', exist_ok=True); write(f'{base}/{l}/strings.xml', {k: t[k] for k in o if k in t})
        print(f'  texts/{part}: {len(o)} texts, {len(langs)} translations')
    return n
def write(f, t):
    s = '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n' + ''.join(f'    {x}\n' for x in t.values()) + '</resources>\n'
    ET.fromstring(s.encode())   # broken XML never reaches the tree
    if os.path.exists(f) and open(f, encoding='utf8').read() == s: return 0
    os.makedirs(os.path.dirname(f), exist_ok=True); open(f, 'w', encoding='utf8').write(s); return 1
def back(repo):
    """repo is the folder that holds PonyDroidOS, PonyCamera and PonyPointer."""
    n = 0
    for part, (p, res) in PARTS.items():
        o = ours(p, res)
        for f in glob.glob(f'{repo}/PonyDroidOS/texts/{part}/res/values-*/strings.xml'):
            t = strings(open(f, encoding='utf8').read()); by = {}
            for k, x in t.items():
                if k in o: by.setdefault(o[k][1], {})[k] = x
            for where, x in by.items(): n += write(f'{where}/{f.split("/")[-2]}/{MINE}', x)
    for a, b in ((repo + '/PonyDroidOS/device/', DEV), (repo + '/PonyCamera/', os.path.expanduser('~/opencamera/')), (repo + '/PonyPointer/', os.path.expanduser('~/c9/'))):
        for f in glob.glob(a + '**/res/values-*/*.xml', recursive=True):
            r = f[len(a):]; name = os.path.basename(f)
            if name not in ('texts.xml', 'strings.xml', 'pony_texts.xml', 'conky.xml'): continue
            if a != repo + '/PonyDroidOS/device/' and name == 'strings.xml': continue   # upstream's own
            if r.startswith(('ponydroidos/iconpacks', 'ponydroidos/controls')) or not os.path.exists(b + re.sub(r'values-[^/]+', 'values', r)): continue
            s = open(f, encoding='utf8').read(); ET.fromstring(s.encode())
            if os.path.exists(b + r) and open(b + r, encoding='utf8').read() == s: continue
            os.makedirs(os.path.dirname(b + r), exist_ok=True); open(b + r, 'w', encoding='utf8').write(s); n += 1
    fs = DEV + 'ponydroidos/failsafe/'   # the boot failure screen has its texts drawn in: draw them again when one changed
    if n and max(map(os.path.getmtime, glob.glob(fs + 'res/values*/strings.xml'))) > os.path.getmtime(fs + 'font.h'): subprocess.run([sys.executable, fs + 'make_font.py'], check=True)
    print('translations brought into the tree:', n, 'files')
if __name__ == '__main__':
    if len(sys.argv) != 3 or sys.argv[1] not in ('in', 'out'): sys.exit(__doc__)
    if sys.argv[1] == 'out': print(out(sys.argv[2]), 'texts')
    else: back(sys.argv[2])
