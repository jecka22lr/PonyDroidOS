#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copies the texts the app uses out of Traditional T9's resources, in every language they have. Usage: texts.py TT9_RES APP_MAIN
import re, sys, pathlib
O, M = map(pathlib.Path, sys.argv[1:3])
src = ''.join(p.read_text() for p in list((M/'java').rglob('*.java')) + [M/'AndroidManifest.xml'])
used = set(re.findall(r'(?<!android\.)R\.string\.(\w+)', src)); own = set(re.findall(r'name="(\w+)"', (M/'res/values/own.xml').read_text())); need = used - own
found = set()
for d in sorted(O.glob('values*')):
    f = d/'strings.xml'
    if not f.exists(): continue
    out = []
    for m in re.finditer(r'<string name="(\w+)"([^>]*)>(.*?)</string>', f.read_text(), re.S):
        if m[1] in need: out.append('    <string name="%s"%s>%s</string>' % (m[1], m[2], re.sub(r'\bTT9\b', 'EquestrianT9', m[3]))); found.add(m[1])
    t = M/'res'/d.name; t.mkdir(exist_ok=True)
    (t/'strings.xml').write_text('<?xml version="1.0" encoding="utf-8"?>\n<!-- From Traditional T9 (Apache 2.0), Copyright Dimo Karaivanov and contributors -->\n<resources>\n' + '\n'.join(out) + '\n</resources>\n')
    print(d.name, len(out))
print('missing:', need - found, 'unused own:', own - used)
