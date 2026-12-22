#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Makes the list behind the emoji page: groups and order from Unicode's emoji-test.txt, names, search words and newer emojis from CLDR.
# Usage: emoji.py emoji-test.txt CLDR/common OUT
import re, sys, xml.etree.ElementTree as E
test, cldr, out = sys.argv[1:4]
VS = '\ufe0f'; tones = [chr(c) for c in range(0x1F3FB, 0x1F400)]; bare = lambda s: s.replace(VS, ''); toned = lambda s: any(t in s for t in tones)
groups = []; known = {}; withtone = set(); vs = set()
for l in open(test, encoding='utf-8'):
    if m := re.match(r'# group: (.*)', l): groups.append([m[1].strip(), []]); continue
    if not (m := re.match(r'([0-9A-F ]+); (\S+)', l)): continue
    e = ''.join(chr(int(x, 16)) for x in m[1].split())
    if m[2] != 'fully-qualified': continue
    if toned(e): withtone.add(bare(e)); continue
    known[bare(e)] = e; groups[-1][1].append(e)
    if len(e) == 2 and e[1] == VS: vs.add(e[0])
names, words, order = {}, {}, []
for f in ('annotations', 'annotationsDerived'):
    for a in E.parse(f'{cldr}/{f}/en.xml').iter('annotation'):
        k = bare(a.get('cp')); t = (a.text or '').strip()
        if a.get('type') == 'tts': names[k] = t
        else: words[k] = t
        if toned(k): withtone.add(k)
        elif k not in order[-1:]: order.append(k)
where = {bare(e): g for g in groups for e in g[1]}
def full(k):
    """New ones come without the variation selector; the characters that need it are known from the old list."""
    return ''.join(c + (VS if c in vs and not (i + 1 < len(k) and k[i + 1] in tones) else '') for i, c in enumerate(k))
new = 0; prev = None
for k in order:
    if k in known: prev = k; continue
    if k not in names: continue
    c = ord(k[0])
    emoji = c >= 0x1F000 or '\u200d' in k and k[0] in known   # CLDR also names plain symbols
    if not emoji or 0x1F3FB <= c <= 0x1F3FF or 0x1F1E6 <= c <= 0x1F1FF and len(k) < 2 or c in range(0x1F000, 0x1F300) and len(k) < 2 : continue
    after = next((k[:n] for n in range(len(k) - 1, 0, -1) if k[:n] in where), prev) if '\u200d' in k else prev
    g = where[after]; at = [bare(x) for x in g[1]].index(after); g[1].insert(at + 1, full(k)); where[k] = g; known[k] = full(k); prev = k; new += 1
groups = [g for g in groups if g[1] and g[0] != 'Component']
with open(out, 'w', encoding='utf-8') as o:
    o.write('# Emojis with their names and search words. Data: Copyright Unicode, Inc., https://www.unicode.org/license.txt\n')
    for g, l in groups:
        o.write('@' + g + '\n')
        for e in l:
            k = bare(e); n = names.get(k, ''); have = set(re.findall(r'[a-z0-9]+', n.lower())); extra = []
            for w in re.findall(r'[a-z0-9]+', words.get(k, '').lower()):
                if w not in have: have.add(w); extra.append(w)
            o.write(f"{e}\t{'~' if k[0] + tones[0] + k[1:] in withtone else ''}\t{n}\t{' '.join(extra)}\n")
print('groups', [(g, len(l)) for g, l in groups], 'new since the list', new, 'without a name', sum(1 for _, l in groups for e in l if bare(e) not in names))
