#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 PonyDroidOS
"""Bakes font.h: the ASCII cells for the frame and the error lines, and every translated line as a small picture (shaped, right to left where needed).
The texts are in res/values*/strings.xml. Run it here after changing one, it needs Pillow with raqm and the Noto fonts of Fedora."""
import glob, os, re, sys
import xml.etree.ElementTree as ET
from PIL import Image, ImageDraw, ImageFont
os.chdir(os.path.dirname(os.path.abspath(__file__)))
def read(f):   # one language: (what happened, saved, saved in cache, not saved, [where it was saved], keys). A missing line stays English
    return {e.get('name'): (e.text or '').replace("\\'", "'").replace('\\"', '"') for e in ET.parse(f).getroot().iter('string')}
EN = read('res/values/strings.xml'); T = {}
for f in ['res/values/strings.xml'] + sorted(glob.glob('res/values-*/strings.xml')):
    l = f.split('/')[1][7:9] or 'en'; g = {**EN, **{k: v for k, v in read(f).items() if v.strip()}}
    T['he' if l == 'iw' else l] = (g['failed'], g['saved'], g['saved_cache'], g['not_saved'], [g['where_card'], g['where_internal'], g['where_cache'], g['where_nowhere']], g['keys'])
W, H, IW = 13, 27, 13 * 32
CJK, VF = '/usr/share/fonts/google-noto-sans-cjk-fonts/NotoSansCJK-Regular.ttc', '/usr/share/fonts/google-noto-vf/'
MONO = sys.argv[1] if len(sys.argv) > 1 else 'Go-Mono.ttf'   # by Lucida's designers, BSD licence
mono = ImageFont.truetype(MONO, 21)
for c in {c for v in T.values() for t in v for c in ''.join(t)}: assert ord(c) > 0x52f or mono.getmask(c).getbbox() or c == ' ', c
own = {'ja': ImageFont.truetype(CJK, 23, index=0), 'ko': ImageFont.truetype(CJK, 23, index=1), 'zh': ImageFont.truetype(CJK, 23, index=2),
       'ar': ImageFont.truetype(VF + 'NotoSansArabic[wght].ttf', 22), 'he': ImageFont.truetype(VF + 'NotoSansHebrew[wght].ttf', 24)}
RTL, NOSTART = ('ar', 'he'), '。、！，：・ー」）ゃゅょっァィェ.,!:'
def latin(c): return ord(c) < 0x590
def width(s, l):   # Latin words stay in the terminal font inside every script
    return sum((mono if m[1] else own[l]).getlength(m[0], **({} if m[1] or l not in RTL else {'direction': 'rtl'})) for m in runs(s, l))
def runs(s, l):
    if l not in own: return [(s, True)]
    if l == 'he': return [(m, not re.match('[\u0590-\u05ff ]', m)) for m in re.findall(r'[A-Za-z\[\]]+|[\u0590-\u05ff ]+|[^A-Za-z\[\]\u0590-\u05ff ]', s)]   # its font has no punctuation
    if l in RTL: return [(m, m[0] in '[]' or m[0].isascii() and m[0].isalpha()) for m in re.findall(r'[A-Za-z\[\]]+|[^A-Za-z\[\]]+', s)]
    return [(m, latin(m[0])) for m in re.findall(r'[\x20-\u058f]+|[^\x20-\u058f]+', s)]
def wrap(s, l):
    parts = re.findall(r'[!-~]+ ?|.', s) if l in ('ja', 'zh') else re.findall(r'\S+\s*', s); out, cur = [], ''
    for p in parts:
        if cur and width((cur + p).rstrip(), l) > IW:
            keep = ''
            if p[0] in NOSTART and l in ('ja', 'zh'): cur, keep = cur[:-1], cur[-1]
            out.append(cur.rstrip()); cur = keep + p.lstrip()
        else: cur += p
    return out + [cur.rstrip()]
def picture(s, l):
    assert width(s, l) <= IW + 1, (l, s, width(s, l))
    im = Image.new('L', (IW, H)); d = ImageDraw.Draw(im); rtl = l in RTL; x = IW if rtl else 0
    for t, m in runs(s, l):
        f = mono if m else own[l]; k = {'direction': 'rtl'} if rtl and not m else {}; w = f.getlength(t, **k)
        d.text((round(x - w) if rtl else round(x), 20), t, font=f, fill=255, anchor='ls', **k); x += -w if rtl else w
    return im.tobytes()
def rle(b):   # 0 is followed by how many zeros, anything else is itself
    o, i = [], 0
    while i < len(b):
        if b[i]: o.append(b[i]); i += 1; continue
        n = 1
        while i + n < len(b) and not b[i + n] and n < 255: n += 1
        o += [0, n]; i += n
    return o
def cell(c):
    im = Image.new('L', (W, H)); ImageDraw.Draw(im).text(((W - mono.getlength(c)) / 2, 20), c, font=mono, fill=255, anchor='ls'); return im.tobytes()
data, at, langs, most = [], [], [], 0
def lines(ls, l):
    a = len(at)
    for s in ls: at.append(len(data)); data.extend(rle(picture(s, l)))
    return a, len(ls)
for l, (oops, saved, cache, none, where, keys) in T.items():
    b = [lines(wrap(t, l), l) for t in (oops, saved, cache, none)] + [lines([t], l) for t in where + [keys]]
    print(l, [n for _, n in b[:4]]); langs.append((l, b)); most = max(most, b[0][1] + max(x[1] for x in b[1:4]))
head = Image.new('L', (IW, H * 2)); d = ImageDraw.Draw(head); big = ImageFont.truetype(CJK, 46, index=0); face = ImageFont.truetype(MONO, 44)
w = face.getlength(':(') + 22 + big.getlength('あちゃー'); x = (IW - w) / 2
d.text((x, 42), ':(', font=face, fill=255, anchor='ls'); d.text((x + face.getlength(':(') + 22, 42), 'あちゃー', font=big, fill=255, anchor='ls')
n = len(at); b = head.tobytes()
for i in (0, 1): at.append(len(data)); data.extend(rle(b[i * IW * H:(i + 1) * IW * H]))
o = ['/* made by make_font.py from the strings.xml files in res, do not edit */', f'#define FW {W}', f'#define FH {H}', f'#define HEAD {n}', 'static const unsigned char kFont[95][FW * FH] = {']
o += ['{' + ','.join(map(str, cell(chr(c)))) + '},' for c in range(32, 127)] + ['};', 'static const unsigned char kPic[] = {']
o += [','.join(map(str, data[i:i + 4000])) + ',' for i in range(0, len(data), 4000)] + ['};', 'static const unsigned int kPicAt[] = {' + ','.join(map(str, at)) + '};']
o += ['/* first line and number of lines: what happened, saved, cache, nowhere, 4 x where, keys */', 'typedef struct { char id[3]; unsigned short t[9][2]; } Lang;', 'static const Lang kLangs[] = {']
o += ['{"%s", {%s}},' % (l, ','.join('{%d,%d}' % x for x in b)) for l, b in langs] + ['};']
open('font.h', 'w').write('\n'.join(o) + '\n'); print(len(langs), 'languages,', len(data) // 1024, 'KB, longest', most, 'lines')
