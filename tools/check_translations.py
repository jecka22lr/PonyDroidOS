#!/usr/bin/env python3
"""Checks every translation against the English: blanks, leftovers, how complete. Usage: check_translations.py [folder] (default: the device tree)"""
import collections, os, re, sys, xml.etree.ElementTree as ET
root = os.path.expanduser(sys.argv[1] if len(sys.argv) > 1 else '~/crdroid/device/kyocera/kyf42')
blanks = lambda t: sorted(re.findall(r'%(?:\d+\$)?[sd]|%%', t or ''))
def load(p):
    out = {}
    for e in ET.parse(p).getroot():
        if e.tag == 'string' and e.get('translatable') != 'false': out[e.get('name')] = ''.join(e.itertext())
        elif e.tag == 'plurals':
            for i in e: out[e.get('name') + ':' + i.get('quantity')] = ''.join(i.itertext())
    return out
bad = 0; done = collections.Counter(); total = 0
for d, _, fs in os.walk(root):
    if not d.endswith('/res/values'): continue
    for f in fs:
        if f not in ('texts.xml', 'pony_texts.xml'): continue
        en = load(f'{d}/{f}'); app = os.path.relpath(d, root).removesuffix('/res/values'); total += len(en); print(f'{app}: {len(en)} texts')
        for v in sorted(os.listdir(d + '/..')):
            p = f'{d}/../{v}/{f}'
            if not v.startswith('values-') or not os.path.exists(p): continue
            tr = load(p); done[v[7:]] += len(tr.keys() & en.keys())
            for k, t in tr.items():
                src = en.get(k, en.get(k.split(':')[0] + ':other') if ':' in k else None)
                if src is None: print(f'  {v[7:]} {k}: no longer in the English'); bad += 1
                elif blanks(t) != blanks(src): print(f'  {v[7:]} {k}: blanks {blanks(t)} instead of {blanks(src)}'); bad += 1
print(f'{total} texts in English'); [print(f'{l}: {n * 100 // total}%') for l, n in done.most_common()]
print('all fine' if not bad else f'{bad} to fix'); sys.exit(bool(bad))
