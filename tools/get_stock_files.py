#!/usr/bin/env python3
"""Puts the stock files a build needs into device/, out of your own full dump. Usage: python3 tools/get_stock_files.py kyf42_full.img"""
import os, struct, sys
T = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); sys.path.insert(0, T + '/ripper'); import kyf42_resources as K
if len(sys.argv) != 2: sys.exit(__doc__)
f = open(sys.argv[1], 'rb'); f.seek(512); h = f.read(92)
if h[:8] != b'EFI PART': sys.exit('This needs a full dump (kyf42_full.img).')
lba, n, sz = struct.unpack('<QII', h[72:88]); f.seek(lba * 512); G = f.read(n * sz); P = {}
for i in range(n):
    e = G[i * sz:(i + 1) * sz]; a, b = struct.unpack('<QQ', e[32:48]); P[e[56:128].decode('utf-16-le').rstrip('\0')] = (a * 512, (b - a + 1) * 512)
FS = {x: K.Ext4(K.Window(f, P[x][0])) for x in ('system', 'vendor', 'product')}; k = 0
for l in open(T + '/device/stock-files.txt'):
    if l.startswith('#') or not l.strip(): continue
    to, src = l.rstrip('\n').split('\t'); part, path = src.split('/', 1); q = f'{T}/device/{to}'; os.makedirs(os.path.dirname(q), exist_ok=True)
    fs = FS[part]; open(q, 'wb').write(fs.content(fs.find(path))); k += 1
os.makedirs(T + '/device/prebuilt', exist_ok=True); f.seek(P['dtbo'][0]); open(T + '/device/prebuilt/dtbo.img', 'wb').write(f.read(P['dtbo'][1])); print(k + 1, 'files')
