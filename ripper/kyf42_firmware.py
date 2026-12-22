#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Saves the whole firmware of your Kyocera KYF42 to one file, checks it, and can split it into partitions.

  python3 kyf42_firmware.py dump kyf42_full.img     read the phone (in EDL mode, over USB)
  python3 kyf42_firmware.py check kyf42_full.img    is this dump complete and readable?
  python3 kyf42_firmware.py split kyf42_full.img    one file per partition, in a folder next to the dump

Reading the phone is done by ky-edl (https://github.com/shuumaku/ky-edl). Install it as its README says, then put this
script next to ky-edl.py or add --ky-edl /path/to/ky-edl.py. Nothing is ever written to the phone.

The dump holds everything on the phone: your files, accounts and IMEI. Don't share it."""
import argparse, hashlib, os, struct, subprocess, sys, zlib
from pathlib import Path
import kyf42_resources as R

# The same on every KYF42 with the same firmware version. Anything else may hold data of this one phone.
COMMON = set('modem sbl1 rpm tz devcfg dsp aboot dtbo vbmeta boot recovery cmnlib cmnlib64 keymaster mdtp splash vendor system product'.split())
SPACE = 8 * 10**9

def table(path):
    """The partition table, after checking that the file is a complete dump: {name: (start, size)} in bytes."""
    size = path.stat().st_size
    with open(path, 'rb') as f:
        f.seek(512); h = f.read(92)
        if h[:8] != b'EFI PART': raise R.Fail('This is not a whole dump: there is no partition table in it.')
        crc, = struct.unpack('<I', h[16:20]); backup, = struct.unpack('<Q', h[32:40]); lba, count, each, tcrc = struct.unpack('<QIII', h[72:92])
        if zlib.crc32(h[:16] + b'\0\0\0\0' + h[20:]) != crc: raise R.Fail('The partition table is damaged. Dump the phone again.')
        f.seek(lba * 512); t = f.read(count * each)
        if zlib.crc32(t) != tcrc: raise R.Fail('The partition list is damaged. Dump the phone again.')
        want = (backup + 1) * 512
        if size < want: raise R.Fail(f'The dump is incomplete: {size / 1e9:.2f} of {want / 1e9:.2f} GB. Run the dump command again, it continues where it stopped.')
        f.seek(backup * 512)
        if f.read(8) != b'EFI PART': print('Note: no backup partition table at the end. Seen on a working KYF42, so not an error by itself.')
    out = {}
    for i in range(count):
        e = t[i * each:(i + 1) * each]; name = e[56:128].decode('utf-16-le', 'ignore').rstrip('\0')
        if name: a, b = struct.unpack('<QQ', e[32:48]); out[name] = (a * 512, (b - a + 1) * 512)
    return out

def check(path):
    parts = table(path); bad = []
    with open(path, 'rb') as f:
        for name, magic, at in (('boot', b'ANDROID!', 0), ('recovery', b'ANDROID!', 0), ('vbmeta', b'AVB0', 0), ('aboot', b'\x7fELF', 0), ('system', b'\x53\xef', 1080), ('vendor', b'\x53\xef', 1080)):
            f.seek(parts[name][0] + at) if name in parts else None
            if name not in parts or f.read(len(magic)) != magic: bad.append(name)
        for name in ('modemst1', 'modemst2', 'fsg'):   # the radio's own data: all empty means the calibration was already lost
            if name in parts: f.seek(parts[name][0]); parts[name] += (any(f.read(65536)),)
    props = {}
    if 'system' not in bad:
        try:
            text = R.openit(path).read('build.prop') or b''
            props = dict(l.split('=', 1) for l in text.decode('utf-8', 'replace').splitlines() if '=' in l and not l.startswith('#'))
        except R.Fail: pass
    print(f'Partitions: {len(parts)}'); print('System:    ', props.get('ro.build.display.id') or props.get('ro.system.build.id') or 'not Kyocera\'s, or unreadable')
    if not any(len(parts.get(n, ())) > 2 and parts[n][2] for n in ('modemst1', 'modemst2', 'fsg')): print('Warning: the radio calibration partitions are empty in this dump.')
    if bad: print('Not as expected: ' + ', '.join(bad) + '. Normal if you replaced them yourself, otherwise dump the phone again.')
    print('The dump is complete.')
    return parts

def copy(path, start, size, to):
    h = hashlib.sha256()
    with open(path, 'rb') as f, open(to, 'wb') as o:
        f.seek(start)
        while size:
            b = f.read(min(size, 1 << 22))
            if not b: raise R.Fail('The dump ends too early.')
            o.write(b); h.update(b); size -= len(b)
    return h.hexdigest()

def split(path, out):
    parts = check(path); sums = []
    for d in ('firmware', 'only for this phone'): (out / d).mkdir(parents=True, exist_ok=True)
    for name, p in parts.items():
        if name in ('userdata', 'cache') or name.startswith('reserve') or (name.endswith('bak') and name[:-3] in COMMON): continue   # your files stay in the full dump only
        d = 'firmware' if name in COMMON else 'only for this phone'; print(f'  {d}/{name}.img')
        sums.append(f'{copy(path, p[0], p[1], out / d / (name + ".img"))}  {d}/{name}.img')
    (out / 'SHA256SUMS').write_text('\n'.join(sums) + '\n', encoding='utf-8')
    (out / 'READ ME.txt').write_text('firmware: the same on every KYF42 with this firmware version. It belongs to Kyocera and KDDI.\n'
        'only for this phone: IMEI, radio calibration, keys and settings. Never share these, and never flash another phone\'s.\n'
        'Your own files (userdata) are not here. They are only in the full dump.\n', encoding='utf-8')
    print(f'Done: {out.resolve()}')

def dump(path, tool):
    tool = next((t for t in (tool, Path(__file__).parent / 'ky-edl.py', Path('ky-edl.py'), Path.home() / 'ky-edl/ky-edl.py') if t and t.is_file()), None)
    if not tool: raise R.Fail('ky-edl.py not found. Get it from https://github.com/shuumaku/ky-edl and add --ky-edl /path/to/ky-edl.py')
    path = path.resolve(); path.parent.mkdir(parents=True, exist_ok=True); have = path.stat().st_size if path.exists() else 0
    if have:
        try: table(path); print('This dump is already complete.'); return check(path)
        except R.Fail as e: print(f'{path.name} is there already, continuing it.')
    fs = os.statvfs(path.parent) if hasattr(os, 'statvfs') else None
    if fs and fs.f_bavail * fs.f_frsize < SPACE - have: raise R.Fail('Not enough space there: a dump needs 8 GB.')
    print('Put the phone in EDL mode: phone off, microSD with the NOTPUSH file in, cable in. The LED turns green.\nThis takes a while. Don\'t touch the cable.')
    cmd = [sys.executable, str(tool.resolve()), 'dump', '--full', '-o', str(path)] + (['--resume'] if have else [])
    if subprocess.run(cmd, cwd=tool.resolve().parent).returncode: raise R.Fail('ky-edl stopped. Run the same command again to continue. On Linux, "access denied" means it needs sudo or a udev rule.')
    if not path.exists(): raise R.Fail('ky-edl saved nothing. Look at its messages above.')
    check(path); print(f'Saved: {path}\nKeep a copy somewhere safe. It is the only way to get your IMEI and radio settings back.')

def main():
    a = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter); s = a.add_subparsers(dest='do', required=True)
    for n, t in (('dump', 'read the phone'), ('check', 'check a dump'), ('split', 'one file per partition')):
        p = s.add_parser(n, help=t); p.add_argument('image', type=Path)
        if n == 'dump': p.add_argument('--ky-edl', type=Path)
        if n == 'split': p.add_argument('-o', '--out', type=Path)
    o = a.parse_args()
    try:
        if o.do == 'dump': dump(o.image, o.ky_edl)
        elif not o.image.is_file(): raise R.Fail(f'{o.image} is not there.')
        elif o.do == 'check': check(o.image)
        else: split(o.image, o.out or o.image.with_name(o.image.stem + ' partitions'))
    except (R.Fail, OSError, struct.error) as e: sys.exit(f'Sorry: {e}')
    except KeyboardInterrupt: sys.exit('\nStopped. Run the same command again to continue.')
if __name__ == '__main__': main()
